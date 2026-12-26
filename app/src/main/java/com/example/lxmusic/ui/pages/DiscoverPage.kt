package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxDropdownMenuItem
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.LxButton
import com.example.lxmusic.ui.design.LxPressSurface
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.BffApi
import com.example.lxmusic.fetchIpZoneBatch
import com.example.lxmusic.RankItem
import com.example.lxmusic.RankSongBrief
import com.example.lxmusic.SearchPlaylistItem
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.data.search.PublicPlaylistProviders
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.HapticFeedbackEffect
import com.example.lxmusic.ui.components.SongContextMenuActions
import com.example.lxmusic.ui.components.performHapticFeedback
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

private fun formatPlayTimes(times: Long): String {
    return when {
        times >= 100_000_000 -> String.format(Locale.US, "%.1f亿", times / 100_000_000.0)
        times >= 10_000 -> String.format(Locale.US, "%.1f万", times / 10_000.0)
        else -> times.toString()
    }
}

// 发现页顶部子 Tab 选中位置（内存级：切到底部其他页面再回来保留，
// 只有进程销毁/退出软件重进才重置为 0，与首页翻页进度同一套路）
private var discoverSubTabIndex = 0

// 发现页统一平台（排行榜/歌单/专区共用，固定在顶部选栏左侧）
internal var discoverPlatform by mutableStateOf("kg")

// 排行榜各平台/列数组合的滚动位置（离开页面/进榜单详情/切换列数再返回时保持）
// key = "platform|columns"，value = (firstVisibleItemIndex, firstVisibleItemScrollOffset)
private val discoverRankScrollState = mutableMapOf<String, Pair<Int, Int>>()
private val discoverRankCache = mutableMapOf<String, List<RankItem>>()

// 专区缓存/滚动位置
private val discoverZoneCache = mutableMapOf<String, List<com.example.lxmusic.data.search.PublicZoneProviders.ZoneCategory>>()
private val discoverZoneCoverCache = mutableStateMapOf<String, String>()
private val discoverZoneScrollIndex = mutableMapOf<String, Int>()

/**
 * 发现主页面：顶部支持子 Tab 切换（【推荐】与【排行榜】等）
 * 支持点击顶部 Tab 切换与左右滑动手势（HorizontalPager）平滑过渡
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun DiscoverPage(
    onRankClick: (RankItem) -> Unit,
    onPlaySong: ((List<SongInfo>, Int) -> Unit)? = null,
    onPlaylistClick: ((SearchPlaylistItem) -> Unit)? = null,
    onPublicPlaylistClick: ((PublicPlaylistProviders.PublicPlaylist) -> Unit)? = null,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onAddToQueueNext: ((SongInfo) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    recommendListState: LazyListState = rememberLazyListState(),
    // 未激活模式隐藏乐库（需要在线服务）；排行榜/歌单/专区走公开接口，保留
    showYueku: Boolean = true,
    // 顶栏内容高度（不含状态栏）：现代主题 54dp / 原生主题 64dp，与首页、我的保持一致
    topBarContentHeight: Dp = 54.dp,
    // 现代主题：内容按首页胶囊的 42dp 轨道垂直居中；原生主题：按 TopAppBar 中心居中
    modernTopBar: Boolean = true,
    // 底部 tab 切换动画是否已经结束。只有「已经有内容可显示」的后台网络刷新会等这个信号：
    // 响应回来会整列表重组 + 批量加载封面，正落在动画中间要顶掉几帧。
    // 缓存读取和各子页的首次加载**不排队**（那些都在 IO 线程），
    // 排队只会让点「发现」比点「首页」慢半拍。
    contentReady: Boolean = true
) {
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val settingsRepo = remember(context) { SettingsRepository.get(context) }
    val rankColumns = settingsRepo.discoverRankColumns
    val tabs = if (showYueku) {
        listOf(
            DiscoverSubTab("排行榜", LxIcons.Leaderboard),
            DiscoverSubTab("歌单", LxIcons.List),
            DiscoverSubTab("专区", LxIcons.GridView),
            DiscoverSubTab("乐库", LxIcons.LibraryMusic)
        )
    } else {
        listOf(
            DiscoverSubTab("排行榜", LxIcons.Leaderboard),
            DiscoverSubTab("歌单", LxIcons.List),
            DiscoverSubTab("专区", LxIcons.GridView)
        )
    }
    val pagerState = rememberPagerState(
        initialPage = discoverSubTabIndex.coerceIn(0, tabs.size - 1)
    ) { tabs.size }
    // 滑动/点击后实时存档：切到底部其他 tab 导致本组合销毁，下次重建直接恢复
    LaunchedEffect(pagerState.currentPage) {
        discoverSubTabIndex = pagerState.currentPage
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 顶部 Tab 切换栏
        DiscoverTopTabBar(
            tabs = tabs,
            selectedIndex = pagerState.currentPage,
            onTabSelected = { index ->
                scope.launch {
                    pagerState.animateScrollToPage(index)
                }
            },
            contentHeight = topBarContentHeight,
            modernTopBar = modernTopBar,
            rankColumns = rankColumns,
            onCycleRankColumns = {
                settingsRepo.discoverRankColumns = if (rankColumns >= 3) 1 else rankColumns + 1
            }
        )

        // 子页面内容 Pager：只让「当前页 + 相邻各 1 页」常驻组合。
        // 原先 beyondViewportPageCount = tabs.size - 1 会让 4 个子页在进场的同一帧里全部组合，
        // 每个子页都带独立的 LazyColumn/Grid + 首次加载，正好压在切 tab 动画的起手帧上 → 掉帧。
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1
        ) { page ->
            when (page) {
                0 -> {
                    // 排行榜子页面（原封不动保留原逻辑）
                    RankTabContent(
                        onRankClick = onRankClick,
                        listState = listState,
                        contentReady = contentReady,
                        columns = rankColumns
                    )
                }
                1 -> {
                    // 歌单子页面（各平台推荐歌单广场）
                    PlaylistTabContent(
                        onOpenPlaylist = { playlist -> onPublicPlaylistClick?.invoke(playlist) }
                    )
                }
                2 -> {
                    // 专区子页面（多平台分类，点播随机 50 首）
                    JingxuanTabContent(
                        onPlaySong = onPlaySong,
                        currentPlayingPath = currentPlayingPath,
                        onAddToQueueNext = onAddToQueueNext
                    )
                }
                else -> {
                    // 乐库子页面（仅激活模式存在；酷狗语种/风格：推荐歌单 + 单曲推荐 50 首）
                    if (showYueku) {
                        YuekuTabContent(
                            onOpenPlaylist = { playlist -> onPublicPlaylistClick?.invoke(playlist) },
                            onPlaySong = onPlaySong,
                            currentPlayingPath = currentPlayingPath,
                            isPlaying = isPlaying
                        )
                    } else {
                        JingxuanTabContent(
                            onPlaySong = onPlaySong,
                            currentPlayingPath = currentPlayingPath,
                            onAddToQueueNext = onAddToQueueNext
                        )
                    }
                }
            }
        }
    }
}

private data class DiscoverSubTab(
    val title: String,
    val icon: ImageVector
)

/**
 * 发现页顶部：左侧固定平台切换 + 右侧文字选栏（选中下划线，无点击水波纹）
 */
@Composable
private fun DiscoverTopTabBar(
    tabs: List<DiscoverSubTab>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    contentHeight: Dp,
    modernTopBar: Boolean,
    rankColumns: Int = 1,
    onCycleRankColumns: () -> Unit = {}
) {
    val platforms = listOf(
        "kg" to "酷狗",
        "wy" to "网易云",
        "tx" to "QQ音乐"
    )
    val context = androidx.compose.ui.platform.LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    // 乐库页是酷狗专属数据，平台切换没有意义：该页隐藏左侧平台胶囊
    val showPlatform = tabs.getOrNull(selectedIndex)?.title != "乐库"
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    // 现代主题：与首页胶囊同一 42dp 轨道（顶 3dp / 底 6dp）；原生主题：对齐 TopAppBar 中心
    val rowTopPadding = if (modernTopBar) statusBarTop + 3.dp else statusBarTop + 11.dp

    // 与首页/我的顶栏总高一致（状态栏 + contentHeight），三个顶层页面切换时顶栏不跳变。
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(statusBarTop + contentHeight)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = rowTopPadding)
                .height(42.dp)
                .padding(start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 左侧：子 tab 选栏（左对齐；可横向滚动，平台切换按钮固定在右侧不参与滚动）
            // 指示条改为"整条滑动"的胶囊：跟随选中项平移，宽度按各 tab 宽度自适应。
            val tabDensity = LocalDensity.current
            val tabBounds = remember { mutableStateMapOf<Int, Rect>() }
            val selectedBounds = tabBounds[selectedIndex]
            val indicatorHeightPx = with(tabDensity) { 4.dp.toPx() }
            // 目标：水平居中于选中 tab，宽度取 tab 宽的一半并夹在 18~40dp
            val targetCenter = selectedBounds?.let { it.left + it.width / 2f } ?: 0f
            val targetWidth = selectedBounds?.let {
                (it.width * 0.5f).coerceIn(
                    with(tabDensity) { 18.dp.toPx() },
                    with(tabDensity) { 40.dp.toPx() }
                )
            } ?: 0f
            val indicatorCenter by animateFloatAsState(
                targetValue = targetCenter,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 520f),
                label = "tab_indicator_center"
            )
            val indicatorWidth by animateFloatAsState(
                targetValue = targetWidth,
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 620f),
                label = "tab_indicator_width"
            )
            Box(modifier = Modifier.weight(1f)) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(tabs.size) { index ->
                        val tab = tabs[index]
                        val isSelected = selectedIndex == index
                        val textColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onSurface
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            animationSpec = tween(200),
                            label = "tab_text"
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .onGloballyPositioned { coordinates ->
                                    tabBounds[index] = Rect(
                                        left = coordinates.positionInParent().x,
                                        top = coordinates.positionInParent().y,
                                        right = coordinates.positionInParent().x +
                                            coordinates.size.width,
                                        bottom = coordinates.positionInParent().y +
                                            coordinates.size.height
                                    )
                                }
                                .lxClickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { onTabSelected(index) }
                                .padding(vertical = 6.dp)
                        ) {
                            Text(
                                text = tab.title,
                                fontSize = 15.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor
                            )
                            // 占位：保持原来的行高（指示条已经移到外层统一绘制）
                            Spacer(modifier = Modifier.height(5.dp + 4.dp))
                        }
                    }
                }
                if (selectedBounds != null) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .offset {
                                IntOffset(
                                    (indicatorCenter - indicatorWidth / 2f).roundToInt(),
                                    -(with(tabDensity) { 2.dp.toPx() }).roundToInt()
                                )
                            }
                            .width(with(tabDensity) { indicatorWidth.toDp() })
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }

            // 右侧：排行榜列数切换键（仅排行榜子页显示，1→2→3 循环；与首页 42dp 圆钮同尺寸）
            if (selectedIndex == 0) {
                val context = LocalContext.current
                Spacer(modifier = Modifier.width(LxSpacing.s))
                LxPressSurface(
                    onClick = {
                        context.performHapticFeedback(HapticFeedbackEffect.Tick)
                        val next = if (rankColumns >= 3) 1 else rankColumns + 1
                        onCycleRankColumns()
                        Toast.makeText(context, "排行榜已切换为 $next 列", Toast.LENGTH_SHORT).show()
                    },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .size(42.dp)
                        .semantics {
                            contentDescription = "切换排行榜列数，当前 $rankColumns 列"
                        }
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Crossfade(
                            targetState = rankColumns,
                            animationSpec = tween(180),
                            label = "rank_columns_icon"
                        ) { cols ->
                            // 1 列 = 横分方块（ViewAgenda）；2 列 = 窗户（Window）；3 列 = 九宫格（Apps）
                            Icon(
                                imageVector = when (cols) {
                                    1 -> LxIcons.ViewAgenda
                                    2 -> LxIcons.Window
                                    else -> LxIcons.Apps
                                },
                                contentDescription = null,
                                modifier = Modifier.size(22.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }
            }

            // 右侧：平台切换按钮（固定位置，不随选栏滚动；乐库页隐藏）
            // 与首页「顺序」胶囊一致：42dp 高胶囊 + 13sp 文字，与列数圆钮齐高
            if (showPlatform) {
                Spacer(modifier = Modifier.width(LxSpacing.s))
                Box {
                    LxPressSurface(
                        onClick = { showMenu = true },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = platforms.firstOrNull { it.first == discoverPlatform }?.second ?: "酷狗",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            Spacer(modifier = Modifier.width(LxSpacing.xxs))
                            Icon(
                                LxIcons.ArrowDropDown,
                                contentDescription = "切换平台",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false },
                        containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        platforms.forEach { (key, label) ->
                            val selected = discoverPlatform == key
                            val menuColors = com.example.lxmusic.ui.design.LxTheme.colors
                            LxDropdownMenuItem(
                                text = {
                                    Text(
                                        label,
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        color = if (selected) menuColors.accent else menuColors.textPrimary
                                    )
                                },
                                trailingIcon = {
                                    if (selected) {
                                        Icon(
                                            LxIcons.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                            tint = menuColors.accent
                                        )
                                    }
                                },
                                onClick = {
                                    showMenu = false
                                    discoverPlatform = key
                                    // 手动切换：记住选择；下次账号平台变化时会重新跟随账号平台
                                    context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
                                        .edit().putString("discover_platform", key).apply()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

// ==================== 推荐子页面 ====================

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun RecommendTabContent(
    onPlaySong: ((List<SongInfo>, Int) -> Unit)?,
    onPlaylistClick: ((SearchPlaylistItem) -> Unit)?,
    currentPlayingPath: String?,
    isPlaying: Boolean,
    onAddToQueueNext: ((SongInfo) -> Unit)?,
    listState: LazyListState
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val prefs = remember { context.getSharedPreferences("discover_recommend_cache", Context.MODE_PRIVATE) }

    var playlists by remember { mutableStateOf<List<SearchPlaylistItem>>(emptyList()) }
    var hotSongs by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf(false) }

    val styleTags = remember {
        listOf("精选", "热歌", "流行", "华语", "古风", "欧美", "民谣", "摇滚", "纯音乐", "车载DJ", "二次元")
    }
    var selectedStyle by remember { mutableStateOf("精选") }

    fun loadData(style: String = "精选") {
        isLoading = true
        loadError = false
        scope.launch(Dispatchers.IO) {
            try {
                // 1. 获取精选推荐歌单
                val playlistResp = KuGouApi.service.searchPlaylist(keywords = style, page = 1, pageSize = 10)
                val fetchedPlaylists = playlistResp.data?.lists ?: emptyList()

                // 2. 获取推荐歌曲（先根据风格搜索歌曲，为空则取飙升榜）
                var fetchedSongs: List<SongInfo> = emptyList()
                try {
                    val searchResp = KuGouApi.service.search(keywords = if (style == "精选") "热歌" else style, page = 1, pageSize = 20)
                    val rawSongs = searchResp.data?.lists ?: emptyList()
                    if (rawSongs.isNotEmpty()) {
                        fetchedSongs = rawSongs.map { s ->
                            SongInfo(
                                title = s.title,
                                artist = s.artist,
                                filePath = "${s.hash}|${s.album_audio_id}",
                                albumArtUri = s.coverUrl,
                                duration = s.Duration * 1000L
                            )
                        }
                    }
                } catch (_: Exception) {}

                if (fetchedSongs.isEmpty()) {
                    // 回退方案：获取飙升榜歌曲
                    try {
                        val rankAudio = KuGouApi.service.getRankAudio(rankId = 6666L, page = 1, pageSize = 20)
                        val rankSongs = rankAudio.data?.songlist ?: emptyList()
                        fetchedSongs = rankSongs.map { s ->
                            SongInfo(
                                title = s.title,
                                artist = s.artist,
                                filePath = "${s.hash}|${s.album_audio_id}",
                                albumArtUri = s.coverUrl,
                                duration = s.durationMs
                            )
                        }
                    } catch (_: Exception) {}
                }

                withContext(Dispatchers.Main) {
                    if (fetchedPlaylists.isNotEmpty() || fetchedSongs.isNotEmpty()) {
                        playlists = fetchedPlaylists
                        hotSongs = fetchedSongs
                        // 缓存数据
                        prefs.edit()
                            .putString("playlists_json", gson.toJson(fetchedPlaylists))
                            .putString("songs_json", gson.toJson(fetchedSongs))
                            .apply()
                    }
                    isLoading = false
                    loadError = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    if (playlists.isEmpty() && hotSongs.isEmpty()) {
                        loadError = true
                    }
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        // 先读本地缓存秒开
        val cachedPlaylists = prefs.getString("playlists_json", null)
        val cachedSongs = prefs.getString("songs_json", null)
        if (!cachedPlaylists.isNullOrBlank() || !cachedSongs.isNullOrBlank()) {
            try {
                if (!cachedPlaylists.isNullOrBlank()) {
                    val type = object : TypeToken<List<SearchPlaylistItem>>() {}.type
                    playlists = gson.fromJson(cachedPlaylists, type)
                }
                if (!cachedSongs.isNullOrBlank()) {
                    val type = object : TypeToken<List<SongInfo>>() {}.type
                    hotSongs = gson.fromJson(cachedSongs, type)
                }
                isLoading = false
            } catch (_: Exception) {}
        }
        loadData(selectedStyle)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading && playlists.isEmpty() && hotSongs.isEmpty()) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (loadError && playlists.isEmpty() && hotSongs.isEmpty()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("推荐内容加载失败，请检查网络", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(modifier = Modifier.height(LxSpacing.m))
                LxButton(onClick = { loadData(selectedStyle) }) {
                    Text("重新加载")
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 180.dp),
                verticalArrangement = Arrangement.spacedBy(LxSpacing.l)
            ) {
                // 1. 风格胶囊筛选条
                item {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(LxSpacing.s)
                    ) {
                        items(styleTags) { tag ->
                            val isTagSelected = tag == selectedStyle
                            Surface(
                                shape = LxRadius.lg,
                                color = if (isTagSelected) com.example.lxmusic.ui.design.LxTheme.colors.accentSoft
                                else com.example.lxmusic.ui.design.LxTheme.colors.surfaceMuted,
                                modifier = Modifier
                                    .clip(LxRadius.lg)
                                    .clickable {
                                        selectedStyle = tag
                                        loadData(tag)
                                    }
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        fontWeight = if (isTagSelected) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isTagSelected) com.example.lxmusic.ui.design.LxTheme.colors.accent
                                    else com.example.lxmusic.ui.design.LxTheme.colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                // 2. 热门精选歌单推荐区块
                if (playlists.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        LxIcons.Headphones,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = "精选推荐歌单",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(LxSpacing.m)
                            ) {
                                items(playlists, key = { it.specialid }) { item ->
                                    RecommendPlaylistCard(
                                        playlist = item,
                                        onClick = { onPlaylistClick?.invoke(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 3. 今日推荐 / 热门歌曲列表
                if (hotSongs.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    LxIcons.Whatshot,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = "今日歌曲速递",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            LxIconButton(
                                onClick = { loadData(selectedStyle) },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    LxIcons.Refresh,
                                    contentDescription = "换一批",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    itemsIndexed(hotSongs, key = { index, s -> s.filePath.ifEmpty { "song_$index" } }) { index, song ->
                        val isCurrent = song.filePath == currentPlayingPath
                        var showSheet by remember { mutableStateOf(false) }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                                .background(
                                    if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                    else Color.Transparent
                                )
                                .clickable { onPlaySong?.invoke(hotSongs, index) }
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // 封面
                            val coverUrl = song.albumArtUri
                            if (!coverUrl.isNullOrBlank()) {
                                val painter = rememberAsyncImagePainter(
                                    model = ImageRequest.Builder(LocalContext.current)
                                        .data(coverUrl)
                                        .memoryCacheKey(coverUrl)
                                        .crossfade(150)
                                        .size(160)
                                        .build()
                                )
                                Image(
                                    painter = painter,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(LxRadius.sm),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(LxRadius.sm)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        LxIcons.MusicNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(LxSpacing.m))

                            // 歌曲名与歌手
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = song.title,
                                    style = MaterialTheme.typography.bodyLarge.copy(
                                        fontSize = 15.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(LxSpacing.xxs))
                                Text(
                                    text = song.artist,
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // 更多操作按钮
                            LxIconButton(
                                onClick = { showSheet = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    LxIcons.MoreVert,
                                    contentDescription = "更多",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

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
                                    val sheetCoverUrl = song.albumArtUri
                                    if (!sheetCoverUrl.isNullOrBlank()) {
                                        val painter = rememberAsyncImagePainter(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(sheetCoverUrl)
                                                .memoryCacheKey(sheetCoverUrl)
                                                .crossfade(150)
                                                .size(200)
                                                .build()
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

                                SongContextMenuActions(
                                    song = song,
                                    onDismiss = { showSheet = false },
                                    onAddToQueueNext = { onAddToQueueNext?.invoke(song) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 推荐歌单卡片
 */
@Composable
private fun RecommendPlaylistCard(
    playlist: SearchPlaylistItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(120.dp)
            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .size(120.dp)
                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
        ) {
            val imgUrl = playlist.coverUrl
            if (imgUrl.isNotBlank()) {
                val painter = rememberAsyncImagePainter(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(imgUrl)
                        .memoryCacheKey(imgUrl)
                        .crossfade(150)
                        .size(240)
                        .build()
                )
                Image(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        LxIcons.MusicNote,
                        contentDescription = null,
                        modifier = Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 播放量角标
            if (!playlist.play_count.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.6f))
                            )
                        )
                        .padding(horizontal = 6.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = "▶ ${playlist.play_count}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = playlist.specialname ?: "推荐歌单",
            style = MaterialTheme.typography.bodySmall.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 16.sp
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

// ==================== 乐库 Tab 已移除（内容由精选页覆盖） ====================

/** 歌曲行（封面+歌名歌手+更多菜单，推荐/精选共用） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun YuekuSongRow(
    song: SongInfo,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onAddToQueueNext: ((SongInfo) -> Unit)?
) {
    var showSheet by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                else Color.Transparent
            )
            .clickable { onClick() }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val coverUrl = song.albumArtUri
        if (!coverUrl.isNullOrBlank()) {
            val painter = rememberAsyncImagePainter(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(coverUrl)
                    .memoryCacheKey(coverUrl)
                    .crossfade(150)
                    .size(160)
                    .build()
            )
            Image(
                painter = painter,
                contentDescription = null,
                modifier = Modifier
                    .size(46.dp)
                    .clip(LxRadius.sm),
                contentScale = ContentScale.Crop
            )
        } else {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(LxRadius.sm)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    LxIcons.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(modifier = Modifier.width(LxSpacing.m))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(LxSpacing.xxs))
            Text(
                text = song.artist,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        LxIconButton(
            onClick = { showSheet = true },
            modifier = Modifier.size(36.dp)
        ) {
            Icon(
                LxIcons.MoreVert,
                contentDescription = "更多",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }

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
                val sheetCoverUrl = song.albumArtUri
                if (!sheetCoverUrl.isNullOrBlank()) {
                    val painter = rememberAsyncImagePainter(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(sheetCoverUrl)
                            .memoryCacheKey(sheetCoverUrl)
                            .crossfade(150)
                            .size(200)
                            .build()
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
            SongContextMenuActions(
                song = song,
                onDismiss = { showSheet = false },
                onAddToQueueNext = { onAddToQueueNext?.invoke(song) }
            )
        }
    }
}

// ==================== 专区子页面（48 个编辑精选专区） ====================
// 每行一个专区（封面+名），点行或点播放键：用共用备货 helper 随机备 50 首即播。
// 游标与首页/乐库共用同一份（yueku_cache），全局轮转不重复。
// 无 ip_id 的 4 个专区（Hi-Res/青春/音乐人/热门自制）暂只支持详情页，行内提示。

private data class ZoneEntry(val name: String, val ipId: Long?, val iconUrl: String, val altZoneId: Long? = null)

private val ZONE_ENTRIES = listOf(
    ZoneEntry("DJ", 87641L, "https://imgessl.kugou.com/quickentry/20230704/20230704233204541061.jpg"),
    ZoneEntry("抖音", 88104L, "https://imgessl.kugou.com/quickentry/20230704/20230704233232980023.jpg"),
    ZoneEntry("经典老歌", 88226L, "https://imgessl.kugou.com/quickentry/20230704/20230704235426413521.jpg"),
    ZoneEntry("儿童", 87639L, "https://imgessl.kugou.com/quickentry/20230704/20230704232229905515.jpg"),
    ZoneEntry("车载", 87963L, "https://imgessl.kugou.com/quickentry/20230704/20230704232328671616.jpg"),
    ZoneEntry("纯音乐", 87747L, "https://imgessl.kugou.com/quickentry/20230704/20230704224558479280.jpg"),
    ZoneEntry("广场舞", 87992L, "https://imgessl.kugou.com/quickentry/20230704/20230704224319462864.jpg"),
    ZoneEntry("网络", 87634L, "https://imgessl.kugou.com/quickentry/20230704/20230704223003901012.jpg"),
    ZoneEntry("粤语", 87899L, "https://imgessl.kugou.com/quickentry/20230704/20230704222858744159.jpg"),
    ZoneEntry("80后", 88257L, "https://imgessl.kugou.com/quickentry/20230704/20230704222656156172.jpg"),
    ZoneEntry("90后", 88254L, "https://imgessl.kugou.com/quickentry/20230704/20230704222623938557.jpg"),
    ZoneEntry("欧美", 87780L, "https://imgessl.kugou.com/quickentry/20230704/20230704223719978571.jpg"),
    ZoneEntry("国风", 87715L, "https://imgessl.kugou.com/quickentry/20230704/20230704222315324865.jpg"),
    ZoneEntry("商铺", 87985L, "https://imgessl.kugou.com/quickentry/20230704/20230704222027689293.jpg"),
    ZoneEntry("伤感", 98934L, "https://imgessl.kugou.com/quickentry/20230704/20230704221932706154.jpg"),
    ZoneEntry("放松", 88103L, "https://imgessl.kugou.com/quickentry/20230704/20230704220928163940.jpg"),
    ZoneEntry("70后", 87977L, "https://imgessl.kugou.com/quickentry/20230704/20230704220631916317.jpg"),
    ZoneEntry("快乐", 88098L, "https://imgessl.kugou.com/quickentry/20230704/20230704220513691102.jpg"),
    ZoneEntry("睡前", 87990L, "https://imgessl.kugou.com/quickentry/20230704/20230704220413666683.jpg"),
    ZoneEntry("闽南语", 87900L, "https://imgessl.kugou.com/quickentry/20230704/20230704215606692913.jpg"),
    ZoneEntry("电音", 87746L, "https://imgessl.kugou.com/quickentry/20230704/20230704215446482578.jpg"),
    ZoneEntry("K歌必听", 87986L, "https://imgessl.kugou.com/quickentry/20230704/20230704215346999862.jpg"),
    ZoneEntry("健身", 87988L, "https://imgessl.kugou.com/quickentry/20230704/20230704221436255868.jpg"),
    ZoneEntry("影视", 88213L, "https://imgessl.kugou.com/quickentry/20230704/20230704215016764606.jpg"),
    ZoneEntry("游戏", 87952L, "https://imgessl.kugou.com/quickentry/20230704/20230704214615547779.jpg"),
    ZoneEntry("韩流", 87782L, "https://imgessl.kugou.com/quickentry/20230704/20230704213846185586.jpg"),
    ZoneEntry("咖啡馆", 87984L, "https://imgessl.kugou.com/quickentry/20230704/20230704213343318463.jpg"),
    ZoneEntry("00后", 88268L, "https://imgessl.kugou.com/quickentry/20230704/20230704212744775191.jpg"),
    ZoneEntry("解压", 88089L, "https://imgessl.kugou.com/quickentry/20230704/20230704212607857996.jpg"),
    ZoneEntry("甜蜜", 88093L, "https://imgessl.kugou.com/quickentry/20230704/20230704212112107046.jpg"),
    ZoneEntry("舞曲", 87749L, "https://imgessl.kugou.com/quickentry/20230704/20230704190657380671.jpg"),
    ZoneEntry("国语", 87898L, "https://imgessl.kugou.com/quickentry/20230704/20230704190506111298.jpg"),
    ZoneEntry("戏曲", 87964L, "https://imgessl.kugou.com/quickentry/20230704/20230704190205555372.jpg"),
    ZoneEntry("民谣", 87744L, "https://imgessl.kugou.com/quickentry/20230704/20230704175555940771.jpg"),
    ZoneEntry("流行", 87473L, "https://imgessl.kugou.com/quickentry/20230704/20230704185939164073.jpg"),
    ZoneEntry("综艺专区", 89714L, "https://imgessl.kugou.com/quickentry/20220310/20220310175729970544.jpg"),
    ZoneEntry("首发专区", 94940L, "https://imgessl.kugou.com/quickentry/20220310/20220310175942769122.jpg"),
    ZoneEntry("厂牌音乐", 91473L, "https://imgessl.kugou.com/quickentry/20221013/20221013152725767975.png"),
    ZoneEntry("情歌", 88208L, "https://imgessl.kugou.com/quickentry/20230704/20230704224425990324.jpg")
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun JingxuanTabContent(
    onPlaySong: ((List<SongInfo>, Int) -> Unit)?,
    currentPlayingPath: String?,
    onAddToQueueNext: ((SongInfo) -> Unit)?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val platform = discoverPlatform

    var categories by remember {
        mutableStateOf(discoverZoneCache[platform] ?: emptyList())
    }
    var isLoading by remember { mutableStateOf(categories.isEmpty()) }
    var loadError by remember { mutableStateOf(false) }
    var loadingKey by remember { mutableStateOf<String?>(null) }

    val perPlatformState = remember(platform) {
        LazyListState(discoverZoneScrollIndex[platform] ?: 0)
    }
    LaunchedEffect(perPlatformState, platform) {
        snapshotFlow { perPlatformState.firstVisibleItemIndex }.collect { idx ->
            discoverZoneScrollIndex[platform] = idx
        }
    }

    LaunchedEffect(platform) {
        categories = discoverZoneCache[platform] ?: emptyList()
        isLoading = categories.isEmpty()
        loadError = false
        scope.launch(Dispatchers.IO) {
            val list = runCatching {
                com.example.lxmusic.data.search.PublicZoneProviders.categories(platform)
            }.getOrElse { emptyList() }
            withContext(Dispatchers.Main) {
                if (list.isNotEmpty()) {
                    categories = list
                    discoverZoneCache[platform] = list
                    loadError = false
                } else if (categories.isEmpty()) {
                    loadError = true
                }
                isLoading = false
            }
        }
    }

    fun playZone(category: com.example.lxmusic.data.search.PublicZoneProviders.ZoneCategory) {
        if (loadingKey != null) return
        val key = "${category.platform}_${category.id}"
        loadingKey = key
        scope.launch {
            // 激活后：优先用酷狗官方编辑精选专区（ip_id）批量备货，
            // 2 页 × 30 首、游标轮转，每次点都是不同的 50 首；
            // 未激活或失败时回退到原来的“按专区名搜索随机 50 首”
            val ipId = if (category.platform == "kg" &&
                com.example.lxmusic.data.search.PublicPlaylistProviders.officialKugouAvailable()
            ) {
                ZONE_ENTRIES.firstOrNull { it.name == category.name }?.ipId
                    ?: category.id.toLongOrNull()
            } else {
                null
            }
            val officialSongs = if (ipId != null) {
                val prefs = context.getSharedPreferences("yueku_cache", Context.MODE_PRIVATE)
                runCatching {
                    com.example.lxmusic.fetchIpZoneBatch(
                        ipId = ipId,
                        pageCount = 2,
                        pageSize = 30,
                        targetCount = 50,
                        getCursor = { prefs.getInt("zone_page_$ipId", 1) },
                        setCursor = { prefs.edit().putInt("zone_page_$ipId", it).apply() }
                    )
                }.getOrNull()?.first.orEmpty()
            } else {
                emptyList()
            }
            val list = officialSongs.ifEmpty {
                runCatching {
                    com.example.lxmusic.data.search.PublicZoneProviders.randomSongs(
                        category.platform, category, 50
                    )
                }.getOrElse { emptyList() }
            }
            loadingKey = null
            if (list.isNotEmpty()) {
                onPlaySong?.invoke(list, 0)
            } else {
                android.widget.Toast.makeText(
                    context, "这个专区暂时没取到歌，换一个试试", android.widget.Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // 头部：标题 + 平台切换
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "专区",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${categories.size}个专区 · 点播随机50首",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            when {
                isLoading -> CircularWavyProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
                loadError && categories.isEmpty() -> Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("加载失败，请检查网络", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(LxSpacing.m))
                    LxButton(onClick = {
                        isLoading = true
                        loadError = false
                        scope.launch(Dispatchers.IO) {
                            val list = runCatching {
                                com.example.lxmusic.data.search.PublicZoneProviders.categories(platform)
                            }.getOrElse { emptyList() }
                            withContext(Dispatchers.Main) {
                                if (list.isNotEmpty()) {
                                    categories = list
                                    discoverZoneCache[platform] = list
                                    loadError = false
                                } else {
                                    loadError = true
                                }
                                isLoading = false
                            }
                        }
                    }) { Text("重试") }
                }
                else -> LazyColumn(
                    state = perPlatformState,
                    modifier = Modifier.fillMaxSize(),
                    // 与排行榜/歌单子页一致：顶部留 8dp，避免标题紧贴顶栏
                    contentPadding = PaddingValues(top = 8.dp, bottom = 180.dp)
                ) {
                    itemsIndexed(
                        items = categories,
                        key = { _, c -> "${c.platform}_${c.id}" }
                    ) { index, category ->
                        if (category.group.isNotBlank() &&
                            (index == 0 || categories[index - 1].group != category.group)
                        ) {
                            Text(
                                text = category.group,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(start = 20.dp, top = 14.dp, bottom = 4.dp)
                            )
                        }
                        val key = "${category.platform}_${category.id}"
                        var cover by remember(key) {
                            mutableStateOf(discoverZoneCoverCache[key] ?: category.coverUrl)
                        }
                        LaunchedEffect(key) {
                            if (cover.isBlank() && category.platform != "kg") {
                                val fetched = runCatching {
                                    com.example.lxmusic.data.search.PublicZoneProviders.coverFor(
                                        category.platform, category
                                    )
                                }.getOrNull().orEmpty()
                                if (fetched.isNotBlank()) {
                                    discoverZoneCoverCache[key] = fetched
                                    cover = fetched
                                }
                            }
                        }
                        ZoneRow(
                            platform = category.platform,
                            name = category.name,
                            coverUrl = cover,
                            subtitle = "随机50首 · 分类专区",
                            loading = loadingKey == key,
                            onCoverChange = { discoverZoneCoverCache[key] = it; cover = it },
                            onPlay = { playZone(category) }
                        )
                    }
                }
            }
        }
    }
}

/** 专区行（封面 + 名称 + 右侧播放键；封面失败自动用公开搜索兜底并缓存） */
@Composable
private fun ZoneRow(
    platform: String,
    name: String,
    coverUrl: String,
    subtitle: String,
    loading: Boolean,
    onCoverChange: (String) -> Unit,
    onPlay: () -> Unit
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("yueku_cache", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var cover by remember(name, coverUrl) { mutableStateOf(coverUrl) }
    var fallbackTried by remember(name) { mutableStateOf(false) }
    val cacheKey = "zone_cover2_${platform}_$name"

    LaunchedEffect(name) {
        if (cover.isBlank()) {
            val cached = prefs.getString(cacheKey, null)
            if (!cached.isNullOrBlank()) {
                cover = cached
                onCoverChange(cached)
            }
        }
    }

    fun fallbackCover() {
        if (fallbackTried) return
        fallbackTried = true
        scope.launch {
            val url = runCatching {
                com.example.lxmusic.data.search.PublicSearchProviders
                    .search(platform, name, 1, 1)
                    .firstOrNull()?.coverUrl
            }.getOrNull()
            if (!url.isNullOrBlank()) {
                prefs.edit().putString(cacheKey, url).apply()
                cover = url
                onCoverChange(url)
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
            .clickable { onPlay() }
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                LxIcons.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
            )
            if (cover.isNotBlank()) {
                val painter = rememberAsyncImagePainter(
                    model = ImageRequest.Builder(context)
                        .data(cover)
                        .memoryCacheKey(cover)
                        .crossfade(150)
                        .size(160)
                        .listener(onError = { _, _ -> fallbackCover() })
                        .build()
                )
                Image(
                    painter = painter,
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }

        Spacer(modifier = Modifier.width(LxSpacing.m))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(LxSpacing.xxs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(24.dp),
                strokeWidth = 3.dp
            )
        } else {
            LxIconButton(onClick = onPlay, modifier = Modifier.size(36.dp)) {
                Icon(
                    LxIcons.PlayArrow,
                    contentDescription = "播放",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

// ==================== 频道子页面（zone/home 系专区完整页） ====================
// 参数化 zoneId + 名字：青春(269)/音乐人(33)/热门自制(329)后续加进来就是调一次函数。
// 内容 = 模块里所有可播歌曲（歌单样式） + 相关歌单（横滑卡片，gid 直开详情）。

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PindaoTabContent(
    zoneId: Long,
    channelName: String,
    channelDesc: String,
    onPlaySong: ((List<SongInfo>, Int) -> Unit)?,
    onPlaylistClick: ((SearchPlaylistItem) -> Unit)?,
    currentPlayingPath: String?,
    onAddToQueueNext: ((SongInfo) -> Unit)?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val prefs = remember { context.getSharedPreferences("channel_cache", Context.MODE_PRIVATE) }

    var songs by remember(zoneId) { mutableStateOf<List<SongInfo>>(emptyList()) }
    var playlists by remember(zoneId) { mutableStateOf<List<SearchPlaylistItem>>(emptyList()) }
    var isLoading by remember(zoneId) { mutableStateOf(true) }
    var loadError by remember(zoneId) { mutableStateOf<String?>(null) }

    fun loadData() {
        isLoading = true
        loadError = null
        scope.launch(Dispatchers.IO) {
            try {
                val ts = System.currentTimeMillis()
                val resp = KuGouApi.service.getIpZoneHome(zoneId, ts)
                val modules = resp.data?.module.orEmpty()
                modules.forEachIndexed { i, m ->
                    val items = m.items.orEmpty()
                    android.util.Log.d(
                        "LxMusic_Channel",
                        "[频道] id=$zoneId 模块$i module_id=${m.moduleId} 条目=${items.size} " +
                            "有hash=${items.count { !it.extend?.hash.isNullOrBlank() }} " +
                            "有gid=${items.count { !it.extend?.globalSpecialId.isNullOrBlank() }}"
                    )
                }
                val items = modules.flatMap { it.items.orEmpty() }
                var fetchedSongs = items.mapNotNull { it.toSongInfo() }
                val fetchedPlaylists = items.mapNotNull { it.toSearchPlaylistItem() }.distinctBy { it.gid }
                // 兜底：模块里没有直给的歌，就从头几个歌单里顺序各拿第一页凑 50 首（够即停）
                if (fetchedSongs.isEmpty() && fetchedPlaylists.isNotEmpty()) {
                    val gids = fetchedPlaylists.take(4).mapNotNull { it.gid?.takeIf { g -> g.isNotBlank() } }
                    val pooled = mutableListOf<SongInfo>()
                    for (gid in gids) {
                        if (pooled.size >= 50) break
                        val part = runCatching { KuGouApi.fetchSpecialPlaylistSongs(0, gid, 1, 30) }.getOrNull()?.first.orEmpty()
                        part.filter { s -> pooled.none { it.filePath == s.filePath } }.forEach { pooled.add(it) }
                    }
                    android.util.Log.d("LxMusic_Channel", "[频道] id=$zoneId 歌单凑歌: ${gids.size}个歌单 → ${pooled.size}首")
                    fetchedSongs = pooled.shuffled().take(50)
                }
                android.util.Log.d(
                    "LxMusic_Channel",
                    "=== [频道] id=$zoneId 模块=${resp.data?.module?.size ?: 0} 歌曲=${fetchedSongs.size} 歌单=${fetchedPlaylists.size} ==="
                )
                withContext(Dispatchers.Main) {
                    if (fetchedSongs.isNotEmpty() || fetchedPlaylists.isNotEmpty()) {
                        songs = fetchedSongs
                        playlists = fetchedPlaylists
                        prefs.edit()
                            .putString("songs_$zoneId", gson.toJson(songs))
                            .putString("playlists_$zoneId", gson.toJson(playlists))
                            .apply()
                    } else if (songs.isEmpty() && playlists.isEmpty()) {
                        loadError = "这个专区暂无可播内容"
                    }
                    isLoading = false
                }
            } catch (e: Exception) {
                android.util.Log.w("LxMusic_Channel", "[频道] id=$zoneId 失败: ${e.message}")
                withContext(Dispatchers.Main) {
                    if (songs.isEmpty() && playlists.isEmpty()) loadError = e.message ?: "未知错误"
                    isLoading = false
                }
            }
        }
    }

    LaunchedEffect(zoneId) {
        // 缓存秒开
        try {
            prefs.getString("songs_$zoneId", null)?.let { json ->
                gson.fromJson<List<SongInfo>>(json, object : TypeToken<List<SongInfo>>() {}.type)?.let { l ->
                    if (l.isNotEmpty()) songs = l
                }
            }
            prefs.getString("playlists_$zoneId", null)?.let { json ->
                gson.fromJson<List<SearchPlaylistItem>>(json, object : TypeToken<List<SearchPlaylistItem>>() {}.type)?.let { l ->
                    if (l.isNotEmpty()) playlists = l
                }
            }
        } catch (_: Exception) {}
        // 缓存命中也刷新一次，保证内容新鲜
        loadData()
    }

    fun hasData() = songs.isNotEmpty() || playlists.isNotEmpty()

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLoading && !hasData()) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Center)
            )
        } else if (loadError != null && !hasData()) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(LxSpacing.s)
            ) {
                Text("频道加载失败：$loadError", color = MaterialTheme.colorScheme.onSurfaceVariant)
                LxButton(onClick = { loadData() }) {
                    Text("重试")
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(top = 8.dp, bottom = 180.dp),
                verticalArrangement = Arrangement.spacedBy(LxSpacing.l)
            ) {
                // 头部：频道名 + 播放全部
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = channelName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    songs.isNotEmpty() -> "$channelDesc · 共 ${songs.size} 首"
                                    playlists.isNotEmpty() -> "$channelDesc · ${playlists.size}个歌单"
                                    else -> channelDesc
                                },
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        // 有可播歌曲才显示播放全部（纯歌单型专区不显示）
                        if (songs.isNotEmpty()) {
                            LxIconButton(
                                onClick = { onPlaySong?.invoke(songs, 0) },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    LxIcons.PlayArrow,
                                    contentDescription = "播放全部",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                        }
                    }
                }

                // 相关歌单（横滑卡片，gid 直开详情页）
                if (playlists.isNotEmpty()) {
                    item {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "相关歌单",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(LxSpacing.m)
                            ) {
                                itemsIndexed(playlists, key = { i, p -> "ch_${p.gid}_$i" }) { _, item ->
                                    RecommendPlaylistCard(
                                        playlist = item,
                                        onClick = { onPlaylistClick?.invoke(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                // 歌曲列表
                if (songs.isNotEmpty()) {
                    item {
                        Text(
                            text = "歌曲",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    itemsIndexed(songs, key = { index, s -> s.filePath.ifEmpty { "ch_s_$index" } }) { index, song ->
                        YuekuSongRow(
                            song = song,
                            isCurrent = song.filePath == currentPlayingPath,
                            onClick = { onPlaySong?.invoke(songs, index) },
                            onAddToQueueNext = onAddToQueueNext
                        )
                    }
                }
            }
        }
    }
}


// ==================== 排行榜子页面（原封不动保留原逻辑） ====================

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RankTabContent(
    onRankClick: (RankItem) -> Unit,
    listState: LazyListState = rememberLazyListState(),
    contentReady: Boolean = true,
    columns: Int = 1
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val prefs = remember { context.getSharedPreferences("rank_cache", Context.MODE_PRIVATE) }
    val imageLoader = coil.compose.LocalImageLoader.current

    val platform = discoverPlatform

    // 每个平台 + 列数独立的滚动位置（切平台/切列数/进详情再返回都保持）
    val scrollKey = "$platform|$columns"
    val gridState = remember(scrollKey) {
        val saved = discoverRankScrollState[scrollKey]
        LazyGridState(saved?.first ?: 0, saved?.second ?: 0)
    }
    LaunchedEffect(gridState, scrollKey) {
        snapshotFlow { gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
            .collect { (idx, offset) ->
                discoverRankScrollState[scrollKey] = idx to offset
            }
    }
    var rankList by remember(platform) {
        mutableStateOf(discoverRankCache[platform] ?: emptyList())
    }
    var isLoading by remember(platform) { mutableStateOf(rankList.isEmpty()) }
    var loadError by remember(platform) { mutableStateOf(false) }

    fun cacheKey(p: String) = "rank_list_json_$p"

    fun preloadCovers(list: List<RankItem>) {
        // 只预热首屏那一屏的封面：整列表全量 enqueue 会把 Coil 的解码线程占满，
        // 正好和进场动画抢 CPU
        // 网格列数越多首屏可见卡片越多：按列数放宽预热数，仍封顶 18 避免占满 Coil 解码线程
        list.take((columns * 6).coerceAtMost(18)).forEach { rank ->
            val url = rank.coverUrl
            if (url.isNotBlank()) {
                imageLoader.enqueue(
                    ImageRequest.Builder(context)
                        .data(url)
                        .memoryCacheKey(url)
                        .build()
                )
            }
        }
    }

    suspend fun fetchList(p: String): List<RankItem> {
        // 公开接口优先（不需要服务器）；失败再回退已激活 BFF / 原有链路
        val pub = com.example.lxmusic.data.search.PublicRankingProviders.rankList(p)
        if (pub.isNotEmpty()) return pub
        if (p == "kg") {
            if (BffApi.isEnabled && BffApi.onlineAllowed) {
                return BffApi.ranks()?.items?.map {
                    RankItem(
                        rankid = it.id ?: 0L,
                        rankname = it.name ?: "",
                        album_img_9 = it.coverUrl ?: "",
                        play_times = it.playTimes ?: 0L,
                        songinfo = it.songs?.map { s -> RankSongBrief(name = s.name, author = s.author) }
                    )
                } ?: emptyList()
            }
            return runCatching { KuGouApi.service.getRankList().data?.info ?: emptyList() }
                .getOrElse { emptyList() }
        }
        return emptyList()
    }

    // 网易云/QQ 的列表接口不带预览歌曲：先给首屏前 6 个榜单补齐，避免切换平台时逐个闪烁
    suspend fun attachPreviews(p: String, list: List<RankItem>): List<RankItem> {
        if (p == "kg" || list.isEmpty()) return list
        val head = list.take(6)
        val enriched = coroutineScope {
            head.map { rank ->
                async(Dispatchers.IO) {
                    val (songs, _) = runCatching {
                        com.example.lxmusic.data.search.PublicRankingProviders.rankSongs(p, rank.rankid, 1, 3)
                    }.getOrElse { emptyList<com.example.lxmusic.model.SongInfo>() to 0 }
                    if (songs.isEmpty()) rank else rank.copy(
                        songinfo = songs.map { RankSongBrief(name = it.title, author = it.artist) }
                    )
                }
            }.awaitAll()
        }
        return enriched + list.drop(6)
    }

    LaunchedEffect(platform) {
        // 缓存（内存 + 磁盘）**立即**加载：进场首帧就要有内容，不能等进场动画结束。
        // 只有网络刷新才排队等动画（见下面的 effect）——如果连缓存都推迟，
        // 点「发现」就会先看到 300ms 骨架，体感比首页慢。
        val mem = discoverRankCache[platform]
        if (mem != null) {
            rankList = mem
            isLoading = false
            loadError = false
        } else {
            // 磁盘缓存：SharedPreferences 首次读要解析 XML，Gson 反序列化也是纯 CPU，
            // 都放到 IO 线程，别在切页动画的主线程上做
            val cached = withContext(Dispatchers.IO) {
                prefs.getString(cacheKey(platform), null)
                    ?.takeIf { it.isNotBlank() }
                    ?.let { raw ->
                        runCatching {
                            gson.fromJson<List<RankItem>>(raw, object : TypeToken<List<RankItem>>() {}.type)
                        }.getOrNull()
                    }
            }
            if (!cached.isNullOrEmpty()) {
                rankList = cached
                discoverRankCache[platform] = cached
                isLoading = false
                preloadCovers(cached)
            }
        }
    }

    // 网络刷新：等进场动画跑完再发。响应回来时会整列表重组 + 批量加载封面，
    // 正落在动画中间就会顶掉几帧，所以这一段必须延后。
    LaunchedEffect(platform, contentReady) {
        if (!contentReady) return@LaunchedEffect
        scope.launch(Dispatchers.IO) {
            val items = runCatching { attachPreviews(platform, fetchList(platform)) }
                .getOrElse { emptyList() }
            withContext(Dispatchers.Main) {
                if (items.isNotEmpty()) {
                    rankList = items
                    discoverRankCache[platform] = items
                    prefs.edit().putString(cacheKey(platform), gson.toJson(items)).apply()
                    preloadCovers(items)
                    loadError = false
                } else if (rankList.isEmpty()) {
                    loadError = true
                }
                isLoading = false
            }
        }
    }

    // 网格 key 去重：个别平台源可能在不同分组返回相同 rankid，LazyVerticalGrid 下重复 key 会直接崩
    val displayList = remember(rankList) {
        rankList.distinctBy { "${it.platform}_${it.rankid}" }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            if (isLoading) {
                CircularWavyProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (loadError && rankList.isEmpty()) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("加载失败，请检查网络", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(LxSpacing.m))
                    LxButton(onClick = {
                        isLoading = true
                        loadError = false
                        scope.launch(Dispatchers.IO) {
                            val items = runCatching { fetchList(platform) }.getOrElse { emptyList() }
                            withContext(Dispatchers.Main) {
                                if (items.isNotEmpty()) {
                                    rankList = items
                                    prefs.edit().putString(cacheKey(platform), gson.toJson(items)).apply()
                                    loadError = false
                                } else {
                                    loadError = true
                                }
                                isLoading = false
                            }
                        }
                    }) { Text("重试") }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 180.dp, start = 16.dp, end = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(
                        when (columns) {
                            1 -> 0.dp
                            2 -> LxSpacing.m
                            else -> LxSpacing.s
                        }
                    ),
                    verticalArrangement = Arrangement.spacedBy(LxSpacing.m)
                ) {
                    items(
                        count = displayList.size,
                        key = {
                            val item = displayList[it]
                            "${item.platform}_${item.rankid}"
                        }
                    ) { index ->
                        val rank = displayList[index]
                        if (columns == 1) {
                            // 1 列：网易云/QQ 的榜单列表接口不带预览歌曲，进入可视区域后补前 3 首（带缓存）
                            var previews by remember(rank.platform, rank.rankid) {
                                mutableStateOf(rank.songinfo)
                            }
                            if (rank.platform != "kg" && previews.isNullOrEmpty()) {
                                LaunchedEffect(rank.platform, rank.rankid) {
                                    val (songs, _) = runCatching {
                                        com.example.lxmusic.data.search.PublicRankingProviders.rankSongs(
                                            rank.platform, rank.rankid, 1, 3
                                        )
                                    }.getOrElse { emptyList<com.example.lxmusic.model.SongInfo>() to 0 }
                                    if (songs.isNotEmpty()) {
                                        val briefs = songs.map { RankSongBrief(name = it.title, author = it.artist) }
                                        previews = briefs
                                        // 写回列表与内存缓存，切换平台再回来不再重新加载
                                        val current = rankList.toMutableList()
                                        val idx = current.indexOfFirst {
                                            it.platform == rank.platform && it.rankid == rank.rankid
                                        }
                                        if (idx >= 0) {
                                            current[idx] = current[idx].copy(songinfo = briefs)
                                            rankList = current
                                            discoverRankCache[rank.platform] = current
                                        }
                                    }
                                }
                            }
                            RankCard(
                                rank = if (previews.isNullOrEmpty()) rank else rank.copy(songinfo = previews),
                                onClick = { onRankClick(rank) },
                                columns = 1
                            )
                        } else {
                            // 2/3 列：网格卡片只展示封面 + 标题，不再按 item 发预览请求（避免同屏请求放大）
                            RankCard(
                                rank = rank,
                                onClick = { onRankClick(rank) },
                                columns = columns
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RankCard(rank: RankItem, onClick: () -> Unit, modifier: Modifier = Modifier, columns: Int = 1) {
    if (columns >= 2) {
        RankGridCard(rank = rank, onClick = onClick, compact = columns >= 3, modifier = modifier)
        return
    }
    val rankColors = listOf(
        Color(0xFFFF4444),
        Color(0xFFFF8800),
        Color(0xFFFFCC00)
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = LxRadius.md,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.padding(LxSpacing.m)) {
            // 标题行
            Text(
                text = rank.rankname ?: "排行榜",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 内容区：封面 + 歌曲列表
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(LxSpacing.m)
            ) {
                // 左侧封面图
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .clip(LxRadius.sm)
                ) {
                    val imgUrl = rank.coverUrl
                    if (imgUrl.isNotBlank()) {
                        val painter = rememberAsyncImagePainter(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(imgUrl)
                                .memoryCacheKey(imgUrl)
                                .crossfade(150)
                                .build()
                        )
                        Image(
                            painter = painter,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = LxIcons.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // 底部播放量遮罩
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.6f)
                                    )
                                )
                            ),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatPlayTimes(rank.play_times),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                            Icon(
                                imageVector = LxIcons.PlayArrow,
                                contentDescription = "播放",
                                tint = Color.White.copy(alpha = 0.9f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // 右侧歌曲列表
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(96.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    val previewSongs = rank.songinfo?.take(3) ?: emptyList()
                    if (previewSongs.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Text(
                                text = "点击查看榜单",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        previewSongs.forEachIndexed { i, song ->
                            val songName = song.songname ?: song.name ?: ""
                            val artist = song.author ?: ""
                            val display = if (artist.isNotBlank()) "$songName - $artist" else songName

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "${i + 1}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = rankColors.getOrElse(i) { MaterialTheme.colorScheme.onSurface },
                                    modifier = Modifier.width(16.dp)
                                )
                                Text(
                                    text = display,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** 2/3 列网格用的纵向榜单卡片：1:1 封面 + 底部播放量遮罩 + 固定两行标题（保证同行等高） */
@Composable
private fun RankGridCard(
    rank: RankItem,
    onClick: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = LxRadius.md,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
            ) {
                val imgUrl = rank.coverUrl
                if (imgUrl.isNotBlank()) {
                    val painter = rememberAsyncImagePainter(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(imgUrl)
                            .memoryCacheKey(imgUrl)
                            .crossfade(150)
                            .build()
                    )
                    Image(
                        painter = painter,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = LxIcons.MusicNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // 底部播放量遮罩
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(26.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.6f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatPlayTimes(rank.play_times),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = LxIcons.PlayArrow,
                            contentDescription = "播放",
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // 标题固定单行：避免短榜名下方留空行；长榜名省略号，同行卡片天然等高
            Text(
                text = rank.rankname ?: "排行榜",
                style = if (compact) MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp)
                else MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(
                    horizontal = if (compact) LxSpacing.s + LxSpacing.xxs else LxSpacing.m,
                    vertical = LxSpacing.s + LxSpacing.xxs
                )
            )
        }
    }
}
