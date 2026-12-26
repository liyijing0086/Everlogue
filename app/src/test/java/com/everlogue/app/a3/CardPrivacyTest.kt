package com.everlogue.app.a3

import org.json.JSONObject
import org.junit.Test
import org.junit.Assert.*

class CardPrivacyTest {
    @Test fun privateByDefault() {
        val summary=JSONObject().put("title","选择伞").put("short","秘密").put("story","传说")
        assertFalse(cardLines(summary,false,"").joinToString().contains("秘密"))
        assertTrue(cardLines(summary,true,"公开文字").contains("公开文字"))
        assertFalse(cardLines(summary,false,"").contains("公开文字"))
    }
}