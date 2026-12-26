@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)

package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxFilledTonalIconButton
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.NeteaseApi
import com.example.lxmusic.NeteaseAuth
import com.example.lxmusic.NeteaseSong
import com.example.lxmusic.data.roaming.PersonalRoamingController
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.toSongInfo
import com.example.lxmusic.ui.components.daily.DailyHeroSong
import com.example.lxmusic.ui.components.daily.DailyRecommendHero
import com.example.lxmusic.ui.components.home.HomePagerStateStore
import com.example.lxmusic.ui.components.home.HomeSongSection
import com.example.lxmusic.ui.components.home.PreviewPushPageSongSection
import com.example.lxmusic.ui.roaming.PersonalRoamingSheet
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * 网易云首页。
 *
 * 目前只承载「每日推荐」封面流，其余区域留白；数据来自 `/recommend/songs`（需登录），
 * 按天缓存到 prefs，冷启动先出缓存再后台刷新。
 */
@Composable
fun NeteaseHomePage(
    topContentPadding: Dp = 0.dp,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenSongs: (List<SongInfo>) -> Unit,
    roamingController: PersonalRoamingController? = null,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    loginVersion: Int = 0,
    hazeState: HazeState? = null,
    onLoginClick: () -> Unit = {},
    onAddToQueueNext: ((SongInfo) -> Unit)? = null
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("netease_home", android.content.Context.MODE_PRIVATE) }
    val settingsPrefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val gson = remember { Gson() }

    // 与酷狗首页共享「设置 → 通用 → 预览化推页栏」开关，改完实时生效
    var previewPushPageBar by remember {
        mutableStateOf(settingsPrefs.getBoolean("preview_push_page_bar", true))
    }
    DisposableEffect(settingsPrefs) {
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == "preview_push_page_bar") {
                previewPushPageBar = settingsPrefs.getBoolean("preview_push_page_bar", true)
            }
        }
        settingsPrefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { settingsPrefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    // 歌曲分区：开启预览化推页栏时使用与酷狗「私人专属好歌」完全一致的露边推页样式
    @Composable
    fun NeteaseSongSection(
        title: String,
        sectionKey: String,
        songs: List<SongInfo>,
        onSongClick: (Int) -> Unit,
        refreshGeneration: Int = 0,
        subtitle: String? = null,
        loading: Boolean = false,
        action: (@Composable () -> Unit)? = null
    ) {
        val shown = remember(songs) { songs.take(28) }
        if (previewPushPageBar) {
            PreviewPushPageSongSection(
                title = title,
                sectionKey = sectionKey,
                refreshGeneration = refreshGeneration,
                songs = shown,
                onSongClick = onSongClick,
                currentPlayingPath = currentPlayingPath,
                isPlaying = isPlaying,
                onAddToQueueNext = onAddToQueueNext,
                action = action
            )
        } else {
            HomeSongSection(
                title = title,
                subtitle = subtitle,
                songs = shown,
                loading = loading,
                currentPlayingPath = currentPlayingPath,
                isPlaying = isPlaying,
                onSongClick = onSongClick,
                action = action
            )
        }
    }

    // 登录态：loginVersion 变化（登录/退出）时重新读取
    val account = remember(loginVersion) { NeteaseAuth.load(context) }
    // 登录身份：未登录 0，已登录为 uid；变化时清空旧账号的每日推荐/心动推荐
    val identity = if (account.loggedIn) account.uid else 0L

    // 初值优先取进程级 store（切 tab 回来），冷启动再读 prefs 落盘缓存。
    // 这样切走底部 tab 导致组合销毁后重建，三块内容都不空白、不重新请求。
    val initialDaily = remember {
        val store = NeteaseHomeStore
        val day = today()
        when {
            store.identity != null && store.identity != identity -> emptyList()
            store.identity == identity && store.dailyDate == day -> store.dailySongs
            account.loggedIn -> loadCachedSongs(prefs, gson)
            else -> emptyList()
        }
    }
    val initialFm = remember {
        val store = NeteaseHomeStore
        when {
            store.identity != null && store.identity != identity -> emptyList()
            store.identity == identity && account.loggedIn && store.fmOwnerUid == account.uid -> store.fmSongs
            account.loggedIn -> loadCachedFm(prefs, gson, account.uid)
            else -> emptyList()
        }
    }
    var songs by remember { mutableStateOf(initialDaily) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var showRoaming by rememberSaveable { mutableStateOf(false) }

    // ===== 心动推荐：私人 FM 模式 DEFAULT（按账号口味，需登录）=====
    // 固定展示：未登录 / 加载中 / 暂无数据时用骨架占位，不把整段哲掉也不空着。
    var fmSongs by remember { mutableStateOf(initialFm) }
    var fmLoading by remember { mutableStateOf(false) }

    // 刷新状态 + 翻页器世代号：刷新时清掉两个分区页码并让 Pager 回到第 0 页
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableIntStateOf(0) }
    // 每日推荐「重新加载」由 Hero 里的重试按钮触发；与 tab 切换无关
    var dailyReloadKey by remember { mutableIntStateOf(0) }
    val scope = rememberCoroutineScope()
    // 手动下拉去抖：一次手势可能连续触发两次 onRefresh（同酷狗首页做法）
    val lastManualRefreshAt = remember { java.util.concurrent.atomic.AtomicLong(0L) }

    // 拉取每日推荐；失败返回 null（调用方保留旧数据）
    suspend fun requestDaily(): List<DailyHeroSong>? {
        return try {
            val resp = NeteaseApi.service.recommendSongs()
            val list = resp.data?.dailySongs.orEmpty()
            if (list.isNotEmpty()) {
                error = null
                saveCachedSongs(prefs, gson, list)
                list.map { it.toHeroSong() }
            } else {
                if (resp.code != 200) error = "接口返回 ${resp.code}"
                null
            }
        } catch (e: Exception) {
            error = e.message
            null
        }
    }

    // 拉取一批心动推荐：/personal/fm/mode 一次只回一小批，连续拉到 28 首为止
    // （分页 4 首 → 7 页刚好）；每次带不同 timestamp，避开 NCM 服务端 2 分钟同 URL 缓存
    suspend fun requestFm(): List<SongInfo>? {
        val collected = LinkedHashMap<Long, SongInfo>()
        var attempts = 0
        while (collected.size < 28 && attempts < 12) {
            attempts++
            val ts = System.currentTimeMillis() + attempts
            val resp = runCatching {
                NeteaseApi.service.personalFmMode(
                    mode = "DEFAULT",
                    timestamp = ts
                )
            }.getOrNull() ?: break
            if (resp.code != 200 && resp.code != 0) break
            val batch = resp.songs()
            if (batch.isEmpty()) break
            val before = collected.size
            batch.forEach { s ->
                if (s.id > 0L || !s.name.isNullOrBlank()) {
                    collected.getOrPut(s.id) { s.toSongInfo() }
                }
            }
            // 服务端重复返回同一批时及时停，不空转 12 次
            if (collected.size == before && attempts > 1) break
        }
        val result = collected.values.take(28).toList()
        if (result.isEmpty()) return null
        saveCachedFm(prefs, gson, result, account.uid)
        return result
    }

    // （原「新歌速递」调用 personalizedNewsong 已从首页移除）

    // 进入首页 / 登录态变化：只有缓存为空或登录身份变化时才自动拉取；
    // 切底部 tab 回来数据都在 store 里，直接命中，不重新请求、不空白。
    LaunchedEffect(identity) {
        val prevIdentity = NeteaseHomeStore.identity
        val identityChanged = prevIdentity != null && prevIdentity != identity
        NeteaseHomeStore.identity = identity

        if (!account.loggedIn) {
            // 未登录：每日推荐与心动推荐清空（心动推荐靠骨架占位固定展示）
            songs = emptyList()
            fmSongs = emptyList()
            error = null
            NeteaseHomeStore.dailySongs = emptyList()
            NeteaseHomeStore.dailyDate = null
            NeteaseHomeStore.fmSongs = emptyList()
            NeteaseHomeStore.fmOwnerUid = 0L
        } else {
            if (identityChanged) {
                songs = emptyList()
                fmSongs = emptyList()
            }
            // 把本次组合已有的缓存同步进 store（首次从 prefs 读出来也记上）
            val day = today()
            if (songs.isNotEmpty()) {
                NeteaseHomeStore.dailySongs = songs
                NeteaseHomeStore.dailyDate = day
            }
            if (fmSongs.isNotEmpty()) {
                NeteaseHomeStore.fmSongs = fmSongs
                NeteaseHomeStore.fmOwnerUid = account.uid
            }
            val needDaily = songs.isEmpty()
            val needFm = fmSongs.isEmpty()
            if (needDaily) loading = true
            if (needFm) fmLoading = true
            if (needDaily || needFm) {
                try {
                    coroutineScope {
                        // 两个请求并行，转圈时长 = 最慢的一个
                        val dailyJob = if (needDaily) async { requestDaily() } else null
                        val fmJob = if (needFm) async { requestFm() } else null
                        val dailyList = dailyJob?.await()
                        if (dailyList != null) {
                            songs = dailyList
                            NeteaseHomeStore.dailySongs = dailyList
                            NeteaseHomeStore.dailyDate = today()
                        }
                        loading = false
                        val fmList = fmJob?.await()
                        if (fmList != null) {
                            fmSongs = fmList
                            NeteaseHomeStore.fmSongs = fmList
                            NeteaseHomeStore.fmOwnerUid = account.uid
                        }
                        fmLoading = false
                    }
                } finally {
                    loading = false
                    fmLoading = false
                }
            }
        }
    }

    // 每日推荐失败后的重试（只重拉每日推荐，不影响其他分区）
    LaunchedEffect(dailyReloadKey) {
        if (dailyReloadKey == 0 || !account.loggedIn) return@LaunchedEffect
        loading = true
        error = null
        try {
            val list = requestDaily()
            if (list != null) {
                songs = list
                NeteaseHomeStore.dailySongs = list
                NeteaseHomeStore.dailyDate = today()
            }
        } finally {
            loading = false
        }
    }

    // 下拉刷新：一次全量刷新三块内容；失败保留旧数据不清空；结束后歌曲分区回到第 0 页
    fun performRefresh(isAuto: Boolean = false) {
        // 手动刷新去抖：一次下拉手势可能连续触发两次 onRefresh，窗口内第二次直接忽略
        if (!isAuto) {
            val now = System.currentTimeMillis()
            if (now - lastManualRefreshAt.get() < MANUAL_REFRESH_DEBOUNCE_MS) return
            lastManualRefreshAt.set(now)
        }
        if (isRefreshing) return
        isRefreshing = true
        // 清掉这两个分区的翻页进度 + 世代号 +1 强制 Pager 重建（同酷狗 clearHomePagerStates 思路，
        // 只清自己的 key，不影响酷狗首页其他分区）
        HomePagerStateStore.states.remove("netease_fm")
        HomePagerStateStore.states.remove("netease_newsong")
        refreshGeneration++

        scope.launch {
            try {
                coroutineScope {
                    // 三块请求并行；每个请求失败返回 null，保留旧内容
                    val dailyJob = if (account.loggedIn) async {
                        loading = true
                        requestDaily()?.also {
                            songs = it
                            NeteaseHomeStore.dailySongs = it
                            NeteaseHomeStore.dailyDate = today()
                        }
                    } else null
                    // 心动推荐重新拉一批（替代原「换一批」按钮）
                    val fmJob = if (account.loggedIn) async {
                        fmLoading = true
                        requestFm()?.also {
                            fmSongs = it
                            NeteaseHomeStore.fmSongs = it
                            NeteaseHomeStore.fmOwnerUid = account.uid
                        }
                    } else null
                    dailyJob?.await()
                    loading = false
                    fmJob?.await()
                    fmLoading = false
                }
            } finally {
                loading = false
                fmLoading = false
                isRefreshing = false
            }
        }
    }

    val songInfos = remember(songs) {
        songs.map { hero ->
            SongInfo(
                title = hero.title,
                artist = hero.artist,
                filePath = "netease://${hero.id}",
                albumArtUri = hero.coverUrl,
                duration = hero.durationMs
            )
        }
    }

    val listState = rememberLazyListState()
    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentVisible = true }
    // 刷新中内容淡出，交给居中的波纹转圈；首次进入仍保留淡入
    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing) 0f else if (contentVisible) 1f else 0f,
        animationSpec = tween(if (isRefreshing) 250 else 400),
        label = "neteaseHomeAlpha"
    )

    Box(Modifier.fillMaxSize()) {
        // 下拉刷新：与酷狗首页同款交互 —— 内容整体下移 + 顶部「下拉刷新 / 松手刷新」提示；
        // 刷新中的反馈沿用居中波纹转圈（内容淡出），不用内置指示器压在卡片上。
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
                    // 下拉时整块内容跟着手指下移，露出上方空白（布局阶段读取，不触发重组）
                    .offset {
                        // 刷新中不再位移（内容淡出，交给居中转圈），松手回落也回到原位
                        val fraction = if (isRefreshing) 0f else pullRefreshState.distanceFraction
                        IntOffset(0, (pullShiftPx * fraction).roundToInt())
                    }
                    .alphaCompat(contentAlpha)
                    .then(
                        if (hazeState != null) Modifier.hazeSource(hazeState, zIndex = 1f)
                        else Modifier
                    ),
                contentPadding = PaddingValues(top = topContentPadding, bottom = 180.dp)
            ) {
                item(key = "netease_daily_hero") {
                    DailyRecommendHero(
                        songs = songs,
                        loading = loading,
                        isLoggedIn = account.loggedIn,
                        isPlaying = isPlaying,
                        currentPlayingPath = currentPlayingPath,
                        onPlay = { index ->
                            // 同一首歌：直接播/暂停切换；否则从该首起播
                            if (currentPlayingPath == "netease://${songs[index].id}") {
                                onTogglePlayPause()
                            } else {
                                onPlaySong(songInfos, index)
                            }
                        },
                        onOpen = { if (songInfos.isNotEmpty()) onOpenSongs(songInfos) },
                        onRetry = { dailyReloadKey++ },
                        onLogin = onLoginClick,
                        dateLabel = remember { SimpleDateFormat("M月d日", Locale.CHINA).format(Date()) },
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                // 私人漫游入口（参考项目里就放在每日推荐下面）
                if (roamingController != null) {
                    item(key = "netease_roaming_entry") {
                        val roaming by roamingController.state.collectAsState()
                        RoamingEntry(
                            active = roaming.active,
                            isPlaying = roaming.active && isPlaying,
                            title = if (roaming.active) "漫游中 · ${roaming.choice.title}" else "私人漫游",
                            subtitle = if (roaming.active) "点开查看模式或拼图，结束漫游会恢复原队列"
                            else "按你的喜好，连续听点好音乐",
                            onClick = { showRoaming = true },
                            onPlayClick = {
                                when {
                                    // 漫游中：这个键就变成播放/暂停开关
                                    roaming.active -> onTogglePlayPause()
                                    // 没登录就别直接开始，先引导登录
                                    !account.loggedIn -> onLoginClick()
                                    // 未开始：一键用默认模式起播，不打开漫游页
                                    else -> roamingController.start(roaming.catalog.modes.first())
                                }
                            }
                        )
                    }
                }

                // 心动推荐（私人 FM，固定展示）：
                // 未登录 / 加载中 / 暂无数据时都渲染分区标题 + 骨架占位（不整段消失、不空着）；
                // 未登录时标题行右侧给「去登录」入口。
                item(key = "netease_fm") {
                    NeteaseSongSection(
                        title = "心动推荐",
                        sectionKey = "netease_fm",
                        subtitle = "按你的口味推荐",
                        songs = if (account.loggedIn) fmSongs else emptyList(),
                        loading = true,
                        refreshGeneration = refreshGeneration,
                        onSongClick = { index ->
                            if (index in fmSongs.indices) onPlaySong(fmSongs, index)
                        },
                        action = if (!account.loggedIn) {
                            {
                                LxTextButton(onClick = onLoginClick) { Text("去登录") }
                            }
                        } else null
                    )
                }
            }
        }

        // 下拉提示：浮在内容之上；松手阈值到了就换成「松手刷新」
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
                imageVector = LxIcons.Refresh,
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

    if (showRoaming && roamingController != null) {
        PersonalRoamingSheet(
            controller = roamingController,
            isLoggedIn = account.loggedIn,
            onDismiss = { showRoaming = false },
            onLogin = {
                showRoaming = false
                onLoginClick()
            }
        )
    }
}

/** 首页「私人漫游」入口行：整行点开漫游页，右侧按钮直接起播/暂停 */
@Composable
private fun RoamingEntry(
    active: Boolean,
    isPlaying: Boolean,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onPlayClick: () -> Unit
) {
    val accent = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .lxClickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = LxIcons.Headphones,
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = accent
        )
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        // 独立按钮：未漫游时一键用默认模式起播；漫游中就是播放/暂停
        LxFilledTonalIconButton(onClick = onPlayClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isPlaying) LxIcons.Pause else LxIcons.PlayArrow,
                contentDescription = when {
                    isPlaying -> "暂停漫游"
                    active -> "继续漫游"
                    else -> "一键开始私人漫游"
                },
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * 网易云首页进程级状态：切走底部 tab 时 NeteaseHomePage 组合会被销毁，
 * remember 状态全丢（表现为切回来先空白再刷新、翻页进度丢失）。
 * 这里像酷狗首页的 HomePagerStateStore / home_cache 一样，把三块列表放在进程级 store，
 * 配合 netease_home prefs 落盘：切回来优先命中 store，冷启动命中当日缓存。
 */
object NeteaseHomeStore {
    /** 上次应用的登录身份（未登录 0，已登录 uid）；null 表示本进程还没进过网易云首页 */
    var identity: Long? = null
    var dailySongs: List<DailyHeroSong> = emptyList()
    var dailyDate: String? = null
    var fmSongs: List<SongInfo> = emptyList()
    var fmOwnerUid: Long = 0L
}

private fun Modifier.alphaCompat(alpha: Float) = graphicsLayer { this.alpha = alpha }

private fun NeteaseSong.toHeroSong() = DailyHeroSong(
    id = id,
    title = name ?: "未知歌曲",
    artist = artist,
    coverUrl = coverUrl,
    durationMs = dt
)

private fun loadCachedSongs(
    prefs: android.content.SharedPreferences,
    gson: Gson
): List<DailyHeroSong> {
    val raw = prefs.getString(KEY_DAILY_JSON, null) ?: return emptyList()
    val date = prefs.getString(KEY_DAILY_DATE, null)
    if (date != today()) return emptyList()
    return runCatching {
        val type = object : TypeToken<List<NeteaseSong>>() {}.type
        val list: List<NeteaseSong>? = gson.fromJson(raw, type)
        list.orEmpty().map { it.toHeroSong() }
    }.getOrDefault(emptyList())
}

private fun saveCachedSongs(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    songs: List<NeteaseSong>
) {
    runCatching {
        prefs.edit()
            .putString(KEY_DAILY_JSON, gson.toJson(songs))
            .putString(KEY_DAILY_DATE, today())
            .apply()
    }
}

private fun today(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())

private fun loadCachedFm(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    uid: Long
): List<SongInfo> {
    // 心动推荐按账号口味缓存，uid 对不上就不用（换号登录后不复用前一个账号的 FM）
    if (uid == 0L || prefs.getLong(KEY_FM_UID, 0L) != uid) return emptyList()
    return loadCachedSongInfos(prefs, gson, KEY_FM_JSON)
}

private fun saveCachedFm(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    songs: List<SongInfo>,
    uid: Long
) {
    runCatching {
        prefs.edit()
            .putString(KEY_FM_JSON, gson.toJson(songs))
            .putLong(KEY_FM_UID, uid)
            .apply()
    }
}

private fun loadCachedSongInfos(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    key: String
): List<SongInfo> {
    val raw = prefs.getString(key, null) ?: return emptyList()
    return runCatching {
        val type = object : TypeToken<List<SongInfo>>() {}.type
        val list: List<SongInfo>? = gson.fromJson(raw, type)
        list.orEmpty()
    }.getOrDefault(emptyList())
}

private const val KEY_DAILY_JSON = "daily_songs_json"
private const val KEY_DAILY_DATE = "daily_songs_date"
private const val KEY_FM_JSON = "fm_songs_json"
private const val KEY_FM_UID = "fm_songs_uid"
// 手动下拉去抖窗口（与酷狗首页 MANUAL_REFRESH_DEBOUNCE_MS 对齐）：一次手势可能连触发两次 onRefresh
private const val MANUAL_REFRESH_DEBOUNCE_MS = 3_500L
