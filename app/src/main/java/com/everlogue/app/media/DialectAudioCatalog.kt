package com.everlogue.app.media

/**
 * The two existing Debug Mandarin samples. Unknown phrases cannot unlock playback confirmation.
 * These samples do not establish verified Hangzhou pronunciation or publication rights.
 */
object DialectAudioCatalog {
    const val DEV_TONE_PHRASE_ID = "phrase_01"

    fun assetName(phraseId: String?): String? = when (phraseId) {
        "phrase_01" -> "mandarin_greeting.wav"
        "phrase_02" -> "mandarin_farewell.wav"
        else -> null
    }

    fun hasAudio(phraseId: String?): Boolean = assetName(phraseId) != null

    fun statusLabel(phraseId: String?): String = when {
        phraseId == null -> "短句待配置"
        hasAudio(phraseId) -> "普通话开发试音（非正式方言，待核实）"
        else -> "暂无可用音频，待内容方交付后开放试听"
    }
}
