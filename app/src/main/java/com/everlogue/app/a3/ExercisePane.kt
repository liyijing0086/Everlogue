package com.everlogue.app.a3

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import org.json.JSONObject
import java.util.UUID

internal fun disclose(ai: Boolean, npc: Boolean) = ai && npc

@Composable
internal fun ExercisePane(vm: A3ViewModel, card: JSONObject, tour:Boolean=false) {
    if (card.optBoolean("end")) {
        Text("旅程回顾 · 独立测试，未写入正式旅程")
        JourneyResult(vm,card)
        return
    }
    val b = card.getJSONObject("binding")
    key(b.getString("tripId"), b.getString("taskInstanceId")) {
        val kind = b.getString("taskType")
        val photo = kind == "PHOTO"
        var image by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
        var vision by remember { mutableStateOf(false) }
        var localRef by remember { mutableStateOf("") }
        val write = kind == "WRITE"
        val dialect = kind == "DIALECT_TEXT"
        val prefix = b.getString("tripId")+b.getString("taskInstanceId")
        card.optJSONObject("chapter")?.let {
            Text("前情 · "+it.words("previous"))
            Text(it.words("opening"))
            Text(card.words("npc")+" · "+it.words("line"))
            Text("此刻 · "+it.words("guide"))
        }
        var option by remember { mutableStateOf(vm.testDrafts[prefix+"option"].orEmpty()) }
        var response by remember { mutableStateOf(vm.testDrafts[prefix+"response"].orEmpty()) }
        var text by remember { mutableStateOf(vm.testDrafts[prefix+"text"].orEmpty()) }
        var ai by remember { mutableStateOf(!write) }
        var npc by remember { mutableStateOf(!write) }
        val launch=OpenTool.current
        if(photo || kind=="OBSERVE") {
            OutlinedButton({launch("识景")},enabled=!vm.busy){Text("调用识景")}
            vm.observation?.takeIf { it.call.matches(b) }?.let { result ->
                LaunchedEffect(result) {
                    if(photo) {image=result.image;localRef=result.ref;vision=false}
                }
                Text("识景草稿 · "+result.visible+" · 请自行选择并提交")
                if(!photo) TextButton({text=result.visible;vm.testDrafts[prefix+"text"]=text}) {Text("引用观察至说明")}
            }
        }
        val receipt = card.optJSONObject("receipt")
        LaunchedEffect(receipt) {
            if (receipt?.optString("status") in listOf("CANCELLED","REFUSED")) {
                text = ""; option = ""; response = ""; localRef = ""
                image=null; vision=false; vm.observation=null; ai=!write; npc=!write
            }
        }
        fun send(status: String) {
            val attempt = JSONObject().put("binding", b).put("status", status)
                .put("submissionId", UUID.randomUUID().toString().replace("-", ""))
                .put("consent", JSONObject().put("ai",ai).put("npc",npc))
            if (status == "SUBMITTED" || status == "DRAFT") {
                val e = JSONObject().put("kind",kind)
                if (photo) {
                    if (vision && ai && npc) {
                        val bytes=java.io.ByteArrayOutputStream()
                        image?.compress(android.graphics.Bitmap.CompressFormat.JPEG,78,bytes)
                        e.put("jpeg",android.util.Base64.encodeToString(bytes.toByteArray(),android.util.Base64.NO_WRAP))
                    }
                    e.put("option",option).put("localRef",localRef)
                        .put("tagId",tagFor(card.getJSONObject("tags"),option))
                } else if (write) {
                    e.put("origin","USER").put("length",text.codePointCount(0,text.length))
                    if (disclose(ai,npc)) e.put("text",text)
                } else {
                    e.put("option",option)
                    if (dialect) e.put("response",response) else e.put("explanation",text)
                }
                attempt.put("evidence",e)
            }
            if(tour) vm.operate("task",attempt=attempt,image=if(status=="SUBMITTED") image else null,
                writing=if(write && status=="SUBMITTED") text else null)
            else vm.interact(attempt, if(status=="SUBMITTED") image else null,
                if(write && status=="SUBMITTED") text else null)
        }
        Text(card.words("station")+" · "+card.words("npc")+" · "+card.words("name"))
        Text(card.words("action"))
        card.strings("restrictions").forEach { Text(it) }
        if (kind in listOf("READ","CHOICE","CLUE","DIALOGUE"))
            card.strings("readings").forEach { Text(it) }
        if (photo) {
            key(receipt?.optString("submissionId").takeIf { receipt?.optString("status") in listOf("CANCELLED","REFUSED") }) {
                PracticePhoto(vm.busy) { ref,bmp -> vm.observation=null; localRef=ref; image=bmp; vision=false }
                if (card.optBoolean("online")) Row {
                    Checkbox(vision,{vision=it},enabled=!vm.busy && image!=null)
                    Text("授权上传压缩图给 AI 分析并由本站角色回应")
                }
            }
        }
        receipt?.let {
            Text(it.words("line"))
            if (kind=="DIALOGUE") Text("可修改提问继续追问，保留最近三轮。")
            Text(if(tour) when(it.words("status")) {
                "SUBMITTED" -> "已记录互动 · 仅测试，不代表正式通过"
                "REFUSED" -> "已拒绝，未记作完成"
                "CANCELLED" -> "已取消"
                else -> "仅供提示"
            } else "测试回执 · 未正式判定 "+it.words("status")+" "+it.optJSONObject("evidence"))
            if (it.words("status") in listOf("SUBMITTED","REFUSED"))
                Button({ send("NEXT") },enabled=!vm.busy) { Text(if(tour)"继续旅程" else "继续测试") }
        }
        if (dialect) Text("杭州话 · "+card.words("phrase"))
        if (!write) {
            card.strings("options").forEach { value ->
                OutlinedButton({ option=value; vm.testDrafts[prefix+"option"]=value },enabled=!vm.busy) { Text(if (option==value) "✓ $value" else value) }
            }
        }
        if (dialect) Row {
            listOf("转达","暂不转达").forEach { value ->
                OutlinedButton({ response=value; vm.testDrafts[prefix+"response"]=value },enabled=!vm.busy) { Text(if (response==value) "✓ $value" else value) }
            }
        } else if (!photo) OutlinedTextField(text,{ text=it.take(600); vm.testDrafts[prefix+"text"]=text },enabled=!vm.busy,
            label={ Text(practiceLabel(kind)) })
        if (write) {
            Text("两项都开启才会上传原文，否则只提交字数。草稿仅留在当前测试内存中。")
            Row {
                Checkbox(ai,{ai=it},enabled=!vm.busy); Text("允许 AI")
                Checkbox(npc,{npc=it},enabled=!vm.busy); Text("告知本站人物")
            }
        } else Text("在线模式会将回答交给 AI 生成反馈，请勿填写隐私。")
        if(tour && write) Text("灵感 · 从一件不舍得带走的景物写起，给未来的自己留一句话。")
        if (kind=="LISTEN") {
            var seconds by remember { mutableStateOf(0) }
            LaunchedEffect(seconds) { if(seconds>0) { kotlinx.coroutines.delay(1000); seconds-- } }
            TextButton({seconds=15}) { Text(if(seconds>0) "静听中 · $seconds 秒" else "静听十五秒（可选）") }
        }
        val valid = (write || option.isNotBlank()) && (if (dialect) response.isNotBlank() else if (photo) localRef.isNotBlank() else text.isNotBlank())
        Row {
            Button({send("SUBMITTED")},enabled=valid && !vm.busy){Text("提交")}
            TextButton({send("HINT")},enabled=!vm.busy){Text("提示")}
            TextButton({send("REFUSED")},enabled=!vm.busy){Text("拒绝")}
            TextButton({send("CANCELLED")},enabled=!vm.busy){Text("取消")}
        }
        if(!tour) TextButton({send("FINISH")},enabled=!vm.busy){Text("提前结束并回顾")}
    }
}
