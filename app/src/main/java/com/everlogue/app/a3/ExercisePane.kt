package com.everlogue.app.a3

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import org.json.JSONObject
import java.util.UUID

internal fun disclose(ai: Boolean, npc: Boolean) = ai && npc

@Composable
internal fun ExercisePane(vm: A3ViewModel, card: JSONObject) {
    if (card.optBoolean("end")) {
        Text("旅程回顾 · 独立测试，未写入正式旅程")
        card.strings("recap").forEach { Text(it) }
        return
    }
    val b = card.getJSONObject("binding")
    key(b.getString("taskInstanceId")) {
        val kind = b.getString("taskType")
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
        val receipt = card.optJSONObject("receipt")
        LaunchedEffect(receipt) {
            if (receipt?.optString("status") in listOf("CANCELLED","REFUSED")) {
                text = ""; option = ""; response = ""
            }
        }
        fun send(status: String) {
            val attempt = JSONObject().put("binding", b).put("status", status)
                .put("submissionId", UUID.randomUUID().toString().replace("-", ""))
                .put("consent", JSONObject().put("ai",ai).put("npc",npc))
            if (status == "SUBMITTED" || status == "DRAFT") {
                val e = JSONObject().put("kind",kind)
                if (write) {
                    e.put("origin","USER").put("length",text.codePointCount(0,text.length))
                    if (disclose(ai,npc)) e.put("text",text)
                } else {
                    e.put("option",option)
                    if (dialect) e.put("response",response) else e.put("explanation",text)
                }
                attempt.put("evidence",e)
            }
            vm.interact(attempt)
        }
        Text(card.words("station")+" · "+card.words("npc")+" · "+card.words("name"))
        Text(card.words("action"))
        receipt?.let {
            Text(it.words("line"))
            Text("测试回执 · 未正式判定 "+it.words("status")+" "+it.optJSONObject("evidence"))
            if (it.words("status") in listOf("SUBMITTED","REFUSED"))
                Button({ send("NEXT") },enabled=!vm.busy) { Text("继续测试") }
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
        } else OutlinedTextField(text,{ text=it.take(600); vm.testDrafts[prefix+"text"]=text },enabled=!vm.busy,
            label={ Text(if (write) "私人愿望" else "你的解释") })
        if (write) {
            Text("两项都开启才会上传原文，否则只提交字数。草稿仅留在当前测试内存中。")
            Row {
                Checkbox(ai,{ai=it},enabled=!vm.busy); Text("允许 AI")
                Checkbox(npc,{npc=it},enabled=!vm.busy); Text("告知本站人物")
            }
        } else Text("提交后将由 AI 以本站人物身份回应。请勿填写隐私。")
        val valid = (write || option.isNotBlank()) && (if (dialect) response.isNotBlank() else text.isNotBlank())
        Row {
            Button({send("SUBMITTED")},enabled=valid && !vm.busy){Text("提交")}
            TextButton({send("HINT")},enabled=!vm.busy){Text("提示")}
            TextButton({send("REFUSED")},enabled=!vm.busy){Text("拒绝")}
            TextButton({send("CANCELLED")},enabled=!vm.busy){Text("取消")}
        }
    }
}
