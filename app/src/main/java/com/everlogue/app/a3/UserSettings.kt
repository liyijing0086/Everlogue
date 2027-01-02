package com.everlogue.app.a3

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.everlogue.app.BuildConfig

/**
 * A local profile only. It never changes the story's second-person voice or
 * sends data to the server; the saved name is used for the home avatar and the
 * player's label in the on-screen conversation.
 */
internal object UserProfile {
    private const val PREFS = "everlogue-profile"
    private const val KEY_NAME = "name"
    private const val KEY_REDUCED = "reduced_motion"

    var name by mutableStateOf("旅人")
        private set
    var reducedMotion by mutableStateOf(false)
        private set
    private var loaded = false

    fun load(context: Context) {
        if (loaded) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        name = prefs.getString(KEY_NAME, null).orEmpty().trim().take(16).ifBlank { "旅人" }
        reducedMotion = prefs.getBoolean(KEY_REDUCED, false)
        loaded = true
    }

    fun rename(context: Context, value: String) {
        val clean = value.trim().take(16).ifBlank { "旅人" }
        name = clean
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_NAME, clean).apply()
    }

    fun setReducedMotion(context: Context, value: Boolean) {
        reducedMotion = value
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_REDUCED, value).apply()
    }
}

@Composable
internal fun UserSettingsPanel(vm: A3ViewModel, onClose: () -> Unit, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var name by rememberSaveable { mutableStateOf(UserProfile.name) }
    var saved by remember { mutableStateOf(false) }
    var tools by remember { mutableStateOf(false) }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(Modifier.fillMaxSize(), color = LakePaper) {
            Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PressIconButton({ onClose() }, modifier = Modifier.semantics { contentDescription = "返回首页" }) {
                        Mark(3, Jade)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text("我的", fontFamily = FontFamily.Serif, fontSize = 24.sp,
                        fontWeight = FontWeight.Medium, color = LakeInk)
                    Spacer(Modifier.weight(1f))
                    Text(UserProfile.name, color = Stone, fontSize = 13.sp)
                }
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Caption("名字")
                    OutlinedTextField(
                        name,
                        { name = it.take(16); saved = false },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("别人怎么称呼你") },
                        shape = RoundedCornerShape(14.dp)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Primary(
                            "保存名字",
                            enabled = name.trim().isNotEmpty(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            UserProfile.rename(context, name)
                            saved = true
                        }
                        if (saved) {
                            Spacer(Modifier.width(10.dp))
                            Text("已保存", color = Jade, fontSize = 13.sp)
                        }
                    }
                    Caption("名字只保存在这台设备上，用于首页头像和对话里你的称呼。")

                    HorizontalDivider(color = Rule)
                    Caption("设置")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("减少动效", color = LakeInk, fontSize = 16.sp)
                            Caption("关闭页面转场与文字浮现，直接显示结果。")
                        }
                        Switch(
                            checked = UserProfile.reducedMotion,
                            onCheckedChange = { UserProfile.setReducedMotion(context, it) }
                        )
                    }

                    HorizontalDivider(color = Rule)
                    Caption("连接")
                    ServerSettings(vm)

                    HorizontalDivider(color = Rule)
                    Caption("关于")
                    Text("入景 Everlogue", fontFamily = FontFamily.Serif, fontSize = 18.sp, color = LakeInk)
                    Text("版本 ${BuildConfig.VERSION_NAME}", color = Stone, fontSize = 13.sp)
                    Caption("西湖 · 南宋临安 · 入景而行，留下一段人间有情。")

                    if (BuildConfig.DEBUG) {
                        HorizontalDivider(color = Rule)
                        TextButton({ tools = !tools }) { Text("开发工具") }
                        if (tools) {
                            Row {
                                listOf("旧版", "实时旅程", "联合演示").forEach { target ->
                                    TextButton({
                                        onClose()
                                        onNavigate(target)
                                    }) { Text(target) }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }
}
