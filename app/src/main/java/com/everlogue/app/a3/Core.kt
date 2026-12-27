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

internal val JourneyVisible=compositionLocalOf { true }
internal val OpenTool = staticCompositionLocalOf<(String)->Unit> { {} }

@Composable
internal fun Core(vm:A3ViewModel, legacy:()->Unit) {
    var page by rememberSaveable { mutableStateOf("首页") }
    var opened by rememberSaveable { mutableStateOf(false) }
    var caller by remember { mutableStateOf<ToolCall?>(null) }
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
        go(if(page=="行囊" && caller?.tool=="A7") "实时旅程" else if(page=="行囊" && caller!=null) { if(caller?.trip==vm.tourId && vm.tourId.isNotEmpty()) "入景" else "旧版" } else "首页")
        caller=null
    }
    BackHandler(page!="首页") { back() }
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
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
        if(page!="旧版") key(page) {
            val scroll=rememberScrollState()
            if(page=="入景") LaunchedEffect(vm.tour?.words("phase"),vm.tour?.optInt("cursor"),vm.error) {
                if(vm.error.isNotBlank() || !vm.busy) scroll.scrollTo(0)
            }
            Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(20.dp),
                verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(page=="首页") {
                    Image(androidx.compose.ui.res.painterResource(com.everlogue.app.R.drawable.home_west_lake),
                        null,Modifier.fillMaxWidth().height(164.dp),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
                    Text("入景   Everlogue",style=MaterialTheme.typography.headlineLarge)
                    Text("西湖 · 杭州")
                    for ((name,caption) in listOf("入景" to "选择身份，规划故事","行囊" to "听景、识景与拾遗","行迹" to "重读旅程与故事卡")) {
                        ElevatedCard({go(name)},Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(name,style=MaterialTheme.typography.titleLarge)
                                Text(caption)
                            }
                        }
                    }
                    if(vm.tourId.isNotEmpty() && vm.tour?.words("phase")!="end")
                        OutlinedButton({go("入景")}){Text("继续上次体验")}
                    if(com.everlogue.app.BuildConfig.DEBUG) {
                        var debug by remember {mutableStateOf(false)}
                        TextButton({debug=!debug}){Text("开发工具")}
                        if(debug) {
                            TextButton({go("旧版")}){Text("旧版旅程与独立练习")}
                            TextButton({go("实时旅程")}){Text("A7 实时旅程")}
                            TextButton({go("联合演示")}){Text("A6 回放")}
                        }
                    }
                } else {
                    Row {
                        TextButton({caller=null;go("首页")}) { Text("首页") }
                        if(caller!=null) TextButton({back()}) { Text("返回剧情") }
                        Text(page,style=MaterialTheme.typography.headlineMedium)
                    }
                    if(page=="入景") CompositionLocalProvider(OpenTool provides ::open) { Tour(vm) }
                    else if(page=="实时旅程") Live(vm){caller=ToolCall("","","","A7");go("行囊")}
                    else if(page=="行囊") Bag(vm,caller?.takeUnless { it.tool=="A7" }) { back() } else if(page=="联合演示") Lab(vm) else History(vm)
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
