"""Read user-selected development assets. Never mark them as formal evidence."""
import base64
from pathlib import Path
import time

import httpx

from backend.agents.narrative import GenerationError, Line, Shape


class ImageReading(Shape):
    description: Line


def local_media(path, kind):
    file = Path(path).expanduser()
    if not file.is_file():
        raise ValueError("找不到本地媒体文件。")
    with file.open("rb") as handle:
        data = handle.read(8 * 1024 * 1024 + 1)
    if len(data) > 8 * 1024 * 1024:
        raise ValueError("开发体验最多接收 8 MiB 的媒体。")
    if kind == "photo":
        if data.startswith(b"\x89PNG\r\n\x1a\n"):
            return data, "image/png"
        if data.startswith(b"\xff\xd8\xff"):
            return data, "image/jpeg"
        raise ValueError("请选择 PNG 或 JPEG 图片。")
    if data[:4] == b"RIFF" and data[8:12] == b"WAVE":
        return data, "audio/wav"
    if data.startswith(b"OggS") and b"OpusHead" in data[:128]:
        return data, "audio/ogg"
    raise ValueError("请选择 PCM WAV 或 Ogg Opus 录音。")


def recognize_image(engine, path, task):
    if (getattr(engine.chat, "base", None) not in {"https://api.deepseek.com", "https://api.deepseek.com/v1"}
            or getattr(engine.chat, "model", None) not in {"deepseek-flash", "deepseek-v4-flash"}):
        raise ValueError("当前模型配置没有已核实的图片接口，请用文字描述。")
    data, mime = local_media(path, "photo")
    detail = "data:" + mime + ";base64," + base64.b64encode(data).decode("ascii")
    result = engine._request("vision", {"task": task["displayName"], "observe": task["observe"]},
                             '用最多220字描述可见构图、主要景物与清晰可逐字读出的短文字。模糊处标无法辨认，不补字，勿推断地点或真实到访。输出 JSON {"description":"所见"}。',
                             450, schema=ImageReading, image=detail)
    return result.description


def transcribe(engine, path):
    if getattr(engine.chat, "base", None) not in {"https://api.deepseek.com", "https://api.deepseek.com/v1"}:
        raise ValueError("当前模型配置没有已核实的语音接口，可以输入你理解的意思。")
    data, mime = local_media(path, "audio")
    started = time.monotonic()
    call = {"scene": "transcription", "model": "DeepSeek ASR", "usage": None, "attempts": 1}
    try:
        res = httpx.post("https://api.deepseek.com/v1/tools/asr", headers=engine.chat.headers,
                         files={"file": ("input.wav" if mime == "audio/wav" else "input.ogg", data, mime)},
                         timeout=engine.chat.timeout)
        res.raise_for_status()
        transcript = res.json()
        text = transcript["text"].strip()
        if not text:
            raise ValueError("empty transcript")
        call.update(status="ok", audioMs=transcript.get("duration_ms"))
        return text[:1200]
    except httpx.HTTPStatusError as exc:
        call["status"] = f"http_{exc.response.status_code}"
    except (httpx.RequestError, ValueError, KeyError, AttributeError, TypeError):
        call["status"] = "transcription_failed"
    finally:
        call["ms"] = round((time.monotonic() - started) * 1000)
        engine.calls.append(call)
    raise GenerationError("录音转写未完成，可重试或使用文字替代。")
