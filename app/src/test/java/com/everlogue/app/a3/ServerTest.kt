package com.everlogue.app.a3

import org.junit.Assert.*
import org.junit.Test

class ServerTest {
    @Test fun requireTrustedTransportAndValidCode() {
        val code="a".repeat(40)
        TourServer(USB_ORIGIN,"")
        TourServer("https://example.org",code)
        for (url in listOf("http://example.org","https://u@example.org","https://example.org/path",
            "https://example.org?x","https://example.org#secret",USB_ORIGIN))
            assertTrue(runCatching { TourServer(url,code) }.isFailure)
        assertTrue(runCatching { TourServer("https://example.org","") }.isFailure)
    }
}