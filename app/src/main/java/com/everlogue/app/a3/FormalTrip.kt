package com.everlogue.app.a3

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Modifier
import everlogue.contracts.*
import everlogue.trip.dynamic.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.util.UUID

internal data class Capture(val trip:String, val revision:TripRevision, val stop:String,
    val instance:String, val task:String, val event:String)

internal fun DynamicSnapshot.capture():Capture? {
    if(phase!=Phase.ACTIVE) return null
    val stop=route.singleOrNull { it.stopId==currentStopId } ?: return null
    val task=stop.tasks.singleOrNull { it.taskInstanceId==currentTaskInstanceId } ?: return null
    return Capture(tripId,revision,stop.stopId,task.taskInstanceId,task.taskId,task.eventId)
}

internal fun adjustmentBody(binding:Capture,pack:PackIdentity)=JSONObject()
    .put("base",JSONObject().put("tripId",binding.trip).put("schemaVersion","p0.4-draft")
        .put("scenePackId",pack.scenePackId).put("scenePackVersion",pack.scenePackVersion)
        .put("planVersion",binding.revision.planVersion).put("stateVersion",binding.revision.stateVersion))
    .put("text","我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事。")

internal data class PhotoSubmission(val binding:Capture,val asset:String,val tag:String,
    val commandId:String=UUID.randomUUID().toString())

internal data class Proposal(val base:TripRevision,val json:String,val places:List<String>,
    val summary:String,val command:String=UUID.randomUUID().toString())

// This projection never accepts an A4 receipt or writes facts. Only the observed service owns state.
internal interface RegisteredPhotos {
    fun tags(taskId:String):Map<String,String>
    suspend fun register(binding:Capture,bitmap:android.graphics.Bitmap):String?
}

internal class FormalTrip(private val service:DynamicTripService, scope:CoroutineScope,
                          val photos:RegisteredPhotos?=null, val pack:PackIdentity?=null) {
    private val draft=MutableStateFlow<Pair<Capture,android.graphics.Bitmap>?>(null)
    val picture=draft.asStateFlow()
    fun returnPicture(b:Capture,image:android.graphics.Bitmap):Boolean {
        if(snapshot.value?.capture()!=b || photos?.tags(b.task).isNullOrEmpty()) return false
        draft.value=b to image
        return true
    }
    fun discard() { draft.value=null }

    private val lock=Mutex()
    private val message=MutableStateFlow("")
    private val pending=MutableStateFlow<Proposal?>(null)
    val notice=message.asStateFlow()
    val preview=pending.asStateFlow()
    val snapshot=service.observeTrip().onEach { fresh ->
        if(draft.value?.first!=fresh.capture()) discard()
        if(pending.value?.base!=fresh.revision) pending.value=null
    }.stateIn(scope,SharingStarted.Eagerly,null)

    private suspend fun execute(action:suspend ()->Outcome<*>) {
        if(!lock.tryLock()) return
        try {
            message.value="已提交，等待判定"
            message.value=when(val result=action()) {
                is Outcome.Success -> "服务已受理，以最新快照为准"
                is Outcome.Failure -> when(result.detail) {
                    "STALE_VERSION" -> "版本已失效，请按最新路线重新操作"
                    "COMMAND_CONFLICT" -> "命令编号与原载荷冲突"
                    else -> "操作未通过 · "+result.code.name
                }
            }
        } finally {lock.unlock()}
    }

    suspend fun submit(photo:PhotoSubmission)=execute {
        val b=photo.binding
        service.submitTaskResult(InstanceCommand(b.trip,b.stop,b.instance,b.task,
            PhotoResult(photo.asset,photo.tag)),CommandToken(photo.commandId,b.revision))
    }

    suspend fun arrive(binding:Capture,command:ArrivalCommand)=execute {
        require(command.tripId==binding.trip && command.stopId==binding.stop)
        service.reportArrival(command,binding.revision)
    }

    suspend fun choose(b:Capture,choice:String,id:String)=execute {
        service.selectChoice(b.trip,b.stop,b.instance,choice,CommandToken(id,b.revision))
    }

    suspend fun inspect(json:String)=execute {
        pending.value=null
        val before=service.observeTrip().first()
        val result=service.previewRepair(json)
        if(result is Outcome.Success && before.revision==service.observeTrip().first().revision) {
            pending.value=Proposal(before.revision,json,result.value,
                JSONObject(json).optJSONObject("preview")?.words("summary").orEmpty())
        }
        result
    }
    suspend fun finish(b:Capture)=execute {
        service.endEarly(CommandToken(UUID.randomUUID().toString(),b.revision))
    }
    fun decline() { pending.value=null }
    suspend fun accept(p:Proposal)=execute {
        if(pending.value!=p) Outcome.Failure(ErrorCode.INVALID_STATE,"STALE_VERSION")
        else service.confirm(p.command,p.json).also { pending.value=null }
    }
}

@Composable
internal fun FormalPanel(trip:FormalTrip,vm:A3ViewModel) {
    val state by trip.snapshot.collectAsState()
    val proposal by trip.preview.collectAsState()
    val notice by trip.notice.collectAsState()
    val scope=rememberCoroutineScope()
    val s=state ?: return
    val current=s.capture()
    Column(Modifier.verticalScroll(rememberScrollState())) {
        Text("旅程 "+s.phase+" · "+s.revision.planVersion+"/"+s.revision.stateVersion)
        Text("目标 "+(s.route.find {it.stopId==s.currentStopId}?.placeId ?: "无"))
        Text("已确认任务 "+s.taskResults.keys.joinToString())
        current?.let { Text("当前 "+it.task+" · "+it.instance) }
        val open=OpenTool.current
        val pic by trip.picture.collectAsState()
        val registry=trip.photos
        if(current!=null && registry!=null && registry.tags(current.task).isNotEmpty()) {
            key(current,pic) {
                var sending by remember {mutableStateOf(false)}
                var retry by remember {mutableStateOf<PhotoSubmission?>(null)}
                var problem by remember {mutableStateOf("")}
                Button({open("识景")},enabled=!sending){ Text("调用识景") }
                pic?.takeIf {it.first==current}?.let { pair ->
                    Text("自选标签仅表达取景意图，登记本趟照片后提交。")
                    registry.tags(current.task).forEach { (tag,label) ->
                        Button({
                            sending=true
                            scope.launch {
                                try {
                                    val command=retry ?: PhotoSubmission(current,
                                        requireNotNull(registry.register(current,pair.second)),tag)
                                    retry=command
                                    if(trip.picture.value===pair) trip.submit(command)
                                } catch(e:java.io.IOException) {problem="传输失败，请重试"}
                                catch(e:IllegalArgumentException) {problem="照片未登记"}
                                finally {sending=false}
                            }
                        },enabled=!sending && (retry==null || retry?.tag==tag)) { Text("授权登记并提交 · "+label) }
                    }
                    TextButton({trip.discard()},enabled=!sending){ Text("放弃草稿") }
                    Text(problem)
                }
            }
        } else if(current!=null) Text("此任务暂未接入正式提交，练习结果不能替代")
        if(current!=null) {
            val pack=trip.pack
            if(pack!=null && proposal==null) key(current) {
                var status by remember { mutableStateOf("") }
                var loading by remember { mutableStateOf(false) }
                Button({
                    loading=true
                    scope.launch {
                        try {
                            val body=adjustmentBody(current,pack)
                            val response=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                                vm.request("/a4/v2/adjust",body)
                            }
                            check(response.getBoolean("requiresConfirmation"))
                            if(trip.snapshot.value?.capture()==current)
                                trip.inspect(response.getJSONObject("candidate").toString())
                        } catch(e:kotlinx.coroutines.CancellationException) {throw e}
                        catch(e:Exception) {status="未得到可用候选，保留原路线"}
                        finally {loading=false}
                    }
                },enabled=!loading){Text("跳过下一站，余程缩至30分钟")}
                Text(status)
            }
            var confirm by remember(current){ mutableStateOf(false) }
            TextButton({confirm=true}){Text("提前结束旅程")}
            if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("确认提前结束？")},
                confirmButton={TextButton({confirm=false;scope.launch { trip.finish(current) }}){Text("确认结束")}})
        }
        Text(notice)
        proposal?.takeIf { it.base==s.revision }?.let { p ->
            Text("原路线 "+s.route.dropWhile { it.stopId!=s.currentStopId }.joinToString(" → "){it.placeId})
            Text("拟调整 "+p.places.joinToString(" → "))
            Text(p.summary)
            val old=s.route.dropWhile { it.stopId!=s.currentStopId }.map { it.placeId }.toSet()
            val next=p.places.toSet()
            Text("增加 "+(next-old).joinToString()+" · 移除 "+(old-next).joinToString()+" · 保留 "+(old intersect next).joinToString())
            JSONObject(p.json).optJSONObject("repair")?.let { detail ->
                Text("原余程 "+detail.optInt("originalMinutes")+" 分钟 · 补偿 "+detail.rows("changes").count { it.words("kind")=="SUBSTITUTE" }+" 项")
            }
            Text("确认后旧草稿失效，已确认选择保留。补偿以服务回执为准。")
            Button({scope.launch { trip.accept(p) }}) {Text("确认调整余程")}
            TextButton({trip.decline()}) {Text("保留原路线")}
        }
    }
}
