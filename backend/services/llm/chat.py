"""OpenAI-compatible chat boundary. Never log headers, raw bodies or errors."""
import json
import os
import time
from urllib.parse import urlparse
from urllib.request import getproxies, proxy_bypass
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


QUESTION = "我不想去下一站了，现在只剩半小时，还能不能换个地方继续刚才的故事？"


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

    def proxy_options(self):
        # HTTPX eagerly initializes ALL_PROXY even for an explicit HTTPS proxy.
        proxies = getproxies()
        if (proxies.get("all", "").startswith("socks") and
                proxies.get("https", "").startswith(("http://", "https://")) and
                not proxy_bypass(urlparse(self.base).netloc)):
            return {"proxy": proxies["https"]}
        return {}

    def call(self, prompt=None, *, messages=None, system=None, max_tokens=256,
             temperature=None, on_delta=None, **options):
        """Return (message, trace). A partial stream never counts as success."""
        if (prompt is None) == (messages is None):
            raise ValueError("Provide prompt or messages")
        messages = list(messages) if messages is not None else [{"role": "user", "content": prompt}]
        if system:
            messages.insert(0, {"role": "system", "content": system})
        body = dict(model=self.model, messages=messages, max_tokens=max_tokens,
                    temperature=self.temperature if temperature is None else temperature, **options)
        if self.base == "https://api.deepseek.com":
            body["thinking"] = {"type": "disabled"}
        trace = dict(model=self.model, cost=None, usage=None)
        start = time.monotonic()
        for attempt in range(self.retries + 1):
            trace["attempts"] = attempt + 1
            emitted = False

            def emit(text):
                nonlocal emitted
                emitted = True
                on_delta(text)

            retryable = False
            try:
                if on_delta is None:
                    response = httpx.post(self.base + "/chat/completions", json=body,
                                          headers=self.headers, timeout=self.timeout, **self.proxy_options())
                    response.raise_for_status()
                    data = response.json()
                else:
                    data = self._stream(body, emit)
                choice = data["choices"][0]
                message = choice["message"]
                reason = choice["finish_reason"]
                trace.update(model=data.get("model", self.model),
                             usage={k: v for k, v in (data.get("usage") or {}).items()
                                    if type(v) is int}, finish_reason=reason)
                if reason == "length":
                    trace["status"] = "truncated"
                elif reason not in {"stop", "tool_calls"}:
                    trace["status"] = "incomplete_response"
                elif not message.get("tool_calls") and not (message.get("content") or "").strip():
                    trace["status"] = "empty_response"
                    retryable = True
                else:
                    trace["status"] = "ok"
                    break
            except httpx.HTTPStatusError as exc:
                code = exc.response.status_code
                trace["status"] = f"http_{code}"
                retryable = code in (408, 429) or code >= 500
            except httpx.RequestError as exc:
                trace["status"] = type(exc).__name__
                retryable = True
            except (ValueError, IndexError, KeyError, TypeError, AttributeError):
                trace["status"] = "invalid_response"
            if emitted or not retryable or attempt == self.retries:
                break
            time.sleep(0.4 * (2 ** attempt))
        trace["ms"] = round(1000 * (time.monotonic() - start))
        return (message if trace["status"] == "ok" else None), trace

    @property
    def headers(self):
        return {"Authorization": "Bearer " + self.key}

    def _stream(self, body, emit):
        """Read the provider's text SSE stream and retain final usage."""
        parts, finish, usage, model = [], None, None, self.model
        done = False
        with httpx.stream("POST", self.base + "/chat/completions", headers=self.headers,
                          json=body | {"stream": True, "stream_options": {"include_usage": True}},
                          timeout=self.timeout, **self.proxy_options()) as response:
            response.raise_for_status()
            for line in response.iter_lines():
                if not line.startswith("data:"):
                    continue
                payload = line[5:].strip()
                if payload == "[DONE]":
                    done = True
                    break
                data = json.loads(payload)
                if "error" in data:
                    raise ValueError("stream error")
                model = data.get("model", model)
                if data.get("usage") is not None:
                    usage = data["usage"]
                for choice in data.get("choices", []):
                    if choice.get("index", 0) != 0:
                        continue
                    finish = choice.get("finish_reason") or finish
                    text = choice.get("delta", {}).get("content")
                    if text:
                        parts.append(text)
                        emit(text)
        return {"model": model, "usage": usage, "choices": [{
            "message": {"content": "".join(parts)}, "finish_reason": finish if done else None}]}


def probe():
    client = Chat()
    schema = {"type": "json_object"}
    tool = dict(type="function", function=dict(name="read_snapshot", description="读取当前旅程",
                parameters=dict(type="object", properties={}, additionalProperties=False)))
    cases = [
        ("text", "仅回复：西湖", {}, lambda m: "西湖" in m["content"]),
        ("json", '仅输出 JSON {"minutes":30}', dict(response_format=schema),
         lambda m: json.loads(m["content"]) == {"minutes": 30}),
        ("intent", "仅输出 JSON，remainingMinutes 整数，skipNext、continueStory、replacePlace 布尔。" + QUESTION,
         dict(response_format=schema), lambda m: Intent.model_validate_json(m["content"]).model_dump() ==
         dict(remainingMinutes=30, skipNext=True, continueStory=True, replacePlace=True)),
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
