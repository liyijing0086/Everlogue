"""Explicit, metered test only. Run with pytest backend/tests/agents/live_a45.py."""
import json
from pathlib import Path
import pytest

from backend.agents.t1 import resolve
from backend.agents.t3 import Production, public, StopGeneration
from backend.agents.t3_context import editorial
from backend.api.plan import PlanSource
from backend.services.llm.chat import Chat
from backend.tests.test_joint import data, root, small, plan


def test_live(root, small, plan):
    measure(root, plan, False)


def test_recheck(root, small, plan):
    measure(root, plan, True)


def measure(root, plan, retry):
    chat = Chat()
    chat.retries = 0
    target = Path("docs/A4-5-recheck.json" if retry else "docs/A4-5-live.json")
    source = PlanSource(root, plan.base.scenePackId, plan.base.scenePackVersion)
    route = resolve(plan, source, "SYNTHETIC")
    samples = {}
    for name, proposal in [("A_solver", route), ("B_scholar", editorial()),
                           ("B_painter", editorial("painter")), ("B_other_task", editorial(alternate=True))]:
        if retry and name not in ("B_other_task", "B_scholar"):
            continue
        engine = Production(chat)
        engine.capture = True
        row = samples[name] = {"calls": engine.trace}
        try:
            state = engine.run(proposal, root) if name == "A_solver" else engine.run(proposal)
            row.update(public=public(state), privateArc=state["arc"].model_dump())
        except StopGeneration as exc:
            row["failure"] = str(exc)
            if str(exc) in ("TIMEOUT", "MODEL"):
                print("model unavailable", engine.trace[-1].get("status"))
                pytest.fail("model unavailable", pytrace=False)
        finally:
            print(name, [(r["node"], r.get("status"), r.get("ms")) for r in engine.trace])
            if any(r.get("usage") for v in samples.values() for r in v["calls"]):
                target.write_text(json.dumps(samples, ensure_ascii=False, indent=2), encoding="utf8")
    assert all("public" in r for r in samples.values())
