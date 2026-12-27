package com.everlogue.app.a3

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class A5Test {
    @Test fun archive() {
        val card=JSONObject().put("summary",JSONObject().put("story","断桥")).put("jpeg","secret")
        val saved=JSONObject(archiveEntry("a",card).toString())
        assertFalse(saved.has("jpeg"))
        assertEquals("断桥",saved.getJSONObject("summary").getString("story"))
    }
    @Test fun isolation() {
        val item=JSONObject().put("trip","a").put("local",true).put("card",true)
        assertTrue(usable(item,"a"))
        assertFalse(usable(item,"b"))
        item.put("card",false)
        assertFalse(usable(item,"a"))
    }
    @Test fun version() {
        val call=ToolCall("v1","bridge","a","识景")
        assertNotEquals(call,call.copy(binding="v2"))
    }
    @Test fun geo() { assertEquals("杭州 西湖景区 断桥残雪",mapQuery(" 断桥残雪 ")) }

    @Test fun validBindingOnly() {
        val b=JSONObject().put("tripId","one").put("placeId","bridge").put("stateVersion",1)
        val call=ToolCall(b.toString(),"bridge","one","识景")
        assertTrue(call.matches(b))
        assertFalse(call.copy(trip="two").matches(b))
        assertFalse(call.matches(b.put("stateVersion",2)))
        assertFalse(call.matches(null))
    }
    @Test fun uncertainStopNeverRoutesToStart() {
        assertNull(nextPlace(listOf("a","b"),"removed",null))
        assertNull(nextPlace(listOf("a","b","a"),"a",null))
        assertEquals("b",nextPlace(listOf("a","b"),"a",null))
        assertNull(nextPlace(listOf("a","b"),"b",null))
    }
    @Test fun corruptOrMismatchedHistoryIsIgnored() {
        val record=archiveEntry("one",JSONObject().put("summary",JSONObject())).put("created",1)
        assertNotNull(readShelfEntry("trip:one",record.toString()))
        assertNull(readShelfEntry("trip:two",record.toString()))
        record.remove("summary")
        assertNull(readShelfEntry("trip:one",record.toString()))
        assertNull(readShelfEntry("item:one","{"))
    }
}
