package com.everlogue.app.a3

class ExerciseTest {
    @org.junit.Test fun requiresBothGrants() {
        for (ai in listOf(false,true)) for (npc in listOf(false,true))
            org.junit.Assert.assertEquals(ai && npc, disclose(ai,npc))
    }
}