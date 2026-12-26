package com.example.lxmusic.ui.pages
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.graphics.graphicsLayer
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Cloud
import com.example.lxmusic.ui.design.LxAlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_KUGOU
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_NETEASE
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_QQ
import com.example.lxmusic.ui.components.AccountPlatforms
import com.example.lxmusic.ui.components.AccountPlatformSwitcher
import com.example.lxmusic.ui.components.TriggerSize
import com.example.lxmusic.ui.components.IOLoadingIndicator
import com.example.lxmusic.ui.components.isDarkTheme
import com.example.lxmusic.ui.components.platformAccent
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.R
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.ui.components.PlaylistCard
import com.example.lxmusic.UserPlaylistEntity
import com.example.lxmusic.UserPlaylistItem
import com.example.lxmusic.data.lxmc.LxmcParser
import com.example.lxmusic.data.lxmc.LxmcPlaylist
import com.example.lxmusic.data.lxmc.LxmcPlaylistImporter
import com.example.lxmusic.data.plugin.PluginSourceProvider
import com.example.lxmusic.data.search.platformDisplayName
import com.example.lxmusic.ui.components.PlaylistCard
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import com.example.lxmusic.ui.theme.LxCardTone
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing
import com.example.lxmusic.ui.design.LxChrome

/** 网易云品牌红（账号卡未登录占位与 VIP 标识；不参与主题配色） */
private val NeteaseBrand = Color(0xFFE60026)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MinePage(
    loginVersion: Int = 0,
    neteaseVersion: Int = 0,
    qqVersion: Int = 0,
    // 账号卡当前平台（kugou / netease），状态提升到 MainActivity
    accountTab: String = "kugou",
    // 平台切换：账号卡右上角胶囊触发（只列出已登录的平台）
    onAccountPlatformChange: (String) -> Unit = {},
    onLocalClick: () -> Unit,
    onListeningRankClick: () -> Unit = {},
    onAvatarClick: () -> Unit,
    onNeteaseLoginClick: () -> Unit = {},
    onQqLoginClick: () -> Unit = {},
    onOpenAccountManagement: () -> Unit = {},
    onNeteaseAuthChanged: () -> Unit = {},
    onQqAuthChanged: () -> Unit = {},
    // 网易云歌单点击：id / 名称 / 封面 / 曲目数 / 创建者
    onNeteasePlaylistClick: (Long, String, String, Int, String) -> Unit = { _, _, _, _, _ -> },
    // QQ 音乐歌单点击：歌单 id / 名称 / 封面 / 曲目数（id="liked" 表示我喜欢）
    onQqPlaylistClick: (String, String, String, Int) -> Unit = { _, _, _, _ -> },
    onPlaylistDetailClick: (UserPlaylistItem) -> Unit = {},
    onCollectionDetailClick: (String, Long) -> Unit = { _, _ -> },
    onManagePlaylists: () -> Unit = {},
    onManagePlatformPlaylists: (String) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    initialScrollOffset: Int = 0,
    // 顶栏悬浮时预留的顶部内容内边距（首屏内容从胶囊下方开始，向上滚动时从顶栏下方穿过）
    topContentPadding: Dp = 0.dp
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val authPrefs = remember { context.getSharedPreferences("auth", Context.MODE_PRIVATE) }
    val isLoggedIn = remember(loginVersion) { authPrefs.getString("token", null) != null }
    val nickname = remember(loginVersion) { authPrefs.getString("nickname", "用户名") ?: "用户名" }
    val avatarUrl = remember(loginVersion) { authPrefs.getString("pic", null)?.replace("http://", "https://") }
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    android.util.Log.d("LxMusic", "MinePage: isLoggedIn=$isLoggedIn, avatarUrl=$avatarUrl")

    val gson = remember { Gson() }
    val appSettingsRepo = remember { com.example.lxmusic.data.SettingsRepository.get(context) }
    val mineCompactCard = appSettingsRepo.minePageStyle == "compact"

    val minePrefs = remember { context.getSharedPreferences("mine_state", Context.MODE_PRIVATE) }
    // 账号卡：平台由切换器决定（状态在 MainActivity），这里只读各平台登录态
    val neteaseAccount = remember(neteaseVersion) { NeteaseAuth.load(context) }
    var showNeteaseAccountDialog by remember { mutableStateOf(false) }
    // QQ 音乐账号（独立登录态）
    val qqCredential = remember(qqVersion) { com.example.lxmusic.data.qq.QqAuth.load(context) }
    val qqProfile = remember(qqVersion) { com.example.lxmusic.data.qq.QqAuth.profile }
    var showQqAccountDialog by remember { mutableStateOf(false) }
    // 官方收藏模式：歌单区把“喜欢镜像”歌单（本地先写）持久置顶显示
    val mineSettingsPrefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val kugouFavOn = mineSettingsPrefs.getBoolean("favorite_to_kugou", true)
    // 酷狗官方喜欢镜像（缓存秒亮 + 后台校准），用于歌单数量即时更新
    val kugouLikedHashes by com.example.lxmusic.data.kugou.KuGouLibrary.likedHashes.collectAsState()
    // 监听酷狗歌单增删版本，保证数量在本地乐观 +1/-1 后即时重组刷新
    val kugouPlaylistOpsVersion by KuGouApi.playlistOpsVersion.collectAsState()
    val kugouAuthUid = remember { authPrefs.getLong("userid", 0L) }
    LaunchedEffect(kugouFavOn, kugouAuthUid) {
        if (kugouFavOn && kugouAuthUid > 0L) {
            com.example.lxmusic.data.kugou.KuGouLibrary.prime(context, kugouAuthUid)
            com.example.lxmusic.data.kugou.KuGouLibrary.ensureLoaded(context, kugouAuthUid)
        }
    }
    // 歌单首屏直接从缓存同步初始化（带账号标识 + 本地顺序），保证首帧就有完整高度，
    // 避免 LazyListState 在“空内容”时恢复偏移被夹回顶部
    fun loadCachedPlaylists(): List<UserPlaylistItem> {
        val uid = authPrefs.getLong("userid", 0)
        val cached = minePrefs.getString("playlists_json", null)
        if (!cached.isNullOrBlank() && minePrefs.getLong("playlists_json_uid", 0L) == uid) {
            try {
                val type = TypeToken.getParameterized(List::class.java, UserPlaylistItem::class.java).type
                val list: List<UserPlaylistItem> = gson.fromJson(cached, type)
                return KuGouApi.applyLocalPlaylistOrder(list, minePrefs.getString("playlists_order_$uid", null))
            } catch (_: Exception) {}
        }
        return emptyList()
    }
    var playlists by remember { mutableStateOf(loadCachedPlaylists()) }
    // 本地「喜欢镜像」歌单的 listid（用于卡片显示"已收藏"标签）
    var likedMirrorIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var playlistLoading by remember { mutableStateOf(false) }
    var playlistError by remember { mutableStateOf<String?>(null) }
    var playlistExpanded by remember { mutableStateOf(minePrefs.getBoolean("playlist_expanded", false)) }

    // ===== 网易云歌单（跟随顶栏平台切换，和账号卡同一套原理）=====
    fun loadCachedNeteasePlaylists(): List<UserPlaylistItem> {
        val uid = neteaseAccount.uid
        if (!neteaseAccount.loggedIn || uid == 0L) return emptyList()
        val cached = minePrefs.getString("netease_playlists_json", null)
        if (!cached.isNullOrBlank() && minePrefs.getLong("netease_playlists_json_uid", 0L) == uid) {
            try {
                val type = TypeToken.getParameterized(List::class.java, UserPlaylistItem::class.java).type
                return gson.fromJson(cached, type)
            } catch (_: Exception) {}
        }
        return emptyList()
    }
    var neteasePlaylists by remember(neteaseVersion) { mutableStateOf(loadCachedNeteasePlaylists()) }
    var neteasePlaylistLoading by remember { mutableStateOf(false) }
    var neteasePlaylistError by remember { mutableStateOf<String?>(null) }
    // 歌单创建者（详情页头部展示；不落盘，冷启动后首次刷新即补上）
    var neteasePlaylistCreators by remember(neteaseVersion) { mutableStateOf<Map<Long, String>>(emptyMap()) }

    fun loadNeteasePlaylists() {
        val uid = neteaseAccount.uid
        if (!neteaseAccount.loggedIn || uid == 0L || neteasePlaylistLoading) return
        neteasePlaylistLoading = true
        neteasePlaylistError = null
        scope.launch(Dispatchers.IO) {
            try {
                val resp = NeteaseApi.service.userPlaylists(
                    uid = uid,
                    limit = 100,
                    offset = 0,
                    timestamp = System.currentTimeMillis()
                )
                if (resp.code == 200) {
                    val items = resp.playlist.orEmpty()
                    // 用官方数量初始化歌单计数基线，本地加歌 +1 才正确
                    items.forEach {
                        com.example.lxmusic.data.netease.NeteaseLibrary.recordPlaylistRealCount(it.id, it.trackCount)
                    }
                    val mapped = items.map { pl ->
                        UserPlaylistItem(
                            listid = pl.id,
                            listname = pl.name ?: "未命名歌单",
                            pic = pl.coverImgUrl,
                            songcount = pl.trackCount
                        )
                    }
                    neteasePlaylistCreators = items.associate { it.id to (it.creator?.nickname ?: "") }
                    // 管理页删除后本地黑名单隐藏（服务端同步前不回弹）；并套用管理页保存的排序
                    val ntOrderKey = "netease_playlists_order_$uid"
                    val ntDeletedKey = "deleted_netease_playlists_$uid"
                    val ntBlacklist = minePrefs.getString(ntDeletedKey, null)
                        ?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet() ?: emptySet()
                    if (ntBlacklist.isNotEmpty()) {
                        val remaining = ntBlacklist.filter { id -> items.none { it.id == id } }.toSet()
                        if (remaining.size != ntBlacklist.size) {
                            minePrefs.edit().putString(ntDeletedKey, remaining.joinToString(",")).apply()
                        }
                    }
                    val ntOrderRaw = minePrefs.getString(ntOrderKey, null)
                    val ntVisible = mapped.filter { it.listid !in ntBlacklist }
                    val ntOrdered = com.example.lxmusic.KuGouApi.stabilizePlaylistOrder(ntVisible, ntOrderRaw).first
                    neteasePlaylists = ntOrdered
                    minePrefs.edit()
                        .putString("netease_playlists_json", gson.toJson(ntOrdered))
                        .putLong("netease_playlists_json_uid", uid)
                        .apply()
                } else {
                    neteasePlaylistError = "获取歌单失败（${resp.code}）"
                }
            } catch (e: Exception) {
                neteasePlaylistError = e.message ?: "网络错误"
            } finally {
                neteasePlaylistLoading = false
            }
        }
    }

    // 切到网易云平台（或刚登录）时刷新一次；酷狗平台不触发
    LaunchedEffect(accountTab, neteaseAccount.loggedIn, neteaseAccount.uid) {
        if (accountTab == "netease" && neteaseAccount.loggedIn) {
            loadNeteasePlaylists()
        }
    }

    // ===== QQ 音乐歌单 =====
    var qqPlaylists by remember(qqVersion) {
        mutableStateOf<List<com.example.lxmusic.data.qq.QqDirectClient.QqPlaylistItem>>(emptyList())
    }
    var qqPlaylistLoading by remember { mutableStateOf(false) }
    var qqPlaylistError by remember { mutableStateOf<String?>(null) }
    var qqLikedCount by remember(qqVersion) { mutableStateOf(0) }
    val qqLikedMids by com.example.lxmusic.data.qq.QqLibrary.likedMids.collectAsState()
    val qqOpsVersion by com.example.lxmusic.data.qq.QqLibrary.opsVersion.collectAsState()
    val neteaseLikedIds by com.example.lxmusic.data.netease.NeteaseLibrary.likedIds.collectAsState()
    val neteaseOpsVersion by com.example.lxmusic.data.netease.NeteaseLibrary.opsVersion.collectAsState()

    fun loadQqPlaylists() {
        val cred = qqCredential?.takeIf { it.valid } ?: return
        if (qqPlaylistLoading) return
        qqPlaylistLoading = true
        qqPlaylistError = null
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    runCatching { com.example.lxmusic.data.qq.QqLibrary.ensureLoaded(context) }
                    val list = com.example.lxmusic.data.qq.QqDirectClient.userPlaylists(cred)
                    list.forEach {
                        com.example.lxmusic.data.qq.QqLibrary.recordPlaylistRealCount(it.id, it.songCount)
                    }
                    val likedTotal = com.example.lxmusic.data.qq.QqLibrary.likedMids.value.size.takeIf { it > 0 }
                        ?: runCatching {
                            com.example.lxmusic.data.qq.QqDirectClient.likedSongs(cred, 0, 1).total
                        }.getOrNull() ?: 0
                    list to likedTotal
                }
                // 管理页删除后本地黑名单隐藏；并套用管理页保存的排序
                val qqUid = com.example.lxmusic.data.qq.QqLibrary.currentUid(context)
                val qqOrderKey = "qq_playlists_order_$qqUid"
                val qqDeletedKey = "deleted_qq_playlists_$qqUid"
                fun qqListId(pl: com.example.lxmusic.data.qq.QqDirectClient.QqPlaylistItem): Long =
                    pl.id.toLongOrNull() ?: ((pl.id.hashCode().toLong() and 0x7FFFFFFFL) or (1L shl 40))
                val qqRawList = result.first
                val qqBlacklist = minePrefs.getString(qqDeletedKey, null)
                    ?.split(",")?.mapNotNull { it.trim().toLongOrNull() }?.toSet() ?: emptySet()
                if (qqBlacklist.isNotEmpty()) {
                    val remaining = qqBlacklist.filter { id -> qqRawList.none { qqListId(it) == id } }.toSet()
                    if (remaining.size != qqBlacklist.size) {
                        minePrefs.edit().putString(qqDeletedKey, remaining.joinToString(",")).apply()
                    }
                }
                val qqVisible = qqRawList.filter { qqListId(it) !in qqBlacklist }
                val qqOrderIds = minePrefs.getString(qqOrderKey, null)
                    ?.split(",")?.mapNotNull { it.trim().toLongOrNull() }.orEmpty()
                val qqOrdered = if (qqOrderIds.isEmpty()) qqVisible else {
                    val byId = qqVisible.associateBy { qqListId(it) }
                    val head = qqOrderIds.mapNotNull { byId[it] }
                    val known = head.map { qqListId(it) }.toSet()
                    head + qqVisible.filter { qqListId(it) !in known }
                }
                qqPlaylists = qqOrdered
                qqLikedCount = result.second
            } catch (e: Exception) {
                qqPlaylistError = e.message ?: "获取歌单失败"
            } finally {
                qqPlaylistLoading = false
            }
        }
    }

    LaunchedEffect(accountTab, qqCredential?.valid, qqVersion) {
        if (accountTab == ACCOUNT_PLATFORM_QQ && qqCredential?.valid == true) {
            loadQqPlaylists()
        }
    }

    // 收藏功能状态
    var collectionExpanded by remember { mutableStateOf(minePrefs.getBoolean("collection_expanded", false)) }
    var userPlaylists by remember { mutableStateOf<List<UserPlaylistEntity>>(emptyList()) }
    var userPlaylistSongCounts by remember { mutableStateOf<Map<Long, Int>>(emptyMap()) }
    var userPlaylistCovers by remember { mutableStateOf<Map<Long, String>>(emptyMap()) }
    var firstCollectedCover by remember { mutableStateOf<String?>(null) }
    var collectedSongCount by remember { mutableIntStateOf(0) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newPlaylistName by remember { mutableStateOf("") }

    // 落雪音乐歌单（.lxmc）导入状态
    var lxmcPreview by remember { mutableStateOf<List<LxmcPlaylist>?>(null) }
    var lxmcNameInput by remember { mutableStateOf("") }
    var lxmcParsing by remember { mutableStateOf(false) }
    var lxmcImporting by remember { mutableStateOf(false) }
    var collectionRefreshTick by remember { mutableIntStateOf(0) }

    fun lxmcToast(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()

    val lxmcLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            lxmcParsing = true
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)?.use { LxmcParser.parse(it) }
                }.getOrNull()
            }
            lxmcParsing = false
            when {
                parsed == null -> lxmcToast("导入失败：不是有效的落雪歌单文件（.lxmc）")
                parsed.isEmpty() -> lxmcToast("导入失败：文件里没有可导入的歌曲")
                else -> {
                    lxmcPreview = parsed
                    lxmcNameInput = parsed.first().name.ifBlank { "导入歌单" }
                }
            }
        }
    }

    fun applyLxmcImport(playlists: List<LxmcPlaylist>, nameInput: String) {
        lxmcPreview = null
        scope.launch {
            lxmcImporting = true
            val result = runCatching {
                val dao = withContext(Dispatchers.IO) { MusicDatabase.getDatabase(context).collectionDao() }
                withContext(Dispatchers.IO) {
                    playlists.map { pl ->
                        val name = if (playlists.size == 1) {
                            nameInput.trim().ifBlank { pl.name.trim().ifBlank { "导入歌单" } }
                        } else {
                            pl.name.trim().ifBlank { "导入歌单" }
                        }
                        LxmcPlaylistImporter.importIntoLocal(context, dao, pl, name)
                    }
                }
            }
            lxmcImporting = false
            result
                .onSuccess { summaries ->
                    lxmcToast(summaries.joinToString("；") { it.summary })
                    collectionExpanded = true
                    minePrefs.edit().putBoolean("collection_expanded", true).apply()
                    collectionRefreshTick++
                }
                .onFailure { e -> lxmcToast("导入失败：${e.message ?: "未知错误"}") }
        }
    }

    // 本地自建歌单排序
    fun applyLocalUserPlaylistsOrder(list: List<UserPlaylistEntity>): List<UserPlaylistEntity> {
        val orderStr = minePrefs.getString("local_playlists_order", null)
        if (orderStr.isNullOrBlank() || list.size <= 1) return list
        val idList = orderStr.split(",").mapNotNull { it.trim().toLongOrNull() }
        val orderMap = idList.withIndex().associate { it.value to it.index }
        return list.sortedWith(compareBy({ orderMap[it.id] ?: Int.MAX_VALUE }, { it.id }))
    }

    // 本账号的歌单本地显示顺序（仅本地，酷狗服务端顺序不变）
    fun applyLocalOrder(list: List<UserPlaylistItem>): List<UserPlaylistItem> {
        val uid = authPrefs.getLong("userid", 0)
        return KuGouApi.applyLocalPlaylistOrder(list, minePrefs.getString("playlists_order_$uid", null))
    }

    fun saveLocalOrder(ordered: List<UserPlaylistItem>) {
        val uid = authPrefs.getLong("userid", 0)
        minePrefs.edit().putString("playlists_order_$uid", KuGouApi.encodePlaylistOrder(ordered)).apply()
    }

    // 我的页滚动：LazyListState 由外层（AppScaffold）提升创建并传入，切 tab 复用同一对象；
    // 首屏渲染稳定后（已有缓存歌单、高度完整）再滚回保存位置，并后台刷新数据（列表保持不塌陷）
    val scrollState = listState
    var contentReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentReady = true }

    // 加载本地收藏数据
    LaunchedEffect(collectionExpanded, collectionRefreshTick) {
        if (collectionExpanded) {
            scope.launch(Dispatchers.IO) {
                collectedSongCount = collectionDao.getCollectedSongCount()
                val collected = collectionDao.getAllCollectedSongs()
                val cCover = collected.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
                val raw = collectionDao.getAllUserPlaylists()
                val ordered = applyLocalUserPlaylistsOrder(raw)
                val counts = mutableMapOf<Long, Int>()
                val covers = mutableMapOf<Long, String>()
                raw.forEach { pl ->
                    val songs = collectionDao.getPlaylistSongs(pl.id)
                    counts[pl.id] = songs.size
                    val cover = pl.coverUrl ?: songs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
                    if (!cover.isNullOrBlank()) {
                        covers[pl.id] = cover
                    }
                }
                withContext(Dispatchers.Main) {
                    userPlaylists = ordered
                    userPlaylistSongCounts = counts
                    userPlaylistCovers = covers
                    firstCollectedCover = cCover
                }
            }
        }
    }

    fun loadPlaylists() {
        val token = authPrefs.getString("token", "") ?: ""
        val userid = authPrefs.getLong("userid", 0)
        if (token.isBlank() || userid == 0L) return
        playlistLoading = true
        playlistError = null
        scope.launch(Dispatchers.IO) {
            try {
                val resp = KuGouApi.service.getUserPlaylist(token, userid)
                if (resp.status == 1 && resp.data?.list != null) {
                    if (kugouFavOn) {
                        // 官方模式：删除黑名单过滤（已删的不回弹）→ 稳定顺序（新歌单首次出现即固化，刷新不跳）→ 分组（我喜欢置顶/自建/收藏/镜像）
                        val orderRaw = minePrefs.getString("playlists_order_$userid", null)
                        val blacklist = KuGouApi.readDeletedPlaylistIds(minePrefs, userid)
                        val raw = resp.data.list
                        // 用官方数量初始化歌单计数基线（本地加歌后 +1 才正确）
                        raw.forEach { KuGouApi.recordPlaylistRealCount(it.listid, it.songcount) }
                        val available = raw.filter { it.listid !in blacklist }
                        // 只有服务器确认不再返回该歌单（官方已真正删除）才释放黑名单；还返回说明官方没删掉 → 黑名单保留、本地一直隐藏
                        blacklist.forEach { id ->
                            if (raw.none { it.listid == id }) KuGouApi.removeDeletedPlaylistId(minePrefs, userid, id)
                        }
                        // 官方模式：不再合并本地「喜欢镜像」歌单（旧假数据），只显示官方歌单
                        val mirror = emptyList<com.example.lxmusic.UserPlaylistItem>()
                        val (stable, newOrder) = KuGouApi.stabilizePlaylistOrder(available, orderRaw)
                        if (newOrder != orderRaw) minePrefs.edit().putString("playlists_order_$userid", newOrder).apply()
                        val (grouped, mirrorIds) = KuGouApi.groupPlaylists(stable, mirror, userid, "我喜欢")
                        likedMirrorIds = mirrorIds
                        // 喜欢的歌单数量用官方喜欢镜像（含刚写入的乐观结果），避免读端缓存滞后
                        val likedCount = com.example.lxmusic.data.kugou.KuGouLibrary.likedHashes.value.size
                        playlists = if (likedCount > 0) grouped.map { pl ->
                            if (pl.listname?.contains("喜欢") == true) pl.copy(songcount = likedCount) else pl
                        } else grouped
                    } else {
                        playlists = KuGouApi.mergeLocallyAddedPlaylists(applyLocalOrder(resp.data.list))
                    }
                    minePrefs.edit()
                        .putString("playlists_json", gson.toJson(playlists))
                        .putLong("playlists_json_uid", userid)
                        .apply()
                } else {
                    playlistError = "获取歌单失败"
                }
            } catch (e: Exception) {
                playlistError = "网络错误"
            } finally {
                playlistLoading = false
            }
        }
    }

    // 首屏渲染稳定后（已有缓存歌单、高度完整）再滚回保存位置，并后台刷新数据（列表保持不塌陷）
    LaunchedEffect(contentReady) {
        if (contentReady) {
            if (initialScrollOffset > 0) {
                runCatching { scrollState.scrollToItem(0, initialScrollOffset) }
            }
            if (isLoggedIn && playlists.isNotEmpty()) {
                loadPlaylists()
            }
        }
    }

    // 只在“账号/登录状态 真正变化”时清空重拉；重进同一账号不清空，
    // 避免歌单区内容高度塌陷把 LazyListState 的滚动位置夹回顶部
    val mineUserid = authPrefs.getLong("userid", 0)
    val authKey = "$mineUserid-$isLoggedIn"
    LaunchedEffect(mineUserid, isLoggedIn) {
        if (authKey != minePrefs.getString("last_load_auth", null)) {
            // 真正的账号切换 / 登录状态变化
            minePrefs.edit().putString("last_load_auth", authKey).apply()
            playlists = emptyList()
            playlistError = null
            if (isLoggedIn) {
                loadPlaylists()
            } else {
                minePrefs.edit().remove("playlists_json").remove("playlists_json_uid").apply()
            }
        } else if (isLoggedIn && playlists.isEmpty()) {
            // 同账号重进但没有数据：后台补拉一次
            loadPlaylists()
        }
    }


    val navBarHeight = remember {
        val resId = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        if (resId > 0) context.resources.getDimensionPixelSize(resId) else 0
    }
    val navBarDp = with(LocalDensity.current) { navBarHeight.toDp() }

    // 我的页不再铺整页 wash：和首页/发现页一样直接透出同一个壁纸背景，
    // 避免看起来像蒙了一层半透明膜；卡片内容靠自身文字阴影 / 图标保证可读。
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = scrollState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(top = topContentPadding)
        ) {
        item {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(LxSpacing.l)
                .padding(bottom = 120.dp + navBarDp)
        ) {
        // 账号卡：只展示已登录平台；当前平台未登录时自动切到第一个已登录平台
        val loggedInPlatformIds = buildSet {
            if (isLoggedIn) add(ACCOUNT_PLATFORM_KUGOU)
            if (neteaseAccount.loggedIn) add(ACCOUNT_PLATFORM_NETEASE)
            if (qqCredential?.valid == true) add(ACCOUNT_PLATFORM_QQ)
        }
        val loggedInPlatforms = AccountPlatforms.all.filter { it.id in loggedInPlatformIds }
        val effectivePlatformId = when {
            accountTab in loggedInPlatformIds -> accountTab
            loggedInPlatforms.isNotEmpty() -> loggedInPlatforms.first().id
            else -> accountTab
        }
        LaunchedEffect(accountTab, loggedInPlatformIds) {
            if (loggedInPlatformIds.isNotEmpty() && accountTab !in loggedInPlatformIds) {
                onAccountPlatformChange(loggedInPlatforms.first().id)
            }
        }
        val currentPlatform = AccountPlatforms.byId(effectivePlatformId)
        val darkThemeNow = isDarkTheme()
        val brandAccent = platformAccent(currentPlatform, darkThemeNow)
        val platformLoggedIn = currentPlatform.id in loggedInPlatformIds
        val platformTitle = when {
            !platformLoggedIn -> "点击登录"
            currentPlatform.id == ACCOUNT_PLATFORM_NETEASE -> neteaseAccount.nickname.ifBlank { "网易云用户" }
            currentPlatform.id == ACCOUNT_PLATFORM_QQ -> qqProfile.nickname.ifBlank { "QQ 音乐用户" }
            else -> nickname
        }
        // 已登录时不再显示「已登录 · XX音乐」：当前平台已由右上角平台图标表达，避免重复占一行
        val platformSubtitle = when {
            platformLoggedIn -> ""
            currentPlatform.id == ACCOUNT_PLATFORM_NETEASE -> "登录后同步歌单与每日推荐"
            currentPlatform.id == ACCOUNT_PLATFORM_QQ -> "登录后使用私人漫游、歌单与每日推荐"
            else -> "登录后享受更多功能"
        }
        val platformAvatar = when (currentPlatform.id) {
            ACCOUNT_PLATFORM_NETEASE -> neteaseAccount.avatarUrl.replace("http://", "https://").ifBlank { null }
            ACCOUNT_PLATFORM_QQ -> qqProfile.avatarUrl.replace("http://", "https://").ifBlank { null }
            else -> avatarUrl
        }
        AccountCard(
            compact = mineCompactCard,
            icon = when (currentPlatform.id) {
                ACCOUNT_PLATFORM_NETEASE -> LxIcons.Cloud
                else -> LxIcons.MusicNote
            },
            loggedIn = platformLoggedIn,
            avatarUrl = platformAvatar,
            title = platformTitle,
            subtitle = platformSubtitle,
            containerColor = brandAccent.copy(alpha = if (darkThemeNow) 0.22f else 0.14f),
            iconTint = brandAccent,
            brandColor = brandAccent,
            subtitleAccent = !platformLoggedIn,
            onClick = when {
                !platformLoggedIn -> when (currentPlatform.id) {
                    ACCOUNT_PLATFORM_NETEASE -> onNeteaseLoginClick
                    ACCOUNT_PLATFORM_QQ -> onQqLoginClick
                    else -> onAvatarClick
                }
                currentPlatform.id == ACCOUNT_PLATFORM_NETEASE -> ({ showNeteaseAccountDialog = true })
                currentPlatform.id == ACCOUNT_PLATFORM_QQ -> ({ showQqAccountDialog = true })
                else -> null
            },
            trailing = {
                AccountPlatformSwitcher(
                    platforms = loggedInPlatforms,
                    currentId = currentPlatform.id,
                    onPlatformChange = onAccountPlatformChange,
                    onManageAccounts = onOpenAccountManagement,
                    expandLeft = mineCompactCard,
                    dismissSignal = scrollState.isScrollInProgress,
                )
            },
        )

        if (showNeteaseAccountDialog) {
            LxAlertDialog(
                onDismissRequest = { showNeteaseAccountDialog = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("网易云音乐") },
                text = {
                    Column {
                        Text(
                            text = neteaseAccount.nickname.ifBlank { "网易云用户" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(LxSpacing.s))
                        Text(
                            text = "UID: ${neteaseAccount.uid}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (neteaseAccount.vipType > 0) {
                            Spacer(modifier = Modifier.height(LxSpacing.xs))
                            Text(
                                text = "黑胶 VIP",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeteaseBrand
                            )
                        }
                    }
                },
                confirmButton = {
                    LxTextButton(onClick = {
                        showNeteaseAccountDialog = false
                        scope.launch {
                            try {
                                // 尽力让服务端会话失效；本地清理放 finally，断网也能退出
                                withTimeoutOrNull(4000) {
                                    withContext(Dispatchers.IO) {
                                        runCatching { NeteaseApi.service.logout(System.currentTimeMillis()) }
                                    }
                                }
                            } finally {
                                NeteaseAuth.clear(context)
                                // 顺带清掉该账号的歌单缓存，避免换号后串数据
                                minePrefs.edit()
                                    .remove("netease_playlists_json")
                                    .remove("netease_playlists_json_uid")
                                    .apply()
                                onNeteaseAuthChanged()
                            }
                        }
                    }) {
                        Text("退出登录", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    LxTextButton(onClick = { showNeteaseAccountDialog = false }) { Text("取消") }
                }
            )
        }

        if (showQqAccountDialog) {
            LxAlertDialog(
                onDismissRequest = { showQqAccountDialog = false },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("QQ 音乐") },
                text = {
                    Column {
                        Text(
                            text = qqProfile.nickname.ifBlank { "QQ 音乐用户" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(LxSpacing.s))
                        Text(
                            text = "UIN: ${qqCredential?.uin.orEmpty().ifBlank { "—" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    LxTextButton(onClick = {
                        showQqAccountDialog = false
                        com.example.lxmusic.data.qq.QqAuth.clear(context)
                        onQqAuthChanged()
                    }) {
                        Text("退出登录", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    LxTextButton(onClick = { showQqAccountDialog = false }) { Text("取消") }
                }
            )
        }

        Spacer(modifier = Modifier.height(LxSpacing.l))

        // 功能按钮
        // 正方形（长宽一样）+ 12dp 间距，左右边缘与账号卡对齐。
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
                FunctionButton(
                    iconRes = R.drawable.ic_mine_favorite,
                    label = "收藏",
                    onClick = {
                        collectionExpanded = !collectionExpanded
                        minePrefs.edit().putBoolean("collection_expanded", collectionExpanded).apply()
                    },
                    modifier = Modifier.weight(1f)
                )
                FunctionButton(
                    iconRes = R.drawable.ic_mine_playlist,
                    label = "歌单",
                    onClick = {
                        playlistExpanded = !playlistExpanded
                        minePrefs.edit().putBoolean("playlist_expanded", playlistExpanded).apply()
                        if (playlistExpanded && playlists.isEmpty() && !playlistLoading) {
                            loadPlaylists()
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                FunctionButton(
                    iconRes = R.drawable.ic_mine_local,
                    label = "本地",
                    onClick = onLocalClick,
                    modifier = Modifier.weight(1f)
                )
                FunctionButton(
                    iconRes = R.drawable.ic_mine_rank,
                    label = "听歌排行",
                    onClick = onListeningRankClick,
                    modifier = Modifier.weight(1f)
                )
        }

        // 收藏列表（可折叠，显示在歌单上方）
        AnimatedVisibility(
            visible = collectionExpanded,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(300)) + fadeOut(tween(300))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(LxSpacing.l))

                // 收藏标题栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "收藏",
                        style = LxTheme.type.headline,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    // 导入落雪歌单（.lxmc）
                    LxIconButton(
                        onClick = {
                            if (!lxmcParsing && !lxmcImporting) {
                                lxmcLauncher.launch(arrayOf("*/*"))
                            }
                        },
                        enabled = !lxmcParsing && !lxmcImporting
                    ) {
                        Icon(
                            LxIcons.FileUpload,
                            if (lxmcParsing) "正在读取落雪歌单…" else "导入落雪歌单 (.lxmc)",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    // 新建歌单按钮
                    LxIconButton(onClick = { showCreateDialog = true }) {
                        Icon(LxIcons.Add, "新建歌单", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // 多选管理按钮
                    LxIconButton(onClick = { onManagePlaylists() }) {
                        Icon(LxIcons.Checklist, "管理歌单", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    // 折叠按钮
                    LxIconButton(onClick = {
                        collectionExpanded = false
                        minePrefs.edit().putBoolean("collection_expanded", false).apply()
                    }) {
                        Icon(LxIcons.ExpandLess, "收起", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Spacer(modifier = Modifier.height(LxSpacing.s))

                // "我的收藏" 固定条目
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onCollectionDetailClick("favorites", 0) },
                    shape = LxRadius.md,
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            modifier = Modifier.size(64.dp),
                            shape = LxRadius.sm,
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            if (!firstCollectedCover.isNullOrBlank()) {
                                AsyncImage(
                                    model = firstCollectedCover,
                                    contentDescription = null,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = LxIcons.Favorite,
                                        contentDescription = null,
                                        modifier = Modifier.size(32.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.title_my_favorites),
                                style = LxTheme.type.headline,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "$collectedSongCount 首歌曲",
                                style = LxTheme.type.meta,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f)
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))

                // 用户自建歌单列表
                if (userPlaylists.isEmpty()) {
                    Text(
                        "暂无歌单，点击 + 新建，或点右上角导入落雪歌单 (.lxmc)",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(LxSpacing.xxs)
                    ) {
                        userPlaylists.forEach { pl ->
                            val cover = pl.coverUrl ?: userPlaylistCovers[pl.id]
                            val count = userPlaylistSongCounts[pl.id] ?: 0
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onCollectionDetailClick("playlist", pl.id) },
                                shape = LxRadius.md,
                                color = Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        modifier = Modifier.size(64.dp),
                                        shape = LxRadius.sm,
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        if (!cover.isNullOrBlank()) {
                                            AsyncImage(
                                                model = cover,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = LxIcons.LibraryMusic,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(32.dp),
                                                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            text = pl.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "$count 首歌曲",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(LxSpacing.s))
            }
        }

        // 新建歌单对话框
        if (showCreateDialog) {
            LxAlertDialog(
                onDismissRequest = { showCreateDialog = false; newPlaylistName = "" },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("新建歌单") },
                text = {
                    OutlinedTextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        placeholder = { Text("输入歌单名称") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    LxTextButton(
                        onClick = {
                            if (newPlaylistName.isNotBlank()) {
                                scope.launch(Dispatchers.IO) {
                                    val newId = collectionDao.createPlaylist(UserPlaylistEntity(name = newPlaylistName.trim()))
                                    val raw = collectionDao.getAllUserPlaylists()
                                    val ordered = applyLocalUserPlaylistsOrder(raw)
                                    val newOrderStr = ordered.joinToString(",") { it.id.toString() }
                                    minePrefs.edit().putString("local_playlists_order", newOrderStr).apply()
                                    withContext(Dispatchers.Main) {
                                        userPlaylists = ordered
                                        showCreateDialog = false
                                        newPlaylistName = ""
                                        Toast.makeText(context, "歌单已创建", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        },
                        enabled = newPlaylistName.isNotBlank()
                    ) { Text("确定") }
                },
                dismissButton = {
                    LxTextButton(onClick = { showCreateDialog = false; newPlaylistName = "" }) { Text("取消") }
                }
            )
        }

        // 落雪歌单导入预览 / 确认
        lxmcPreview?.let { playlists ->
            val single = playlists.size == 1
            val allSongs = playlists.flatMap { it.songs }
            val platformCounts = allSongs.groupingBy { it.source }.eachCount()
            val pluginPlatforms = PluginSourceProvider.supportedPlatforms(context)
            val builtInPlatforms = buildSet {
                if (com.example.lxmusic.BffApi.onlineAllowed) {
                    add("wy")
                    add("kg")
                }
                if (qqCredential?.valid == true) add("tx")
            }
            val unsupported = platformCounts.keys.filter { it !in pluginPlatforms && it !in builtInPlatforms }
            val sameNameExisting = single &&
                userPlaylists.any { it.name.trim() == lxmcNameInput.trim() } &&
                lxmcNameInput.isNotBlank()

            LxAlertDialog(
                onDismissRequest = { if (!lxmcImporting) lxmcPreview = null },
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("导入落雪歌单") },
                text = {
                    Column {
                        if (single) {
                            OutlinedTextField(
                                value = lxmcNameInput,
                                onValueChange = { lxmcNameInput = it },
                                label = { Text("歌单名称") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (sameNameExisting) {
                                Spacer(modifier = Modifier.height(LxSpacing.xs))
                                Text(
                                    "已存在同名歌单，导入时会把歌曲合并进去（自动跳过重复）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            Text(
                                "共 ${playlists.size} 个歌单：",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            playlists.forEach { pl ->
                                Text(
                                    "· ${pl.name.ifBlank { "导入歌单" }}（${pl.songs.size} 首）",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(LxSpacing.s))
                        Text(
                            "歌曲 ${allSongs.size} 首 · " + platformCounts.entries.joinToString(" · ") {
                                "${platformDisplayName(it.key)} ${it.value}"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(LxSpacing.s))
                        if (unsupported.isNotEmpty()) {
                            Text(
                                "未检测到支持 ${unsupported.joinToString("、") { platformDisplayName(it) }} 的音源插件，" +
                                        "导入时会尝试按歌名+歌手+时长自动匹配到网易云/酷狗音源；匹配失败时这些歌曲可能无法播放。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(LxSpacing.xs))
                        } else if (pluginPlatforms.isEmpty() && !com.example.lxmusic.BffApi.onlineAllowed) {
                            Text(
                                "提示：当前未启用落雪音源插件，在线歌曲可能无法解析播放地址；可在 设置 → 音源插件 导入落雪音源。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(modifier = Modifier.height(LxSpacing.xs))
                        }
                        Text(
                            "默认优先使用服务器/内置链路播放（网易云、酷狗、QQ直连）；酷我/咪咕等平台会自动匹配网易云/酷狗音源，" +
                                    "落雪音源插件仅在服务器链路不可用时兜底。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                confirmButton = {
                    LxTextButton(
                        enabled = !lxmcImporting && (!single || lxmcNameInput.isNotBlank()),
                        onClick = { applyLxmcImport(playlists, lxmcNameInput) }
                    ) { Text(if (lxmcImporting) "导入中…" else "导入") }
                },
                dismissButton = {
                    LxTextButton(
                        enabled = !lxmcImporting,
                        onClick = { lxmcPreview = null }
                    ) { Text("取消") }
                }
            )
        }

        if (lxmcImporting) {
            LxAlertDialog(
                onDismissRequest = {},
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                title = { Text("正在导入落雪歌单") },
                text = { Text("正在写入本地歌单，并为酷我/咪咕等歌曲匹配服务器音源，请稍候…") },
                confirmButton = {}
            )
        }

        // 歌单列表（可折叠）：内容跟随顶栏平台切换（酷狗 / 网易云 / QQ）
        val neteaseMode = accountTab == "netease"
        val qqMode = accountTab == ACCOUNT_PLATFORM_QQ
        val shownPlaylists = if (neteaseMode) neteasePlaylists else playlists
        val shownLoading = when {
            neteaseMode -> neteasePlaylistLoading
            qqMode -> qqPlaylistLoading
            else -> playlistLoading
        }
        val shownError = when {
            neteaseMode -> neteasePlaylistError
            qqMode -> qqPlaylistError
            else -> playlistError
        }
        val shownListEmpty = when {
            neteaseMode -> neteasePlaylists.isEmpty()
            qqMode -> qqPlaylists.isEmpty()
            else -> playlists.isEmpty()
        }
        val retryShown: () -> Unit = {
            when {
                neteaseMode -> loadNeteasePlaylists()
                qqMode -> loadQqPlaylists()
                else -> loadPlaylists()
            }
        }
        AnimatedVisibility(
            visible = playlistExpanded,
            enter = expandVertically(tween(300)) + fadeIn(tween(300)),
            exit = shrinkVertically(tween(300)) + fadeOut(tween(300))
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Spacer(modifier = Modifier.height(LxSpacing.l))

                // 歌单标题栏
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "我的歌单",
                        style = LxTheme.type.headline,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    // 后台静默刷新：不在标题行显示「刷新中…」，避免切换页面/平台刷新时闪烁；
                    // 只有失败时才提示可点击重试。
                    if (shownError != null && !shownLoading) {
                        Text(
                            text = "刷新失败 · 重试",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .clip(LxRadius.xs)
                                .clickable { retryShown() }
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    // 歌单管理：酷狗 / 网易云 / QQ 都支持（按当前平台打开对应的管理页）
                    LxIconButton(onClick = { onManagePlatformPlaylists(accountTab) }) {
                        Icon(
                            LxIcons.Checklist,
                            contentDescription = "管理歌单",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LxIconButton(onClick = {
                        playlistExpanded = false
                        minePrefs.edit().putBoolean("playlist_expanded", false).apply()
                    }) {
                        Icon(
                            LxIcons.ExpandLess,
                            contentDescription = "收起",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                when {
                    // 网易云未登录：给登录入口，而不是一个空列表
                    neteaseMode && !neteaseAccount.loggedIn -> {
                        Column(modifier = Modifier.padding(LxSpacing.l)) {
                            Text(
                                text = "登录网易云音乐后可同步歌单",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "去登录",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.clickable { onNeteaseLoginClick() }
                            )
                        }
                    }
                    qqMode && qqCredential?.valid != true -> {
                        Column(modifier = Modifier.padding(LxSpacing.l)) {
                            Text(
                                text = "登录 QQ 音乐后可同步歌单",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "去登录",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.clickable { onQqLoginClick() }
                            )
                        }
                    }
                    shownLoading && shownListEmpty -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(LxSpacing.xxl),
                            contentAlignment = Alignment.Center
                        ) {
                            IOLoadingIndicator(modifier = Modifier.size(24.dp))
                        }
                    }
                    shownListEmpty && shownError != null -> {
                        Column(modifier = Modifier.padding(LxSpacing.l)) {
                            Text(
                                text = shownError!!,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "点击重试",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.lxClickable(enabled = !shownLoading) { retryShown() }
                            )
                        }
                    }
                    shownListEmpty -> {
                        Text(
                            text = "暂无歌单",
                            modifier = Modifier.padding(LxSpacing.l),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    else -> {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(LxSpacing.xxs)
                        ) {
                            if (qqMode) {
                                val qqLikedNow = qqOpsVersion.let {
                                    qqLikedMids.size.takeIf { size -> size > 0 } ?: qqLikedCount
                                }
                                PlaylistCard(
                                    playlist = UserPlaylistItem(
                                        listid = 201L,
                                        listname = "我喜欢",
                                        pic = null,
                                        songcount = qqLikedNow
                                    ),
                                    onClick = { onQqPlaylistClick("liked", "我喜欢", "", qqLikedNow) }
                                )
                                qqPlaylists.forEach { qqPl ->
                                    val qqCount = qqOpsVersion.let {
                                        com.example.lxmusic.data.qq.QqLibrary.playlistRealCount(qqPl.id) ?: qqPl.songCount
                                    }
                                    PlaylistCard(
                                        playlist = UserPlaylistItem(
                                            listid = qqPl.id.toLongOrNull() ?: 0L,
                                            listname = qqPl.name,
                                            pic = qqPl.cover,
                                            songcount = qqCount
                                        ),
                                        onClick = { onQqPlaylistClick(qqPl.id, qqPl.name, qqPl.cover, qqCount) }
                                    )
                                }
                            }
                            if (!qqMode) shownPlaylists.forEach { playlist ->
                                if (neteaseMode) {
                                    val ntCount = neteaseOpsVersion.let {
                                        if (playlist.listname?.contains("喜欢") == true) {
                                            neteaseLikedIds.size.takeIf { size -> size > 0 }
                                                ?: com.example.lxmusic.data.netease.NeteaseLibrary.playlistRealCount(playlist.listid)
                                                ?: playlist.songcount
                                        } else {
                                            com.example.lxmusic.data.netease.NeteaseLibrary.playlistRealCount(playlist.listid)
                                                ?: playlist.songcount
                                        }
                                    }
                                    PlaylistCard(
                                        playlist = playlist,
                                        countOverride = ntCount,
                                        onClick = {
                                            onNeteasePlaylistClick(
                                                playlist.listid,
                                                playlist.listname ?: "",
                                                playlist.pic ?: "",
                                                ntCount,
                                                neteasePlaylistCreators[playlist.listid] ?: ""
                                            )
                                        }
                                    )
                                } else {
                                    PlaylistCard(
                                        playlist = playlist,
                                        onClick = { onPlaylistDetailClick(playlist) },
                                        countOverride = if (kugouFavOn && playlist.listname?.contains("喜欢") == true) {
                                            // 「我喜欢的」：优先用官方喜欢镜像的实时数量，其次页面记录数，最后官方缓存数
                                            kugouLikedHashes.size.takeIf { it > 0 }
                                                ?: KuGouApi.likedCount()
                                                ?: playlist.songcount
                                        } else {
                                            kugouPlaylistOpsVersion.let {
                                                KuGouApi.playlistRealCount(playlist.listid) ?: playlist.songcount
                                            }
                                        },
                                        countLabel = if (playlist.listid in likedMirrorIds && playlist.songcount <= 0) "已收藏" else null
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(LxSpacing.l))
            }
        }
        }
        }
    }
}
}

/**
 * 「我的页」卡片固定为透明样式（已取消跟随主题包材质 / 跟随材质选项）：
 * 卡片本身不着底、无描边，可读性由页面 wash + 内容层图标与文字光晕保证。
 * 原生皮肤只影响快捷按钮的圆角档位。
 */
@Composable
private fun mineCardIsNative(): Boolean =
    com.example.lxmusic.ui.theme.LocalLxChrome.current.skin ==
        com.example.lxmusic.ui.theme.LxSkin.Native

@Composable
fun FunctionButton(
    iconRes: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // 原生皮肤：完全保持原来的样子（着色块、无描边无阴影）
    val native = mineCardIsNative()
    val shape = if (native) LxTheme.shapes.item else LxTheme.shapes.card
    val scope = rememberCoroutineScope()
    val iconScale = remember { Animatable(1f) }

    // 只让图标动：普通点击也会完整播放（先压一下 → 弹起过冲 → 落回原位），
    // 卡片本身不缩放、不加边框/背景色，避免破坏透明 Ghost 外观。
    fun playIconPulse() {
        scope.launch {
            iconScale.animateTo(
                targetValue = 0.82f,
                animationSpec = tween(durationMillis = 60, easing = FastOutSlowInEasing)
            )
            iconScale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 280
                    1.14f at 100 using FastOutSlowInEasing
                    0.96f at 200 using FastOutSlowInEasing
                    1f at 280
                }
            )
        }
    }

    com.example.lxmusic.ui.theme.LxGlassCard(
        shape = shape,
        modifier = modifier
            .aspectRatio(1f)
            .fillMaxHeight()
            .lxClickable(
                pressedScale = 1f,
                onClick = {
                    playIconPulse()
                    onClick()
                },
            ),
        material = null,
        tone = LxCardTone.Ghost,
        onClick = null,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = label,
                modifier = Modifier
                    .size(27.dp)
                    .graphicsLayer {
                        scaleX = iconScale.value
                        scaleY = iconScale.value
                    },
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = label,
                style = LxTheme.type.meta,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * 账号卡（居中头像版身份卡）：参考网易云「我的」页的居中头部 ——
 * 头像居中 + 昵称 + 平台/登录态副标题，平台切换胶囊固定在右上角。
 * 卡片高度由内容自然撑开（不写死高度，字体放大也不会裁切）。
 */
@Composable
private fun AccountCard(
    icon: ImageVector,
    loggedIn: Boolean,
    avatarUrl: String?,
    title: String,
    subtitle: String,
    containerColor: Color,
    iconTint: Color,
    brandColor: Color,
    subtitleAccent: Boolean = false,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
    compact: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    // 平台切换圆钮与顶栏右侧设置键圆心对齐：
    // 顶栏设置键圆心距屏幕右边 = 16dp(顶栏边距) + capsuleHeight/2；
    // 切换圆钮圆心距屏幕右边 = LxSpacing.l(页面边距) + 卡片内右边距 + TriggerSize/2。
    // 横向卡片与居中卡片共用同一个右边距，保证两种样式都落在同一条竖线上。
    val trailingEndPadding = (
        16.dp + LxChrome.capsuleHeight / 2f - LxSpacing.l - TriggerSize / 2f
    ).coerceAtLeast(0.dp)
    com.example.lxmusic.ui.theme.LxGlassCard(
        shape = LxTheme.shapes.container,
        modifier = modifier.fillMaxWidth(),
        material = null,
        tone = LxCardTone.Ghost,
    ) {
        if (compact) {
            // 横向长方形卡片：正方形大圆角头像在左上，名字等信息在右，平台切换在右上（胶囊向左展开）
            Box(Modifier.fillMaxWidth().heightIn(min = 88.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 14.dp),
                    verticalAlignment = if (subtitle.isBlank()) Alignment.CenterVertically else Alignment.Top,
                ) {
                    val avatarShape = LxTheme.shapes.rounded(18.dp)
                    Surface(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(avatarShape)
                            .border(1.dp, colors.onSurface.copy(alpha = 0.08f), avatarShape)
                            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
                        shape = avatarShape,
                        color = containerColor,
                    ) {
                        if (loggedIn && !avatarUrl.isNullOrBlank()) {
                            val painter = rememberAsyncImagePainter(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(avatarUrl)
                                    .memoryCacheKey(avatarUrl)
                                    .crossfade(150)
                                    .build()
                            )
                            Image(
                                painter = painter,
                                contentDescription = "头像",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = "头像",
                                    modifier = Modifier.size(28.dp),
                                    tint = iconTint
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = if (subtitle.isBlank()) 0.dp else 3.dp, end = 46.dp)
                    ) {
                        Text(
                            text = title,
                            style = LxTheme.type.headline,
                            fontWeight = FontWeight.Bold,
                            color = colors.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (subtitle.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (loggedIn) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(iconTint)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = subtitle,
                                    style = LxTheme.type.meta,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (subtitleAccent) colors.primary else colors.onSurface.copy(alpha = 0.84f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (trailing != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 10.dp, end = trailingEndPadding),
                    ) {
                        trailing()
                    }
                }
            }
            return@LxGlassCard
        }
        Box(Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .border(1.dp, colors.onSurface.copy(alpha = 0.08f), CircleShape)
                        .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
                    shape = CircleShape,
                    color = containerColor
                ) {
                    if (loggedIn && !avatarUrl.isNullOrBlank()) {
                        val painter = rememberAsyncImagePainter(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(avatarUrl)
                                .memoryCacheKey(avatarUrl)
                                .crossfade(150)
                                .build()
                        )
                        Image(
                            painter = painter,
                            contentDescription = "头像",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = icon,
                                contentDescription = "头像",
                                modifier = Modifier.size(36.dp),
                                tint = iconTint
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = title,
                    style = LxTheme.type.headline,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (loggedIn) {
                            Box(
                                Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(iconTint)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text(
                            text = subtitle,
                            style = LxTheme.type.meta,
                            fontWeight = FontWeight.SemiBold,
                            color = if (subtitleAccent) colors.primary else colors.onSurface.copy(alpha = 0.84f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            if (trailing != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 8.dp, end = trailingEndPadding),
                ) {
                    trailing()
                }
            }
        }
    }
}
