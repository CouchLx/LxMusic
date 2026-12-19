package com.example.lxmusic.ui.lyrics

/*
 * NeriPlayer - A unified Android player for streaming music and videos from multiple online platforms.
 * Copyright (C) 2025-2025 NeriPlayer developers
 * https://github.com/cwuom/NeriPlayer
 *
 * This software is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this software.
 * If not, see <https://www.gnu.org/licenses/>.
 *
 * File: moe.ouom.neriplayer.ui.component.lyrics/SyncedLyricsView (parsers)
 */

// YRC 音节固定为三元组 (start,dur,0)；二元组 (start,dur) 是 QQ QRC 格式，
// 收紧到此可避免原始 QRC 文本被误判成 YRC 而解析出带时间戳的乱码。
// 容忍 `]` 与 `(` 之间、逗号两侧的空白以及负的第三位时间值。
private val NeteaseYrcLineRegex = Regex("""\[\d{1,19},\s*\d{1,19}]\s*\(\d{1,19},\s*\d{1,19},\s*-?\d+""")
private val LrcCreditLineRegex = Regex(
    """^(?:作词|作曲|编曲|填词|演唱|歌手|混音|母带|制作|监制|录音|和声|配唱|吉他(?:solo)?|贝斯|鼓|键盘|弦乐|vo(?:/mix)?|mix|tune|inst|guitar|bass|drums?|vocal|lyrics|music|arrangement|produced)\s*[:：]""",
    RegexOption.IGNORE_CASE
)
private val LegacyLrcTimestampRegex = Regex("""\[(\d{1,2}):(\d{2}):(\d{2,3})]""")

// 音源在无歌词歌曲的歌词内容里自带的占位行（如网易云 lrc 的
// "此歌曲为没有填词的纯音乐，请您欣赏"），不是真实歌词：解析时剔除，
// 否则会先当歌词显示、等 AMLL/QQ 通道找到真歌词后又被顶掉（先显示后变歌词）
private val InstrumentalPlaceholderRegex = Regex("""^(纯音乐|此歌曲为[^。]*纯音乐)\s*[,，]?\s*请?欣赏?[。.]?$""")

/**
 * 是否为"作词/作曲/编曲…"这类制作职员行。
 * 跨源歌词比对时必须剔除（各平台的职员行数量、写法、时间戳都不一样，会把相似度拉低）。
 */
fun isLrcCreditLine(text: String): Boolean = LrcCreditLineRegex.containsMatchIn(text.trim())

fun isInstrumentalPlaceholderLine(text: String): Boolean {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return false
    return trimmed.contains("没有填词的纯音乐") || InstrumentalPlaceholderRegex.matches(trimmed)
}

fun hasInstrumentalPlaceholder(content: String): Boolean {
    if (content.isBlank()) return false
    // 逐字歌词（KRC/QRC/YRC）的占位行带音节时间标签，先剥掉再判定
    val plain = if (content.contains('<') || content.contains('(')) {
        content
            .replace(Regex("""\[\d+\s*,\s*\d+\s*]\s*"""), "")
            .replace(Regex("""<\d+\s*,\s*\d+,-?\d+>"""), "")
            .replace(Regex("""\(\d+\s*,\s*\d+(?:\s*,\s*\d+)?\)"""), "")
    } else {
        content
    }
    if (plain.contains("没有填词的纯音乐")) return true
    return plain.lineSequence().any { isInstrumentalPlaceholderLine(it) }
}

/** 酷狗 KRC 逐字歌词（[行起始,行时长]<字偏移,字时长,0>字…） */
fun isKrcLyrics(content: String): Boolean =
    com.mocharealm.accompanist.lyrics.core.parser.KugouKrcParser.canParse(content)

private data class LrcTimelineEntry(
    val startTimeMs: Long,
    val text: String
)

fun isNeteaseYrc(content: String): Boolean = content.contains(NeteaseYrcLineRegex)

fun isQrcLyrics(content: String): Boolean = QRCParser.canParse(content)

fun isTtmlLyrics(content: String): Boolean {
    val trimmed = content.trimStart()
    return trimmed.startsWith("<?xml") || trimmed.startsWith("<tt") || trimmed.contains("http://www.w3.org/ns/ttml")
}

fun parseTtmlToLyricEntries(ttml: String): List<LyricEntry> {
    return runCatching {
        syncedLyricsToEntries(
            com.mocharealm.accompanist.lyrics.core.parser.TTMLParser().parse(ttml)
        )
    }.getOrDefault(emptyList())
}

/** 酷狗 KRC 逐字歌词 → 统一的 LyricEntry（带 WordTiming） */
fun parseKrcToLyricEntries(krc: String): List<LyricEntry> {
    return runCatching {
        syncedLyricsToEntries(
            com.mocharealm.accompanist.lyrics.core.parser.KugouKrcParser.parse(krc)
        )
    }.getOrDefault(emptyList())
}

private fun syncedLyricsToEntries(
    synced: com.mocharealm.accompanist.lyrics.core.model.SyncedLyrics
): List<LyricEntry> = synced.lines.mapNotNull { line ->
    when (line) {
        is com.mocharealm.accompanist.lyrics.core.model.karaoke.KaraokeLine -> {
            LyricEntry(
                text = line.syllables.joinToString("") { it.content },
                startTimeMs = line.start.toLong(),
                endTimeMs = line.end.toLong(),
                translation = line.translation,
                words = line.syllables.map { syl ->
                    WordTiming(
                        startTimeMs = syl.start.toLong(),
                        endTimeMs = syl.end.toLong(),
                        charCount = syl.content.length
                    )
                }
            )
        }
        is com.mocharealm.accompanist.lyrics.core.model.synced.SyncedLine -> {
            LyricEntry(
                text = line.content,
                startTimeMs = line.start.toLong(),
                endTimeMs = line.end.toLong(),
                translation = line.translation,
                words = null
            )
        }
        else -> null
    }
}

fun parseNeteaseLyricsAuto(content: String): List<LyricEntry> {
    val entries = when {
        isTtmlLyrics(content) -> parseTtmlToLyricEntries(content).takeIf { it.isNotEmpty() }
            ?: runCatching { parseNeteaseYrc(content) }.getOrDefault(emptyList())
        isNeteaseYrc(content) -> runCatching { parseNeteaseYrc(content) }.getOrDefault(emptyList())
            .takeIf { it.isNotEmpty() }
            ?: parseNeteaseLrc(content)
        isQrcLyrics(content) -> runCatching { QRCParser.parseToLyricEntries(content) }.getOrDefault(emptyList())
        isKrcLyrics(content) -> parseKrcToLyricEntries(content)
        else -> parseNeteaseLrc(content)
    }
    return entries.filterNot { isInstrumentalPlaceholderLine(it.text) }
}

/**
 * 解析网易云 yrc (逐字/逐词)
 * 示例: [12580,3470](12580,250,0)难(12830,300,0)以
 * 会把每段文字的长度写入 WordTiming.charCount, 用于多行逐字揭示
 *
 * 容错：
 * - JSON 元数据行（`{"t":0,...}`）、`[ti:]` 等非时间行直接跳过；
 * - 行头与首个音节之间允许空白；
 * - 歌词正文允许包含英文括号 `()`（旧实现用 `[^()]` 会吞字导致字时间与正文错位）。
 */
fun parseNeteaseYrc(yrc: String): List<LyricEntry> {
    val out = mutableListOf<LyricEntry>()
    val headerRegex = Regex("""^\[(\d{1,19}),\s*(\d{1,19})]\s*(.*)$""")
    val segRegex = Regex("""\((\d{1,19}),\s*(\d{1,19}),\s*(-?\d{1,20})\)""")

    yrc.lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("{")) return@forEach
        if (!line.startsWith("[")) return@forEach

        val header = headerRegex.matchEntire(line) ?: return@forEach
        val start = header.groupValues[1].toLongOrNull() ?: return@forEach
        val dur = header.groupValues[2].toLongOrNull() ?: return@forEach
        val body = header.groupValues[3]
        val end = start.saturatingAdd(dur)

        val matches = segRegex.findAll(body).toList()
        if (matches.isEmpty()) {
            val text = body.trim()
            if (text.isEmpty() || isInstrumentalPlaceholderLine(text)) return@forEach
            out.add(LyricEntry(text = text, startTimeMs = start, endTimeMs = end, words = null))
        } else {
            val words = mutableListOf<WordTiming>()
            val sb = StringBuilder()
            matches.forEachIndexed { index, m ->
                val ws = m.groupValues[1].toLongOrNull()
                val wd = m.groupValues[2].toLongOrNull()
                val segTextStart = m.range.last + 1
                val segTextEnd = matches.getOrNull(index + 1)?.range?.first ?: body.length
                val t = if (segTextStart <= segTextEnd) body.substring(segTextStart, segTextEnd) else ""
                if (ws == null || wd == null) {
                    sb.append(t)
                    return@forEachIndexed
                }
                val we = ws.saturatingAdd(wd)
                sb.append(t)
                words.add(WordTiming(ws, we, charCount = t.length))
            }
            val text = sb.toString()
            if (text.isEmpty() || isInstrumentalPlaceholderLine(text)) return@forEach
            out.add(
                LyricEntry(
                    text = text,
                    startTimeMs = start,
                    endTimeMs = end,
                    words = words
                )
            )
        }
    }
    return out.sortedBy { it.startTimeMs }
}

/**
 * 解析 LRC (逐句)
 * 支持 [mm:ss.SSS] 或 [mm:ss]
 * 没有逐字信息时, 逐字揭示会按整句线性推进
 */
fun parseNeteaseLrc(lrc: String): List<LyricEntry> {
    val normalizedLrc = normalizeLegacyLrcTimestamps(lrc)
    val tag = Regex("""\[(\d{2}):(\d{2})(?:\.(\d{2,3}))?]""")
    val timeline = mutableListOf<LrcTimelineEntry>()

    normalizedLrc.lineSequence().forEach { raw ->
        val line = raw.trim()
        if (line.isEmpty()) return@forEach
        if (line.startsWith("{") || line.startsWith("}")) return@forEach // 过滤 JSON 段

        val m = tag.find(line) ?: return@forEach
        val mm = m.groupValues[1].toInt()
        val ss = m.groupValues[2].toInt()
        val msStr = m.groupValues.getOrNull(3).orEmpty()
        val ms = when (msStr.length) {
            0 -> 0
            2 -> msStr.toInt() * 10
            else -> msStr.toInt()
        }
        val time = mm * 60_000L + ss * 1_000L + ms
        val text = line.substring(m.range.last + 1).trim()
        if (isInstrumentalPlaceholderLine(text)) return@forEach // 音源占位行不是歌词
        timeline.add(LrcTimelineEntry(startTimeMs = time, text = text))
    }

    timeline.sortBy { it.startTimeMs }
    val suffixContainsOnlyCredits = BooleanArray(timeline.size + 1)
    suffixContainsOnlyCredits[timeline.size] = true
    for (index in timeline.lastIndex downTo 0) {
        val text = timeline[index].text
        suffixContainsOnlyCredits[index] = text.isNotBlank() &&
            LrcCreditLineRegex.containsMatchIn(text) &&
            suffixContainsOnlyCredits[index + 1]
    }
    var seenNonBlankLine = false
    var terminalMarkerIndex: Int? = null
    for (index in timeline.indices) {
        val entry = timeline[index]
        if (entry.text.isBlank() && seenNonBlankLine && suffixContainsOnlyCredits[index + 1]) {
            terminalMarkerIndex = index
            break
        }
        if (entry.text.isNotBlank()) {
            seenNonBlankLine = true
        }
    }
    val effectiveTimeline = terminalMarkerIndex?.let { markerIndex ->
        timeline.take(markerIndex + 1)
    } ?: timeline
    val out = mutableListOf<LyricEntry>()
    var nextTimestampMs: Long? = null
    for (index in effectiveTimeline.lastIndex downTo 0) {
        val entry = effectiveTimeline[index]
        if (entry.text.isNotBlank()) {
            val nextStart = nextTimestampMs
            val naturalDuration = if (nextStart != null) {
                val gap = nextStart - entry.startTimeMs
                if (gap > 6_000L) {
                    val singingEstimate = maxOf(3_000L, entry.text.length * 350L).coerceAtMost(gap - 3_500L)
                    minOf(gap, singingEstimate)
                } else {
                    gap
                }
            } else {
                5_000L
            }
            out.add(
                LyricEntry(
                    text = entry.text,
                    startTimeMs = entry.startTimeMs,
                    endTimeMs = entry.startTimeMs + naturalDuration,
                    words = null
                )
            )
        }
        nextTimestampMs = entry.startTimeMs
    }
    out.reverse()
    return out
}

private fun normalizeLegacyLrcTimestamps(content: String): String {
    if (content.isEmpty()) {
        return content
    }
    return LegacyLrcTimestampRegex.replace(content) { match ->
        val minutes = match.groupValues[1].padStart(2, '0')
        val seconds = match.groupValues[2]
        val fraction = match.groupValues[3]
        "[$minutes:$seconds.$fraction]"
    }
}

private fun Long.saturatingAdd(other: Long): Long {
    return if (other > 0L && this > Long.MAX_VALUE - other) {
        Long.MAX_VALUE
    } else {
        this + other
    }
}
