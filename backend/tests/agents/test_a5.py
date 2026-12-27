import pytest
from pydantic import ValidationError
from backend.agents import bag


def test_independent():
    places = bag.places()["places"]
    assert len(places) == 10
    assert all(p["notes"] for p in places)
    assert any(n["kind"] == "民间传说" and n["source"] for n in places[0]["notes"])


def test_no_permission():
    with pytest.raises(ValidationError):
        bag.Photo(authorized=False, jpeg="/9j/abc")


def test_uncertain(monkeypatch):
    monkeypatch.setattr(bag.Chat, "__init__", lambda self: None)
    monkeypatch.setattr(bag.Chat, "call", lambda *a, **k: ({"content": '{"visible":"石桥和塔","sign":""}'}, {}))
    assert not bag.vision(bag.Photo(authorized=True, jpeg="/9j/abc"))["candidates"]


def test_offline(monkeypatch):
    monkeypatch.setattr(bag.Chat, "__init__", lambda self: None)
    monkeypatch.setattr(bag.Chat, "call", lambda *a, **k: (None, {}))
    result = bag.ask(bag.Question(place="duanqiao", question="桥"))
    assert result["note"]["source"]


def test_list_reference(monkeypatch):
    monkeypatch.setattr(bag.Chat, "__init__", lambda self: None)
    monkeypatch.setattr(bag.Chat, "call", lambda *a, **k: ({"content": '{"answer":"传说","index":[1]}'}, {}))
    response = bag.ask(bag.Question(place="duanqiao", question="为什么叫断桥"))
    assert response["note"]["kind"] == "民间传说"
    assert "AI" in response["answer"]
