from uuid import uuid4

from fastapi.testclient import TestClient
from backend.joint_api import app
from backend.agents.a47 import inventory
from backend.agents.a47c import Menu, available, Catalogue, load, DEFAULT_ROOT


def test_catalog_and_receipts():
    client = TestClient(app, headers={"X-A4-Session": uuid4().hex})
    tasks = inventory()
    catalog = Catalogue(load(DEFAULT_ROOT))
    selected = {}
    for theme, info in catalog.db["themes"].items():
        for role in info["playableCharacterIds"]:
            menu = Menu(theme=theme, role=role)
            for story, task in available(menu):
                selected.setdefault(task, dict(theme=theme, role=role, story=story, task=task))
    assert selected.keys() == tasks.keys()
    assert len(selected) == 40
    for key, selection in selected.items():
        result = client.post("/a4/practice/start", json=selection)
        assert result.status_code == 200, (key, result.text)
        ticket = {k: result.json()[k] for k in ("candidateRef","tripId")}
        def post(attempt=None):
            return client.post("/a4/test-task",json=dict(**ticket,attempt=attempt))
        card = post().json()
        binding = card["binding"]
        assert binding["taskId"] == key
        kind = binding["taskType"]
        option = card["options"][0]
        evidence = dict(kind=kind,option=option,explanation="测试回答")
        if kind == "WRITE":
            evidence = dict(kind=kind,length=3,origin="USER")
        if kind == "PHOTO":
            evidence = dict(kind=kind,option=option,tagId=next(iter(card["tags"])),localRef=uuid4().hex)
        if kind == "DIALECT_TEXT":
            evidence = dict(kind=kind,option=option,response="暂不转达")
        attempt = dict(status="SUBMITTED",binding=binding,evidence=evidence,
                       consent=dict(ai=kind!="WRITE",npc=kind!="WRITE"),submissionId=uuid4().hex)
        invalid = dict(attempt,evidence=dict(evidence,option="无效"))
        assert post(invalid).status_code == 422
        receipt = post(attempt).json()["receipt"]
        assert receipt["formal"] == "未判定"
        assert post(attempt).json()["receipt"] == receipt
        finished = post(dict(attempt,binding=post().json()["binding"],submissionId=uuid4().hex,
                             status="NEXT",evidence=None)).json()
        assert finished["end"] and finished["recap"]


def test_reject_foreign_binding():
    client = TestClient(app, headers={"X-A4-Session": uuid4().hex})
    data = dict(theme="romance",role="scholar",story="bridge_meeting",task="task_friend")
    assert client.post("/a4/practice/start",json=data).status_code == 422


def test_three_themes_multi_stop():
    client = TestClient(app, headers={"X-A4-Session": uuid4().hex})
    for theme in ("friendship","romance","patriotism"):
        for role in ("scholar","painter"):
            menu = dict(theme=theme,role=role)
            options = client.post("/a4/practice/menu",json=menu).json()["choices"]
            choice = next(o for o in options if any(
                q["place"] != o["place"] and q["story"] == o["story"] for q in options))
            data = dict(**menu,story=choice["story"],task=choice["task"],series=True)
            start = client.post("/a4/practice/start",json=data).json()
            ticket = {k:start[k] for k in ("tripId","candidateRef")}
            card = client.post("/a4/test-task",json=ticket).json()
            assert len(start["placeIdsInOrder"]) >= 2
            for place in start["placeIdsInOrder"]:
                assert card["binding"]["placeId"] == place
                for status in ("REFUSED","NEXT"):
                    attempt = dict(status=status,binding=card["binding"],submissionId=uuid4().hex,
                                   consent=dict(ai=True,npc=True))
                    card = client.post("/a4/test-task",json=dict(**ticket,attempt=attempt)).json()
            assert len(card["recap"]) == len(start["placeIdsInOrder"])
