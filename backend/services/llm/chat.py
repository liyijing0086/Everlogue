"""OpenAI-compatible chat boundary. Never log headers, raw bodies or errors."""
import json
import os
import time
from pathlib import Path

import httpx
from dotenv import load_dotenv
from pydantic import BaseModel, ConfigDict, PositiveInt, ValidationError


class Intent(BaseModel):
    model_config = ConfigDict(extra="forbid", strict=True)
    remainingMinutes: PositiveInt
    skipNext: bool
    continueStory: bool
    replacePlace: bool


QUESTION = "我现在只剩下一个小时了，而且不想去下一站，能不能换个地方，但继续刚才的故事？"


class Chat:
    def __init__(self):
        load_dotenv(Path(__file__).resolve().parents[2] / ".env")
        self.base = os.getenv("LLM_BASE_URL", "https://api.deepseek.com").rstrip("/")
        self.model = os.getenv("LLM_MODEL", "deepseek-flash")
        self.key = os.getenv("LLM_API_KEY")
        if not self.key and self.base == "https://api.deepseek.com":
            self.key = os.getenv("DEEPSEEK_API_KEY")
        self.timeout = float(os.getenv("LLM_TIMEOUT", "30"))
        self.retries = int(os.getenv("LLM_MAX_RETRIES", "1"))
        self.temperature = float(os.getenv("LLM_TEMPERATURE", "0.2"))
        if not self.key or not self.base.startswith("https://") or not 0 <= self.retries <= 3:
            raise ValueError("Check LLM key, HTTPS endpoint and retries")

    def call(self, prompt, **options):
        body = dict(model=self.model, messages=[dict(role="user", content=prompt)],
                    temperature=self.temperature, max_tokens=256, **options)
        if self.base == "https://api.deepseek.com":
            body["thinking"] = {"type": "disabled"}
        trace = dict(model=self.model, cost=None, usage=None)
        start = time.monotonic()
        for attempt in range(self.retries + 1):
            trace["attempts"] = attempt + 1
            try:
                response = httpx.post(self.base + "/chat/completions", json=body,
                                      headers={"Authorization": "Bearer " + self.key},
                                      timeout=self.timeout)
                response.raise_for_status()
                data = response.json()
                trace.update(model=data.get("model", self.model),
                             usage={k: v for k, v in (data.get("usage") or {}).items()
                                    if isinstance(v, int)}, status="ok")
                message = data["choices"][0]["message"]
                break
            except httpx.HTTPStatusError as exc:
                code = exc.response.status_code
                trace["status"] = f"http_{code}"
                if code != 429 and code < 500:
                    break
            except httpx.RequestError as exc:
                trace["status"] = type(exc).__name__
            except (ValueError, IndexError, KeyError, TypeError, AttributeError):
                trace["status"] = "invalid_response"
                break
            if attempt < self.retries:
                time.sleep(0.4 * (2 ** attempt))
        trace["ms"] = round(1000 * (time.monotonic() - start))
        return (message if trace["status"] == "ok" else None), trace


def probe():
    client = Chat()
    schema = {"type": "json_object"}
    tool = dict(type="function", function=dict(name="read_snapshot", description="读取当前旅程",
                parameters=dict(type="object", properties={}, additionalProperties=False)))
    cases = [
        ("text", "仅回复：西湖", {}, lambda m: "西湖" in m["content"]),
        ("json", '仅输出 JSON {"minutes":60}', dict(response_format=schema),
         lambda m: json.loads(m["content"]) == {"minutes": 60}),
        ("intent", "仅输出 JSON，remainingMinutes 整数，skipNext、continueStory、replacePlace 布尔。" + QUESTION,
         dict(response_format=schema), lambda m: Intent.model_validate_json(m["content"]).model_dump() ==
         dict(remainingMinutes=60, skipNext=True, continueStory=True, replacePlace=True)),
        ("dialogue", "你是画坊师傅，对学徒说一句含‘学徒’的问候，限20字，无后续剧情。",
         {}, lambda m: "学徒" in m["content"] and len(m["content"]) <= 20),
        ("tool", "必须调用 read_snapshot 读取当前旅程，无参数。", dict(tools=[tool]),
         lambda m: len(m["tool_calls"]) == 1 and m["tool_calls"][0]["function"]["name"] == "read_snapshot"
         and json.loads(m["tool_calls"][0]["function"]["arguments"]) == {}),
    ]
    for name, prompt, options, check in cases:
        message, log = client.call(prompt, **options)
        try:
            valid = bool(message and check(message))
        except (ValidationError, ValueError, KeyError, TypeError, IndexError):
            valid = False
        print(json.dumps(dict(case=name, valid=valid, **log)), flush=True)
    client.timeout, client.retries = 0.001, 0
    _, log = client.call("回复好")
    print(json.dumps(dict(case="timeout", valid=log["status"].endswith("Timeout"), **log)))


if __name__ == "__main__":
    probe()
