package com.everlogue.app.a3

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*
import org.json.JSONObject

internal fun cardLines(s: JSONObject, show: Boolean, writing: String): List<String> {
    val theme=s.words("theme")+" · "+s.words("role")
    return listOf("入景  Everlogue     /     独立体验",if(show) s.words("title") else s.words("story"),
        theme,if(show) s.words("stations") else "西湖",
        if(show) s.words("short") else s.words("identity"),
        writing.ifBlank { if(show) s.words("farewell") else "留一页空白，待下次入景。" },
        s.words("ended").take(10)+"    "+s.words("mode"))
}

internal fun drawJourney(lines: List<String>, photo: Bitmap?): Bitmap {
    val bitmap=Bitmap.createBitmap(1080,1440,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.drawColor(Color.rgb(250,247,238))
    val ink=Color.rgb(27,76,68)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color=ink }
    fun block(i:Int,y:Int,size:Int,linesMax:Int,room:Int) {
        val t=lines[i]
        var sz=size
        while(true) {
            val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=ink; textSize=sz.toFloat(); isFakeBoldText=i==1 }
            val l=StaticLayout.Builder.obtain(t,0,t.length,p,908)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(linesMax).build()
            if(l.height<=room || sz<=20) {
                canvas.save()
                canvas.translate(86f,y.toFloat())
                l.draw(canvas)
                canvas.restore()
                break
            }
            sz-=2
        }
    }
    block(0,72,31,1,52)
    canvas.drawRect(86f,145f,994f,149f,paint)
    block(1,183,65,2,175)
    block(2,375,37,1,58)
    block(3,452,32,2,90)
    if(photo!=null) {
        val scale=maxOf(908f/photo.width,345f/photo.height)
        val w=(908/scale).toInt().coerceIn(1,photo.width)
        val h=(345/scale).toInt().coerceIn(1,photo.height)
        val x=(photo.width-w)/2
        val y=(photo.height-h)/2
        canvas.drawBitmap(photo,Rect(x,y,x+w,y+h),Rect(86,553,994,898),paint)
    }
    block(4,if(photo==null) 610 else 930,42,4,205)
    block(5,if(photo==null) 935 else 1150,32,4,157)
    block(6,1320,28,1,65)
    return bitmap
}

@Composable
internal fun JourneyResult(vm:A3ViewModel,card:JSONObject,history:Boolean=false) {
    val unified=!history && vm.tour?.optJSONObject("card")===card
    val currentPhoto=if(unified)vm.tourPhoto else vm.cardPhoto
    val currentWriting=if(unified)vm.tourWriting else vm.cardWriting
    val s=card.optJSONObject("summary")
    if(s==null) { card.strings("recap").forEach { Text(it) }; return }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var show by remember { mutableStateOf(false) }
    var photo by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    var preview by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    Text(s.words("title"),style=MaterialTheme.typography.headlineSmall)
    Text(s.words("mode")+" · "+s.words("theme")+" · "+s.words("role"))
    if(s.words("mode").let { mode -> mode.startsWith("A6 合成演示") || mode.startsWith("A7 实时合成") }) {
        Text("互动场景 · "+s.words("stations"))
        Text(s.words("short"))
    } else if(card.words("source")=="A3_CARD") Text(s.words("short")) else {
    Text(s.words("started")+" — "+s.words("ended"))
    Text(s.words("identity"))
    Text(s.words("tagline"))
    Text("互动场景 · "+s.words("stations"))
    card.strings("recap").forEach { Text(it) }
    Text(s.words("review"))
    Text(s.words("farewell"))
    Text("尾声 · "+s.words("epilogue"))
    Text("资料 · "+s.words("sources"))
    if(s.optBoolean("fallback")) Text("含本地规则整理内容")
    }
    Button({preview=!preview}) { Text(if(preview) "收起故事卡" else "预览故事卡") }
    if(!preview) return
    Row { Checkbox(show,{show=it},enabled=!saving); Text("公开互动经历和寄语") }
    if(!history && currentPhoto!=null) Row { Checkbox(photo,{photo=it},enabled=!saving); Text("公开本次照片") }
    if(!history && currentWriting.isNotBlank()) Row { Checkbox(writing,{writing=it},enabled=!saving); Text("公开创作摘录，替换寄语") }
    Text("仅当前预览生效。已导出的图片无法撤回。")
    val trip=if(history) card.words("trip") else if(unified) vm.tourId else vm.t1?.words("tripId").orEmpty()
    val options=remember(vm.shelf.revision,trip){vm.shelf.rows("item").filter { usable(it,trip) || (it.words("trip").isBlank() && it.optBoolean("card") && it.optBoolean("local")) }}
    var choice by remember { mutableStateOf("") }
    options.forEach { row ->
        Row { Checkbox(choice==row.words("id"),{choice=if(it) row.words("id") else ""},enabled=!saving)
            Text("加入拾遗 · "+row.words("text").take(32)) }
    }
    LaunchedEffect(options,choice) {
        if(choice.isNotEmpty() && options.none { it.words("id")==choice }) choice=""
    }
    val item=options.find {it.words("id")==choice}
    val selected by key(item) { produceState<Bitmap?>(null) {
        value=withContext(Dispatchers.IO){vm.shelf.image(item)}
    } }
    val bitmap=remember(s,show,photo,writing,item,selected) {
        drawJourney(cardLines(s,show,item?.words("text") ?: if(writing) currentWriting else ""),if(item?.optBoolean("photo")==true) selected else if(photo) currentPhoto else null)
    }
    if (item?.optBoolean("photo")==true && selected==null) Text("收藏照片尚未载入或已丢失，当前仅显示文字。")
    Image(bitmap.asImageBitmap(),"故事卡预览",Modifier.fillMaxWidth())
    fun export(share:Boolean) {
        saving=true
        scope.launch {
            try {
                val uri=withContext(Dispatchers.IO) {
                    val name="Everlogue-"+UUID.randomUUID()+".png"
                    val resolver=context.contentResolver
                    val target=if(share) {
                        val file=File(File(context.cacheDir,"story-cards").apply { mkdirs() },name)
                        FileProvider.getUriForFile(context,context.packageName+".media",file)
                    } else requireNotNull(resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME,name)
                        put(MediaStore.Images.Media.MIME_TYPE,"image/png")
                        if(android.os.Build.VERSION.SDK_INT>=29) put(MediaStore.Images.Media.IS_PENDING,1)
                    }))
                    try {
                        requireNotNull(resolver.openOutputStream(target)).use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }
                        if(!share && android.os.Build.VERSION.SDK_INT>=29)
                            resolver.update(target,ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING,0) },null,null)
                        target
                    } catch(e:Exception) { resolver.delete(target,null,null); throw e }
                }
                if(share) context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
                    type="image/png"; putExtra(Intent.EXTRA_STREAM,uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },"分享故事卡"))
                notice=if(share) "已打开系统分享" else "已保存至相册"
            } catch(e:Exception) { notice="导出失败，请检查相册权限和存储空间。" }
            finally {saving=false}
        }
    }
    Row {
        Button({export(false)},enabled=!saving) { Text("保存 PNG") }
        OutlinedButton({export(true)},enabled=!saving) { Text("系统分享") }
    }
    Text(notice)
}
