package com.everlogue.app.trip

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Debug instrumentation only. The host provides a synthetic, read-only trip. */
internal class ProtocolProbe {
    val trace = UUID.randomUUID().toString().replace("-", "")
    private val endpoint = "http://127.0.0.1:8001"

    private fun request(path: String, body: JSONObject? = null, expected: Int = 200): JSONObject {
        val connection = URL(endpoint + path).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 4000
            connection.readTimeout = 30000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("X-Request-ID", trace)
            if (body != null) {
                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.outputStream.use { it.write(body.toString().toByteArray()) }
            }
            val status = connection.responseCode
            check(connection.getHeaderField("X-Request-ID") == trace) { "$path correlation" }
            check(status == expected) { "$path HTTP $status" }
            val stream = if (status >= 400) connection.errorStream else connection.inputStream
            return JSONObject(stream.bufferedReader().use { it.readText() })
        } finally {
            connection.disconnect()
        }
    }

    private fun checkBase(candidate: JSONObject, base: JSONObject) {
        val returned = candidate.getJSONObject("base")
        for (key in listOf("tripId", "schemaVersion", "scenePackId", "scenePackVersion",
            "planVersion", "stateVersion")) {
            check(returned.get(key) == base.get(key)) { "base.$key" }
        }
        check(candidate.getJSONArray("projectedFactIds").length() > 0)
        check(candidate.getJSONObject("preview").getInt("totalMinutes") > 0)
    }

    fun run(badPort: Int) {
        require(badPort in 1..65535 && badPort != 8001)
        val wrong = URL("http://127.0.0.1:$badPort/health").openConnection() as HttpURLConnection
        try {
            wrong.connectTimeout = 3000
            wrong.readTimeout = 3000
            wrong.instanceFollowRedirects = false
            error("wrong port returned HTTP ${wrong.responseCode}")
        } catch (_: java.io.IOException) {
            android.util.Log.i("P51", "trace=$trace stage=address transport=unreachable")
        } finally {
            wrong.disconnect()
        }
        val health = request("/health")
        check(health.getString("status") == "ok" && health.get("model_available") is Boolean)
        val content = request("/a3/catalog")
        check(content.getBoolean("t1Available") && content.getJSONArray("places").length() == 10)
        val sample = request("/fixture")
        if (sample.optBoolean("tour")) {
            check(request("/a4/tour/menu").getJSONArray("themes").length() > 0)
            fun id() = UUID.randomUUID().toString().replace("-", "")
            val ticket = id()
            val setup = JSONObject().put("theme", "romance").put("role", "scholar")
                .put("start", "duanqiao").put("end", "leifeng_pagoda")
                .put("minutes", 90).put("hour", 9).put("preference", "故事")
            fun action(op: String) = JSONObject().put("trip", ticket).put("command", id()).put("op", op)
            val preview = request("/a4/tour/action", action("plan").put("setup", setup))
            check(preview.getString("trip") == ticket && preview.getString("phase") == "preview")
            check(preview.getJSONArray("route").length() == 4 && preview.getInt("minutes") in 1..90)
            val resumed = request("/a4/tour/action", action("resume").put("version", preview.getInt("version")))
            check(resumed == preview || resumed.toString() == preview.toString())
        }
        val plan = sample.getJSONObject("plan")
        val pack = sample.getJSONObject("pack")
        val starting = plan.getJSONObject("base")
        check(pack.getString("scenePackId") == starting.getString("scenePackId"))
        check(pack.getInt("scenePackVersion") == starting.getInt("scenePackVersion"))
        fun containsId(key: String, field: String) {
            val ids = pack.getJSONArray(key)
            check((0 until ids.length()).any { ids.getString(it) == plan.getString(field) }) { field }
        }
        containsId("roles", "roleId")
        containsId("themes", "themeId")
        containsId("places", "startPlaceId")
        containsId("places", "endPlaceId")
        val initial = request("/plan", plan).getJSONObject("candidate")
        checkBase(initial, plan.getJSONObject("base"))
        check(initial.getString("operation") == "PLAN")
        val repair = sample.getJSONObject("repair")
        val original = repair.getJSONObject("snapshot").getJSONObject("request")
        val base = original.getJSONObject("base")
        check(base.getString("tripId") == starting.getString("tripId"))
        check(base.getInt("planVersion") == 2 && base.getInt("stateVersion") == 7)
        check(base.getString("scenePackId") == starting.getString("scenePackId"))
        check(base.getInt("scenePackVersion") == starting.getInt("scenePackVersion"))
        check(original.getString("roleId") == plan.getString("roleId"))
        check(original.getString("themeId") == plan.getString("themeId"))
        val fixed = request("/replan", repair).getJSONObject("candidate")
        checkBase(fixed, base)
        check(fixed.getString("operation") == "REPLAN")
        val input = JSONObject().put("base", base)
            .put("text", "我不想去下一站了，而且只剩下半个小时，希望能够继续现在的故事。")
        val answer = request("/a4/v2/adjust", input)
        val candidate = answer.getJSONObject("candidate")
        checkBase(candidate, base)
        check(answer.getBoolean("requiresConfirmation") && answer.getJSONObject("trace").getInt("writes") == 0)
        check(answer.getJSONObject("dialogue").getString("text").isNotBlank())
        check(candidate.getJSONObject("preview").getInt("totalMinutes") == 27)
        check(candidate.getJSONObject("preview").getJSONArray("placeIdsInOrder").toString() ==
            fixed.getJSONObject("preview").getJSONArray("placeIdsInOrder").toString())
        val bad = JSONObject(plan.toString())
        bad.getJSONObject("base").put("schemaVersion", "unknown")
        check(request("/plan", bad, 400).has("error"))
        bad.put("base", plan.getJSONObject("base"))
        bad.put("budgetMinutes", JSONObject.NULL)
        check(request("/plan", bad, 400).has("error"))
        bad.remove("budgetMinutes")
        check(request("/plan", bad, 400).has("error"))
    }
}
