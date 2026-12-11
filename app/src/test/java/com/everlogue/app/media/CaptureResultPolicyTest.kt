package com.everlogue.app.media

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureResultPolicyTest {
    @Test
    fun cancelledCaptureIsDiscarded() {
        assertEquals(CaptureDisposition.DISCARD_CANCELLED, CaptureResultPolicy.decide(saved = false, fileSize = 4096))
    }

    @Test
    fun emptyCaptureIsDiscarded() {
        assertEquals(CaptureDisposition.DISCARD_EMPTY, CaptureResultPolicy.decide(saved = true, fileSize = 0))
    }

    @Test
    fun writtenCaptureIsImported() {
        assertEquals(CaptureDisposition.IMPORT, CaptureResultPolicy.decide(saved = true, fileSize = 4096))
    }

    @Test
    fun ownCaptureAuthorityIsRecognised() {
        assertTrue(CaptureResultPolicy.isOwnCapture("com.everlogue.app.photos", "com.everlogue.app"))
        assertFalse(CaptureResultPolicy.isOwnCapture("com.android.providers.media.documents", "com.everlogue.app"))
        assertFalse(CaptureResultPolicy.isOwnCapture(null, "com.everlogue.app"))
    }
}