package com.example.lxmusic.data

import android.util.Log
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.lyrics.isInstrumentalPlaceholderLine
import com.example.lxmusic.ui.lyrics.isKrcLyrics
import com.example.lxmusic.ui.lyrics.isLrcCreditLine
import com.example.lxmusic.ui.lyrics.parseKrcToLyricEntries
import com.example.lxmusic.ui.lyrics.parseNeteaseLrc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * 跨源逐字兜底：网易云歌「既无官方 YRC 也无 AMLL TTML」时，去酷狗搜同一首歌的逐字 KRC，
 * **只借用时间轴**，用来把"整行均分合成"的普通逐字升级成真逐字。
 *
 * 为什么敢跨源借用：酷狗服务端的 `fmt=krc&decode=true` 是真实逐字（每字绝对毫秒），
 * 而网易云自己的老歌很多只有整行 LRC。同一首歌的两个平台音源是同一母带，时间轴对得上。
 *
 * 为什么加了双校验：跨源最大的风险不是"找不到"，而是"找错版本"（Live/Remix/伴奏/同名歌）
 * ——一旦串了，逐字会比整行均分还离谱。所以必须同时满足：
 *
 *  1. **时长校验**：酷狗候选时长与网易云时长差 ≤ [DURATION_TOLERANCE_MS]（2s）。
 *  2. **文本校验**：候选 KRC 的歌词行与网易云 LRC 的歌词行**文本重合率** ≥ [MIN_TEXT_MATCH_RATIO]，
 *     且至少匹配 [MIN_MATCHED_LINES] 行（防"时长刚好一样但版本不同"，也防短歌凑巧命中）。
 *     比对前两边都做归一化（去空白、去标点、去制作职员行），只比字。
 *
 * 两道校验任一不过就丢弃，宁可继续显示整行歌词，也不串版本。
 */
object CrossSourceLyric {
    private const val TAG = "CrossSourceLyric"

    /** 时长容差：同一首歌跨平台差异一般在 1s 内，2s 已经足够宽松 */
    private const val DURATION_TOLERANCE_MS = 2_000L

    /** 参考歌词行被候选覆盖的最低比例 */
    private const val MIN_TEXT_MATCH_RATIO = 0.55

    /** 至少要有这么多行文本对得上，才认为不是串版本 */
    private const val MIN_MATCHED_LINES = 3

    /** 每次最多探测几个候选（每个候选 2 个请求：search/lyric + lyric），避免拖慢 */
    private const val MAX_CANDIDATES = 4

    /** 跨源结果：krc 非空=命中；krc 为空且 definitive=true 表示确实搜过且没有匹配（可据此结案） */
    data class CrossSourceResult(val krc: String?, val definitive: Boolean)

    /**
     * 按歌名+歌手去酷狗找逐字 KRC。
     *
     * @param song           目标歌曲（只需 title / artist / duration）
     * @param referenceLyric 该歌已有的整行歌词（LRC 或任意能解析出行文本的歌词），用于文本校验；
     *                       为空则**直接返回 null**（没有参考文本就没有防串版本的手段）
     * @return 校验通过的 KRC 文本；找不到/校验不过返回 null
     */
    suspend fun fetchKugouVerbatim(song: SongInfo, referenceLyric: String?): String? =
        fetchKugouVerbatimDetailed(song, referenceLyric).krc

    /**
     * 带三态判定的跨源查询：网络异常时 definitive=false，调用方不得据此把歌曲标记为「无逐字」。
     */
    suspend fun fetchKugouVerbatimDetailed(song: SongInfo, referenceLyric: String?): CrossSourceResult =
        withContext(Dispatchers.IO) {
            val referenceLines = referenceLineKeys(referenceLyric)
            if (referenceLines.size < MIN_MATCHED_LINES) {
                // 没有可用的参考行文本（无歌词/纯音乐/只有职员行）→ 无从校验，不做跨源
                return@withContext CrossSourceResult(null, true)
            }
            val queries = buildQueries(song.title, song.artist)
            if (queries.isEmpty()) return@withContext CrossSourceResult(null, true)

            val seenHashes = mutableSetOf<String>()
            var inspected = 0
            var sawError = false

            for (query in queries) {
                val searchResp = try {
                    KuGouApi.service.search(keywords = query, page = 1, pageSize = 15, type = "song")
                } catch (e: Exception) {
                    sawError = true
                    Log.w(TAG, "跨源搜索失败：$query (${e.message})")
                    null
                }
                val songs = searchResp?.data?.lists.orEmpty()
                if (songs.isEmpty()) continue

                // 先按时长筛，再按"时长最接近"探测，命中概率最高
                val durationMatched = songs
                    .filter { it.hash.isNotBlank() }
                    .mapNotNull { item ->
                        val candidateMs = item.Duration.toLong() * 1000L
                        if (candidateMs <= 0L) return@mapNotNull null
                        val diff = abs(candidateMs - song.duration)
                        if (song.duration > 0L && diff > DURATION_TOLERANCE_MS) return@mapNotNull null
                        item to diff
                    }
                    .sortedBy { it.second }
                    .map { it.first }

                for (candidate in durationMatched) {
                    if (inspected >= MAX_CANDIDATES) {
                        return@withContext CrossSourceResult(null, !sawError)
                    }
                    if (!seenHashes.add(candidate.hash)) continue
                    inspected++

                    val fetched = fetchKrc(candidate.hash)
                    if (fetched.second) sawError = true
                    val krc = fetched.first
                    if (krc.isNullOrBlank()) continue

                    val ratio = textMatchRatio(referenceLines, krc)
                    Log.d(
                        TAG,
                        "候选 ${candidate.FileName} / ${candidate.SingerName}：" +
                            "时长差=${abs(candidate.Duration * 1000L - song.duration)}ms 文本重合率=$ratio"
                    )
                    if (ratio >= MIN_TEXT_MATCH_RATIO) {
                        Log.d(TAG, "跨源逐字命中：${song.title} - ${song.artist} → 酷狗 ${candidate.hash}")
                        return@withContext CrossSourceResult(krc, true)
                    }
                }
            }
            CrossSourceResult(null, !sawError)
        }

    /** 搜索关键词：歌名+歌手优先，其次清洗后的歌名（去掉 Live/伴奏/括号副标题） */
    private fun buildQueries(title: String, artist: String): List<String> {
        val cleanTitle = AmllLyricFetcher.cleanTitle(title).ifBlank { title.trim() }
        val cleanArtist = artist.trim()
            .takeIf { it.isNotBlank() && it != "未知艺术家" }
            ?.substringBefore('/')
            ?.substringBefore('&')
            ?.trim()
        val queries = linkedSetOf<String>()
        if (cleanTitle.isNotBlank() && !cleanArtist.isNullOrBlank()) queries.add("$cleanTitle $cleanArtist")
        if (cleanTitle.isNotBlank()) queries.add(cleanTitle)
        if (title.trim().isNotBlank() && title.trim() != cleanTitle && !cleanArtist.isNullOrBlank()) {
            queries.add("${title.trim()} $cleanArtist")
        }
        return queries.take(2)
    }

    /** 酷狗：hash → search/lyric 拿 id+accesskey → lyric?fmt=krc&decode=true；second=是否发生网络错误 */
    private suspend fun fetchKrc(hash: String): Pair<String?, Boolean> {
        val candidate = try {
            KuGouApi.service.searchLyric(hash)
        } catch (e: Exception) {
            Log.w(TAG, "酷狗 searchLyric 失败：$hash (${e.message})")
            return null to true
        }?.candidates?.firstOrNull()
        val id = candidate?.id?.takeIf { it.isNotBlank() } ?: return null to false
        val accessKey = candidate?.accesskey?.takeIf { it.isNotBlank() } ?: return null to false
        val krc = try {
            KuGouApi.service.getLyric(id, accessKey, fmt = "krc", decode = "true")
        } catch (e: Exception) {
            Log.w(TAG, "酷狗 KRC 拉取失败：$hash (${e.message})")
            return null to true
        }?.decodeContent ?: return null to false
        return krc.takeIf { it.isNotBlank() && isKrcLyrics(it) } to false
    }

    /** 参考歌词 → 归一化后的行文本集合 */
    internal fun referenceLineKeys(referenceLyric: String?): Set<String> {
        if (referenceLyric.isNullOrBlank()) return emptySet()
        // 优先按 LRC 解析（能顺带过滤掉占位行/尾部职员行），解析不出再按纯文本行切
        val fromLrc = parseNeteaseLrc(referenceLyric).map { it.text }
        val lines = fromLrc.ifEmpty { referenceLyric.lineSequence().toList() }
        return lines.asSequence()
            .map { it.trim() }
            // 职员行必须在归一化之前判（归一化会去掉冒号，正则就匹配不上了）
            .filter { it.isNotBlank() && !isLrcCreditLine(it) && !isInstrumentalPlaceholderLine(it) }
            .map { normalizeLine(it) }
            .filter { it.length >= 2 }
            .toSet()
    }

    /** 候选 KRC → 与参考集合的文本重合率 */
    internal fun textMatchRatio(referenceLines: Set<String>, krc: String): Double {
        if (referenceLines.isEmpty()) return 0.0
        val candidateLines = parseKrcToLyricEntries(krc)
            .asSequence()
            .map { it.text.trim() }
            .filter { it.isNotBlank() && !isLrcCreditLine(it) && !isInstrumentalPlaceholderLine(it) }
            .map { normalizeLine(it) }
            .filter { it.isNotEmpty() }
            .toSet()
        if (candidateLines.isEmpty()) return 0.0
        var matched = 0
        referenceLines.forEach { if (candidateLines.contains(it)) matched++ }
        if (matched < MIN_MATCHED_LINES) return 0.0
        return matched.toDouble() / referenceLines.size
    }

    /**
     * 行文本归一化：只保留字母/数字/汉字，去掉空白、标点、括号、罗马音标记。
     * 各平台最大的差异就是标点与空格（"我要飞得更高。" vs "我要飞得更高"）。
     */
    internal fun normalizeLine(text: String): String {
        val sb = StringBuilder(text.length)
        text.forEach { ch ->
            if (ch.isLetterOrDigit()) sb.append(ch.lowercaseChar())
        }
        return sb.toString()
    }
}
