package com.everlogue.app.a3

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.json.JSONObject
import androidx.activity.compose.BackHandler

@Composable
internal fun Tour(vm:A3ViewModel, exit:()->Unit={}) {
    val current=vm.tour
    val forms=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    var step by rememberSaveable{mutableIntStateOf(0)}
    val top=ScrollToStart.current
    BackHandler(current==null && step>0 && !vm.busy && vm.tourId.isEmpty()){step--;top()}
    val storyPlay=current?.words("phase")=="play" && current?.optJSONObject("adjustment")==null
    if(!storyPlay){
        if(vm.busy) { LinearProgressIndicator(Modifier.fillMaxWidth());Caption(when(vm.lakeAction){
            "start","retry","accept"->"正在为你续写故事…"
            "plan"->"正在安排路线…"
            "adjust"->"正在调整余程…"
            "chat"->"对方正在回应…"
            "finish"->"正在整理旅程回顾…"
            "task"->"正在处理本次互动…"
            else->"正在读取旅程…"
        }) }
        if(vm.error.isNotBlank()) {
            Note(if("DATA_NOT_READY" in vm.error)"正式景区资料尚未发布，请选择实时体验。" else vm.error,LakeSeal)
            if(vm.canRetry) Button({vm.retry()}){Text("重试")}
            if(vm.tourId.isNotEmpty()) {
                TextButton({vm.operate("resume")}){Text("重新读取进度")}
                TextButton({vm.leaveTour()}){Text("放弃本次体验，重新规划")}
            }
        }
    }
    if(current==null) {
        if(vm.tourId.isNotEmpty()) {
            LaunchedEffect(vm.tourId,vm.busy) {if(!vm.busy && vm.error.isBlank()) vm.operate("resume")}
            return
        }
        val menu=vm.tourMenu
        if(menu==null) {
            LaunchedEffect(vm.busy){if(!vm.busy && vm.error.isBlank()) vm.loadTours()}
            if(!vm.busy) TextButton({vm.loadTours()}){ Text("加载游玩选项") }
            return
        }
        forms.SaveableStateProvider("form"){
            SetupLeaves(vm,menu,step,{step=it;top()},exit)
        }
        return
    }
    if(!storyPlay) Caption("西湖   /   实时体验 · 模拟路程",Jade)
    when(current.words("phase")) {
        "preview" -> {
            val points=current.strings("route")
            Banner(points.firstOrNull().orEmpty()+"之行","路线预览    /    "+points.size+" 站 · 约 "+current.optInt("minutes")+" 分钟")
            RouteList(points)
            HorizontalDivider()
            Heading("沿途互动",19)
            current.strings("tasks").forEachIndexed{i,t->Caption("第 "+(i+1)+" 项     "+t)}
            Primary("确认路线，生成序章",!vm.busy){vm.operate("start")}
            TextButton({vm.leaveTour();step=2},enabled=!vm.busy){Text("修改需求")}
            BackHandler(!vm.busy){vm.leaveTour();step=2}
        }
        "repair" -> {
            Text("路线已更新，原有经历已保留。余章尚未生成。")
            Button({vm.operate("retry")},enabled=!vm.busy){Text("重新生成余章")}
        }
        "end" -> {
            TextButton({vm.leaveTour();forms.removeState("form");step=0},enabled=!vm.busy){Text("开启新旅程")}
            JourneyResult(vm,current.getJSONObject("card"))
        }
        "play" -> {
            val card=current.getJSONObject("card")
            val adjust=current.optJSONObject("adjustment")
            if(adjust!=null) {
                Banner("调整余下行程","剩余 "+adjust.optInt("previous")+" 分钟  →  "+adjust.optInt("minutes")+" 分钟")
                val before=adjust.strings("before")
                val after=adjust.strings("after")
                Caption("原路线   "+before.joinToString(" → "))
                RouteList(after)
                Note("保留   "+before.intersect(after.toSet()).joinToString()+"\n跳过   "+adjust.strings("removed").joinToString())
                Caption("移除互动 · "+adjust.strings("drop").joinToString())
                Caption("补充互动 · "+adjust.strings("add").joinToString())
                when(adjust.words("storyEnding")) {
                    "keeps" -> Note("当前故事结局仍可达成，接受调整后会保留。")
                    "regenerate" -> Note("当前结局依赖被跳过的内容；接受调整后会重写后续故事与结局。")
                }
                Caption("已完成的互动会保留，转述不能替代亲见。")
                Primary("确认调整",!vm.busy){vm.operate("accept")}
                TextButton({vm.operate("decline")},enabled=!vm.busy){Text("保留原路线")}
                BackHandler(!vm.busy){vm.operate("decline")}
                return
            }
            StoryStage(vm,current,card,exit)
        }
    }
}

private fun storyLines(raw:String):List<String>{
    if(raw.isBlank())return emptyList()
    return raw.replace("\r","")
        .split(Regex("(?<=[。！？!?])|\\n+"))
        .map{it.trim()}.filter{it.isNotEmpty()}
}

@Composable
private fun StoryLine(text:String,animate:Boolean,muted:Boolean=false){
    val alpha=remember{Animatable(if(animate)0f else 1f)}
    LaunchedEffect(text,animate){
        if(animate){
            alpha.snapTo(0f)
            alpha.animateTo(1f,tween(380,easing=EverlogueMotion.ink))
        }else alpha.snapTo(1f)
    }
    Text(text,Modifier.graphicsLayer{
        this.alpha=alpha.value
        translationY=(1f-alpha.value)*6.dp.toPx()
    },fontFamily=FontFamily.Serif,
        fontSize=if(muted)15.sp else 17.sp,
        lineHeight=if(muted)25.sp else 29.sp,
        letterSpacing=.4.sp,
        color=if(muted)Stone else LakeInk,
        fontStyle=if(muted)FontStyle.Italic else FontStyle.Normal)
}
