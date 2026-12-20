"""Read-only synthetic exchanges. No travel estimates or solver here."""
import json
from pathlib import Path

from backend.agents.adapters.planning import failure, initial, snapshot
from backend.models.planning import (
    Ending, Fact, PlanRequest, Proposal, Route, ToolRequest, Versions,
)

ROOT = Path(__file__).resolve().parents[2]
EXAMPLES = json.loads((ROOT / "docs/phase-0/interfaces.json").read_text("utf8"))
FACTS = {key: Fact(factId=key, acquisition=kind, description=desc)
         for key, kind, desc in [
             ("met_bai", "WITNESSED", "亲见白素贞"),
             ("trust_bai", "CHOICE", "选择相信白素贞"),
             ("doubt", "WITNESSED", "亲眼观察到疑点"),
             ("heard_doubt", "HEARD", "听闻疑点")]}
WITNESS = Ending(endingId="shouxin_zaihui", storyId="demo_story",
                 requiresAny=[["trust_bai", "doubt"]])
FLEXIBLE = Ending(endingId=WITNESS.endingId, storyId=WITNESS.storyId,
                  requiresAny=[*WITNESS.requiresAny, ["trust_bai", "heard_doubt"]])


def first_request() -> PlanRequest:
    return initial(base=Versions(schemaVersion="p0.4-draft", scenePackId="demo_west_lake",
                                 scenePackVersion=1, tripId="demo", planVersion=0, stateVersion=0),
                   roleId="draft_xu", themeId="draft_romance", startPoint="draft_duanqiao",
                   endPlaceId="sudi", startTime="2026-12-21T09:00:00+08:00",
                   budgetMinutes=120, preferences=["继续故事"])


def sample_snapshot():
    # Versions and progress are supplied by a simulated reader, never advanced by A.
    request = PlanRequest.model_validate_json(json.dumps(EXAMPLES["replan"]["request"]["snapshot"]["request"]))
    route = Route.model_validate(EXAMPLES["initial"]["success"]["candidate"]["remainingRoute"])
    return snapshot(request, route, nextStopId="s2", facts=["met_bai", "trust_bai"],
                    choices=["trust_bai"], completedTasks=["item_1"], visitedStopIds=["s1"])


def demo_policy(request: ToolRequest, p: Proposal) -> bool:
    """Pin references to the trusted mock exchange, not model-generated IDs."""
    group = "initial" if request.tool == "plan" else "replan"
    expected = EXAMPLES[group]
    return (request.arguments.model_dump(mode="json") == expected["request"]
            and p == Proposal.model_validate(expected["success"]["candidate"]))


class MockB:
    def __init__(self, ending: Ending = FLEXIBLE):
        self.ending = ending

    def permits(self, request: ToolRequest, proposal: Proposal) -> bool:
        if request.tool == "replan" and self.ending != FLEXIBLE:
            return False
        return demo_policy(request, proposal)

    def __call__(self, payload: str) -> str:
        request = ToolRequest.model_validate_json(payload)
        group = "initial" if request.tool == "plan" else "replan"
        case = EXAMPLES[group]
        args = request.arguments.model_dump(mode="json")
        if args == case.get("failureRequest"):
            return json.dumps(case["failure"])
        if args != case["request"]:
            return failure("INVALID_REFERENCE", "arguments", "没有匹配的样例").model_dump_json()
        if request.tool == "replan":
            # Two independent B fixture outcomes for identical user input.
            if self.ending == WITNESS:
                return json.dumps(case["failure"])
            if self.ending != FLEXIBLE:
                return failure("INVALID_REFERENCE", "endingId", "未知目录").model_dump_json()
        return json.dumps(case["success"])
