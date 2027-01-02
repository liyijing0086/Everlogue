package com.everlogue.app.a3

private val narrativeTags = setOf("背景", "旁白", "心理", "动作")

internal data class StoryBeat(val kind: String, val speaker: String, val text: String)

private val storyMarker = Regex("【([一-龥]{1,8})】")

private fun splitSentences(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    val pattern = Regex("[^。！？!?\\n]+[。！？!?]?[”’\\\"』」]?")
    return pattern.findAll(raw.replace("\r", "")).map { it.value.trim() }.filter { it.isNotEmpty() }.toList()
}

private fun plainText(text: String): String =
    text.replace("“", "").replace("”", "").replace("\"", "").trim()

internal fun parseOpening(raw: String): List<StoryBeat> {
    if (raw.isBlank()) return emptyList()
    val matches = storyMarker.findAll(raw).toList()
    if (matches.isEmpty()) return splitSentences(raw).map { StoryBeat("旁白", "旁白", it) }
    val beats = mutableListOf<StoryBeat>()
    val prefix = raw.substring(0, matches.first().range.first)
    splitSentences(prefix).forEach { beats.add(StoryBeat("旁白", "旁白", it)) }
    matches.forEachIndexed { index, match ->
        val kind = match.groupValues[1]
        val start = match.range.last + 1
        val end = if (index + 1 < matches.size) matches[index + 1].range.first else raw.length
        splitSentences(raw.substring(start, end)).forEach { sentence ->
            val narration = kind in narrativeTags
            val label = if (narration || kind == "引路人") kind else "对话"
            beats.add(StoryBeat(label, kind, if (narration) sentence else plainText(sentence)))
        }
    }
    return beats
}

internal fun parsePlain(raw: String, kind: String, speaker: String): List<StoryBeat> =
    splitSentences(raw).map { StoryBeat(kind, speaker, plainText(it)) }

// Only the continuous pre-dialogue portion belongs on the reading pages.
internal fun splitStory(raw: String): Pair<List<StoryBeat>, List<StoryBeat>> {
    val all = parseOpening(raw)
    val intro = all.takeWhile { it.kind in narrativeTags }
    return intro to all.drop(intro.size)
}
