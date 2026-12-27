package com.everlogue.app.a3

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import org.json.JSONObject

@Composable
private fun Options(values:List<String>, selected:String, choose:(String)->Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        values.forEach { value -> FilterChip(value==selected,{choose(value)},{Text(value)}) }
    }
}

@Composable
internal fun Tour(vm:A3ViewModel) {
    val current=vm.tour
    if(vm.busy) { LinearProgressIndicator(Modifier.fillMaxWidth());Text("正在处理，请稍候…") }
    if(vm.error.isNotBlank()) {
        Text(vm.error)
        if(vm.canRetry) Button({vm.retry()}){Text("重试")}
        if(vm.tourId.isNotEmpty()) {
            TextButton({vm.operate("resume")}){Text("重新读取进度")}
            TextButton({vm.leaveTour()}){Text("放弃本次体验，重新规划")}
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
        var formal by rememberSaveable { mutableStateOf(false) }
        Options(listOf("实时体验","正式景区"),if(formal)"正式景区" else "实时体验"){formal=it=="正式景区"}
        Text(if(formal)"仅使用正式发布数据，数据未就绪时停止。" else
            "测试体验 · 采用西湖文化素材与合成路程，不可用于实地导航。时间和任务回执仅供体验。")
        val themes=menu.rows("themes")
        var theme by rememberSaveable { mutableStateOf("湖上有情") }
        val selected=themes.find { it.words("name")==theme } ?: themes.first()
        Text("选择主题")
        Options(themes.map { it.words("name") },theme){theme=it}
        val roles=selected.rows("roles")
        var role by rememberSaveable(theme){mutableStateOf(roles.first().words("name"))}
        Text("你的身份")
        Options(roles.map { it.words("name") },role){role=it}
        val identity=roles.firstOrNull { it.words("name")==role } ?: roles.first()
        val points=identity.rows("places")
        val names=points.map {it.words("name")}
        var start by rememberSaveable(theme,role){mutableStateOf(names.first())}
        var end by rememberSaveable(theme,role){mutableStateOf(if("雷峰塔" in names && start!="雷峰塔") "雷峰塔" else names.last())}
        Text("起点")
        Options(names,start){start=it}
        Text("终点")
        Options(names,end){end=it}
        var hour by rememberSaveable {mutableStateOf("9时")}
        var minutes by rememberSaveable {mutableStateOf("90分钟")}
        var preference by rememberSaveable {mutableStateOf("故事")}
        if(!formal && names.size<3) Text("当前身份可用地点不足三处，暂时无法规划测试路线。")
        else if(!formal && names.size<4) Text("当前身份仅支持 36 分钟短程。")
        Text("出发与时长")
        Options(listOf("9时","11时","14时","16时"),hour){hour=it}
        Options(listOf("36分钟","75分钟","90分钟"),minutes){minutes=it}
        if(!formal) {
            Text("偏好 · 优先安排可用互动")
            Options(listOf("故事","摄影","对话","阅读","创作"),preference){preference=it}
        }
        Button({
            val q=JSONObject().put("theme",selected.words("id")).put("role",identity.words("id"))
                .put("start",points[names.indexOf(start)].words("id")).put("end",points[names.indexOf(end)].words("id"))
                .put("hour",hour.removeSuffix("时").toInt()).put("minutes",minutes.removeSuffix("分钟").toInt())
                .put("preference",preference)
            if(formal) vm.officialPreview(q) else vm.operate("plan",setup=q)
        },enabled=!vm.busy && start!=end && (formal || names.size >= (if(minutes=="36分钟") 3 else 4))){Text(if(formal)"检查正式路线" else "规划行程")}
        if(formal) vm.official?.let {Text("正式候选 · "+it.strings("placeIdsInOrder").joinToString(" → ")+"，等待正式确认服务")}
        return
    }
    Text("实时体验 · 测试旅程")
    when(current.words("phase")) {
        "preview" -> {
            Text(current.strings("route").joinToString(" → "))
            Text("预计 "+current.optInt("minutes")+" 分钟（模拟用时）")
            current.strings("tasks").forEachIndexed { i,t -> Text("${i+1}  $t") }
            Button({vm.operate("start")},enabled=!vm.busy){Text("确认路线，生成序章")}
            TextButton({vm.leaveTour()},enabled=!vm.busy){Text("修改需求")}
        }
        "repair" -> {
            Text("路线已更新，原有经历已保留。余章尚未生成。")
            Button({vm.operate("retry")},enabled=!vm.busy){Text("重新生成余章")}
        }
        "end" -> {
            Button({vm.leaveTour()},enabled=!vm.busy){Text("开启新旅程")}
            JourneyResult(vm,current.getJSONObject("card"))
        }
        "play" -> {
            val card=current.getJSONObject("card")
            val b=card.getJSONObject("binding")
            val adjust=current.optJSONObject("adjustment")
            if(adjust!=null) {
                Text("原余程 · "+adjust.strings("before").joinToString(" → ")+" · "+adjust.optInt("previous")+" 分钟")
                Text("新余程 · "+adjust.strings("after").joinToString(" → ")+" · "+adjust.optInt("minutes")+" 分钟")
                Text("跳过 "+adjust.strings("removed").joinToString())
                Text("移除 "+adjust.strings("drop").joinToString()+" · 替代 "+adjust.strings("add").joinToString())
                Text("保留前两项互动。替代只能提供听闻线索，不能证明亲见。")
                Button({vm.operate("accept")},enabled=!vm.busy){Text("确认调整")}
                OutlinedButton({vm.operate("decline")},enabled=!vm.busy){Text("保留原路线")}
                return
            }
            val i=current.optInt("cursor")
            Text(card.words("station")+" · "+card.words("npc"),style=MaterialTheme.typography.headlineSmall)
            Text("互动 ${i+1} / "+current.strings("tasks").size+"   下一景点 · "+current.words("next").ifBlank{"本次终站"})
            val open=OpenTool.current
            Row {
                TextButton({open("听景")}){Text("听景")}
                TextButton({open("识景")}){Text("识景")}
                TextButton({open("拾遗")}){Text("拾遗")}
            }
            if(current.optBoolean("canAdjust")) {
                Text("仅限合成检查点，跳站与缩时一起计算。")
                Button({vm.operate("adjust")},enabled=!vm.busy){Text("跳过下一站，剩余30分钟")}
            }
            var show by rememberSaveable(b.words("taskInstanceId")) { mutableStateOf(false) }
            var culture by rememberSaveable(b.words("taskInstanceId")) {mutableStateOf(false)}
            Row {
                OutlinedButton({show=!show}) {Text(if(show)"收起对话" else "与"+card.words("npc")+"聊聊")}
                TextButton({culture=!culture}) {Text("文化背景")}
                var ending by remember { mutableStateOf(false) }
                TextButton({ending=true},enabled=!vm.busy){Text("提前结束")}
                if(ending) AlertDialog(
                    onDismissRequest={ending=false},
                    title={Text("提前结束旅程？")},
                    text={Text("只回顾已有经历，未完成的任务不会计入。")},
                    confirmButton={TextButton({ending=false;vm.operate("finish")},enabled=!vm.busy){Text("结束并回顾")}},
                    dismissButton={TextButton({ending=false}){Text("继续游玩")}}
                )
            }
            if(culture) current.rows("culture").forEach {Text(it.words("kind")+" · "+it.words("text")+"\n"+it.words("source"))}
            if(show) {
                current.rows("dialogue").forEach {Text("我 · "+it.words("question")+"\n"+card.words("npc")+" · "+it.words("answer"))}
                val key=b.words("tripId")+b.words("taskInstanceId")+"chat"
                var question by remember(key){mutableStateOf(vm.testDrafts[key].orEmpty())}
                OutlinedTextField(question,{question=it.take(300);vm.testDrafts[key]=question},label={Text("仅向本站角色提问，勿填隐私")})
                Row {
                    Button({vm.operate("chat",text=question); question="";vm.testDrafts.remove(key)},enabled=!vm.busy && question.isNotBlank()){Text("发送")}
                    TextButton({vm.operate("chat",text="可以给我一点提示吗？")},enabled=!vm.busy){Text("请给我提示")}
                    TextButton({vm.operate("forget")},enabled=!vm.busy){Text("撤回历史授权")}
                }
            }
            ExercisePane(vm,card,true)
        }
    }
}
