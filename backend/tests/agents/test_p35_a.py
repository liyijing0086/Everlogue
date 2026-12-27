from dataclasses import replace
from types import SimpleNamespace
import pytest
from backend.agents.a6_history import Confirmed, project
from backend.agents.p35_review import review
from backend.agents.t3_check import visible


@pytest.fixture(scope='module')
def groups():
    return review()[1]


def test_task_coverage(groups):
    assert len({r["taskId"] for r in groups[0]}) == 40
    assert all(r["minimum"] and r["invalid"] and r["materials"] for r in groups[0])


def test_substitution_scope(groups):
    assert len(groups[1]) == 15
    assert all(r["factIds"] == ["read_"+r["material"]["materialId"]] for r in groups[1])
    assert not any(r["taskId"] in ("task_wish","task_trust") for r in groups[1])


@pytest.mark.parametrize("n", range(12))
def test_ending(groups,n):
    item=groups[2][n]
    assert item["proof"]["status"] == "REACHABLE" and item["roleIds"]
    assert not item["tests"]["contraryAfterVeto"]
    assert not item["tests"]["substitutionOnly"]


def test_permission_coverage(groups):
    assert len(groups[3]) == 53
    for row in groups[3]:
        assert row["producerEventIds"] and row["receipt"]
        if row["requiresWitness"]:
            assert not row["npcBackground"] and not row["substitute"]


@pytest.mark.parametrize("n",range(1,19))
def test_bridge(groups,n):
    r=groups[-1][n-1]
    assert r["scenarioId"] == f"S{n:02}"
    assert r["eligible"] == (["lake_message"] if n==8 else [])
    if n in (4,5):
        assert "fact_token" not in r["available"]
    if n in (6,7,9,10,18):
        assert not r["eligible"]
    if n==18:
        assert r["candidate"]==["lake_message"]
    if n==13:
        assert "fact_wish" in r["available"] and not r["wishPublic"]
        history,_=project(Confirmed("s13",1,4,frozenset(r["available"]),(),frozenset(),()),
                          None,approved={"fact_wish":"本人创作记录"},
                          grants={actor:{"fact_wish"} for actor in r["wishReaders"]},revoked=set())
        for npc in ("xiao_qing","xu_xian","bai_suzhen"):
            chapter=SimpleNamespace(voice={"characterId":npc})
            assert not visible(SimpleNamespace(history=history),chapter,True)["factIds"]
    if n==16:
        assert "painter" in r["precondition"]


def test_projection_after_repair():
    initial=Confirmed("trip",1,3,frozenset({"read","private"}),(("i","hold"),),
                      frozenset({"done"}),(("a","e","t"),("b","e2","t2")))
    new=replace(initial,plan=2,state=4,remaining=(initial.remaining[0],("c","e3","t3")))
    options=dict(approved={"read":"核读","hold":"暂缓","done":"已确认"},
                 grants={"qing":{"read","private"}},revoked=set())
    h,changed=project(new,initial,**options)
    assert changed==["c"] and h.completed==("done",) and h.choices==("hold",)
    chapter=SimpleNamespace(voice={"characterId":"qing"})
    assert visible(SimpleNamespace(history=h),chapter,True)["factIds"]==["read"]
    options["revoked"]={"read"}
    h,_=project(new,new,**options)
    assert not visible(SimpleNamespace(history=h),chapter,True)["factIds"]
    for bad in [initial,replace(new,state=5,choices=()),replace(new,trip="foreign")]:
        with pytest.raises(ValueError):
            project(bad,new,**options)
