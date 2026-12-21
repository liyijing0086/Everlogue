import json
import os
import unittest
from pathlib import Path
from unittest.mock import Mock, patch

import httpx
from pydantic import ValidationError

from backend.agents.adapters.planning import (
    ADVICE, CODE_MAP, RESPONSE, check, failure, replan, tool_request, valid_transition,
)
from backend.agents.demo import character, culture, interpret, online, run
from backend.agents.mock_planning import (
    EXAMPLES, FACTS, FLEXIBLE, WITNESS, MockB, demo_policy, first_request, sample_snapshot,
)
from backend.models.planning import (
    CandidateResult, ConfirmCommand, PlanRequest, ReplanRequest, Route, Snapshot, ToolRequest, Versions,
)
from backend.services.llm.chat import Chat, QUESTION


class Tests(unittest.TestCase):
    def setUp(self):
        self.snap = sample_snapshot()
        self.tool = ToolRequest.model_validate_json(json.dumps(EXAMPLES["agentTool"]["request"]))
        self.base = self.snap.request.base
        self.ok = MockB()(self.tool.model_dump_json())

    def test_saved_example(self):
        saved = json.loads(Path("docs/phase-0/demo.json").read_text("utf8"))
        state = run(QUESTION, self.snap, MockB())
        self.assertEqual(state.model_dump(mode="json", exclude_none=True), saved)
        self.assertEqual(state.intent.remainingMinutes, 30)
        self.assertEqual(state.requests, [self.tool])
        self.assertTrue(state.proposal.requiresConfirmation)
        self.assertEqual(set(state.proposal.model_dump()), {"preview", "requiresConfirmation"})
        with self.assertRaises(ValidationError):
            ConfirmCommand.model_validate({"commandId": "test", "proposal": state.proposal.model_dump()})

    def test_first_plan(self):
        req = first_request()
        self.assertEqual(req.model_dump(mode="json"), EXAMPLES["initial"]["request"])
        tool = tool_request(req)
        self.assertEqual(tool.tool, "plan")
        result = check(tool, MockB()(tool.model_dump_json()), req.base, demo_policy)
        self.assertIsNotNone(result.preview)
        self.assertEqual(result.preview.preview.placeIdsInOrder, ["draft_duanqiao", "draft_baidi", "sudi"])
        self.assertEqual([s.stopId for s in self.snap.route.stops], ["s1", "s2", "s3"])
        self.assertEqual(req.roleId, "draft_xu")
        self.assertEqual(req.themeId, "draft_romance")
        self.assertEqual(req.budgetMinutes, 120)

    def test_examples(self):
        for name, cls in (("initial", PlanRequest), ("replan", ReplanRequest), ("agentTool", ToolRequest)):
            sample = EXAMPLES[name]
            cls.model_validate_json(json.dumps(sample["request"]))
            for key in ("success", "failure"):
                value = RESPONSE.validate_json(json.dumps(sample[key]))
                self.assertEqual(value.model_dump(mode="json"), sample[key])

    @patch.dict(os.environ, {"LLM_API_KEY": "test-only"})
    def test_revise_once(self):
        with patch.object(Chat, "call", side_effect=[
            ({"content": "{}"}, {"status": "ok"}),
            ({"content": interpret(QUESTION)[0].model_dump_json()}, {"status": "ok"})]) as model:
            state = run(QUESTION, self.snap, MockB(), online)
        self.assertEqual(model.call_count, 2)
        self.assertTrue(state.calls[0]["invalidOutput"])
        self.assertEqual(len(state.requests), 1)
        self.assertIsNotNone(state.proposal)

    @patch.dict(os.environ, {"LLM_API_KEY": "test-only"})
    def test_retry_bound(self):
        with patch.object(Chat, "call", return_value=({"content": "bad"}, {})) as model:
            state = run(QUESTION, self.snap, MockB(), online)
        self.assertEqual(model.call_count, 2)
        self.assertFalse(state.requests)
        self.assertEqual(state.error.code, "INVALID_REFERENCE")

    def test_stale(self):
        for field, value in dict(scenePackId="other", scenePackVersion=2, tripId="other",
                                 planVersion=2, stateVersion=6, schemaVersion="future").items():
            with self.subTest(field=field):
                changed = self.base.model_copy(update={field: value})
                tool = Mock()
                state = run(QUESTION, self.snap, tool, read_base=lambda: changed)
                self.assertEqual(state.error.code, "STALE_VERSION")
                tool.assert_not_called()
                self.assertIsNone(state.proposal)
        read = Mock(side_effect=[self.base, changed])
        state = run(QUESTION, self.snap, MockB(), read_base=read)
        self.assertEqual(state.error.code, "STALE_VERSION")

    def test_version_receipts(self):
        for action, expected in dict(preview=(0, 0), reject=(0, 0), adopt=(1, 1),
                                     task=(0, 1), arrival=(0, 1), choice=(0, 1)).items():
            before = first_request().base
            for pv, sv in [(0, 0), (1, 0), (0, 1), (1, 1)]:
                after = Versions(**dict(before.model_dump(), planVersion=pv, stateVersion=sv))
                self.assertEqual(valid_transition(before, after, action), (pv, sv) == expected)
        for field in ("planVersion", "stateVersion"):
            for number in (-1, True, "1"):
                with self.assertRaises(ValidationError):
                    Versions.model_validate(self.base.model_dump() | {field: number})

    def test_time(self):
        for when in ("2026-12-21T09:00:00", "not-a-time"):
            with self.assertRaises(ValidationError):
                replan(self.snap, place="sudi", now=when, minutes=30, skip=["s2"], refused=[])
        payload = json.loads(self.ok)
        payload["candidate"]["preview"]["totalMinutes"] = 31
        state = run(QUESTION, self.snap, Mock(return_value=json.dumps(payload)))
        self.assertEqual(state.error.code, "BUDGET_EXCEEDED")
        self.assertIsNone(state.proposal)

    def test_unsupported(self):
        self.assertFalse(run("想散步", self.snap, MockB()).requests)

    def test_tool_timeout(self):
        tool = Mock(side_effect=TimeoutError)
        state = run(QUESTION, self.snap, tool)
        self.assertEqual(tool.call_count, 2)
        self.assertEqual(state.error.code, "TIMEOUT")
        self.assertEqual(len(state.responses), 2)
        self.assertNotIn("无解", state.advice)
        retry = Mock(side_effect=[TimeoutError(), self.ok])
        self.assertIsNotNone(run(QUESTION, self.snap, retry).proposal)
        self.assertEqual(retry.call_count, 2)

    def test_reject_invalid_result(self):
        for raw in [{}, {"written": True}, {**json.loads(self.ok), "error": {}},
                    {"candidate": {**json.loads(self.ok)["candidate"], "progress": 1}}]:
            with self.assertRaises(ValidationError):
                RESPONSE.validate_json(json.dumps(raw))

    def test_npc(self):
        self.snap.acquiredFactIds.clear()
        self.assertIsNone(character(self.snap, "draft_duanqiao"))
        other = sample_snapshot()
        other.request.roleId = "draft_bai"
        self.assertIsNone(character(other, "draft_duanqiao"))

    def test_sources(self):
        note = dict(kind="LEGEND", text="相传…", verificationStatus="VERIFIED",
                    sourceUrls=["https://example.org"])
        self.assertEqual(culture("a", [dict(placeId="a", cultureNotes=[
            note, dict(note, verificationStatus="PENDING"), dict(note, sourceUrls=[])])]), (note,))

    @patch.dict("os.environ", LLM_API_KEY="test", LLM_MAX_RETRIES="1")
    @patch("httpx.post")
    def test_network_error(self, post):
        post.side_effect = httpx.ReadTimeout("private")
        response, log = Chat().call("private")
        self.assertIsNone(response)
        self.assertEqual(post.call_count, 2)
        self.assertNotIn("private", json.dumps(log))

    @patch.dict("os.environ", LLM_API_KEY="test")
    @patch("httpx.post")
    def test_invalid_json(self, post):
        post.return_value.json.side_effect = ValueError
        self.assertEqual(Chat().call("x")[1]["status"], "invalid_response")

    def test_bad_tool_response(self):
        tool = Mock(return_value='{"written":true}')
        self.assertEqual(run(QUESTION, self.snap, tool).error.code, "INVALID_REFERENCE")
        tool.assert_called_once()

    def test_unrelated_gap(self):
        tool = Mock(return_value=failure("CAUSAL_GAP", "must_see", "需目击").model_dump_json())
        state = run(QUESTION, self.snap, tool)
        self.assertIsNone(state.proposal)
        tool.assert_called_once()

    def test_reject_unlisted_task(self):
        for field in ("taskId", "eventId", "taskInstanceId"):
            payload = json.loads(self.ok)
            payload["candidate"]["remainingRoute"]["stops"][0]["tasks"][0][field] = "unknown"
            result = check(self.tool, json.dumps(payload), self.base, demo_policy)
            self.assertEqual(result.result.error.code, "INVALID_REFERENCE")

    def test_two_catalogs_no_fact_grant(self):
        before = self.snap.model_dump_json()
        success = run(QUESTION, self.snap, MockB(FLEXIBLE))
        blocked = run(QUESTION, self.snap, MockB(WITNESS))
        self.assertEqual(success.requests, blocked.requests)
        self.assertEqual(len(blocked.requests), 1)
        self.assertIsNone(blocked.proposal)
        self.assertEqual(blocked.error.code, "CAUSAL_GAP")
        self.assertEqual(blocked.error.field, "doubt")
        self.assertEqual(FACTS["doubt"].acquisition, "WITNESSED")
        self.assertEqual(FACTS["heard_doubt"].acquisition, "HEARD")
        self.assertEqual(success.responses[0].candidate.projectedFactIds, ["heard_doubt"])
        self.assertEqual(success.snapshot.visitedStopIds, ["s1"])
        self.assertEqual(success.snapshot.selectedChoiceIds, ["trust_bai"])
        self.assertNotIn("heard_doubt", success.snapshot.acquiredFactIds)
        self.assertEqual(success.snapshot.model_dump_json(), before)
        del success
        self.assertEqual(self.snap.model_dump_json(), before)

    def test_every_conflict(self):
        self.assertEqual(set(CODE_MAP.values()), set(ADVICE))
        for old, code in CODE_MAP.items():
            tool = Mock(return_value=failure(old, "test", "internal").model_dump_json())
            state = run(QUESTION, self.snap, tool)
            self.assertEqual(state.error.code, code)
            self.assertEqual(state.advice, ADVICE[code])
            self.assertEqual(tool.call_count, 2 if code == "TIMEOUT" else 1)
            self.assertIsNone(state.proposal)

    def test_references(self):
        for key, values in [("visitedStopIds", ["unknown"]), ("completedTaskInstanceIds", ["item_2"]),
                            ("completedTaskInstanceIds", ["unknown"])]:
            with self.assertRaises(ValidationError):
                Snapshot.model_validate(self.snap.model_dump() | {key: values})
        for skip, refused in [(["s1"], []), (["missing"], []), ([], ["item_1"]), ([], ["unknown"])]:
            with self.assertRaises(ValidationError):
                replan(self.snap, place="sudi", now="2026-12-21T10:30:00+08:00",
                       minutes=30, skip=skip, refused=refused)

    def test_repeated_visits_and_templates(self):
        data = self.snap.route.model_dump()
        first, second = data["stops"][:2]
        second["placeId"] = first["placeId"]
        task = first["tasks"][0]
        first["tasks"].append(dict(task, taskInstanceId="extra"))
        second["tasks"].append(dict(task, taskInstanceId="repeat"))
        route = Route.model_validate(data)
        self.assertEqual(len(route.stops[0].tasks), 2)
        second["tasks"][-1]["taskInstanceId"] = "extra"
        with self.assertRaises(ValidationError):
            Route.model_validate(data)

    def test_permissions(self):
        for field in ("allowTestimony", "feedback"):
            payload = self.tool.model_dump(mode="json")
            payload["arguments"][field] = True
            with self.assertRaises(ValidationError):
                ToolRequest.model_validate_json(json.dumps(payload))
        for key, val in [("operation", "PLAN"), ("projectedFactIds", ["met_bai"]),
                         ("endingId", "unknown"), ("base", dict(self.base.model_dump(), tripId="other"))]:
            raw = json.loads(self.ok)
            raw["candidate"][key] = val
            result = check(self.tool, json.dumps(raw), self.base, demo_policy)
            self.assertIsNone(result.preview)
            self.assertEqual(result.result.error.code, "STALE_VERSION" if key == "base" else "INVALID_REFERENCE")

    def test_b_fixture_consumer(self):
        root = Path("backend/tests/fixtures/p04")
        for name, cls in [("plan", PlanRequest), ("replan", ReplanRequest)]:
            group = json.loads((root / f"{name}.json").read_text("utf8"))
            for outcome, case in group.items():
                request = tool_request(cls.model_validate_json(json.dumps(case["request"])))
                args = request.arguments
                base = args.base if name == "plan" else args.snapshot.request.base
                def fixture_policy(_, proposal):
                    return proposal.model_dump(mode="json") == group["success"]["response"]["candidate"]
                result = check(request, json.dumps(case["response"]), base, fixture_policy)
                self.assertEqual(result.preview is not None, outcome == "success")
                self.assertEqual(result.result.model_dump(mode="json"), case["response"])

    def test_policy_does_not_approve_fake_testimony(self):
        state = run(QUESTION, self.snap, Mock(return_value=self.ok), permitted=MockB(WITNESS).permits)
        self.assertIsNone(state.proposal)
        self.assertEqual(state.error.code, "INVALID_REFERENCE")

    def test_returned_instance_ownership(self):
        for key, value in [("stopId", "s2"), ("stopId", "s1"), ("taskInstanceId", "item_3"),
                           ("taskInstanceId", "item_1")]:
            payload = json.loads(self.ok)
            stop = payload["candidate"]["remainingRoute"]["stops"][0]
            target = stop if key == "stopId" else stop["tasks"][0]
            target[key] = value
            result = check(self.tool, json.dumps(payload), self.base, lambda *_: True)
            self.assertEqual(result.result.error.code, "INVALID_REFERENCE")

    def test_preflight_and_delayed_version(self):
        read = Mock(side_effect=[self.base, self.base, first_request().base])
        state = run(QUESTION, self.snap, MockB(), read_base=read)
        self.assertIsNone(state.proposal)
        self.assertEqual(state.error.code, "STALE_VERSION")

    def test_demo_segment_sums(self):
        for key, values in EXAMPLES["mockMinutes"].items():
            self.assertTrue(all(isinstance(t, int) and t > 0 for t in values.values()))
            self.assertEqual(sum(values.values()), EXAMPLES[key]["success"]["candidate"]["preview"]["totalMinutes"])

    def test_visited_active_target_requires_clarification(self):
        self.snap.currentStopId = "s1"
        state = run(QUESTION, self.snap, MockB())
        self.assertEqual(state.error.code, "INVALID_REFERENCE")
        self.assertFalse(state.requests)

    def test_conflicting_retry_flag(self):
        raw = failure("CAUSAL_GAP", "doubt", "gap").model_dump()
        raw["error"]["retryable"] = True
        tool = Mock(return_value=json.dumps(raw))
        self.assertEqual(run(QUESTION, self.snap, tool).error.code, "INVALID_REFERENCE")
        tool.assert_called_once()
