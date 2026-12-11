package com.everlogue.app.media

/**
 * What the current build can actually play. Only the single Debug tone exists today; a phrase
 * without audio stays selectable but cannot unlock confirmation, and its label never claims to be
 * verified Hangzhou dialect.
 */
object DialectAudioCatalog {
    const val DEV_TONE_PHRASE_ID = "phrase_01"

    fun hasAudio(phraseId: String?): Boolean = phraseId == DEV_TONE_PHRASE_ID

    fun statusLabel(phraseId: String?): String = when {
        phraseId == null -> "短句待配置"
        hasAudio(phraseId) -> "开发提示音（非正式方言）"
        else -> "暂无可用音频，待内容方交付后开放试听"
    }
}