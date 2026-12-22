"""Guided terminal menus for a confirmed development journey."""
from backend.agents.journey import DONE
from backend.agents.journey_plan import request_kind
from backend.agents.journey_types import TaskInput
from backend.agents.narrative import save


def print_preview(engine, outline):
    print(f"\n《{outline.premise.title}》")
    print(f"{outline.premise.background}\n个人目标　{outline.premise.goal}")
    print(f"情感方向　{outline.premise.emotion}")
    print(f"体验预算 {outline.budget} 分钟｜模拟站序及内容时长，步行时间待核")
    for i, stop in enumerate(outline.stops, 1):
        d = engine.stop_display(stop)
        print(f"{i}. {d['place']}｜{d['npc']}｜约 {d['minutes']} 分钟｜{d['task']}")
        print("   " + d["goal"])


def show_guide(guide):
    print(f"\n互动任务｜{guide['title']} 〔{guide['status']}〕")
    print("目标　" + guide["goal"])
    print("缘由　" + guide["why"])
    print("1. " + guide["steps"])
    print("2. 用这些细节检验你的理解　" + "、".join(guide["observe"]))
    print("3. 提交　" + guide["output"])
    for phrase in guide["phrases"]:
        print("   短句　" + phrase["dialectText"] + "｜" + phrase["mandarinMeaning"])
    if guide["phrases"]:
        print("   录音可转写。当前只核对文本含义，无法评杭州话口音。")
    print("A 接受　R 拒绝" + ("　M 更换任务" if guide["alternate"] else "") + "　也可以继续聊天")


def show_recap(recap):
    label = "完整开发旅程回顾" if recap.kind == "COMPLETE_DEMO_RECAP" else "提前结束的旅程回顾"
    print(f"\n〔{label} · 尚无正式结局〕\n{recap.story}")
    if recap.record:
        print("行程记录")
        for line in recap.record:
            print("  " + line)
    print(f"\n故事卡｜{recap.cardTitle}\n{recap.cardText}")


def show_summary(engine, journey):
    s = engine.summary(journey, journey.scenes[-1])
    print(f"\n{s['place']}｜{s['stage']}｜{s['exchanges']} 次交流")
    for title, update in s["completed"]:
        print(f"已提交 {title}｜交流所得　{update}")
    if not s["completed"]:
        print("本站没有完成的互动任务。")
    if s["unfinished"] or s["promises"]:
        print("未了　" + "、".join(s["unfinished"] + s["promises"]))
    if s["next"]:
        print(f"下一站建议　{s['next']['place']}｜{s['next']['goal']}")
    else:
        print("剩余大纲没有下一站。")


def adjust(engine, journey, request):
    kind, value = request
    if kind == "chat":
        print("留在本站。直接输入想说的话。")
        return
    revision = engine.revision(journey, kind, value)
    print(f"\n调整预览｜{revision.reason}（开发模拟）")
    for stop in revision.remaining:
        d = engine.stop_display(stop)
        print(f"  {d['place']}｜{d['task']}｜内容约 {stop.minutes} 分钟")
    if not revision.remaining:
        print("本站之后进入旅程回顾。")
    if input("输入 Y 确认，回车取消 ").strip().lower() == "y":
        engine.apply_revision(journey, revision)
        if kind == "text" and journey.scenes and not journey.scenes[-1].closed:
            scene, _, task = engine.plan_task(journey)
            if task["taskType"] == "PHOTO" and (task["taskId"] not in scene.tasks
                    or scene.tasks[task["taskId"]].status == "ACCEPTED"):
                engine.decide(journey, task["taskId"], "REFUSED")
                print("本站已记录不拍照。可以用 A 接受文字替代，再用 S 提交。")
        print("已调整后续站点，本站及历史经历仍可查看。")
    else:
        print("已取消调整。")


def guided_play(engine, journey, path, retry, print_beat, multiline):
    def arrive():
        i = len(journey.scenes)
        if i >= len(journey.itinerary):
            return False
        stop = journey.itinerary[i]
        print(f"\n正在进入 {engine.stop_display(stop)['place']}（模拟）……")
        beat = retry(lambda: engine.arrive(journey, stop.place))
        if beat is None:
            return False
        print_beat(beat)
        if beat.offerTaskId:
            show_guide(engine.guide(journey))
        save(journey, path)
        return True

    if journey.recap:
        show_recap(journey.recap)
        return
    if not journey.scenes:
        arrive()
    elif not journey.scenes[-1].closed:
        print_beat(journey.scenes[-1].latest)
        if journey.scenes[-1].turns or journey.scenes[-1].opening.offerTaskId:
            show_guide(engine.guide(journey))

    while not journey.recap:
        print("\n直接输入文字聊天｜T 任务　S 提交　N 继续旅程　J 调整　F 结束回顾　Q 保存退出")
        try:
            line = input("你 › ").strip()
            action = line.lower()
            if action in {"q", "/quit"}:
                break
            if not line:
                continue
            if action == "/save":
                save(journey, path)
                print("已保存。")
                continue
            if action in {"j", "/adjust"}:
                line = input("可以说「我只剩30分钟了」「我不想去下一站」「我不想拍照」 ").strip()
            request = request_kind(line)
            if request is not None:
                adjust(engine, journey, request)
                save(journey, path)
                continue
            if action in {"j", "/adjust"}:
                print("未识别调整需求，可直接写上述句式。")
                continue
            if action in {"f", "/finish"}:
                if input("输入 Y 结束旅程并生成回顾 ").strip().lower() != "y":
                    continue
                recap = retry(lambda: engine.finish(journey))
                if recap:
                    show_recap(recap)
                continue
            if action in {"n", "/next"}:
                if journey.scenes and not journey.scenes[-1].closed:
                    show_summary(engine, journey)
                    scene = journey.scenes[-1]
                    done = any(t.status in DONE for t in scene.tasks.values())
                    if not done and input("任务尚未完成。输入 Y 确认跳过，回车继续本站 ").strip().lower() != "y":
                        continue
                    engine.close_station(journey, omit=not done)
                    save(journey, path)
                if len(journey.scenes) < len(journey.itinerary):
                    arrive()
                else:
                    recap = retry(lambda: engine.finish(journey))
                    if recap:
                        show_recap(recap)
                continue
            if action == "/checks":
                a, b = engine.checks()
                print(f"A 素材 {a['stations']} 站，B 正式发布{'通过' if b['passed'] else '有缺口'}")
                continue
            scene = engine.active(journey)
            guide = engine.guide(journey)
            key = guide["taskId"]
            if action in {"t", "/task"}:
                show_guide(guide)
            elif action in {"a", "r", "/accept", "/reject"}:
                accept = action in {"a", "/accept"}
                if accept and guide["type"] == "PHOTO" and journey.revisions and journey.revisions[-1].textOnly:
                    print("本站将使用文字替代。")
                engine.decide(journey, key, "ACCEPTED" if accept else "REFUSED")
                show_guide(engine.guide(journey))
            elif action == "m":
                engine.switch_task(journey)
                show_guide(engine.guide(journey))
            elif action in {"s", "/submit"}:
                earlier_no_photo = journey.revisions and journey.revisions[-1].textOnly
                media = (guide["type"] in {"DIALECT", "DIALECT_TEXT"}
                         or guide["type"] == "PHOTO" and not earlier_no_photo)
                mode = input("1 文字　2 上传获准的本地媒体 ") if media else "1"
                if mode.strip() not in {"1", "2"}:
                    continue
                channel = ("photo" if guide["type"] == "PHOTO" else "audio") if mode.strip() == "2" else "text"
                value = (input("仅使用你有权发送的文件。输入路径即确认上传，回车取消 ").strip().strip('"')
                         if channel != "text" else input("提交你的创作、观察或理解（1～1200 字） ").strip())
                if not value:
                    continue
                result = retry(lambda: engine.submit(journey, TaskInput(channel=channel, content=value)))
                if result:
                    print_beat(scene.latest)
                    print("开发互动已记录。" if result.achieved else "仍可补充后重新提交。")
                    if result.achieved:
                        show_summary(engine, journey)
            elif action == "/status":
                show_summary(engine, journey)
            elif action == "/sources":
                for record in scene.opening.references:
                    print(record.title + "｜" + " ".join(record.sourceUrls))
            elif action == "/stats":
                print(f"本进程请求 {len(engine.calls)} 次")
            elif action == "/promise":
                promise = input("亲自确认要记录的承诺 ").strip()
                if 1 <= len(promise) <= 240 and promise not in scene.promises:
                    scene.promises.append(promise)
            else:
                text = multiline() if action == "/say" else line
                selected = text.isascii() and text.isdecimal() and bool(scene.latest.suggestions)
                if selected:
                    index = int(text) - 1
                    if not 0 <= index < len(scene.latest.suggestions):
                        raise ValueError("请选择有效建议，或直接输入内容。")
                    text = scene.latest.suggestions[index]
                if guide["type"] == "DIALOGUE" and guide["status"] == "ACCEPTED":
                    try:
                        result = retry(lambda: engine.submit(journey, TaskInput(content=text)))
                    except ValueError:
                        # A greeting can still be an ordinary conversation, without completing the task.
                        pass
                    else:
                        if result:
                            print_beat(scene.latest)
                            if result.achieved:
                                show_summary(engine, journey)
                            save(journey, path)
                        continue
                beat = retry(lambda: engine.speak(journey, text, selected=selected))
                if beat:
                    print_beat(beat)
                    guide = engine.guide(journey)
                    if guide["status"] == "OFFERED" and (len(scene.turns) == 1 or beat.offerTaskId):
                        show_guide(guide)
            save(journey, path)
        except (EOFError, KeyboardInterrupt):
            break
        except (ValueError, KeyError, OSError) as exc:
            print(f"操作未完成｜{exc}")
    save(journey, path)
    print(f"已保存 {path}")
