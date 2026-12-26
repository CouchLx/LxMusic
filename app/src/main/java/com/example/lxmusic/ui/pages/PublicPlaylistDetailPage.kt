package com.example.lxmusic.ui.pages
import android.widget.Toast
import androidx.activity.compose.BackHandler
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.LxButton
import com.example.lxmusic.ui.design.LxAlertDialog
import com.example.lxmusic.ui.design.LxCheckbox
import com.example.lxmusic.ui.design.LxPressSurface
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.data.netease.NeteaseLibrary
import com.example.lxmusic.data.qq.QqLibrary
import com.example.lxmusic.data.search.PlaylistDetailCache
import com.example.lxmusic.data.search.PublicPlaylistProviders
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.shelf.RecordShelfEntry
import com.example.lxmusic.ui.components.SongContextMenuActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 公开歌单详情页（酷狗/网易云/QQ 通用）：封面/名称/歌曲列表/播放全部。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicPlaylistDetailPage(
    playlist: PublicPlaylistProviders.PublicPlaylist,
    onBack: () -> Unit,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onLocateReady: (() -> Unit) -> Unit = {},
    onAddToQueueNext: ((SongInfo) -> Unit)? = null,
    onSelectionModeChange: (Boolean) -> Unit = {},
    backdrop: com.kyant.backdrop.Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
    // 作为「我的」页二级 tab 打开时：顶栏交给 MainActivity 的 Scaffold 统一渲染（和酷狗歌单详情一致），
    // 页面自身不再画 CollectionTopBar，避免整个顶栏跟着页面内容一起滑动。
    showInternalTopBar: Boolean = true,
    onHeaderCollapsedChange: (Boolean) -> Unit = {},
    onMenuReady: ((() -> Unit)?) -> Unit = {},
    onTitleChange: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pageSize = 30
    // 先用内存缓存初始化：再次进入同一歌单立即显示上次内容，不再每次转圈重新拉取
    val cachedEntry = remember(playlist.platform, playlist.id) {
        PlaylistDetailCache.get(playlist.platform, playlist.id)
    }
    var songs by remember(playlist.platform, playlist.id) {
        mutableStateOf<List<SongInfo>>(cachedEntry?.songs ?: emptyList())
    }
    var isLoading by remember(playlist.platform, playlist.id) { mutableStateOf(cachedEntry == null) }
    var loadError by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var isLoadingMore by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var loadMoreFailed by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var noMore by remember(playlist.platform, playlist.id) { mutableStateOf(cachedEntry?.noMore ?: false) }
    var loadedPage by remember(playlist.platform, playlist.id) { mutableIntStateOf(cachedEntry?.page ?: 0) }
    var totalSongs by remember(playlist.platform, playlist.id) {
        mutableIntStateOf(cachedEntry?.total ?: playlist.trackCount)
    }
    var preparingAction by remember(playlist.platform, playlist.id) { mutableStateOf<String?>(null) }
    var requestSeq by remember(playlist.platform, playlist.id) { mutableIntStateOf(0) }
    val listState = rememberLazyListState()
    // 与榜单详情共用同一个「显示序号」开关
    val prefs = remember { context.getSharedPreferences("rank_cache", android.content.Context.MODE_PRIVATE) }
    var showRankNumbers by remember { mutableStateOf(prefs.getBoolean("show_rank_numbers", true)) }

    // ===== 归属判定（公开歌单详情页也承载「我的歌单」入口）=====
    val neteaseAuth = remember(playlist.platform, playlist.id) { NeteaseAuth.load(context) }
    val neteaseUid = neteaseAuth.uid
    val qqLoggedIn = remember(playlist.platform, playlist.id) {
        QqLibrary.currentUid(context).isNotBlank()
    }
    val playlistPid = remember(playlist.id) { playlist.id.toLongOrNull() ?: 0L }
    var neteaseOwnedIds by remember(playlist.platform, playlist.id) { mutableStateOf<Set<Long>>(emptySet()) }
    var neteaseLikedId by remember(playlist.platform, playlist.id) { mutableStateOf<Long?>(null) }
    var qqOwnedIds by remember(playlist.platform, playlist.id) { mutableStateOf<Set<String>>(emptySet()) }
    var displayName by remember(playlist.platform, playlist.id) { mutableStateOf(playlist.name) }

    // 批量管理 / 歌单操作状态
    var selectMode by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var selectedFiles by remember(playlist.platform, playlist.id) { mutableStateOf<Set<String>>(emptySet()) }
    var showPlaylistMenuSheet by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var showShareSheet by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var showRenameDialog by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var renameInput by remember(playlist.platform, playlist.id) { mutableStateOf("") }
    var showDeleteConfirm by remember(playlist.platform, playlist.id) { mutableStateOf(false) }
    var playlistActionBusy by remember(playlist.platform, playlist.id) { mutableStateOf(false) }

    val isNeteaseOwned = playlist.platform == "wy" && neteaseAuth.loggedIn && neteaseUid > 0L &&
        playlistPid > 0L && playlistPid in neteaseOwnedIds
    // 「我喜欢的音乐」也属于自己：按名称（含「喜欢」）或 specialType=5 对应的歌单 id 识别
    val isNeteaseLiked = isNeteaseOwned && (
        playlist.name.contains("喜欢") ||
            (neteaseLikedId != null && neteaseLikedId == playlistPid)
    )
    val isQqLiked = playlist.platform == "tx" && qqLoggedIn &&
        (playlist.id == "liked" || playlist.id == "201")
    val isQqOwned = playlist.platform == "tx" && qqLoggedIn && playlist.id in qqOwnedIds
    val isLikedPlaylist = isNeteaseLiked || isQqLiked
    val isOwnedPlaylist = isNeteaseOwned || isQqOwned
    // 自建歌单与「我喜欢」都支持移除歌曲；只有自建歌单支持改名/删除
    val canRemoveSongs = isOwnedPlaylist || isLikedPlaylist
    val canManagePlaylist = isOwnedPlaylist && !isLikedPlaylist

    // 头部随列表滚走；滚出后顶栏显示标题 + 播放全部（多选时始终显示标题）
    val headerShown = !isLoading && songs.isNotEmpty()
    val headerCollapsed by remember(headerShown, selectMode) {
        derivedStateOf { selectMode || (headerShown && listState.firstVisibleItemIndex > 0) }
    }

    LaunchedEffect(headerCollapsed) { onHeaderCollapsedChange(headerCollapsed) }
    LaunchedEffect(displayName) { onTitleChange(displayName) }
    LaunchedEffect(showInternalTopBar) {
        onMenuReady(if (showInternalTopBar) null else ({ showPlaylistMenuSheet = true }))
    }

    // 多选模式下拦截返回键退出多选（其它时候仍交给 MainActivity 全局 BackHandler）
    BackHandler(enabled = selectMode) {
        selectMode = false
        selectedFiles = emptySet()
    }

    // 多选（批量管理）期间通知外部隐藏播放条/底栏，与酷狗官方歌单详情页行为一致
    LaunchedEffect(selectMode) {
        onSelectionModeChange(selectMode)
    }
    DisposableEffect(Unit) {
        onDispose { onSelectionModeChange(false) }
    }

    // 判断当前歌单是否属于登录账号（自建歌单 / 我喜欢），用于决定是否展示管理入口
    LaunchedEffect(playlist.platform, playlist.id) {
        when (playlist.platform) {
            "wy" -> {
                if (!neteaseAuth.loggedIn || neteaseUid <= 0L) return@LaunchedEffect
                val list = withContext(Dispatchers.IO) {
                    NeteaseLibrary.officialPlaylists(neteaseUid).getOrNull()
                }.orEmpty()
                // 只把真正属于自己的歌单视为可管理（订阅歌单 creator 是别人）；「我喜欢的音乐」specialType=5
                neteaseOwnedIds = list
                    .filter { it.id > 0L && (it.creator?.userId == neteaseUid || it.specialType == 5) }
                    .map { it.id }
                    .toSet()
                neteaseLikedId = list.firstOrNull { it.specialType == 5 }?.id
            }
            "tx" -> {
                if (!qqLoggedIn) return@LaunchedEffect
                val list = withContext(Dispatchers.IO) {
                    QqLibrary.officialPlaylists(context).getOrNull()
                }.orEmpty()
                qqOwnedIds = list.mapNotNull { it.id.takeIf { id -> id.isNotBlank() } }.toSet()
            }
        }
    }

    fun load(page: Int, append: Boolean) {
        if (append) {
            if (isLoadingMore || noMore) return
            isLoadingMore = true
        } else {
            requestSeq++
            isLoadingMore = false
            isLoading = songs.isEmpty()
        }
        val seq = requestSeq
        loadError = false
        loadMoreFailed = false
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    PublicPlaylistProviders.songsPage(playlist.platform, playlist.id, page, pageSize)
                }.getOrNull()
            }
            // 已有更新的首屏请求（如增删歌单歌曲后重载）：丢弃过期结果
            if (seq != requestSeq) return@launch
            if (result == null) {
                isLoading = false
                isLoadingMore = false
                if (append) loadMoreFailed = true else loadError = songs.isEmpty()
                return@launch
            }
            val merged = if (append) {
                (songs + result.songs).distinctBy { it.filePath }
            } else {
                result.songs.distinctBy { it.filePath }
            }
            songs = merged
            // 官方读端数量有延迟时，自己的歌单优先用本地实时计数
            val localRealCount = when (playlist.platform) {
                "wy" -> if (playlistPid > 0L) NeteaseLibrary.playlistRealCount(playlistPid) else null
                "tx" -> QqLibrary.playlistRealCount(playlist.id)
                else -> null
            }
            val newTotal = localRealCount ?: if (result.total > 0) result.total else maxOf(merged.size, playlist.trackCount)
            val newNoMore = result.songs.isEmpty() || merged.size >= newTotal ||
                (playlist.platform == "kg" && result.songs.size < pageSize)
            totalSongs = newTotal
            loadedPage = page
            noMore = newNoMore
            // 写入内存缓存：下次点进同一歌单先秒显，再按需静默刷新
            PlaylistDetailCache.put(
                playlist.platform,
                playlist.id,
                PlaylistDetailCache.Entry(
                    songs = merged,
                    total = newTotal,
                    page = page,
                    noMore = newNoMore,
                    timestamp = System.currentTimeMillis(),
                ),
            )
            isLoading = false
            isLoadingMore = false
        }
    }

    LaunchedEffect(playlist.platform, playlist.id) {
        val cached = PlaylistDetailCache.get(playlist.platform, playlist.id)
        when {
            // 没有缓存：正常首次加载
            cached == null -> load(1, append = false)
            // 有缓存但已过期：静默刷新首屏（列表保持显示，不出现 loading）
            PlaylistDetailCache.isStale(cached) -> load(1, append = false)
            // 缓存新鲜：直接用缓存，不发请求
        }
    }

    // 任何地方成功加歌/删歌/改名后（官方歌单版本号变化），当前详情页即时重载首屏；跳过首次发射
    val neteaseOpsVersion by NeteaseLibrary.opsVersion.collectAsState()
    val qqOpsVersion by QqLibrary.opsVersion.collectAsState()
    var lastNeteaseOpsVersion by remember(playlist.platform, playlist.id) {
        mutableLongStateOf(NeteaseLibrary.opsVersion.value)
    }
    var lastQqOpsVersion by remember(playlist.platform, playlist.id) {
        mutableLongStateOf(QqLibrary.opsVersion.value)
    }
    LaunchedEffect(playlist.platform, playlist.id, neteaseOpsVersion) {
        if (playlist.platform == "wy" && neteaseOpsVersion != lastNeteaseOpsVersion) {
            lastNeteaseOpsVersion = neteaseOpsVersion
            load(1, append = false)
        }
    }
    LaunchedEffect(playlist.platform, playlist.id, qqOpsVersion) {
        if (playlist.platform == "tx" && qqOpsVersion != lastQqOpsVersion) {
            lastQqOpsVersion = qqOpsVersion
            load(1, append = false)
        }
    }

    // ===== 移除歌曲 / 重命名 / 删除 =====
    suspend fun removeSongFromCurrentPlaylist(song: SongInfo): Boolean = withContext(Dispatchers.IO) {
        when {
            isNeteaseLiked -> {
                val songId = NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L
                if (songId <= 0L) false
                else NeteaseLibrary.setLiked(context, neteaseUid, songId, false).isSuccess
            }
            isNeteaseOwned -> {
                val songId = NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L
                if (songId <= 0L || playlistPid <= 0L) false
                else NeteaseLibrary.removeSongFromPlaylist(playlistPid, songId).isSuccess
            }
            isQqLiked -> QqLibrary.setLiked(context, song, false).isSuccess
            isQqOwned -> QqLibrary.removeSongFromPlaylist(context, playlist.id, song).isSuccess
            else -> false
        }
    }

    fun removeLocally(paths: Set<String>) {
        if (paths.isEmpty()) return
        val before = songs.size
        songs = songs.filter { it.filePath !in paths }
        val removed = before - songs.size
        if (removed > 0) totalSongs = (totalSongs - removed).coerceAtLeast(0)
        // 本地增删后让缓存失效，避免下次进入看到旧的歌曲列表
        PlaylistDetailCache.remove(playlist.platform, playlist.id)
    }

    fun removeOneSong(song: SongInfo) {
        if (!canRemoveSongs) return
        scope.launch {
            val ok = removeSongFromCurrentPlaylist(song)
            if (ok) {
                removeLocally(setOf(song.filePath))
                Toast.makeText(context, "已从歌单移除", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "移除失败，请检查网络/登录", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun removeSelectedSongs() {
        val targets = songs.filter { it.filePath in selectedFiles }
        if (targets.isEmpty()) return
        scope.launch {
            val removedPaths = mutableSetOf<String>()
            for (target in targets) {
                if (removeSongFromCurrentPlaylist(target)) removedPaths += target.filePath
            }
            removeLocally(removedPaths)
            selectMode = false
            selectedFiles = emptySet()
            val failed = targets.size - removedPaths.size
            when {
                removedPaths.isEmpty() ->
                    Toast.makeText(context, "移除失败，请检查网络/登录", Toast.LENGTH_SHORT).show()
                failed > 0 ->
                    Toast.makeText(context, "已移除 ${removedPaths.size} 首，$failed 首失败", Toast.LENGTH_SHORT).show()
                else ->
                    Toast.makeText(context, "已移除 ${removedPaths.size} 首歌曲", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun renameCurrentPlaylist() {
        val trimmed = renameInput.trim()
        if (trimmed.isEmpty() || playlistActionBusy) return
        playlistActionBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                when {
                    isNeteaseOwned && playlistPid > 0L -> NeteaseLibrary.renamePlaylist(playlistPid, trimmed)
                    isQqOwned -> QqLibrary.renamePlaylist(context, playlist.id, trimmed)
                    else -> Result.failure(IllegalStateException("当前歌单不可重命名"))
                }
            }
            playlistActionBusy = false
            result.onSuccess {
                displayName = trimmed
                showRenameDialog = false
                Toast.makeText(context, "歌单已重命名为「$trimmed」", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, "重命名失败：${e.message ?: "请检查网络/登录"}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun deleteCurrentPlaylist() {
        if (playlistActionBusy) return
        playlistActionBusy = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                when {
                    isNeteaseOwned && playlistPid > 0L -> NeteaseLibrary.deletePlaylist(playlistPid)
                    isQqOwned -> QqLibrary.deletePlaylist(context, playlist.id)
                    else -> Result.failure(IllegalStateException("当前歌单不可删除"))
                }
            }
            playlistActionBusy = false
            result.onSuccess {
                showDeleteConfirm = false
                Toast.makeText(context, "歌单已删除", Toast.LENGTH_SHORT).show()
                onBack()
            }.onFailure { e ->
                Toast.makeText(context, "删除失败：${e.message ?: "请检查网络/登录"}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 下滑加载更多：曲线距离底部 5 行内触发（闭包必须按歌单/滚动状态重建）
    val shouldLoadMore by remember(playlist.platform, playlist.id, listState) {
        derivedStateOf {
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            songs.isNotEmpty() && !noMore && !isLoading && !isLoadingMore && !loadMoreFailed &&
                preparingAction == null && (totalSongs <= 0 || songs.size < totalSongs) &&
                lastVisible >= songs.size - 5
        }
    }
    LaunchedEffect(shouldLoadMore, songs.size) {
        if (shouldLoadMore) load(loadedPage + 1, append = true)
    }

    // 「播放」/「随机播放」需要完整队列：还没加载完就先拉全量再播
    fun playAll(shuffle: Boolean = false) {
        if (songs.isEmpty() || preparingAction != null) return
        val playQueue: (List<SongInfo>) -> Unit = { list ->
            onPlaySong(if (shuffle) list.shuffled() else list, 0)
        }
        if (noMore || (totalSongs > 0 && songs.size >= totalSongs)) {
            playQueue(songs)
            return
        }
        preparingAction = if (shuffle) "shuffle" else "play"
        scope.launch {
            val all = withContext(Dispatchers.IO) {
                runCatching {
                    PublicPlaylistProviders.songs(playlist.platform, playlist.id)
                }.getOrElse { emptyList() }
            }
            preparingAction = null
            if (all.isNotEmpty()) {
                songs = all
                totalSongs = all.size
                noMore = true
                playQueue(all)
            } else {
                playQueue(songs)
            }
        }
    }

    fun locateToCurrentSong() {
        val targetPath = currentPlayingPath
        if (targetPath.isNullOrBlank()) {
            Toast.makeText(context, "当前没有正在播放的歌曲", Toast.LENGTH_SHORT).show()
            return
        }
        val targetHash = targetPath.substringBefore("|").uppercase()
        val targetIndex = songs.indexOfFirst {
            it.filePath == targetPath || (targetHash.isNotBlank() && it.filePath.substringBefore("|").uppercase() == targetHash)
        }
        if (targetIndex >= 0) {
            scope.launch { listState.animateScrollToItem((targetIndex + 1).coerceAtLeast(0)) }
        } else {
            Toast.makeText(context, "当前播放歌曲不在本列表中", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(songs.size, currentPlayingPath) { onLocateReady { locateToCurrentSong() } }

    // 不铺不透明背景：和其它页面一样透出 App 背景图/纯色主题
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
        ) {
            // 顶栏与榜单详情统一：圆形材质按键 + 分类标题；头部滚出后标题换成歌单名。
            // 二级 tab 模式下由 MainActivity Scaffold 顶栏接管（和酷狗歌单详情同结构）。
            if (showInternalTopBar) {
                CollectionTopBar(
                    label = "歌单",
                    title = displayName,
                    collapsed = headerCollapsed,
                    onBack = onBack,
                    backdrop = backdrop,
                    liquidGlass = liquidGlass,
                    hasCustomWallpaper = hasCustomWallpaper,
                ) {
                    CollectionCircleButton(
                        icon = LxIcons.MyLocation,
                        contentDescription = "定位当前播放",
                        onClick = { locateToCurrentSong() },
                        backdrop = backdrop,
                        liquidGlass = liquidGlass,
                        hasCustomWallpaper = hasCustomWallpaper,
                    )
                    Spacer(Modifier.width(8.dp))
                    CollectionCircleButton(
                        icon = LxIcons.MoreVert,
                        contentDescription = "更多",
                        onClick = { showPlaylistMenuSheet = true },
                        backdrop = backdrop,
                        liquidGlass = liquidGlass,
                        hasCustomWallpaper = hasCustomWallpaper,
                    )
                }
            }

            // 必须 fillMaxWidth：Column 里 weight(1f) 只占高度，宽度包裹内容会让
            // 加载圈与空态提示贴在左边而不是居中
            Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                // 头部先渲染（封面/标题/数量直接用入口传入的数据），歌曲加载/失败只占列表区，
                // 打开页面时不会先出现一整屏空白再突然长出头部（避免切页闪烁）。
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 140.dp)
                ) {
                        item(key = "header") {
                            if (selectMode) {
                                // 多选头部：全选 + 完成（与酷狗官方歌单详情页同款）
                                Surface(
                                    shape = LxRadius.xl,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val isAllSelected = songs.isNotEmpty() && selectedFiles.size == songs.size
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .clip(LxRadius.md)
                                                .clickable {
                                                    selectedFiles = if (isAllSelected) emptySet()
                                                    else songs.map { it.filePath }.toSet()
                                                }
                                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                        ) {
                                            LxCheckbox(
                                                checked = isAllSelected,
                                                onCheckedChange = { checked ->
                                                    selectedFiles = if (checked) songs.map { it.filePath }.toSet() else emptySet()
                                                },
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (isAllSelected) "取消全选" else "全选",
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = "(${selectedFiles.size}/${songs.size})",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        LxTextButton(
                                            onClick = {
                                                selectMode = false
                                                selectedFiles = emptySet()
                                            }
                                        ) {
                                            Text(
                                                text = "完成",
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            } else {
                                CollectionDetailHeader(
                                    coverUrl = playlist.coverUrl,
                                    title = displayName,
                                    subtitle = playlist.creator.ifBlank { null },
                                    meta = buildString {
                                        val count = if (totalSongs > 0) totalSongs else playlist.trackCount
                                        if (count > 0) append("共 $count 首")
                                        if (songs.isNotEmpty() && songs.size < count) append(" · 已加载 ${songs.size}")
                                    }.ifBlank { null },
                                    playAllEnabled = songs.isNotEmpty() && preparingAction != "play",
                                    playLoading = preparingAction == "play",
                                    shuffleEnabled = songs.isNotEmpty() && preparingAction != "shuffle",
                                    shuffleLoading = preparingAction == "shuffle",
                                    onPlayAll = { playAll() },
                                    onShufflePlay = { playAll(shuffle = true) },
                                    songs = songs,
                                    onPlaySong = onPlaySong,
                                    currentPlayingPath = currentPlayingPath,
                                    collectionKey = displayName,
                                    showRankNumbers = showRankNumbers,
                                    onToggleRankNumbers = {
                                        showRankNumbers = !showRankNumbers
                                        prefs.edit().putBoolean("show_rank_numbers", showRankNumbers).apply()
                                    },
                                    backdrop = backdrop,
                                    liquidGlass = liquidGlass,
                                    hasCustomWallpaper = hasCustomWallpaper,
                                )
                            }
                        }
                        if (isLoading && songs.isEmpty()) {
                            item(key = "loading") {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 72.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularWavyProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        } else if (loadError || songs.isEmpty()) {
                            item(key = "empty") {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 48.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = if (loadError) "该歌单暂时无法读取（可能受隐私/版权限制）" else "歌单中暂无歌曲",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    LxButton(onClick = onBack, shape = LxRadius.xl) {
                                        Text(if (loadError) "返回换一个歌单" else "返回")
                                    }
                                }
                            }
                        } else {
                        itemsIndexed(songs, key = { _, song -> song.filePath }) { index, song ->
                            val isSelected = song.filePath in selectedFiles
                            var showSheet by remember(song.filePath) { mutableStateOf(false) }
                            val openMenu: () -> Unit = { showSheet = true }
                            // 与排行榜详情同款行：更大的歌曲信息、封面尺寸、正在播放音阶
                            RankSongCard(
                                rank = index + 1,
                                song = song,
                                showRank = showRankNumbers,
                                isCurrentSong = song.filePath == currentPlayingPath,
                                isPlaying = isPlaying && song.filePath == currentPlayingPath,
                                selectMode = selectMode,
                                isSelected = isSelected,
                                onClick = {
                                    if (selectMode) {
                                        selectedFiles = if (isSelected) selectedFiles - song.filePath
                                        else selectedFiles + song.filePath
                                    } else {
                                        onPlaySong(songs, index)
                                    }
                                },
                                onLongClick = if (canRemoveSongs) {
                                    {
                                        if (!selectMode) {
                                            selectMode = true
                                            selectedFiles = setOf(song.filePath)
                                        }
                                    }
                                } else null,
                                onMenuClick = if (selectMode) null else openMenu
                            )
                            if (showSheet) {
                                ModalBottomSheet(
                                    onDismissRequest = { showSheet = false },
                                    containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                                    shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val cover = song.albumArtUri
                                        if (!cover.isNullOrBlank()) {
                                            val painter = rememberAsyncImagePainter(
                                                model = ImageRequest.Builder(context)
                                                    .data(cover)
                                                    .memoryCacheKey(cover)
                                                    .crossfade(120)
                                                    .build()
                                            )
                                            Image(
                                                painter = painter,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(LxRadius.sm),
                                                contentScale = ContentScale.Crop
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = song.title,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = song.artist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                                    SongContextMenuActions(
                                        song = song,
                                        onDismiss = { showSheet = false },
                                        onAddToQueueNext = onAddToQueueNext?.let { cb -> { cb(song) } },
                                        onRemoveFromPlaylist = if (canRemoveSongs) {
                                            { removeOneSong(song) }
                                        } else null
                                    )
                                }
                            }
                        }
                        // 底部：下滑加载更多状态
                        if (isLoadingMore) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularWavyProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        } else if (loadMoreFailed) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "加载失败，点击重试",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .clickable { load(loadedPage + 1, append = true) }
                                            .padding(LxSpacing.s)
                                    )
                                }
                            }
                        } else if (noMore && songs.size > 12) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "已加载全部 ${songs.size} 首",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        }
                    }
                CollectionScrollToTopButton(listState = listState, visible = !selectMode)
            }
        }

        // 底部悬浮批量操作栏（仅多选模式）
        AnimatedVisibility(
            visible = selectMode,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            val hasSelection = selectedFiles.isNotEmpty()
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) { removeSelectedSongs() }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.Delete,
                            contentDescription = "从歌单移除",
                            tint = if (hasSelection) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "从歌单移除",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }
                }
            }
        }
    }

    // 歌单更多操作半屏菜单（重命名 / 删除，仅自建歌单）
    if (showPlaylistMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlaylistMenuSheet = false },
            containerColor = LxTheme.colors.canvas,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = LxTheme.shapes.rounded(10.dp),
                        color = LxTheme.colors.surfaceMuted
                    ) {
                        if (playlist.coverUrl.isNotBlank()) {
                            Image(
                                painter = rememberAsyncImagePainter(
                                    model = ImageRequest.Builder(context)
                                        .data(playlist.coverUrl)
                                        .memoryCacheKey(playlist.coverUrl)
                                        .crossfade(120)
                                        .build()
                                ),
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    LxIcons.LibraryMusic,
                                    contentDescription = null,
                                    modifier = Modifier.size(26.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "${if (totalSongs > 0) totalSongs else songs.size} 首歌曲",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                if (canRemoveSongs && songs.isNotEmpty()) {
                    LxPressSurface(
                        onClick = {
                            showPlaylistMenuSheet = false
                            selectMode = true
                        },
                        shape = LxRadius.md,
                        color = Color.Transparent,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 14.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(LxTheme.shapes.rounded(10.dp))
                                    .background(LxTheme.colors.accentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = LxIcons.Checklist,
                                    contentDescription = "批量管理歌曲",
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "批量管理歌曲",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "多选歌曲进行移除等操作",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = LxIcons.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (canManagePlaylist) {
                LxPressSurface(
                    onClick = {
                        showPlaylistMenuSheet = false
                        renameInput = displayName
                        showRenameDialog = true
                    },
                    shape = LxRadius.md,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(LxTheme.shapes.rounded(10.dp))
                                .background(LxTheme.colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LxIcons.DriveFileRenameOutline,
                                contentDescription = "重命名歌单",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "重命名歌单",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "修改歌单显示名称",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = LxIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                LxPressSurface(
                    onClick = {
                        showPlaylistMenuSheet = false
                        showDeleteConfirm = true
                    },
                    shape = LxRadius.md,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(LxTheme.shapes.rounded(10.dp))
                                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LxIcons.Delete,
                                contentDescription = "删除歌单",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "删除歌单",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = "从账号中永久删除该歌单",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = LxIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                }
                LxPressSurface(
                    onClick = {
                        showPlaylistMenuSheet = false
                        showShareSheet = true
                    },
                    shape = LxRadius.md,
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(LxTheme.shapes.rounded(10.dp))
                                .background(LxTheme.colors.accentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LxIcons.Share,
                                contentDescription = "分享歌单",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "分享歌单",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "通过系统分享给好友",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            imageVector = LxIcons.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // 重命名歌单弹窗
    if (showRenameDialog) {
        LxAlertDialog(
            onDismissRequest = { if (!playlistActionBusy) showRenameDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text("重命名歌单", fontWeight = FontWeight.Bold)
            },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("歌单名称") },
                    singleLine = true,
                    shape = LxRadius.md,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                LxButton(
                    onClick = { renameCurrentPlaylist() },
                    enabled = renameInput.trim().isNotBlank() && !playlistActionBusy
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                LxTextButton(onClick = { if (!playlistActionBusy) showRenameDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // 删除歌单确认对话框
    if (showDeleteConfirm) {
        LxAlertDialog(
            onDismissRequest = { if (!playlistActionBusy) showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text("确认删除歌单", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("确定要删除歌单「$displayName」吗？删除后无法恢复。")
            },
            confirmButton = {
                LxButton(
                    onClick = { deleteCurrentPlaylist() },
                    enabled = !playlistActionBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (playlistActionBusy) "删除中…" else "确认删除")
                }
            },
            dismissButton = {
                LxTextButton(onClick = { if (!playlistActionBusy) showDeleteConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    CollectionShareSheet(
        visible = showShareSheet,
        title = displayName,
        onDismiss = { showShareSheet = false },
    )
}
