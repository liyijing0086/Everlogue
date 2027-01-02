package com.everlogue.app.a3

import org.junit.Assert.*
import org.junit.Test

class StoryPlaybackTest {
    @Test fun preservesDialogueAndActions() {
        val (intro, play) = splitStory("【背景】临安。【旁白】清明。【许仙】“来啦？”【我】早。【动作】他笑了。【引路人】请上船。【小青】慢着！")
        assertEquals(listOf("背景", "旁白"), intro.map { it.kind })
        assertEquals(listOf("许仙", "我", "动作", "引路人", "小青"), play.map { it.speaker })
        assertEquals("来啦？", play.first().text)
        assertEquals("动作", play[2].kind)
    }

    @Test fun oldChaptersStillRead() {
        assertEquals(2, splitStory("旧稿。两句话。").first.size)
        assertEquals("引路人", splitStory("【背景】旧事。【引路人】看。").second.single().speaker)
        assertTrue(splitStory("").second.isEmpty())
    }
}
