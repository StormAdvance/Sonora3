package com.example.core.companion

import java.util.Locale

data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long
)

data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String = "",
    val transliteration: String = "",
    val isSynced: Boolean = true,
    val words: List<LyricWord> = emptyList(),
    val hasEmbeddedWordTimings: Boolean = false
)

data class ParsedLyrics(
    val lines: List<LyricLine> = emptyList(),
    val isSynced: Boolean = false,
    val embeddedOffsetMs: Long = 0L,
    val isRtl: Boolean = false,
    val hasWordTimings: Boolean = false
)

/**
 * Real LRC / enhanced word-synced lyrics parser, offset shifter, serializer, and RTL detector.
 * Detects [offset:±N] headers, parses multi-timestamps and <mm:ss.xx> enhanced word stamps,
 * estimates word timings by length when absent on synced lines, and falls back to plain unsynced
 * text without inventing fake 4-second line timestamps.
 *
 * Splits strictly by whitespace-delimited words, never characters, so Arabic shaping stays intact.
 */
object LrcParser {

    private val timeRegex = Regex("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?]")
    private val wordStampRegex = Regex("<(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?>")
    private val offsetRegex = Regex("^\\[offset:([+-]?\\d+)]$", RegexOption.IGNORE_CASE)
    private const val DEFAULT_LAST_LINE_DURATION_MS = 3500L
    private const val MIN_LINE_DURATION_MS = 400L
    private const val MAX_ESTIMATED_LINE_DURATION_MS = 12_000L

    fun parseDetailed(
        lrcText: String,
        translationText: String = "",
        transliterationText: String = "",
        userOffsetMs: Long = 0L
    ): ParsedLyrics {
        if (lrcText.isBlank()) return ParsedLyrics()
        val fileOffset = extractOffsetMs(lrcText)
        val totalOffset = fileOffset + userOffsetMs
        val hasTimestamps = timeRegex.containsMatchIn(lrcText)
        val rawLines = parseRaw(lrcText, totalOffset, hasTimestamps)
        val transMap = if (hasTimestamps) parseRaw(translationText, totalOffset, true).associateBy { it.timeMs } else emptyMap()
        val trlitMap = if (hasTimestamps) parseRaw(transliterationText, totalOffset, true).associateBy { it.timeMs } else emptyMap()

        val merged = if (hasTimestamps) {
            rawLines.mapIndexed { idx, line ->
                val nextTimeMs = rawLines.getOrNull(idx + 1)?.timeMs
                val lineDurationMs = if (nextTimeMs != null && nextTimeMs > line.timeMs) {
                    (nextTimeMs - line.timeMs).coerceIn(MIN_LINE_DURATION_MS, MAX_ESTIMATED_LINE_DURATION_MS)
                } else {
                    DEFAULT_LAST_LINE_DURATION_MS
                }
                val resolvedWords = if (line.hasEmbeddedWordTimings && line.words.isNotEmpty()) {
                    finalizeEmbeddedWordEndTimes(line.words, line.timeMs + lineDurationMs)
                } else {
                    estimateWordTimings(line.text, line.timeMs, lineDurationMs)
                }
                line.copy(
                    translation = transMap[line.timeMs]?.text.orEmpty(),
                    transliteration = trlitMap[line.timeMs]?.text.orEmpty(),
                    words = resolvedWords
                )
            }
        } else {
            rawLines.map { line ->
                line.copy(
                    translation = transMap[line.timeMs]?.text.orEmpty(),
                    transliteration = trlitMap[line.timeMs]?.text.orEmpty()
                )
            }
        }

        return ParsedLyrics(
            lines = merged,
            isSynced = hasTimestamps,
            embeddedOffsetMs = fileOffset,
            isRtl = isMostlyRtl(lrcText),
            hasWordTimings = merged.any { it.hasEmbeddedWordTimings }
        )
    }

    fun parse(
        lrcText: String,
        translationText: String = "",
        transliterationText: String = "",
        offsetMs: Long = 0L
    ): List<LyricLine> = parseDetailed(lrcText, translationText, transliterationText, offsetMs).lines

    fun extractOffsetMs(raw: String): Long {
        raw.lineSequence().forEach { line ->
            val m = offsetRegex.matchEntire(line.trim())
            if (m != null) {
                return m.groupValues[1].toLongOrNull() ?: 0L
            }
        }
        return 0L
    }

    /**
     * Spreads [durationMs] across whitespace-delimited words proportional to character length.
     * Never splits inside words so Arabic ligatures and combining marks stay intact.
     */
    fun estimateWordTimings(text: String, startMs: Long, durationMs: Long): List<LyricWord> {
        val tokens = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()
        val safeDuration = durationMs.coerceAtLeast(tokens.size * 60L)
        val totalWeight = tokens.sumOf { it.length.coerceAtLeast(1) }.coerceAtLeast(1)
        var cursor = startMs.coerceAtLeast(0L)
        val endLimit = startMs.coerceAtLeast(0L) + safeDuration
        return tokens.mapIndexed { idx, word ->
            val w = word.length.coerceAtLeast(1)
            val wordEnd = if (idx == tokens.lastIndex) {
                endLimit
            } else {
                val slice = (safeDuration * w) / totalWeight
                (cursor + slice.coerceAtLeast(40L)).coerceAtMost(endLimit)
            }
            val result = LyricWord(
                text = word,
                startMs = cursor,
                endMs = wordEnd.coerceAtLeast(cursor + 1L)
            )
            cursor = wordEnd
            result
        }
    }

    private fun parseMatchMs(match: MatchResult, offsetMs: Long): Long {
        val min = match.groupValues[1].toLongOrNull() ?: 0L
        val sec = match.groupValues[2].toLongOrNull() ?: 0L
        val fracStr = match.groupValues[3]
        val fracMs = when (fracStr.length) {
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return (min * 60_000L + sec * 1000L + fracMs + offsetMs).coerceAtLeast(0L)
    }

    /**
     * Parses enhanced LRC word timestamps (`<mm:ss.xx>word ...`) while preserving whole words.
     * Supports multiple whitespace-separated words between stamps by subdividing that span by length.
     */
    private fun parseEmbeddedWords(body: String, lineStartMs: Long, offsetMs: Long): List<LyricWord> {
        val matches = wordStampRegex.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()

        data class Segment(val startMs: Long, val text: String)
        val segments = mutableListOf<Segment>()

        val prefix = body.substring(0, matches.first().range.first).trim()
        if (prefix.isNotEmpty()) {
            segments.add(Segment(lineStartMs, prefix))
        }
        matches.forEachIndexed { idx, m ->
            val segStart = parseMatchMs(m, offsetMs)
            val nextStart = if (idx < matches.lastIndex) matches[idx + 1].range.first else body.length
            val segText = body.substring(m.range.last + 1, nextStart).trim()
            if (segText.isNotEmpty()) {
                segments.add(Segment(segStart, segText))
            }
        }
        if (segments.isEmpty()) return emptyList()

        val words = mutableListOf<LyricWord>()
        segments.forEachIndexed { idx, seg ->
            val nextSegStart = segments.getOrNull(idx + 1)?.startMs
            val tokens = seg.text.split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.size == 1) {
                val endMs = if (nextSegStart != null && nextSegStart > seg.startMs) nextSegStart else seg.startMs
                words.add(LyricWord(text = tokens[0], startMs = seg.startMs, endMs = endMs))
            } else if (tokens.size > 1) {
                val span = if (nextSegStart != null && nextSegStart > seg.startMs) {
                    nextSegStart - seg.startMs
                } else {
                    (tokens.size * 350L)
                }
                words.addAll(estimateWordTimings(seg.text, seg.startMs, span))
            }
        }
        return words
    }

    private fun finalizeEmbeddedWordEndTimes(words: List<LyricWord>, lineEndMs: Long): List<LyricWord> {
        if (words.isEmpty()) return words
        return words.mapIndexed { idx, w ->
            val nextStart = words.getOrNull(idx + 1)?.startMs
            val resolvedEnd = when {
                w.endMs > w.startMs -> w.endMs
                nextStart != null && nextStart > w.startMs -> nextStart
                lineEndMs > w.startMs -> lineEndMs
                else -> w.startMs + 350L
            }
            w.copy(endMs = resolvedEnd)
        }
    }

    private fun parseRaw(raw: String, offsetMs: Long, hasTimestamps: Boolean): List<LyricLine> {
        if (raw.isBlank()) return emptyList()
        val out = mutableListOf<LyricLine>()
        raw.lineSequence().forEach { line ->
            val trimmed = line.trim()
            if (trimmed.isEmpty()) return@forEach
            // Skip metadata headers like [ar:...], [ti:...], [al:...], [offset:...]
            if (trimmed.matches(Regex("^\\[[a-zA-Z]+:.*]$"))) return@forEach
            val matches = timeRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                if (!hasTimestamps) {
                    out.add(LyricLine(timeMs = 0L, text = trimmed, isSynced = false))
                }
            } else {
                val bodyWithoutLineTimes = trimmed.replace(timeRegex, "").trim()
                val hasWordStamps = wordStampRegex.containsMatchIn(bodyWithoutLineTimes)
                val cleanedText = bodyWithoutLineTimes
                    .replace(wordStampRegex, " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (cleanedText.isNotEmpty()) {
                    matches.forEach { m ->
                        val t = parseMatchMs(m, offsetMs)
                        val embeddedWords = if (hasWordStamps) {
                            parseEmbeddedWords(bodyWithoutLineTimes, t, offsetMs)
                        } else {
                            emptyList()
                        }
                        out.add(
                            LyricLine(
                                timeMs = t,
                                text = cleanedText,
                                isSynced = true,
                                words = embeddedWords,
                                hasEmbeddedWordTimings = hasWordStamps && embeddedWords.isNotEmpty()
                            )
                        )
                    }
                }
            }
        }
        return if (hasTimestamps) out.sortedBy { it.timeMs } else out
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || lines.none { it.isSynced }) return -1
        var idx = -1
        for (i in lines.indices) {
            if (lines[i].timeMs <= positionMs) idx = i else break
        }
        return idx
    }

    fun formatLrc(lines: List<LyricLine>): String = buildString {
        lines.sortedBy { it.timeMs }.forEach { line ->
            val totalMs = line.timeMs.coerceAtLeast(0L)
            val mins = totalMs / 60_000L
            val secs = (totalMs % 60_000L) / 1000L
            val centis = (totalMs % 1000L) / 10L
            appendLine(String.format(Locale.US, "[%02d:%02d.%02d]%s", mins, secs, centis, line.text))
        }
    }

    fun isMostlyRtl(text: String): Boolean {
        val rtlCount = text.count { it in '\u0600'..'\u06FF' || it in '\u0590'..'\u05FF' }
        val ltrCount = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return rtlCount > ltrCount
    }
}
