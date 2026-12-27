package com.everlogue.app.a3

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.ui.platform.LocalContext
import androidx.room.Room
import com.everlogue.app.trip.*
import everlogue.contracts.*
import everlogue.trip.dynamic.*
import kotlinx.coroutines.launch
import org.json.JSONObject

// Only the debug asset can define a rehearsal. No production database or media access.
internal class Rehearsal(val data:JSONObject) {
    val live=data.has("run")
    var candidate=data.optJSONObject("candidate") ?: JSONObject().put("base",data.getJSONObject("base"))
    var raw=candidate.toString()
    fun bindLive(result:JSONObject) {
        require(result.getBoolean("requiresConfirmation") && result.getJSONObject("trace").strings("calls").last()=="VALID")
        val proposal=result.getJSONObject("candidate")
        val fresh=decode(proposal.getJSONObject("remainingRoute"))
        fun shape(plan:DynamicPlan)=plan.stops.map { stop ->
            stop.placeId to stop.tasks.map { it.eventId to it.taskId }
        }
        if(live) {
            require(proposal.getJSONObject("base").words("tripId")==id)
            require(fresh.stops.flatMap { it.tasks }.map { it.eventId }==listOf("event_2","testimony","event_4"))
            candidate=proposal
        } else require(shape(fresh)==shape(replacement) && proposal.getJSONObject("preview").getInt("totalMinutes")==
            candidate.getJSONObject("preview").getInt("totalMinutes"))
        replacement=fresh
        raw=proposal.toString()
    }
    val id=candidate.getJSONObject("base").getString("tripId")
    val names=data.getJSONObject("names")
    init { require(data.getString("source")=="SYNTHETIC" && (if(live) id==data.words("run") && id.matches(Regex("[a-f0-9]{32}")) else id=="repair-demo")) }
    private fun decode(route:JSONObject):DynamicPlan {
        val index=route.rows("stops").flatMap { it.rows("tasks") }.associateBy { it.getString("taskInstanceId") }
        val definitions=listOf("photo","interview").map { TaskDefinition(it,TaskType.PHOTO,allowedTagIds=setOf("lake")) }
        val ending=EndingRule("end",listOf(setOf("answer","link")))
        val result=DynamicPlan.fromRoute(id,route,definitions,ending) { _,_,key ->
            val task=index.getValue(key)
            val e=task.getString("eventId")
            val base=Instance(key,task.getString("taskId"),e)
            val trust=listOf(setOf("trusted"))
            when(e) {
                "event_0" -> base.copy(produces=setOf("seen"))
                "event_1" -> base.copy(requiresAny=listOf(setOf("seen")),choices=mapOf("believe" to setOf("trusted")))
                "event_2" -> base.copy(requiresAny=trust,produces=setOf("link"))
                "event_3" -> base.copy(requiresAny=trust,produces=setOf("witness"),excludesEventIds=setOf("testimony"))
                "testimony" -> base.copy(requiresAny=trust,produces=setOf("heard"),excludesEventIds=setOf("event_3"))
                "event_4" -> base.copy(requiresAny=listOf(setOf("trusted","heard"),setOf("trusted","witness")),produces=setOf("answer"))
                else -> null
            }
        }
        return (result as Outcome.Success).value
    }
    val plan=decode(data.getJSONObject("route")).copy(pack=PackIdentity("fixture_lake",1),revision=TripRevision(2,2))
    var replacement=if(live) plan else decode(candidate.getJSONObject("remainingRoute"))
    val verifier=RepairVerifier { p,s ->
        replacement.stops.takeIf { p.toString()==raw && s.revision==TripRevision(2,7) &&
            s.facts==setOf("seen","trusted") && "believe" in s.choices.values &&
            p.getJSONObject("preview").getInt("totalMinutes")<=30 }
    }
    fun path(stops:List<DynamicStop>)=stops.joinToString(" → "){names.getString(it.placeId)}
    fun card(s:DynamicSnapshot):JSONObject {
        val visited=(plan.stops+s.route).filter { it.stopId in s.arrivals }.distinctBy { it.placeId }
        val title=if(s.endingId!=null) "一湖两影" else "途中停笔"
        val note=when {
            "heard" in s.facts -> "我把听来的故事配上湖影，给未曾亲见的部分留白。"
            "witness" in s.facts -> "走过石桥，我把亲眼看见的水色留在信里。"
            "trusted" in s.facts -> "我选择相信同行者，尚未亲见。"
            else -> "此行在这里停笔。"
        }
        return JSONObject().put("summary",JSONObject().put("mode","A6 合成演示 · "+if(s.endingId==null)"提前结束" else "完成")
            .put("title",title).put("story","一湖两影").put("theme","友情").put("role","取景人")
            .put("stations",path(visited)).put("short",note+" 共收到 "+s.taskResults.size+" 项任务回执。")
            .put("ended",java.time.OffsetDateTime.now().toString()))
    }
}

@Composable
internal fun Lab(vm:A3ViewModel) {
    val context=LocalContext.current.applicationContext
    val prefs=remember { context.getSharedPreferences("a6-runs",0) }
    var attempt by remember { mutableIntStateOf(prefs.getInt("attempt",0)) }
    key(attempt) { LabRun(vm,attempt,null) { attempt++; prefs.edit().putInt("attempt",attempt).apply() } }
}

@Composable
internal fun LabRun(vm:A3ViewModel, attempt:Int, live:JSONObject?, restart:()->Unit) {
    val context=LocalContext.current.applicationContext
    val lab=remember { Rehearsal(live ?: JSONObject(context.assets.open("a6.json").bufferedReader().use { it.readText() })) }
    val keyId=if(live!=null) "a7-"+lab.id else "a6-"+lab.candidate.getString("proposalId")+"-"+attempt
    val prefs=context.getSharedPreferences("a7-live",0)
    val db=remember { Room.databaseBuilder(context,TripDatabase::class.java,keyId+".db").build() }
    DisposableEffect(db) { onDispose { db.close() } }
    val service=remember { PersistedDynamicTrips(RoomTripStore(db),
        MediaAssetReader { Outcome.Success(MediaAsset(it,lab.id,"PHOTO",false)) },lab.verifier) }
    val scope=rememberCoroutineScope()
    var snap by remember { mutableStateOf<DynamicSnapshot?>(null) }
    var pending by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf("") }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(started) {
        if(started || service.resumeTrip(lab.id) is Outcome.Success) {
            service.observeTrip(lab.id).collect { snap=it; busy=false }
        } else busy=false
    }
    fun run(action:suspend ()->Outcome<*>) {
        if(busy) return
        busy=true
        scope.launch {
            error=""
            when(val answer=action()) {
                is Outcome.Success -> { started=true; snap=(service.resumeTrip(lab.id) as? Outcome.Success)?.value }
                is Outcome.Failure -> error="未写入 · "+answer.detail
            }
            busy=false
        }
    }
    Text(if(live!=null)"合成 · 实时 T1/T2/T3 · Room 回执" else "合成数据 · T1/T3 录制 · T2 在线求解 · Room 实时判定")
    if(error.isNotEmpty()) Text(error)
    val s=snap
    if(s==null) {
        Text(lab.path(lab.plan.stops)+" · "+lab.data.getInt("minutes")+" 分钟")
        if(live!=null) {
            Text(live.getJSONObject("before").strings("goals").joinToString(" → "))
            TextButton(restart,enabled=!busy){Text("重新选择")}
        }
        Button({run { service.startTrip(lab.plan) }},enabled=!busy){Text("确认演示路线")}
        return
    }
    val changed=s.changes.isNotEmpty()
    Text("计划 "+s.revision.planVersion+"  ·  状态 "+s.revision.stateVersion+"  ·  回执 "+s.taskResults.size)
    val input=live?.getJSONObject("input")
    val choiceKey=keyId+"-focus"
    var chosen by remember(keyId) { mutableStateOf(prefs.getString(choiceKey,null)) }
    if(input!=null && chosen!=null) input.put("focus",chosen)
    val stage=if(s.endingId!=null)"card" else if(changed)"repair" else "before"
    var generated by remember(keyId,stage){mutableStateOf(prefs.getString(keyId+stage,null))}
    if(input!=null && stage!="before" && generated==null && (s.endingId!=null || s.capture()!=null)) {
        val request=liveBody(input,s)
        Text(if(stage=="card")"回执已保存，正在写故事卡" else "新路线已确认，只更新剩余章节")
        key(stage,s.revision) {
            Generate(vm,stage,request) {
                if(snap?.revision==s.revision) {
                    prefs.edit().putString(keyId+stage,it.toString()).apply()
                    generated=it.toString()
                }
            }
        }
        return
    }
    val b=s.capture()
    if(b==null) {
        val card=remember(s.revision){lab.card(s)}
        val summary=card.getJSONObject("summary")
        if(input!=null) {
            summary.put("theme",input.words("theme")).put("role",input.words("role"))
                .put("mode",if(s.endingId!=null)"A7 实时合成 · 完成" else "A7 实时合成 · 提前结束")
            if(s.endingId!=null) {
                val story=JSONObject(generated!!)
                summary.put("title",story.words("title")).put("short",story.words("short")+" · "+s.taskResults.size+" 项回执")
            }
        }
        Text(summary.words("title")+" · "+summary.words("mode"))
        Text(summary.words("stations"))
        Text(summary.words("short"))
        LaunchedEffect(s.revision) { vm.shelf.archive(keyId,card) }
        Text("保存至行迹 · 本机可重读")
        Button(restart){Text("重新演示，保留旧卡")}
        return
    }
    val stop=s.route.first { it.stopId==b.stop }
    val token=CommandToken("step-"+s.revision.stateVersion,b.revision)
    Text(lab.names.getString(stop.placeId)+" · "+if(b.event=="testimony") "为听闻配图" else "拍摄湖面倒影")
    if(input!=null && b.event=="event_0" && b.stop in s.arrivals) {
        Text("想把画面留给哪一部分？只发送下方选项，照片仍用测试证据。")
        if(chosen==null) {
            androidx.compose.foundation.layout.Row {
                for(option in listOf("留白","倒影")) Button({
                    prefs.edit().putString(choiceKey,option).apply()
                    chosen=option
                }) {Text("选择"+option)}
            }
            Draft(s)
            return
        }
        val replyKey=keyId+"-reply"
        var reply by remember { mutableStateOf(prefs.getString(replyKey,null)) }
        if(reply==null) {
            Generate(vm,"feedback",input) {
                if(snap?.revision==b.revision) {
                    prefs.edit().putString(replyKey,it.getString("line")).apply()
                    reply=it.getString("line")
                }
            }
            TextButton({prefs.edit().remove(choiceKey).apply();chosen=null}) { Text("重新选择构图") }
            return
        }
        Text("取景人 · "+reply)
    }
    if(pending) {
        val old=s.route.dropWhile { it.stopId!=b.stop }
        val next=lab.replacement.stops
        Text("原余程  "+lab.path(old))
        Text("新余程  "+lab.path(next))
        Text(lab.candidate.getJSONObject("preview").words("summary"))
        Text("原余程 "+lab.candidate.getJSONObject("repair").getInt("originalMinutes")+" 分钟。保留柳湾和湖亭，不新增地点。石桥摄影改为湖亭配图，听闻不能算亲见。仍有可达结局。")
        Button({run { service.confirm(lab.id,"accept-"+b.revision.stateVersion,lab.raw).also {
            if(it is Outcome.Success) {
                val writer=prefs.edit()
                prefs.all.keys.filter { name -> name.startsWith(lab.id+"-"+b.revision.planVersion+"-") }.forEach { name -> writer.remove(name) }
                writer.apply()
            }
            pending=false
        } }},enabled=!busy){Text("确认调整")}
        OutlinedButton({pending=false},enabled=!busy){Text("保留原路线")}
        return
    }
    if(s.revision==TripRevision(2,7)) {
        Button({run {
            val response=try {
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    if(input!=null) vm.request("/a4/a7/adjust",input) else vm.request("/a4/a6/adjust",JSONObject().put("base",lab.candidate.getJSONObject("base"))
                        .put("text","我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事。"))
                }
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
              catch(e:Exception) { null }
            if(response==null || runCatching { lab.bindLive(response) }.isFailure)
                Outcome.Failure(ErrorCode.INVALID_STATE,"请检查 A6 联合服务，原路线已保留")
            else service.previewRepair(lab.id,lab.raw).also { pending=it is Outcome.Success }
        }},enabled=!busy){Text("跳过下一站 · 只剩30分钟")}
    }
    when {
        b.stop !in s.arrivals -> Button({run { service.reportArrival(ArrivalCommand(token.commandId,b.trip,b.stop,ArrivalSource.MANUAL),b.revision) }},enabled=!busy){Text("模拟到站")}
        b.event=="event_1" && s.choices.isEmpty() -> Button({run { service.selectChoice(b.trip,b.stop,b.instance,"believe",token) }},enabled=!busy){Text("选择相信同行者")}
        else -> Button({run { service.submitTaskResult(InstanceCommand(b.trip,b.stop,b.instance,b.task,PhotoResult("demo-"+b.instance,"lake")),token) }},enabled=!busy){Text("提交合成照片证据")}
    }
    OutlinedButton({run { service.endEarly(b.trip,CommandToken("end-"+b.revision.stateVersion,b.revision)) }},enabled=!busy){Text("提前结束演示")}
    val text=if(input!=null && changed) JSONObject(generated!!) else lab.data.getJSONObject(if(changed)"after" else "before")
    if(input!=null) {
        val index=s.route.indexOf(stop)
        Text("本章 · "+text.strings("goals").getOrNull(index).orEmpty())
        if(s.taskResults.isNotEmpty()) Text("已记录 "+s.taskResults.size+" 项 · "+if("heard" in s.facts)"听闻和亲见分开留存" else "保留前站取景")
        Draft(s)
    }
    if(input!=null && s.route.indexOf(stop)>0) return
    Text(if(changed)"调整后的余章" else "出发时的序章")
    Text(text.words("opening"))
    Text(text.words("line"))
}
