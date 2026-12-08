package com.example.domain.lyrics

import com.example.domain.model.SyncStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LrcParserTest {

    @Test
    fun parsesStandardLrcAndSynthesizesWordTimings() {
        val raw = """
            [00:10.00]Hello glowing world
            [00:14.00]Second line here
        """.trimIndent()

        val doc = LrcParser.parse(raw, null, trackDurationMs = 30_000L)
        assertEquals(SyncStatus.SYNCED_LINE_LEVEL, doc.status)
        assertEquals(2, doc.lines.size)
        assertEquals(3, doc.lines[0].words.size)

        val (line0, word0) = LrcParser.findActivePosition(doc.lines, 10_100L, 0L)
        assertEquals(0, line0)
        assertEquals(0, word0)

        val (line0End, wordLast) = LrcParser.findActivePosition(doc.lines, 13_400L, 0L)
        assertEquals(0, line0End)
        assertEquals(2, wordLast)

        val (line1, _) = LrcParser.findActivePosition(doc.lines, 14_200L, 0L)
        assertEquals(1, line1)
    }

    @Test
    fun parsesEnhancedLrcWordTags() {
        val raw = "[00:05.00]<00:05.00>Feel <00:05.60>the <00:06.10>beat"
        val doc = LrcParser.parse(raw, null, trackDurationMs = 20_000L)

        assertEquals(SyncStatus.SYNCED_WORD_LEVEL, doc.status)
        assertEquals("Feel the beat", doc.lines[0].text)
        assertEquals(3, doc.lines[0].words.size)
        assertEquals(5_600L, doc.lines[0].words[1].startMs)

        val (lineIdx, wordIdx) = LrcParser.findActivePosition(doc.lines, 6_200L, 0L)
        assertEquals(0, lineIdx)
        assertEquals(2, wordIdx)
        assertTrue(doc.lines[0].words[2].text == "beat")
    }
}
