package com.example.lxmusic.data.roaming

import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.toSongInfo

/** 各平台私人漫游的数据源：控制器只认这个接口，平台差异都收在实现里。 */
interface RoamingRepository {
    fun isRoamingPath(path: String): Boolean
    suspend fun fetch(choice: RoamingChoice, seenPaths: Set<String>): List<SongInfo>

    /** 动态目录（可选）：返回 null 表示使用控制器构造时传入的内置目录。 */
    suspend fun loadCatalog(): RoamingCatalog? = null
}

/** 网易云：走自己的服务器（/personal/fm/mode）。 */
class NeteaseRoamingRepository : RoamingRepository {
    override fun isRoamingPath(path: String): Boolean = NeteaseApi.isNeteasePath(path)

    override suspend fun fetch(choice: RoamingChoice, seenPaths: Set<String>): List<SongInfo> {
        // timestamp 必须每次不同：NCM 服务端按完整 URL 缓存 2 分钟，固定 0 会反复返回同一批
        // （表现为点了新漫游还是上一批歌，去重后甚至拉空）
        val resp = NeteaseApi.service.personalFmMode(
            mode = choice.mode,
            subMode = choice.subMode.ifBlank { null },
            timestamp = System.currentTimeMillis()
        )
        if (resp.code != 200) throw IllegalStateException("接口返回 ${resp.code}")
        // 网易云部分接口没有封面时 coverUrl 返回 ""（非 null），统一归一成 null，
        // 避免 UI 把它当 Uri.EMPTY，或回退去加载 "netease://id" 文件
        return resp.songs().map { song ->
            song.toSongInfo().let { info ->
                if (info.albumArtUri.isNullOrBlank()) info.copy(albumArtUri = null) else info
            }
        }
    }
}
