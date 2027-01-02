package com.everlogue.app.a3

import android.app.Application
import android.util.Base64
import androidx.compose.runtime.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.everlogue.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

internal fun requestBody(revision: Int, action: String, text: String, omit: Boolean) =
    JSONObject().put("rev", revision).put("action", action).put("text", text).put("omit", omit)

internal data class A3Save(val token: String, val title: String)

private val sessionToken = Regex("[0-9a-f]{32}")

internal fun savedJourneys(json: String?, legacy: String?): List<A3Save> {
    val rows = runCatching { JSONArray(json ?: "[]") }.getOrDefault(JSONArray())
    val known = (0 until rows.length()).mapNotNull { i ->
        val row = rows.optJSONObject(i) ?: return@mapNotNull null
        val token = row.optString("token")
        if (!sessionToken.matches(token)) return@mapNotNull null
        A3Save(token, row.optString("title").ifBlank { "已存旅程" })
    }.distinctBy { it.token }
    return if (legacy != null && sessionToken.matches(legacy) && known.none { it.token == legacy })
        listOf(A3Save(legacy, "上次旅程")) + known else known
}

internal fun rememberJourney(saves: List<A3Save>, next: A3Save): List<A3Save> =
    listOf(next) + saves.filterNot { it.token == next.token }

private class A3HttpError(val status: Int, message: String) : IllegalStateException(message)

class A3ViewModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("everlogue-a3", Application.MODE_PRIVATE)
    init { UserProfile.load(app) }
    private val session = java.util.UUID.randomUUID().toString().replace("-", "")
    private val teamServer = runCatching { TourServer(BuildConfig.TEAM_ORIGIN, BuildConfig.TEAM_CODE) }.getOrNull()
    internal var server by mutableStateOf(
        prefs.getString("origin", null)?.let { origin ->
            runCatching { TourServer(origin, prefs.getString("ticket", null).orEmpty()) }.getOrNull()
        } ?: teamServer ?: TourServer(USB_ORIGIN, ""))
        private set
    var connectionNote by mutableStateOf("")
        private set

    internal fun connect(target:TourServer) {
        if (busy) return
        busy=true
        connectionNote=""
        viewModelScope.launch {
            try {
                val menu=if(target.origin==USB_ORIGIN) null else withContext(Dispatchers.IO) {
                    request("/a4/tour/menu",target=target).also {
                        require(it.rows("themes").isNotEmpty()) { "服务不支持入景旅程" }
                    }
                }
                prefs.edit().putString("origin",target.origin).putString("ticket",target.ticket).apply()
                server=target
                tourMenu=menu
                tour=null
                tourId=tourPrefs.getString(activeKey,"").orEmpty()
                tourPhoto=null
                tourWriting=""
                observation=null
                official=null
                retryAction=null
                canRetry=false
                error=""
                connectionNote=if(menu==null) "已恢复本机联调" else "旅程服务已连接，请进入入景。"
            } catch(e:kotlinx.coroutines.CancellationException) { throw e }
            catch(e:Exception) {
                connectionNote=if(e is A3HttpError && e.status==401) "访问码无效，原连接已保留。" else "连接失败，请核对域名、证书与后端状态。原连接已保留。"
            } finally {busy=false}
        }
    }
    var catalog by mutableStateOf<JSONObject?>(null)
        private set
    var snapshot by mutableStateOf<JSONObject?>(null)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf("")
        private set
    internal var saves by mutableStateOf(savedJourneys(prefs.getString("journeys", null), prefs.getString("token", null)))
        private set
    var canRetry by mutableStateOf(false)
        private set
    private var retryAction: (() -> Unit)? = null

    private val tourPrefs=app.getSharedPreferences("tour-v1",Application.MODE_PRIVATE)
    private val activeKey get()=if(server.origin==USB_ORIGIN) "active" else "active:"+server.origin
    var tourId by mutableStateOf(tourPrefs.getString(activeKey,"").orEmpty())
        private set
    var tour by mutableStateOf<JSONObject?>(null)
        private set
    var tourMenu by mutableStateOf<JSONObject?>(null)
        private set
    var official by mutableStateOf<JSONObject?>(null)
        private set
    var tourPhoto by mutableStateOf<android.graphics.Bitmap?>(null)
    var tourWriting by mutableStateOf("")
    // Display-only bookmark. Never use this cache to advance a trip.
    fun bookmark(field:String):String {
        if(tourPrefs.getString(activeKey,null)!=tourId) return ""
        return tourPrefs.getString("$activeKey/$field",null).orEmpty()
    }
    fun loadTours()=run({ tourMenu=it }) {request("/a4/tour/menu")}
    fun leaveTour() {
        if(busy) return
        tourPrefs.edit().remove(activeKey).remove("$activeKey/page").remove("$activeKey/phase")
            .remove("$activeKey/title").remove("$activeKey/count").apply()
        testDrafts.keys.removeAll { it.startsWith(tourId) }
        tourId=""
        tour=null
        observation=null
        tourPhoto=null
        tourWriting=""
        official=null
        error=""
        canRetry=false
        retryAction=null
    }
    fun officialPreview(q:JSONObject) {
        official=null
        val data=JSONObject(q.toString())
        data.remove("preference")
        data.put("startTime",java.time.OffsetDateTime.now(java.time.ZoneOffset.ofHours(8))
            .withHour(data.getInt("hour")).withMinute(0).withSecond(0).withNano(0)
            .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ssXXX")))
        data.remove("hour")
        run({official=it}) {request("/a4/v2/preview",data)}
    }
    var lakeAction by mutableStateOf("")
        private set
    fun operate(op:String, setup:JSONObject?=null, attempt:JSONObject?=null, text:String="",
                image:android.graphics.Bitmap?=null, writing:String?=null) {
        if(busy) return
        lakeAction=op
        fun id()=java.util.UUID.randomUUID().toString().replace("-","")
        val trip=if(op=="plan") id() else tourId
        val old=tour?.optJSONObject("card")?.optJSONObject("binding")
        val body=JSONObject().put("trip",trip).put("command",attempt?.words("submissionId") ?: id())
            .put("op",op).put("version",tour?.optInt("version")?:0)
            .put("setup",setup).put("attempt",attempt).put("text",text)
        run({result ->
            if(result.words("trip")==trip && (op=="plan" || tourId==trip) &&
                (op=="plan" || result.optInt("version") >= (tour?.optInt("version")?:0))) {
                if(op=="plan") {
                    tourPhoto=null
                    tourWriting=""
                    observation=null
                    official=null
                }
                tourId=trip
                if(result.words("phase")!="end") {
                    val card=result.optJSONObject("card")
                    val page=card?.words("station") ?: result.strings("route").firstOrNull().orEmpty()
                    val prefs=tourPrefs.edit().putString(activeKey,trip)
                        .putString("$activeKey/page",page)
                        .putString("$activeKey/phase",result.words("phase"))
                        .putString("$activeKey/count",if(card==null) "" else
                            "互动 "+(result.optInt("cursor")+1)+" / "+result.strings("tasks").size)
                    if(op=="plan"){
                        val theme=tourMenu?.rows("themes")?.find{it.words("id")==setup?.words("theme")}
                        val role=theme?.rows("roles")?.find{it.words("id")==setup?.words("role")}
                        prefs.putString("$activeKey/title",listOfNotNull(theme?.words("name"),role?.words("name")).joinToString(" · "))
                    }
                    prefs.apply()
                }
                if(attempt?.words("status")=="SUBMITTED"){
                    if(image!=null) tourPhoto=image
                    if(writing!=null) tourWriting=writing
                }
                if(op=="forget"){tourWriting=""; tourPhoto=null}
                val current=result.optJSONObject("card")?.optJSONObject("binding")
                if(old!=null && old.words("taskInstanceId")!=current?.words("taskInstanceId")){
                    val key=trip+old.words("taskInstanceId")
                    testDrafts.keys.removeAll { it.startsWith(key) }
                    observation=null
                }
                if(result.words("phase")=="end") {
                    if (!withContext(Dispatchers.IO) { shelf.archive(trip,result.getJSONObject("card"), durable = true) }) {
                        error = "回顾未能保存，已保留继续入口。请检查存储和原归档后重试。"
                        canRetry = true
                        retryAction = { operate("resume") }
                        return@run
                    }
                    tourPrefs.edit().remove(activeKey).remove("$activeKey/page").remove("$activeKey/phase")
            .remove("$activeKey/title").remove("$activeKey/count").apply()
                }
                tour=result
            }
        }) { request("/a4/tour/action",body) }
    }

    internal fun request(path: String, body: JSONObject? = null, target:TourServer=server): JSONObject {
        val host=target.origin+"/a3"
        val con = URL(if (path.startsWith("/a4/")) host.removeSuffix("/a3") + path else host + path).openConnection() as HttpURLConnection
        if (target.ticket.isNotEmpty()) con.setRequestProperty("Authorization","Bearer "+target.ticket)
        if (path.startsWith("/a4/")) con.setRequestProperty("X-A4-Session", session)
        con.setRequestProperty("X-Request-ID",java.util.UUID.randomUUID().toString().replace("-",""))
        con.connectTimeout = 5000
        con.readTimeout = 150_000
        con.instanceFollowRedirects = false
        try {
            if (body != null) {
                con.requestMethod = "POST"
                con.doOutput = true
                con.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                val data = body.toString().toByteArray(Charsets.UTF_8)
                con.setFixedLengthStreamingMode(data.size)
                con.outputStream.use { it.write(data) }
            }
            val status = con.responseCode
            val stream = if (status in 200..299) con.inputStream else con.errorStream
            val result = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                ?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (status !in 200..299 || result == null) throw A3HttpError(status,
                if(result?.optString("code")=="DATA_NOT_READY") "DATA_NOT_READY · 正式景区尚未发布，未切换旅程。" else result?.optString("detail").orEmpty().ifBlank { "服务暂不可用（HTTP $status）" }
            )
            return result
        } finally {
            con.disconnect()
        }
    }

    private fun run(apply: suspend (JSONObject) -> Unit, fetch: () -> JSONObject) {
        if (busy) return
        busy = true
        error = ""
        canRetry = false
        retryAction = null
        viewModelScope.launch {
            try {
                apply(withContext(Dispatchers.IO) { fetch() })
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                error = if (e is java.io.IOException)
                    "连接失败，请在首页检查云端连接或本机联调设置，然后重试。" else
                    e.message ?: "操作未完成，请重试。"
                // A 409 needs a fresh server revision. Replaying it cannot advance a journey.
                if (e is java.io.IOException || (e is A3HttpError && e.status !in listOf(400, 409, 422, 504))) {
                    retryAction = { run(apply, fetch) }
                    canRetry = true
                }
            } finally {
                generating = false
                busy = false
            }
        }
    }

    private fun receive(data: JSONObject) {
        snapshot = data
        if (!data.isNull("prologue")) {
            val token = data.getString("token")
            saves = rememberJourney(saves, A3Save(token, data.optString("title").ifBlank { "已存旅程" }))
            val catalogue = JSONArray(saves.map { JSONObject().put("token", it.token).put("title", it.title) })
            prefs.edit().putString("token", token).putString("journeys", catalogue.toString()).apply()
        }
    }

    fun loadCatalog() = run({ catalog = it }) { request("/catalog") }

    fun preview(theme: String, role: String, minutes: Int, place: String) = run(::receive) {
        request("/preview", JSONObject().put("theme", theme).put("role", role)
            .put("minutes", minutes).put("start", place))
    }

    var t1 by mutableStateOf<JSONObject?>(null)
        private set

    var story by mutableStateOf<JSONObject?>(null)
        private set
    var generating by mutableStateOf(false)
        private set
    private var previous: Pair<JSONObject, JSONObject?>? = null

    fun plan(body: JSONObject) = run(::showPlan) {
        request("/a4/v2/preview", body).also { validatePreview(it, body.getInt("minutes")) }
    }

    internal var observation by mutableStateOf<Observation?>(null)
    internal var formal by mutableStateOf<FormalTrip?>(null)
        private set
    internal fun bindConfirmed(service:everlogue.trip.dynamic.DynamicTripService, photos:RegisteredPhotos, pack:everlogue.trip.dynamic.PackIdentity?=null) {
        check(formal==null)
        formal=FormalTrip(service,viewModelScope,photos,pack)
    }
    internal val shelf = Shelf(app)
    var cardPhoto by mutableStateOf<android.graphics.Bitmap?>(null)
    var cardWriting by mutableStateOf("")
    val testDrafts = mutableMapOf<String, String>()
    var exercise by mutableStateOf<JSONObject?>(null)
        private set
    fun interact(attempt: JSONObject? = null, picture: android.graphics.Bitmap? = null, writing: String? = null) {
        val candidate = t1 ?: return
        val body = outlineBody(candidate).put("attempt", attempt)
        run({ if (t1 === candidate) {
            if (attempt?.optString("status") in listOf("NEXT","FINISH","CANCELLED","REFUSED")) {
                testDrafts.clear()
                observation=null
            }
            if (attempt?.optString("status") in listOf("SUBMITTED","REFUSED","CANCELLED")) {
                when (attempt?.optJSONObject("binding")?.optString("taskType")) {
                    "PHOTO" -> cardPhoto=picture
                    "WRITE" -> cardWriting=writing.orEmpty()
                }
            }
            if (it.optBoolean("end")) shelf.archive(candidate.getString("tripId"),it)
            exercise = it
        } }) { request("/a4/test-task", body) }
    }

    var practiceMenu by mutableStateOf<JSONObject?>(null)
        private set

    fun listPractice(theme: String, role: String) = run({ practiceMenu = it }) {
        request("/a4/practice/menu", JSONObject().put("theme",theme).put("role",role))
            .put("theme",theme).put("role",role)
    }

    fun startPractice(selection: JSONObject) = run({ result ->
        showPlan(result)
        exercise = result.getJSONObject("first")
    }) {
        val result = request("/a4/practice/start", selection)
        require(result.optBoolean("practice") && result.words("source") == "NARRATIVE_TEST")
        result.put("first", request("/a4/test-task", outlineBody(result)))
    }

    fun storyTest(role: String) = run(::showPlan) {
        request("/a4/test-preview", JSONObject().put("role", role)).also {
            require(it.getString("source") == "NARRATIVE_TEST")
        }
    }

    private fun showPlan(data: JSONObject) {
        data.getString("candidateRef")
        data.getString("tripId")
        previous = null
        story = null
        observation=null
        cardPhoto=null
        cardWriting=""
        testDrafts.clear()
        exercise = null
        t1 = data
    }

    fun generate() {
        val candidate = t1 ?: return
        if (busy || story != null) return
        generating = true
        run({ story = it }) { request("/a4/outline", outlineBody(candidate)) }
    }

    val hasPrevious get() = previous != null
    fun reopen() {
        if (!busy) previous?.let { (plan, copy) ->
            home()
            t1 = plan
            story = copy
        }
    }

    fun restore() {
        val token = snapshot?.optString("token") ?: saves.firstOrNull()?.token ?: return
        restoreSaved(token)
    }

    fun restoreSaved(token: String) {
        if (!sessionToken.matches(token)) return
        run(::receive) { request("/session/$token") }
    }

    fun retry() { retryAction?.invoke() }

    fun home() {
        if (!busy) {
            snapshot = null
            if (t1?.optBoolean("practice")==true) {
                observation=null
                cardWriting=""
                cardPhoto=null
            }
            t1?.let { if (!it.optBoolean("practice")) previous = it to story else { exercise = null; testDrafts.clear() } }
            story = null
            t1 = null
            error = ""
            retryAction = null
            canRetry = false
        }
    }

    fun command(action: String, text: String = "", omit: Boolean = false,
                file: File? = null, channel: String = "text", done: () -> Unit = {}) {
        val prior = snapshot ?: return
        run({ receive(it); done() }) {
            val body = requestBody(prior.getInt("rev"), action, text, omit)
            if (file != null) {
                require(file.isFile && file.length() in 1L..8_388_608L) { "请选择不超过 8 MiB 的媒体。" }
                body.put("channel", channel).put("encoded", Base64.encodeToString(file.readBytes(), Base64.NO_WRAP))
            }
            request("/session/" + prior.getString("token"), body)
        }
    }
}
