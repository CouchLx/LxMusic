package com.example.lxmusic.data.roaming

import com.example.lxmusic.KuGouApi
import com.example.lxmusic.model.SongInfo
import retrofit2.HttpException

/**
 * 酷狗私人漫游：走自己的服务器（BFF → KuGouMusicApi 的 personal/fm 模块）。
 *
 * 接口语义（实测匿名态）：
 *  · 首次进入默认池用 login；直接指定非默认池/换池用 change_song_pool；
 *  · 同池继续拉新歌用 play（上游不接受 action=next，会返回 error_code 200103 / HTTP 502）；
 *  · 回传已播过的 hash（hash_like_list）去重，并保留服务端下发的 mark_list。
 */
class KuGouRoamingRepository : RoamingRepository {
    private var initialized = false
    private var lastPoolId = -1
    private var markList: String = ""

    override fun isRoamingPath(path: String): Boolean {
        if (path.isBlank() || path.startsWith("/") || path.contains("://")) return false
        val parts = path.split("|")
        return parts.size == 2 && HASH.matches(parts[0])
    }

    override suspend fun fetch(choice: RoamingChoice, seenPaths: Set<String>): List<SongInfo> {
        val poolId = choice.poolId.ifBlank { choice.code }.toIntOrNull() ?: 0
        val action = when {
            // 进程重启/首次拉取：默认池走 login；场景池直接 change_song_pool，
            // 因为上游 login 会忽略 song_pool_id（否则重启后场景漫游会漂回默认池）
            !initialized -> if (poolId != 0) "change_song_pool" else "login"
            poolId != lastPoolId -> "change_song_pool"
            else -> "play"
        }
        val excludedHashes = seenPaths
            .mapNotNull { it.substringBefore('|').takeIf { h -> HASH.matches(h) } }
            .distinct()
            .takeLast(30)
        val lastHash = seenPaths.lastOrNull()?.substringBefore('|')?.takeIf { HASH.matches(it) }
        val resp = try {
            KuGouApi.service.getPersonalFm(
                hash = lastHash.takeIf { action == "play" },
                songPoolId = poolId,
                action = action,
                markList = markList.ifBlank { null },
                hashLikeList = excludedHashes.joinToString("-").ifBlank { null },
                playlistVer = 2,
                platform = "android"
            )
        } catch (e: HttpException) {
            // 上游出错时 HTTP 状态可能是 502，响应体里带 error_code / errmsg，解析出来给用户看
            val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull().orEmpty()
            val code = Regex("\"error_code\"\\s*:\\s*(\\d+)").find(body)?.groupValues?.getOrNull(1)
            val msg = Regex("\"errmsg\"\\s*:\\s*\"([^\"]*)\"").find(body)?.groupValues?.getOrNull(1)
            val detail = listOfNotNull(
                code?.let { "error_code=$it" },
                msg?.takeIf { it.isNotBlank() }
            ).joinToString("，")
            throw IllegalStateException(
                "酷狗漫游接口返回 HTTP ${e.code()}" + if (detail.isNotBlank()) "（$detail）" else ""
            )
        }
        val data = resp.data
        if (resp.status != 1 || data == null) {
            throw IllegalStateException(
                resp.errmsg?.takeIf { it.isNotBlank() }
                    ?: "酷狗漫游接口返回异常（status=${resp.status}, error_code=${resp.errorCode}）"
            )
        }
        // 换池 / 重新登录后旧的 mark_list 已失效，先清掉再按本次响应更新
        if (action != "play") markList = ""
        initialized = true
        lastPoolId = poolId
        data.markList?.takeIf { it.isNotBlank() }?.let { markList = it }
        return data.list.orEmpty().mapNotNull { it.toSongInfo() }
    }

    companion object {
        private val HASH = Regex("[0-9A-Fa-f]{32}")

        /** 酷狗客户端内置默认目录（动态目录接口 pfm_scene_list_new 暂未接入后端）。 */
        val catalog = RoamingCatalog(
            modes = listOf(
                RoamingChoice("0", "默认模式", "已为你开启默认模式", poolId = "0"),
                RoamingChoice("1000002", "尝鲜模式", "已为你开启尝鲜模式", poolId = "1000002"),
                RoamingChoice("1000001", "熟悉模式", "已为你开启熟悉模式", poolId = "1000001")
            ),
            // 与酷狗客户端 pfm_scene_list_new 返回的 item_list 一致（共 10 个场景）
            scenes = listOf(
                "88104" to "热歌",
                "87495" to "粤语",
                "112816" to "通勤必听",
                "87963" to "驾车",
                "112815" to "动感运动",
                "112806" to "助眠",
                "87641" to "DJ舞曲",
                "112817" to "慵懒放松",
                "98934" to "深夜EMO",
                "1001000" to "AI音乐"
            ).map { (code, title) ->
                RoamingChoice(code, title, subtitle = "已为你开启$title", scene = true, poolId = code)
            }
        )
    }
}
