package com.example.lxmusic.data.lxmc

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * 把服务器/内置暂不支持的平台歌曲（酷我 / 咪咕 / QQ 等）按「歌名 + 歌手 + 时长」
 * 匹配到服务器支持的平台（网易云优先，其次酷狗），避免依赖容易过期的第三方音源插件。
 *
 * 匹配只做元数据搜索，播放仍走 App 内置/服务器链路（NeteaseApi / KuGouApi / BFF）。
 */
object LxmcSourceMatcher {

    /** 服务器/内置链路原生支持的平台 */
    val SERVER_SUPPORTED = setOf("wy", "kg")

    private const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/122.0.0.0 Safari/537.36"

    private val client = OkHttpClient.Builder()
        .connectTimeout(2500, TimeUnit.MILLISECONDS)
        .readTimeout(3, TimeUnit.SECONDS)
        .callTimeout(4, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private data class Candidate(
        val source: String,
        val id: String,
        val title: String,
        val artist: String,
        val albumName: String,
        val albumId: String,
        val albumAudioId: String,
        val hash: String,
        val coverUrl: String,
        val durationMs: Long,
        val qualitysJson: String?
    )

    fun isServerSupported(source: String): Boolean = source in SERVER_SUPPORTED

    /**
     * 在服务器支持的平台里为 [song] 找最佳匹配。
     * 找不到可信匹配（歌名/歌手/时长对不上）时返回 null，调用方保留原平台。
     */
    suspend fun matchOnServer(song: LxmcSong): LxmcSong? = withContext(Dispatchers.IO) {
        val query = listOf(song.title, song.artist)
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
        if (query.isBlank()) return@withContext null

        val candidates = ArrayList<Candidate>()
        // 网易云优先：搜索接口稳定、服务器支持范围广
        runCatching { searchNetease(query) }.getOrNull()?.let { candidates += it }
        if (candidates.none { score(song, it) >= MIN_SCORE }) {
            runCatching { searchKugou(query) }.getOrNull()?.let { candidates += it }
        }
        val best = candidates
            .map { it to score(song, it) }
            .filter { it.second >= MIN_SCORE }
            .maxByOrNull { it.second }
            ?.first
        best?.toLxmcSong(original = song)
    }

    // ==================== 网易云搜索 ====================

    private fun searchNetease(query: String): List<Candidate> {
        val url = "https://music.163.com/api/search/get/web?s=${encode(query)}&type=1&limit=10&offset=0"
        val body = get(url, referer = "https://music.163.com/") ?: return emptyList()
        val root = runCatching { JsonParser().parse(body).asJsonObject }.getOrNull() ?: return emptyList()
        val songs = root.getAsJsonObject("result")?.getAsJsonArray("songs") ?: return emptyList()
        return songs.mapNotNull { el ->
            val o = runCatching { el.asJsonObject }.getOrNull() ?: return@mapNotNull null
            val id = o.str("id").ifBlank { return@mapNotNull null }
            val title = o.str("name").ifBlank { return@mapNotNull null }
            val artist = o.getAsJsonArray("artists")?.joinToString("、") { a ->
                runCatching { a.asJsonObject.str("name") }.getOrDefault("")
            } ?: o.getAsJsonArray("ar")?.joinToString("、") { a ->
                runCatching { a.asJsonObject.str("name") }.getOrDefault("")
            } ?: ""
            val album = o.getAsJsonObject("album") ?: o.getAsJsonObject("al")
            val albumId = album?.str("id").orEmpty()
            val cover = album?.str("picUrl").orEmpty().ifBlank { album?.str("blurPicUrl").orEmpty() }
                .replace("http://", "https://")
            val durationMs = o.str("duration").toLongOrNull()
                ?: o.str("dt").toLongOrNull()
                ?: 0L
            val albumName = album?.str("name").orEmpty()
            val intervalSec = (durationMs / 1000).toInt()
            val qualitys = buildNeteaseQualitys(o)
            Candidate(
                source = "wy",
                id = id,
                title = title,
                artist = artist,
                albumName = albumName,
                albumId = albumId,
                albumAudioId = "0",
                hash = "",
                coverUrl = cover,
                durationMs = durationMs,
                qualitysJson = qualitys
            )
        }
    }

    private fun buildNeteaseQualitys(o: JsonObject): String? {
        // 保留原搜索返回里的音质字段（不同源实现依赖 qualitys/_qualitys）
        val qualitys = o.get("qualitys") ?: o.get("_qualitys") ?: return null
        return if (qualitys.isJsonArray || qualitys.isJsonObject) qualitys.toString() else null
    }

    // ==================== 酷狗搜索 ====================

    private fun searchKugou(query: String): List<Candidate> {
        val url = "http://mobilecdn.kugou.com/api/v3/search/song?format=json&keyword=${encode(query)}" +
                "&page=1&pagesize=10&showtype=1"
        val body = get(url) ?: return emptyList()
        val root = runCatching { JsonParser().parse(body).asJsonObject }.getOrNull() ?: return emptyList()
        val info = root.getAsJsonObject("data")?.getAsJsonArray("info") ?: return emptyList()
        return info.mapNotNull { el ->
            val o = runCatching { el.asJsonObject }.getOrNull() ?: return@mapNotNull null
            val hash = o.str("hash").ifBlank { return@mapNotNull null }
            val title = o.str("songname").ifBlank { o.str("filename").substringAfter(" - ", "") }
            if (title.isBlank()) return@mapNotNull null
            val artist = o.str("singername").ifBlank { o.str("filename").substringBefore(" - ", "") }
            val durationSec = o.str("duration").toLongOrNull() ?: 0L
            val albumId = o.str("album_id")
            val albumAudioId = o.str("album_audio_id")
            val hash320 = o.str("320hash")
            val hashFlac = o.str("sqhash")
            val qualitys = JSONObject().apply {
                put("128k", JSONObject().apply { put("hash", hash) })
                if (hash320.isNotBlank()) put("320k", JSONObject().apply { put("hash", hash320) })
                if (hashFlac.isNotBlank()) put("flac", JSONObject().apply { put("hash", hashFlac) })
            }.toString()
            Candidate(
                source = "kg",
                id = hash,
                title = title,
                artist = artist,
                albumName = o.str("album_name"),
                albumId = albumId,
                albumAudioId = albumAudioId.ifBlank { "0" },
                hash = hash,
                coverUrl = "",
                durationMs = durationSec * 1000,
                qualitysJson = qualitys
            )
        }
    }

    // ==================== 打分与转换 ====================

    private fun score(orig: LxmcSong, c: Candidate): Int {
        val ot = normalizeTitle(orig.title)
        val ct = normalizeTitle(c.title)
        if (ot.isBlank() || ct.isBlank()) return 0
        val titleScore = when {
            ot == ct -> 50
            ot.contains(ct) || ct.contains(ot) -> 25
            else -> return 0
        }
        var score = titleScore

        val oa = artistTokens(orig.artist)
        val ca = artistTokens(c.artist)
        if (oa.isNotEmpty() && ca.isNotEmpty()) {
            val overlap = oa.any { o -> ca.any { it == o || it.contains(o) || o.contains(it) } }
            score += if (overlap) 30 else -25
        }

        if (orig.durationMs > 0 && c.durationMs > 0) {
            val diff = abs(orig.durationMs - c.durationMs)
            score += when {
                diff <= 3_000 -> 20
                diff <= 10_000 -> 10
                diff <= 20_000 -> 0
                else -> -20
            }
        }
        return score
    }

    private fun normalizeTitle(raw: String): String = raw.lowercase()
        .replace(Regex("""[（(\[【].*?[）)\]】]"""), "")
        .replace(Regex("""[\s\-–—_·.,，。!！?？'\"“”‘’]+"""), "")

    private fun artistTokens(raw: String): Set<String> = raw.lowercase()
        .split(Regex("""[、,，/&]|\s+"""))
        .flatMap { token ->
            val cleaned = token.replace(Regex("""[（(\[【].*?[）)\]】]"""), "").trim()
            listOf(token.trim(), cleaned)
        }
        .filter { it.isNotEmpty() }
        .toSet()

    private fun Candidate.toLxmcSong(original: LxmcSong): LxmcSong {
        val meta = JSONObject().apply {
            if (source == "wy") {
                val idNum = id.toLongOrNull()
                if (idNum != null) put("id", idNum) else put("id", id)
                put("songmid", id)
                put("albumName", albumName)
                if (albumId.isNotBlank()) {
                    val albumNum = albumId.toLongOrNull()
                    if (albumNum != null) put("albumId", albumNum) else put("albumId", albumId)
                }
            } else {
                put("hash", hash)
                put("songmid", hash)
                put("albumId", albumId.toLongOrNull() ?: albumId)
                put("albumAudioId", albumAudioId.toLongOrNull() ?: 0L)
                put("albumName", albumName)
            }
            put("name", title)
            put("singer", artist)
            put("interval", (durationMs / 1000).toInt())
            if (!qualitysJson.isNullOrBlank()) {
                runCatching { put("_qualitys", JSONObject(qualitysJson)) }
            }
        }.toString()
        return LxmcSong(
            source = source,
            platformId = if (source == "kg") hash else id,
            title = title,
            artist = artist,
            albumName = albumName.ifBlank { original.albumName },
            coverUrl = coverUrl.ifBlank { original.coverUrl },
            durationMs = if (durationMs > 0) durationMs else original.durationMs,
            albumId = albumId.ifBlank { original.albumId },
            hash = hash,
            albumAudioId = albumAudioId.ifBlank { "0" },
            albumMid = "",
            copyrightId = "",
            metaJson = meta
        )
    }

    // ==================== HTTP 小工具 ====================

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")

    private fun get(url: String, referer: String? = null): String? = runCatching {
        val builder = Request.Builder().url(url).header("User-Agent", UA)
        if (referer != null) builder.header("Referer", referer)
        client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) null else resp.body?.string()
        }
    }.getOrNull()

    private fun JsonObject.str(name: String): String {
        val el = get(name) ?: return ""
        if (el.isJsonNull) return ""
        return if (el.isJsonPrimitive) el.asString else ""
    }

    private const val MIN_SCORE = 70
}
