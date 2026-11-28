package com.example.lyrics

import androidx.compose.runtime.Immutable

@Immutable
data class LyricWord(
    val text: String,
    val startMs: Long,
    val endMs: Long,
)

@Immutable
data class LyricLine(
    val startMs: Long,
    val endMs: Long,
    val text: String,
    val words: List<LyricWord> = emptyList(),
    val isRightAligned: Boolean = false,
)

@Immutable
data class LyricsDocument(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val sourceName: String,
) {
    val isEmpty: Boolean get() = lines.isEmpty()
}

object LrcParser {
    private val lineTimeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val wordTimeRegex = Regex("""<(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?>([^<]*)""")

    fun parseLrc(raw: String, sourceName: String): LyricsDocument? {
        val entries = mutableListOf<Pair<Long, String>>()
        for (rawLine in raw.lines()) {
            val matches = lineTimeRegex.findAll(rawLine).toList()
            if (matches.isEmpty()) continue
            val content = rawLine.replace(lineTimeRegex, "").trim()
            for (m in matches) {
                val ms = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
                entries.add(ms to content)
            }
        }
        if (entries.isEmpty()) return null
        val sorted = entries.sortedBy { it.first }
        val lines = sorted.mapIndexed { idx, (start, body) ->
            val nextStart = sorted.getOrNull(idx + 1)?.first ?: (start + 4500L)
            val end = nextStart.coerceAtLeast(start + 800L)
            val isRight = body.startsWith("v2:", true) || body.startsWith("bg:", true)
            val cleanBody = body.removePrefix("v2:").removePrefix("v1:").removePrefix("bg:").trim()
            val words = parseEnhancedWords(cleanBody, start, end)
            val displayText = if (words.isNotEmpty()) {
                words.joinToString("") { it.text }.trim()
            } else {
                cleanBody
            }
            LyricLine(
                startMs = start,
                endMs = end,
                text = displayText,
                words = words,
                isRightAligned = isRight,
            )
        }.filter { it.text.isNotBlank() || it.words.isNotEmpty() }

        return if (lines.isEmpty()) null else LyricsDocument(lines, isSynced = true, sourceName = sourceName)
    }

    fun parsePlain(raw: String, sourceName: String): LyricsDocument? {
        val lines = raw.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .mapIndexed { idx, text ->
                LyricLine(
                    startMs = idx * 3500L,
                    endMs = (idx + 1) * 3500L,
                    text = text,
                )
            }
        return if (lines.isEmpty()) null else LyricsDocument(lines, isSynced = false, sourceName = sourceName)
    }

    private fun parseEnhancedWords(body: String, lineStart: Long, lineEnd: Long): List<LyricWord> {
        val matches = wordTimeRegex.findAll(body).toList()
        if (matches.isEmpty()) return emptyList()
        return matches.mapIndexedNotNull { idx, m ->
            val text = m.groupValues[4]
            if (text.isEmpty()) return@mapIndexedNotNull null
            val ws = toMillis(m.groupValues[1], m.groupValues[2], m.groupValues[3])
            val we = matches.getOrNull(idx + 1)?.let {
                toMillis(it.groupValues[1], it.groupValues[2], it.groupValues[3])
            } ?: lineEnd
            LyricWord(text = text, startMs = ws.coerceAtLeast(lineStart), endMs = we.coerceAtLeast(ws + 120L))
        }
    }

    private fun toMillis(minStr: String, secStr: String, fracStr: String): Long {
        val m = minStr.toLongOrNull() ?: 0L
        val s = secStr.toLongOrNull() ?: 0L
        val frac = when (fracStr.length) {
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return (m * 60L + s) * 1000L + frac
    }
}
