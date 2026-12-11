package com.everlogue.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialectAudioCatalogTest {
    @Test
    fun onlyTheDebugTonePhraseHasAudio() {
        assertTrue(DialectAudioCatalog.hasAudio("phrase_01"))
        assertFalse(DialectAudioCatalog.hasAudio("phrase_02"))
        assertFalse(DialectAudioCatalog.hasAudio(null))
    }

    @Test
    fun labelsNeverClaimVerifiedDialectAudio() {
        assertEquals("开发提示音（非正式方言）", DialectAudioCatalog.statusLabel("phrase_01"))
        assertTrue(DialectAudioCatalog.statusLabel("phrase_02").contains("暂无"))
    }
}