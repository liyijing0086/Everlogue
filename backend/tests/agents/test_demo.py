import json
import unittest
from pathlib import Path
from unittest.mock import patch, Mock

import httpx
from pydantic import ValidationError

from backend.agents.demo import (
    AgentState, MockB, QUESTION, SAMPLE, ToolResult, character, culture, run, version,
)
from backend.services.llm.chat import Chat


class Tests(unittest.TestCase):
    def test_revise_once(self):
        before = SAMPLE.model_dump()
        state = run(QUESTION, SAMPLE, MockB())
        self.assertEqual(state.intent.remainingMinutes, 60)
        self.assertEqual(state.requests[1].feedback.code, "CAUSAL_GAP")
        self.assertTrue(state.proposal.requiresConfirmation)
        self.assertEqual(state.proposal.change.preservedChoices, SAMPLE.choices)
        self.assertEqual(SAMPLE.model_dump(), before)
        self.assertNotIn(state.proposal.change.pendingFact, state.snapshot.facts)

    def test_saved_example(self):
        path = Path("docs/phase-0/demo.json")
        saved = AgentState.model_validate_json(path.read_text("utf-8-sig"))
        self.assertEqual(saved, run(QUESTION, SAMPLE, MockB()))

    def test_retry_bound(self):
        tool = Mock()
        tool.repair.return_value = run(QUESTION, SAMPLE, MockB()).responses[0]
        state = run(QUESTION, SAMPLE, tool)
        self.assertEqual(tool.repair.call_count, 2)
        self.assertIsNone(state.proposal)

    def test_stale(self):
        for field in version(SAMPLE):
            tool = Mock()
            first = run(QUESTION, SAMPLE, MockB()).responses[0]
            tool.repair.return_value = first.model_copy(update={field: "other" if field == "tripId" else 9})
            state = run(QUESTION, SAMPLE, tool)
            self.assertEqual(state.error.code, "STALE_VERSION")
            self.assertIsNone(state.proposal)

    def test_time(self):
        state = run(QUESTION.replace("一个小时", "30分钟"), SAMPLE, MockB())
        self.assertIsNone(state.proposal)
        self.assertEqual(state.error.code, "BUDGET")

    def test_unsupported(self):
        self.assertFalse(run("想散步", SAMPLE, MockB()).requests)

    def test_tool_timeout(self):
        tool = Mock()
        tool.repair.side_effect = TimeoutError
        self.assertEqual(run(QUESTION, SAMPLE, tool).error.code, "TIMEOUT")

    def test_reject_invalid_result(self):
        with self.assertRaises(ValidationError):
            ToolResult(**version(SAMPLE))
        with self.assertRaises(ValidationError):
            ToolResult(**version(SAMPLE), progress="completed")

    def test_npc(self):
        self.assertIsNone(character(SAMPLE.model_copy(update={"facts": ()})))
        self.assertIsNone(character(SAMPLE.model_copy(update={"roleId": "draft_bai"})))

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
        tool = Mock()
        tool.repair.return_value = {"written": True}
        self.assertEqual(run(QUESTION, SAMPLE, tool).error.code, "INVALID")

    def test_examples(self):
        examples = json.loads(Path("docs/phase-0/interfaces.json").read_text("utf8"))
        self.assertEqual(set(examples), {"initial", "repair", "agentTool"})
        for name, group in examples.items():
            self.assertTrue({"request", "success", "failure"} <= group.keys())
            if name != "initial":
                self.assertIsNotNone(ToolResult.model_validate(group["success"]).candidate)
                self.assertIsNotNone(ToolResult.model_validate(group["failure"]).violation)

    def test_unrelated_gap(self):
        tool = Mock()
        first = run(QUESTION, SAMPLE, MockB()).responses[0].model_dump()
        first["violation"]["path"] = "must_see"
        tool.repair.return_value = first
        self.assertIsNone(run(QUESTION, SAMPLE, tool).proposal)
        self.assertEqual(tool.repair.call_count, 1)

    def test_reject_unlisted_task(self):
        tool = Mock()
        first, second = run(QUESTION, SAMPLE, MockB()).responses
        changed = second.model_dump()
        changed["candidate"]["taskId"] = "unknown"
        tool.repair.side_effect = [first, changed]
        self.assertIsNone(run(QUESTION, SAMPLE, tool).proposal)
