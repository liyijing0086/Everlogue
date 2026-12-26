package com.everlogue.app.a3

import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import org.json.JSONArray
import org.json.JSONObject

internal fun departureTime(input: String): String {
    val zone = ZoneId.of("Asia/Shanghai")
    val format = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT)
    val time = if (input.isBlank()) LocalDateTime.now(zone).withNano(0)
        else LocalDateTime.parse(input.trim(), format)
    return time.atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)
}

internal fun t1Body(theme: String, role: String, start: String, end: String,
                    minutes: Int, time: String, tags: String): JSONObject =
    JSONObject().put("theme", theme).put("role", role).put("start", start).put("end", end)
        .put("minutes", minutes).put("startTime", time)
        .put("preferences", JSONArray(tags.split(',', '，').map { it.trim() }.filter { it.isNotEmpty() }))

internal fun validatePreview(data: JSONObject, limit: Int) {
    val ids = data.optJSONArray("placeIdsInOrder")
    require(data.optString("source") in listOf("T1", "SYNTHETIC") &&
        data.optInt("totalMinutes") in 1..limit && ids != null && ids.length() > 0 &&
        (0 until ids.length()).all { ids.optString(it).matches(Regex("[a-z][a-z0-9_]*")) }) {
        "联合规划响应无效，请重新规划。"
    }
}

internal fun outlineBody(candidate: JSONObject) = JSONObject()
    .put("tripId", candidate.getString("tripId"))
    .put("candidateRef", candidate.getString("candidateRef"))
