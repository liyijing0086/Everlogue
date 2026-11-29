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
import com.everlogue.app.demo.DemoPhase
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
    val snapshot by vm.snapshot.collectAsState()
    val pendingTag by vm.pendingTag.collectAsState()
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("入景", style = MaterialTheme.typography.headlineLarge, color = MaterialTheme.colorScheme.primary)
            Text("西湖 · 故人重逢", style = MaterialTheme.typography.titleMedium)
            if (!vm.available) {
                Text("演示内容仅在 Debug 版本提供。")
                return@Column
            }
            when (snapshot.phase) {
                DemoPhase.HOME -> {
                    Text("以画坊学徒的身份，带一份西湖春色去清河坊。")
                    Button(onClick = vm::startTrip) { Text("开始西湖演示") }
                }
                DemoPhase.OPENING -> {
                    Text("画坊师傅的委托", style = MaterialTheme.typography.headlineSmall)
                    Dialogue("画坊师傅", vm.openingText())
                    Button(onClick = vm::accept) { Text("接受委托 · 前往柳浪闻莺") }
                }
                DemoPhase.WAITING_FIRST, DemoPhase.WAITING_SECOND -> {
                    val name = vm.stopName(snapshot.currentStopId)
                    Text("下一站：$name", style = MaterialTheme.typography.headlineSmall)
                    Text(if (snapshot.phase == DemoPhase.WAITING_FIRST) "当前任务：挑选要带给故人的景物" else "当前任务：听一句乡音")
                    if (snapshot.sceneryTagId != null) Text("上一站已提交：${tagName(snapshot.sceneryTagId)}")
                    Button(onClick = { vm.reportArrival(snapshot.currentStopId) }) { Text("演示到站 · $name") }
                    Text("模拟到站，不使用定位。", style = MaterialTheme.typography.bodySmall)
                }
                DemoPhase.FIRST_TASK -> {
                    Text("柳浪闻莺", style = MaterialTheme.typography.headlineSmall)
                    Dialogue("花匠", vm.activeText(snapshot.activeNodeId))
                    Text("演示素材：选择一处景物（未拍照）")
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        listOf("willow", "water").forEach { tag ->
                            FilterChip(selected = pendingTag == tag, onClick = { vm.selectTag(tag) },
                                label = { Text(tagName(tag)) })
                        }
                    }
                    Text("待确认：${pendingTag?.let(::tagName) ?: "未选择"}")
                    Button(onClick = vm::confirmPhoto, enabled = pendingTag != null) { Text("确认景物并提交任务") }
                }
                DemoPhase.SECOND_TASK -> {
                    Text("清河坊", style = MaterialTheme.typography.headlineSmall)
                    Dialogue("摊主", vm.activeText(snapshot.activeNodeId))
                    Text("上一站已提交：${tagName(snapshot.sceneryTagId)}")
                    Text("方言体验 · phrase_01（联调占位短句）")
                    Button(onClick = vm::completeDemoPlayback, enabled = !snapshot.samplePlayed) {
                        Text(if (snapshot.samplePlayed) "模拟播放完成" else "模拟播放方言示范")
                    }
                    Text("当前没有音频；点击模拟播放后标记完成。", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = vm::confirmDialect, enabled = snapshot.samplePlayed) { Text("确认方言体验") }
                }
                DemoPhase.ENDING -> {
                    Text("游览结局", style = MaterialTheme.typography.headlineSmall)
                    Dialogue("画坊师傅", vm.activeText(snapshot.activeNodeId))
                    Text("这次带去的景物：${tagName(snapshot.sceneryTagId)}")
                    Text("演示故事卡 · 暂无 PNG 导出", style = MaterialTheme.typography.bodySmall)
                    Button(onClick = vm::startTrip) { Text("重新体验") }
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
