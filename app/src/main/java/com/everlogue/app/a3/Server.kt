package com.everlogue.app.a3

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.text.input.PasswordVisualTransformation
import java.net.URI

internal const val USB_ORIGIN="http://127.0.0.1:8001"
internal data class TourServer(val origin:String, val ticket:String) {
    init {
        if (origin==USB_ORIGIN) require(ticket.isEmpty())
        else {
            val uri=URI(origin)
            require(uri.scheme=="https" && uri.host!=null && uri.rawUserInfo==null &&
                uri.rawQuery==null && uri.rawFragment==null && uri.rawPath.isEmpty() &&
                (uri.port==-1 || uri.port in 1..65535))
            require(ticket.matches(Regex("[A-Za-z0-9_-]{32,128}")))
        }
    }
}

@Composable
internal fun ServerSettings(vm:A3ViewModel) {
    var expanded by remember {mutableStateOf(false)}
    val server=vm.server
    val usb=server.origin==USB_ORIGIN
    TextButton({expanded=!expanded}) {Text(if(usb) "连接云端 AI · 当前为本机联调" else "云端连接设置 · "+URI(server.origin).host)}
    if (!expanded) return
    var url by remember(server) {mutableStateOf(if(usb) "" else server.origin)}
    var code by remember(server) {mutableStateOf("")}
    var invalid by remember {mutableStateOf(false)}
    Text("只填写团队部署的 HTTPS 地址及访问码。问答和授权素材将发往该服务器。不要填写模型密钥。")
    OutlinedTextField(url,{url=it.trim()},singleLine=true,label={Text("https://你的服务域名")})
    OutlinedTextField(code,{code=it.trim()},singleLine=true,visualTransformation=PasswordVisualTransformation(),label={Text("团队访问码")})
    Button({
        val target=runCatching { TourServer(url.trimEnd('/'),code) }.getOrNull()
        invalid=target==null
        if(target!=null) vm.connect(target)
    },enabled=!vm.busy && code.isNotEmpty()){Text("验证并连接")}
    if(!usb) TextButton({vm.connect(TourServer(USB_ORIGIN,""))},enabled=!vm.busy){Text("断开云端并清除访问码")}
    if(invalid) Text("请检查 HTTPS 根地址和访问码格式。")
    if(vm.busy) Text("正在处理…")
    Text(vm.connectionNote)
}