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
import androidx.compose.ui.unit.dp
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
        s.words("ended").take(10)+"    西湖  ·  体验手记")
}

internal fun drawJourney(lines: List<String>, photo: Bitmap?, landscape:Bitmap?=null): Bitmap {
    val bitmap=Bitmap.createBitmap(1080,1440,Bitmap.Config.ARGB_8888)
    val canvas=Canvas(bitmap)
    canvas.drawColor(Color.rgb(250,247,238))
    val ink=Color.rgb(27,76,68)
    val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { color=ink }
    fun block(i:Int,y:Int,size:Int,linesMax:Int,room:Int) {
        val t=lines[i]
        var sz=size
        while(true) {
            val p=TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color=ink; textSize=sz.toFloat(); isFakeBoldText=i==1; if(i==1 || i==5) typeface=android.graphics.Typeface.SERIF }
            val l=StaticLayout.Builder.obtain(t,0,t.length,p,908)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false)
                .setEllipsize(TextUtils.TruncateAt.END).setMaxLines(linesMax).build()
            if((l.height<=room && l.getEllipsisCount(l.lineCount-1)==0) || sz<=25) {
                canvas.save()
                canvas.translate(86f,y.toFloat())
                l.draw(canvas)
                canvas.restore()
                break
            }
            sz-=2
        }
    }
    val picture=photo ?: landscape
    if(picture!=null){
        val scale=maxOf(1080f/picture.width,470f/picture.height)
        val w=(1080/scale).toInt().coerceIn(1,picture.width)
        val h=(470/scale).toInt().coerceIn(1,picture.height)
        val x=(picture.width-w)/2
        val y=if(photo==null)((picture.height-h)*.35f).toInt() else (picture.height-h)/2
        canvas.drawBitmap(picture,Rect(x,y,x+w,y+h),Rect(0,0,1080,470),paint)
        paint.shader=android.graphics.LinearGradient(0f,290f,0f,470f,Color.TRANSPARENT,Color.rgb(250,247,238),android.graphics.Shader.TileMode.CLAMP)
        canvas.drawRect(0f,290f,1080f,470f,paint)
        paint.shader=null
    }
    paint.color=Color.rgb(162,63,46)
    canvas.drawRoundRect(923f,64f,1001f,213f,8f,8f,paint)
    paint.color=Color.WHITE
    paint.textSize=48f
    canvas.drawText("入",938f,127f,paint)
    canvas.drawText("景",938f,186f,paint)
    block(0,414,29,1,50)
    block(1,490,67,2,170)
    block(2,672,36,1,54)
    block(3,739,31,2,90)
    paint.color=ink
    canvas.drawRect(86f,850f,994f,852f,paint)
    block(4,880,40,4,202)
    block(5,1110,35,4,176)
    block(6,1330,29,1,56)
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
    Banner(s.words("title"),s.words("theme")+"  /  "+s.words("role"))
    Caption(s.words("ended").take(10)+"   ·   体验回顾")
    if(s.words("mode").let { mode -> mode.startsWith("A6 合成演示") || mode.startsWith("A7 实时合成") }) {
        Text("互动场景 · "+s.words("stations"))
        Text(s.words("short"))
    } else if(card.words("source")=="A3_CARD") Text(s.words("short")) else {
    Heading("一路所见",20)
    Text(s.words("identity"))
    Text(s.words("tagline"))
    Text("互动场景 · "+s.words("stations"))
    card.strings("recap").forEach { Text(it) }
    Text(s.words("review"))
    if (s.words("endingTitle").isNotBlank()) {
        Text((if (s.optBoolean("endingMet")) "故事结局 · " else "故事结局未达成 · ") + s.words("endingTitle"))
    }
    Note(s.words("farewell"))
    Text("尾声 · "+s.words("epilogue"))
    var sources by remember {mutableStateOf(false)}
    TextButton({sources=!sources}){Text("查看资料来源")}
    if(sources) Caption(s.words("sources"))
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
    val landscape=remember{android.graphics.BitmapFactory.decodeResource(context.resources,com.everlogue.app.R.drawable.role_west_lake,android.graphics.BitmapFactory.Options().apply{inSampleSize=2})}
    val bitmap=remember(s,show,photo,writing,item,selected,currentPhoto,currentWriting) {
        drawJourney(cardLines(s,show,item?.words("text") ?: if(writing) currentWriting else ""),if(item?.optBoolean("photo")==true) selected else if(photo) currentPhoto else null,landscape)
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
