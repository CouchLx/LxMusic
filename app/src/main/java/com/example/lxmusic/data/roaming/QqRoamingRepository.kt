package com.example.lxmusic.data.roaming

import android.content.Context
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.data.qq.QqDirectClient
import com.example.lxmusic.model.SongInfo
import com.google.gson.Gson

/**
 * QQ 音乐私人漫游：App 内直连官方协议（user/radio-scenes + user/personal-fm）。
 * 需要 QQ 音乐登录；目录从接口动态获取并缓存到 prefs，失败时回落到缓存/内置占位。
 */
class QqRoamingRepository(private val context: Context) : RoamingRepository {
    private var lastPoolKey = ""
    private var nextPage = 1

    override fun isRoamingPath(path: String): Boolean = path.startsWith("tx://")

    override suspend fun loadCatalog(): RoamingCatalog? {
        val cred = QqAuth.current ?: return null
        val scenes = QqDirectClient.radioScenes(cred)
        if (scenes.isEmpty()) return null
        val modes = scenes.filter { it.isMode }
        val sceneList = scenes.filter { !it.isMode }
        val catalog = RoamingCatalog(
            modes = modes.map { s ->
                RoamingChoice(
                    code = s.id,
                    title = s.name,
                    subtitle = "QQ 音乐为你推荐",
                    scene = false,
                    poolId = s.poolId,
                    iconUrl = s.pic
                )
            },
            scenes = sceneList.map { s ->
                RoamingChoice(
                    code = s.id,
                    title = s.name,
                    subtitle = "",
                    scene = true,
                    poolId = s.poolId,
                    iconUrl = s.pic
                )
            }
        )
        if (catalog.modes.isEmpty() && catalog.scenes.isEmpty()) return null
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CATALOG, Gson().toJson(catalog))
                .apply()
        }
        return catalog
    }

    override suspend fun fetch(choice: RoamingChoice, seenPaths: Set<String>): List<SongInfo> {
        val cred = QqAuth.current ?: throw IllegalStateException("请先登录 QQ 音乐")
        val poolId = choice.poolId.ifBlank { choice.code }
        val poolKey = "${choice.key}|$poolId"
        if (poolKey != lastPoolKey) {
            lastPoolKey = poolKey
            nextPage = 1
        }
        val collected = LinkedHashMap<String, SongInfo>()
        var attempts = 0
        // 一页被已播去重后为空时，继续翻下一页，最多尝试 3 页
        while (collected.isEmpty() && nextPage <= 100 && attempts < 3) {
            val page = nextPage
            nextPage++
            val batch = QqDirectClient.personalFm(
                cred = cred,
                poolId = poolId,
                sceneId = choice.code,
                page = page
            )
            if (batch.isEmpty()) break
            batch.forEach { song ->
                if (song.filePath !in seenPaths) collected.getOrPut(song.filePath) { song }
            }
            attempts++
        }
        return collected.values.toList()
    }

    companion object {
        private const val PREFS = "qq_roaming"
        private const val KEY_CATALOG = "catalog_json"

        fun cachedCatalog(context: Context): RoamingCatalog? {
            val json = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY_CATALOG, null)
                ?: return null
            return runCatching { Gson().fromJson(json, RoamingCatalog::class.java) }
                .getOrNull()
                ?.takeIf { it.modes.isNotEmpty() || it.scenes.isNotEmpty() }
        }

        /** 动态目录还没拉回来时的占位（普通用户肉眼只会看到一瞬间）。 */
        val placeholder: RoamingCatalog = RoamingCatalog(
            modes = listOf(
                RoamingChoice("17", "默认模式", "登录 QQ 音乐后加载场景", scene = false, poolId = "")
            ),
            scenes = emptyList()
        )
    }
}
