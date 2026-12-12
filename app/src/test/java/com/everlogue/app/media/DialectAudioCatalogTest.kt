package com.everlogue.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DialectAudioCatalogTest {
    @Test
    fun bothExistingMandarinSamplesHaveAudioAndUnknownPhrasesDoNot() {
        assertTrue(DialectAudioCatalog.hasAudio("phrase_01"))
        assertTrue(DialectAudioCatalog.hasAudio("phrase_02"))
        assertEquals("mandarin_greeting.wav", DialectAudioCatalog.assetName("phrase_01"))
        assertEquals("mandarin_farewell.wav", DialectAudioCatalog.assetName("phrase_02"))
        assertFalse(DialectAudioCatalog.hasAudio("unknown"))
        assertFalse(DialectAudioCatalog.hasAudio(null))
    }

    @Test
    fun labelsNeverClaimVerifiedDialectAudio() {
        for (phrase in listOf("phrase_01", "phrase_02")) {
            assertTrue(DialectAudioCatalog.statusLabel(phrase).contains("非正式方言"))
            assertTrue(DialectAudioCatalog.statusLabel(phrase).contains("待核实"))
        }
        assertTrue(DialectAudioCatalog.statusLabel("unknown").contains("暂无"))
    }
}
