"""Interactive Chinese DeepSeek development tour."""
import argparse
from pathlib import Path

from pydantic import ValidationError

from backend.agents.narrative import GenerationError, Setup, save
from backend.agents.journey import JourneyFlow
from backend.agents.journey_cli import guided_play, print_preview
from backend.services.llm.chat import Chat


HELP = """/help 命令 · /status 旅程和人物关系 · /task 任务详情
/accept [任务ID] 接受 · /reject [任务ID] 拒绝
/complete [任务ID] 模拟完成并提交反馈 · /promise 记录承诺 · /resolve 兑现或撤回承诺
/next 选择模拟景点 · /end 结束场景 · /save 保存 · /quit 保存退出
/sources 查看当前文化资料 · /checks 运行 A/B 只读素材检查 · /stats 查看模型计量
直接输入中文自由交流，输入建议的序号可采用建议。/say 可输入多行，以单独一行 . 结束。"""


def select(rows, label, title):
    if not rows:
        raise ValueError("没有可选项目。")
    for i, row in enumerate(rows, 1):
        print(f"{i}. {title(row)}")
    n = int(input(label + " "))
    if not 1 <= n <= len(rows):
        raise ValueError("请选择列表中的序号。")
    return rows[n - 1]


def places(engine, setup):
    return [p for p in engine.catalogue.db["stations"].values()
            if engine.candidates(setup, p["placeId"])]


def setup_for(engine, quick):
    if quick:
        return Setup(theme="romance", role="scholar", start="duanqiao", end="qingbo_gate", nick="问渠", minutes=60,
                     preference="喜欢考证异文和观察水面")
    theme = select(engine.catalogue.themes(), "选择主题", lambda t: t["displayName"])
    role = select(engine.catalogue.players(theme["themeId"]), "选择身份", lambda p: p["displayName"])
    nick = input("游客昵称 ").strip() or "访客"
    minutes = int(input("时间预算（分钟，默认60） ").strip() or "60")
    preference = input("个人偏好（可留空） ").strip()
    seed = Setup(theme=theme["themeId"], role=role["characterId"], nick=nick,
                 start="pending", minutes=minutes, preference=preference)
    place = select(places(engine, seed), "选择模拟起点", lambda p: p["displayName"])
    end = select(places(engine, seed), "选择模拟终点", lambda p: p["displayName"])
    interaction = select(["均衡", "对话", "创作", "拍照", "方言", "纯文字"], "互动偏好", str)
    return Setup.model_validate(seed.model_dump() | {"start": place["placeId"],
                                                     "end": end["placeId"], "interaction": interaction})


def print_beat(beat):
    print("\n〔模拟叙事〕" + beat.narration)
    if beat.dialogue:
        print(f"\n{beat.speaker}｜{beat.dialogue}")
    for i, text in enumerate(beat.suggestions, 1):
        print(f"{i}. {text}")
    if beat.offerTaskId:
        print(f"可选委托 {beat.offerTaskId} · /task 查看")
    print(f"〔{beat.stage}〕")


def choose_task(engine, journey, key):
    scene = engine.active(journey)
    tasks = engine.catalogue.tasks(scene.place, journey.setup.theme, journey.setup.role, scene.event)
    if key:
        return key
    if len(tasks) == 1:
        return tasks[0]["taskId"]
    return select(tasks, "选任务", lambda t: t["displayName"])["taskId"]


def status(engine, journey):
    print(f"{journey.premise.title}｜{journey.setup.nick}｜预算 {journey.setup.minutes} 分钟（模拟）")
    print(f"背景　{journey.premise.background}\n目标　{journey.premise.goal}")
    for scene in journey.scenes:
        name = engine.catalogue.db["stations"][scene.place]["displayName"]
        print(f"{name}｜{scene.latest.stage}｜{scene.latest.speaker or scene.latest.mode}"
              + (f"｜态度 {scene.latest.attitude}" if scene.latest.attitude else ""))
        for key, task in scene.tasks.items():
            print(f"  {key} {task.status}")
        for promise in scene.promises:
            print(f"  待兑现承诺 {promise}")
        for promise in scene.resolvedPromises:
            print(f"  已处理承诺 {promise}")
    print("正式事实与行程进度由 TripService 管理，本体验仅保存开发会话。")


def multiline():
    print("输入多行中文，单独输入 . 结束")
    lines = []
    while (line := input()) != ".":
        lines.append(line)
    return "\n".join(lines)


def retry(operation):
    while True:
        try:
            return operation()
        except GenerationError as exc:
            print(f"\n{exc} 未保存本次生成。")
            if input("输入 r 重试，其余返回 ").strip().lower() != "r":
                return None


def enter(engine, journey, key):
    print("正在生成景点剧情……")
    beat = retry(lambda: engine.arrive(journey, key))
    if beat is not None:
        print_beat(beat)


def play(engine, journey, path):
    print(HELP)
    while True:
        try:
            line = input("\n你 › ").strip()
            command, _, arg = line.partition(" ")
            if not command:
                continue
            if command == "/quit":
                break
            if command == "/help":
                print(HELP)
                continue
            if command == "/save":
                save(journey, path)
                print(f"已保存 {path}")
                continue
            if command == "/status":
                status(engine, journey)
                continue
            if command == "/next":
                choices = places(engine, journey.setup)
                if arg:
                    key = arg
                    if key not in {p["placeId"] for p in choices}:
                        raise ValueError("该模拟景点无可用事件。")
                else:
                    key = select(choices, "下一个模拟景点", lambda p: p["displayName"])["placeId"]
                enter(engine, journey, key)
                continue
            if command == "/stats":
                metered = [c for c in engine.calls if c.get("usage")]
                tokens = sum(c["usage"].get("total_tokens", 0) for c in metered)
                ms = sum(c.get("ms", 0) for c in engine.calls)
                print(f"本进程模型请求 {len(engine.calls)} 次｜有计量 {len(metered)} 次｜"
                      f"{tokens} tokens｜累计等待 {ms / 1000:.1f} 秒")
                continue
            if command == "/checks":
                a, b = engine.checks()
                print(f"A 素材校验通过｜{a['stations']} 驻点、{a['events']} 事件、{a['tasks']} 任务")
                print(f"B 七表发布检查｜{'通过' if b['passed'] else '存在缺口'}")
                for key in ("places", "walkEdges", "facts", "events", "endingRules"):
                    print(f"  {key} 已可用 {b['counts'][key]['usable']}")
                continue
            scene = engine.active(journey)
            if command == "/end":
                scene.closed = True
                print("当前场景已结束。使用 /next 选择模拟景点。")
            elif command == "/sources":
                for item in scene.latest.references:
                    print(item.title + "｜" + " ".join(item.sourceUrls))
            elif command == "/task":
                for task in engine.catalogue.tasks(scene.place, journey.setup.theme,
                                                     journey.setup.role, scene.event):
                    key = task["taskId"]
                    state = scene.tasks[key].status if key in scene.tasks else "可选"
                    print(f"{task['displayName']} [{key}] {state}\n"
                          f"  {task['meaning']}\n  {task['action']}")
            elif command in {"/accept", "/reject", "/complete"}:
                key = choose_task(engine, journey, arg.strip())
                feedback = input("模拟观察或文字反馈（可留空） ").strip() if command == "/complete" else None
                engine.decide(journey, key, {"/accept": "ACCEPTED", "/reject": "REFUSED",
                                            "/complete": "SIMULATED_DONE"}[command], feedback or None)
                print("开发会话已记录，未授予正式事实。")
            elif command == "/promise":
                promise = arg.strip() or input("亲自确认要记录的承诺 ").strip()
                if not 1 <= len(promise) <= 240:
                    raise ValueError("承诺须为 1～240 字。")
                if promise not in scene.promises:
                    scene.promises.append(promise)
            elif command == "/resolve":
                pending = [(s, promise) for s in journey.scenes for promise in s.promises]
                owner, promise = select(pending, "选择已兑现或撤回的承诺", lambda item: item[1])
                owner.promises.remove(promise)
                owner.resolvedPromises.append(promise)
            else:
                selected = False
                if command == "/say":
                    line = multiline()
                elif command.startswith("/"):
                    raise ValueError("命令未知。使用 /help 查看。")
                elif line.isascii() and line.isdecimal() and scene.latest.suggestions:
                    number = int(line)
                    if not 1 <= number <= len(scene.latest.suggestions):
                        raise ValueError("请选择有效的建议序号，或直接输入句子。")
                    line = scene.latest.suggestions[number - 1]
                    selected = True
                print("正在等待角色回应……")
                beat = retry(lambda: engine.speak(journey, line, selected=selected))
                if beat is not None:
                    print_beat(beat)
        except (EOFError, KeyboardInterrupt):
            print()
            break
        except (ValueError, KeyError, OSError) as exc:
            print(f"操作未完成｜{exc}")
    save(journey, path)
    print(f"已保存 {path}")


def main():
    parser = argparse.ArgumentParser(description="入景 · 西湖 AI 叙事开发体验")
    parser.add_argument("--save-file", type=Path, default=Path.home() / ".everlogue" / "a2-journey.json")
    parser.add_argument("--no-stream", action="store_true", help="等待序章生成完毕后一次显示")
    args = parser.parse_args()
    try:
        engine = JourneyFlow(Chat())
    except ValueError:
        parser.exit(2, "无法配置模型。请检查 DEEPSEEK_API_KEY 或 backend/.env 的 LLM 配置。\n")
    print("模拟驻点与任务。对话会发送给配置的模型，请用虚构身份和信息。")
    while True:
        try:
            choice = input("\n1. 开始新旅程\n2. 继续已有旅程\n3. 查看可选身份\n"
                           "4. 快速体验示例\n5. 退出\n选择 › ").strip()
            if choice == "5":
                return
            if choice == "3":
                for t in engine.catalogue.themes():
                    print(t["displayName"] + "　" + "、".join(
                        p["displayName"] for p in engine.catalogue.players(t["themeId"])))
                continue
            if choice == "2":
                if not args.save_file.is_file():
                    print("没有本地存档。")
                    continue
                journey = engine.restore(args.save_file)
                if journey.outline:
                    if not journey.scenes:
                        print(journey.prologue)
                    guided_play(engine, journey, args.save_file, retry, print_beat, multiline)
                    continue
                status(engine, journey)
                if not journey.scenes:
                    print(journey.prologue)
                    enter(engine, journey, journey.setup.start)
                elif not journey.scenes[-1].closed:
                    print_beat(journey.scenes[-1].latest)
            elif choice in {"1", "4"}:
                if args.save_file.exists() and input(
                        "本地已有存档。输入 y 允许这趟新旅程覆盖该文件 ").strip().lower() != "y":
                    continue
                setup = setup_for(engine, choice == "4")
                while True:
                    outline = retry(lambda: engine.preview(setup))
                    if outline is None:
                        break
                    print_preview(engine, outline)
                    answer = input("1 确认并生成序章　2 重新构思　3 修改需求　回车返回 ").strip()
                    if answer == "1":
                        break
                    if answer == "3":
                        setup = setup_for(engine, False)
                    elif answer != "2":
                        outline = None
                        break
                if outline is None:
                    continue
                print("正在生成序章……")
                stream = None if args.no_stream else lambda part: print(part, end="", flush=True)
                journey = retry(lambda: engine.start_confirmed(setup, outline, on_delta=stream))
                if journey is None:
                    continue
                if args.no_stream:
                    print(journey.prologue)
                print(f"\n\n《{journey.premise.title}》")
                save(journey, args.save_file)
                guided_play(engine, journey, args.save_file, retry, print_beat, multiline)
                continue
            else:
                print("请选择 1～5。")
                continue
            play(engine, journey, args.save_file)
        except (EOFError, KeyboardInterrupt):
            return
        except ValidationError:
            print("存档或输入字段无效，请检查后重试。")
        except (KeyError, ValueError, OSError) as exc:
            print(f"操作未完成｜{exc}")


if __name__ == "__main__":
    main()
