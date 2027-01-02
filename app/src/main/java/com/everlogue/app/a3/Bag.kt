package com.everlogue.app.a3

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject

import android.speech.tts.TextToSpeech
import androidx.lifecycle.compose.LifecycleResumeEffect

internal data class Observation(val call:ToolCall,val ref:String,val image:Bitmap,val visible:String)

@Composable
internal fun Bag(vm:A3ViewModel,call:ToolCall?,independentTool:String?,back:()->Unit) {
    val scope=rememberCoroutineScope()
    var places by remember { mutableStateOf(listOf<JSONObject>()) }
    var selected by rememberSaveable { mutableStateOf(call?.tool ?: "听景") }
    val tab = independentTool ?: selected
    var place by rememberSaveable { mutableStateOf(call?.place.orEmpty()) }
    var issue by remember { mutableStateOf("") }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(retry) {
        try {
            places=withContext(Dispatchers.IO){vm.request("/a4/bag/places").rows("places")}
            if(places.none { it.words("id")==place }) place=places.first().words("id")
            issue=""
        } catch(e:Exception){issue="文化资料暂不可用，请连接联合后端"}
    }
    val tabs=listOf("听景","识景","拾遗")
    val top=ScrollToStart.current
    if (independentTool == null) {
        Banner("行囊","西湖随行    /    "+when(tab){"听景"->"听一段湖畔旧事";"识景"->"辨一处眼前风物";else->"藏一页沿途见闻"})
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
            tabs.forEachIndexed{i,t->
                val on=tab==t
                Column(Modifier.weight(1f).background(if(on)Jade else Wash,androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .clickable{selected=t;top()}.padding(vertical=13.dp),horizontalAlignment=androidx.compose.ui.Alignment.CenterHorizontally){
                    Mark(5+i,if(on)LakePaper else Jade)
                    Spacer(Modifier.height(5.dp))
                    Text(t,color=if(on)LakePaper else Jade)
                }
            }
        }
    }
    if(places.isEmpty() && issue.isEmpty())LinearProgressIndicator(Modifier.fillMaxWidth())
    if(issue.isNotEmpty()) TextButton({retry++}) { Text(issue+" · 重试") }
    val current=places.find {it.words("id")==place}
    val name=current?.words("name").orEmpty()
    var notice by remember { mutableStateOf("") }
    var confirmed by remember { mutableStateOf("") }
    fun keep(kind:String,text:String,source:String,picture:Bitmap?=null) {
        val station=if(tab=="识景" && (confirmed!=name || confirmed.isBlank())) "未确认" else name
        scope.launch {
            notice=if(vm.shelf.collect(kind,text,source,station,call?.trip.orEmpty(),picture)) "已存入拾遗" else "本地保存失败"
        }
    }
    var photo by remember { mutableStateOf<Bitmap?>(null) }
    var ref by remember { mutableStateOf("") }
    var analysis by remember { mutableStateOf<JSONObject?>(null) }
    var busy by remember { mutableStateOf(false) }
    if(tab=="识景") {
        Heading("镜中所见",20)
        Caption("识图结果仅供观察，未经地理核验。")
        PracticePhoto(busy,false) { id,img -> photo=img;ref=id;analysis=null;confirmed="";notice="" }
        photo?.let { image ->
            Image(image.asImageBitmap(),"选定照片",Modifier.fillMaxWidth().heightIn(max=270.dp))
            Button({
                busy=true
                scope.launch {
                    try {
                        val response=withContext(Dispatchers.IO) {
                            val data=java.io.ByteArrayOutputStream()
                            image.compress(Bitmap.CompressFormat.JPEG,78,data)
                            vm.request("/a4/bag/vision",JSONObject().put("authorized",true)
                                .put("jpeg",android.util.Base64.encodeToString(data.toByteArray(),2)))
                        }
                        if (photo === image) analysis=response
                    } catch(e:Exception){notice="分析失败，请重试或手动选择地点"}
                    finally {busy=false}
                }
            },enabled=!busy) { Text(if(busy) "分析中…" else "同意上传压缩照片给 AI 分析") }
        }
        analysis?.let { result ->
            val visible=result.words("visible")
            Note(visible)
            Text("候选 · "+result.strings("candidates").joinToString()+" "+result.words("reason"))
        }
        val original=call?.formal
        if(original!=null && photo!=null) {
            Button({
                if(vm.formal?.returnPicture(original,requireNotNull(photo))==true) back()
                else notice="采集版本已失效，请返回旅程"
            },enabled=!busy){Text("带回本次正式摄影草稿")}
        }
        val bound = if(call?.trip==vm.tourId && vm.tourId.isNotEmpty()) vm.tour?.optJSONObject("card")?.optJSONObject("binding") else vm.exercise?.optJSONObject("binding")
        if (call != null && call.matches(bound) && photo != null &&
            (analysis != null || bound?.words("taskType")=="PHOTO")) {
                Button({
                    if(!vm.busy && call.matches(if(call.trip==vm.tourId) vm.tour?.optJSONObject("card")?.optJSONObject("binding") else vm.exercise?.optJSONObject("binding"))) {
                        vm.observation=Observation(call,ref,requireNotNull(photo),analysis?.words("visible") ?: "仅本机照片，未经 AI 分析")
                        back()
                    } else notice="任务已变化，不能带回"
                },enabled=!busy) { Text("仅带回当前任务草稿，不提交") }
        }
    }
    var menu by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({menu=true},enabled=places.isNotEmpty()) {
            Text(if(tab=="识景") "我确认或纠正地点 · "+confirmed.ifBlank{"未选"} else "景点 · "+name)
        }
        DropdownMenu(menu,{menu=false}) {
            places.forEach { p -> DropdownMenuItem({Text(p.words("name"))},{
                place=p.words("id"); menu=false; notice=""
                if(tab=="识景") confirmed=p.words("name")
            }) }
        }
    }
    if(notice.isNotBlank()) Text(notice)
    if(tab=="拾遗") {
        var note by rememberSaveable { mutableStateOf("") }
        OutlinedTextField(note,{note=it.take(600)},modifier=Modifier.fillMaxWidth(),minLines=3,label={Text("记下旅行感悟")})
        Button({keep("感悟",note,"本人");note=""},enabled=note.isNotBlank()) { Text("仅存本机") }
        Collection(vm.shelf,name)
        return
    }
    if(tab=="识景") {
        analysis?.let { r ->
            Button({keep("识景",r.words("visible")+" · "+(if(confirmed==name) current?.words("intro").orEmpty() else ""),"AI 观察 · 用户选址，未经定位",photo)}) {
                Text("授权本机保存照片与解读至拾遗")
            }
        }
        if((confirmed!=name || confirmed.isBlank()) || name.isBlank()) return
    }
    if(current==null) return
    key(place,tab) {
        Heading(name,23)
        Text(current.words("intro"))
        val notes=current.rows("notes")
        if(tab=="听景") Reading(notes.filter{it.words("kind")!="杭州话文字"}.joinToString("。"){it.words("kind")+"。"+it.words("text")})
        var question by rememberSaveable { mutableStateOf("") }
        var answer by remember { mutableStateOf<JSONObject?>(null) }
        var waiting by remember { mutableStateOf(false) }
        val local=rememberCoroutineScope()
        val role=if(call?.trip==vm.tourId) vm.tour?.optJSONObject("card")?.words("npc").orEmpty() else vm.exercise?.words("npc").orEmpty()
        var character by remember { mutableStateOf(false) }
        if(call!=null && place==call.place && role.isNotBlank()) Row {
            Checkbox(character,{character=it}); Text("允许使用"+role+"口吻讲解")
        }
        OutlinedTextField(question,{question=it.take(240)},modifier=Modifier.fillMaxWidth(),label={Text("想了解什么？")})
        Button({
            waiting=true
            val body=JSONObject().put("place",place).put("question",question).put("character",if(character) role else "")
            local.launch {
                try {answer=withContext(Dispatchers.IO){vm.request("/a4/bag/ask",body)}}
                catch(e:Exception){answer=JSONObject().put("answer","暂时无法回答，请查阅下方资料")}
                finally {waiting=false}
            }
        },enabled=!waiting && question.isNotBlank()){Text("发送问题给 AI")}
        answer?.let {
            Note(it.words("answer"))
            it.optJSONObject("note")?.let { n ->
                Text(n.words("text")+" "+n.words("source"))
                TextButton({keep("讲解依据",n.words("text"),n.words("source"))}) { Text("仅收藏参考原文") }
            }
        }
        notes.forEach { n ->
            val text=n.words("title")+" · "+n.words("text")
            HorizontalDivider(color=Rule)
            Stamp(n.words("kind"))
            Text(text)
            Row {
                var source by remember { mutableStateOf(false) }
                TextButton({source=!source}){Text("来源")}
                TextButton({keep(n.words("kind"),text,n.words("source"))}){Text("收藏至拾遗")}
                if(source) Text(n.words("status")+" "+n.words("source"))
            }
        }
    }
}

@Composable
private fun Reading(text:String) {
    val ctx=LocalContext.current
    var engine by remember { mutableStateOf<TextToSpeech?>(null) }
    var ready by remember { mutableStateOf(false) }
    var offset by remember { mutableIntStateOf(0) }
    var session by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(text) {
        val t=TextToSpeech(ctx.applicationContext) { status ->
            ready=status==TextToSpeech.SUCCESS && (engine?.setLanguage(java.util.Locale.CHINA) ?: -1)>=0
        }
        engine=t
        onPauseOrDispose { session++;ready=false;engine=null;t.stop();t.shutdown() }
    }
    fun play(start:Int) {
        val id=++session
        val t=engine ?: return
        t.setOnUtteranceProgressListener(object:android.speech.tts.UtteranceProgressListener() {
            override fun onStart(u:String) {}
            override fun onDone(u:String) {if(id==session) offset=0}
            override fun onError(u:String) {if(id==session) ready=false}
            override fun onRangeStart(u:String,a:Int,b:Int,f:Int) {if(id==session) offset=start+a}
        })
        if(t.speak(text.drop(start),TextToSpeech.QUEUE_FLUSH,null,id.toString())<0) ready=false
    }
    if(ready) Row {
        TextButton({play(0)}){Text("重播")}
        TextButton({session++;engine?.stop()}){Text("暂停")}
        TextButton({play(offset)}){Text("继续")}
        TextButton({session++;engine?.stop();offset=0}){Text("停止")}
    } else Text("系统中文朗读暂不可用，可阅读文字。")
    Text("杭州话仅展示文字释义。")
}
