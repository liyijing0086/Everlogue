package com.everlogue.app.route

import android.annotation.SuppressLint
import android.webkit.*
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.everlogue.app.BuildConfig
import everlogue.contracts.*
import org.json.JSONArray
import org.json.JSONObject

/** No JS-to-native bridge. Map availability never gates the itinerary or arrival controls. */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun RouteMap(plan: RoutePlan, places: List<Place>, location: LocationFix?) {
    if (BuildConfig.AMAP_JS_KEY.isBlank() || BuildConfig.AMAP_JS_SECURITY_CODE.isBlank()) {
        Text("地图暂未配置，可按路线列表游览并手动到站。")
        return
    }
    val byId=places.associateBy { it.placeId }
    val points=listOf(plan.startPoint)+plan.stops.map { it.placeId }+plan.endPoint
    val coords=points.map { LocationArrivalPolicy.endpoint(it,byId) }
    val labels=listOf("起点")+plan.stops.indices.map { "第${it+1}站" }+"终点"
    val data=JSONObject().put("points",JSONArray().also { a ->
        coords.forEachIndexed { i,p -> if(p!=null) {
            val gcj=LocationArrivalPolicy.gcj02(p)
            a.put(JSONObject().put("lat",gcj.latitude).put("lon",gcj.longitude).put("label",labels[i]))
        } }
    }).put("complete",coords.all { it!=null }).put("current",location?.let {
        val gcj=LocationArrivalPolicy.gcj02(it.point)
        JSONObject().put("lat",gcj.latitude).put("lon",gcj.longitude)
    })
    var status by remember(plan) { mutableStateOf("地图加载中；路线列表仍可使用。") }
    var web by remember { mutableStateOf<WebView?>(null) }
    val html=remember(plan,places) { mapHtml(data.toString()) }
    DisposableEffect(Unit) { onDispose { web?.stopLoading(); web?.destroy(); web=null } }
    Text(status)
    AndroidView(modifier=Modifier.fillMaxWidth().height(260.dp), factory={ context ->
        WebView(context).apply {
            web=this
            settings.javaScriptEnabled=true
            settings.allowFileAccess=false
            settings.allowContentAccess=false
            settings.domStorageEnabled=true
            webViewClient=object: WebViewClient() {
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?)=true
                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    status="地图服务失败，可继续使用路线列表与手动到站。"
                }
            }
            webChromeClient=object: WebChromeClient() {
                override fun onReceivedTitle(view: WebView?, title: String?) {
                    if(title?.startsWith("路线：")==true) status=title.removePrefix("路线：")
                }
            }
            loadDataWithBaseURL("https://everlogue.invalid/",html,"text/html","UTF-8",null)
        }
    }, update={ it.evaluateJavascript("window.updateCurrent && window.updateCurrent(${data.opt("current") ?: "null"});",null) })
    LaunchedEffect(plan,places) { web?.loadDataWithBaseURL("https://everlogue.invalid/",html,"text/html","UTF-8",null) }
}

private fun mapHtml(data: String): String = """
<!doctype html><html><head><meta name="viewport" content="width=device-width,initial-scale=1">
<style>html,body,#map{width:100%;height:100%;margin:0}</style></head><body><div id="map"></div><script>
window._AMapSecurityConfig={securityJsCode:${JSONObject.quote(BuildConfig.AMAP_JS_SECURITY_CODE)}};
const data=$data;
const fail=()=>document.title='路线：地图服务失败，可使用路线列表与手动到站。';
const timer=setTimeout(fail,15000);
window.initMap=()=>{try {
 const map=new AMap.Map('map',{zoom:14});
 const markers=data.points.map(p=>new AMap.Marker({map,position:[p.lon,p.lat],title:p.label,
 label:{content:p.label,direction:'top'}}));
 let current=null;
 window.updateCurrent=p=>{if(current)map.remove(current);current=p?new AMap.Marker({map,position:[p.lon,p.lat],title:'当前位置',label:{content:'当前位置',direction:'bottom'}}):null;};
 window.updateCurrent(data.current);
 if(markers.length)map.setFitView();
 clearTimeout(timer);
 document.title=data.complete?'路线：地图已加载':'路线：站点坐标待核实，仅显示已有位置；请使用路线列表。';
 if(data.complete) AMap.plugin('AMap.Walking',()=>{
   for(let i=1;i<data.points.length;i++){
     const a=data.points[i-1],b=data.points[i];
     if(a.lon===b.lon && a.lat===b.lat)continue;
     new AMap.Walking({map,hideMarkers:true}).search([a.lon,a.lat],[b.lon,b.lat],status=>{if(status!=='complete')fail();});
   }
 });
}catch(e){fail();}};
const script=document.createElement('script');script.src='https://webapi.amap.com/maps?v=2.0&key='+encodeURIComponent(${JSONObject.quote(BuildConfig.AMAP_JS_KEY)})+'&callback=initMap';script.onerror=fail;document.head.appendChild(script);
</script></body></html>
""".trimIndent()
