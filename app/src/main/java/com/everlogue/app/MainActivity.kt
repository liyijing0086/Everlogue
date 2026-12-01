package com.everlogue.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import everlogue.contracts.*
import com.everlogue.app.di.AppGraph
import com.everlogue.app.ui.TripViewModel
import com.everlogue.app.ui.theme.EverlogueTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val demo = AppGraph.demoTrip(this)
        setContent {
            val vm: TripViewModel = viewModel(factory = object : androidx.lifecycle.ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T = TripViewModel(demo) as T
            })
            EverlogueTheme { TripScreen(vm) }
        }
    }
}

@Composable
private fun TripScreen(vm: TripViewModel) {
    val trip = vm.trip
    var tag by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf<String?>(null) }
    var played by remember(trip?.tripId, trip?.currentStopId) { mutableStateOf(false) }
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("入景", style = MaterialTheme.typography.headlineLarge)
            if (!vm.available) {
                Text("演示内容仅在 Debug 版本提供。")
                return@Column
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (vm.busy) {
                CircularProgressIndicator()
                return@Column
            }
            if (trip != null) {
                Text(if (trip.themeId == "old_friend") "西湖 · 故人重逢" else "西湖 · 江湖送信")
                trip.activeDialogue?.let { node ->
                    val speaker = when (node.npcId) {
                        "master" -> "画坊师傅"
                        "gardener" -> "柳园花匠"
                        "merchant" -> "老街摊主"
                        else -> node.npcId
                    }
                    Dialogue(speaker, node.text)
                }
            }
            if (trip == null || trip.tripStatus == TripStatus.COMPLETED) {
                Text(if (trip == null) "选择本次西湖委托" else "委托已完成，可选择新委托重新体验")
                Button(onClick = { vm.start("old_friend") }) { Text("故人重逢") }
                OutlinedButton(onClick = { vm.start("jianghu_letter") }) { Text("江湖送信") }
                return@Column
            }
            if (trip.activeDialogue?.choices?.isNotEmpty() == true) {
                Button(onClick = vm::accept) { Text("接受委托") }
                return@Column
            }
            val stop = trip.routePlan.stops.firstOrNull { it.stopId == trip.currentStopId } ?: return@Column
            val first = stop == trip.routePlan.stops.first()
            val name = if (first) "柳浪闻莺" else "清河坊"
            if (trip.stopStates[stop.stopId] == StopStatus.PENDING) {
                Button(onClick = vm::arrive) { Text("演示到站 · $name") }
            } else if (first) {
                Text("演示素材 · 选择景物")
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    listOf("willow", "water").forEach { id ->
                        FilterChip(selected = tag == id, onClick = { tag = id }, label = { Text(tagName(id)) })
                    }
                }
                Button(enabled = tag != null, onClick = {
                    tag?.let { vm.submit(PhotoResult("demo-photo/${trip.tripId}", it)) }
                }) { Text("确认景物并提交任务") }
            } else {
                Text("方言演示使用模拟播放事件。")
                Button(onClick = { played = true }, enabled = !played) { Text("模拟播放完成") }
                Button(enabled = played, onClick = { vm.submit(DialectResult("phrase_01", true)) }) {
                    Text("确认方言体验")
                }
            }
        }
    }
}

@Composable
private fun Dialogue(speaker: String, text: String) {
    Card { Column(Modifier.fillMaxWidth().padding(20.dp)) {
        Text(speaker, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.bodyLarge)
    } }
}

private fun tagName(tagId: String?): String = when (tagId) {
    "willow" -> "柳影"
    "water" -> "湖光"
    else -> "未选择"
}
