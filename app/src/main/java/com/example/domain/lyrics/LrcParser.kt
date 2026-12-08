package com.example.domain.lyrics

import com.example.domain.model.LyricLine
import com.example.domain.model.LyricsDocument
import com.example.domain.model.SyncStatus
import com.example.domain.model.WordToken
import kotlin.math.max
import kotlin.math.min

object LrcParser {

    private val lineTagRegex = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val wordTagRegex = Regex("""<(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?>([^<]*)""")

    fun parse(
        syncedLrc: String?,
        plainLyrics: String?,
        trackDurationMs: Long,
        sourceName: String = "LRCLIB API",
        isInstrumental: Boolean = false
    ): LyricsDocument {
        if (isInstrumental) {
            val instrumentalLine = LyricLine(
                index = 0,
                startMs = 0L,
                endMs = max(trackDurationMs, 30_000L),
                text = "♪ Инструментальная композиция ♪",
                words = buildProportionalWords("♪ Инструментальная композиция ♪", 0L, max(trackDurationMs, 30_000L))
            )
            return LyricsDocument(
                lines = listOf(instrumentalLine),
                status = SyncStatus.INSTRUMENTAL,
                sourceName = sourceName
            )
        }

        if (!syncedLrc.isNullOrBlank()) {
            val parsed = parseSyncedLrc(syncedLrc, trackDurationMs)
            if (parsed.first.isNotEmpty()) {
                return LyricsDocument(
                    lines = parsed.first,
                    status = if (parsed.second) SyncStatus.SYNCED_WORD_LEVEL else SyncStatus.SYNCED_LINE_LEVEL,
                    sourceName = sourceName
                )
            }
        }

        if (!plainLyrics.isNullOrBlank()) {
            val lines = parsePlainLyrics(plainLyrics, trackDurationMs)
            if (lines.isNotEmpty()) {
                return LyricsDocument(
                    lines = lines,
                    status = SyncStatus.PLAIN_AUTO_TIMED,
                    sourceName = "$sourceName (авто-тайминг)"
                )
            }
        }

        return LyricsDocument(
            lines = emptyList(),
            status = SyncStatus.NONE,
            sourceName = sourceName
        )
    }

    private fun parseSyncedLrc(raw: String, trackDurationMs: Long): Pair<List<LyricLine>, Boolean> {
        data class RawEntry(val startMs: Long, val rawText: String, val hasWordTags: Boolean)

        val entries = mutableListOf<RawEntry>()
        var anyWordTags = false

        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach

            val matches = lineTagRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val lastMatchEnd = matches.last().range.last + 1
            val content = trimmed.substring(lastMatchEnd).trim()
            if (content.isEmpty()) return@forEach

            val hasInlineTags = wordTagRegex.containsMatchIn(content)
            if (hasInlineTags) anyWordTags = true

            for (m in matches) {
                val ms = parseTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                entries.add(RawEntry(ms, content, hasInlineTags))
            }
        }

        if (entries.isEmpty()) return emptyList<LyricLine>() to false

        entries.sortBy { it.startMs }
        val fallbackTotalMs = max(trackDurationMs, entries.last().startMs + 6_000L)

        val result = entries.mapIndexed { idx, entry ->
            val nextStart = if (idx + 1 < entries.size) {
                entries[idx + 1].startMs
            } else {
                fallbackTotalMs
            }
            val safeEndMs = max(entry.startMs + 800L, min(nextStart, entry.startMs + 12_000L))

            if (entry.hasWordTags) {
                val (cleanText, words) = parseEnhancedWordTokens(entry.rawText, entry.startMs, safeEndMs)
                LyricLine(
                    index = idx,
                    startMs = entry.startMs,
                    endMs = safeEndMs,
                    text = cleanText,
                    words = words
                )
            } else {
                val words = buildProportionalWords(entry.rawText, entry.startMs, safeEndMs)
                LyricLine(
                    index = idx,
                    startMs = entry.startMs,
                    endMs = safeEndMs,
                    text = entry.rawText,
                    words = words
                )
            }
        }

        return result to anyWordTags
    }

    private fun parseEnhancedWordTokens(
        content: String,
        lineStartMs: Long,
        lineEndMs: Long
    ): Pair<String, List<WordToken>> {
        val matches = wordTagRegex.findAll(content).toList()
        if (matches.isEmpty()) {
            return content to buildProportionalWords(content, lineStartMs, lineEndMs)
        }

        val cleanBuilder = StringBuilder()
        val rawTokens = mutableListOf<Triple<String, Long, Pair<Int, Int>>>()

        for (m in matches) {
            val wordStartMs = parseTimestamp(m.groupValues[1], m.groupValues[2], m.groupValues[3])
            val segment = m.groupValues[4]
            val trimmedWord = segment.trim()
            if (trimmedWord.isNotEmpty()) {
                if (cleanBuilder.isNotEmpty()) cleanBuilder.append(' ')
                val startChar = cleanBuilder.length
                cleanBuilder.append(trimmedWord)
                val endChar = cleanBuilder.length
                rawTokens.add(Triple(trimmedWord, wordStartMs, startChar to endChar))
            }
        }

        if (rawTokens.isEmpty()) {
            val stripped = wordTagRegex.replace(content) { it.groupValues[4] }.trim()
            return stripped to buildProportionalWords(stripped, lineStartMs, lineEndMs)
        }

        val tokens = rawTokens.mapIndexed { idx, (wordText, startMs, charRange) ->
            val endMs = if (idx + 1 < rawTokens.size) {
                max(startMs + 80L, rawTokens[idx + 1].second)
            } else {
                max(startMs + 150L, lineEndMs)
            }
            WordToken(
                text = wordText,
                startMs = startMs,
                endMs = endMs,
                startCharIndex = charRange.first,
                endCharIndex = charRange.second
            )
        }

        return cleanBuilder.toString() to tokens
    }

    fun buildProportionalWords(text: String, lineStartMs: Long, lineEndMs: Long): List<WordToken> {
        val wordRegex = Regex("""\S+""")
        val matches = wordRegex.findAll(text).toList()
        if (matches.isEmpty()) return emptyList()

        val activeWindowMs = max(500L, ((lineEndMs - lineStartMs) * 0.92f).toLong())
        val weights = matches.map { max(2, it.value.count { ch -> ch.isLetterOrDigit() }) }
        val totalWeight = max(1, weights.sum())

        var cursorMs = lineStartMs
        return matches.mapIndexed { idx, m ->
            val sliceMs = if (idx == matches.lastIndex) {
                max(120L, (lineStartMs + activeWindowMs) - cursorMs)
            } else {
                max(90L, (activeWindowMs * weights[idx]) / totalWeight)
            }
            val start = cursorMs
            val end = max(start + 80L, start + sliceMs)
            cursorMs = end
            WordToken(
                text = m.value,
                startMs = start,
                endMs = end,
                startCharIndex = m.range.first,
                endCharIndex = m.range.last + 1
            )
        }
    }

    private fun parsePlainLyrics(plain: String, trackDurationMs: Long): List<LyricLine> {
        val rawLines = plain.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (rawLines.isEmpty()) return emptyList()

        val totalMs = max(trackDurationMs, rawLines.size * 3_500L)
        val perLineMs = totalMs / rawLines.size

        return rawLines.mapIndexed { idx, lineText ->
            val start = idx * perLineMs
            val end = (idx + 1) * perLineMs
            LyricLine(
                index = idx,
                startMs = start,
                endMs = end,
                text = lineText,
                words = buildProportionalWords(lineText, start, end)
            )
        }
    }

    private fun parseTimestamp(minStr: String, secStr: String, fracStr: String): Long {
        val min = minStr.toLongOrNull() ?: 0L
        val sec = secStr.toLongOrNull() ?: 0L
        val ms = when (fracStr.length) {
            0 -> 0L
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            else -> fracStr.take(3).toLongOrNull() ?: 0L
        }
        return min * 60_000L + sec * 1_000L + ms
    }

    /**
     * Returns Pair(activeLineIndex, activeWordIndex) for the given playback position + sync offset.
     */
    fun findActivePosition(
        lines: List<LyricLine>,
        positionMs: Long,
        syncOffsetMs: Long
    ): Pair<Int, Int> {
        if (lines.isEmpty()) return -1 to -1
        val adjustedPos = positionMs + syncOffsetMs

        var low = 0
        var high = lines.lastIndex
        var activeLineIdx = -1

        while (low <= high) {
            val mid = (low + high) ushr 1
            if (lines[mid].startMs <= adjustedPos) {
                activeLineIdx = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        if (activeLineIdx == -1) return -1 to -1

        val activeLine = lines[activeLineIdx]
        if (activeLine.words.isEmpty()) return activeLineIdx to -1

        var wordIdx = activeLine.words.indexOfLast { it.startMs <= adjustedPos }
        if (wordIdx < 0) wordIdx = 0

        return activeLineIdx to wordIdx
    }
}
