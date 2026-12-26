package com.example.lxmusic.data.lxmc

import com.example.lxmusic.PlaylistSongCrossRef
import com.example.lxmusic.model.SongInfo
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.util.zip.GZIPInputStream

/**
 * 落雪音乐（LX Music）导出的 `.lxmc` 歌单文件解析。
 *
 * 文件格式：gzip 压缩的 JSON（部分版本/导出方式也可能是未压缩的 JSON），常见结构：
 * ```
 * { "type": "playListPart_v2",
 *   "data": { "name": "1", "source": "wy", "sourceListId": "...",
 *             "list": [ { "id": "wy_1870469768", "name": "...", "singer": "...",
 *                         "source": "wy", "interval": "04:15", "meta": { ... } } ] } }
 * ```
 * 兼容 `playList_v2` / `playList` 以及 data 为歌单数组、`{ playlists: [...] }` 等变体。
 *
 * 只做纯数据解析与路径映射，不依赖 Android，方便单测。
 */
data class LxmcSong(
    val source: String,
    val platformId: String,
    val title: String,
    val artist: String,
    val albumName: String = "",
    val coverUrl: String = "",
    val durationMs: Long = 0L,
    val albumId: String = "",
    val hash: String = "",
    val albumAudioId: String = "0",
    val albumMid: String = "",
    val copyrightId: String = "",
    val metaJson: String = "{}"
) {
    /**
     * App 内部播放路径，与 PlatformSong.toSongInfo() / SongDataSource 的约定保持一致：
     * - wy -> netease://<songId>（服务器/内置网易云链路优先，失败回退落雪音源插件）
     * - kw -> kw://<rid>（默认匹配网易云/酷狗服务器音源，匹配不到再用落雪音源插件）
     * - mg -> mg://<id>（默认匹配网易云/酷狗服务器音源，匹配不到再用落雪音源插件）
     * - tx -> tx://<songmid>[?albummid=...]（QQ 直连优先，失败回退服务器匹配/插件）
     * - kg -> <hash>|<albumAudioId>（song://，服务器/内置酷狗链路优先，失败回退落雪音源插件）
     */
    val filePath: String
        get() = when (source) {
            "wy" -> "netease://$platformId"
            "kw" -> "kw://$platformId"
            "mg" -> "mg://$platformId"
            "tx" -> "tx://$platformId" + if (albumMid.isNotBlank()) "?albummid=$albumMid" else ""
            "kg" -> "${hash.ifBlank { platformId }}|${albumAudioId.ifBlank { "0" }}"
            else -> "$source://$platformId"
        }

    fun toSongInfo(): SongInfo = SongInfo(
        title = title.ifBlank { "未知歌曲" },
        artist = artist.ifBlank { "未知艺术家" },
        filePath = filePath,
        albumArtUri = coverUrl.takeIf { it.isNotBlank() },
        duration = durationMs,
        albumId = albumId.toLongOrNull() ?: 0L
    )

    fun toPlaylistCrossRef(playlistId: Long): PlaylistSongCrossRef {
        val isKugou = source == "kg"
        val hashValue = if (isKugou) hash.ifBlank { platformId } else ""
        val audioIdValue = if (isKugou) (albumAudioId.toLongOrNull() ?: 0L) else 0L
        return PlaylistSongCrossRef(
            playlistId = playlistId,
            songFilePath = filePath,
            title = title.ifBlank { "未知歌曲" },
            artist = artist.ifBlank { "未知艺术家" },
            albumArtUri = coverUrl.takeIf { it.isNotBlank() },
            duration = durationMs,
            hash = hashValue,
            audioId = audioIdValue,
            albumId = albumId.toLongOrNull() ?: 0L,
            mixsongid = 0L
        )
    }

    /**
     * 供落雪音源插件解析播放地址/歌词时使用的 musicInfo 缓存键，
     * 与 SongDataSource / LyricRepository 读取的键保持一致。
     */
    fun pluginMetaKey(): String? = when (source) {
        "wy" -> "wymeta|$platformId"
        "kg" -> "kgmeta|${hash.ifBlank { platformId }}|${albumAudioId.ifBlank { "0" }}"
        "kw" -> "kwmeta|$platformId"
        "mg" -> "mgmeta|$platformId"
        "tx" -> "txmeta|$platformId"
        else -> null
    }

    /**
     * 生成落雪插件协议里的 musicInfo JSON。
     * 保留原 meta 中的 qualitys / _qualitys（酷狗不同音质对应不同 hash），再补齐各平台通用字段。
     */
    fun musicInfoJson(): String {
        val obj = runCatching {
            JsonParser().parse(metaJson).asJsonObject.deepCopy()
        }.getOrNull() ?: JsonObject()
        val intervalSec = (durationMs / 1000).toInt()

        fun putNumberOrString(key: String, raw: String) {
            val n = raw.toLongOrNull()
            if (n != null) obj.addProperty(key, n) else obj.addProperty(key, raw)
        }

        when (source) {
            "wy" -> {
                putNumberOrString("id", platformId)
                obj.addProperty("songmid", platformId)
                obj.addProperty("name", title)
                obj.addProperty("singer", artist)
                obj.addProperty("albumName", albumName)
                obj.addProperty("interval", intervalSec)
            }
            "kg" -> {
                val h = hash.ifBlank { platformId }
                obj.addProperty("hash", h)
                obj.addProperty("songmid", h)
                obj.addProperty("name", title)
                obj.addProperty("singer", artist)
                obj.addProperty("albumName", albumName)
                obj.addProperty("interval", intervalSec)
                putNumberOrString("albumId", albumId)
                putNumberOrString("albumAudioId", albumAudioId.ifBlank { "0" })
            }
            "kw" -> {
                putNumberOrString("id", platformId)
                obj.addProperty("songmid", platformId)
                obj.addProperty("hash", platformId)
                obj.addProperty("name", title)
                obj.addProperty("singer", artist)
                obj.addProperty("albumName", albumName)
                obj.addProperty("interval", intervalSec)
                putNumberOrString("albumId", albumId)
            }
            "mg" -> {
                putNumberOrString("id", platformId)
                obj.addProperty("songmid", platformId)
                obj.addProperty("name", title)
                obj.addProperty("singer", artist)
                obj.addProperty("albumName", albumName)
                obj.addProperty("interval", intervalSec)
                if (copyrightId.isNotBlank()) obj.addProperty("copyrightId", copyrightId)
                putNumberOrString("albumId", albumId)
            }
            "tx" -> {
                obj.addProperty("songmid", platformId)
                obj.addProperty("id", platformId)
                if (albumMid.isNotBlank()) obj.addProperty("albumMid", albumMid)
                obj.addProperty("name", title)
                obj.addProperty("singer", artist)
                obj.addProperty("albumName", albumName)
                obj.addProperty("interval", intervalSec)
                putNumberOrString("albumId", albumId)
            }
            else -> {
                obj.addProperty("id", platformId)
                obj.addProperty("songmid", platformId)
                obj.addProperty("name", title)
                obj.addProperty("singer", artist)
                obj.addProperty("albumName", albumName)
                obj.addProperty("interval", intervalSec)
            }
        }
        return obj.toString()
    }
}

data class LxmcPlaylist(
    val name: String,
    val source: String = "",
    val songs: List<LxmcSong> = emptyList()
)

object LxmcParser {

    /** 解析 .lxmc 输入流（自动识别 gzip / 明文 JSON） */
    fun parse(input: InputStream): List<LxmcPlaylist> = parseBytes(input.readBytes())

    fun parseBytes(raw: ByteArray): List<LxmcPlaylist> {
        val json = decodeToJson(raw) ?: return emptyList()
        return parseJson(json)
    }

    fun parseJson(json: String): List<LxmcPlaylist> {
        val root = runCatching { JsonParser().parse(json) }.getOrNull() ?: return emptyList()
        if (!root.isJsonObject) return emptyList()
        val rootObj = root.asJsonObject
        // 校验确实是歌单导出（type 可选，data 必须存在或根节点自身就是歌单）
        val data: JsonElement = rootObj.get("data") ?: rootObj
        val playlists = ArrayList<LxmcPlaylist>()

        fun collect(el: JsonElement?) {
            if (el == null || el.isJsonNull) return
            if (el.isJsonArray) {
                el.asJsonArray.forEach { collect(it) }
                return
            }
            if (!el.isJsonObject) return
            val obj = el.asJsonObject
            val nested = obj.get("playlists") ?: obj.get("playlist")
            if (nested != null && (nested.isJsonArray || nested.isJsonObject)) {
                collect(nested)
                return
            }
            val listEl = obj.get("list") ?: obj.get("songs")
            if (listEl != null && listEl.isJsonArray) {
                val songs = listEl.asJsonArray.mapNotNull { parseSong(it) }
                if (songs.isNotEmpty()) {
                    playlists += LxmcPlaylist(
                        name = obj.str("name").ifBlank { "导入歌单" },
                        source = obj.str("source"),
                        songs = songs
                    )
                }
            }
        }

        collect(data)
        return playlists
    }

    private fun decodeToJson(raw: ByteArray): String? {
        if (raw.size >= 2 && raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()) {
            return gunzip(raw)
        }
        val text = runCatching { String(raw, Charsets.UTF_8).trim() }.getOrNull()
        if (!text.isNullOrEmpty() && (text.startsWith("{") || text.startsWith("["))) return text
        // 兜底：有些导出工具外层多包了一层容器，仍按 gzip 尝试
        return gunzip(raw)
    }

    private fun gunzip(raw: ByteArray): String? = runCatching {
        GZIPInputStream(ByteArrayInputStream(raw)).bufferedReader(Charsets.UTF_8).use { it.readText() }
    }.getOrNull()

    private fun parseSong(el: JsonElement): LxmcSong? {
        if (!el.isJsonObject) return null
        val o = el.asJsonObject
        val rawId = o.str("id")
        val source = o.str("source").ifBlank { rawId.substringBefore('_', "") }.lowercase()
        val meta = o.get("meta")?.takeIf { it.isJsonObject }?.asJsonObject ?: JsonObject()
        val title = o.str("name").ifBlank { meta.str("name") }
        if (title.isBlank()) return null
        val artist = o.str("singer").ifBlank { meta.str("singer") }
        val interval = o.str("interval").ifBlank { meta.str("interval") }
        val durationMs = parseIntervalMs(interval)

        val platformId = when (source) {
            "wy", "kw", "mg" -> meta.str("songId").ifBlank { rawId.removePrefix("${source}_") }
            "tx" -> meta.str("songmid").ifBlank { meta.str("songId") }.ifBlank { rawId.removePrefix("tx_") }
            "kg" -> meta.str("songId").ifBlank { rawId.removePrefix("kg_") }
            else -> meta.str("songId").ifBlank { rawId.substringAfter('_', rawId) }
        }
        val albumName = meta.str("albumName").ifBlank { meta.str("album_name") }.ifBlank { meta.str("album") }
        val picUrl = meta.str("picUrl").ifBlank { meta.str("pic") }.ifBlank { meta.str("cover") }
            .ifBlank { meta.str("img") }
        val albumId = meta.str("albumId").ifBlank { meta.str("album_id") }.ifBlank { meta.str("albumid") }
        val hash = meta.str("hash").ifBlank { extractKugouHash(meta) }
        val albumAudioId = meta.str("albumAudioId").ifBlank { meta.str("album_audio_id") }
            .ifBlank { meta.str("mixsongid") }.ifBlank { "0" }
        val albumMid = meta.str("albumMid").ifBlank { meta.str("albummid") }.ifBlank { meta.str("album_mid") }
        val copyrightId = meta.str("copyrightId").ifBlank { meta.str("copyright_id") }

        return LxmcSong(
            source = source,
            platformId = platformId,
            title = title,
            artist = artist,
            albumName = albumName,
            coverUrl = picUrl.replace("http://", "https://"),
            durationMs = durationMs,
            albumId = albumId,
            hash = hash,
            albumAudioId = albumAudioId,
            albumMid = albumMid,
            copyrightId = copyrightId,
            metaJson = meta.toString()
        )
    }

    /** 酷狗 meta 里可能只有 qualitys / _qualitys 带 hash，优先取较高音质 */
    private fun extractKugouHash(meta: JsonObject): String {
        val preferred = listOf("flac", "320k", "128k", "flac24bit")
        val q = meta.get("_qualitys")?.takeIf { it.isJsonObject }?.asJsonObject
        if (q != null) {
            for (type in preferred) {
                val h = q.get(type)?.takeIf { it.isJsonObject }?.asJsonObject?.str("hash").orEmpty()
                if (h.isNotBlank()) return h
            }
            for (key in q.keySet()) {
                val h = q.get(key)?.takeIf { it.isJsonObject }?.asJsonObject?.str("hash").orEmpty()
                if (h.isNotBlank()) return h
            }
        }
        val arr = meta.get("qualitys")?.takeIf { it.isJsonArray }?.asJsonArray
        if (arr != null) {
            val byType = arr.mapNotNull { it.takeIf { e -> e.isJsonObject }?.asJsonObject }.associateBy { it.str("type") }
            for (type in preferred) {
                val h = byType[type]?.str("hash").orEmpty()
                if (h.isNotBlank()) return h
            }
            for (item in arr) {
                val h = item.takeIf { it.isJsonObject }?.asJsonObject?.str("hash").orEmpty()
                if (h.isNotBlank()) return h
            }
        }
        return ""
    }

    /** "04:15" -> 255000；也兼容纯秒数 / 毫秒数 */
    fun parseIntervalMs(value: String): Long {
        val v = value.trim()
        if (v.isEmpty()) return 0L
        val parts = v.split(':')
        return when (parts.size) {
            1 -> {
                val n = parts[0].toDoubleOrNull() ?: return 0L
                if (n > 10_000) n.toLong() else (n * 1000).toLong()
            }
            2 -> {
                val m = parts[0].toLongOrNull() ?: 0L
                val s = parts[1].toDoubleOrNull() ?: 0.0
                ((m * 60 + s) * 1000).toLong()
            }
            3 -> {
                val h = parts[0].toLongOrNull() ?: 0L
                val m = parts[1].toLongOrNull() ?: 0L
                val s = parts[2].toDoubleOrNull() ?: 0.0
                ((h * 3600 + m * 60 + s) * 1000).toLong()
            }
            else -> 0L
        }
    }

    private fun JsonObject.str(name: String): String {
        val el = get(name) ?: return ""
        if (el.isJsonNull) return ""
        return if (el.isJsonPrimitive) el.asString else ""
    }
}
