package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxFilledTonalIconButton
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxButton
import com.example.lxmusic.ui.design.LxPressSurface
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SelectAll
import coil.compose.AsyncImage
import com.example.lxmusic.ui.design.LxAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import com.example.lxmusic.ui.design.LxCheckbox
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.ui.components.IOLoadingIndicator
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.data.kugou.KuGouLibrary
import com.example.lxmusic.MusicDatabase
import com.example.lxmusic.PlaylistSongCrossRef
import com.example.lxmusic.PlaylistTrackSong
import com.example.lxmusic.UserPlaylistEntity
import com.example.lxmusic.UserPlaylistItem
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.SongContextMenuActions
import com.example.lxmusic.ui.shelf.RecordShelfEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

// ==================== 歌单详情页 ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PlaylistDetailPage(
    playlist: UserPlaylistItem,
    onBack: () -> Unit,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onLocateReady: (() -> Unit) -> Unit = {},
    onPlayAllReady: (() -> Unit) -> Unit = {},
    onHeaderCollapsedChange: (Boolean) -> Unit = {},
    onBatchManageReady: ((() -> Unit)?) -> Unit = {},
    onAddToQueueNext: (SongInfo) -> Unit = {},
    onSelectionModeChange: (Boolean) -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    backdrop: com.kyant.backdrop.Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    val songs = remember { mutableStateListOf<SongInfo>() }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var preparingAction by remember { mutableStateOf<String?>(null) }
    val prefs = remember { context.getSharedPreferences("rank_cache", android.content.Context.MODE_PRIVATE) }
    var showRankNumbers by remember { mutableStateOf(prefs.getBoolean("show_rank_numbers", true)) }
    var totalSongs by remember { mutableIntStateOf(0) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var noMoreData by remember { mutableStateOf(false) }
    // 请求代次：切换歌单后自增，用于丢弃上一歌单的过期请求结果（防止串数据）
    var requestSeq by remember { mutableIntStateOf(0) }
    // 最近一次成功加载的页码：翻页永远从它 +1，失败不推进，避免跳页/重复
    var loadedPage by remember { mutableIntStateOf(0) }
    var loadMoreFailed by remember { mutableStateOf(false) }
    // 镜像歌单（负 listid）必须有 gid 才能拉到歌曲，缺 gid 时给出明确提示而不是停在空列表
    val missingPlaylistInfo = playlist.listid < 0 && playlist.global_collection_id.isNullOrBlank()
    val pageSize = 30

    // 选中模式状态
    var selectMode by remember { mutableStateOf(false) }
    var selectedFiles by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(songs.size, selectMode) {
        if (songs.isEmpty()) {
            onBatchManageReady(null)
        } else {
            onBatchManageReady {
                if (selectMode) {
                    selectMode = false
                    selectedFiles = emptySet()
                } else {
                    selectMode = true
                }
            }
        }
    }
    var showMoveSheet by remember { mutableStateOf(false) }
    var movePlaylists by remember { mutableStateOf<List<UserPlaylistEntity>>(emptyList()) }

    // 通知外部多选状态变化（用于隐藏底部 MiniPlayer 播放条）
    LaunchedEffect(selectMode) {
        onSelectionModeChange(selectMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            onSelectionModeChange(false)
        }
    }

    // 拦截返回键：多选模式下按返回键退出多选模式
    BackHandler(enabled = selectMode) {
        selectMode = false
        selectedFiles = emptySet()
    }

    fun mapSong(song: PlaylistTrackSong): SongInfo {
        android.util.Log.d("LxMusic", "PlaylistTrack: name='${song.name}', hash=${song.hash}, audio_id=${song.audio_id}, mixsongid=${song.mixsongid}, title=${song.title}, artist=${song.artist}")
        return SongInfo(
            title = song.title,
            artist = song.artist,
            filePath = "${song.hash}|${song.mixsongid}",
            albumArtUri = song.coverUrl,
            duration = song.durationMs,
            albumId = song.album_id,
            mixsongid = song.mixsongid,
            playlistFileId = song.fileid
        )
    }

    // 从酷狗官方歌单移除一首歌（优先 fileid，失败回退 hash），成功后记录本地乐观删除
    suspend fun removeKugouSong(songItem: SongInfo): Boolean {
        if (playlist.listid <= 0L) return false
        val hash = songItem.filePath.substringBefore("|")
        val ver = playlist.list_ver
        val byFileId = if (songItem.playlistFileId > 0L) {
            KuGouApi.removeFromKugouPlaylistByFileid(playlist.listid, songItem.playlistFileId, ver)
        } else false
        val ok = byFileId || KuGouApi.removeFromKugouPlaylist(playlist.listid, songItem, ver)
        if (ok) KuGouApi.recordLocallyRemoved(playlist.listid, hash)
        return ok
    }

    fun loadPage(page: Int, append: Boolean = false) {
        val seq = requestSeq
        val targetListId = playlist.listid
        if (append) {
            isLoadingMore = true
        } else {
            isLoading = true
        }
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                var mapped: List<SongInfo>? = null
                var total = 0
                val gid = playlist.global_collection_id
                if (!gid.isNullOrBlank()) {
                    val (list, count) = KuGouApi.fetchSpecialPlaylistSongs(0L, gid, page, pageSize)
                    if (list.isNotEmpty()) {
                        mapped = list
                        total = count
                    }
                }
                if (mapped == null) {
                    val respNew = KuGouApi.service.getPlaylistTracksNew(targetListId, page, pageSize)
                    val rawList = respNew.data?.info?.map { mapSong(it) }.orEmpty()
                    mapped = KuGouApi.filterLocallyRemoved(targetListId, rawList)
                    total = respNew.data?.count ?: 0
                }
                val rawMapped = mapped ?: emptyList()
                // 首屏合并本地已确认的新增/删除（官方读端同步慢时即时显示）；追加页只过滤已删除
                val finalMapped = if (!append && page == 1) {
                    KuGouApi.applyLocalOps(targetListId, rawMapped)
                } else {
                    KuGouApi.filterLocallyRemoved(targetListId, rawMapped)
                }
                Pair(finalMapped, total)
            }
            withContext(Dispatchers.Main) {
                // 已经切到别的歌单：丢弃过期结果，避免把上一歌单的数据写进来
                if (seq != requestSeq) return@withContext
                result.onSuccess { (mapped, total) ->
                    if (total > 0) KuGouApi.recordPlaylistRealCount(targetListId, total)
                    if (append) {
                        songs.addAll(mapped)
                    } else {
                        songs.clear()
                        songs.addAll(mapped)
                    }
                    totalSongs = total
                    loadedPage = page
                    loadMoreFailed = false
                    noMoreData = mapped.size < pageSize || songs.size >= total
                    isLoading = false
                    isLoadingMore = false
                    loadError = false
                }.onFailure {
                    isLoading = false
                    isLoadingMore = false
                    if (append) loadMoreFailed = true else loadError = true
                }
            }
        }
    }

    // 加载全部歌曲（并行分页）
    val loadAllSongs: suspend () -> List<SongInfo> = {
        withContext(Dispatchers.IO) {
            val allSongs = mutableListOf<SongInfo>()
            val gid = playlist.global_collection_id
            val total = if (totalSongs > 0) totalSongs else (KuGouApi.playlistRealCount(playlist.listid) ?: 300)
            val totalPages = (total + pageSize - 1) / pageSize
            val pages = (1..totalPages).toList()

            val batchSize = 5
            for (i in pages.indices step batchSize) {
                val batch = pages.subList(i, minOf(i + batchSize, pages.size))
                val jobs = batch.map { page ->
                    async {
                        try {
                            if (!gid.isNullOrBlank()) {
                                val (list, _) = KuGouApi.fetchSpecialPlaylistSongs(0L, gid, page, pageSize)
                                if (list.isNotEmpty()) return@async KuGouApi.filterLocallyRemoved(playlist.listid, list)
                            }
                            val respNew = KuGouApi.service.getPlaylistTracksNew(playlist.listid, page, pageSize)
                            KuGouApi.filterLocallyRemoved(
                                playlist.listid,
                                respNew.data?.info?.map { mapSong(it) }.orEmpty()
                            )
                        } catch (_: Exception) { emptyList<SongInfo>() }
                    }
                }
                val results = jobs.awaitAll()
                results.forEach { list -> allSongs.addAll(list) }
            }
            KuGouApi.applyLocalOps(playlist.listid, allSongs)
        }
    }

    fun playAll(shuffle: Boolean = false) {
        if (songs.isEmpty() || preparingAction != null) return
        preparingAction = if (shuffle) "shuffle" else "play"
        scope.launch {
            val allSongs = loadAllSongs()
            preparingAction = null
            if (allSongs.isNotEmpty()) {
                onPlaySong(if (shuffle) allSongs.shuffled() else allSongs, 0)
            }
        }
    }
    LaunchedEffect(playlist.listid) { onPlayAllReady { playAll() } }

    // 头部随列表滚走；滚出后顶栏接管标题与播放键
    val headerCollapsed by remember {
        derivedStateOf {
            val headerShown = !(isLoading && songs.isEmpty()) && !(loadError && songs.isEmpty())
            selectMode || (headerShown && listState.firstVisibleItemIndex > 0)
        }
    }
    LaunchedEffect(headerCollapsed) { onHeaderCollapsedChange(headerCollapsed) }

    // 任何地方成功加歌/删歌后（本地乐观缓存版本号变化），当前详情页即时重载首屏
    val playlistOpsVersion by KuGouApi.playlistOpsVersion.collectAsState()
    var lastOpsVersion by remember { mutableStateOf(KuGouApi.playlistOpsVersion.value) }
    LaunchedEffect(playlistOpsVersion) {
        if (playlistOpsVersion != lastOpsVersion) {
            lastOpsVersion = playlistOpsVersion
            loadPage(1, append = false)
        }
    }

    // 歌曲菜单（与首页/发现一致）
    var menuSong by remember { mutableStateOf<SongInfo?>(null) }

    // 定位到当前播放歌曲（支持 exact filePath 与 hash 双重匹配）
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
            Toast.makeText(context, "已定位到第 ${targetIndex + 1} 首歌曲", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "当前播放歌曲不在本列表中", Toast.LENGTH_SHORT).show()
        }
    }
    // 暴露定位函数
    LaunchedEffect(playlist.listid, songs.size, currentPlayingPath) {
        onLocateReady { locateToCurrentSong() }
    }

    // 切换歌单：完整复位分页/列表状态（否则会在上一歌单的数据与页码上继续 append，造成残留/跳页）
    LaunchedEffect(playlist.listid, playlist.global_collection_id) {
        requestSeq++
        songs.clear()
        loadedPage = 0
        totalSongs = 0
        noMoreData = false
        loadMoreFailed = false
        loadError = false
        isLoading = !missingPlaylistInfo
        isLoadingMore = false
        if (!missingPlaylistInfo) loadPage(1)
    }

    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3 &&
                !isLoading && !isLoadingMore && !noMoreData && !loadMoreFailed && songs.isNotEmpty()
        }
    }
    LaunchedEffect(shouldLoadMore, songs.size) {
        if (shouldLoadMore) {
            loadPage(loadedPage + 1, append = true)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading && songs.isEmpty()) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (loadError && songs.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("加载失败", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(LxSpacing.m))
                LxButton(onClick = { isLoading = true; loadPage(1) }) { Text("重试") }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 140.dp)
            ) {
                item(key = "header") {
                    if (selectMode) {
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
                            title = playlist.listname ?: "歌单详情",
                            subtitle = null,
                            meta = if (totalSongs > 0) "共 ${KuGouApi.playlistRealCount(playlist.listid) ?: totalSongs} 首" else null,
                            playAllEnabled = songs.isNotEmpty() && preparingAction != "play",
                            playLoading = preparingAction == "play",
                            shuffleEnabled = songs.isNotEmpty() && preparingAction != "shuffle",
                            shuffleLoading = preparingAction == "shuffle",
                            onPlayAll = { playAll() },
                            onShufflePlay = { playAll(shuffle = true) },
                            songs = songs,
                            onPlaySong = onPlaySong,
                            currentPlayingPath = currentPlayingPath,
                            collectionKey = playlist.listname.orEmpty(),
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
                itemsIndexed(songs, key = { _, song -> song.filePath }) { index, song ->
                    val isSelected = song.filePath in selectedFiles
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
                                selectedFiles = if (isSelected) selectedFiles - song.filePath else selectedFiles + song.filePath
                            } else {
                                onPlaySong(songs.toList(), index)
                            }
                        },
                        onLongClick = {
                            if (!selectMode) {
                                selectMode = true
                                selectedFiles = setOf(song.filePath)
                            }
                        },
                        onMenuClick = { menuSong = song }
                    )
                }
                if (isLoadingMore) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(LxSpacing.l), contentAlignment = Alignment.Center) {
                            IOLoadingIndicator(Modifier.size(24.dp))
                        }
                    }
                } else if (loadMoreFailed) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(LxSpacing.l), contentAlignment = Alignment.Center) {
                            Text(
                                text = "加载更多失败，点击重试",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.clickable {
                                    loadMoreFailed = false
                                    loadPage(loadedPage + 1, append = true)
                                }
                            )
                        }
                    }
                }
                if (songs.isEmpty() && !isLoading && !loadError) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(LxSpacing.xxl),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (missingPlaylistInfo) {
                                    "该收藏歌单缺少必要信息（gid），无法加载歌曲。可在「我的-歌单管理」删除后重新收藏"
                                } else {
                                    "暂无歌曲"
                                },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        CollectionScrollToTopButton(listState = listState, visible = !selectMode)

        // 底部悬浮批量操作栏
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
                    // 1. 下一首播放
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) {
                                val selectedSongs = songs.filter { it.filePath in selectedFiles }
                                selectedSongs.forEach { onAddToQueueNext(it) }
                                Toast.makeText(context, "已将 ${selectedFiles.size} 首歌曲添加到播放队列", Toast.LENGTH_SHORT).show()
                                selectMode = false
                                selectedFiles = emptySet()
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.QueueMusic,
                            contentDescription = "下一首播放",
                            tint = if (hasSelection) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "下一首播放",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }

                    // 2. 收藏到歌单
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) {
                                scope.launch(Dispatchers.IO) {
                                    val allPls = collectionDao.getAllUserPlaylists()
                                    movePlaylists = allPls
                                    withContext(Dispatchers.Main) { showMoveSheet = true }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.LibraryMusic,
                            contentDescription = "收藏到歌单",
                            tint = if (hasSelection) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "收藏到歌单",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }

                    // 3. 从歌单移除（仅官方歌单）
                    if (playlist.listid > 0L) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(LxRadius.md)
                                .lxClickable(enabled = hasSelection) {
                                    val targets = songs.filter { it.filePath in selectedFiles }
                                    val count = targets.size
                                    scope.launch(Dispatchers.IO) {
                                        var okCount = 0
                                        targets.forEach { if (removeKugouSong(it)) okCount++ }
                                        withContext(Dispatchers.Main) {
                                            selectMode = false
                                            selectedFiles = emptySet()
                                            if (okCount > 0) {
                                                loadPage(1, append = false)
                                                Toast.makeText(context, "已移除 $okCount 首歌曲", Toast.LENGTH_SHORT).show()
                                            } else {
                                                Toast.makeText(context, "移除失败，请检查网络/登录", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                }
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

        // 歌曲菜单（与首页/发现一致）
        menuSong?.let { menuSongItem ->
            ModalBottomSheet(
                onDismissRequest = { menuSong = null },
                containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
            ) {
                SongContextMenuActions(
                    song = menuSongItem,
                    onDismiss = { menuSong = null },
                    onAddToQueueNext = { onAddToQueueNext(menuSongItem) },
                    onRemoveFromPlaylist = if (playlist.listid > 0L) {
                        {
                            val target = menuSongItem
                            scope.launch(Dispatchers.IO) {
                                val ok = removeKugouSong(target)
                                withContext(Dispatchers.Main) {
                                    if (ok) {
                                        songs.removeAll { it.filePath == target.filePath }
                                        totalSongs = songs.size.coerceAtLeast(0)
                                        Toast.makeText(context, "已从歌单移除", Toast.LENGTH_SHORT).show()
                                    } else {
                                        Toast.makeText(context, "移除失败，请检查网络/登录", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            }
                        }
                    } else null
                )
            }
        }

        // 批量收藏到自建歌单半屏 Sheet
        if (showMoveSheet) {
            ModalBottomSheet(
                onDismissRequest = { showMoveSheet = false },
                containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "收藏 ${selectedFiles.size} 首歌曲至歌单",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(16.dp))

                    if (movePlaylists.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("暂无可用歌单，请先在「我的」中新建歌单", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(LxSpacing.s)
                        ) {
                            itemsIndexed(movePlaylists, key = { _, pl -> pl.id }) { _, pl ->
                                LxPressSurface(
                                    onClick = {
                                        val count = selectedFiles.size
                                        scope.launch(Dispatchers.IO) {
                                            val selectedSongsList = songs.filter { it.filePath in selectedFiles }
                                            selectedSongsList.forEach { songItem ->
                                                val filePath = songItem.filePath
                                                if (!collectionDao.isSongInPlaylist(pl.id, filePath)) {
                                                    val parts = filePath.split("|")
                                                    val hash = parts.getOrElse(0) { "" }
                                                    val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
                                                    collectionDao.addSongToPlaylist(
                                                        PlaylistSongCrossRef(
                                                            playlistId = pl.id,
                                                            songFilePath = filePath,
                                                            title = songItem.title,
                                                            artist = songItem.artist,
                                                            albumArtUri = songItem.albumArtUri,
                                                            duration = songItem.duration,
                                                            hash = hash,
                                                            audioId = audioId,
                                                            albumId = songItem.albumId,
                                                            mixsongid = songItem.mixsongid
                                                        )
                                                    )
                                                }
                                            }
                                            withContext(Dispatchers.Main) {
                                                selectMode = false
                                                selectedFiles = emptySet()
                                                showMoveSheet = false
                                                Toast.makeText(context, "已收藏 $count 首歌曲到「${pl.name}」", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = LxRadius.lg,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = LxIcons.LibraryMusic,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Text(
                                            text = pl.name,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = LxIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

// ==================== 搜索歌单详情页 ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SearchPlaylistDetailPage(
    playlistId: Long,
    playlistName: String,
    coverUrl: String = "",
    authorName: String = "",
    gid: String = "",
    onBack: () -> Unit,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onLocateReady: (() -> Unit) -> Unit = {},
    onPlayAllReady: (() -> Unit) -> Unit = {},
    onHeaderCollapsedChange: (Boolean) -> Unit = {},
    onBatchManageReady: ((() -> Unit)?) -> Unit = {},
    onAddToQueueNext: (SongInfo) -> Unit = {},
    onSelectionModeChange: (Boolean) -> Unit = {},
    backdrop: com.kyant.backdrop.Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val songs = remember { mutableStateListOf<SongInfo>() }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }
    var preparingAction by remember { mutableStateOf<String?>(null) }
    val prefs = remember { context.getSharedPreferences("rank_cache", android.content.Context.MODE_PRIVATE) }
    var showRankNumbers by remember { mutableStateOf(prefs.getBoolean("show_rank_numbers", true)) }
    var totalSongs by remember { mutableIntStateOf(0) }
    var isLoadingMore by remember { mutableStateOf(false) }
    var noMoreData by remember { mutableStateOf(false) }
    // 请求代次 / 已加载页码 / 加载更多失败标记：切换歌单时复位，避免串数据与跳页
    var requestSeq by remember { mutableIntStateOf(0) }
    var loadedPage by remember { mutableIntStateOf(0) }
    var loadMoreFailed by remember { mutableStateOf(false) }
    val pageSize = 30
    val listState = rememberLazyListState()

    // 选中模式状态
    var selectMode by remember { mutableStateOf(false) }
    var selectedFiles by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(songs.size, selectMode) {
        if (songs.isEmpty()) {
            onBatchManageReady(null)
        } else {
            onBatchManageReady {
                if (selectMode) {
                    selectMode = false
                    selectedFiles = emptySet()
                } else {
                    selectMode = true
                }
            }
        }
    }
    var showMoveSheet by remember { mutableStateOf(false) }
    var movePlaylists by remember { mutableStateOf<List<UserPlaylistEntity>>(emptyList()) }

    // 通知外部多选状态变化（用于隐藏底部 MiniPlayer 播放条）
    LaunchedEffect(selectMode) {
        onSelectionModeChange(selectMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            onSelectionModeChange(false)
        }
    }

    // 拦截返回键：多选模式下按返回键退出多选模式
    BackHandler(enabled = selectMode) {
        selectMode = false
        selectedFiles = emptySet()
    }

    // 收藏歌单：官方模式=本地「喜欢镜像」表持久（先写不消失）；关闭官方=本地收藏区同名歌单
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    var playlistCollected by remember { mutableStateOf(false) }
    var isCollecting by remember { mutableStateOf(false) }
    val favPrefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val kugouFavOn = favPrefs.getBoolean("favorite_to_kugou", false)
    val syncLocalFavorite = favPrefs.getBoolean("favorite_sync_local", false)
    LaunchedEffect(playlistName, gid, kugouFavOn) {
        playlistCollected = if (kugouFavOn && gid.isNotBlank()) {
            collectionDao.getLikedPlaylistByGid(gid) != null
        } else {
            collectionDao.getAllUserPlaylists().any { it.name == playlistName }
        }
    }

    fun loadPage(page: Int, append: Boolean = false) {
        val seq = requestSeq
        if (append) {
            isLoadingMore = true
        } else if (songs.isEmpty()) {
            isLoading = true
        }
        scope.launch(Dispatchers.IO) {
            val result = runCatching {
                KuGouApi.fetchSpecialPlaylistSongs(playlistId, gid.ifBlank { null }, page, pageSize)
            }
            withContext(Dispatchers.Main) {
                // 已切换到别的歌单：丢弃过期结果
                if (seq != requestSeq) return@withContext
                result.onSuccess { (list, count) ->
                    android.util.Log.d("LxMusic", "SearchPlaylistDetail: page=$page, got=${list.size}, total=$count, gid=$gid, specialId=$playlistId")
                    if (list.isNotEmpty()) {
                        if (append) {
                            songs.addAll(list)
                        } else {
                            songs.clear()
                            songs.addAll(list)
                        }
                        totalSongs = count
                        loadedPage = page
                        loadMoreFailed = false
                        if (list.size < pageSize || songs.size >= count) noMoreData = true
                        loadError = false
                    } else {
                        if (!append) {
                            songs.clear()
                            // 接口声称歌单有歌却一条没返回：按加载失败处理，给重试入口而不是静默空列表
                            loadError = count > 0
                        }
                        noMoreData = true
                    }
                }.onFailure {
                    if (songs.isEmpty()) loadError = true else if (append) loadMoreFailed = true
                }
                isLoading = false
                isLoadingMore = false
            }
        }
    }

    // 并行分页加载整张歌单全部歌曲（用于播放全部）
    val loadAllSongs: suspend () -> List<SongInfo> = {
        withContext(Dispatchers.IO) {
            val allSongs = mutableListOf<SongInfo>()
            val total = if (totalSongs > 0) totalSongs else 300
            val totalPages = (total + pageSize - 1) / pageSize
            val pages = (1..totalPages).toList()

            val batchSize = 5
            for (i in pages.indices step batchSize) {
                val batch = pages.subList(i, minOf(i + batchSize, pages.size))
                val jobs = batch.map { page ->
                    async {
                        try {
                            val (list, _) = KuGouApi.fetchSpecialPlaylistSongs(playlistId, gid.ifBlank { null }, page, pageSize)
                            list
                        } catch (_: Exception) { emptyList<SongInfo>() }
                    }
                }
                val results = jobs.awaitAll()
                results.forEach { list -> allSongs.addAll(list) }
            }
            allSongs
        }
    }

    suspend fun fetchAllSearchSongsDirect(): List<SongInfo> = withContext(Dispatchers.IO) {
        val all = mutableListOf<SongInfo>()
        var p = 1
        while (true) {
            val (list, count) = KuGouApi.fetchSpecialPlaylistSongs(playlistId, gid.ifBlank { null }, p, 100)
            if (list.isEmpty()) break
            all.addAll(list)
            if (all.size >= count || list.size < 100) break
            p++
        }
        all
    }

    suspend fun saveSongsToPlaylist(targetId: Long, list: List<SongInfo>) = withContext(Dispatchers.IO) {
        list.forEach { song ->
            val parts = song.filePath.split("|")
            val hash = parts.getOrElse(0) { "" }
            val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
            collectionDao.addSongToPlaylist(
                PlaylistSongCrossRef(
                    playlistId = targetId,
                    songFilePath = song.filePath,
                    title = song.title,
                    artist = song.artist,
                    albumArtUri = song.albumArtUri,
                    duration = song.duration,
                    hash = hash,
                    audioId = audioId,
                    albumId = song.albumId,
                    mixsongid = song.mixsongid
                )
            )
        }
    }

    fun toggleCollectPlaylist() {
        if (isCollecting) return
        isCollecting = true
        scope.launch(Dispatchers.IO) {
            if (playlistCollected) {
                if (kugouFavOn && gid.isNotBlank()) {
                    collectionDao.deleteLikedPlaylistByGid(gid)
                    if (syncLocalFavorite) {
                        val existing = collectionDao.getAllUserPlaylists().firstOrNull { it.name == playlistName }
                        if (existing != null) collectionDao.deletePlaylistWithSongs(existing.id)
                    }
                    val cid = KuGouApi.collectedPlaylistListid(gid)
                    if (cid > 0) {
                        val authPrefs = context.getSharedPreferences("auth", android.content.Context.MODE_PRIVATE)
                        val minePrefs = context.getSharedPreferences("mine_state", android.content.Context.MODE_PRIVATE)
                        val authUid = authPrefs.getLong("userid", 0)
                        if (authUid > 0) KuGouApi.addDeletedPlaylistId(minePrefs, authUid, cid)
                        KuGouApi.deleteKuGouPlaylist(cid)
                    }
                } else {
                    val existing = collectionDao.getAllUserPlaylists().firstOrNull { it.name == playlistName }
                    if (existing != null) collectionDao.deletePlaylistWithSongs(existing.id)
                }
                withContext(Dispatchers.Main) {
                    playlistCollected = false
                    Toast.makeText(context, "已取消收藏歌单", Toast.LENGTH_SHORT).show()
                }
            } else {
                var officialOk = false
                if (kugouFavOn && gid.isNotBlank()) {
                    collectionDao.insertLikedPlaylist(
                        com.example.lxmusic.LikedPlaylistEntity(
                            name = playlistName, gid = gid, coverUrl = coverUrl,
                            songcount = if (totalSongs > 0) totalSongs else if (songs.isNotEmpty()) songs.size else 0
                        )
                    )
                    if (syncLocalFavorite) {
                        val existingLocal = collectionDao.getAllUserPlaylists().firstOrNull { it.name == playlistName }
                        val allSongs = if (songs.isNotEmpty()) loadAllSongs() else fetchAllSearchSongsDirect()
                        val newId = existingLocal?.id ?: collectionDao.createPlaylist(com.example.lxmusic.UserPlaylistEntity(name = playlistName))
                        if (newId > 0) saveSongsToPlaylist(newId, allSongs)
                    }
                    val cid = KuGouApi.kuGouCollectPlaylist(playlistName, gid)
                    if (cid != null && cid > 0) {
                        officialOk = true
                        KuGouApi.rememberCollectedPlaylist(gid, cid)
                    }
                } else {
                    val existingLocal = collectionDao.getAllUserPlaylists().firstOrNull { it.name == playlistName }
                    val allSongs = if (songs.isNotEmpty()) loadAllSongs() else fetchAllSearchSongsDirect()
                    val newId = existingLocal?.id ?: collectionDao.createPlaylist(com.example.lxmusic.UserPlaylistEntity(name = playlistName))
                    if (newId > 0) saveSongsToPlaylist(newId, allSongs)
                }
                withContext(Dispatchers.Main) {
                    playlistCollected = true
                    val msg = when {
                        !kugouFavOn || gid.isBlank() -> "已收藏歌单"
                        officialOk -> "已收藏歌单（已同步酷狗）"
                        else -> "已收藏（酷狗同步失败）"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
            isCollecting = false
        }
    }

    // 切换歌单：完整复位分页/列表状态，避免上一歌单的数据与页码残留
    LaunchedEffect(playlistId, gid) {
        requestSeq++
        songs.clear()
        loadedPage = 0
        totalSongs = 0
        noMoreData = false
        loadMoreFailed = false
        loadError = false
        isLoading = true
        isLoadingMore = false
        loadPage(1)
    }

    // 定位到当前播放歌曲（支持 exact filePath 与 hash 双重匹配）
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
            Toast.makeText(context, "已定位到第 ${targetIndex + 1} 首歌曲", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "当前播放歌曲不在本列表中", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(playlistId, songs.size, currentPlayingPath) {
        onLocateReady { locateToCurrentSong() }
    }

    fun playAll(shuffle: Boolean = false) {
        if (songs.isEmpty() || preparingAction != null) return
        preparingAction = if (shuffle) "shuffle" else "play"
        scope.launch {
            val allSongs = loadAllSongs()
            preparingAction = null
            if (allSongs.isNotEmpty()) {
                onPlaySong(if (shuffle) allSongs.shuffled() else allSongs, 0)
            }
        }
    }
    LaunchedEffect(playlistId, gid) { onPlayAllReady { playAll() } }

    // 头部随列表滚走；滚出后顶栏接管标题与播放键
    val headerCollapsed by remember {
        derivedStateOf {
            val headerShown = !(isLoading && songs.isEmpty()) && !(loadError && songs.isEmpty())
            selectMode || (headerShown && listState.firstVisibleItemIndex > 0)
        }
    }
    LaunchedEffect(headerCollapsed) { onHeaderCollapsedChange(headerCollapsed) }

    val shouldLoadMore by remember {
        derivedStateOf {
            val last = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            last >= listState.layoutInfo.totalItemsCount - 3 &&
                !isLoading && !isLoadingMore && !noMoreData && !loadMoreFailed && songs.isNotEmpty()
        }
    }
    LaunchedEffect(shouldLoadMore, songs.size) {
        if (shouldLoadMore) {
            loadPage(loadedPage + 1, true)
        }
    }

    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentVisible = true }
    val contentAlpha by animateFloatAsState(
        targetValue = if (contentVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 400),
        label = "contentAlpha"
    )
    val contentOffsetY by animateFloatAsState(
        targetValue = if (contentVisible) 0f else with(LocalDensity.current) { 30.dp.toPx() },
        animationSpec = tween(durationMillis = 400),
        label = "contentOffsetY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                alpha = contentAlpha
                translationY = contentOffsetY
            }
    ) {
        if (isLoading && songs.isEmpty()) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (loadError && songs.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("加载失败", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(LxSpacing.m))
                LxButton(onClick = { isLoading = true; loadPage(1) }) { Text("重试") }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 140.dp)
            ) {
                item(key = "header") {
                    if (selectMode) {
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
                            coverUrl = coverUrl,
                            title = playlistName.ifBlank { "歌单详情" },
                            subtitle = authorName.ifBlank { null },
                            meta = buildString {
                                if (totalSongs > 0) append("共 $totalSongs 首")
                                else if (songs.isNotEmpty()) append("已加载 ${songs.size} 首")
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
                            collectionKey = playlistName,
                            showRankNumbers = showRankNumbers,
                            onToggleRankNumbers = {
                                showRankNumbers = !showRankNumbers
                                prefs.edit().putBoolean("show_rank_numbers", showRankNumbers).apply()
                            },
                            backdrop = backdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = hasCustomWallpaper,
                            extraActions = {
                                CollectionCircleButton(
                                    icon = if (playlistCollected) LxIcons.Favorite else LxIcons.FavoriteBorder,
                                    contentDescription = if (playlistCollected) "取消收藏歌单" else "收藏歌单",
                                    onClick = { toggleCollectPlaylist() },
                                    enabled = !isCollecting,
                                    tint = if (playlistCollected) Color(0xFFE57373) else null,
                                    backdrop = backdrop,
                                    liquidGlass = liquidGlass,
                                    hasCustomWallpaper = hasCustomWallpaper,
                                )
                            },
                        )
                    }
                }
                itemsIndexed(songs, key = { _, song -> song.filePath }) { index, song ->
                    val isSelected = song.filePath in selectedFiles
                    var showSheet by remember { mutableStateOf(false) }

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
                                selectedFiles = if (isSelected) selectedFiles - song.filePath else selectedFiles + song.filePath
                            } else {
                                onPlaySong(songs.toList(), index)
                            }
                        },
                        onLongClick = {
                            if (!selectMode) {
                                selectMode = true
                                selectedFiles = setOf(song.filePath)
                            }
                        },
                        onMenuClick = { showSheet = true }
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
                                    .padding(horizontal = 20.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val itemCoverUrl = song.albumArtUri
                                if (!itemCoverUrl.isNullOrBlank()) {
                                    val painter = rememberAsyncImagePainter(
                                        model = ImageRequest.Builder(context).data(itemCoverUrl).memoryCacheKey(itemCoverUrl).crossfade(150).build()
                                    )
                                    Image(painter, null, Modifier.size(48.dp).clip(LxRadius.sm), contentScale = ContentScale.Crop)
                                } else {
                                    Box(Modifier.size(48.dp).clip(LxRadius.sm).background(com.example.lxmusic.ui.design.LxTheme.colors.surfaceMuted), contentAlignment = Alignment.Center) {
                                        Icon(LxIcons.MusicNote, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Spacer(modifier = Modifier.width(LxSpacing.m))
                                Column {
                                    Text(song.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }

                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))

                            SongContextMenuActions(song = song, onDismiss = { showSheet = false }, onAddToQueueNext = { onAddToQueueNext(song) })
                        }
                    }
                }
                if (isLoadingMore) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(LxSpacing.l), contentAlignment = Alignment.Center) {
                            IOLoadingIndicator(Modifier.size(24.dp))
                        }
                    }
                } else if (loadMoreFailed) {
                    item {
                        Box(Modifier.fillMaxWidth().padding(LxSpacing.l), contentAlignment = Alignment.Center) {
                            Text(
                                text = "加载更多失败，点击重试",
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.clickable {
                                    loadMoreFailed = false
                                    loadPage(loadedPage + 1, true)
                                }
                            )
                        }
                    }
                }
                if (songs.isEmpty() && !isLoading && !loadError) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().padding(LxSpacing.xxl),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "没有获取到歌曲，点击重试",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.clickable {
                                    if (!isLoading) {
                                        isLoading = true
                                        loadError = false
                                        noMoreData = false
                                        loadPage(1)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        CollectionScrollToTopButton(listState = listState, visible = !selectMode)

        // 底部悬浮批量操作栏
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
                    // 1. 下一首播放
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) {
                                val selectedSongs = songs.filter { it.filePath in selectedFiles }
                                selectedSongs.forEach { onAddToQueueNext(it) }
                                Toast.makeText(context, "已将 ${selectedFiles.size} 首歌曲添加到播放队列", Toast.LENGTH_SHORT).show()
                                selectMode = false
                                selectedFiles = emptySet()
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.QueueMusic,
                            contentDescription = "下一首播放",
                            tint = if (hasSelection) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "下一首播放",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }

                    // 2. 收藏到歌单
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) {
                                scope.launch(Dispatchers.IO) {
                                    val allPls = collectionDao.getAllUserPlaylists()
                                    movePlaylists = allPls
                                    withContext(Dispatchers.Main) { showMoveSheet = true }
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.LibraryMusic,
                            contentDescription = "收藏到歌单",
                            tint = if (hasSelection) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "收藏到歌单",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }
                }
            }
        }

        // 批量收藏到自建歌单半屏 Sheet
        if (showMoveSheet) {
            ModalBottomSheet(
                onDismissRequest = { showMoveSheet = false },
                containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "收藏 ${selectedFiles.size} 首歌曲至歌单",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(16.dp))

                    if (movePlaylists.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("暂无可用歌单，请先在「我的」中新建歌单", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(LxSpacing.s)
                        ) {
                            itemsIndexed(movePlaylists, key = { _, pl -> pl.id }) { _, pl ->
                                LxPressSurface(
                                    onClick = {
                                        val count = selectedFiles.size
                                        scope.launch(Dispatchers.IO) {
                                            val selectedSongsList = songs.filter { it.filePath in selectedFiles }
                                            selectedSongsList.forEach { songItem ->
                                                val filePath = songItem.filePath
                                                if (!collectionDao.isSongInPlaylist(pl.id, filePath)) {
                                                    val parts = filePath.split("|")
                                                    val hash = parts.getOrElse(0) { "" }
                                                    val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
                                                    collectionDao.addSongToPlaylist(
                                                        PlaylistSongCrossRef(
                                                            playlistId = pl.id,
                                                            songFilePath = filePath,
                                                            title = songItem.title,
                                                            artist = songItem.artist,
                                                            albumArtUri = songItem.albumArtUri,
                                                            duration = songItem.duration,
                                                            hash = hash,
                                                            audioId = audioId,
                                                            albumId = songItem.albumId,
                                                            mixsongid = songItem.mixsongid
                                                        )
                                                    )
                                                }
                                            }
                                            withContext(Dispatchers.Main) {
                                                selectMode = false
                                                selectedFiles = emptySet()
                                                showMoveSheet = false
                                                Toast.makeText(context, "已收藏 $count 首歌曲到「${pl.name}」", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = LxRadius.lg,
                                    color = MaterialTheme.colorScheme.surfaceContainerLow
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = LxIcons.LibraryMusic,
                                            contentDescription = null,
                                            modifier = Modifier.size(24.dp),
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(14.dp))
                                        Text(
                                            text = pl.name,
                                            modifier = Modifier.weight(1f),
                                            style = MaterialTheme.typography.bodyLarge,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Icon(
                                            imageVector = LxIcons.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

// ==================== 收藏 / 自建歌单详情页 ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun CollectionDetailPage(
    type: String,          // "favorites" 或 "playlist" 或 "liked"
    playlistId: Long = 0,
    onBack: () -> Unit,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onLocateReady: (() -> Unit) -> Unit = {},
    onPlayAllReady: (() -> Unit) -> Unit = {},
    onHeaderCollapsedChange: (Boolean) -> Unit = {},
    onBatchManageReady: ((() -> Unit)?) -> Unit = {},
    onMenuReady: (() -> Unit) -> Unit = {},
    onAddToQueueNext: (SongInfo) -> Unit = {},
    onSelectionModeChange: (Boolean) -> Unit = {},
    backdrop: com.kyant.backdrop.Backdrop? = null,
    liquidGlass: Boolean = false,
    hasCustomWallpaper: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    val prefs = remember { context.getSharedPreferences("rank_cache", android.content.Context.MODE_PRIVATE) }
    var showRankNumbers by remember { mutableStateOf(prefs.getBoolean("show_rank_numbers", true)) }
    val favPrefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val kugouOfficialOn = remember { favPrefs.getBoolean("favorite_to_kugou", true) }
    val favoriteSyncLocalOn = remember { favPrefs.getBoolean("favorite_sync_local", false) }
    val kugouLikedHashes by KuGouLibrary.likedHashes.collectAsState()
    val kugouPendingHashes by KuGouLibrary.pendingHashes.collectAsState()
    val kugouUid = remember { KuGouApi.userid.toLongOrNull() ?: 0L }
    val songs = remember { mutableStateListOf<SongInfo>() }
    var isLoading by remember { mutableStateOf(true) }
    var totalSongs by remember { mutableIntStateOf(0) }
    var playlistName by remember { mutableStateOf(if (type == "favorites") "本地收藏" else if (type == "liked") "我喜欢的" else "自建歌单") }

    // 选中模式状态
    var selectMode by remember { mutableStateOf(false) }
    var selectedFiles by remember { mutableStateOf<Set<String>>(emptySet()) }
    LaunchedEffect(songs.size, selectMode) {
        if (songs.isEmpty()) {
            onBatchManageReady(null)
        } else {
            onBatchManageReady {
                if (selectMode) {
                    selectMode = false
                    selectedFiles = emptySet()
                } else {
                    selectMode = true
                }
            }
        }
    }
    var showMoveSheet by remember { mutableStateOf(false) }
    var menuSong by remember { mutableStateOf<SongInfo?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var movePlaylists by remember { mutableStateOf<List<UserPlaylistEntity>>(emptyList()) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameInput by remember { mutableStateOf("") }
    var showPlaylistMenuSheet by remember { mutableStateOf(false) }
    var showCoverPickerSheet by remember { mutableStateOf(false) }
    var playlistCoverUrl by remember { mutableStateOf<String?>(null) }

    // 通知外部多选状态变化（用于隐藏底部 MiniPlayer 播放条，避免遮挡底部操作栏）
    LaunchedEffect(selectMode) {
        onSelectionModeChange(selectMode)
    }
    DisposableEffect(Unit) {
        onDispose {
            onSelectionModeChange(false)
        }
    }

    // 拦截返回键：多选模式下按返回键退出多选模式
    BackHandler(enabled = selectMode) {
        selectMode = false
        selectedFiles = emptySet()
    }

    suspend fun reloadSongs() {
        if (type == "favorites") {
            playlistName = "本地收藏"
            val collected = collectionDao.getAllCollectedSongs()
            val mapped = collected.map { entity ->
                SongInfo(
                    title = entity.title, artist = entity.artist,
                    // 在线平台歌曲/本地文件直接还原路径（酷狗歌曲为 hash|audioId）；兼容旧版 "/path|0"
                    filePath = when {
                        entity.filePath.contains("://") || entity.filePath.startsWith("/") -> entity.filePath
                        entity.hash.startsWith("/") -> entity.hash
                        else -> "${entity.hash}|${entity.audioId}"
                    },
                    albumArtUri = entity.albumArtUri, duration = entity.duration,
                    albumId = entity.albumId, mixsongid = entity.mixsongid
                )
            }
            val firstCover = mapped.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
            withContext(Dispatchers.Main) {
                playlistCoverUrl = firstCover
                songs.clear(); songs.addAll(mapped); totalSongs = mapped.size
            }
        } else if (type == "liked") {
            playlistName = "我喜欢的"
            val likedSongs = collectionDao.getAllLikedSongs()
            val localMapped = likedSongs.map { entity ->
                SongInfo(
                    title = entity.title, artist = entity.artist,
                    // 在线平台歌曲/本地文件直接还原路径（酷狗歌曲为 hash|audioId）；兼容旧版 "/path|0"
                    filePath = when {
                        entity.filePath.contains("://") || entity.filePath.startsWith("/") -> entity.filePath
                        entity.hash.startsWith("/") -> entity.hash
                        else -> "${entity.hash}|${entity.audioId}"
                    },
                    albumArtUri = entity.albumArtUri, duration = entity.duration,
                    albumId = entity.albumId, mixsongid = entity.mixsongid
                )
            }

            // 官方模式：以酷狗官方「喜欢」歌单为准，并用最近成功写入的临时记录补齐读端延迟
            val merged = if (kugouOfficialOn) {
                if (kugouUid > 0L) {
                    KuGouLibrary.prime(context, kugouUid)
                    KuGouLibrary.ensureLoaded(context, kugouUid)
                }
                val official = KuGouApi.fetchKugouLikeSongs()
                KuGouLibrary.applyRecentOps(official)
            } else {
                localMapped
            }
            val firstCover = merged.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
            withContext(Dispatchers.Main) {
                playlistCoverUrl = firstCover
                songs.clear(); songs.addAll(merged); totalSongs = merged.size
            }
            KuGouApi.recordLikedCount(merged.size)
        } else {
            val pl = collectionDao.getAllUserPlaylists().firstOrNull { it.id == playlistId }
            val resolvedName = pl?.name ?: "自建歌单"
            val playlistSongs = collectionDao.getPlaylistSongs(playlistId)
            val mapped = playlistSongs.map { it.toSongInfo() }
            val firstCover = mapped.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
            withContext(Dispatchers.Main) {
                playlistName = resolvedName
                playlistCoverUrl = pl?.coverUrl ?: firstCover
                songs.clear(); songs.addAll(mapped); totalSongs = mapped.size
            }
        }
    }

    LaunchedEffect(type, playlistId) {
        isLoading = true
        scope.launch(Dispatchers.IO) {
            reloadSongs()
            withContext(Dispatchers.Main) {
                isLoading = false
            }
        }
    }

    // 官方模式：在「我喜欢的」页里取消/新增喜欢时，列表跟随乐观状态即时移除/追加
    LaunchedEffect(type, kugouLikedHashes, kugouPendingHashes) {
        if (type != "liked" || !kugouOfficialOn || isLoading) return@LaunchedEffect
        if (kugouLikedHashes.isEmpty()) return@LaunchedEffect
        val filtered = songs.filter { s ->
            val h = KuGouApi.normalizedHash(s.filePath)
            h in kugouLikedHashes || h in kugouPendingHashes
        }
        if (filtered.size != songs.size) {
            songs.clear(); songs.addAll(filtered); totalSongs = filtered.size
        }
        // 补上刚在播放器/别处喜欢、但官方读端还没同步到的歌
        val existing = songs.mapTo(HashSet()) { KuGouApi.normalizedHash(it.filePath) }
        val toAdd = KuGouLibrary.recentLikedSongsSnapshot().filter {
            val h = KuGouApi.normalizedHash(it.filePath)
            h in kugouLikedHashes && h !in existing
        }
        if (toAdd.isNotEmpty()) {
            songs.addAll(0, toAdd)
            totalSongs = songs.size
        }
    }

    val listState = rememberLazyListState()

    // 定位当前播放（支持 exact filePath 与 hash 双重匹配，准确计算 LazyColumn 索引）
    fun locateToCurrentSong() {
        val targetPath = currentPlayingPath
        if (targetPath.isNullOrBlank()) {
            Toast.makeText(context, "当前没有正在播放的歌曲", Toast.LENGTH_SHORT).show()
            return
        }
        val targetHash = targetPath.substringBefore("|").uppercase()
        val targetIdx = songs.indexOfFirst {
            it.filePath == targetPath || (targetHash.isNotBlank() && it.filePath.substringBefore("|").uppercase() == targetHash)
        }
        if (targetIdx >= 0) {
            scope.launch {
                // index 0 为歌单头部信息（单曲 targetIdx 对应项为 targetIdx + 1）
                listState.animateScrollToItem((targetIdx + 1).coerceAtLeast(0))
            }
            Toast.makeText(context, "已定位到第 ${targetIdx + 1} 首歌曲", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "当前播放歌曲不在本列表中", Toast.LENGTH_SHORT).show()
        }
    }
    LaunchedEffect(songs.size, currentPlayingPath) {
        onLocateReady { locateToCurrentSong() }
    }

    fun playAll(shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        onPlaySong(if (shuffle) songs.toList().shuffled() else songs.toList(), 0)
    }
    LaunchedEffect(type, playlistId, songs.size) { onPlayAllReady { playAll() } }

    // 头部随列表滚走；滚出后顶栏接管标题与播放键
    val headerCollapsed by remember {
        derivedStateOf {
            selectMode || (songs.isNotEmpty() && listState.firstVisibleItemIndex > 0)
        }
    }
    LaunchedEffect(headerCollapsed) { onHeaderCollapsedChange(headerCollapsed) }

    LaunchedEffect(type, playlistId, playlistName) {
        if (type == "playlist") {
            onMenuReady {
                showPlaylistMenuSheet = true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (songs.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = if (type == "liked" || type == "favorites") LxIcons.Favorite else LxIcons.LibraryMusic,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = if (type == "favorites") "收藏列表为空" else if (type == "liked") "我喜欢的列表为空" else "歌单中暂无歌曲",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 140.dp)
            ) {
                item(key = "header") {
                    if (selectMode) {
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
                            coverUrl = if (type == "playlist") {
                                playlistCoverUrl ?: songs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri ?: ""
                            } else {
                                songs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri ?: ""
                            },
                            title = playlistName,
                            subtitle = null,
                            meta = "共 ${if (totalSongs > 0) totalSongs else songs.size} 首歌曲",
                            playAllEnabled = songs.isNotEmpty(),
                            onPlayAll = { playAll() },
                            onShufflePlay = { playAll(shuffle = true) },
                            songs = songs,
                            onPlaySong = onPlaySong,
                            currentPlayingPath = currentPlayingPath,
                            collectionKey = playlistName,
                            showRankNumbers = showRankNumbers,
                            onToggleRankNumbers = {
                                showRankNumbers = !showRankNumbers
                                prefs.edit().putBoolean("show_rank_numbers", showRankNumbers).apply()
                            },
                            backdrop = backdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = hasCustomWallpaper,
                            fallbackIcon = if (type == "liked" || type == "favorites") LxIcons.Favorite else LxIcons.LibraryMusic,
                            fallbackIconTint = if (type == "liked") Color(0xFFE57373) else MaterialTheme.colorScheme.primary,
                        )
                    }
                }
                itemsIndexed(songs, key = { _, song -> song.filePath }) { index, song ->
                    val isSelected = song.filePath in selectedFiles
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
                                onPlaySong(songs.toList(), index)
                            }
                        },
                        onLongClick = {
                            if (!selectMode) {
                                selectMode = true
                                selectedFiles = setOf(song.filePath)
                            }
                        },
                        onMenuClick = if (!selectMode) { { menuSong = song } } else null
                    )
                }
            }
        }

        CollectionScrollToTopButton(listState = listState, visible = !selectMode)

        // 底部悬浮批量操作栏（多选模式下显示）
        AnimatedVisibility(
            visible = selectMode,
            enter = slideInVertically(tween(250)) { it } + fadeIn(tween(250)),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            val hasSelection = selectedFiles.isNotEmpty()
            Surface(
                shape = LxRadius.xxl,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                tonalElevation = 6.dp,
                shadowElevation = 8.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1. 下一首播放
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) {
                                val selectedSongs = songs.filter { it.filePath in selectedFiles }
                                selectedSongs.forEach { onAddToQueueNext(it) }
                                Toast.makeText(context, "已将 ${selectedFiles.size} 首歌曲添加到播放队列", Toast.LENGTH_SHORT).show()
                                selectMode = false
                                selectedFiles = emptySet()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.QueueMusic,
                            contentDescription = "下一首播放",
                            tint = if (hasSelection) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "下一首播放",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }

                    // 2. 移动到 / 添加到歌单
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) {
                                scope.launch(Dispatchers.IO) {
                                    val allPls = collectionDao.getAllUserPlaylists()
                                    movePlaylists = if (type == "playlist") allPls.filter { it.id != playlistId } else allPls
                                    withContext(Dispatchers.Main) { showMoveSheet = true }
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.LibraryMusic,
                            contentDescription = "移动到歌单",
                            tint = if (hasSelection) MaterialTheme.colorScheme.primary
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (type == "playlist") "移动到歌单" else "添加到歌单",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.onSurface
                                   else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        )
                    }

                    // 3. 删除 / 移除
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .clip(LxRadius.md)
                            .lxClickable(enabled = hasSelection) { showDeleteConfirm = true }
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = LxIcons.Delete,
                            contentDescription = "删除",
                            tint = if (hasSelection) MaterialTheme.colorScheme.error
                                   else MaterialTheme.colorScheme.error.copy(alpha = 0.38f),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (hasSelection) "删除 (${selectedFiles.size})" else "删除",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (hasSelection) MaterialTheme.colorScheme.error
                                   else MaterialTheme.colorScheme.error.copy(alpha = 0.38f)
                        )
                    }
                }
            }
        }
    }

    // 单曲更多菜单
    menuSong?.let { menuSongItem ->
        ModalBottomSheet(
            onDismissRequest = { menuSong = null },
            containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
        ) {
            SongContextMenuActions(
                song = menuSongItem,
                onDismiss = { menuSong = null },
                onAddToQueueNext = { onAddToQueueNext(menuSongItem) },
                onRemoveFromPlaylist = {
                    val target = menuSongItem
                    scope.launch(Dispatchers.IO) {
                        when (type) {
                            "favorites" -> collectionDao.deleteCollectedSong(target.filePath)
                            "liked" -> {
                                collectionDao.deleteLikedSong(target.filePath)
                                if (favoriteSyncLocalOn) collectionDao.deleteCollectedSong(target.filePath)
                                if (kugouOfficialOn && kugouUid > 0L) {
                                    runCatching { KuGouLibrary.setLiked(context, kugouUid, target, false) }
                                }
                            }
                            else -> collectionDao.removeSongFromPlaylist(playlistId, target.filePath)
                        }
                        reloadSongs()
                        withContext(Dispatchers.Main) {
                            Toast.makeText(context, "已移除「${target.title}」", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            )
        }
    }

    // 批量删除确认对话框
    if (showDeleteConfirm) {
        LxAlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = {
                Text("确认移除歌曲", fontWeight = FontWeight.Bold)
            },
            text = {
                Text("确定要将选中的 ${selectedFiles.size} 首歌曲从「$playlistName」中移除吗？")
            },
            confirmButton = {
                LxButton(
                    onClick = {
                        val count = selectedFiles.size
                        scope.launch(Dispatchers.IO) {
                            if (type == "favorites") {
                                selectedFiles.forEach { collectionDao.deleteCollectedSong(it) }
                            } else if (type == "liked") {
                                selectedFiles.forEach { fp ->
                                    collectionDao.deleteLikedSong(fp)
                                    if (favoriteSyncLocalOn) collectionDao.deleteCollectedSong(fp)
                                    val s = songs.firstOrNull { it.filePath == fp }
                                    if (s != null && kugouOfficialOn && kugouUid > 0L) {
                                        runCatching { KuGouLibrary.setLiked(context, kugouUid, s, false) }
                                    }
                                }
                            } else {
                                selectedFiles.forEach { collectionDao.removeSongFromPlaylist(playlistId, it) }
                            }
                            reloadSongs()
                            withContext(Dispatchers.Main) {
                                selectMode = false
                                selectedFiles = emptySet()
                                showDeleteConfirm = false
                                Toast.makeText(context, "已成功移除 $count 首歌曲", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("确认移除")
                }
            },
            dismissButton = {
                LxTextButton(onClick = { showDeleteConfirm = false }) {
                    Text("取消")
                }
            }
        )
    }

    // 移动 / 添加到歌单半屏 Sheet
    if (showMoveSheet) {
        ModalBottomSheet(
            onDismissRequest = { showMoveSheet = false },
            containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = if (type == "playlist") "移动 ${selectedFiles.size} 首歌曲至歌单" else "添加 ${selectedFiles.size} 首歌曲至歌单",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(16.dp))

                if (movePlaylists.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("暂无其他可用歌单", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(LxSpacing.s)
                    ) {
                        itemsIndexed(movePlaylists, key = { _, pl -> pl.id }) { _, pl ->
                            LxPressSurface(
                                onClick = {
                                    val count = selectedFiles.size
                                    scope.launch(Dispatchers.IO) {
                                        val selectedSongsList = songs.filter { it.filePath in selectedFiles }
                                        selectedSongsList.forEach { songItem ->
                                            val filePath = songItem.filePath
                                            if (!collectionDao.isSongInPlaylist(pl.id, filePath)) {
                                                val parts = filePath.split("|")
                                                val hash = parts.getOrElse(0) { "" }
                                                val audioId = parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
                                                collectionDao.addSongToPlaylist(
                                                    PlaylistSongCrossRef(
                                                        playlistId = pl.id,
                                                        songFilePath = filePath,
                                                        title = songItem.title,
                                                        artist = songItem.artist,
                                                        albumArtUri = songItem.albumArtUri,
                                                        duration = songItem.duration,
                                                        hash = hash,
                                                        audioId = audioId,
                                                        albumId = songItem.albumId,
                                                        mixsongid = songItem.mixsongid
                                                    )
                                                )
                                            }
                                            // 如果是从自建歌单中"移动"，从当前歌单移除
                                            if (type == "playlist") {
                                                collectionDao.removeSongFromPlaylist(playlistId, filePath)
                                            }
                                        }
                                        if (type == "playlist") {
                                            reloadSongs()
                                        }
                                        withContext(Dispatchers.Main) {
                                            selectMode = false
                                            selectedFiles = emptySet()
                                            showMoveSheet = false
                                            val actionName = if (type == "playlist") "已移动" else "已添加"
                                            Toast.makeText(context, "$actionName $count 首歌曲到「${pl.name}」", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = LxRadius.lg,
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = LxIcons.LibraryMusic,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Text(
                                        text = pl.name,
                                        modifier = Modifier.weight(1f),
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Icon(
                                        imageVector = LxIcons.ChevronRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(32.dp))
            }
        }
    }

    // 重命名歌单弹窗
    if (showRenameDialog) {
        LxAlertDialog(
            onDismissRequest = { showRenameDialog = false },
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
                    onClick = {
                        val trimmed = renameInput.trim()
                        if (trimmed.isNotBlank()) {
                            scope.launch(Dispatchers.IO) {
                                collectionDao.renamePlaylist(playlistId, trimmed)
                                withContext(Dispatchers.Main) {
                                    playlistName = trimmed
                                    showRenameDialog = false
                                    Toast.makeText(context, "歌单已重命名为「$trimmed」", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = renameInput.trim().isNotBlank()
                ) {
                    Text("确定")
                }
            },
            dismissButton = {
                LxTextButton(onClick = { showRenameDialog = false }) {
                    Text("取消")
                }
            }
        )
    }

    // 歌单右上角更多操作半屏菜单（重命名、设置封面）
    if (showPlaylistMenuSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPlaylistMenuSheet = false },
            containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                // 歌单预览信息条
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(52.dp),
                        shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp),
                        color = com.example.lxmusic.ui.design.LxTheme.colors.surfaceMuted
                    ) {
                        val displayCover = playlistCoverUrl ?: songs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri
                        if (!displayCover.isNullOrBlank()) {
                            AsyncImage(
                                model = displayCover,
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
                            text = playlistName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = "$totalSongs 首歌曲",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                // 选项 1：重命名
                LxPressSurface(
                    onClick = {
                        showPlaylistMenuSheet = false
                        renameInput = playlistName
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
                                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                                .background(com.example.lxmusic.ui.design.LxTheme.colors.accentSoft),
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

                // 选项 2：设置歌单封面图片
                LxPressSurface(
                    onClick = {
                        showPlaylistMenuSheet = false
                        showCoverPickerSheet = true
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
                                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LxIcons.Image,
                                contentDescription = "设置歌单封面图片",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "设置歌单封面图片",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "选择歌曲专辑图片设为封面（默认第 1 首歌封面）",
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

                Spacer(Modifier.height(28.dp))
            }
        }
    }

    // 设置歌单封面半屏面板
    if (showCoverPickerSheet) {
        val songsWithCover = remember(songs.toList()) {
            songs.filter { !it.albumArtUri.isNullOrBlank() }
                .distinctBy { it.albumArtUri }
        }
        val defaultCover = songs.firstOrNull { !it.albumArtUri.isNullOrBlank() }?.albumArtUri

        ModalBottomSheet(
            onDismissRequest = { showCoverPickerSheet = false },
            containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "设置歌单封面",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "点击选择本歌单中的任意歌曲专辑图片作为封面",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(16.dp))

                // 默认/重置选项
                LxPressSurface(
                    onClick = {
                        scope.launch(Dispatchers.IO) {
                            collectionDao.updatePlaylistCover(playlistId, null)
                            withContext(Dispatchers.Main) {
                                playlistCoverUrl = defaultCover
                                showCoverPickerSheet = false
                                Toast.makeText(context, "已恢复为默认封面（第 1 首歌封面）", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = LxRadius.md,
                    color = if (playlistCoverUrl == null || playlistCoverUrl == defaultCover) com.example.lxmusic.ui.design.LxTheme.colors.accentSoft else com.example.lxmusic.ui.design.LxTheme.colors.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = LxIcons.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(24.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "默认封面（第 1 首歌封面）",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "自动跟随歌单首首歌的专辑封面更新",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (playlistCoverUrl == null || playlistCoverUrl == defaultCover) {
                            Icon(
                                imageVector = LxIcons.Check,
                                contentDescription = "当前选中",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))

                if (songsWithCover.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("歌单内暂无可用的歌曲专辑封面", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    Text(
                        text = "本歌单歌曲封面 (${songsWithCover.size} 张)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 340.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                    ) {
                        items(songsWithCover.size, key = { songsWithCover[it].filePath }) { idx ->
                            val songItem = songsWithCover[idx]
                            val isSelected = playlistCoverUrl == songItem.albumArtUri
                            LxPressSurface(
                                onClick = {
                                    val newCover = songItem.albumArtUri
                                    scope.launch(Dispatchers.IO) {
                                        collectionDao.updatePlaylistCover(playlistId, newCover)
                                        withContext(Dispatchers.Main) {
                                            playlistCoverUrl = newCover
                                            showCoverPickerSheet = false
                                            Toast.makeText(context, "歌单封面已设置", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                shape = LxRadius.md,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier.aspectRatio(1f)
                            ) {
                                Box(modifier = Modifier.fillMaxSize()) {
                                    AsyncImage(
                                        model = songItem.albumArtUri,
                                        contentDescription = songItem.title,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                    if (isSelected) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(6.dp)
                                                .size(22.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = LxIcons.Check,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
