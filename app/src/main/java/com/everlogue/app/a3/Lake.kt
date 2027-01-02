package com.everlogue.app.a3

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import com.everlogue.app.R
import kotlin.math.roundToInt
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.json.JSONObject

internal val LakePaper=Color(0xfffaf8ef)
internal val Jade=Color(0xff22544d)
internal val Wash=Color(0xffe5efe4)
internal val LakeInk=Color(0xff233632)
internal val LakeSeal=Color(0xffa54430)
internal val Stone=Color(0xff586961)
internal val Rule=Color(0xffc9d2c7)
internal val ScrollToStart=compositionLocalOf<()->Unit>{{}}
@Composable internal fun LakeTheme(content:@Composable ()->Unit) {
    val base=Typography()
    MaterialTheme(
        colorScheme=lightColorScheme(primary=Jade,onPrimary=LakePaper,primaryContainer=Wash,onPrimaryContainer=Jade,
            secondary=Jade,onSecondary=LakePaper,secondaryContainer=Wash,onSecondaryContainer=LakeInk,
            tertiary=LakeSeal,onTertiary=LakePaper,tertiaryContainer=Color(0xfff7e3cd),onTertiaryContainer=LakeInk,
            background=LakePaper,onBackground=LakeInk,surface=LakePaper,onSurface=LakeInk,onSurfaceVariant=Stone,
            surfaceVariant=Wash,surfaceContainer=LakePaper,surfaceContainerHigh=LakePaper,surfaceContainerHighest=Wash,
            surfaceContainerLow=LakePaper,outline=Stone,outlineVariant=Rule,error=LakeSeal,surfaceTint=Jade),
        typography=base.copy(bodyLarge=base.bodyLarge.copy(fontSize=17.sp,lineHeight=29.sp,letterSpacing=.4.sp),
            bodyMedium=base.bodyMedium.copy(lineHeight=23.sp),labelLarge=base.labelLarge.copy(fontSize=15.sp),
            headlineSmall=base.headlineSmall.copy(fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold)),
        shapes=Shapes(small=RoundedCornerShape(6.dp),medium=RoundedCornerShape(12.dp))
    ){CompositionLocalProvider(LocalContentColor provides LakeInk){ProvideTextStyle(MaterialTheme.typography.bodyLarge,content)}}
}

@Composable internal fun Caption(t:String,color:Color=Stone)=Text(t,color=color,fontSize=13.sp,lineHeight=20.sp,letterSpacing=.65.sp)
@Composable internal fun Heading(t:String,size:Int=26)=Text(t,fontSize=size.sp,lineHeight=(size+10).sp,
    fontWeight=FontWeight.Bold,fontFamily=FontFamily.Serif,color=Jade,letterSpacing=1.sp)
@Composable internal fun Stamp(t:String) {
    Text(t,Modifier.background(LakeSeal,RoundedCornerShape(3.dp)).padding(horizontal=6.dp,vertical=3.dp),
        color=LakePaper,fontFamily=FontFamily.Serif,fontSize=12.sp,lineHeight=16.sp,letterSpacing=1.sp)
}
@Composable internal fun Primary(t:String,enabled:Boolean=true,arrow:Boolean=false,shape:Shape=RoundedCornerShape(12.dp),modifier:Modifier=Modifier.fillMaxWidth(),click:()->Unit) {
    val source=remember{MutableInteractionSource()}
    val visual=rememberPressVisual(source,enabled)
    Button(click,modifier.heightIn(min=54.dp).pressFeedback(visual),enabled=enabled,shape=shape,
        interactionSource=source) {
        Text(t,fontSize=17.sp,letterSpacing=2.sp)
        if(arrow){
            Spacer(Modifier.width(10.dp))
            Icon(painterResource(R.drawable.cover_arrow),null,Modifier.size(22.dp).pressArrow(visual))
        }
    }
}
@Composable internal fun Note(t:String,accent:Color=Jade) {
    Text(t,Modifier.fillMaxWidth().background(accent.copy(.065f),RoundedCornerShape(6.dp))
        .drawBehind{drawLine(accent,Offset.Zero,Offset(0f,size.height),3.dp.toPx())}.padding(15.dp),
        color=accent,fontSize=16.sp,lineHeight=27.sp)
}
@Composable internal fun LakeImage(id:Int,mod:Modifier,align:Alignment=Alignment.Center) =
    Image(painterResource(id),null,mod,contentScale=ContentScale.Crop,alignment=align)

@Composable internal fun Banner(title:String,sub:String,id:Int=R.drawable.role_west_lake) {
    Box(Modifier.fillMaxWidth().heightIn(min=118.dp).clip(RoundedCornerShape(10.dp))){
        LakeImage(id,Modifier.matchParentSize(),Alignment.TopEnd)
        Box(Modifier.matchParentSize().background(Brush.horizontalGradient(listOf(LakePaper,LakePaper.copy(.85f),Color.Transparent))))
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Caption(sub,LakeSeal)
            Heading(title)
        }
    }
}
@Composable internal fun Mark(index:Int,color:Color,mod:Modifier=Modifier) {
    Canvas(mod.size(28.dp)){
        val u=size.minDimension/28f
        fun line(vararg p:Int) {
            val path=Path().apply { moveTo(p[0]*u,p[1]*u); for(i in 2 until p.size step 2)lineTo(p[i]*u,p[i+1]*u) }
            drawPath(path,color,style=Stroke(1.65f*u,cap=StrokeCap.Round,join=StrokeJoin.Round))
        }
        when(index){
            0->{line(2,21,12,7,18,16,22,11,27,21);line(6,24,23,24);drawCircle(color,2.3f*u,Offset(20*u,5*u))}
            1->{line(4,10,7,6,21,6,24,10,25,22,22,24,6,24,3,22,4,10,24,10);line(10,6,11,3,17,3,18,6);line(14,10,14,17,17,15)}
            2->{line(14,7,10,5,3,4,3,22,10,23,14,25,18,23,25,22,25,4,18,5,14,7,14,25);line(19,6,19,14,21,12)}
            3->{line(17,5,8,14,17,23)}
            4->{line(11,5,20,14,11,23)}
            5->{line(4,12,8,12,14,6,14,22,8,16,4,16,4,12);line(18,10,20,14,18,18);line(21,6,25,14,21,22)}
            6->{line(3,8,9,8,11,5,17,5,19,8,25,8,25,23,3,23,3,8);drawCircle(color,4.8f*u,Offset(14*u,15*u),style=Stroke(1.6f*u))}
            7->{line(7,4,21,4,21,25,14,20,7,25,7,4);line(11,9,17,9)}
            else->for(i in 0..2)drawCircle(color,1.8f*u,Offset((6+8*i)*u,14*u))
        }
    }
}
private val CoverInk = Color(0xff24362d)
private val CoverPaper = Color(0xfffffaf5)
private val CoverPine = Color(0xff475f49)
private val coverTabs = listOf(
    Triple("行囊", "行囊", R.drawable.cover_bag),
    Triple("入景", "首页", R.drawable.cover_home),
    Triple("行迹", "行迹", R.drawable.cover_history)
)

@Composable internal fun LakeNav(page: String, go: (String) -> Unit) {
    Row(Modifier.fillMaxWidth().background(CoverPaper).selectableGroup()) {
        coverTabs.forEach { (label, destination, icon) ->
            val selected = page == destination
            val source = remember { MutableInteractionSource() }
            val visual = rememberPressVisual(source)
            val progress by animateFloatAsState(
                if (selected) 1f else 0f,
                tween(EverlogueMotion.navMs, easing = EverlogueMotion.standard),
                label = "navSelected"
            )
            val tint = lerp(Color(0xff827e78), Color(0xff344f3d), progress)
            val iconScale = .94f + .06f * progress
            Column(
                Modifier.weight(1f).selectable(
                    selected = selected,
                    interactionSource = source,
                    indication = LocalIndication.current,
                    role = Role.Tab
                ) { go(destination) }.padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    painterResource(icon), null,
                    Modifier.size(35.dp).graphicsLayer {
                        val scale = iconScale * visual.scale.value
                        scaleX = scale
                        scaleY = scale
                    },
                    tint = tint
                )
                Text(label, color = tint, fontSize = 15.sp, lineHeight = 22.sp,
                    fontWeight = FontWeight((400 + 300 * progress).roundToInt()))
            }
        }
    }
}

@Composable private fun CoverBrand(
    width: Dp,
    titleIn: Animatable<Float, AnimationVector1D>,
    poemIn: Animatable<Float, AnimationVector1D>,
    latinIn: Animatable<Float, AnimationVector1D>
) {
    val scale = (width / 90.dp).coerceIn(.9f, 1.35f)
    val poem = "欲把西湖比西子"
    Column {
        Row {
            Image(painterResource(R.drawable.cover_title), "入景",
                Modifier.width(width).aspectRatio(.5f).graphicsLayer {
                    val v = titleIn.value
                    alpha = v
                    translationY = (1f - v) * coverTitleRise.toPx()
                })
            Text(poem.toList().joinToString("\n"),
                Modifier.padding(start = 10.dp, top = width * .32f)
                    .clearAndSetSemantics { contentDescription = poem }
                    .drawBehind { drawLine(CoverInk.copy(.4f), Offset.Zero, Offset(0f, size.height), 1.dp.toPx()) }
                    .padding(start = 5.dp)
                    .graphicsLayer {
                        val v = poemIn.value
                        alpha = v
                        translationY = (1f - v) * coverPoemRise.toPx()
                    },
                fontFamily = FontFamily.Serif, color = CoverInk, fontSize = 15.sp * scale, lineHeight = 19.sp * scale)
        }
        Text("EVERLOGUE",
            Modifier.padding(top = 8.dp, start = 3.dp).graphicsLayer {
                val v = latinIn.value
                alpha = v
                translationY = (1f - v) * coverLatinRise.toPx()
            },
            color = CoverInk,
            fontFamily = FontFamily.Serif, fontSize = 12.sp * scale, lineHeight = 17.sp * scale, letterSpacing = 3.8.sp * scale)
    }
}

@Composable internal fun LakeHome(
    vm: A3ViewModel,
    playIntro: Boolean,
    onIntroStarted: () -> Unit,
    go: (String) -> Unit
) {
    var settings by rememberSaveable { mutableStateOf(false) }
    var replace by rememberSaveable(vm.tourId) { mutableStateOf(false) }
    val live = vm.tourId.isNotEmpty() && vm.tour?.words("phase") != "end"
    // Capture the first frame only. Marking Core's saveable flag while playing
    // must not restart or cancel these layers when LakeHome recomposes.
    val play = remember { playIntro }
    val reduced = rememberReducedMotion()
    val titleIn = remember { Animatable(if (play && !reduced) 0f else 1f) }
    val poemIn = remember { Animatable(if (play && !reduced) 0f else 1f) }
    val latinIn = remember { Animatable(if (play && !reduced) 0f else 1f) }
    LaunchedEffect(play, reduced) {
        if (!play) {
            titleIn.snapTo(1f)
            poemIn.snapTo(1f)
            latinIn.snapTo(1f)
            return@LaunchedEffect
        }
        onIntroStarted()
        if (reduced) {
            titleIn.snapTo(1f)
            poemIn.snapTo(1f)
            latinIn.snapTo(1f)
            return@LaunchedEffect
        }
        coroutineScope {
            launch {
                titleIn.animateTo(1f, tween(EverlogueMotion.coverTitleMs, easing = EverlogueMotion.ink))
            }
            launch {
                poemIn.animateTo(1f, tween(EverlogueMotion.coverPoemMs,
                    delayMillis = EverlogueMotion.coverPoemDelayMs, easing = EverlogueMotion.ink))
            }
            launch {
                latinIn.animateTo(1f, tween(EverlogueMotion.coverLatinMs,
                    delayMillis = EverlogueMotion.coverLatinDelayMs, easing = EverlogueMotion.ink))
            }
        }
    }
    val coverSource = remember { MutableInteractionSource() }
    val coverVisual = rememberPressVisual(coverSource, !vm.busy)
    fun startNew() {
        if (vm.busy) return
        replace = false
        if (vm.tour != null || vm.tourId.isNotEmpty()) vm.leaveTour()
        go("入景")
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val h = maxHeight
        val w = maxWidth.coerceAtMost(580.dp)
        val scale = (w / 390.dp).coerceIn(1f, 1.2f)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).heightIn(min = h),
            horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.align(Alignment.End).padding(end = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.background(CoverPaper.copy(.86f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.cover_pin), null, Modifier.size(20.dp), tint = CoverInk)
                    Text("杭州 · 西湖", color = CoverInk, fontSize = 15.sp, lineHeight = 21.sp)
                }
                PressIconButton({ settings = true }, modifier = Modifier.semantics { contentDescription = "我的设置" }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("我的", color = CoverInk, fontFamily = FontFamily.Serif, fontSize = 13.sp)
                        Spacer(Modifier.width(6.dp))
                        Box(Modifier.size(34.dp).background(CoverPaper.copy(.92f), CircleShape),
                            contentAlignment = Alignment.Center) {
                            Text(UserProfile.name.take(1).ifBlank { "旅" }, color = CoverInk,
                                fontFamily = FontFamily.Serif, fontSize = 16.sp)
                        }
                    }
                }
            }
            Box(Modifier.align(Alignment.Start).padding(start = w * .07f, top = (h * .115f - 64.dp).coerceAtLeast(0.dp))) {
                CoverBrand(
                    (w * .23f).coerceAtMost((h * .17f).coerceAtLeast(60.dp)),
                    titleIn, poemIn, latinIn
                )
            }
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = { if (live) go("入景") else startNew() },
                enabled = !vm.busy,
                modifier = Modifier.width((w * .58f).coerceAtLeast(196.dp)).heightIn(min = 54.dp)
                    .pressFeedback(coverVisual),
                colors = ButtonDefaults.buttonColors(containerColor = CoverPine, contentColor = Color.White),
                shape = RoundedCornerShape(50), contentPadding = PaddingValues(10.dp),
                interactionSource = coverSource
            ) {
                Text(if (live) "继续旅程" else "新建旅程", fontFamily = FontFamily.Serif,
                    fontSize = 19.sp * scale, lineHeight = 26.sp * scale, letterSpacing = 2.sp * scale)
                Spacer(Modifier.width(10.dp))
                Icon(painterResource(R.drawable.cover_arrow), null,
                    Modifier.size(24.dp * scale).pressArrow(coverVisual))
            }
            if (live) {
                PressTextButton({ replace = true }, enabled = !vm.busy) { Text("新建旅程", color = CoverInk) }
            } else Spacer(Modifier.height(28.dp))
        }
    }
    if(replace)AlertDialog(onDismissRequest={replace=false},title={Text("开始新的旅程？")},text={Text("当前旅程的继续入口将被替换。已归档的作品会保留。")},
        confirmButton={TextButton(::startNew, enabled = !vm.busy){Text("新建旅程")}},
        dismissButton={TextButton({replace=false}){Text("保留当前旅程")}})
    if(settings) UserSettingsPanel(vm, onClose = { settings = false }, onNavigate = go)
}
