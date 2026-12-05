package com.example.lxmusic.data

import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.ui.lyrics.isNeteaseYrc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 网易云歌词取词策略（逐字优先）。
 *
 * 关键事实（2026-12 实测内网 NCM 服务端）：
 *
 * 1. `/lyric`：只返回 `lrc` / `tlyric` / `romalrc`，**从不返回 `yrc`**。
 * 2. `/lyric/new`：返回 `yrc`（逐字，逐字歌词有无取决于歌曲本身）。
 *
 * 早前本项目调的是 `/lyric` 再去读 `yrc` 字段，结果永远是 null，
 * 于是网易云只能拿到整行 LRC —— 液态/逐字歌词只能靠
 * `synthesizeWordTimings()` 把整行时长按字符数**均匀摊分**来合成字时间戳，
 * 表现出来就是"能滚动但踩不上点"。酷狗走的是 KRC（服务端解码的真实逐字），
 * 所以同一个视图在酷狗上完全正常。
 *
 * 另一个坑：`/lyric/new` 在**有逐字版本**的歌曲上会把 `lrc` 字段换成
 * `{"t":0,"c":[{"tx":"作词: "}...]}` 这种 JSON 元数据（不是标准 LRC 文本），
 * 所以 yrc 缺失时不能直接用它兜底，必须回退老接口 `/lyric` 取标准 LRC。
 */
data class NeteaseLyricBundle(
    /** 主歌词：优先逐字 YRC，其次标准 LRC；都没有则 null */
    val lyric: String? = null,
    /** 翻译：ytlrc（逐字翻译）优先，其次 tlyric（整行翻译） */
    val translation: String? = null
) {
    /** 是否拿到真正的逐字歌词 */
    val isVerbatim: Boolean
        get() = !lyric.isNullOrBlank() && isNeteaseYrc(lyric)
}

object NeteaseLyricSource {

    /**
     * 拉取一首网易云歌曲的歌词（一次网络往返优先命中逐字）。
     *
     * 顺序：
     * 1. `/lyric/new` → yrc 命中就直接返回（顺带拿到 ytlrc/tlyric 翻译）
     * 2. yrc 缺失 → `/lyric` 取标准 LRC（`/lyric/new` 的 lrc 此时是 JSON 元数据）
     * 3. `/lyric` 异常 → 用 `/lyric/new` 的 lrc，但前提是它确实是 LRC 文本
     */
    suspend fun fetch(songId: Long): NeteaseLyricBundle = withContext(Dispatchers.IO) {
        if (songId <= 0L) return@withContext NeteaseLyricBundle()

        // 1. 逐字通道
        val advanced = runCatching { NeteaseApi.service.getLyricNew(songId) }.getOrNull()
        val advancedTranslation = advanced?.ytlrc?.lyric?.takeIf { it.isNotBlank() }
            ?: advanced?.tlyric?.lyric?.takeIf { it.isNotBlank() }
        val yrc = advanced?.yrc?.lyric?.takeIf { it.isNotBlank() && isNeteaseYrc(it) }
        if (yrc != null) {
            return@withContext NeteaseLyricBundle(lyric = yrc, translation = advancedTranslation)
        }

        // 2. 整行通道（标准 LRC + tlyric）
        val plain = runCatching { NeteaseApi.service.getLyric(songId) }.getOrNull()
        val plainLrc = plain?.lrc?.lyric?.takeIf { it.isNotBlank() && !isJsonMetadataOnly(it) }
        val translation = plain?.tlyric?.lyric?.takeIf { it.isNotBlank() } ?: advancedTranslation
        val lyric = plainLrc
            ?: advanced?.lrc?.lyric?.takeIf { it.isNotBlank() && !isJsonMetadataOnly(it) }

        NeteaseLyricBundle(lyric = lyric, translation = translation)
    }

    /** `/lyric/new` 在有逐字版本时把 lrc 换成 JSON 元数据行，这种内容不是歌词 */
    private fun isJsonMetadataOnly(text: String): Boolean {
        val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() } ?: return true
        return firstLine.trimStart().startsWith("{")
    }
}
