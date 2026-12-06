@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package com.example.lxmusic.ui.pages

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import android.content.SharedPreferences
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.LocalImageLoader
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.DailyRecommendSong
import com.example.lxmusic.BffApi
import com.example.lxmusic.BffSong
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.RankItem
import com.example.lxmusic.RankSong
import com.example.lxmusic.fetchIpZoneBatch
import com.example.lxmusic.ui.components.SongContextMenuActions
import com.example.lxmusic.TopCardSong
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.CollectedSongEntity
import com.example.lxmusic.MusicDatabase
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

// 首页各区块翻页状态（内存级，退出应用后重置）
private val homePagerStates = mutableMapOf<String, Int>()

fun clearHomePagerStates() {
    homePagerStates.clear()
}

/**
 * 为推页栏生成精致的推荐标签（如"万人收藏"、"非常喜欢的调调"等）
 */
private fun getSongRecommendationTag(title: String, artist: String): String? {
    val tags = listOf(
        "非常喜欢的调调",
        "万人收藏",
        "缓慢中不失温柔",
        "超80%人收藏",
        "宝藏旋律",
        "治愈系私藏",
        "单曲循环",
        "近期热听",
        "评论999+",
        "经典回响",
        "高分神作"
    )
    val hash = abs((title + artist).hashCode())
    return if (hash % 3 != 0) {
        tags[hash % tags.size]
    } else null
}

/**
 * 首页排序模型：顶部推荐栏 6 张卡 + 下面 8 个歌曲分区。
 * 顺序存在 settings prefs（home_top_order / home_section_order，逗号分隔 id）；
 * 解析时过滤非法 id 并补齐新增项，保证向前兼容。
 */
val HOME_TOP_IDS = listOf("daily", "vip", "million", "network", "style", "history", "custom")

/**
 * 「定制专区」直连模式（未配置 BFF）下的专区池：与后端 HomeService.CUSTOM_ZONE_IDS 保持一致。
 * 每个专区上游只开放前 1000 首，19 个专区 ≈ 1.8 万首。
 */
val HOME_CUSTOM_ZONES = listOf(
    87641L, 88226L, 87963L, 87747L, 87899L, 87780L,
    87715L, 98934L, 88208L, 87473L, 87744L, 87746L,
    88254L, 88257L, 87782L, 88093L, 88089L, 88103L, 88213L
)
val HOME_SECTION_IDS = listOf("personal", "collect", "surge", "hotpick", "new", "niche", "concept", "trend")

val HOME_TOP_TITLES = mapOf(
    "daily" to "每日30首",
    "vip" to "雷达模式",
    "million" to "百万收藏",
    "network" to "热歌推荐",
    "style" to "风格推荐",
    "history" to "历史推荐",
    "custom" to "定制专区"
)

val HOME_SECTION_TITLES = mapOf(
    "personal" to "私人专属好歌",
    "collect" to "热门好歌精选",
    "surge" to "精选好歌",
    "hotpick" to "热门精选",
    "new" to "经典怀旧金曲",
    "niche" to "小众宝藏佳作",
    "concept" to "概念er新推",
    "trend" to "潮流尝鲜"
)

fun homeOrderedIds(raw: String?, defaults: List<String>): List<String> {
    if (raw.isNullOrBlank()) return defaults
    val ids = raw.split(",").map { it.trim() }.filter { it in defaults }.distinct()
    return ids + defaults.filter { it !in ids }
}

/**
 * 首页全部区块数据的单一不可变状态：
 * 刷新时所有请求并行，完成后一次性替换整个对象（而非 13 个独立状态逐个更新），
 * 避免多次重组与"逐区块变新"的割裂感；也便于缓存一次性恢复。
 */
data class HomeFeedState(
    val dailySongs: List<DailyRecommendSong> = emptyList(),
    val vipSongs: List<SongInfo> = emptyList(),
    val millionSongs: List<SongInfo> = emptyList(),
    val networkSongs: List<SongInfo> = emptyList(),
    val historySongs: List<DailyRecommendSong> = emptyList(),
    val styleSongs: List<DailyRecommendSong> = emptyList(),
    val surgeSongs: List<SongInfo> = emptyList(),
    val hotPickSongs: List<SongInfo> = emptyList(),
    val newSongs: List<SongInfo> = emptyList(),
    val collectSongs: List<SongInfo> = emptyList(),
    val nicheSongs: List<SongInfo> = emptyList(),
    val personalSongs: List<SongInfo> = emptyList(),
    val conceptSongs: List<SongInfo> = emptyList(),
    val trendSongs: List<SongInfo> = emptyList(),
    // 「定制专区」：服务端从多个音乐专区里随机挑一个 + 随机页（约 1.8 万首池子）
    val customSongs: List<SongInfo> = emptyList(),
)

/** 首页区块的局部更新函数：每个请求成功产出一个，刷新收齐后统一应用（一次性替换 feed） */
private typealias FeedUpdate = (HomeFeedState) -> HomeFeedState

// 一键全量刷新的总预算：转圈最长显示这么久；到点未完成的区块保留旧内容
private const val REFRESH_BUDGET_MS = 6_000L
// 单次请求超时，预算内自动重试
private const val REFRESH_ATTEMPT_MS = 3_000L
// 手动刷新的去抖窗口：一次下拉手势偶发会连续触发两次 onRefresh，窗口内的第二次直接丢弃。
// 实测两次回调间隔 1.7~3.2s（第二次总在第一次刷新结束后紧接着来），所以窗口取 3.5s，
// 比"刷新进行中"的互斥锁更宽，才能盖住这种"结束后又被触发一次"的情况。
private const val MANUAL_REFRESH_DEBOUNCE_MS = 3_500L

/**
 * 预算时间内持续重试的接口请求：网络抖动/超时自动重试直到成功或预算耗尽。
 * 正常网络下一次成功（刷新很快）；抖动时在 [budgetMs] 内反复尝试（每次
 * [attemptTimeoutMs] 超时），大幅降低"某区块加载失败"概率；预算耗尽仍失败
 * 返回 null（调用方保留旧数据，保证区块不空白）。
 * 预算按"一键刷新整体转圈"给：单次超时 3s，预算 6s（约 2 次机会），
 * 到点必须放行，不能把转圈拖长。
 */
private suspend fun <T> fetchWithinBudget(
    budgetMs: Long = REFRESH_BUDGET_MS,
    attemptTimeoutMs: Long = REFRESH_ATTEMPT_MS,
    request: suspend () -> T?
): T? {
    val deadline = System.currentTimeMillis() + budgetMs
    while (System.currentTimeMillis() < deadline) {
        try {
            val result = withTimeoutOrNull(attemptTimeoutMs) { request() }
            if (result != null) return result
        } catch (e: java.util.concurrent.CancellationException) {
            // 整体刷新到点收工取消协程时必须继续向上抛，不能吞掉继续重试
            throw e
        } catch (_: Exception) {
            // 网络异常：继续重试
        }
        delay(200)
    }
    return null
}

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun HomePage(
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    onRankClick: (RankItem) -> Unit,
    onDailyClick: (List<DailyRecommendSong>) -> Unit,
    onVipClick: (List<SongInfo>) -> Unit = {},
    onMillionClick: (List<SongInfo>) -> Unit = {},
    onNetworkClick: (List<SongInfo>) -> Unit = {},
    onHistoryClick: (List<DailyRecommendSong>) -> Unit = {},
    onStyleClick: (List<DailyRecommendSong>) -> Unit = {},
    onCustomClick: (List<SongInfo>) -> Unit = {},
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    onAllSongsReady: ((List<SongInfo>) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState(),
    // 顶部推荐栏横滑状态由 MainActivity 持有（跟首页外层列表、我的页同一套：只建一次，切页不丢）
    recommendListState: LazyListState = rememberLazyListState(),
    onClickRefresh: (((() -> Unit)) -> Unit)? = null,
    onRefreshStateChange: ((Boolean) -> Unit)? = null,
    onAddToQueueNext: (SongInfo) -> Unit = {},
    // 现代主题 + 壁纸时由 MainActivity 传入：列表内容作为顶栏磨砂的采样源（zIndex 1）
    hazeState: HazeState? = null,
    // 登录成功世代号（MainActivity 登录成功时 +1）：>0 时消费"待首页刷新"标记自动刷一次
    loginVersion: Int = 0,
    topContentPadding: Dp = 0.dp,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val gson = remember { Gson() }
    val prefs = remember { context.getSharedPreferences("rank_cache", Context.MODE_PRIVATE) }
    val homePrefs = remember { context.getSharedPreferences("home_cache", Context.MODE_PRIVATE) }
    // 百万收藏跟乐库共用同一个轮转游标（yueku_cache），首页/乐库互相接着轮，不重复
    val yuekuPrefs = remember { context.getSharedPreferences("yueku_cache", Context.MODE_PRIVATE) }
    val authPrefs = remember { context.getSharedPreferences("auth", Context.MODE_PRIVATE) }
    val settingsPrefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val imageLoader = LocalImageLoader.current

    // 预览化推页栏开关（实时响应设置变更）
    var previewPushPageBar by remember {
        mutableStateOf(settingsPrefs.getBoolean("preview_push_page_bar", true))
    }
    // 首页排序（设置页改完实时生效，不用刷新）
    var topOrderRaw by remember {
        mutableStateOf(settingsPrefs.getString("home_top_order", null))
    }
    var sectionOrderRaw by remember {
        mutableStateOf(settingsPrefs.getString("home_section_order", null))
    }
    DisposableEffect(settingsPrefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "preview_push_page_bar") {
                previewPushPageBar = settingsPrefs.getBoolean("preview_push_page_bar", true)
            }
            if (key == "home_top_order") {
                topOrderRaw = settingsPrefs.getString("home_top_order", null)
            }
            if (key == "home_section_order") {
                sectionOrderRaw = settingsPrefs.getString("home_section_order", null)
            }
        }
        settingsPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settingsPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    // ===== 数据状态（收敛为单一不可变对象：刷新完成后一次性替换，
    // 避免 13 个独立状态逐个更新导致多次重组与"逐个变新"的割裂感） =====
    var feed by remember { mutableStateOf(HomeFeedState()) }

    // ===== UI 状态 =====
    var isRefreshing by remember { mutableStateOf(false) }
    var isRefreshEnabled by remember { mutableStateOf(true) }
    val isLoggedIn = authPrefs.getString("token", null) != null

    // 手动刷新去抖：实测一次下拉手势会连续触发两次 onRefresh（两次 force 请求间隔 1.7~3.2s，
    // 第二次总在第一次结束后紧接着触发），服务端游标因此一次走两页，等于把轮转池子砍半。
    // 去抖窗口内的第二次「手动」刷新直接忽略；自动刷新（登录/标记触发）不受影响。
    // 用 AtomicLong 而不是 MutableState：这是纯副作用的时间戳，不该触发重组。
    val lastManualRefreshAt = remember { java.util.concurrent.atomic.AtomicLong(0L) }

    // 刷新世代号：刷新时 +1，作为歌曲区块分页器的 key —— 强制 Pager 重建，
    // 从（已被清空的）homePagerStates 读 initialPage=0，实现"刷新后翻页进度重置"。
    // 切到其他页面再回来时世代号不变，Pager 重建后从 map 恢复上次进度。
    var refreshGeneration by remember { mutableIntStateOf(0) }

    // 判断是否有任何数据
    val hasAnyData by remember {
        derivedStateOf {
            feed.surgeSongs.isNotEmpty() || feed.hotPickSongs.isNotEmpty() || feed.newSongs.isNotEmpty() ||
            feed.collectSongs.isNotEmpty() || feed.nicheSongs.isNotEmpty() || feed.personalSongs.isNotEmpty() ||
            feed.conceptSongs.isNotEmpty() || feed.trendSongs.isNotEmpty() ||
            feed.dailySongs.isNotEmpty() || feed.vipSongs.isNotEmpty() || feed.millionSongs.isNotEmpty() ||
            feed.networkSongs.isNotEmpty() || feed.customSongs.isNotEmpty()
        }
    }

    // 辅助函数：排行榜歌曲转 SongInfo
    fun mapRankSongs(list: List<RankSong>?) = list?.take(28)?.map { song ->
        SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs)
    } ?: emptyList()

    // 辅助函数：推荐歌曲转 SongInfo
    fun mapTopCardSongs(list: List<TopCardSong>?) = list?.take(28)?.map { song ->
        SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs)
    } ?: emptyList()

    // 骨架屏卡片
    @Composable
    fun SongSkeletonCard() {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(LxRadius.sm)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            )
            Spacer(modifier = Modifier.width(LxSpacing.m))
            Column {
                Box(
                    modifier = Modifier
                        .width(140.dp)
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                )
                Spacer(modifier = Modifier.height(LxSpacing.s))
                Box(
                    modifier = Modifier
                        .width(90.dp)
                        .height(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f))
                )
            }
        }
    }

    // ===== 预览化推页栏歌曲区块组件（右侧露边预览 + 4首单列 + 胶囊标签 + 收藏爱心） =====
    @Composable
    fun PreviewPushPageSongSection(
        title: String,
        sectionKey: String,
        refreshGeneration: Int,
        songs: List<SongInfo>,
        onSongClick: (Int) -> Unit,
        currentPlayingPath: String? = null,
        isPlaying: Boolean = false
    ) {
        val database = remember { MusicDatabase.getDatabase(context) }
        val collectionDao = remember { database.collectionDao() }

        val infiniteTransition = rememberInfiniteTransition(label = "push_page_eq")
        val bar1 by infiniteTransition.animateFloat(
            initialValue = 0.2f, targetValue = 0.9f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "push_bar1"
        )
        val bar2 by infiniteTransition.animateFloat(
            initialValue = 0.8f, targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(560, easing = LinearEasing), RepeatMode.Reverse),
            label = "push_bar2"
        )
        val bar3 by infiniteTransition.animateFloat(
            initialValue = 0.4f, targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
            label = "push_bar3"
        )

        Column(modifier = Modifier.fillMaxWidth()) {
            // 头部栏：标题
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 18.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (songs.isEmpty()) {
                Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                    repeat(4) { SongSkeletonCard() }
                }
            } else {
                val pageSize = 4
                val pages = songs.chunked(pageSize)
                key(refreshGeneration) {
                    val savedPage = (homePagerStates[sectionKey] ?: 0)
                        .coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                    val pagerState = rememberPagerState(initialPage = savedPage) { pages.size }
                    LaunchedEffect(pagerState.currentPage) {
                        homePagerStates[sectionKey] = pagerState.currentPage
                    }

                    // 露边滑动推页 Pager：end = 48.dp 露出右侧下一页边缘卡片
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(start = 16.dp, end = 48.dp),
                        pageSpacing = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .pointerInput(pages.size) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    var horizontalLocked = false
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull() ?: break
                                        if (change.changedToUp()) {
                                            change.consume()
                                            break
                                        }
                                        if (!horizontalLocked) {
                                            val dx = change.position.x - down.position.x
                                            val dy = change.position.y - down.position.y
                                            val slop = viewConfiguration.touchSlop
                                            if (abs(dx) > slop || abs(dy) > slop) {
                                                if (abs(dx) > abs(dy)) {
                                                    horizontalLocked = true
                                                } else {
                                                    break
                                                }
                                            }
                                        }
                                        if (horizontalLocked) {
                                            change.consume()
                                        }
                                    }
                                }
                            }
                    ) { pageIndex ->
                        val pageSongs = pages[pageIndex]
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pageSongs.forEachIndexed { indexInPage, song ->
                                val globalIndex = pageIndex * pageSize + indexInPage
                                val isCurrent = song.filePath == currentPlayingPath
                                key(song.filePath.ifEmpty { "song_${pageIndex}_$indexInPage" }) {
                                    var showSheet by remember { mutableStateOf(false) }

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                                                else Color.Transparent
                                            )
                                            .clickable { onSongClick(globalIndex) }
                                            .padding(horizontal = if (isCurrent) 8.dp else 4.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // 封面图 + 正在播放动效遮罩
                                        Box(
                                            modifier = Modifier
                                                .size(50.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        ) {
                                            val coverUrl = song.albumArtUri
                                            val coverModel: Any? = when {
                                                !coverUrl.isNullOrBlank() -> coverUrl
                                                song.filePath.startsWith("/") -> java.io.File(song.filePath)
                                                else -> null
                                            }
                                            if (coverModel != null) {
                                                val painter = rememberAsyncImagePainter(
                                                    model = ImageRequest.Builder(LocalContext.current)
                                                        .data(coverModel)
                                                        .memoryCacheKey(coverModel.toString())
                                                        .crossfade(150)
                                                        .size(200)
                                                        .build()
                                                )
                                                Image(
                                                    painter = painter,
                                                    contentDescription = null,
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .then(if (isCurrent) Modifier.graphicsLayer { alpha = 0.55f } else Modifier),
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
                                                        Icons.Default.MusicNote,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(24.dp),
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }

                                            // 当前播放曲目覆盖层：音律跳动动效 或 暂停图标
                                            if (isCurrent) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(Color.Black.copy(alpha = 0.35f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    if (isPlaying) {
                                                        Row(
                                                            modifier = Modifier.height(18.dp),
                                                            verticalAlignment = Alignment.Bottom,
                                                            horizontalArrangement = Arrangement.spacedBy(2.5.dp)
                                                        ) {
                                                            listOf(bar1, bar2, bar3).forEach { h ->
                                                                Box(
                                                                    modifier = Modifier
                                                                        .width(3.dp)
                                                                        .fillMaxHeight(h)
                                                                        .clip(RoundedCornerShape(1.dp))
                                                                        .background(Color.White)
                                                                )
                                                            }
                                                        }
                                                    } else {
                                                        Icon(
                                                            Icons.Default.PlayArrow,
                                                            contentDescription = "暂停中",
                                                            modifier = Modifier.size(22.dp),
                                                            tint = Color.White
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(LxSpacing.m))

                                        // 中间信息列：歌名 + 标签；歌手名
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = song.title,
                                                    style = MaterialTheme.typography.bodyLarge.copy(
                                                        fontSize = 15.sp,
                                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                                    ),
                                                    color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )

                                                val tag = remember(song.title, song.artist) {
                                                    getSongRecommendationTag(song.title, song.artist)
                                                }
                                                if (!tag.isNullOrBlank()) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    com.example.lxmusic.ui.design.LxSongTag(text = tag)
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(3.dp))

                                            Text(
                                                text = song.artist,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }

                                        // 右侧更多操作菜单按钮
                                        IconButton(
                                            onClick = { showSheet = true },
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "更多操作",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    if (showSheet) {
                                        ModalBottomSheet(
                                            onDismissRequest = { showSheet = false },
                                            containerColor = MaterialTheme.colorScheme.surface,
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
                                                    Box(Modifier.size(48.dp).clip(LxRadius.sm).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                                                        Icon(Icons.Default.MusicNote, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                            }
                        }
                    }
                }
            }
        }
    }

    // 歌曲区块组件（自动根据设置分支切换）
    @Composable
    fun SongSection(
        title: String,
        sectionKey: String,
        refreshGeneration: Int,
        songs: List<SongInfo>,
        onSongClick: (Int) -> Unit,
        currentPlayingPath: String? = null,
        isPlaying: Boolean = false
    ) {
        if (previewPushPageBar) {
            PreviewPushPageSongSection(
                title = title,
                sectionKey = sectionKey,
                refreshGeneration = refreshGeneration,
                songs = songs,
                onSongClick = onSongClick,
                currentPlayingPath = currentPlayingPath,
                isPlaying = isPlaying
            )
        } else {
            // 原生默认样式
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp)
                )
                if (songs.isEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        repeat(4) { SongSkeletonCard() }
                    }
                } else {
                    val pageSize = 4
                    val pages = songs.chunked(pageSize)
                    key(refreshGeneration) {
                        val savedPage = (homePagerStates[sectionKey] ?: 0)
                            .coerceIn(0, (pages.size - 1).coerceAtLeast(0))
                        val pagerState = rememberPagerState(initialPage = savedPage) { pages.size }
                        LaunchedEffect(pagerState.currentPage) {
                            homePagerStates[sectionKey] = pagerState.currentPage
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(pages.size) {
                                    awaitEachGesture {
                                        val down = awaitFirstDown(requireUnconsumed = false)
                                        var horizontalLocked = false
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull() ?: break
                                            if (change.changedToUp()) {
                                                change.consume()
                                                break
                                            }
                                            if (!horizontalLocked) {
                                                val dx = change.position.x - down.position.x
                                                val dy = change.position.y - down.position.y
                                                val slop = viewConfiguration.touchSlop
                                                if (abs(dx) > slop || abs(dy) > slop) {
                                                    if (abs(dx) > abs(dy)) {
                                                        horizontalLocked = true
                                                    } else {
                                                        break
                                                    }
                                                }
                                            }
                                            if (horizontalLocked) {
                                                change.consume()
                                            }
                                        }
                                    }
                                }
                        ) { pageIndex ->
                            val pageSongs = pages[pageIndex]
                            Column {
                                pageSongs.forEachIndexed { indexInPage, song ->
                                    val globalIndex = pageIndex * pageSize + indexInPage
                                    key(song.filePath.ifEmpty { "song_${pageIndex}_$indexInPage" }) {
                                        var showSheet by remember { mutableStateOf(false) }

                                        RankSongCard(
                                            rank = globalIndex + 1,
                                            song = song,
                                            showRank = false,
                                            isCurrentSong = song.filePath == currentPlayingPath,
                                            isPlaying = isPlaying && song.filePath == currentPlayingPath,
                                            onClick = { onSongClick(globalIndex) },
                                            onMenuClick = { showSheet = true }
                                        )

                                        if (showSheet) {
                                            ModalBottomSheet(
                                                onDismissRequest = { showSheet = false },
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 20.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    val coverUrl = song.albumArtUri
                                                    if (!coverUrl.isNullOrBlank()) {
                                                        val painter = rememberAsyncImagePainter(
                                                            model = ImageRequest.Builder(LocalContext.current)
                                                                .data(coverUrl)
                                                                .memoryCacheKey(coverUrl)
                                                                .crossfade(150)
                                                                .size(200)
                                                                .build()
                                                        )
                                                        Image(painter, null, Modifier.size(48.dp).clip(LxRadius.sm), contentScale = ContentScale.Crop)
                                                    } else {
                                                        Box(Modifier.size(48.dp).clip(LxRadius.sm).background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
                                                            Icon(Icons.Default.MusicNote, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                }
                            }
                        }

                        if (pages.size > 1) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                repeat(pages.size) { index ->
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 3.dp)
                                            .size(
                                                width = if (pagerState.currentPage == index) 14.dp else 5.dp,
                                                height = 5.dp
                                            )
                                            .clip(RoundedCornerShape(3.dp))
                                            .background(
                                                if (pagerState.currentPage == index)
                                                    MaterialTheme.colorScheme.primary
                                                else
                                                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.15f)
                                            )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 一次性首页刷新请求（settings 的 home_pending_refresh）：
    // 切换播放页背景 / 歌词动效开关、或登录成功时由 SettingsRepository.requestHomeRefresh() 置位；
    // 这里进首页时消费一次（读到即清除），保证"只在置位后进首页的那一刻刷一次"，
    // 平时进首页、以及开机后反复进首页都不会平白无故刷新。
    fun consumePendingHomeRefresh(): Boolean {
        val pending = settingsPrefs.getBoolean("home_pending_refresh", false)
        if (pending) settingsPrefs.edit().putBoolean("home_pending_refresh", false).apply()
        return pending
    }

    // BFF 聚合刷新：设置里配置了 bff_url 时启用，1 个请求拿全部区块。
    // 失败（BFF 不可达）保留旧内容，不递归回退；用户可在设置里关闭 BFF 回到原链路。
    fun performBffRefresh(isAuto: Boolean) {
        if (!isRefreshEnabled) return
        isRefreshEnabled = false
        clearHomePagerStates()
        refreshGeneration++
        val myGeneration = refreshGeneration
        isRefreshing = true
        scope.launch(Dispatchers.IO) {
            // 手动刷新（isAuto=false）强制绕过 BFF 缓存，保证点了就能看到新内容；
            // 自动刷新（启动/标记触发）用缓存，省下游压力
            val dto = BffApi.homeFeed(force = !isAuto)
            withContext(Dispatchers.Main) {
                if (dto != null && refreshGeneration == myGeneration) {
                    fun bffSongs(list: List<BffSong>?) = list?.map {
                        SongInfo(
                            title = it.title ?: "未知歌曲",
                            artist = it.artist ?: "未知艺术家",
                            filePath = "${it.hash}|${it.albumAudioId}",
                            albumArtUri = it.coverUrl ?: "",
                            duration = it.durationMs ?: 0L
                        )
                    } ?: emptyList()

                    fun bffDaily(list: List<BffSong>?) = list?.map {
                        DailyRecommendSong(
                            songname = it.title ?: "未知歌曲",
                            author_name = it.artist ?: "未知艺术家",
                            hash = it.hash,
                            album_audio_id = it.albumAudioId,
                            duration = (it.durationMs ?: 0L).toInt(),
                            sizable_cover = it.coverUrl ?: "",
                            union_cover = it.coverUrl ?: "",
                            album_img = it.coverUrl ?: ""
                        )
                    } ?: emptyList()

                    val old = feed
                    val next = HomeFeedState(
                        dailySongs = bffDaily(dto.daily).ifEmpty { old.dailySongs },
                        historySongs = bffDaily(dto.history).ifEmpty { old.historySongs },
                        styleSongs = bffDaily(dto.style).ifEmpty { old.styleSongs },
                        vipSongs = bffSongs(dto.vip).ifEmpty { old.vipSongs },
                        millionSongs = bffSongs(dto.million).ifEmpty { old.millionSongs },
                        networkSongs = bffSongs(dto.network).ifEmpty { old.networkSongs },
                        surgeSongs = bffSongs(dto.surge).ifEmpty { old.surgeSongs },
                        hotPickSongs = bffSongs(dto.hot).ifEmpty { old.hotPickSongs },
                        newSongs = bffSongs(dto.newSongs).ifEmpty { old.newSongs },
                        collectSongs = bffSongs(dto.collect).ifEmpty { old.collectSongs },
                        nicheSongs = bffSongs(dto.niche).ifEmpty { old.nicheSongs },
                        personalSongs = bffSongs(dto.personal).ifEmpty { old.personalSongs },
                        conceptSongs = bffSongs(dto.concept).ifEmpty { old.conceptSongs },
                        trendSongs = bffSongs(dto.trend).ifEmpty { old.trendSongs },
                        customSongs = bffSongs(dto.custom).ifEmpty { old.customSongs }
                    )
                    feed = next
                    // 与原有链路相同的缓存 payload，保证切页/冷启动恢复一致
                    runCatching {
                        val payload = buildMap<String, String> {
                            put("daily_songs_json", gson.toJson(next.dailySongs))
                            put("history_songs_json", gson.toJson(next.historySongs))
                            put("vip_songs_json", gson.toJson(next.vipSongs))
                            put("million_songs_json", gson.toJson(next.millionSongs))
                            put("network_songs_json", gson.toJson(next.networkSongs))
                            put("style_songs_json", gson.toJson(next.styleSongs))
                            put("home_surge", gson.toJson(next.surgeSongs))
                            put("home_hot", gson.toJson(next.hotPickSongs))
                            put("home_new", gson.toJson(next.newSongs))
                            put("home_collect", gson.toJson(next.collectSongs))
                            put("home_niche", gson.toJson(next.nicheSongs))
                            put("home_personal", gson.toJson(next.personalSongs))
                            put("home_concept", gson.toJson(next.conceptSongs))
                            put("home_trend", gson.toJson(next.trendSongs))
                            put("custom_songs_json", gson.toJson(next.customSongs))
                        }
                        homePrefs.edit().apply {
                            payload.forEach { (key, value) -> putString(key, value) }
                            putLong("last_refresh_time", System.currentTimeMillis())
                            apply()
                        }
                    }
                } else if (!isAuto) {
                    val activated = com.example.lxmusic.VipConfigManager.getStatus(context).canUseVip
                    Toast.makeText(
                        context,
                        if (activated) "在线服务暂不可用，已保留原有内容"
                        else "在线内容需要激活或导入音源后才能播放",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                isRefreshing = false
                isRefreshEnabled = true
            }
        }
    }

    // 统一的刷新逻辑
    // ===== 一键全量刷新 =====
    // 所有区块请求一次性并行发出；每个请求成功后只产出「局部更新函数」，
    // 全部收齐（或到总预算）后一次性替换 feed 并结束转圈：
    // 加载动画覆盖整个过程，结束后内容即最终态，不会再有区块陆续冒出来。
    fun performRefresh(isAuto: Boolean = false, isClick: Boolean = false) {
        // 手动刷新去抖：一次下拉手势会连触发两次 onRefresh（间隔约 2s，两条 force 请求），
        // 服务端游标一次走两页。窗口内的第二次直接丢弃，避免白白消耗轮转位。
        if (!isAuto) {
            val now = System.currentTimeMillis()
            if (now - lastManualRefreshAt.get() < MANUAL_REFRESH_DEBOUNCE_MS) return
            lastManualRefreshAt.set(now)
        }
        if (!isLoggedIn) {
            if (!isAuto) {
                Toast.makeText(context, "请先登录后刷新", Toast.LENGTH_SHORT).show()
            }
            isRefreshing = false
            return
        }

        // 防止连点
        if (!isRefreshEnabled) return
        // BFF 聚合模式：1 个请求拿全部区块（失败保留旧内容；设置里可关闭）
        if (BffApi.isEnabled) {
            performBffRefresh(isAuto)
            return
        }
        isRefreshEnabled = false

        // 刷新不清空数据：全屏转圈期间内容被隐藏（contentAlpha=0），
        // 失败/超时区块保留刷新前的旧内容，保证"不丢失内容、不空白"。
        // 翻页进度：清空全局 map + 世代号 +1（强制 Pager 重建）→ 全部回到第 1 页
        clearHomePagerStates()
        refreshGeneration++
        val myGeneration = refreshGeneration

        isRefreshing = true

        val ts = System.currentTimeMillis()
        val token = authPrefs.getString("token", "") ?: ""
        val userid = authPrefs.getLong("userid", 0)

        scope.launch(Dispatchers.IO) {
            val updates = java.util.concurrent.ConcurrentLinkedQueue<FeedUpdate>()
            // 单个请求成功后只登记一个「局部替换函数」，全部收齐后一次性应用
            fun submit(update: FeedUpdate) { updates.add(update) }
            supervisorScope {
                // 12 个请求全部并行（原先是 7 个一批 + 5 个后台一批，分段出结果）；
                // 转圈时长 = 最慢单个请求，而不是两批之和
                val jobs = listOf(
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getDailyRecommend(token, userid, timestamp = ts).data?.list
                        }
                        if (list != null) submit { s -> s.copy(dailySongs = list, historySongs = list) }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCardYouth(3006, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = list.map { song -> SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs) }
                            submit { s -> s.copy(vipSongs = mapped) }
                        }
                    },
                    // 百万收藏：跟乐库同一套备货（游标共用），首页每次刷新 50 首新的
                    async {
                        val result = runCatching {
                            withTimeoutOrNull(REFRESH_BUDGET_MS) {
                                fetchIpZoneBatch(
                                    99070L, 2, 30, 50,
                                    getCursor = { yuekuPrefs.getInt("zone_page_99070", 1) },
                                    setCursor = { yuekuPrefs.edit().putInt("zone_page_99070", it).apply() }
                                )
                            }
                        }.getOrNull()
                        if (result != null && result.first.isNotEmpty()) {
                            val mapped = result.first
                            submit { s -> s.copy(millionSongs = mapped) }
                        }
                    },
                    // 热歌推荐（网络专区）：同上，首页每次刷新 50 首新的
                    async {
                        val result = runCatching {
                            withTimeoutOrNull(REFRESH_BUDGET_MS) {
                                fetchIpZoneBatch(
                                    87634L, 2, 30, 50,
                                    getCursor = { yuekuPrefs.getInt("zone_page_87634", 1) },
                                    setCursor = { yuekuPrefs.edit().putInt("zone_page_87634", it).apply() }
                                )
                            }
                        }.getOrNull()
                        if (result != null && result.first.isNotEmpty()) {
                            val mapped = result.first
                            submit { s -> s.copy(networkSongs = mapped) }
                        }
                    },
                    // 定制专区：直连模式下从专区池里随机挑一个专区 + 随机页（池子约 1.8 万首）
                    async {
                        val result = runCatching {
                            withTimeoutOrNull(REFRESH_BUDGET_MS) {
                                fetchIpZoneBatch(
                                    HOME_CUSTOM_ZONES.random(), 1, 50, 50,
                                    getCursor = { (1..20).random() },
                                    setCursor = { }
                                )
                            }
                        }.getOrNull()
                        if (result != null && result.first.isNotEmpty()) {
                            val mapped = result.first
                            submit { s -> s.copy(customSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getStyleRecommend(token, userid, timestamp = ts).data?.list
                        }
                        if (list != null) submit { s -> s.copy(styleSongs = list) }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCardYouth(3001, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = mapTopCardSongs(list)
                            submit { s -> s.copy(personalSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCard(3, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = list.take(28).map { song -> SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs) }
                            submit { s -> s.copy(collectSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCard(1, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = list.take(28).map { song -> SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs) }
                            submit { s -> s.copy(surgeSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCard(2, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = list.take(28).map { song -> SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs) }
                            submit { s -> s.copy(newSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCard(4, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = list.take(28).map { song -> SongInfo(title = song.title, artist = song.artist, filePath = "${song.hash}|${song.album_audio_id}", albumArtUri = song.coverUrl, duration = song.durationMs) }
                            submit { s -> s.copy(nicheSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCardYouth(3005, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = mapTopCardSongs(list)
                            submit { s -> s.copy(hotPickSongs = mapped, trendSongs = mapped) }
                        }
                    },
                    async {
                        val list = fetchWithinBudget {
                            KuGouApi.service.getTopCardYouth(3101, timestamp = ts).data?.list
                        }
                        if (list != null) {
                            val mapped = mapTopCardSongs(list)
                            submit { s -> s.copy(conceptSongs = mapped) }
                        }
                    }
                )
                // 总预算兜底：到点收工，慢/失败区块保留旧内容，不让转圈无限等；
                // 单个请求异常不影响其它（逐个 await + 兜底）
                withTimeoutOrNull(REFRESH_BUDGET_MS + 1_500) {
                    jobs.forEach { runCatching { it.await() } }
                }
                jobs.forEach { if (!it.isCompleted) it.cancel() }
            }

            // ===== 一次性替换：所有区块同帧变新，随后结束转圈 =====
            val finalFeed = withContext(Dispatchers.Main) {
                val next = if (updates.isEmpty()) feed else updates.fold(feed) { acc, t -> t(acc) }
                feed = next
                isRefreshing = false
                isRefreshEnabled = true
                next
            }

            // 批量写入缓存（一次性提交）；期间若已开始更新一代的刷新则跳过，避免旧快照覆盖新数据
            if (refreshGeneration == myGeneration) {
                runCatching {
                    val payload = buildMap<String, String> {
                        put("daily_songs_json", gson.toJson(finalFeed.dailySongs))
                        put("history_songs_json", gson.toJson(finalFeed.historySongs))
                        put("vip_songs_json", gson.toJson(finalFeed.vipSongs))
                        put("million_songs_json", gson.toJson(finalFeed.millionSongs))
                        put("network_songs_json", gson.toJson(finalFeed.networkSongs))
                        put("style_songs_json", gson.toJson(finalFeed.styleSongs))
                        put("home_surge", gson.toJson(finalFeed.surgeSongs))
                        put("home_hot", gson.toJson(finalFeed.hotPickSongs))
                        put("home_new", gson.toJson(finalFeed.newSongs))
                        put("home_collect", gson.toJson(finalFeed.collectSongs))
                        put("home_niche", gson.toJson(finalFeed.nicheSongs))
                        put("home_personal", gson.toJson(finalFeed.personalSongs))
                        put("home_concept", gson.toJson(finalFeed.conceptSongs))
                        put("home_trend", gson.toJson(finalFeed.trendSongs))
                        put("custom_songs_json", gson.toJson(finalFeed.customSongs))
                    }
                    if (refreshGeneration == myGeneration) {
                        homePrefs.edit().apply {
                            payload.forEach { (key, value) -> putString(key, value) }
                            putLong("last_refresh_time", System.currentTimeMillis())
                            apply()
                        }
                    }
                }
            }
        }
    }

    // 通知父组件刷新状态变化
    LaunchedEffect(isRefreshing) {
        onRefreshStateChange?.invoke(isRefreshing)
    }

    // 向父组件报告所有歌曲（用于一键播放）
    LaunchedEffect(feed) {
        val all = (feed.personalSongs + feed.collectSongs + feed.surgeSongs + feed.hotPickSongs +
            feed.newSongs + feed.nicheSongs + feed.conceptSongs + feed.trendSongs + feed.millionSongs +
            feed.networkSongs + feed.customSongs)
            .distinctBy { it.filePath }
        if (all.isNotEmpty()) onAllSongsReady?.invoke(all)
    }

    // 首次加载：如果有缓存先显示缓存（一次性恢复 feed），不再自动刷新
    LaunchedEffect(Unit) {
        // 每次切回首页都会重建本页组合 → 这段"读 14 份缓存 + Gson 反序列化"以前是同步跑在
        // 主线程上的，正好压在切 tab 动画的起手帧 → 必然掉帧。改成 IO 线程解析，
        // 主线程只做最后那次 feed 赋值（一次重组）。
        val cachedFeed = withContext(Dispatchers.IO) {
            val cachedDaily = homePrefs.getString("daily_songs_json", null)
            val cachedHistory = homePrefs.getString("history_songs_json", null)
            val cachedVip = homePrefs.getString("vip_songs_json", null)
            val cachedMillion = homePrefs.getString("million_songs_json", null)
            val cachedNetwork = homePrefs.getString("network_songs_json", null)
            val cachedStyle = homePrefs.getString("style_songs_json", null)
            val cachedSurge = homePrefs.getString("home_surge", null)
            val cachedHot = homePrefs.getString("home_hot", null)
            val cachedNew = homePrefs.getString("home_new", null)
            val cachedCollect = homePrefs.getString("home_collect", null)
            val cachedNiche = homePrefs.getString("home_niche", null)
            val cachedPersonal = homePrefs.getString("home_personal", null)
            val cachedConcept = homePrefs.getString("home_concept", null)
            val cachedTrend = homePrefs.getString("home_trend", null)
            val cachedCustom = homePrefs.getString("custom_songs_json", null)

            val typeDaily = object : TypeToken<List<DailyRecommendSong>>() {}.type
            val typeSongInfo = object : TypeToken<List<SongInfo>>() {}.type

            HomeFeedState(
                dailySongs = cachedDaily?.let { gson.fromJson(it, typeDaily) } ?: emptyList(),
                historySongs = cachedHistory?.let { gson.fromJson(it, typeDaily) } ?: emptyList(),
                vipSongs = cachedVip?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                millionSongs = cachedMillion?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                networkSongs = cachedNetwork?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                styleSongs = cachedStyle?.let { gson.fromJson(it, typeDaily) } ?: emptyList(),
                surgeSongs = cachedSurge?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                hotPickSongs = cachedHot?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                newSongs = cachedNew?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                collectSongs = cachedCollect?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                nicheSongs = cachedNiche?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                personalSongs = cachedPersonal?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                conceptSongs = cachedConcept?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                trendSongs = cachedTrend?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList(),
                customSongs = cachedCustom?.let { gson.fromJson(it, typeSongInfo) } ?: emptyList()
            )
        }
        feed = cachedFeed

        // 进首页消费一次性刷新请求：仅在用户切过背景/歌词开关（或登录/激活成功）后才刷，
        // 无标记时保持原样不刷新。
        // 在线访问未就绪（未激活/身份尚未恢复）时不消费标记，留给真正可用的时机。
        val onlineReady = !BffApi.isEnabled || BffApi.onlineAllowed
        if (onlineReady && consumePendingHomeRefresh()) {
            performRefresh(isAuto = true)
        }

        // 自愈：老版本残留或上游临时失败会在缓存里留下空的「百万收藏」「热歌推荐」，
        // 而首页平时不自动刷新 → 会一直停在空卡片。检测到缺块就补拉一次（每次启动最多一次）。
        if (onlineReady && isLoggedIn &&
            (feed.millionSongs.isEmpty() || feed.networkSongs.isEmpty() || feed.customSongs.isEmpty())
        ) {
            performRefresh(isAuto = true)
        }
    }

    // 登录成功世代号变化（含登录时首页正挂在组合里的场景）：消费一次性刷新标记。
    // loginVersion 从 rememberSaveable 恢复 >0 时也会检查标记，标记为无则不刷。
    LaunchedEffect(loginVersion) {
        if (loginVersion > 0 && consumePendingHomeRefresh()) {
            performRefresh(isAuto = true)
        }
    }

    // 暴露刷新方法给父组件
    LaunchedEffect(onClickRefresh) {
        onClickRefresh?.invoke { performRefresh(isAuto = false, isClick = true) }
    }

    // 每日推荐等列表转 SongInfo 列表（供一键播放使用）
    val dailySongInfos = remember(feed.dailySongs) {
        feed.dailySongs.map { song ->
            SongInfo(
                title = song.title,
                artist = song.artist,
                filePath = "${song.hash}|${song.album_audio_id}",
                albumArtUri = song.coverUrl,
                duration = song.durationMs
            )
        }
    }
    val historySongInfos = remember(feed.historySongs) {
        feed.historySongs.map { song ->
            SongInfo(
                title = song.title,
                artist = song.artist,
                filePath = "${song.hash}|${song.album_audio_id}",
                albumArtUri = song.coverUrl,
                duration = song.durationMs
            )
        }
    }
    val styleSongInfos = remember(feed.styleSongs) {
        feed.styleSongs.map { song ->
            SongInfo(
                title = song.title,
                artist = song.artist,
                filePath = "${song.hash}|${song.album_audio_id}",
                albumArtUri = song.coverUrl,
                duration = song.durationMs
            )
        }
    }

    // 推荐卡片数据模型
    data class RecommendCardData(
        val id: String,
        val enTitle: String,
        val zhTag: String,
        val subtitle: String,
        val coverUrl: String,
        val gradientColors: List<Color>,
        val songs: List<SongInfo>,
        val onClick: () -> Unit,
        val onPlay: () -> Unit
    )

    val recommendCards = listOf(
        RecommendCardData(
            id = "daily",
            enTitle = "Daily\n30",
            zhTag = "每日30首",
            subtitle = if (feed.dailySongs.isNotEmpty()) {
                val first = feed.dailySongs.first()
                "${first.title} - ${first.artist}"
            } else if (isLoggedIn) {
                "加载中..."
            } else {
                "登录后查看"
            },
            coverUrl = feed.dailySongs.firstOrNull()?.coverUrl ?: "",
            gradientColors = listOf(Color(0xFFF28F9E), Color(0xFFEA7889)),
            songs = dailySongInfos,
            onClick = { if (feed.dailySongs.isNotEmpty()) onDailyClick(feed.dailySongs) },
            onPlay = { if (dailySongInfos.isNotEmpty()) onPlaySong(dailySongInfos, 0) }
        ),
        RecommendCardData(
            id = "vip",
            enTitle = "Fav\nRadar",
            zhTag = "雷达模式",
            subtitle = if (feed.vipSongs.isNotEmpty()) {
                val first = feed.vipSongs.first()
                "${first.title} - ${first.artist}"
            } else {
                "加载中..."
            },
            coverUrl = feed.vipSongs.firstOrNull()?.albumArtUri ?: "",
            gradientColors = listOf(Color(0xFFE59C63), Color(0xFFD6884A)),
            songs = feed.vipSongs,
            onClick = { if (feed.vipSongs.isNotEmpty()) onVipClick(feed.vipSongs) },
            onPlay = { if (feed.vipSongs.isNotEmpty()) onPlaySong(feed.vipSongs, 0) }
        ),
        RecommendCardData(
            id = "million",
            enTitle = "Million\nSaved",
            zhTag = "百万收藏",
            subtitle = if (feed.millionSongs.isNotEmpty()) {
                val first = feed.millionSongs.first()
                "${first.title} - ${first.artist}"
            } else {
                "加载中..."
            },
            coverUrl = feed.millionSongs.firstOrNull()?.albumArtUri ?: "",
            gradientColors = listOf(Color(0xFFB388EB), Color(0xFF9A6FD6)),
            songs = feed.millionSongs,
            onClick = { if (feed.millionSongs.isNotEmpty()) onMillionClick(feed.millionSongs) },
            onPlay = { if (feed.millionSongs.isNotEmpty()) onPlaySong(feed.millionSongs, 0) }
        ),
        RecommendCardData(
            id = "network",
            enTitle = "Hot\nHits",
            zhTag = "热歌推荐",
            subtitle = if (feed.networkSongs.isNotEmpty()) {
                val first = feed.networkSongs.first()
                "${first.title} - ${first.artist}"
            } else {
                "加载中..."
            },
            coverUrl = feed.networkSongs.firstOrNull()?.albumArtUri ?: "",
            gradientColors = listOf(Color(0xFF4DD0E1), Color(0xFF26A69A)),
            songs = feed.networkSongs,
            onClick = { if (feed.networkSongs.isNotEmpty()) onNetworkClick(feed.networkSongs) },
            onPlay = { if (feed.networkSongs.isNotEmpty()) onPlaySong(feed.networkSongs, 0) }
        ),
        RecommendCardData(
            id = "style",
            enTitle = "Style\nMix",
            zhTag = "风格推荐",
            subtitle = if (feed.styleSongs.isNotEmpty()) {
                val first = feed.styleSongs.first()
                "${first.title} - ${first.artist}"
            } else {
                "加载中..."
            },
            coverUrl = feed.styleSongs.firstOrNull()?.coverUrl ?: "",
            gradientColors = listOf(Color(0xFF7E97E8), Color(0xFF6B86E0)),
            songs = styleSongInfos,
            onClick = { if (feed.styleSongs.isNotEmpty()) onStyleClick(feed.styleSongs) },
            onPlay = { if (styleSongInfos.isNotEmpty()) onPlaySong(styleSongInfos, 0) }
        ),
        RecommendCardData(
            id = "history",
            enTitle = "Memory\nTracks",
            zhTag = "历史推荐",
            subtitle = if (feed.historySongs.isNotEmpty()) {
                val first = feed.historySongs.first()
                "${first.title} - ${first.artist}"
            } else {
                "加载中..."
            },
            coverUrl = feed.historySongs.firstOrNull()?.coverUrl ?: "",
            gradientColors = listOf(Color(0xFF5AB398), Color(0xFF48A185)),
            songs = historySongInfos,
            onClick = { if (feed.historySongs.isNotEmpty()) onHistoryClick(feed.historySongs) },
            onPlay = { if (historySongInfos.isNotEmpty()) onPlaySong(historySongInfos, 0) }
        ),
        // 定制专区：服务端从 19 个音乐专区里随机挑一个 + 随机页，池子约 1.8 万首
        RecommendCardData(
            id = "custom",
            enTitle = "Zone\nMix",
            zhTag = "定制专区",
            subtitle = if (feed.customSongs.isNotEmpty()) {
                val first = feed.customSongs.first()
                "${first.title} - ${first.artist}"
            } else {
                "加载中..."
            },
            coverUrl = feed.customSongs.firstOrNull()?.albumArtUri ?: "",
            gradientColors = listOf(Color(0xFF7ED6A5), Color(0xFF4FB183)),
            songs = feed.customSongs,
            onClick = { if (feed.customSongs.isNotEmpty()) onCustomClick(feed.customSongs) },
            onPlay = { if (feed.customSongs.isNotEmpty()) onPlaySong(feed.customSongs, 0) }
        )
    )

    // 顶部卡片按设置里的顺序排（新卡自动追加到末尾）
    val topOrder = remember(topOrderRaw) { homeOrderedIds(topOrderRaw, HOME_TOP_IDS) }
    val cardById = remember(recommendCards) { recommendCards.associateBy { it.id } }
    val orderedCards = remember(topOrder, cardById) { topOrder.mapNotNull { cardById[it] } }

    // 下面 8 个歌曲分区：id + 标题 + 数据，按设置里的顺序渲染
    val sectionDefs = remember(feed) {
        listOf(
            Triple("personal", "私人专属好歌", feed.personalSongs),
            Triple("collect", "热门好歌精选", feed.collectSongs),
            Triple("surge", "精选好歌", feed.surgeSongs),
            Triple("hotpick", "热门精选", feed.hotPickSongs),
            Triple("new", "经典怀旧金曲", feed.newSongs),
            Triple("niche", "小众宝藏佳作", feed.nicheSongs),
            Triple("concept", "概念er新推", feed.conceptSongs),
            Triple("trend", "潮流尝鲜", feed.trendSongs)
        )
    }
    val sectionOrder = remember(sectionOrderRaw) { homeOrderedIds(sectionOrderRaw, HOME_SECTION_IDS) }

    // 内容可见性动画状态 - 刷新时隐藏，完成后显示
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing) 0f else 1f,
        animationSpec = tween(durationMillis = 250, easing = FastOutLinearInEasing),
        label = "contentAlpha"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // 下拉刷新：内容整体下移，顶栏下方留出空白 + 「松手刷新」提示；
        // 刷新中的反馈沿用原来的居中波纹转圈（内容淡出），不用内置小圈压在卡片上。
        val pullRefreshState = rememberPullToRefreshState()
        val pullDensity = LocalDensity.current
        val pullShiftPx = with(pullDensity) { 56.dp.toPx() }
        val pullArmed = remember {
            derivedStateOf { pullRefreshState.distanceFraction >= 1f }
        }

        if (isRefreshing) {
            CircularWavyProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(56.dp)
            )
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { performRefresh(isAuto = false) },
            state = pullRefreshState,
            modifier = Modifier.fillMaxSize(),
            indicator = {}   // 内置指示器会压在卡片下面，这里不用
        ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // 下拉时整块内容跟着手指下移，露出上方空白（读取放在布局阶段，不触发重组）
                .offset {
                    // 刷新中不再位移（内容淡出，交给居中的转圈），松手回落也回到原位
                    val fraction = if (isRefreshing) 0f else pullRefreshState.distanceFraction
                    IntOffset(0, (pullShiftPx * fraction).roundToInt())
                }
                .alpha(contentAlpha)
                .then(
                    if (hazeState != null) Modifier.hazeSource(hazeState, zIndex = 1f)
                    else Modifier
                ),
            contentPadding = PaddingValues(top = topContentPadding, bottom = 180.dp)
        ) {
            // ===== 顶部横向推荐栏（吸附对齐固定显示完整卡片，滑动进度切页不丢） =====
            item {
                val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = recommendListState)

                LazyRow(
                    state = recommendListState,
                    flingBehavior = snapFlingBehavior,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(LxSpacing.m),
                    modifier = Modifier.padding(top = 12.dp, bottom = 10.dp)
                ) {
                    items(
                        count = orderedCards.size,
                        key = { orderedCards[it].id }
                    ) { index ->
                        val card = orderedCards[index]
                        val isThisCardPlaying = isPlaying && card.songs.any { it.filePath == currentPlayingPath }
                        // 现代化主题：圆角跟随主题包的 cornerScale；原生主题保持 22dp 不变
                        val gradientCardShape = if (com.example.lxmusic.ui.theme.LocalLxChrome.current.modernSkin) {
                            com.example.lxmusic.ui.design.LxTheme.shapes.container
                        } else {
                            RoundedCornerShape(22.dp)
                        }

                        Box(
                            modifier = Modifier
                                .width(168.dp)
                                .height(168.dp)
                                .clip(gradientCardShape)
                                .background(Brush.linearGradient(card.gradientColors))
                                .clickable { card.onClick() }
                                .padding(14.dp)
                        ) {
                            // 顶部：英文大标题与封面图
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.TopStart),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Text(
                                    text = card.enTitle,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp,
                                    lineHeight = 24.sp,
                                    letterSpacing = (-0.3).sp,
                                    modifier = Modifier.padding(top = 2.dp)
                                )

                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(LxRadius.md)
                                        .background(Color.Black.copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (card.coverUrl.isNotBlank()) {
                                        val painter = rememberAsyncImagePainter(
                                            model = ImageRequest.Builder(LocalContext.current)
                                                .data(card.coverUrl)
                                                .memoryCacheKey(card.coverUrl)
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
                                        Icon(
                                            Icons.Default.MusicNote,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.7f),
                                            modifier = Modifier.size(28.dp)
                                        )
                                    }
                                }
                            }

                            // 底部：中文标签 + 首曲副标题 + 播放按钮
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 6.dp)
                                ) {
                                    Text(
                                        text = card.zhTag,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        ),
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(LxSpacing.xxs))
                                    Text(
                                        text = card.subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 11.sp
                                        ),
                                        color = Color.White.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // 播放按钮
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.25f))
                                        .clickable {
                                            if (card.songs.isNotEmpty()) {
                                                card.onPlay()
                                            } else {
                                                card.onClick()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isThisCardPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                        contentDescription = "播放",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // ===== 下面歌曲分区（顺序在设置 → 通用设置 → 首页排序里调） =====
            items(sectionOrder, key = { "home_section_$it" }) { key ->
                val def = sectionDefs.firstOrNull { it.first == key } ?: return@items
                SongSection(
                    title = def.second, sectionKey = "section_${def.first}", refreshGeneration = refreshGeneration, songs = def.third,
                    onSongClick = { index -> onPlaySong(def.third, index) },
                    currentPlayingPath = currentPlayingPath, isPlaying = isPlaying
                )
            }
        }
        }

        // 下拉提示：浮在内容之上、胶囊顶栏下方；松手阈值到了就换成「松手刷新」
        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = topContentPadding + 14.dp)
                .graphicsLayer {
                    alpha = if (isRefreshing) 0f
                    else (pullRefreshState.distanceFraction * 1.8f).coerceIn(0f, 1f)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier
                    .size(16.dp)
                    .graphicsLayer {
                        rotationZ = pullRefreshState.distanceFraction.coerceIn(0f, 1f) * 180f
                    },
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = if (pullArmed.value) "松手刷新" else "下拉刷新",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}