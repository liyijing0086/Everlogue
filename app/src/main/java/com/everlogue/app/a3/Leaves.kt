package com.everlogue.app.a3

import android.os.SystemClock
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.everlogue.app.R
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin
import org.json.JSONObject

internal val SetupPageHeight = compositionLocalOf { 0.dp }
internal val SetupPageWidth = compositionLocalOf { 0.dp }
internal val SetupSidePadding = 21.dp
internal val SetupContentMaxWidth = 600.dp

internal data class ThemeSeed(
    val id: String,
    val name: String,
    val art: Int,
    val token: Int,
    val quote: String,
    val crop: Float,
    val focusY: Float
)

internal val ThemeSeeds = listOf(
    ThemeSeed("romance", "湖上有情", R.drawable.theme_romance, R.drawable.theme_umbrella,
        "断桥忽逢一场雨，\n你会把伞借给谁？", .50f, .50f),
    ThemeSeed("friendship", "山水知音", R.drawable.theme_friendship, R.drawable.theme_qin,
        "若有人听懂你的弦外之音，\n你愿为他再奏一曲吗？", .72f, .64f),
    ThemeSeed("patriotism", "山河有志", R.drawable.theme_patriotism, R.drawable.theme_letter,
        "若有一封信能穿越百年，\n你想写给谁？", .82f, .60f)
)

internal fun themeSeed(id: String): ThemeSeed? = ThemeSeeds.firstOrNull { it.id == id }

/** 三景共用的可移动宽度。插值前后左右宽度之和始终为 1。 */
internal object ThemeSpread {
    fun widths(position: Float, count: Int): FloatArray {
        if (count <= 0) return FloatArray(0)
        if (count == 1) return floatArrayOf(1f)
        val p = position.coerceIn(0f, (count - 1).toFloat())
        val low = floor(p).toInt()
        val high = ceil(p).toInt().coerceAtMost(count - 1)
        val t = (p - low).coerceIn(0f, 1f)
        val a = config(low, count)
        val b = config(high, count)
        return FloatArray(count) { a[it] + (b[it] - a[it]) * t }
    }

    private fun config(selected: Int, count: Int): FloatArray {
        if (count <= 1) return floatArrayOf(if (count == 1) 1f else 0f)
        val other = (1f - EverlogueMotion.themeSelectedFraction) / (count - 1)
        return FloatArray(count) {
            if (it == selected) EverlogueMotion.themeSelectedFraction else other
        }
    }

    fun selectedness(width: Float, count: Int): Float {
        if (count <= 1) return if (count == 1) 1f else 0f
        val other = (1f - EverlogueMotion.themeSelectedFraction) / (count - 1)
        val range = EverlogueMotion.themeSelectedFraction - other
        return if (range <= 0f) 1f else ((width - other) / range).coerceIn(0f, 1f)
    }
}

private data class ThemeView(
    val id: String,
    val name: String,
    val seed: ThemeSeed,
    val roles: List<JSONObject>
)

@Composable internal fun Options(values:List<String>,selected:String,choose:(String)->Unit) {
    val cols=if(values.size==5)3 else values.size.coerceIn(1,4)
    Column(verticalArrangement=Arrangement.spacedBy(5.dp)){
        values.chunked(cols).forEach { chunk->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                chunk.forEach { value->
                    val on=value==selected
                    Box(Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).background(if(on)Jade else Wash)
                        .clickable{choose(value)}.heightIn(min=48.dp).padding(4.dp),contentAlignment=Alignment.Center){
                        Text(value,fontSize=14.sp,lineHeight=20.sp,color=if(on)LakePaper else Jade,textAlign=TextAlign.Center)
                    }
                }
                repeat(cols-chunk.size){Spacer(Modifier.weight(1f))}
            }
        }
    }
}

@Composable private fun Point(label:String,value:String,all:List<String>,select:(String)->Unit){
    var menu by remember {mutableStateOf(false)}
    Box{
        Row(Modifier.fillMaxWidth().clickable{menu=true}.heightIn(min=54.dp),verticalAlignment=Alignment.CenterVertically){
            Caption(label);Spacer(Modifier.width(22.dp));Text(value,Modifier.weight(1f),fontWeight=FontWeight.Medium);Mark(4,Stone)
        }
        DropdownMenu(menu,{menu=false}){
            all.forEach{v-> DropdownMenuItem({Text(v,color=if(v==value)LakeSeal else LakeInk)},{select(v);menu=false})}
        }
    }
    HorizontalDivider(color=Rule)
}
private fun identity(id:String)=when(id){
    "scholar"->"携一卷旧札，追问传说的来处。"
    "painter"->"以山水为纸，收集湖上的明暗与远近。"
    "messenger"->"替人带一句话，也替人守住一句话。"
    "su_shi"->"从堤上望去，诗意与民生同在。"
    "bai_suzhen"->"以传说中人的眼睛，重看桥上的相逢。"
    "yue_fei"->"循旧迹自问，何为心中山河。"
    else->"从这个身份出发，听西湖讲述往事。"
}

@Composable
internal fun SetupLeaves(vm:A3ViewModel,menu:JSONObject,step:Int,next:(Int)->Unit,exit:()->Unit){
    val themes=remember(menu){
        val rows=menu.rows("themes")
        ThemeSeeds.mapNotNull { seed ->
            rows.firstOrNull { it.words("id")==seed.id }?.let { row ->
                ThemeView(seed.id,row.words("name").ifBlank { seed.name },seed,row.rows("roles"))
            }
        }
    }
    val themeIds=themes.map{it.id}
    var themeId by rememberSaveable { mutableStateOf(themes.firstOrNull()?.id.orEmpty()) }
    LaunchedEffect(themeIds){
        if(themeIds.isNotEmpty() && themeId !in themeIds) themeId=themeIds.first()
    }
    val activeTheme=themes.find{it.id==themeId} ?: themes.firstOrNull()
    val roles=activeTheme?.roles.orEmpty()
    var role by rememberSaveable { mutableStateOf(roles.firstOrNull()?.words("name").orEmpty()) }
    val currentRole=roles.find{it.words("name")==role} ?: roles.firstOrNull()
    val roleName=currentRole?.words("name").orEmpty()
    // 主题变更时丢弃不适用的身份；进入身份页时若仍为空，才回到该主题的首个可用身份。
    LaunchedEffect(themeId,roles,step){
        if(roles.none{it.words("name")==role}){
            role=when {
                roles.isEmpty()->""
                step>0->roles.first().words("name")
                else->""
            }
        }
    }
    val points=currentRole?.rows("places").orEmpty()
    val names=points.map{it.words("name")}
    var start by rememberSaveable(themeId,roleName){mutableStateOf(names.firstOrNull().orEmpty())}
    var end by rememberSaveable(themeId,roleName){mutableStateOf(
        if("雷峰塔" in names && names.firstOrNull()!="雷峰塔") "雷峰塔" else names.lastOrNull().orEmpty()
    )}
    var hour by rememberSaveable{mutableStateOf("9时")}
    var minutes by rememberSaveable{mutableStateOf("90分钟")}
    var preference by rememberSaveable{mutableStateOf(listOf("故事","摄影","对话","阅读","创作").random())}
    var formal by rememberSaveable{mutableStateOf(false)}
    var variant by remember{mutableStateOf(java.util.UUID.randomUUID().toString().replace("-",""))}
    var pendingReroll by rememberSaveable{mutableStateOf(false)}
    LaunchedEffect(themeId,roleName,pendingReroll,names){
        if(pendingReroll){
            val usable=names.filter{it.isNotBlank()}
            if(usable.size>=2){
                val pick=usable.shuffled()
                start=pick[0]
                end=pick[1]
            }
            pendingReroll=false
        }
    }
    val reroll:()->Unit={
        val candidates=themes.filter{theme->theme.roles.any{it.rows("places").size>=3}}
        val theme=candidates.randomOrNull()
        val pickedRole=theme?.roles?.filter{it.rows("places").size>=3}?.randomOrNull()
        if(theme!=null && pickedRole!=null){
            themeId=theme.id
            role=pickedRole.words("name")
            preference=listOf("故事","摄影","对话","阅读","创作").random()
            minutes=if(pickedRole.rows("places").size<4)"36分钟" else listOf("75分钟","90分钟").random()
            formal=false
            variant=java.util.UUID.randomUUID().toString().replace("-","")
            pendingReroll=true
            next(0)
        }
    }
    Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.TopCenter){
    Column(Modifier.widthIn(max=SetupContentMaxWidth).fillMaxWidth()){
        SetupHeader(step,backEnabled = step==0 || !vm.busy, back = {
            if(step==0) exit() else if(!vm.busy) next(step-1)
        }, reroll = { if(!vm.busy) reroll() })
        Spacer(Modifier.height(4.dp))
        val reducedStep=rememberReducedMotion()
        val stepAlpha=remember{Animatable(1f)}
        var previousStep by remember{mutableIntStateOf(step)}
        LaunchedEffect(step){
            if(step!=previousStep){
                previousStep=step
                if(reducedStep) stepAlpha.snapTo(1f)
                else{
                    stepAlpha.snapTo(0f)
                    stepAlpha.animateTo(1f,tween(220,easing=EverlogueMotion.ink))
                }
            }
        }
        Box(Modifier.fillMaxWidth().graphicsLayer{
            alpha=stepAlpha.value
            translationY=(1f-stepAlpha.value)*EverlogueMotion.contentRiseDp.dp.toPx()
        }){
        if(step==0){
            ThemeStep(
                vm=vm,
                themes=themes,
                activeTheme=activeTheme,
                roles=roles,
                onTheme={id->
                    if(id!=themeId && themes.any{it.id==id}) themeId=id
                },
                onNext={
                    if(roles.isNotEmpty()){
                        if(roles.none{it.words("name")==role}) role=roles.first().words("name")
                        next(1)
                    }
                }
            )
        }else if(step==1){
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(13.dp)){
                Heading("选择你的身份",24)
                if(roles.isEmpty() || currentRole==null){
                    Note("这个主题暂未开放可选身份，请返回选择其他主题。",LakeSeal)
                }else{
                    val id=currentRole.words("id")
                    Box(Modifier.fillMaxWidth().height(284.dp).clip(RoundedCornerShape(12.dp))){
                        LakeImage(R.drawable.role_west_lake,Modifier.matchParentSize(),Alignment.CenterEnd)
                        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(LakePaper,Color.Transparent))))
                        if(id=="painter" || id=="messenger"){
                            Image(painterResource(if(id=="painter")R.drawable.role_painter else R.drawable.role_traveler),
                                null,Modifier.align(Alignment.BottomEnd).fillMaxHeight().fillMaxWidth(.69f))
                        }else Image(painterResource(R.drawable.home_boat),null,Modifier.align(Alignment.BottomEnd).padding(22.dp).width(130.dp))
                        Column(Modifier.padding(18.dp)){
                            Stamp(activeTheme?.name.orEmpty())
                            Spacer(Modifier.height(12.dp))
                            Crossfade(roleName,label="role"){Text(it.toCharArray().joinToString("\n"),fontSize=30.sp,lineHeight=39.sp,color=LakeInk,fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold)}
                        }
                    }
                    Text(identity(id))
                    Options(roles.map{it.words("name")},roleName){role=it}
                    Primary("下一步 · 游玩需求",!vm.busy){
                        role=currentRole.words("name")
                        next(2)
                    }
                }
            }
        }else{
            Column(Modifier.fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(13.dp)){
                Heading("安排这趟旅程",24)
                if(activeTheme==null || currentRole==null){
                    Note("当前主题没有可用的身份资料，请返回重新选择。",LakeSeal)
                }else{
                    val who=currentRole
                    Caption(activeTheme.name+"   /   "+who.words("name"),LakeSeal)
                    if(names.isEmpty()){
                        Note("这个身份暂无可用景点，请返回选择其他身份。",LakeSeal)
                    }else{
                        Point("起点",start,names){start=it}
                        Point("终点",end,names){end=it}
                        if(start==end) Caption("请选择不同的起点和终点",LakeSeal)
                        Caption("出发时间")
                        Options(listOf("9时","11时","14时","16时"),hour){hour=it}
                        Caption("可用时长")
                        Options(listOf("36分钟","75分钟","90分钟"),minutes){minutes=it}
                        if(!formal){
                            Caption("体验偏好")
                            Options(listOf("故事","摄影","对话","阅读","创作"),preference){preference=it}
                            if(names.size<4)Caption(if(names.size<3)"这个身份暂不支持测试路线，请返回选择其他身份。" else "当前身份仅支持 36 分钟短程。",LakeSeal)
                        }
                        Options(listOf("实时体验","正式景区"),if(formal)"正式景区" else "实时体验"){formal=it=="正式景区"}
                        Caption(if(formal)"仅使用已发布的景区数据。" else "测试体验使用模拟路程与用时，不用于实地导航。")
                        Primary(if(formal)"检查正式路线" else "规划行程",
                            !vm.busy && start!=end && start in names && end in names &&
                                (formal || names.size >= (if(minutes=="36分钟")3 else 4))){
                            val q=JSONObject().put("theme",activeTheme.id).put("role",who.words("id"))
                                .put("start",points[names.indexOf(start)].words("id")).put("end",points[names.indexOf(end)].words("id"))
                                .put("hour",hour.removeSuffix("时").toInt()).put("minutes",minutes.removeSuffix("分钟").toInt()).put("preference",preference)
                            if(formal)vm.officialPreview(q) else vm.operate("plan",setup=q.put("variant",variant))
                        }
                        if(formal)vm.official?.let{Text("正式候选 · "+it.strings("placeIdsInOrder").joinToString(" → ")+"，等待正式确认服务")}
                    }
                }
            }
        }
        }
        if(step>0){
            Spacer(Modifier.height(4.dp))
            PressTextButton({ if(!vm.busy) next(step-1) },enabled=!vm.busy){Text("上一步")}
        }
    }
    }
}

@Composable
private fun SetupHeader(step:Int,backEnabled:Boolean,back:()->Unit,reroll:()->Unit){
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp),verticalAlignment=Alignment.CenterVertically){
        PressIconButton(back,enabled=backEnabled,modifier=Modifier.semantics{contentDescription="返回"}){Mark(3,Jade)}
        Text("新建旅程",fontFamily=FontFamily.Serif,fontSize=18.sp,lineHeight=26.sp,
            fontWeight=FontWeight.Medium,color=Jade,letterSpacing=1.sp)
        Spacer(Modifier.weight(1f))
        TextButton({reroll()},contentPadding=PaddingValues(horizontal=6.dp)){
            Text("换个故事",color=Jade,fontSize=13.sp)
        }
        Text("0${step+1} / 03",fontFamily=FontFamily.Serif,fontStyle=FontStyle.Italic,
            fontSize=15.sp,lineHeight=22.sp,color=LakeInk)
    }
}

@Composable
private fun ThemeStep(
    vm:A3ViewModel,
    themes:List<ThemeView>,
    activeTheme:ThemeView?,
    roles:List<JSONObject>,
    onTheme:(String)->Unit,
    onNext:()->Unit
){
    val pageHeight=SetupPageHeight.current
    val pageWidth=SetupPageWidth.current
    val screenHeight=LocalConfiguration.current.screenHeightDp.dp
    val fontScale=LocalDensity.current.fontScale
    val fullPageWidth=if(pageWidth>0.dp) pageWidth else LocalConfiguration.current.screenWidthDp.dp
    val contentWidth=minOf(
        (fullPageWidth-2*SetupSidePadding).coerceAtLeast(0.dp),
        SetupContentMaxWidth
    )
    val tokenHeight=(contentWidth*.29f)/(120f/72f)
    val fixedHeight=
        maxOf(48.dp,(26f*fontScale).dp)+4.dp+
        (contentWidth*.54f/3f)+4.dp+
        (20f*fontScale).dp+6.dp+
        maxOf(tokenHeight,(52f*fontScale).dp)+8.dp+10.dp+
        maxOf(54.dp,(20f*fontScale+16f).dp)+28.dp+
        if(roles.isEmpty()) (26f*fontScale).dp else 0.dp
    val availableHeight=if(pageHeight>0.dp) pageHeight else (screenHeight-72.dp).coerceAtLeast(0.dp)
    val artHeight=minOf(
        screenHeight*EverlogueMotion.themeScrollFraction,
        availableHeight-fixedHeight
    ).coerceAtLeast(240.dp)
    Column(Modifier.fillMaxWidth()){
        ThemeTitleArt()
        Spacer(Modifier.height(4.dp))
        Caption("轻触画卷，展开一段西湖往事。")
        Spacer(Modifier.height(6.dp))
        if(themes.isEmpty()){
            Note("主题资料暂不可用，请检查连接后重试。",LakeSeal)
            Spacer(Modifier.height(6.dp))
            PressTextButton({ vm.loadTours() },enabled=!vm.busy){Text("重新加载主题")}
            return@Column
        }
        val active=activeTheme ?: themes.first()
        val selectedIndex=themes.indexOfFirst{it.id==active.id}.coerceAtLeast(0)
        val slot=remember { Animatable(selectedIndex.toFloat()) }
        val reduced=rememberReducedMotion()
        LaunchedEffect(active.id,themes.size,reduced){
            val target=themes.indexOfFirst{it.id==active.id}.coerceAtLeast(0).toFloat()
            if(slot.value!=target){
                if(reduced) slot.snapTo(target) else slot.animateTo(
                    target,
                    tween(EverlogueMotion.themeSwitchMs,easing=EverlogueMotion.ink)
                )
            }
        }
        ThemeScroll(themes,active.id,slot,onTheme,
            Modifier.requiredWidth(fullPageWidth).height(artHeight))
        Spacer(Modifier.height(8.dp))
        ThemeQuote(active)
        Spacer(Modifier.height(10.dp))
        val wideButton=fontScale>1.1f || fullPageWidth<360.dp
        Box(Modifier.fillMaxWidth(),contentAlignment=Alignment.Center){
            Primary("下一步 · 选择身份",enabled=roles.isNotEmpty() && !vm.busy,arrow=true,
                shape=RoundedCornerShape(50),
                modifier=if(wideButton) Modifier.fillMaxWidth() else Modifier.fillMaxWidth(.84f)){ onNext() }
        }
        if(roles.isEmpty()){
            Spacer(Modifier.height(6.dp))
            Caption("这个主题暂未开放可选身份，请选择其他主题。",LakeSeal)
        }
    }
}

@Composable
private fun ThemeTitleArt(){
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val titleWidth=maxWidth*.54f
        val density=LocalDensity.current
        val needW=with(density){titleWidth.roundToPx().coerceAtLeast(1)}
        val needH=with(density){(titleWidth/3f).roundToPx().coerceAtLeast(1)}
        val bitmap=rememberSampledImage(R.drawable.theme_title,needW,needH)
        Box(Modifier.width(titleWidth).aspectRatio(3f)){
            bitmap?.let{Image(it,"选择主题",Modifier.matchParentSize(),contentScale=ContentScale.Fit)}
        }
        Image(painterResource(R.drawable.bag_swallows),null,
            Modifier.align(Alignment.TopEnd).padding(top=2.dp,end=maxWidth*.02f)
                .width(maxWidth*.22f).aspectRatio(100f/39f).alpha(.58f))
    }
}

@Composable
private fun ThemeQuote(theme:ThemeView){
    val risePx=dpToPx(8.dp)
    val reduced=rememberReducedMotion()
    BoxWithConstraints(Modifier.fillMaxWidth()){
        val tokenWidth=maxWidth*.29f
        AnimatedContent(
            targetState=theme.id,
            transitionSpec={everlogueContentSwap(risePx,reduced)},
            label="themeQuote"
        ){ id ->
            val seed=themeSeed(id)
            if(seed!=null){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Column(
                        Modifier.weight(1f).padding(start=12.dp)
                            .drawBehind { drawLine(LakeSeal,Offset.Zero,Offset(0f,size.height),2.dp.toPx()) }
                    ){
                        Text(seed.quote,fontFamily=FontFamily.Serif,fontSize=16.sp,lineHeight=26.sp,color=LakeInk)
                    }
                    Spacer(Modifier.width(12.dp))
                    Image(painterResource(seed.token),null,
                        Modifier.width(tokenWidth).aspectRatio(120f/72f))
                }
            }
        }
    }
}

@Composable
private fun ThemeScroll(
    themes:List<ThemeView>,
    activeId:String,
    slot:Animatable<Float,AnimationVector1D>,
    onSelect:(String)->Unit,
    modifier:Modifier=Modifier
){
    val activeIndex=themes.indexOfFirst{it.id==activeId}.coerceAtLeast(0)
    val latestIndex by rememberUpdatedState(activeIndex)
    val latestThemes by rememberUpdatedState(themes)
    val latestSelect by rememberUpdatedState(onSelect)
    val suppressUntil=remember{mutableStateOf(0L)}
    val threshold=with(LocalDensity.current){36.dp.toPx()}
    BoxWithConstraints(modifier.pointerInput(themes.size){
        var drag=0f
        detectHorizontalDragGestures(
            onDragStart={drag=0f},
            onHorizontalDrag={change,amount->change.consume();drag+=amount},
            onDragEnd={
                val total=drag
                drag=0f
                val list=latestThemes
                if(list.isNotEmpty() && abs(total)>=threshold){
                    val target=(latestIndex + if(total<0f) 1 else -1).coerceIn(0,list.lastIndex)
                    if(target!=latestIndex){
                        suppressUntil.value=SystemClock.uptimeMillis()+350L
                        latestSelect(list[target].id)
                    }
                }
            },
            onDragCancel={drag=0f}
        )
    }){
        val position=slot.value
        val widths=ThemeSpread.widths(position,themes.size)
        val selectedFraction=if(themes.size<=1) 1f else EverlogueMotion.themeSelectedFraction
        val aspect=936f/1681f
        val frameWidth=maxOf(constraints.maxHeight*aspect,constraints.maxWidth*selectedFraction)
            .coerceAtLeast(1f)
        val frameHeight=frameWidth/aspect
        val images=themes.map { theme ->
            rememberSampledImage(theme.seed.art,frameWidth.roundToInt(),frameHeight.roundToInt())
        }
        Canvas(Modifier.fillMaxSize()){
            drawThemeScroll(themes,widths,images,frameWidth,frameHeight)
        }
        val fullWidth=maxWidth
        val artHeightDp=maxHeight
        val fontScale=LocalDensity.current.fontScale
        Row(Modifier.matchParentSize().selectableGroup()){
            themes.forEachIndexed { index,theme ->
                val fraction=widths[index].coerceAtLeast(.001f)
                val isSelected=theme.id==activeId
                val source=remember{MutableInteractionSource()}
                val visual=rememberPressVisual(source)
                val sel=ThemeSpread.selectedness(fraction,themes.size)
                val baseTitleDp=fullWidth.value*(EverlogueMotion.themeTitleMinFraction+
                    (EverlogueMotion.themeTitleMaxFraction-EverlogueMotion.themeTitleMinFraction)*sel)
                val maxTitleByHeight=((artHeightDp.value*.80f-24f)/
                    (theme.name.length.coerceAtLeast(1)*1.12f)).coerceAtLeast(8f)
                val actualTitleDp=minOf(
                    baseTitleDp*minOf(fontScale,EverlogueMotion.themeTitleFontCap),
                    maxTitleByHeight
                )
                val titleSp=(actualTitleDp/fontScale).sp
                Box(
                    Modifier.weight(fraction).fillMaxHeight()
                        .selectable(
                            selected=isSelected,
                            interactionSource=source,
                            indication=null,
                            role=Role.Tab
                        ){
                            if(SystemClock.uptimeMillis()>=suppressUntil.value) onSelect(theme.id)
                        }
                        .clearAndSetSemantics{
                            contentDescription=theme.name
                            selected=isSelected
                            role=Role.Tab
                            onClick(label="展开"+theme.name){
                                if(SystemClock.uptimeMillis()>=suppressUntil.value) onSelect(theme.id)
                                true
                            }
                        },
                    contentAlignment=Alignment.TopCenter
                ){
                    Layout(
                        content={
                            Column(
                                Modifier.pressFeedback(visual),
                                horizontalAlignment=Alignment.CenterHorizontally
                            ){
                                Text(
                                    theme.name.toCharArray().joinToString("\n"),
                                    modifier=Modifier.clearAndSetSemantics{},
                                    color=LakeInk,fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold,
                                    fontSize=titleSp,lineHeight=titleSp*1.12f,textAlign=TextAlign.Center
                                )
                                Spacer(Modifier.height(4.dp))
                                Box(Modifier.size(20.dp).clearAndSetSemantics{},contentAlignment=Alignment.Center){
                                    Crossfade(
                                        targetState=isSelected,
                                        animationSpec=tween(EverlogueMotion.sealMs),
                                        label="themeBadge"
                                    ){ on ->
                                        if(on){
                                            Box(
                                                Modifier.size(17.dp).background(LakeSeal,RoundedCornerShape(2.dp)),
                                                contentAlignment=Alignment.Center
                                            ){Text("选",color=LakePaper,fontSize=11.sp,lineHeight=12.sp)}
                                        }else{
                                            Icon(
                                                painterResource(R.drawable.cover_arrow),null,
                                                Modifier.size(18.dp).graphicsLayer{
                                                    scaleY=.55f
                                                    translationX=visual.arrow.value.toPx()
                                                },
                                                tint=LakeInk
                                            )
                                        }
                                    }
                                }
                            }
                        },
                        modifier=Modifier.fillMaxSize()
                    ){ measurables,constraints ->
                        val placeable=measurables.first().measure(Constraints())
                        val anchor=minOf(EverlogueMotion.themeTitleAnchor/fraction,.5f)
                        layout(constraints.maxWidth,constraints.maxHeight){
                            placeable.place(
                                x=(constraints.maxWidth*anchor-placeable.width/2f).roundToInt(),
                                y=(constraints.maxHeight*.10f).roundToInt()
                            )
                        }
                    }
                }
            }
        }
    }
}

private val ThemePaper=Color(0xfffcf3e6)

private fun DrawScope.drawThemeScroll(
    themes:List<ThemeView>,
    widths:FloatArray,
    images:List<ImageBitmap?>,
    frameWidth:Float,
    frameHeight:Float
){
    if(themes.isEmpty() || widths.size!=themes.size) return
    val n=themes.size
    val cumulative=FloatArray(n+1)
    for(i in 0 until n) cumulative[i+1]=cumulative[i]+widths[i]*size.width
    val amplitude=8.dp.toPx()
    val secondary=2.5f.dp.toPx()
    fun boundary(index:Int,y:Float):Float{
        if(index<=0) return 0f
        if(index>=n) return size.width
        val v=y/size.height
        return cumulative[index]+
            amplitude*sin(v*4f*Math.PI.toFloat()+index*1.7f)+
            secondary*sin(v*7f*Math.PI.toFloat()+index*.9f)
    }
    val steps=64
    val ys=FloatArray(steps+1){size.height*it/steps}
    val lefts=Array(n){i->FloatArray(steps+1){j->boundary(i,ys[j])}}
    val rights=Array(n){i->FloatArray(steps+1){j->boundary(i+1,ys[j])}}
    for(i in 0 until n){
        val path=Path()
        path.moveTo(lefts[i][0],ys[0])
        for(j in 1..steps) path.lineTo(lefts[i][j],ys[j])
        for(j in steps downTo 0) path.lineTo(rights[i][j],ys[j])
        path.close()
        val image=images.getOrNull(i)
        if(image!=null){
            val sliceStart=cumulative[i]
            val sliceWidth=widths[i]*size.width
            val crop=themes[i].seed.crop
            val dstX=sliceStart-(frameWidth-sliceWidth)*crop
            val dstY=(size.height-frameHeight)*themes[i].seed.focusY
            clipPath(path){
                drawImage(
                    image=image,
                    srcOffset=IntOffset.Zero,
                    srcSize=IntSize(image.width,image.height),
                    dstOffset=IntOffset(dstX.roundToInt(),dstY.roundToInt()),
                    dstSize=IntSize(frameWidth.roundToInt(),frameHeight.roundToInt()),
                    filterQuality=FilterQuality.Medium
                )
            }
        }
    }
    for(index in 1 until n){
        val path=Path()
        path.moveTo(lefts[index][0],ys[0])
        for(j in 1..steps) path.lineTo(lefts[index][j],ys[j])
        for((width,alpha) in listOf(
            26.dp to .10f,
            18.dp to .18f,
            12.dp to .28f,
            7.dp to .42f,
            3.dp to .55f
        )){
            drawPath(path,ThemePaper.copy(alpha=alpha),style=Stroke(width.toPx(),cap=StrokeCap.Round))
        }
    }
    val fadeHeight=size.height*.14f
    drawRect(
        brush=Brush.verticalGradient(listOf(LakePaper,LakePaper.copy(alpha=0f)),startY=0f,endY=fadeHeight),
        topLeft=Offset.Zero,size=Size(size.width,fadeHeight)
    )
    drawRect(
        brush=Brush.verticalGradient(listOf(LakePaper.copy(alpha=0f),LakePaper),
            startY=size.height-fadeHeight,endY=size.height),
        topLeft=Offset(0f,size.height-fadeHeight),size=Size(size.width,fadeHeight)
    )
}

@Composable internal fun RouteList(points:List<String>,here:String=""){
    points.forEachIndexed{i,p->
        Row(verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(36.dp).background(if(here==p)LakeSeal else Jade,androidx.compose.foundation.shape.CircleShape),contentAlignment=Alignment.Center){
                Text((i+1).toString().padStart(2,'0'),fontSize=13.sp,color=LakePaper)
            }
            Spacer(Modifier.width(15.dp))
            Text(p,Modifier.weight(1f),fontWeight=FontWeight.Medium)
            Caption(when{p==here->"当前";i==0->"起点";i==points.lastIndex->"终点";else->"途经"})
        }
        if(i!=points.lastIndex) Box(Modifier.padding(start=17.dp).width(1.dp).height(16.dp).background(Rule))
    }
}
