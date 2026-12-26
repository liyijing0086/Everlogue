package com.everlogue.app.a3

class ExerciseTest {
    @org.junit.Test fun requiresBothGrants() {
        for (ai in listOf(false,true)) for (npc in listOf(false,true))
            org.junit.Assert.assertEquals(ai && npc, disclose(ai,npc))
    }

    @org.junit.Test fun practicePromptsReflectModality() {
        org.junit.Assert.assertTrue(practiceLabel("LISTEN").contains("不录人声"))
        org.junit.Assert.assertTrue(practiceLabel("DIALOGUE").contains("提问"))
        org.junit.Assert.assertTrue(practiceLabel("READ").contains("资料"))
    }
}
