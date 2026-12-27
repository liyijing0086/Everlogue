package com.everlogue.app.a3

import androidx.compose.runtime.*
import androidx.compose.material3.*
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import everlogue.trip.dynamic.DynamicSnapshot
import org.json.JSONObject
import org.json.JSONArray
import java.util.UUID

internal fun liveBody(input:JSONObject,s:DynamicSnapshot):JSONObject {
    require(input.words("run")==s.tripId)
    val tasks=JSONArray()
    if(s.changes.isNotEmpty()) s.route.forEach { stop -> stop.tasks.forEach {
        tasks.put(JSONArray(listOf(it.taskInstanceId,it.taskId,it.eventId)))
    } }
    return JSONObject(input.toString()).put("state",s.revision.stateVersion).put("plan",s.revision.planVersion)
        .put("completed",JSONArray(s.taskResults.keys.toList().sortedBy { if(it=="item_0") 0 else if(it=="item_1") 1 else 2 }))
        .put("believed","believe" in s.choices.values).put("actions",tasks)
        .put("proposal",s.changes.lastOrNull()?.proposalId.orEmpty())
}

@Composable
private fun Pick(options:List<String>,current:String,change:(String)->Unit) {
    Row { options.forEach { name -> TextButton({change(name)}){Text(if(current==name)"✓"+name else name)} } }
}

@Composable
internal fun Generate(vm:A3ViewModel,path:String,input:JSONObject,onReady:(JSONObject)->Unit) {
    var job by remember { mutableStateOf<Job?>(null) }
    var error by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    fun start() {
        if(job?.isActive==true) return
        error=""
        job=scope.launch {
            try {
                val result=withContext(Dispatchers.IO){vm.request("/a4/a7/"+path,input)}
                ensureActive()
                onReady(result)
            } catch(e:CancellationException) {throw e}
            catch(e:Exception){error="在线服务暂不可用，原进度保留。请检查 A7 服务后重试。"}
            finally {job=null}
        }
    }
    if(path!="start") LaunchedEffect(Unit){start()}
    if(error!="") Text(error)
    if(job!=null) {
        Text("正在实时生成 · "+when(path){"start"->"大纲和序章";"feedback"->"取景人回应";"card"->"旅程回顾";else->"余程剧情"})
        TextButton({job?.cancel();error="已停止等待，服务端可能继续生成"}){Text("取消等待")}
    } else Button({start()}){Text(if(path=="start") "实时规划并生成序章" else "重新获取")}
}

@Composable
internal fun Live(vm:A3ViewModel,bag:()->Unit) {
    val prefs=LocalContext.current.getSharedPreferences("a7-live",0)
    var saved by remember { mutableStateOf(prefs.getString("active",null)) }
    var role by remember {mutableStateOf("书生")}
    var theme by remember {mutableStateOf("友情")}
    var minutes by remember {mutableStateOf("90")}
    var focus by remember {mutableStateOf("留白")}
    if(saved==null) {
        Text("合成场景 · 实时求解与在线生成。身份和主题影响叙事，路线使用测试包的角色和主题。")
        Pick(listOf("友情","爱情","家国"),theme){theme=it}
        Pick(listOf("书生","画师","信使"),role){role=it}
        Pick(listOf("75","90"),minutes){minutes=it}
        Text("构图偏好")
        Pick(listOf("留白","倒影"),focus){focus=it}
        key(role,theme,minutes,focus) {
            val input=remember { JSONObject().put("role",role).put("theme",theme).put("minutes",minutes.toInt())
                .put("focus",focus).put("run",UUID.randomUUID().toString().replace("-","")) }
            Generate(vm,"start",input) {
                val raw=it.put("input",input).toString()
                prefs.edit().putString("active",raw).apply()
                saved=raw
            }
        }
    } else {
        val live=remember(saved){JSONObject(saved!!)}
        TextButton(bag){Text("行囊 · 返回后继续")}
        LabRun(vm,0,live,{
            prefs.edit().remove("active").apply()
            saved=null
        })
    }
}

@Composable
internal fun Draft(s:DynamicSnapshot) {
    val prefs=LocalContext.current.getSharedPreferences("a7-live",0)
    val name=s.tripId+"-"+s.revision.planVersion+"-"+s.currentTaskInstanceId
    var value by remember(name){mutableStateOf(prefs.getString(name,"").orEmpty())}
    OutlinedTextField(value,{value=it.take(80);prefs.edit().putString(name,value).apply()},
        label={Text("取景草稿 · 仅本机，不发送给模型")})
}
