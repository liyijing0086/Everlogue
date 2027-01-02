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

import android.content.Context
import java.io.File
import java.util.UUID

internal fun archiveEntry(id:String,card:JSONObject):JSONObject {
    val summary=card.getJSONObject("summary")
    return JSONObject().put("version",1).put("trip",id).put("source",if(summary.words("mode").let { mode -> mode.startsWith("A6 合成演示") || mode.startsWith("A7 实时合成") }) "A6_DEMO" else if(summary.words("mode").startsWith("A3.5")) "A3_CARD" else "A4_TEST")
        .put("summary",JSONObject(summary.toString())).put("recap",card.optJSONArray("recap"))
}

internal fun usable(row:JSONObject,trip:String)=trip.isNotBlank() && row.words("trip")==trip &&
    row.optBoolean("card") && row.optBoolean("local")

internal fun readShelfEntry(key:String,raw:Any?):JSONObject? = runCatching {
    val row=JSONObject(raw as String)
    require(row.optInt("version")==1 && row.optLong("created")>0)
    when (key.substringBefore(':')) {
        "trip" -> {
            require(row.words("trip").isNotBlank() && key=="trip:"+row.words("trip"))
            require(row.optJSONObject("summary") != null)
        }
        "item" -> {
            require(row.optBoolean("local") && key=="item:"+UUID.fromString(row.getString("id")))
        }
        else -> error("unsupported entry")
    }
    row
}.getOrNull()

internal class Shelf(private val context:Context) {
    private val prefs=context.getSharedPreferences("a5-private-v1",0)
    var revision by mutableIntStateOf(0)
    fun rows(prefix:String):List<JSONObject> {
        return prefs.all.filterKeys{it.startsWith(prefix+":")}.mapNotNull { (key,raw) ->
            readShelfEntry(key,raw)
        }.sortedByDescending {it.optLong("created")}
    }
    @Synchronized
    fun archive(id:String,card:JSONObject, durable:Boolean = false): Boolean {
        if (id.isBlank()) return false
        val key = "trip:$id"
        val old = prefs.all[key]
        if (old != null && readShelfEntry(key, old) == null) return false
        val raw = old as? String ?: archiveEntry(id,card).put("created",System.currentTimeMillis()).toString()
        if (!durable) {
            if (old == null) {
                prefs.edit().putString(key, raw).apply()
                revision++
            }
            return true
        }
        // SharedPreferences may update RAM even when a disk commit fails.
        // Force retries to flush the same entry before clearing the active trip.
        val saved = prefs.edit().putString(key, raw)
            .putString("archiveWrite", UUID.randomUUID().toString()).commit()
        if (saved) revision++
        return saved
    }
    fun demo(model:JSONObject,catalog:JSONObject?) {
        val recap=model.getJSONObject("recap")
        val setup=model.getJSONObject("setup")
        val role=catalog?.rows("roles")?.find { it.words("id")==setup.words("role") }
        val theme=catalog?.rows("themes")?.find { it.words("themeId")==setup.words("theme") }
        val stations=model.strings("visited").joinToString("、") { id ->
            catalog?.rows("places")?.find { it.words("id")==id }?.words("name") ?: id
        }
        val summary=JSONObject().put("mode","A3.5 演示 · 仅故事卡")
            .put("title",recap.words("cardTitle")).put("story",model.words("title"))
            .put("role",role?.words("name") ?: setup.words("role"))
            .put("theme",theme?.words("displayName") ?: setup.words("theme"))
            .put("short",recap.words("cardText")).put("stations",stations)
            .put("ended",java.time.OffsetDateTime.now().toString())
        archive(model.getString("token"),JSONObject().put("summary",summary))
    }
    private fun file(id:String)=File(context.filesDir,"a5-"+UUID.fromString(id)+".jpg")
    suspend fun collect(kind:String,text:String,source:String,station:String,trip:String,image:Bitmap?):Boolean {
        val id=UUID.randomUUID().toString()
        val entry=JSONObject().put("id",id).put("kind",kind).put("text",text).put("source",source)
            .put("place",station).put("trip",trip).put("photo",image!=null).put("local",true)
            .put("version",1).put("created",System.currentTimeMillis())
        return withContext(NonCancellable+Dispatchers.IO) {
            runCatching {
                if(image!=null) file(id).outputStream().use { check(image.compress(Bitmap.CompressFormat.JPEG,86,it)) }
                check(prefs.edit().putString("item:"+id,entry.toString()).commit())
                withContext(Dispatchers.Main){revision++}
                true
            }.getOrElse {file(id).delete();false}
        }
    }
    fun image(item:JSONObject?)=if(item?.optBoolean("photo")==true)
        runCatching {android.graphics.BitmapFactory.decodeFile(file(item.getString("id")).path)}.getOrNull() else null
    fun consent(row:JSONObject,allow:Boolean) {
        val key="item:"+row.getString("id")
        if(prefs.contains(key)) {
            prefs.edit().putString(key,row.put("card",allow).toString()).apply()
            revision++
        }
    }
    fun remove(row:JSONObject) {
        val id=row.words("id")
        if(id.isEmpty()) prefs.edit().remove("trip:"+row.getString("trip")).apply()
        else {
            prefs.edit().remove("item:"+id).apply()
            if(row.optBoolean("photo")) file(id).delete()
        }
        revision++
    }
}

@Composable
internal fun Collection(shelf:Shelf,place:String) {
    val rows=remember(shelf.revision){shelf.rows("item")}
    var filter by remember { mutableStateOf("") }
    Heading("收藏   /   "+rows.size,20)
    if(rows.isEmpty())Caption("你收藏的照片和文字会留在这本手记里。")
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        (listOf("","本站")+rows.map{it.words("kind")}.distinct()).forEach { f ->
            FilterChip(filter==f,{filter=f},{Text(f.ifEmpty{"全部"})})
        }
    }
    rows.filter { filter=="" || filter==it.words("kind") || filter=="本站" && it.words("place")==place }
        .forEach { r -> key(r.words("id")) {
            var more by remember { mutableStateOf(false) }
            HorizontalDivider(color=Rule)
              Column(Modifier.fillMaxWidth().clickable{more=!more}.padding(vertical=10.dp)){
                  Caption(r.words("place")+"    /    "+r.words("kind"),LakeSeal)
                  if(!more)Text(r.words("text"),maxLines=2,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
              }
            if(more) {
                Text(java.text.DateFormat.getDateTimeInstance().format(java.util.Date(r.getLong("created")))+" · 仅本机")
                Text(r.words("text")+"\n"+r.words("source"))
                val picture by produceState<Bitmap?>(null) {value=withContext(Dispatchers.IO){shelf.image(r)}}
                picture?.let { Image(it.asImageBitmap(),"收藏照片",Modifier.height(180.dp)) }
                if(r.optBoolean("photo") && picture==null) Text("照片未载入，已保留文字")
                Row {Checkbox(r.optBoolean("card"),{shelf.consent(r,it)});Text("允许选入故事卡，分享另选") }
                Remove(shelf,r)
            }
        } }
}

@Composable
private fun Remove(shelf:Shelf,r:JSONObject) {
    var confirm by remember { mutableStateOf(false) }
    TextButton({if(confirm) shelf.remove(r) else confirm=true}) {Text(if(confirm) "确认删除本机记录" else "删除")}
}

@Composable
internal fun History(vm:A3ViewModel) {
    vm.formal?.let { trip ->
        val live by trip.snapshot.collectAsState()
        live?.let { Text("已确认旅程 · "+it.phase+" · 已记录任务 "+it.taskResults.size+" · "+(it.endingId ?: "暂无正式结局")) }
    }
    val shelf=vm.shelf
    val rows=remember(shelf.revision){shelf.rows("trip")}
    var selected by rememberSaveable { mutableStateOf("") }
    val row=rows.find {it.words("trip")==selected}
    val top=ScrollToStart.current
    LaunchedEffect(selected){top()}
    if(row==null) {
        Banner("行迹","我的手记    /    "+rows.size+" 段旅程",com.everlogue.app.R.drawable.home_west_lake)
        var category by rememberSaveable { mutableStateOf("全部") }
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            listOf("全部","独立测试","合成演示","仅故事卡").forEach { kind ->
                FilterChip(category==kind,{category=kind},{Text(kind)})
            }
        }
        if(vm.t1!=null && vm.exercise?.optBoolean("end")==false) Text("独立测试进行中 · 从首页继续")
        if(rows.isEmpty()) {
            Image(androidx.compose.ui.res.painterResource(com.everlogue.app.R.drawable.home_boat),null,Modifier.fillMaxWidth().height(140.dp))
            Heading("等一段湖上往事",20)
            Caption("旅程结束后，回顾和故事卡会留在这里。")
        }
        rows.filter {
            category=="全部" || (category=="仅故事卡" && it.words("source")=="A3_CARD") ||
                (category=="合成演示" && it.optJSONObject("summary")?.words("mode")?.let { mode -> mode.startsWith("A6 合成演示") || mode.startsWith("A7 实时合成") }==true) ||
                (category=="独立测试" && it.words("source")=="A4_TEST" && !it.getJSONObject("summary").words("mode").let { mode -> mode.startsWith("A6 合成演示") || mode.startsWith("A7 实时合成") })
        }.forEach { r ->
            val s=r.getJSONObject("summary")
            val date=s.words("ended").take(10)
            Row(Modifier.fillMaxWidth().clickable{selected=r.getString("trip")}.padding(vertical=11.dp)){
                Column(Modifier.width(67.dp)){
                    Heading(date.takeLast(2),27)
                    Caption(date.take(7).replace("-","."))
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Caption(s.words("theme")+"    ·    "+s.words("role"),LakeSeal)
                    Heading(s.words("title"),19)
                    Caption(s.words("stations"))
                }
                Mark(4,Stone)
            }
            HorizontalDivider(color=Rule)
        }
        return
    }
    BackHandler {selected=""}
    TextButton({selected=""}){Text("全部旅程")}
    Caption("本机手记   /   体验记录")
    key(selected) { JourneyResult(vm,row,true) }
    Remove(shelf,row)
}
