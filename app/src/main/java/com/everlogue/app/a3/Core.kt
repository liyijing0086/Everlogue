package com.everlogue.app.a3

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.*
import org.json.JSONObject

internal data class ToolCall(val binding:String, val place:String, val trip:String, val tool:String, val formal:Capture?=null)

internal fun ToolCall.matches(current: JSONObject?): Boolean {
    if (current == null || binding.isBlank() || tool != "识景") return false
    return trip.isNotBlank() && current.words("tripId") == trip &&
        current.words("placeId") == place && current.toString() == binding
}

internal fun nextPlace(route:List<String>, now:String?, visited:Int?):String? {
    if (visited != null) return route.getOrNull(visited)
    if (now == null) return route.firstOrNull()
    val index = route.indexOf(now)
    return if (index < 0 || route.lastIndexOf(now) != index) null else route.getOrNull(index+1)
}

// Save identifiers and the captured revision only. Photos and evidence stay with their owner.
private val callerSaver = androidx.compose.runtime.saveable.listSaver<ToolCall?, Any>(
    save = { call ->
        if (call == null) emptyList() else buildList {
            add(call.binding); add(call.place); add(call.trip); add(call.tool)
            call.formal?.let {
                add(it.revision.planVersion); add(it.revision.stateVersion)
                add(it.stop); add(it.instance); add(it.task); add(it.event)
            }
        }
    },
    restore = { values ->
        val formal = if (values.size == 10) Capture(values[2] as String,
            everlogue.trip.dynamic.TripRevision(values[4] as Long, values[5] as Long),
            values[6] as String, values[7] as String, values[8] as String, values[9] as String) else null
        ToolCall(values[0] as String, values[1] as String, values[2] as String, values[3] as String, formal)
    }
)

internal val JourneyVisible=compositionLocalOf { true }
internal val OpenTool = staticCompositionLocalOf<(String)->Unit> { {} }

@Composable
internal fun Core(vm:A3ViewModel, legacy:()->Unit) {
    var page by rememberSaveable { mutableStateOf("首页") }
    var coverIntroDone by rememberSaveable { mutableStateOf(false) }
    var setupGeneration by rememberSaveable { mutableIntStateOf(0) }
    var opened by rememberSaveable { mutableStateOf(false) }
    var independentTool by rememberSaveable { mutableStateOf<String?>(null) }
    var caller by rememberSaveable(stateSaver = callerSaver) { mutableStateOf<ToolCall?>(null) }
    fun go(name:String) {
        if(name=="旧版") opened=true
        page=name
    }
    fun open(tool:String) {
        if(page=="入景") {
            val binding=vm.tour?.optJSONObject("card")?.optJSONObject("binding")
            caller=ToolCall(binding?.toString().orEmpty(),binding?.words("placeId").orEmpty(),vm.tourId,tool)
            go("行囊")
            return
        }
        vm.formal?.let { trip ->
            val s=trip.snapshot.value ?: return
            val place=s.route.find { it.stopId==s.currentStopId }?.placeId ?: return
            caller=ToolCall("",place,s.tripId,tool,s.capture())
            go("行囊")
            return
        }
        val b=vm.exercise?.optJSONObject("binding")?.takeIf { vm.t1?.words("tripId")==it.words("tripId") }
        val location=b?.words("placeId") ?: vm.snapshot?.strings("visited")?.lastOrNull().orEmpty()
        caller=ToolCall(b?.toString().orEmpty(),location,vm.t1?.words("tripId") ?: vm.snapshot?.words("token").orEmpty(),tool)
        go("行囊")
    }
    fun back() {
        if (page == "行囊" && caller == null && independentTool != null) {
            independentTool = null
            return
        }
        go(if(page=="行囊" && caller?.tool=="A7") "实时旅程" else if(page=="行囊" && caller!=null) { if(caller?.trip==vm.tourId && vm.tourId.isNotEmpty()) "入景" else "旧版" } else "首页")
        caller=null
    }
    BackHandler(page!="首页") { back() }
    val holder=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val activity=LocalContext.current as? android.app.Activity
    val window=activity?.window
    // 用户要求每次重新打开都从首页开始；旋转属于配置变化，仍保留当前页面。
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        val host=activity
        if(host!=null && !host.isChangingConfigurations && !host.isFinishing){
            page="首页"
        }
    }
    SideEffect {
        if(window!=null) androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
            .isAppearanceLightStatusBars=true
    }
    LakeTheme {
    val standalone = page == "行囊" && caller == null
    val landing = standalone && independentTool == null
    val setupChrome = page == "入景" && vm.tour == null && vm.tourId.isEmpty() && vm.tourMenu != null
    val storyPlay = page == "入景" && vm.tour?.optString("phase") == "play" && vm.tour?.optJSONObject("adjustment") == null
    AnimatedContent(
        targetState = page,
        modifier = Modifier.fillMaxSize(),
        transitionSpec = {
            fadeIn(tween(EverlogueMotion.pageEnterMs, easing = EverlogueMotion.standard)) togetherWith
                fadeOut(tween(EverlogueMotion.pageEnterMs, easing = EverlogueMotion.standard))
        },
        label = "pageBackground"
    ) { bgPage ->
        val bgLanding = bgPage == "行囊" && caller == null && independentTool == null
        Box(Modifier.fillMaxSize().background(if (bgLanding) BagPaper else LakePaper)) {
            if (bgPage == "首页") LakeImage(com.everlogue.app.R.drawable.cover_west_lake, Modifier.matchParentSize())
        }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
        // Keep the active composition and its task draft while covering it with another module.
        if(opened) androidx.compose.ui.layout.Layout(content={
            Column {
                Row {
                    TextButton({go("首页")}) { Text("首页") }
                    TextButton({open("听景")}) { Text("行囊") }
                    TextButton({go("行迹")}) { Text("行迹") }
                    val demo=vm.snapshot
                    val route=vm.t1?.strings("placeIdsInOrder") ?: demo?.rows("route")?.map{it.words("id")}.orEmpty()
                    val now=vm.exercise?.optJSONObject("binding")?.words("placeId")
                    val next=if(vm.exercise?.optBoolean("end")==true || demo?.optJSONObject("recap")!=null) null
                        else nextPlace(route,now,demo?.strings("visited")?.size)
                    vm.catalog?.rows("places")?.find { it.words("id")==next }?.let { MapButton(it.words("name")) }
                }
                CompositionLocalProvider(OpenTool provides ::open, JourneyVisible provides (page=="旧版")) {
                    vm.formal?.let { FormalPanel(it,vm) } ?: A3Screen(vm,legacy)
                }
            }
        }) { children,c ->
            val child=children.first().measure(c)
            layout(child.width,child.height) { if(page=="旧版") child.place(0,0) }
        }
        if(page!="旧版") {
            Column(Modifier.fillMaxSize()){
                val nav=page=="首页" || standalone || page=="行迹"
                Box(Modifier.weight(1f)){
                    key(page){
                        val enter=rememberPageEnter(page!="首页" || coverIntroDone)
                        Box(Modifier.fillMaxSize().graphicsLayer {
                            alpha=enter.value
                            translationY=(1f-enter.value)*EverlogueMotion.contentRiseDp.dp.toPx()
                        }){
                            if(page=="首页") LakeHome(
                                vm,
                                playIntro = !coverIntroDone,
                                onIntroStarted = { coverIntroDone = true }
                            ){dest->
                                if(dest=="入景" && vm.tourId.isEmpty()) {
                                    holder.removeState("入景")
                                    setupGeneration++
                                }
                                go(dest)
                            } else if (landing) {
                                BagLanding { independentTool = it }
                            } else holder.SaveableStateProvider(when {
                                standalone -> "独立工具/$independentTool"
                                page == "行囊" -> "工具"+caller?.tool+caller?.trip+caller?.place
                                else -> page
                            }) {
                                BoxWithConstraints(Modifier.fillMaxSize()) {
                                val pageHeight = maxHeight
                                val pageWidth = maxWidth
                                val scroll=rememberScrollState()
                                val scope=rememberCoroutineScope()
                                val top:()->Unit={scope.launch{scroll.scrollTo(0)};Unit}
                                if(page=="入景") LaunchedEffect(vm.tour?.words("phase"),vm.tour?.optInt("cursor"),vm.error,vm.tour?.optJSONObject("adjustment")!=null) {
                                    if(vm.error.isNotBlank() || !vm.busy) scroll.scrollTo(0)
                                }
                                Column(Modifier.fillMaxSize()){
                                    if((!nav || standalone) && !setupChrome && !storyPlay) Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                                        PressIconButton({back()},modifier=Modifier.semantics{contentDescription="返回"}){Mark(3,Jade)}
                                        PressTextButton({back()},contentPadding=PaddingValues(horizontal=4.dp)){
                                            Text(if(standalone)"返回行囊" else if(caller!=null)"返回剧情" else "返回首页",color=Jade,fontSize=14.sp)
                                        }
                                        Spacer(Modifier.weight(1f))
                                        Caption(if(page=="入景")"入 景  /  西 湖" else independentTool ?: page)
                                        Spacer(Modifier.width(12.dp))
                                    }
                                    if(vm.busy && page=="入景" && scroll.value>0) LinearProgressIndicator(Modifier.fillMaxWidth())
                                    CompositionLocalProvider(SetupPageHeight provides pageHeight,SetupPageWidth provides pageWidth,ScrollToStart provides top,OpenTool provides ::open){
                                        Column(if(storyPlay) Modifier.fillMaxSize()
                                            else Modifier.fillMaxSize().verticalScroll(scroll).padding(horizontal=SetupSidePadding,vertical=14.dp),
                                            verticalArrangement=if(storyPlay) Arrangement.Top
                                            else Arrangement.spacedBy(if(setupChrome) 0.dp else 13.dp)){
                                            when(page){
                                                "入景"->key(setupGeneration){Tour(vm){back()}}
                                                "实时旅程"->Live(vm){caller=ToolCall("","","","A7");go("行囊")}
                                                "行囊"->Bag(vm,caller?.takeUnless{it.tool=="A7"},independentTool){back()}
                                                "联合演示"->Lab(vm)
                                                else->History(vm)
                                            }
                                            if(!setupChrome && !storyPlay) Spacer(Modifier.height(12.dp))
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }
                if(nav)LakeNav(page){independentTool=null;caller=null;go(it)}
            }
        }
    }
    }
}

@Composable
private fun MapButton(name:String) {
    val ctx=LocalContext.current
    TextButton({
        val uri=android.net.Uri.parse("geo:0,0?q="+android.net.Uri.encode(mapQuery(name)))
        runCatching { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW,uri)) }
            .onFailure { android.widget.Toast.makeText(ctx,"无可用地图，请自行核对地点",1).show() }
    }) { Text("地图搜 · "+name) }
}

internal fun mapQuery(name:String)="杭州 西湖景区 "+name.trim()
