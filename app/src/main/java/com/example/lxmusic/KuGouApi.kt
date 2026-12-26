package com.example.lxmusic

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.*
import com.example.lxmusic.model.SongInfo
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

// ==================== 排行榜列表 ====================

data class RankListResponse(
    val status: Int = 0,
    val data: RankListData? = null
)

data class RankListData(
    val info: List<RankItem>? = null,
    val total: Int = 0
)

/** 单个排行榜 */
data class RankItem(
    val rankid: Long = 0,
    val rankname: String? = null,
    val album_img_9: String? = null,
    val img_9: String? = null,
    val banner_9: String? = null,
    val classify: Int = 0,
    val play_times: Long = 0,
    val update_frequency_type: Int = 0,
    val songinfo: List<RankSongBrief>? = null,
    /** 榜单来源：kg / wy / tx（公开接口） */
    val platform: String = "kg"
) {
    val coverUrl: String
        get() {
            val raw = album_img_9 ?: img_9 ?: banner_9 ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

/** 排行榜预览歌曲 */
data class RankSongBrief(
    val name: String? = null,
    val author: String? = null,
    val songname: String? = null,
    val album_audio_id: Long = 0
)

// ==================== 排行榜歌曲列表 ====================

data class RankAudioResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    val data: RankAudioData? = null
)

data class RankAudioData(
    val songlist: List<RankSong>? = null,
    val total: Int = 0
)

/** 排行榜歌曲 */
data class RankSong(
    val songname: String? = null,
    val author_name: String? = null,
    val album_audio_id: Long = 0,
    val album_id: Long = 0,
    val audio_info: RankAudioInfo? = null,
    val album_info: RankAlbumInfo? = null,
    val trans_param: RankTransParam? = null
) {
    val title: String
        get() {
            val sn = songname ?: "未知歌曲"
            return sn.substringBefore(" - ").ifBlank { sn }.trim()
        }
    val artist: String
        get() {
            if (!author_name.isNullOrBlank()) return author_name
            val sn = songname ?: ""
            val part = sn.substringAfter(" - ", "").trim()
            return part.ifBlank { "未知艺术家" }
        }
    val hash: String
        get() = audio_info?.hash_320 ?: audio_info?.hash_128 ?: ""
    val durationMs: Long
        get() = (audio_info?.duration_320 ?: audio_info?.duration_128 ?: 0).toLong()
    val coverUrl: String
        get() {
            val raw = trans_param?.union_cover ?: album_info?.sizable_cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

data class RankAudioInfo(
    val hash_128: String? = null,
    val hash_320: String? = null,
    val hash_flac: String? = null,
    val duration_128: Int = 0,
    val duration_320: Int = 0,
    val bitrate: Int = 0
)

data class RankAlbumInfo(
    val sizable_cover: String? = null,
    val album_name: String? = null
)

data class RankTransParam(
    val union_cover: String? = null
)

// ==================== 歌曲播放 URL ====================

data class SongUrlResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    val url: List<String>? = null,
    @com.google.gson.annotations.SerializedName("backupUrl")
    val backup_url: List<String>? = null,
    val fileName: String? = null,
    val fileSize: Long = 0,
    val bitRate: Int = 0,
    val extName: String? = null,
    val hash: String? = null,
    val timeLength: Int = 0
) {
    val play_url: String? get() = url?.firstOrNull()
    val play_backup_url: String? get() = backup_url?.firstOrNull()
}

// ==================== 登录 ====================

/** 设备注册响应 */
data class RegisterDevResponse(
    val status: Int = 0,
    val data: RegisterDevData? = null
)

data class RegisterDevData(
    val dfid: String? = null
)

/** 发送验证码响应 */
data class CaptchaResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    val data: CaptchaData? = null
)

data class CaptchaData(
    val msg: String? = null
)

/** 登录响应 */
data class LoginResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    val data: LoginData? = null
)

data class LoginData(
    val token: String? = null,
    val userid: Long = 0,
    val username: String? = null,
    val nickname: String? = null,
    val pic: String? = null,
    val vip_type: Int = 0
)

/** 扫码登录：二维码 key（qrcode_img 为 data:image/png;base64,...） */
data class LoginQrKeyResponse(
    val status: Int = 0,
    val error_code: Int = 0,
    val data: LoginQrKeyData? = null
)

data class LoginQrKeyData(
    val qrcode: String? = null,
    val qrcode_img: String? = null
)

/** 扫码状态：data.status 0=过期 1=等待扫码 2=已扫码待确认 4=登录成功（带 token/userid） */
data class LoginQrCheckResponse(
    val status: Int = 0,
    val error_code: Int = 0,
    val data: LoginQrCheckData? = null
)

data class LoginQrCheckData(
    val status: Int = 0,
    val token: String? = null,
    val userid: Long = 0,
    val nickname: String? = null,
    val pic: String? = null,
    val vip_type: Int = 0
)

/** 用户详情响应 */
data class UserDetailResponse(
    val status: Int = 0,
    val data: UserDetailData? = null
)

data class UserDetailData(
    val userid: Long = 0,
    val nickname: String? = null,
    val pic: String? = null,
    val username: String? = null,
    val vip_type: Int = 0
)

// ==================== 每日推荐 ====================

data class DailyRecommendResponse(
    val status: Int = 0,
    val data: DailyRecommendData? = null
)

data class DailyRecommendData(
    @com.google.gson.annotations.SerializedName("song_list")
    val list: List<DailyRecommendSong>? = null
)

// 历史推荐列表响应
data class HistoryListResponse(
    val status: Int = 0,
    val data: HistoryListData? = null
)

data class HistoryListData(
    val list: List<HistoryItem>? = null
)

data class HistoryItem(
    val history_name: String? = null,
    val date: String? = null,
    val cover: String? = null
)

data class DailyRecommendSong(
    val songname: String? = null,
    val author_name: String? = null,
    val hash: String? = null,
    val album_img: String? = null,
    val sizable_cover: String? = null,
    val union_cover: String? = null,
    val album_audio_id: Long = 0,
    val album_id: Long = 0,
    val duration: Int = 0,
    val timelength_320: Double = 0.0,
    val audio_info: DailyAudioInfo? = null
) {
    val title: String get() {
        val sn = songname ?: "未知歌曲"
        return sn.substringBefore(" - ").ifBlank { sn }.trim()
    }
    val artist: String get() = author_name ?: "未知艺术家"
    val durationMs: Long
        get() = when {
            duration > 0 -> duration.toLong()
            audio_info?.duration_320 != null && audio_info!!.duration_320 > 0 -> audio_info!!.duration_320.toLong()
            audio_info?.duration_128 != null && audio_info!!.duration_128 > 0 -> audio_info!!.duration_128.toLong()
            timelength_320 > 0 -> (timelength_320 * 1000).toLong()
            else -> 0L
        }
    val coverUrl: String
        get() {
            val raw = sizable_cover ?: union_cover ?: album_img ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

data class DailyAudioInfo(
    val hash_128: String? = null,
    val hash_320: String? = null,
    val duration_128: Int = 0,
    val duration_320: Int = 0
)

// ==================== 私人FM ====================

data class PersonalFmResponse(
    val status: Int = 0,
    @com.google.gson.annotations.SerializedName("error_code", alternate = ["errcode"])
    val errorCode: Int = 0,
    val errmsg: String? = null,
    val data: PersonalFmData? = null
)

data class PersonalFmData(
    @com.google.gson.annotations.SerializedName("song_list")
    val list: List<PersonalFmSong>? = null,
    @com.google.gson.annotations.SerializedName("mark_list")
    val markList: String? = null
)

data class PersonalFmTransParam(
    val union_cover: String? = null,
    val sizable_cover: String? = null
)

data class PersonalFmSong(
    val songname: String? = null,
    val singerinfo: List<PlaylistTrackSingerInfo>? = null,
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("hash_320")
    val hash320: String? = null,
    val album_img: String? = null,
    val sizable_cover: String? = null,
    val union_cover: String? = null,
    val album_audio_id: Long = 0,
    val mixsongid: Long = 0,
    val album_id: Long = 0,
    val timelen: Int = 0,
    @com.google.gson.annotations.SerializedName("time_length")
    val timeLength: Int = 0,
    @com.google.gson.annotations.SerializedName("trans_param")
    val transParam: PersonalFmTransParam? = null
) {
    val title: String get() {
        val sn = songname ?: "未知歌曲"
        return sn.substringBefore(" - ").ifBlank { sn }.trim()
    }
    val artist: String get() = singerinfo?.firstOrNull()?.name ?: "未知艺术家"
    val coverUrl: String
        get() {
            val raw = sizable_cover ?: union_cover ?: album_img
                ?: transParam?.union_cover ?: transParam?.sizable_cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    fun toSongInfo(): SongInfo? {
        val rawHash = hash?.takeIf { it.isNotBlank() } ?: hash320
        val h = rawHash?.trim()?.uppercase()
            ?.takeIf { it.length == 32 && it.all { c -> c in '0'..'9' || c in 'A'..'F' } }
            ?: return null
        val soundId = album_audio_id.takeIf { it > 0 } ?: mixsongid
        val seconds = timelen.takeIf { it > 0 } ?: timeLength
        return SongInfo(
            title = title,
            artist = artist,
            filePath = "$h|$soundId",
            albumArtUri = coverUrl.ifBlank { null },
            duration = if (seconds > 1000) seconds.toLong() else seconds.toLong() * 1000L,
            albumId = album_id,
            mixsongid = soundId
        )
    }
}

// ==================== 歌曲推荐 ====================

data class TopCardResponse(
    val status: Int = 0,
    val data: TopCardData? = null
)

data class TopCardData(
    @com.google.gson.annotations.SerializedName("song_list")
    val list: List<TopCardSong>? = null
)

data class TopCardSongTransParam(
    val union_cover: String? = null,
    val sizable_cover: String? = null
)

data class TopCardSongAlbumInfo(
    val sizable_cover: String? = null,
    val album_name: String? = null
)

data class TopCardAudioInfo(
    val timelength_128: String? = null,
    val timelength_320: String? = null,
    val timelength_flac: String? = null
)

data class TopCardSong(
    val songname: String? = null,
    val ori_audio_name: String? = null,
    val author_name: String? = null,
    val hash: String? = null,
    val album_img: String? = null,
    val sizable_cover: String? = null,
    val union_cover: String? = null,
    val album_audio_id: Long = 0,
    val album_id: Long = 0,
    val duration: Int = 0,
    val timelen: Int = 0,
    val timelength_320: Double = 0.0,
    val audio_info: TopCardAudioInfo? = null,
    val trans_param: TopCardSongTransParam? = null,
    val album_info: TopCardSongAlbumInfo? = null
) {
    val title: String get() = songname ?: ori_audio_name ?: "未知歌曲"
    val artist: String get() = author_name ?: "未知艺术家"
    val coverUrl: String
        get() {
            val raw = sizable_cover
                ?: union_cover
                ?: trans_param?.union_cover
                ?: album_info?.sizable_cover
                ?: album_img ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    val durationMs: Long
        get() = when {
            duration > 0 -> duration.toLong()
            timelen > 0 -> timelen.toLong()
            timelength_320 > 0 -> (timelength_320 * 1000).toLong()
            audio_info?.timelength_320 != null -> {
                val ms = audio_info!!.timelength_320?.toLongOrNull() ?: 0L
                if (ms > 1000) ms else ms * 1000 // 有些API返回的是毫秒，有些是秒
            }
            else -> 0L
        }
}

// ==================== 添加到歌单 ====================

data class AddToPlaylistResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    @com.google.gson.annotations.SerializedName("errmsg", alternate = ["error_msg", "err_msg", "msg", "error", "message"])
    val errmsg: String? = null,
    val data: Any? = null
)

// 新建歌单响应 (playlist/add → v5/add_list)
data class CreatePlaylistData(
    @com.google.gson.annotations.SerializedName("newlistid", alternate = ["listid", "list_id"])
    val newlistid: Long = 0,
    @com.google.gson.annotations.SerializedName("listid", alternate = ["newlistid", "list_id"])
    val listid: Long = 0
)

data class CreatePlaylistResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    val data: CreatePlaylistData? = null
)

// ==================== 歌词 ====================

data class LyricSearchResponse(
    val status: Int = 0,
    val candidates: List<LyricCandidate>? = null
)

data class LyricCandidate(
    val id: String? = null,
    val accesskey: String? = null,
    val song: String? = null,
    val singer: String? = null,
    val duration: Int = 0
)

data class LyricContentResponse(
    val status: Int = 0,
    val content: String? = null,
    // fmt=krc&decode=true 时服务端直接返回解码后的逐字歌词文本
    val decodeContent: String? = null,
    val fmt: String? = null
)

// ==================== 新歌速递 ====================

data class TopSongResponse(
    val status: Int = 0,
    val data: TopSongData? = null
)

data class TopSongData(
    @com.google.gson.annotations.SerializedName("song_list")
    val list: List<TopCardSong>? = null
)

// ==================== 乐库 ====================
// 数据来自后端 /yueku 系接口（2026-09-03 实测结构）

data class YuekuResponse(
    val status: Int = 0,
    val errcode: Int = 0,
    val data: YuekuData? = null
)

data class YuekuData(
    val timestamp: Long = 0,
    val info: YuekuInfo? = null,
    @com.google.gson.annotations.SerializedName("vip_music")
    val vipMusic: YuekuVipMusic? = null,
    @com.google.gson.annotations.SerializedName("category_area")
    val categoryArea: List<YuekuArea>? = null,
    // rank 数组字段与 RankItem 一致（多余字段 Gson 自动忽略），直接复用
    val rank: List<RankItem>? = null,
    val album: List<YuekuAlbum>? = null,
    val recommend: List<YuekuRecommend>? = null
)

data class YuekuInfo(
    val song: List<YuekuSong>? = null
)

data class YuekuTransParam(
    val union_cover: String? = null
)

/** 乐库播放量格式化：兼容数字与字符串（"2.0千万" 这类直接透传） */
fun yuekuCountText(v: Any?): String = when (v) {
    is Number -> {
        val n = v.toLong()
        when {
            n >= 100_000_000 -> String.format(java.util.Locale.US, "%.1f亿", n / 100_000_000.0)
            n >= 10_000 -> String.format(java.util.Locale.US, "%.1f万", n / 10_000.0)
            else -> n.toString()
        }
    }
    is String -> v
    else -> ""
}

/** 乐库新歌（info.song）：duration 单位为秒；无 album_audio_id，播放时传 0 即可 */
data class YuekuSong(
    val songname: String? = null,
    val singername: String? = null,
    val filename: String? = null,
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("320hash")
    val hash320: String? = null,
    val duration: Int = 0,
    val trans_param: YuekuTransParam? = null
) {
    val playHash: String get() = hash ?: hash320 ?: ""
    val title: String
        get() {
            if (!songname.isNullOrBlank()) return songname
            val fn = filename ?: return "未知歌曲"
            return fn.substringAfter(" - ", fn).trim().ifBlank { fn }
        }
    val artist: String
        get() {
            if (!singername.isNullOrBlank()) return singername
            val fn = filename ?: return "未知艺术家"
            return if (fn.contains(" - ")) fn.substringBefore(" - ").trim().ifBlank { "未知艺术家" } else "未知艺术家"
        }
    val coverUrl: String
        get() {
            val raw = trans_param?.union_cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    fun toSongInfo(): SongInfo? {
        if (playHash.isBlank()) return null
        return SongInfo(
            title = title,
            artist = artist,
            filePath = "$playHash|0",
            albumArtUri = coverUrl,
            duration = duration.toLong() * 1000L
        )
    }
}

/** VIP 音乐（vip_music.list）：duration 单位为毫秒 */
data class YuekuVipMusic(
    val list: List<YuekuVipSong>? = null,
    val total: Int = 0
)

data class YuekuVipSong(
    val filename: String? = null,
    @com.google.gson.annotations.SerializedName("singer_name")
    val singerName: String? = null,
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("320hash")
    val hash320: String? = null,
    @com.google.gson.annotations.SerializedName("album_audio_id")
    val albumAudioId: Long = 0,
    @com.google.gson.annotations.SerializedName("album_cover")
    val albumCover: String? = null,
    @com.google.gson.annotations.SerializedName("singer_avatar")
    val singerAvatar: String? = null,
    val duration: Int = 0,
    val remark: String? = null
) {
    val playHash: String get() = hash ?: hash320 ?: ""
    val title: String
        get() {
            val fn = filename ?: return "未知歌曲"
            return fn.substringAfter(" - ", fn).trim().ifBlank { fn }
        }
    val artist: String get() = singerName?.takeIf { it.isNotBlank() } ?: "未知艺术家"
    val coverUrl: String
        get() {
            val raw = albumCover ?: singerAvatar ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    fun toSongInfo(): SongInfo? {
        if (playHash.isBlank()) return null
        return SongInfo(
            title = title,
            artist = artist,
            filePath = "$playHash|$albumAudioId",
            albumArtUri = coverUrl,
            duration = duration.toLong()
        )
    }
}

/** 分类专区（category_area）：DJ/车载/儿童/影视/游戏/韩流/电音/抖音/纯音乐/情歌/欧美/国风/二次元…… */
data class YuekuArea(
    val id: String? = null,
    val name: String? = null,
    val content: String? = null,
    val images: String? = null,
    @com.google.gson.annotations.SerializedName("song_list")
    val songList: List<YuekuAreaSong>? = null
)

data class YuekuAreaSong(
    val id: Long = 0,
    val name: String? = null,
    val images: String? = null,
    @com.google.gson.annotations.SerializedName("data_img")
    val dataImg: String? = null,
    // 播放量文本（一般为字符串，防御性兼容数字）
    val extend: Any? = null,
    @com.google.gson.annotations.SerializedName("global_specialid")
    val globalSpecialId: String? = null
) {
    val coverUrl: String
        get() {
            val raw = images ?: dataImg ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    /** 只有 gid（无 specialid），靠歌单详情页的 gid 直开链路打开 */
    fun toSearchPlaylistItem() = SearchPlaylistItem(
        specialid = 0,
        specialname = name,
        img = images ?: dataImg,
        play_count = yuekuCountText(extend),
        gid = globalSpecialId
    )
}

/** 推荐歌单（recommend）：extra 里同时有 specialid 与 global_specialid，双保险 */
data class YuekuRecommend(
    val title: String? = null,
    val imgurl: String? = null,
    val extra: YuekuRecommendExtra? = null
) {
    fun toSearchPlaylistItem() = SearchPlaylistItem(
        specialid = extra?.specialid ?: 0,
        specialname = extra?.specialname ?: title,
        song_count = extra?.songcount ?: 0,
        img = imgurl,
        nickname = extra?.userName,
        play_count = yuekuCountText(extra?.playCount),
        intro = extra?.intro,
        gid = extra?.globalSpecialId
    )
}

data class YuekuRecommendExtra(
    val specialid: Long = 0,
    val specialname: String? = null,
    val songcount: Int = 0,
    @com.google.gson.annotations.SerializedName("global_specialid")
    val globalSpecialId: String? = null,
    @com.google.gson.annotations.SerializedName("user_name")
    val userName: String? = null,
    @com.google.gson.annotations.SerializedName("play_count")
    val playCount: Any? = null,
    val intro: String? = null
)

/** 新专辑（album）：v1 只解析，详情页待 /album/songs 探明后再做 */
data class YuekuAlbum(
    val albumid: Long = 0,
    val albumname: String? = null,
    val singername: String? = null,
    val imgurl: String? = null,
    val publishtime: String? = null,
    val intro: String? = null
)

// ==================== 乐库 banner / 电台 ====================

data class YuekuBannerResponse(
    val status: Int = 0,
    val data: YuekuBannerData? = null
)

data class YuekuBannerData(
    val timestamp: Long = 0,
    val ads: List<YuekuAd>? = null
)

data class YuekuAd(
    val id: Long = 0,
    val title: String? = null,
    @com.google.gson.annotations.SerializedName("img_url")
    val imgUrl: String? = null
) {
    val coverUrl: String
        get() {
            val raw = imgUrl ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("http://", "https://")
        }
}

data class YuekuFmResponse(
    val status: Int = 0,
    val data: List<YuekuFmGroup>? = null
)

data class YuekuFmGroup(
    @com.google.gson.annotations.SerializedName("time_fm_cn")
    val timeCn: String? = null,
    @com.google.gson.annotations.SerializedName("rcm_text")
    val rcmText: String? = null,
    @com.google.gson.annotations.SerializedName("fm_list")
    val fmList: List<YuekuFm>? = null
)

data class YuekuFm(
    @com.google.gson.annotations.SerializedName("fm_id")
    val fmId: Long = 0,
    @com.google.gson.annotations.SerializedName("fm_name")
    val fmName: String? = null,
    val banner: String? = null,
    val imgUrl480: String? = null,
    @com.google.gson.annotations.SerializedName("song_info")
    val songInfo: YuekuFmSong? = null
) {
    val coverUrl: String
        get() {
            val raw = banner ?: imgUrl480 ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("http://", "https://")
        }
}

data class YuekuFmSong(
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("320hash")
    val hash320: String? = null,
    // 格式 "歌手 - 歌名"
    val name: String? = null,
    @com.google.gson.annotations.SerializedName("album_audio_id")
    val albumAudioId: Long = 0,
    // 毫秒
    val time: Int = 0
) {
    val playHash: String get() = hash ?: hash320 ?: ""
    val title: String
        get() {
            val n = name ?: return "未知歌曲"
            return n.substringAfter(" - ", n).trim().ifBlank { n }
        }
    val artist: String
        get() {
            val n = name ?: return "未知艺术家"
            return if (n.contains(" - ")) n.substringBefore(" - ").trim().ifBlank { "未知艺术家" } else "未知艺术家"
        }
    fun toSongInfo(cover: String = ""): SongInfo? {
        if (playHash.isBlank()) return null
        return SongInfo(
            title = title,
            artist = artist,
            filePath = "$playHash|$albumAudioId",
            albumArtUri = cover,
            duration = time.toLong()
        )
    }
}

// ==================== 编辑精选 ====================
// 数据来自后端 /ip（2026-09-03 实测：id=99070 百万收藏歌曲汇总，total=9161，分页）
// type=audios 返回歌曲列表；albums/videos/author_list 结构不同，探针另抓后再接。

data class IpResponse(
    val status: Int = 0,
    @com.google.gson.annotations.SerializedName("error_code")
    val errorCode: Int = 0,
    val total: Int = 0,
    val data: List<IpSong>? = null
)

// ==================== 乐库「语种/风格」页（单曲推荐） ====================

data class KgStyleRecommendResponse(
    val status: Int = 0,
    val data: KgStyleRecommendData? = null
)

data class KgStyleRecommendData(
    val title: String? = null,
    @com.google.gson.annotations.SerializedName("tagids")
    val tagIds: String? = null,
    @com.google.gson.annotations.SerializedName("song_list")
    val songs: List<KgRecommendSong>? = null,
    @com.google.gson.annotations.SerializedName("tag_info")
    val tagInfo: List<KgRecommendTagGroup>? = null
)

data class KgRecommendTagGroup(
    val name: String? = null,
    val child: List<KgRecommendTag>? = null
)

data class KgRecommendTag(
    val id: String? = null,
    val name: String? = null
)

data class KgRecommendSong(
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("album_audio_id")
    val albumAudioId: Long = 0,
    @com.google.gson.annotations.SerializedName("mixsongid")
    val mixSongId: Long = 0,
    val songname: String? = null,
    @com.google.gson.annotations.SerializedName("filename")
    val fileName: String? = null,
    @com.google.gson.annotations.SerializedName("author_name")
    val authorName: String? = null,
    @com.google.gson.annotations.SerializedName("album_id")
    val albumId: String? = null,
    // 形如 http://imge.kugou.com/stdmusic/{size}/xxx.jpg
    @com.google.gson.annotations.SerializedName("sizable_cover")
    val cover: String? = null,
    val language: String? = null,
    @com.google.gson.annotations.SerializedName("time_length")
    val durationSec: Int = 0,
    val tags: List<KgRecommendSongTag>? = null
)

data class KgRecommendSongTag(
    @com.google.gson.annotations.SerializedName("tag_id")
    val tagId: String? = null,
    @com.google.gson.annotations.SerializedName("tag_name")
    val tagName: String? = null
)

data class IpSong(
    val base: IpSongBase? = null,
    @com.google.gson.annotations.SerializedName("audio_info")
    val audioInfo: IpAudioInfo? = null,
    @com.google.gson.annotations.SerializedName("album_info")
    val albumInfo: IpAlbumInfo? = null,
    val cover: IpCover? = null
) {
    val playHash: String get() = audioInfo?.hash ?: audioInfo?.hash320 ?: ""
    val title: String get() = base?.songname?.takeIf { it.isNotBlank() } ?: "未知歌曲"
    val artist: String get() = base?.authorName?.takeIf { it.isNotBlank() } ?: "未知艺术家"
    val coverUrl: String
        get() {
            val raw = cover?.unionCover ?: albumInfo?.cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    fun toSongInfo(): SongInfo? {
        if (playHash.isBlank()) return null
        return SongInfo(
            title = title,
            artist = artist,
            filePath = "$playHash|${base?.albumAudioId ?: 0}",
            albumArtUri = coverUrl,
            duration = (audioInfo?.timelength ?: 0).toLong()
        )
    }
}

data class IpSongBase(
    @com.google.gson.annotations.SerializedName("album_audio_id")
    val albumAudioId: Long = 0,
    @com.google.gson.annotations.SerializedName("audio_id")
    val audioId: Long = 0,
    val songname: String? = null,
    @com.google.gson.annotations.SerializedName("author_name")
    val authorName: String? = null,
    @com.google.gson.annotations.SerializedName("album_name")
    val albumName: String? = null
)

data class IpAudioInfo(
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("hash_320")
    val hash320: String? = null,
    // 毫秒
    val timelength: Int = 0
)

data class IpAlbumInfo(
    val cover: String? = null
)

data class IpCover(
    @com.google.gson.annotations.SerializedName("union_cover")
    val unionCover: String? = null
)

// ==================== 专区详情（/ip/zone/home） ====================
// 模块混合：歌曲（resource_type=2，extend 里 hash，可播）、歌单（type=3，gid 可开）、
// MV（type=8，无播放器）、歌手（type=5）。解析宽容：只认能播的歌，其它忽略。

data class IpZoneHomeResponse(
    val status: Int = 0,
    val data: IpZoneHomeData? = null
)

data class IpZoneHomeData(
    val module: List<IpZoneModule>? = null
)

data class IpZoneModule(
    @com.google.gson.annotations.SerializedName("module_id")
    val moduleId: Long = 0,
    val items: List<IpZoneItem>? = null
)

data class IpZoneItem(
    @com.google.gson.annotations.SerializedName("resource_type")
    val resourceType: Int = 0,
    @com.google.gson.annotations.SerializedName("resource_name")
    val resourceName: String? = null,
    @com.google.gson.annotations.SerializedName("resource_icon")
    val resourceIcon: String? = null,
    val extend: IpZoneItemExtend? = null
) {
    fun toSongInfo(): SongInfo? {
        val h = extend?.hash
        if (h.isNullOrBlank()) return null
        val coverRaw = resourceIcon ?: extend?.album?.sizableCover ?: ""
        return SongInfo(
            title = resourceName?.takeIf { it.isNotBlank() } ?: "未知歌曲",
            artist = extend?.singername?.takeIf { it.isNotBlank() } ?: "未知艺术家",
            filePath = "$h|${extend?.albumAudioId ?: 0}",
            albumArtUri = coverRaw.replace("{size}", "240").replace("http://", "https://"),
            duration = (extend?.duration ?: 0).toLong()
        )
    }

    /** 歌单模块条目 → 歌单（gid 直开详情页；specialid 恒为 0，走 gid 链路） */
    fun toSearchPlaylistItem(): SearchPlaylistItem? {
        val gid = extend?.globalSpecialId
        if (gid.isNullOrBlank()) return null
        return SearchPlaylistItem(
            specialid = 0,
            specialname = resourceName,
            img = resourceIcon,
            nickname = extend?.singerName,
            play_count = extend?.playCountFriendly,
            gid = gid
        )
    }
}

data class IpZoneItemExtend(
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("album_audio_id")
    val albumAudioId: Long = 0,
    val singername: String? = null,
    // 毫秒
    val duration: Int = 0,
    val album: IpZoneItemAlbum? = null,
    // 歌单模块条目用：gid 直开详情页
    @com.google.gson.annotations.SerializedName("global_specialid")
    val globalSpecialId: String? = null,
    @com.google.gson.annotations.SerializedName("singer_name")
    val singerName: String? = null,
    @com.google.gson.annotations.SerializedName("play_count_friendly")
    val playCountFriendly: String? = null
)

data class IpZoneItemAlbum(
    @com.google.gson.annotations.SerializedName("album_name")
    val albumName: String? = null,
    @com.google.gson.annotations.SerializedName("sizable_cover")
    val sizableCover: String? = null
)

/** 编辑精选专区批量备货（乐库卡片/详情/首页卡片三处共用）：
 * 按游标顺序拿 pageCount 页（空页回绕到开头），汇总打散取 targetCount 首。
 * 游标读写由调用方提供——都读写同一份 prefs 的 zone_page_<id> 即可全局轮转不重复。
 * 返回 Pair(歌曲, 专区总数)。**页与页之间并行请求**（原先是串行逐页，两页就是两次等待）。 */
suspend fun fetchIpZoneBatch(
    ipId: Long,
    pageCount: Int = 2,
    pageSize: Int = 30,
    targetCount: Int = 50,
    getCursor: () -> Int,
    setCursor: (Int) -> Unit
): Pair<List<SongInfo>, Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    val start = getCursor().coerceAtLeast(1)

    // 单页请求：失败返回空列表，不抛异常（返回 页码/专区总数/歌曲）
    suspend fun fetchPage(page: Int): Triple<Int, Int, List<SongInfo>> {
        val resp = runCatching {
            KuGouApi.service.getIpSongs(ipId, "audios", page, pageSize, System.currentTimeMillis())
        }.getOrNull() ?: return Triple(page, 0, emptyList())
        return Triple(page, resp.total, resp.data.orEmpty().mapNotNull { it.toSongInfo() })
    }

    // 这几页并行拉，总耗时 = 最慢一页
    val results = coroutineScope {
        (start until start + pageCount).map { p -> async { fetchPage(p) } }.awaitAll()
    }

    val pool = mutableListOf<SongInfo>()
    var total = 0
    var next = start
    results.sortedBy { it.first }.forEach { (page, pageTotal, songs) ->
        if (pageTotal > 0) total = pageTotal
        if (songs.isEmpty()) return@forEach
        songs.filter { s -> pool.none { it.filePath == s.filePath } }.forEach { pool.add(it) }
        if (page >= next) next = page + 1
    }
    // 全空且不在开头：疑似到头，回绕第 1 页再试一次
    if (pool.isEmpty() && start > 1) {
        val (_, pageTotal, songs) = fetchPage(1)
        if (pageTotal > 0) total = pageTotal
        songs.filter { s -> pool.none { it.filePath == s.filePath } }.forEach { pool.add(it) }
        if (songs.isNotEmpty()) next = 2
    }
    setCursor(next)
    android.util.Log.d("LxMusic_IpZone", "[备货] ip=$ipId 并行拉${results.count { it.third.isNotEmpty() }}页 → ${pool.size}首（游标→$next，总数$total）")
    Pair(pool.shuffled().take(targetCount), total)
}

// ==================== 用户歌单 ====================

data class UserPlaylistResponse(
    val status: Int = 0,
    val data: UserPlaylistData? = null
)

data class UserPlaylistData(
    @com.google.gson.annotations.SerializedName("info")
    val list: List<UserPlaylistItem>? = null,
    val total: Int = 0
)

data class UserPlaylistItem(
    val listid: Long = 0,
    @com.google.gson.annotations.SerializedName("name")
    val listname: String? = null,
    val pic: String? = null,
    @com.google.gson.annotations.SerializedName("count")
    val songcount: Int = 0,
    val list_create_userid: Long = 0,
    @com.google.gson.annotations.SerializedName("is_def")
    val is_default: Int = 0,
    val global_collection_id: String? = null,
    // 歌单版本号：酷狗增删歌曲需要带当前版本，否则会返回“版本不符”错误
    @com.google.gson.annotations.SerializedName("list_ver", alternate = ["listver"])
    val list_ver: Long = 0
) {
    val coverUrl: String
        get() {
            val raw = pic ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

// ==================== 官方歌单分类 / 场景专区 ====================

data class KgPlaylistTagsResponse(
    val status: Int = 0,
    val data: List<KgPlaylistTagGroup>? = null
)

data class KgPlaylistTagGroup(
    @com.google.gson.annotations.SerializedName("tag_id")
    val tagId: String = "",
    @com.google.gson.annotations.SerializedName("tag_name")
    val tagName: String = "",
    @com.google.gson.annotations.SerializedName("son")
    val children: List<KgPlaylistTag>? = null
)

data class KgPlaylistTag(
    @com.google.gson.annotations.SerializedName("tag_id")
    val tagId: String = "",
    @com.google.gson.annotations.SerializedName("tag_name")
    val tagName: String = ""
)

data class KgTopPlaylistResponse(
    val status: Int = 0,
    val data: KgTopPlaylistData? = null
)

data class KgTopPlaylistData(
    @com.google.gson.annotations.SerializedName("special_list")
    val list: List<KgSpecialItem>? = null,
    @com.google.gson.annotations.SerializedName("has_next")
    val hasNext: Int = 0,
    val total: Int = 0
)

data class KgSpecialItem(
    @com.google.gson.annotations.SerializedName("specialid")
    val specialId: Long = 0,
    @com.google.gson.annotations.SerializedName("global_collection_id")
    val globalCollectionId: String? = null,
    @com.google.gson.annotations.SerializedName("specialname")
    val name: String? = null,
    val imgurl: String? = null,
    @com.google.gson.annotations.SerializedName("play_count")
    val playCount: Long = 0,
    val songcount: Int = 0,
    val nickname: String? = null
)

data class KgSceneListsResponse(
    val status: Int = 0,
    val data: KgSceneListsData? = null
)

data class KgSceneListsData(
    val list: List<KgScene>? = null
)

data class KgScene(
    @com.google.gson.annotations.SerializedName("scene_id")
    val sceneId: Long = 0,
    val title: String? = null,
    val label: String? = null,
    val popup: String? = null,
    val pic: String? = null,
    val icon: String? = null,
    val color: String? = null,
    @com.google.gson.annotations.SerializedName("music_tag")
    val musicTag: KgSceneMusicTag? = null
)

data class KgSceneMusicTag(
    @com.google.gson.annotations.SerializedName("module_extra")
    val tags: List<KgSceneTag>? = null
)

data class KgSceneTag(
    @com.google.gson.annotations.SerializedName("tag_id")
    val tagId: Long = 0,
    @com.google.gson.annotations.SerializedName("tag_name")
    val name: String? = null,
    val pic: String? = null,
    @com.google.gson.annotations.SerializedName("content_type")
    val contentType: Int = 0
)

// ==================== 歌单歌曲 ====================

data class PlaylistTracksResponse(
    val status: Int = 0,
    val data: PlaylistTracksData? = null
)

data class PlaylistTracksData(
    @com.google.gson.annotations.SerializedName("songs", alternate = ["info", "list", "songlist", "lists", "data"])
    val list: List<PlaylistTrackSong>? = null,
    @com.google.gson.annotations.SerializedName("count", alternate = ["total", "totalcount", "total_count", "songcount"])
    val count: Int = 0
)

// 新版歌单歌曲 API 响应 (playlist/track/all/new)
data class PlaylistTracksNewResponse(
    val status: Int = 0,
    val data: PlaylistTracksNewData? = null
)

data class PlaylistTracksNewData(
    @com.google.gson.annotations.SerializedName("info", alternate = ["songs", "list", "songlist", "lists", "data"])
    val info: List<PlaylistTrackSong>? = null,
    @com.google.gson.annotations.SerializedName("count", alternate = ["total", "totalcount", "total_count", "songcount"])
    val count: Int = 0,
    // 歌单版本号：增删歌曲需要带当前版本，否则酷狗返厂会拒绝（版本不符）
    @com.google.gson.annotations.SerializedName("list_ver", alternate = ["listver"])
    val list_ver: Long = 0
)

data class PlaylistTrackSingerInfo(
    @com.google.gson.annotations.SerializedName("id", alternate = ["singerid", "singer_id", "author_id"])
    val id: Long = 0,
    @com.google.gson.annotations.SerializedName("name", alternate = ["singername", "singer_name", "author_name"])
    val name: String? = null
)

data class PlaylistAudioInfo(
    val hash_128: String? = null,
    val hash_320: String? = null,
    val hash_flac: String? = null,
    val duration_128: Int = 0,
    val duration_320: Int = 0
)

data class PlaylistTrackSong(
    @com.google.gson.annotations.SerializedName("name", alternate = ["songname", "song_name", "filename", "FileName", "title", "audio_name"])
    val name: String? = null,
    @com.google.gson.annotations.SerializedName("singerinfo", alternate = ["authors", "singers"])
    val singerinfo: List<PlaylistTrackSingerInfo>? = null,
    @com.google.gson.annotations.SerializedName("singername", alternate = ["singer_name", "author_name", "SingerName", "artist"])
    val singername: String? = null,
    @com.google.gson.annotations.SerializedName("hash", alternate = ["Hash", "FileHash", "fileHash", "hash_128"])
    val hash: String? = null,
    @com.google.gson.annotations.SerializedName("album_id", alternate = ["albumid", "AlbumID", "albumId"])
    val album_id: Long = 0,
    @com.google.gson.annotations.SerializedName("audio_id", alternate = ["audioid", "AudioID", "audioId"])
    val audio_id: Long = 0,
    @com.google.gson.annotations.SerializedName("mixsongid", alternate = ["MixSongID", "album_audio_id", "mix_song_id", "id"])
    val mixsongid: Long = 0,
    @com.google.gson.annotations.SerializedName("timelen", alternate = ["duration", "Duration", "duration_128", "time_len", "timeLen"])
    val timelen: Int = 0,
    @com.google.gson.annotations.SerializedName("cover", alternate = ["img", "album_img", "sizable_cover", "union_cover", "pic", "image", "coverUrl"])
    val cover: String? = null,
    val fileid: Long = 0,  // 新版 API 返回的歌单内歌曲 ID，用于精准删除
    val audio_info: PlaylistAudioInfo? = null
) {
    val title: String
        get() {
            val n = name ?: "未知歌曲"
            // API 返回格式: "歌手 - 歌名.mp3"
            val afterDash = n.substringAfter(" - ", "").trim().removeSuffix(".mp3")
            if (afterDash.isNotBlank()) return afterDash
            return n.substringBefore(" - ").trim().removeSuffix(".mp3").ifBlank { n }
        }
    val artist: String
        get() {
            if (!singername.isNullOrBlank()) return singername
            singerinfo?.firstOrNull()?.name?.takeIf { it.isNotBlank() }?.let { return it }
            val n = name ?: ""
            // API 返回格式: "歌手 - 歌名.mp3"
            val beforeDash = n.substringBefore(" - ", "").trim()
            if (beforeDash.isNotBlank() && n.contains(" - ")) return beforeDash
            return "未知艺术家"
        }
    val durationMs: Long
        get() {
            if (timelen > 1000) return timelen.toLong()
            if (timelen > 0) return timelen.toLong() * 1000L
            val audioDur = audio_info?.duration_320 ?: audio_info?.duration_128 ?: 0
            if (audioDur > 1000) return audioDur.toLong()
            if (audioDur > 0) return audioDur.toLong() * 1000L
            return 0L
        }
    val coverUrl: String
        get() {
            val raw = cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

// ==================== 搜索 ====================

data class SearchResponse(
    val status: Int = 0,
    val data: SearchData? = null
)

data class SearchData(
    val lists: List<SearchSong>? = null,
    val total: Int = 0
)

data class SearchSong(
    val FileName: String? = null,
    val SingerName: String? = null,
    val FileHash: String? = null,
    val Audioid: Long = 0,
    val Duration: Int = 0,
    val AlbumID: String? = null,
    val Image: String? = null,
    val MixSongID: Long = 0,
    val SQ: SearchSongQuality? = null,
    val HQ: SearchSongQuality? = null
) {
    val title: String
        get() {
            val n = FileName ?: "未知歌曲"
            return n.substringAfter(" - ", n).trim()
        }
    val artist: String get() = SingerName ?: "未知艺术家"
    val hash: String get() = SQ?.Hash ?: FileHash ?: ""
    val album_audio_id: Long get() = MixSongID.takeIf { it > 0 } ?: Audioid
    val coverUrl: String
        get() {
            val raw = Image ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

data class SearchSongQuality(
    val Hash: String? = null,
    val FileSize: Long = 0,
    val Privilege: Int = 0
)

// ==================== 歌单搜索 ====================

data class SearchPlaylistResponse(
    val status: Int = 0,
    val data: SearchPlaylistData? = null
)

data class SearchPlaylistData(
    val lists: List<SearchPlaylistItem>? = null,
    val total: Int = 0
)

data class SearchPlaylistItem(
    val specialid: Long = 0,
    val specialname: String? = null,
    val song_count: Int = 0,
    val img: String? = null,
    val nickname: String? = null,
    val play_count: String? = null,
    val collect_count: String? = null,
    val intro: String? = null,
    val gid: String? = null
) {
    val coverUrl: String
        get() {
            val raw = img ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

// ==================== 歌手搜索 ====================

data class SearchAuthorResponse(
    val status: Int = 0,
    val data: SearchAuthorData? = null
)

data class SearchAuthorData(
    @com.google.gson.annotations.SerializedName("lists", alternate = ["info", "data", "list"])
    val lists: List<SearchAuthorItem>? = null,
    val total: Int = 0
)

data class SearchAuthorItem(
    @com.google.gson.annotations.SerializedName("authorid", alternate = ["id", "singerid", "singer_id"])
    val authorid: Long = 0,
    @com.google.gson.annotations.SerializedName("authorname", alternate = ["name", "singername", "singer_name", "author_name"])
    val authorname: String? = null,
    @com.google.gson.annotations.SerializedName("avatar", alternate = ["img", "pic", "image", "sizable_cover", "union_cover"])
    val avatar: String? = null,
    @com.google.gson.annotations.SerializedName("songcount", alternate = ["songs_count", "song_count"])
    val songcount: Int = 0,
    @com.google.gson.annotations.SerializedName("albumcount", alternate = ["albums_count", "album_count"])
    val albumcount: Int = 0
) {
    val coverUrl: String
        get() {
            val raw = avatar ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

// ==================== 专辑搜索 ====================

data class SearchAlbumResponse(
    val status: Int = 0,
    val data: SearchAlbumData? = null
)

data class SearchAlbumData(
    @com.google.gson.annotations.SerializedName("lists", alternate = ["info", "data", "list"])
    val lists: List<SearchAlbumItem>? = null,
    val total: Int = 0
)

data class SearchAlbumItem(
    @com.google.gson.annotations.SerializedName("albumid", alternate = ["id", "album_id"])
    val albumid: Long = 0,
    @com.google.gson.annotations.SerializedName("albumname", alternate = ["name", "album_name"])
    val albumname: String? = null,
    @com.google.gson.annotations.SerializedName("cover", alternate = ["img", "pic", "image", "sizable_cover", "union_cover"])
    val cover: String? = null,
    @com.google.gson.annotations.SerializedName("authorname", alternate = ["singername", "singer_name", "author_name"])
    val authorname: String? = null,
    @com.google.gson.annotations.SerializedName("songcount", alternate = ["songs_count", "song_count"])
    val songcount: Int = 0
) {
    val coverUrl: String
        get() {
            val raw = cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
}

// ==================== MV 搜索 ====================

data class SearchMvResponse(
    val status: Int = 0,
    val data: SearchMvData? = null
)

data class SearchMvData(
    @com.google.gson.annotations.SerializedName("lists", alternate = ["info", "data", "list"])
    val lists: List<SearchMvItem>? = null,
    val total: Int = 0
)

data class SearchMvItem(
    @com.google.gson.annotations.SerializedName("mvid", alternate = ["id", "mv_id"])
    val mvid: Long = 0,
    @com.google.gson.annotations.SerializedName("mvname", alternate = ["name", "title", "mv_name"])
    val mvname: String? = null,
    @com.google.gson.annotations.SerializedName("authorname", alternate = ["singername", "singer_name", "author_name"])
    val authorname: String? = null,
    @com.google.gson.annotations.SerializedName("cover", alternate = ["img", "pic", "image", "sizable_cover", "union_cover", "thumbnail"])
    val cover: String? = null,
    @com.google.gson.annotations.SerializedName("duration", alternate = ["timelen", "time_len"])
    val duration: Int = 0,
    @com.google.gson.annotations.SerializedName("playcount", alternate = ["play_count", "play_times"])
    val playcount: String? = null
) {
    val coverUrl: String
        get() {
            val raw = cover ?: ""
            if (raw.isBlank()) return ""
            return raw.replace("{size}", "240").replace("http://", "https://")
        }
    val durationText: String
        get() {
            if (duration <= 0) return ""
            val min = duration / 60
            val sec = duration % 60
            return "${min}:${String.format("%02d", sec)}"
        }
}

// ==================== 热搜 ====================

data class HotSearchResponse(
    val status: Int = 0,
    val data: HotSearchData? = null
)

data class HotSearchData(
    val list: List<HotSearchCategory>? = null
)

data class HotSearchCategory(
    val name: String? = null,
    val keywords: List<HotSearchItem>? = null
)

data class HotSearchItem(
    val keyword: String? = null,
    val reason: String? = null,
    val type: Int = 0
)

// ==================== 搜索建议 ====================

data class SearchSuggestResponse(
    val status: Int = 0,
    val data: List<SearchSuggestCategory>? = null
)

data class SearchSuggestCategory(
    val RecordDatas: List<SearchSuggestItem>? = null,
    val RecordCount: Int = 0,
    val LableName: String? = null
)

data class SearchSuggestItem(
    val HintInfo: String? = null,
    val Hot: Int = 0
)

// ==================== 默认搜索关键词 ====================

data class DefaultKeywordResponse(
    val status: Int = 0,
    val data: DefaultKeywordData? = null
)

data class DefaultKeywordData(
    val keyword: String? = null
)

// ==================== Retrofit 接口 ====================

interface KuGouService {
    @GET("captcha/sent")
    suspend fun sendCaptcha(
        @Query("mobile") mobile: String
    ): CaptchaResponse

    @GET("login/cellphone")
    suspend fun loginWithPhone(
        @Query("mobile") mobile: String,
        @Query("code") code: String
    ): LoginResponse

    // 扫码登录：生成二维码 key（含二维码图片 base64）
    @GET("login/qr/key")
    suspend fun getLoginQrKey(): LoginQrKeyResponse

    // 扫码登录：轮询扫码状态（0 过期 / 1 等待 / 2 待确认 / 4 成功并返回 token）
    @GET("login/qr/check")
    suspend fun checkLoginQr(
        @Query("key") key: String
    ): LoginQrCheckResponse

    // 刷新登录：延长 token 过期时间（酷狗滑动续期，返回新 token/userid 等）。
    // 注意不要频繁调用（上游说明可能被风控），客户端由 LoginTokenKeeper 做天级低频调用。
    @GET("login/token")
    suspend fun refreshLoginToken(
        @Query("token") token: String,
        @Query("userid") userid: Long
    ): LoginResponse

    @GET("user/detail")
    suspend fun getUserDetail(
        @Query("token") token: String,
        @Query("userid") userid: Long
    ): UserDetailResponse

    @GET("everyday/recommend")
    suspend fun getDailyRecommend(
        @Query("token") token: String,
        @Query("userid") userid: Long,
        @Query("platform") platform: String = "android",
        @Query("timestamp") timestamp: Long = 0
    ): DailyRecommendResponse

    @GET("personal/fm")
    suspend fun getPersonalFm(
        @Query("hash") hash: String? = null,
        @Query("remain_songcnt") remainSongCnt: Int = 0,
        @Query("song_pool_id") songPoolId: Int = 0,
        @Query("action") action: String? = null,
        @Query("mark_list") markList: String? = null,
        @Query("hash_like_list") hashLikeList: String? = null,
        @Query("playlist_ver") playlistVer: Int = 2,
        @Query("platform") platform: String = "android"
    ): PersonalFmResponse

    // 历史推荐列表（获取可用的历史日期）
    @GET("everyday/history")
    suspend fun getHistoryList(
        @Query("token") token: String = "",
        @Query("userid") userid: Long = 0,
        @Query("platform") platform: String = "android",
        @Query("mode") mode: String = "list",
        @Query("timestamp") timestamp: Long = 0
    ): HistoryListResponse

    // 历史推荐歌曲（获取指定日期的歌曲）
    @GET("everyday/history")
    suspend fun getHistorySongs(
        @Query("token") token: String = "",
        @Query("userid") userid: Long = 0,
        @Query("platform") platform: String = "android",
        @Query("mode") mode: String = "song",
        @Query("history_name") historyName: String = "",
        @Query("date") date: String = "",
        @Query("timestamp") timestamp: Long = 0
    ): DailyRecommendResponse

    // 风格推荐
    @GET("everyday/style/recommend")
    suspend fun getStyleRecommend(
        @Query("token") token: String = "",
        @Query("userid") userid: Long = 0,
        @Query("platform") platform: String = "android",
        @Query("timestamp") timestamp: Long = 0
    ): DailyRecommendResponse

    @GET("top/card")
    suspend fun getTopCard(
        @Query("card_id") cardId: Int = 1,
        @Query("timestamp") timestamp: Long = 0
    ): TopCardResponse

    // 概念版歌曲推荐
    @GET("top/card/youth")
    suspend fun getTopCardYouth(
        @Query("card_id") cardId: Int,
        @Query("timestamp") timestamp: Long = 0
    ): TopCardResponse

    // 新歌速递
    @GET("top/song")
    suspend fun getTopSong(): TopSongResponse

    // 乐库正式接口（typed 解析）
    @GET("yueku")
    suspend fun getYueku(
        @Query("timestamp") timestamp: Long = 0
    ): YuekuResponse

    @GET("yueku/banner")
    suspend fun getYuekuBanner(
        @Query("timestamp") timestamp: Long = 0
    ): YuekuBannerResponse

    @GET("yueku/fm")
    suspend fun getYuekuFm(
        @Query("timestamp") timestamp: Long = 0
    ): YuekuFmResponse

    // 乐库探针（原始返回，用于查看真实结构；结构确定后再换 typed 解析）
    // 后端对相同 URL 缓存 2 分钟，调用时请传 timestamp 打散缓存
    @GET("yueku")
    suspend fun getYuekuRaw(
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    @GET("yueku/banner")
    suspend fun getYuekuBannerRaw(
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    @GET("yueku/fm")
    suspend fun getYuekuFmRaw(
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    // 编辑精选探针（原始返回，用于查看真实结构；结构确定后再换 typed 解析）
    // /ip、/ip/playlist、/ip/zone/home 需要填 id（示例：87473、329，见文档调用例子）
    @GET("top/ip")
    suspend fun getTopIpRaw(
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    @GET("ip")
    suspend fun getIpRaw(
        @Query("id") id: Long,
        @Query("type") type: String? = null,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    @GET("ip/playlist")
    suspend fun getIpPlaylistRaw(
        @Query("id") id: Long,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    @GET("ip/zone")
    suspend fun getIpZoneRaw(
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    @GET("ip/zone/home")
    suspend fun getIpZoneHomeRaw(
        @Query("id") id: Long,
        @Query("timestamp") timestamp: Long = 0
    ): okhttp3.ResponseBody

    // 专区详情正式接口（混合模块，只取能播的歌）
    @GET("ip/zone/home")
    suspend fun getIpZoneHome(
        @Query("id") id: Long,
        @Query("timestamp") timestamp: Long = 0
    ): IpZoneHomeResponse

    // 编辑精选歌曲正式接口（type=audios，分页：total 可达 9000+，务必分页拉）
    @GET("ip")
    suspend fun getIpSongs(
        @Query("id") id: Long,
        @Query("type") type: String = "audios",
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("timestamp") timestamp: Long = 0
    ): IpResponse

    @GET("user/playlist")
    suspend fun getUserPlaylist(
        @Query("token") token: String,
        @Query("userid") userid: Long,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): UserPlaylistResponse

    /** 官方歌单分类（场景/主题/语种/风格/心情/年代 + 子标签） */
    @GET("playlist/tags")
    suspend fun getPlaylistTags(): KgPlaylistTagsResponse

    /** 官方分类歌单（category_id = 标签 id；0=推荐，11292=Hi-Res） */
    @GET("top/playlist")
    suspend fun getTopPlaylists(
        @Query("category_id") categoryId: String = "0",
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("withtag") withTag: Int = 1,
        @Query("withsong") withSong: Int = 0
    ): KgTopPlaylistResponse

    /** 乐库场景专区（助眠/车载/心情/工作学习/运动/店铺/游戏/广场舞/疗愈/婚礼/母婴） */
    @GET("scene/lists")
    suspend fun getSceneLists(): KgSceneListsResponse

    /** 乐库「语种/风格」单曲推荐（tagids 支持 S/L/M/C 码，如 S14 华语流行、L1 国语） */
    @GET("everyday/style/recommend")
    suspend fun getStyleRecommend(
        @Query("tagids") tagIds: String
    ): KgStyleRecommendResponse

    @GET("playlist/track/all")
    suspend fun getPlaylistTracks(
        @Query("id") collectionId: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): PlaylistTracksResponse

    @GET("playlist/track/all")
    suspend fun getPlaylistTracksRaw(
        @Query("id") id: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): okhttp3.ResponseBody

    @GET("special/song")
    suspend fun getSpecialSongRaw(
        @Query("specialid") specialid: Long,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): okhttp3.ResponseBody

    // 新版歌单歌曲接口 (POST /v4/get_list_all_file)，返回包含正确的 fileid 用于删除
    @GET("playlist/track/all/new")
    suspend fun getPlaylistTracksNew(
        @Query("listid") listId: Long,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): PlaylistTracksNewResponse

    @GET("rank/list")
    suspend fun getRankList(): RankListResponse

    @GET("rank/audio")
    suspend fun getRankAudio(
        @Query("rankid") rankId: Long,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): RankAudioResponse

    @GET("search")
    suspend fun search(
        @Query("keywords") keywords: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30
    ): SearchResponse

    @GET("song/url")
    suspend fun getSongUrl(
        @Query("hash") hash: String,
        @Query("album_audio_id") albumAudioId: Long = 0,
        @Query("quality") quality: String? = null
    ): SongUrlResponse

    @GET("register/dev")
    suspend fun registerDev(): RegisterDevResponse

    // 搜索歌词
    @GET("search/lyric")
    suspend fun searchLyric(
        @Query("hash") hash: String
    ): LyricSearchResponse

    // 获取歌词内容
    @GET("lyric")
    suspend fun getLyric(
        @Query("id") id: String,
        @Query("accesskey") accessKey: String,
        @Query("fmt") fmt: String = "lrc",
        @Query("decode") decode: String = "true"
    ): LyricContentResponse

    // 搜索歌曲
    @GET("search")
    suspend fun search(
        @Query("keywords") keywords: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("type") type: String = "song"
    ): SearchResponse

    // 搜索歌单
    @GET("search")
    suspend fun searchPlaylist(
        @Query("keywords") keywords: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("type") type: String = "special"
    ): SearchPlaylistResponse

    // 搜索歌手
    @GET("search")
    suspend fun searchAuthor(
        @Query("keywords") keywords: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("type") type: String = "author"
    ): SearchAuthorResponse

    // 搜索专辑
    @GET("search")
    suspend fun searchAlbum(
        @Query("keywords") keywords: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("type") type: String = "album"
    ): SearchAlbumResponse

    // 搜索 MV
    @GET("search")
    suspend fun searchMv(
        @Query("keywords") keywords: String,
        @Query("page") page: Int = 1,
        @Query("pagesize") pageSize: Int = 30,
        @Query("type") type: String = "mv"
    ): SearchMvResponse

    // 歌单详情（获取歌单元数据：名称、封面、歌曲数、创建者等）
    @GET("special/detail")
    suspend fun getSpecialDetail(
        @Query("specialid") specialId: Long
    ): okhttp3.ResponseBody

    // 热搜列表
    @GET("search/hot")
    suspend fun getHotSearch(): HotSearchResponse

    // 搜索建议
    @GET("search/suggest")
    suspend fun getSearchSuggest(
        @Query("keywords") keywords: String
    ): SearchSuggestResponse

    // 默认搜索关键词
    @GET("search/default")
    suspend fun getDefaultSearchKeyword(): DefaultKeywordResponse

    // 添加歌曲到歌单
    @GET("playlist/tracks/add")
    suspend fun addToPlaylist(
        @Query("listid") listId: Long,
        @Query("data") data: String,
        @Query("list_ver") listVer: Long = 0
    ): AddToPlaylistResponse

    // 从歌单删除歌曲
    @GET("playlist/tracks/del")
    suspend fun removeFromPlaylist(
        @Query("listid") listId: Long,
        @Query("fileids") fileids: String,
        @Query("list_ver") listVer: Long = 0
    ): AddToPlaylistResponse

    // 新建歌单 (playlist/add；type=0 创建空歌单，source=1) —— 返回原始 body 手动解析
    @GET("playlist/add")
    suspend fun createPlaylistRaw(
        @Query("type") type: Int = 0,
        @Query("name") name: String,
        @Query("is_pri") isPri: Int = 0,
        @Query("source") source: Int = 1
    ): okhttp3.ResponseBody

    // 删除/取消收藏歌单 (playlist/del → v2/delete_list)
    @GET("playlist/del")
    suspend fun deletePlaylist(
        @Query("listid") listId: Long
    ): AddToPlaylistResponse

    // 收藏歌单到酷狗账号 (playlist/add?type=1 → v5/add_list 收藏已存在的在线歌单) —— 原始 body 手动解析
    @GET("playlist/add")
    suspend fun collectPlaylistRaw(
        @Query("type") type: Int = 1,
        @Query("source") source: Int = 1,
        @Query("name") name: String,
        @Query("list_create_userid") listCreateUserId: Long = 0,
        @Query("list_create_listid") listCreateListid: Long = 0,
        @Query("list_create_gid") listCreateGid: String = ""
    ): okhttp3.ResponseBody
}

// ==================== 单例 ====================

object KuGouApi {
    // 服务器地址由构建注入（keystore.properties 的 LX_SERVER_URL），开源仓库中为占位值
    val DEFAULT_BASE_URL: String = BuildConfig.LX_SERVER_URL.ifBlank { "http://your-server:3000/" }

    @Volatile
    var baseUrl: String = DEFAULT_BASE_URL

    /** BFF 后端地址（Java music-hub-backend）：空 = 未启用，使用原有直连链路。
     *  设置页保存时同步、MainActivity 启动时从 prefs 恢复。 */
    @Volatile
    var bffUrl: String = ""

    // dfid 和 token 由应用层设置
    @Volatile
    var dfid: String = ""
    @Volatile
    var token: String = ""
    @Volatile
    var userid: String = ""

    // VIP 账号（用于获取播放 URL）- 由登录时自动设置
    @Volatile
    var ownerToken: String = ""
    @Volatile
    var ownerUserid: String = ""

    // 手动设置的 VIP userid（优先级高于 ownerToken）
    @Volatile
    var vipUserid: String = ""

    // 播放音质: "flac"=无损(默认), "128", "320", "high"
    @Volatile
    var audioQuality: String? = "flac"

    // 当前播放歌曲的音质信息（由 SongDataSource 更新）
    @Volatile
    var lastBitRate: Int = 0
    @Volatile
    var lastExtName: String? = null

    // 歌单歌曲拉取专用 client：原实现每次调用新建 OkHttpClient（连接池/线程池
    // 随翻页反复重建），改为懒加载单例复用
    private val playlistHttpClient by lazy {
        okhttp3.OkHttpClient.Builder()
            .connectTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            // 配置了 BFF 时把候选地址里的后端请求改写走 /api/kg（3000 已收回内网后仍可用）
            .addInterceptor(bffInterceptor())
            .build()
    }

    private var _cookieStore: MutableMap<String, String>? = null

    // 服务端注入/下发的会话 Cookie 变更回调（用于持久化 t1/vip_token 等凭证）；
    // 概念版 /login/token 刷新登录需要登录时下发的 t1 cookie，重启后必须恢复，否则刷新必失败
    @Volatile
    var onServerCookiesChanged: ((Map<String, String>) -> Unit)? = null

    // service 懒创建前的暂存（启动时先 restore、后首次请求时并入）
    private val pendingServerCookies = mutableMapOf<String, String>()

    /** 恢复持久化的服务端 Cookie（每次启动、clearServerCookies 之后调用） */
    fun restoreServerCookies(cookies: Map<String, String>) {
        if (cookies.isEmpty()) return
        pendingServerCookies.putAll(cookies)
        _cookieStore?.putAll(cookies)
        android.util.Log.d("LxMusic", "已恢复服务端 Cookie: ${cookies.keys.joinToString(",")}")
    }

    /** 合并服务端下发的 Cookie（BFF 登录代理透传 Set-Cookie 时调用）并立即持久化 */
    fun mergeServerCookies(cookies: Map<String, String>) {
        if (cookies.isEmpty()) return
        pendingServerCookies.putAll(cookies)
        _cookieStore?.putAll(cookies)
        onServerCookiesChanged?.invoke((_cookieStore ?: pendingServerCookies).toMap())
        android.util.Log.d("LxMusic", "已合并服务端 Cookie: ${cookies.keys.joinToString(",")}")
    }

    /** 清除服务器 Cookie（每次启动时调用，确保获取新设备标识） */
    fun clearServerCookies() {
        _cookieStore?.clear()
        pendingServerCookies.clear()
        android.util.Log.d("LxMusic", "已清除服务器 Cookie")
    }

    /** 清除登录态相关的服务端 Cookie（token/userid/t1/vip_type/vip_token），
     *  保留设备类（dfid/KUGOU_API_*）。退出登录时调用：防止切换账号后旧账号凭据残留，
     *  与下一个账号的会话混搭（曾导致歌单等数据串号）。 */
    fun clearAuthCookies() {
        val authKeys = listOf("token", "userid", "t1", "vip_type", "vip_token")
        _cookieStore?.let { store -> authKeys.forEach { store.remove(it) } }
        authKeys.forEach { pendingServerCookies.remove(it) }
        // 同步持久化快照（清掉 auth 类后写回）
        onServerCookiesChanged?.invoke(_cookieStore?.toMap() ?: emptyMap())
        android.util.Log.d("LxMusic", "已清除登录态 Cookie")
    }

    /** 重建 API 服务（服务器地址变更后调用） */
    fun rebuildService() {
        _service = null
        _ownerService = null
        _cookieStore = null
        pendingServerCookies.clear()
        android.util.Log.d("LxMusic", "API 服务已重建，baseUrl=$baseUrl")
    }

    /** 激活前仍允许的接口：登录/验证码/设备注册/用户详情/激活（激活本身用于解锁） */
    private fun isPreActivationPath(path: String): Boolean =
        path.startsWith("/captcha/") ||
            path.startsWith("/login/") ||
            path.startsWith("/register/") ||
            path.startsWith("/user/detail") ||
            path.startsWith("/vip/")

    /** BFF 全量代理拦截器：配置了 bffUrl 时把所有酷狗请求改写到 BFF（api/kg 前缀下的所有路径）并带激活凭证头。
     *  这样 3000 端口可以只监听回环地址，公网只保留受激活码保护的 BFF 入口。
     *
     *  注意：这里**总是**改写，不再比较原 URL 的 host/port——baseUrl 只是 Retrofit 的占位模板，
     *  指向哪里都不影响实际请求（服务端换地址时客户端无需跟着改）。
     *  也不再对 404 回退直连：3000 已收回内网，回退只会白等一次连接超时；
     *  真正的 404（上游没有该接口）应当原样返回给调用方。 */
    private fun bffInterceptor(): okhttp3.Interceptor = okhttp3.Interceptor { chain ->
        val original = chain.request()
        val bff = bffUrl.trim()
        if (bff.isEmpty()) return@Interceptor chain.proceed(original)
        // 未激活：在线数据接口快速失败（不产生任何网络请求）；登录/注册/激活仍放行
        if (!BffApi.onlineAllowed && !isPreActivationPath(original.url.encodedPath)) {
            throw java.io.IOException("未激活，在线功能不可用")
        }

        var request = original
        val target = runCatching { java.net.URI(bff) }.getOrNull()
        val host = target?.host
        if (target != null && !host.isNullOrBlank()) {
            val builder = okhttp3.HttpUrl.Builder()
                .scheme(target.scheme ?: "http")
                .host(host)
                .encodedPath("/api/kg" + original.url.encodedPath)
                .encodedQuery(original.url.encodedQuery)
            if (target.port != -1) builder.port(target.port)
            request = original.newBuilder().url(builder.build()).build()
        }
        if (BffApi.vipCode.isNotBlank()) {
            request = request.newBuilder().header("X-Vip-Code", BffApi.vipCode).build()
        }
        if (BffApi.vipDevice.isNotBlank()) {
            request = request.newBuilder().header("X-Vip-Device", BffApi.vipDevice).build()
        }
        chain.proceed(request)
    }

    private var _service: KuGouService? = null
    val service: KuGouService
        get() = _service ?: createService().also { _service = it }

    private var _ownerService: KuGouService? = null

    /** 取流专用（借号身份）的 API：独立 OkHttpClient，Cookie 固定为 owner 账号
     *  （未激活时回退当前用户），与普通请求（[service]）的 Cookie 上下文完全隔离。
     *  旧实现用全局 useOwnerAuth 开关切换身份，并发时会把 owner 身份泄漏给同时进行的
     *  歌单/收藏等请求，导致用户列表显示 owner 账号数据（2026-10-11 改为结构隔离）。 */
    val ownerService: KuGouService
        get() = _ownerService ?: createOwnerService().also { _ownerService = it }

    // ==================== 收藏到酷狗（喜欢/歌单增删） ====================

    private var _kugouLikePlaylist: UserPlaylistItem? = null
    private var _kugouLikeHashes: Set<String>? = null
    // 喜欢歌单内 hash -> fileid（删除优先用 fileid，比 hash 更稳）
    private var _kugouLikeFileIds: Map<String, Long> = emptyMap()
    private var _kugouLikeHashesAt: Long = 0L

    /** 统一规范化歌曲 hash（去掉 |后缀、去空格、转大写），避免同一首歌大小写不同导致去重失败 */
    fun normalizedHash(raw: String): String = raw.substringBefore("|").trim().uppercase()

    /** 解析当前账号的「喜欢」歌单（优先名字含「喜欢」的，如"我喜欢的音乐/我喜欢"；否则退回默认歌单），内存缓存 */
    suspend fun resolveKugouLikePlaylist(): UserPlaylistItem? {
        _kugouLikePlaylist?.let { return it }
        if (token.isBlank() || userid.isBlank()) return null
        val uid = userid.toLongOrNull() ?: return null
        return try {
            val resp = service.getUserPlaylist(token, uid)
            val list = resp.data?.list ?: return null
            val defaults = list.filter { it.is_default == 1 }
            if (defaults.isNotEmpty()) {
                android.util.Log.i(
                    "LxMusic_KugouLike",
                    "账号默认歌单: " + defaults.joinToString(" | ") { "${it.listname ?: ""}(${it.listid})" }
                )
            }
            val picked = list.firstOrNull { it.listname?.contains("喜欢") == true }
                ?: defaults.firstOrNull()
                ?: list.firstOrNull()
            picked?.let {
                android.util.Log.i(
                    "LxMusic_KugouLike",
                    "收藏目标歌单: ${it.listname ?: ""} (listid=${it.listid}, is_def=${it.is_default}, list_ver=${it.list_ver})"
                )
            }
            _kugouLikePlaylist = picked
            picked
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "解析喜欢歌单失败: ${e.message}")
            null
        }
    }

    /** 拉取「喜欢」歌单内的歌曲（hash 集合 + hash->fileid 映射），带 60 秒新鲜度缓存，供红心判亮与删除 */
    suspend fun kugouLikeHashes(refresh: Boolean = false): Set<String> {
        val now = System.currentTimeMillis()
        if (!refresh && _kugouLikeHashes != null && now - _kugouLikeHashesAt < 60_000L) {
            return _kugouLikeHashes!!
        }
        val playlist = resolveKugouLikePlaylist() ?: return _kugouLikeHashes ?: emptySet()
        val hashes = mutableSetOf<String>()
        val fileIds = HashMap<String, Long>()
        try {
            var page = 1
            while (page <= 20) {
                val resp = service.getPlaylistTracksNew(playlist.listid, page, 100)
                val info = resp.data?.info.orEmpty()
                info.forEach { t ->
                    val h = t.hash
                    if (h != null && h.isNotBlank()) {
                        val norm = normalizedHash(h)
                        hashes.add(norm)
                        if (t.fileid > 0) fileIds[norm] = t.fileid
                    }
                }
                if (info.size < 100) break
                if ((resp.data?.count ?: 0) in 1..(page * 100)) break
                page++
            }
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "拉取喜欢歌单歌曲失败: ${e.message}")
        }
        _kugouLikeHashes = hashes
        _kugouLikeFileIds = fileIds
        _kugouLikeHashesAt = now
        return hashes
    }

    /** 判断某首歌是否已在「喜欢」歌单（红心判亮用，统一大小写） */
    suspend fun isSongLikedKugou(filePath: String): Boolean {
        val key = normalizedHash(filePath)
        if (key.isBlank()) return false
        return kugouLikeHashes().contains(key)
    }

    /** 获取「喜欢」歌单里某个 hash 对应的 fileid（删除用），没有则 0 */
    fun kugouLikeFileId(hash: String): Long = _kugouLikeFileIds[normalizedHash(hash)] ?: 0L

    /** 拉取官方「喜欢」歌单里的全部歌曲（用于官方模式下「我喜欢的」列表：官方已有的 + 本地先写的合并显示） */
    suspend fun fetchKugouLikeSongs(): List<SongInfo> {
        val playlist = resolveKugouLikePlaylist() ?: return emptyList()
        val gid = playlist.global_collection_id
        val result = mutableListOf<SongInfo>()
        // 优先走 playlist/track/all/new：与 kugouLikeHashes 用同一来源的 hash。
        // 旧实现优先走 gid（playlist/track/all），同一首歌两个接口可能返回不同 hash 变体，
        // 导致喜欢列表里部分歌曲红心不亮（实测 57 首里有 8 首 hash 不一致）。
        try {
            var page = 1
            while (page <= 50) {
                val list = service.getPlaylistTracksNew(playlist.listid, page, 100).data?.info?.mapNotNull { t ->
                    val h = t.hash ?: return@mapNotNull null
                    SongInfo(
                        title = t.title,
                        artist = t.artist,
                        filePath = "$h|${t.mixsongid}",
                        albumArtUri = t.coverUrl,
                        duration = t.durationMs,
                        albumId = t.album_id,
                        mixsongid = t.mixsongid
                    )
                }.orEmpty()
                if (list.isEmpty()) break
                result.addAll(list)
                if (list.size < 100) break
                page++
            }
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "拉取官方喜欢歌曲(new)失败: ${e.message}")
        }
        if (result.isNotEmpty()) {
            // new 接口按 sort 降序返回（旧→新），界面习惯新喜欢的在前，反转成倒序
            result.reverse()
            return result
        }
        // 兜底：gid 接口（仅在 new 接口无结果时使用）
        if (!gid.isNullOrBlank()) {
            try {
                var page = 1
                while (page <= 50) {
                    val (s, _) = fetchSpecialPlaylistSongs(0L, gid, page, 100)
                    if (s.isEmpty()) break
                    result.addAll(s)
                    if (s.size < 100) break
                    page++
                }
            } catch (e: Exception) {
                android.util.Log.w("LxMusic_KugouLike", "拉取官方喜欢歌曲(gid)失败: ${e.message}")
            }
        }
        return result
    }

    private val kugouListVerCache = HashMap<Long, Long>()

    /** 获取酷狗歌单当前的 list_ver（增删歌曲需要同步版本号，版本不符酷狗会拒绝），内存缓存 */
    suspend fun fetchKugouListVer(listid: Long, force: Boolean = false): Long {
        if (listid <= 0) return 0L
        if (!force) kugouListVerCache[listid]?.let { return it }
        return try {
            val ver = service.getPlaylistTracksNew(listid, 1, 1).data?.list_ver ?: 0L
            if (ver > 0) kugouListVerCache[listid] = ver
            ver
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "获取歌单 $listid list_ver 失败: ${e.message}")
            0L
        }
    }

    /** 把一首歌加入指定酷狗歌单（喜欢歌单/自建歌单都走这里） */
    suspend fun addSongToKugouPlaylist(listid: Long, song: SongInfo, listVer: Long = 0): Boolean {
        val hash = song.filePath.substringBefore("|")
        if (hash.isBlank() || listid <= 0) return false
        val name = song.title.ifBlank { hash }
        val data = "$name|$hash|${song.albumId}|${song.mixsongid}"
        // 加歌对版本号宽松，不再额外请求 list_ver（删除才需要），减少一次往返
        return try {
            val t0 = System.currentTimeMillis()
            val resp = service.addToPlaylist(listid, data, listVer)
            val elapsed = System.currentTimeMillis() - t0
            val ok = resp.status == 1 && resp.errcode == 0
            android.util.Log.i(
                "LxMusic_KugouLike",
                "加歌到歌单 $listid: ok=$ok, status=${resp.status}, errcode=${resp.errcode}, errmsg=${resp.errmsg}, 耗时=${elapsed}ms"
            )
            if (ok) {
                recordLocallyAdded(listid, hash, song)
                kugouListVerCache.remove(listid)
            }
            ok
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "加歌到歌单 $listid 异常: ${e.message}")
            false
        }
    }

    /** 从指定酷狗歌单移除歌曲（按 hash）；删除前强制刷新 list_ver，避免连续删除因版本过期失败 */
    suspend fun removeFromKugouPlaylist(listid: Long, song: SongInfo, listVer: Long = 0): Boolean {
        val hash = song.filePath.substringBefore("|")
        if (hash.isBlank() || listid <= 0) return false
        val ver = fetchKugouListVer(listid, force = true).takeIf { it > 0 } ?: listVer
        return try {
            val t0 = System.currentTimeMillis()
            val resp = service.removeFromPlaylist(listid, hash, ver)
            val elapsed = System.currentTimeMillis() - t0
            val ok = resp.status == 1 && resp.errcode == 0
            android.util.Log.i(
                "LxMusic_KugouLike",
                "从歌单 $listid 删歌(hash): ok=$ok, status=${resp.status}, errcode=${resp.errcode}, errmsg=${resp.errmsg}, 耗时=${elapsed}ms"
            )
            if (ok) kugouListVerCache.remove(listid)
            ok
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "从歌单 $listid 删歌(hash)异常: ${e.message}")
            false
        }
    }

    /** 从指定酷狗歌单移除歌曲（按 fileid，更稳）；删除前强制刷新 list_ver */
    suspend fun removeFromKugouPlaylistByFileid(listid: Long, fileid: Long, listVer: Long = 0): Boolean {
        if (fileid <= 0 || listid <= 0) return false
        val ver = fetchKugouListVer(listid, force = true).takeIf { it > 0 } ?: listVer
        return try {
            val t0 = System.currentTimeMillis()
            val resp = service.removeFromPlaylist(listid, fileid.toString(), ver)
            val elapsed = System.currentTimeMillis() - t0
            val ok = resp.status == 1 && resp.errcode == 0
            android.util.Log.i(
                "LxMusic_KugouLike",
                "从歌单 $listid 删歌(fileid=$fileid): ok=$ok, status=${resp.status}, errcode=${resp.errcode}, errmsg=${resp.errmsg}, 耗时=${elapsed}ms"
            )
            if (ok) kugouListVerCache.remove(listid)
            ok
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "从歌单 $listid 删歌(fileid=$fileid)异常: ${e.message}")
            false
        }
    }

    /** 收藏到「喜欢」歌单 */
    suspend fun addToKugouLike(song: SongInfo): Boolean {
        val p = resolveKugouLikePlaylist() ?: return false
        val ok = addSongToKugouPlaylist(p.listid, song, p.list_ver)
        if (ok) noteKugouLikeAdded(song.filePath.substringBefore("|"))
        return ok
    }

    /** 从「喜欢」歌单取消：优先按 fileid 删除，没有 fileid 再按 hash 删除 */
    suspend fun removeFromKugouLike(song: SongInfo): Boolean {
        val p = resolveKugouLikePlaylist() ?: return false
        val hash = song.filePath.substringBefore("|")
        var ok = false
        val fileId = kugouLikeFileId(hash)
        if (fileId > 0) {
            ok = removeFromKugouPlaylistByFileid(p.listid, fileId, p.list_ver)
        }
        if (!ok) {
            ok = removeFromKugouPlaylist(p.listid, song, p.list_ver)
        }
        if (ok) {
            noteKugouLikeRemoved(hash)
            recordLocallyRemoved(p.listid, hash)
        }
        return ok
    }

    /** 更新内存里的喜欢 hash 缓存（收藏成功后调用） */
    fun noteKugouLikeAdded(hash: String) {
        val norm = normalizedHash(hash)
        if (norm.isBlank()) return
        val s = _kugouLikeHashes
        if (s != null) _kugouLikeHashes = s + norm
    }

    /** 更新内存里的喜欢 hash 缓存（取消收藏后调用） */
    fun noteKugouLikeRemoved(hash: String) {
        val norm = normalizedHash(hash)
        if (norm.isBlank()) return
        val s = _kugouLikeHashes
        if (s != null) _kugouLikeHashes = s - norm
        if (_kugouLikeFileIds.containsKey(norm)) _kugouLikeFileIds = _kugouLikeFileIds - norm
    }

    /** 清除酷狗「喜欢」歌单相关缓存（登录/退出/切换账号时调用，避免串账号） */
    fun clearKugouLikeCache() {
        _kugouLikePlaylist = null
        _kugouLikeHashes = null
        _kugouLikeFileIds = emptyMap()
        _kugouLikeHashesAt = 0L
        kugouListVerCache.clear()
        playlistRealCounts.clear()
        locallyAddedSongs.clear()
        locallyRemovedHashes.clear()
        locallyAddedPlaylists.clear()
        collectedPlaylistListids.clear()
        _likedCount = null
        com.example.lxmusic.data.kugou.KuGouLibrary.reset()
    }

    // ---- 云端歌单「真实歌曲数」/「本地乐观新增」缓存（酷狗读端同步慢，用于即时显示） ----

    private val playlistRealCounts = HashMap<Long, Int>()

    /** 歌单增删成功后的版本号：详情页监听它即时重载（官方读端有延迟，本地乐观数据兜底） */
    private val _playlistOpsVersion = kotlinx.coroutines.flow.MutableStateFlow(0L)
    val playlistOpsVersion: kotlinx.coroutines.flow.StateFlow<Long> = _playlistOpsVersion

    private fun bumpPlaylistOpsVersion() {
        _playlistOpsVersion.value = _playlistOpsVersion.value + 1L
    }

    fun recordPlaylistRealCount(listid: Long, count: Int) {
        if (listid <= 0 || count < 0) return
        val cur = playlistRealCounts[listid]
        if (cur == null || count > cur) playlistRealCounts[listid] = count
    }

    fun playlistRealCount(listid: Long): Int? = playlistRealCounts[listid]

    // 「我喜欢的」数量：官方喜欢 ∪ 本地喜欢镜像 的合并数（由喜欢详情页记录，收藏/取消增减）
    private var _likedCount: Int? = null

    fun recordLikedCount(count: Int) {
        if (count >= 0) _likedCount = count
    }

    fun likedCount(): Int? = _likedCount

    fun bumpLikedCount(delta: Int) {
        val cur = _likedCount
        if (cur != null && cur + delta >= 0) _likedCount = cur + delta
    }

    private val locallyAddedSongs = HashMap<Long, MutableMap<String, SongInfo>>()

    /** 记录一次成功加歌（用于详情页即时显示与卡片计数+1） */
    fun recordLocallyAdded(listid: Long, hash: String, song: SongInfo) {
        val norm = normalizedHash(hash)
        if (listid <= 0 || norm.isBlank()) return
        locallyAddedSongs.getOrPut(listid) { HashMap() }[norm] = song
        // 只有已经用官方数量初始化过计数才 +1；否则等官方数量到来后由 recordPlaylistRealCount 覆盖
        val cur = playlistRealCounts[listid]
        if (cur != null) playlistRealCounts[listid] = cur + 1
        bumpPlaylistOpsVersion()
    }

    /** 记录一次成功删除（计数-1、移除本地乐观显示、标记已删除以便从列表过滤） */
    fun recordLocallyRemoved(listid: Long, hash: String) {
        val norm = normalizedHash(hash)
        if (listid <= 0 || norm.isBlank()) return
        locallyRemovedHashes.getOrPut(listid) { HashSet() }.add(norm)
        locallyAddedSongs[listid]?.remove(norm)
        val cur = playlistRealCounts[listid]
        if (cur != null && cur > 0) playlistRealCounts[listid] = cur - 1
        bumpPlaylistOpsVersion()
    }

    // 已删除的歌曲 hash（从列表显示中过滤，配合酷狗读端同步慢时的即时删除）
    private val locallyRemovedHashes = HashMap<Long, MutableSet<String>>()

    /** 只过滤本地已删除的歌（追加页用，避免多页时重复前置新增） */
    fun filterLocallyRemoved(listid: Long, serverSongs: List<SongInfo>): List<SongInfo> {
        val removed = locallyRemovedHashes[listid] ?: return serverSongs
        if (removed.isEmpty()) return serverSongs
        return serverSongs.filter { normalizedHash(it.filePath) !in removed }
    }

    /** 详情页合并：先滤掉本地已删除的歌，再前置本地乐观新增（按 hash 去重 + 歌名/歌手兜底） */
    fun applyLocalOps(listid: Long, serverSongs: List<SongInfo>): List<SongInfo> {
        val filtered = filterLocallyRemoved(listid, serverSongs)
        val local = locallyAddedSongs[listid] ?: return filtered
        if (local.isEmpty()) return filtered
        val serverHashes = filtered.mapTo(HashSet()) { normalizedHash(it.filePath) }
        val serverTitleKeys = filtered.mapTo(HashSet()) { titleArtistKey(it) }
        val toPrepend = mutableListOf<SongInfo>()
        val toDrop = mutableListOf<String>()
        local.forEach { (key, song) ->
            val norm = normalizedHash(key)
            if (norm in serverHashes || titleArtistKey(song) in serverTitleKeys) {
                // 酷狗已经同步到这首歌，不再需要本地假显示
                toDrop.add(key)
            } else {
                toPrepend.add(song)
            }
        }
        toDrop.forEach { locallyAddedSongs[listid]?.remove(it) }
        if (toPrepend.isEmpty()) return filtered
        return toPrepend.reversed() + filtered
    }

    /** 歌名+歌手 去重键（用于 hash 变体时的兜底去重） */
    private fun titleArtistKey(song: SongInfo): String =
        (song.title.trim() + "|" + song.artist.trim()).lowercase()

    /** 按本地保存的顺序编号给歌单列表排序（未列出的新歌单追加到末尾） */
    fun applyLocalPlaylistOrder(list: List<UserPlaylistItem>, orderRaw: String?): List<UserPlaylistItem> {
        if (orderRaw.isNullOrBlank()) return list
        val order = orderRaw.split(",").mapNotNull { it.toLongOrNull() }
        if (order.isEmpty()) return list
        val byId = list.associateBy { it.listid }
        val ordered = order.mapNotNull { byId[it] }
        val orderedIds = ordered.map { it.listid }.toSet()
        return ordered + list.filter { it.listid !in orderedIds }
    }

    /** 把歌单列表转成本地顺序字符串（仅本地显示顺序，不同步酷狗） */
    fun encodePlaylistOrder(list: List<UserPlaylistItem>): String =
        list.joinToString(",") { it.listid.toString() }

    /** 稳定化歌单顺序：已保存顺序固定不动，新出现的按当前顺序追加并入「本地顺序」，返回(稳定列表,新顺序串) */
    fun stabilizePlaylistOrder(list: List<UserPlaylistItem>, orderRaw: String?): Pair<List<UserPlaylistItem>, String> {
        val orderedIds = orderRaw?.split(",")?.mapNotNull { it.toLongOrNull() }.orEmpty()
        val byId = list.associateBy { it.listid }
        val ordered = orderedIds.mapNotNull { byId[it] }
        val known = ordered.map { it.listid }.toSet()
        val rest = list.filter { it.listid !in known }
        val stable = ordered + rest
        return Pair(stable, stable.joinToString(",") { it.listid.toString() })
    }

    /** 分组排序：我喜欢的置顶 → 自建/默认 → 收藏的别人 + 本地镜像（按名字去重）；返回(列表, 镜像条目的 listid 集合) */
    fun groupPlaylists(
        official: List<UserPlaylistItem>,
        mirror: List<UserPlaylistItem>,
        uid: Long,
        likeName: String
    ): Pair<List<UserPlaylistItem>, Set<Long>> {
        val officialNames = official.mapNotNull { it.listname }.toHashSet()
        val mirrorVisible = mirror.filter { !officialNames.contains(it.listname) }
        val top = official.filter { it.listname == likeName }
        val topNames = top.mapNotNull { it.listname }.toSet()
        val mine = official.filter {
            (it.is_default == 1 || it.list_create_userid == uid) && it.listname !in topNames
        }
        val collected = official.filter { it.is_default != 1 && it.list_create_userid != uid }
        val mirrorIds = mirrorVisible.map { it.listid }.toSet()
        return Pair(top + mine + collected + mirrorVisible, mirrorIds)
    }

    // ===== 已删除官方歌单黑名单（本地删除立即生效，官方读取端同步前不“回弹”） =====

    fun readDeletedPlaylistIds(prefs: android.content.SharedPreferences, uid: Long): Set<Long> =
        prefs.getString("deleted_kugou_playlists_$uid", null)
            ?.split(",")?.mapNotNull { it.toLongOrNull() }?.toSet() ?: emptySet()

    fun addDeletedPlaylistId(prefs: android.content.SharedPreferences, uid: Long, listid: Long) {
        if (listid <= 0) return
        val ids = readDeletedPlaylistIds(prefs, uid).toMutableSet()
        if (ids.add(listid)) prefs.edit().putString("deleted_kugou_playlists_$uid", ids.joinToString(",")).apply()
    }

    fun removeDeletedPlaylistId(prefs: android.content.SharedPreferences, uid: Long, listid: Long) {
        val ids = readDeletedPlaylistIds(prefs, uid).toMutableSet()
        if (ids.remove(listid)) prefs.edit().putString("deleted_kugou_playlists_$uid", ids.joinToString(",")).apply()
    }

    /** 删除酷狗在线歌单（自建=删除，收藏别人的=取消收藏），外网不可逆操作 */
    suspend fun deleteKuGouPlaylist(listid: Long): Boolean {
        if (listid <= 0) return false
        return try {
            val resp = service.deletePlaylist(listid)
            val ok = resp.status == 1 && resp.errcode == 0
            android.util.Log.i(
                "LxMusic_KugouLike",
                "删除歌单 $listid: ok=$ok, status=${resp.status}, errcode=${resp.errcode}, errmsg=${resp.errmsg}"
            )
            ok
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "删除歌单 $listid 异常: ${e.message}")
            false
        }
    }

    /** 在酷狗新建空歌单，返回新歌单 listid；失败返回 null */
    suspend fun createKugouPlaylist(name: String): Long? {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return null
        return try {
            val (newId, raw) = parsePlaylistAddListid(service.createPlaylistRaw(name = trimmed))
            android.util.Log.i("LxMusic_KugouLike", "新建歌单响应: ${raw.take(300)}")
            if (newId <= 0) {
                android.util.Log.w("LxMusic_KugouLike", "新建歌单未返回 listid: $trimmed, raw=${raw.take(300)}")
                return null
            }
            android.util.Log.i("LxMusic_KugouLike", "新建歌单成功: $trimmed -> listid=$newId")
            newId
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "新建歌单异常: ${e.message}")
            null
        }
    }

    /** 解析 /playlist/add 返回的 JSON，提取新歌单 listid（data/data.info/顶层里的 newlistid·listid，或 data.info.global_collection_id） */
    private fun parsePlaylistAddListid(body: okhttp3.ResponseBody): Pair<Long, String> {
        val str = runCatching { body.string() }.getOrDefault("")
        body.close()
        val id = runCatching {
            val json = org.json.JSONObject(str)
            val d = json.opt("data") as? org.json.JSONObject
            val info = d?.opt("info") as? org.json.JSONObject
            var v = d?.optLong("newlistid", -1L) ?: -1L
            if (v <= 0) v = d?.optLong("listid", -1L) ?: -1L
            if (v <= 0) v = info?.optLong("newlistid", -1L) ?: -1L
            if (v <= 0) v = info?.optLong("listid", -1L) ?: -1L
            if (v <= 0) v = json.optLong("newlistid", -1L)
            if (v <= 0) v = json.optLong("listid", -1L)
            if (v <= 0) v = json.optLong("list_id", -1L)
            // 收藏歌单时新 listid 常藏在 data.info.global_collection_id（collection_{type}_{uid}_{listid}_{x}）
            if (v <= 0) {
                val gid = info?.optString("global_collection_id", "") ?: ""
                v = parseGid(gid)?.second ?: 0L
            }
            if (v > 0) v else 0L
        }.getOrDefault(0L)
        return Pair(id, str)
    }

    // ---- 收藏歌单（把搜索到的在线歌单收藏到酷狗 + 本地乐观置顶） ----

    private val locallyAddedPlaylists = LinkedHashMap<Long, UserPlaylistItem>()
    private val collectedPlaylistListids = HashMap<String, Long>()

    /** 记住某个 gid 收藏成功后在酷狗返回的 listid（供取消收藏时删除） */
    fun rememberCollectedPlaylist(gid: String, collectedListid: Long) {
        if (gid.isNotBlank() && collectedListid > 0) collectedPlaylistListids[gid] = collectedListid
    }

    fun collectedPlaylistListid(gid: String): Long = collectedPlaylistListids[gid] ?: 0L

    /** 记录一条“刚刚收藏”的歌单，用于在歌单列表顶部优先显示（酷狗未同步前） */
    fun recordLocallyAddedPlaylist(item: UserPlaylistItem) {
        if (item.listid <= 0) return
        locallyAddedPlaylists[item.listid] = item
    }

    /** 把本地乐观新增的歌单合并到在线歌单列表（置顶；服务器已返回的用服务器那份） */
    fun mergeLocallyAddedPlaylists(serverList: List<UserPlaylistItem>): List<UserPlaylistItem> {
        if (locallyAddedPlaylists.isEmpty()) return serverList
        val serverIds = serverList.mapTo(HashSet()) { it.listid }
        val added = locallyAddedPlaylists.values.filter { it.listid !in serverIds }
        if (added.isEmpty()) return serverList
        return added.toList() + serverList
    }

    /** 从 gid（collection_{type}_{userid}_{listid}_{x}）解析原歌单 owner userid 与 listid */
    fun parseGid(gid: String): Pair<Long, Long>? {
        val parts = gid.split("_")
        if (parts.size >= 4) {
            val uid = parts.getOrNull(2)?.toLongOrNull()
            val listid = parts.getOrNull(3)?.toLongOrNull()
            if (uid != null && listid != null && uid > 0 && listid > 0) return Pair(uid, listid)
        }
        return null
    }

    /** 把搜索到的在线歌单收藏到酷狗账号（type=1 收藏歌单），成功返回收藏后的 listid */
    suspend fun kuGouCollectPlaylist(name: String, gid: String): Long? {
        val parsed = parseGid(gid) ?: run {
            android.util.Log.w("LxMusic_KugouLike", "收藏歌单: gid 无法解析, gid=$gid（跳过官方收藏）")
            return null
        }
        val (ownerUid, ownerListid) = parsed
        if (name.isBlank()) return null
        return try {
            val (newId, raw) = parsePlaylistAddListid(
                service.collectPlaylistRaw(
                    name = name.trim(),
                    listCreateUserId = ownerUid,
                    listCreateListid = ownerListid,
                    listCreateGid = gid
                )
            )
            android.util.Log.i("LxMusic_KugouLike", "收藏歌单响应: gid=$gid, raw=${raw.take(300)}")
            if (newId <= 0) return null
            android.util.Log.i("LxMusic_KugouLike", "收藏歌单成功: $name -> listid=$newId")
            newId
        } catch (e: Exception) {
            android.util.Log.w("LxMusic_KugouLike", "收藏歌单异常: ${e.message}")
            null
        }
    }

    /**
     * 获取搜索/网络精选歌单内的歌曲列表（支持 gid 与酷狗官方 CDN 多源降级与全量日志调试输出）
     */
    suspend fun fetchSpecialPlaylistSongs(
        specialId: Long,
        gid: String? = null,
        page: Int = 1,
        pageSize: Int = 30
    ): Pair<List<SongInfo>, Int> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        val tag = "LxMusic_Playlist"
        android.util.Log.d(tag, "==================================================")
        android.util.Log.d(tag, ">>> [歌单歌曲请求] specialId=$specialId, gid=$gid, page=$page, pageSize=$pageSize")

        val client = playlistHttpClient

        val candidateUrls = mutableListOf<String>()

        // 说明：playlistHttpClient 挂了 bffInterceptor，而它会把「所有」请求无条件改写到
        // BFF 的 /api/kg 前缀下（不看原 host）。所以原来那 3 个「酷狗官方 CDN / M 站 /
        // specialsearch」绝对地址直连兜底，实际会被改写成 /api/kg/api/v3/... 这种不存在的
        // 路径，永远 404 —— 既是死代码，又让每次加载白等 3 次超时，已删除。
        // 如果以后真要保留酷狗直连兜底，必须另用一个不挂 bffInterceptor 的 OkHttpClient
        // （参见 PublicPlaylistProviders 的独立 client），否则改写依旧生效。

        // 1. 如果有 gid (例如 collection_3_xxx)，优先使用后端接口
        if (!gid.isNullOrBlank()) {
            candidateUrls.add("${baseUrl.trimEnd('/')}/playlist/track/all?id=$gid&page=$page&pagesize=$pageSize")
        }

        // 2. 通过后端 special/song 获取歌曲列表（解析更稳定，字段映射一致）
        candidateUrls.add("${baseUrl.trimEnd('/')}/special/song?specialid=$specialId&page=$page&pagesize=$pageSize")

        // 3. 后端 API 服务器的 playlist/track/all（兜底：用 specialId 作为 id 查询）
        candidateUrls.add("${baseUrl.trimEnd('/')}/playlist/track/all?id=$specialId&page=$page&pagesize=$pageSize")

        val gson = com.google.gson.Gson()

        for (url in candidateUrls) {
            android.util.Log.d(tag, "--> 尝试请求歌单候选地址: $url")
            try {
                val request = okhttp3.Request.Builder()
                    .url(url)
                    .header("User-Agent", "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/100.0.4896.127 Mobile Safari/537.36")
                    .header("Accept", "application/json, text/plain, */*")
                    .build()

                val response = client.newCall(request).execute()
                val code = response.code
                val bodyStr = response.body?.string() ?: ""
                response.close()

                android.util.Log.d(tag, "<-- 接口响应: HTTP $code, 长度 ${bodyStr.length} 字符")
                if (code in 200..299 && bodyStr.isNotBlank() && bodyStr.contains("{")) {
                    val rootObj = try {
                        gson.fromJson(bodyStr, com.google.gson.JsonObject::class.java)
                    } catch (_: Exception) { null }

                    if (rootObj != null) {
                        // 检查是否有错误码报错
                        val status = rootObj.get("status")?.run { if (isJsonPrimitive && asJsonPrimitive.isNumber) asInt else null }
                        val errCode = rootObj.get("error_code")?.run { if (isJsonPrimitive && asJsonPrimitive.isNumber) asInt else null }
                            ?: rootObj.get("errcode")?.run { if (isJsonPrimitive && asJsonPrimitive.isNumber) asInt else null }
                        if (status == 0 && errCode != null && errCode != 0) {
                            android.util.Log.w(tag, "接口返回业务错误: error_code=$errCode, body=${bodyStr.take(120)}")
                            continue
                        }

                        val songArray = findSongArray(rootObj)
                        val totalCount = findTotalCount(rootObj)

                        if (songArray != null && songArray.size() > 0) {
                            val parsedSongs = mutableListOf<SongInfo>()
                            for (item in songArray) {
                                if (item.isJsonObject) {
                                    try {
                                        val track = gson.fromJson(item, PlaylistTrackSong::class.java)
                                        val hash = track.hash ?: ""
                                        if (hash.isNotBlank()) {
                                            val audioId = if (track.mixsongid > 0) track.mixsongid else track.audio_id
                                            parsedSongs.add(
                                                SongInfo(
                                                    title = track.title,
                                                    artist = track.artist,
                                                    filePath = "$hash|$audioId",
                                                    albumArtUri = track.coverUrl,
                                                    duration = track.durationMs
                                                )
                                            )
                                        }
                                    } catch (e: Exception) {
                                        android.util.Log.w(tag, "解析单曲出错: ${e.message}")
                                    }
                                }
                            }

                            if (parsedSongs.isNotEmpty()) {
                                val finalTotal = if (totalCount > 0) totalCount else parsedSongs.size
                                android.util.Log.d(tag, "=== [歌单解析成功] 来源接口: $url, 解析歌曲数: ${parsedSongs.size}, 歌单总数: $finalTotal ===")
                                android.util.Log.d(tag, "==================================================")
                                return@withContext Pair(parsedSongs, finalTotal)
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                android.util.Log.w(tag, "请求 $url 异常: ${e.message}")
            }
        }

        android.util.Log.e(tag, "!!! 所有歌单接口均未返回有效数据，请检查网络或后端接口实现 !!!")
        android.util.Log.d(tag, "==================================================")
        Pair(emptyList(), 0)
    }

    private fun findSongArray(element: com.google.gson.JsonElement): com.google.gson.JsonArray? {
        if (element.isJsonArray) {
            val arr = element.asJsonArray
            if (arr.size() > 0 && arr[0].isJsonObject) {
                val firstObj = arr[0].asJsonObject
                if (firstObj.has("hash") || firstObj.has("Hash") || firstObj.has("filename") ||
                    firstObj.has("songname") || firstObj.has("name") || firstObj.has("title") ||
                    firstObj.has("audio_id") || firstObj.has("audio_name")) {
                    return arr
                }
            }
        } else if (element.isJsonObject) {
            val obj = element.asJsonObject
            // 优先查找常见键名
            for (key in listOf("info", "songs", "list", "songlist", "lists", "data")) {
                if (obj.has(key)) {
                    val found = findSongArray(obj.get(key))
                    if (found != null && found.size() > 0) return found
                }
            }
            // 深度遍历子节点
            for ((_, value) in obj.entrySet()) {
                if (value.isJsonObject || value.isJsonArray) {
                    val found = findSongArray(value)
                    if (found != null && found.size() > 0) return found
                }
            }
        }
        return null
    }

    private fun findTotalCount(element: com.google.gson.JsonElement): Int {
        if (element.isJsonObject) {
            val obj = element.asJsonObject
            for (key in listOf("total", "count", "total_count", "songcount", "totalcount", "song_count")) {
                val v = obj.get(key)
                if (v != null && v.isJsonPrimitive) {
                    try {
                        val c = v.asInt
                        if (c > 0) return c
                    } catch (_: Exception) {}
                }
            }
            for ((_, value) in obj.entrySet()) {
                if (value.isJsonObject) {
                    val c = findTotalCount(value)
                    if (c > 0) return c
                }
            }
        }
        return 0
    }

    private fun createService(): KuGouService {
        val loggingInterceptor = okhttp3.logging.HttpLoggingInterceptor { message ->
            android.util.Log.d("LxMusic_HTTP", message)
        }.apply {
            // 正式包不打全量 BODY 日志：每次请求都要把整个响应体序列化进 logcat，纯开销
            level = if (BuildConfig.DEBUG) {
                okhttp3.logging.HttpLoggingInterceptor.Level.BODY
            } else {
                okhttp3.logging.HttpLoggingInterceptor.Level.NONE
            }
        }

        // 自动保存和回传 Cookie（OkHttp 线程写 / 主线程并读，必须并发安全）
        val cookieStore = java.util.concurrent.ConcurrentHashMap<String, String>()
        // 先并入启动时恢复的持久化会话 Cookie（t1 等），再由本次响应覆盖更新
        cookieStore.putAll(pendingServerCookies)
        // 暴露 cookieStore 以便清除
        this._cookieStore = cookieStore
        val cookieJar = object : okhttp3.CookieJar {
            override fun saveFromResponse(url: okhttp3.HttpUrl, cookies: List<okhttp3.Cookie>) {
                cookies.forEach { cookie ->
                    if (cookie.value.isNotBlank()) {
                        cookieStore[cookie.name] = cookie.value
                    } else if (cookieStore.containsKey(cookie.name)) {
                        // 服务器返回空值时，删除旧值（不要用空值覆盖）
                        cookieStore.remove(cookie.name)
                    }
                }
                // 通知外部持久化（登录下发的 t1/vip_token 等，重启后恢复用）
                onServerCookiesChanged?.invoke(cookieStore.toMap())
            }
            override fun loadForRequest(url: okhttp3.HttpUrl): List<okhttp3.Cookie> {
                // 合并服务器 Cookie 和自定义认证 Cookie
                val allCookies = cookieStore.toMutableMap()
                if (dfid.isNotBlank()) allCookies["dfid"] = dfid

                // 普通请求固定使用「当前登录用户」身份。
                // 取流借号（owner 身份）走独立的 ownerService（Cookie 上下文完全隔离），
                // 不再用全局开关——旧 useOwnerAuth 在并发时会给同时进行的歌单/收藏请求
                // 注入 owner 账号凭据，导致用户列表显示 owner 数据（2026-10-11 修复）。
                if (token.isNotBlank()) allCookies["token"] = token
                if (userid.isNotBlank()) allCookies["userid"] = userid

                // 过滤掉空值 cookie
                val result = allCookies.filter { it.value.isNotBlank() }.map { (name, value) ->
                    okhttp3.Cookie.Builder()
                        .domain(url.host)
                        .path("/")
                        .name(name)
                        .value(value)
                        .build()
                }
                return result
            }
        }

        // 响应体日志拦截器
        val bodyLogInterceptor = okhttp3.Interceptor { chain ->
            val response = chain.proceed(chain.request())
            val url = response.request.url.toString()
            if (url.contains("song/url")) {
                val body = response.peekBody(4096).string()
                android.util.Log.d("LxMusic", "song/url response body: $body")
            }
            response
        }

        val client = okhttp3.OkHttpClient.Builder()
            .cookieJar(cookieJar)
            .addInterceptor(bffInterceptor())
            .addInterceptor(bodyLogInterceptor)
            .addInterceptor(loggingInterceptor)
            // OkHttp 默认 maxRequestsPerHost=5：首页 12 个并行请求会被挤成 3 波串行等待，
            // 放开后真正全并行，整体耗时 = 最慢的单个请求
            .dispatcher(okhttp3.Dispatcher().apply { maxRequestsPerHost = 16 })
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(KuGouService::class.java)
    }

    /**
     * 构建「借号取流」专用的服务：独立 OkHttpClient，Cookie 上下文与普通 [service] 完全隔离。
     *
     * 身份规则（每次请求动态读取，激活凭据变化立即生效）：
     * - 已激活（ownerToken 非空）→ 以 owner 账号（VIP 借号）身份请求；
     * - 未激活 → 回退当前登录用户身份（与旧行为一致）。
     *
     * 注意不能用 cookieJar：OkHttp 的 BridgeInterceptor 会以「覆盖」语义写入 cookieJar 的
     * Cookie 头，拦截器里预设的 Cookie 会被冲掉；因此这里不挂 cookieJar，直接用应用拦截器
     * 设置 Cookie 头（应用拦截器最先执行、且无 cookieJar 时不会被覆盖）。
     */
    private fun createOwnerService(): KuGouService {
        val ownerCookieInterceptor = okhttp3.Interceptor { chain ->
            val useOwner = ownerToken.isNotBlank()
            val useToken = if (useOwner) ownerToken else token
            val useUserid = if (useOwner) ownerUserid else userid
            val cookies = mutableListOf<String>()
            if (dfid.isNotBlank()) cookies.add("dfid=$dfid")
            if (useToken.isNotBlank()) cookies.add("token=$useToken")
            if (useUserid.isNotBlank()) cookies.add("userid=$useUserid")
            val req = chain.request().newBuilder()
                .header("Cookie", cookies.joinToString("; "))
                .build()
            chain.proceed(req)
        }
        val bodyLogInterceptor = okhttp3.Interceptor { chain ->
            val response = chain.proceed(chain.request())
            if (response.request.url.toString().contains("song/url")) {
                android.util.Log.d("LxMusic", "song/url(owner) response body: ${response.peekBody(4096).string()}")
            }
            response
        }
        val client = okhttp3.OkHttpClient.Builder()
            .addInterceptor(bffInterceptor())
            .addInterceptor(ownerCookieInterceptor)
            .addInterceptor(bodyLogInterceptor)
            .dispatcher(okhttp3.Dispatcher().apply { maxRequestsPerHost = 16 })
            .build()
        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(KuGouService::class.java)
    }
}
