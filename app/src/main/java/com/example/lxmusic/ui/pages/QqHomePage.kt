package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxFilledTonalIconButton
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.lxClickable

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.lxmusic.data.qq.QqAuth
import com.example.lxmusic.data.qq.QqCredential
import com.example.lxmusic.data.qq.QqDirectClient
import com.example.lxmusic.data.roaming.PersonalRoamingController
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.daily.DailyHeroSong
import com.example.lxmusic.ui.components.daily.DailyRecommendHero
import com.example.lxmusic.ui.components.home.HomePagerStateStore
import com.example.lxmusic.ui.components.home.HomeSongSection
import com.example.lxmusic.ui.components.home.PreviewPushPageSongSection
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.roaming.PersonalRoamingSheet
import com.example.lxmusic.ui.theme.LxRadius
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * QQ 音乐首页：仿照网易云首页结构 —— 每日推荐 Hero + 私人漫游入口 + 心动推荐歌曲分区。
 * 数据来自 App 内 QQ 直连接口（每日推荐 / personal-fm），未登录时显示登录引导。
 *
 * 与网易云首页一致：列表放在进程级 [QqHomeStore] + qq_home prefs 落盘，
 * 切走底部 tab 再回来时直接命中缓存，不重新请求、不闪骨架；下拉可手动刷新。
 */
@Composable
fun QqHomePage(
    topContentPadding: Dp = 0.dp,
    onPlaySong: (List<SongInfo>, Int) -> Unit,
    onTogglePlayPause: () -> Unit,
    onOpenSongs: (List<SongInfo>) -> Unit,
    roamingController: PersonalRoamingController? = null,
    currentPlayingPath: String? = null,
    isPlaying: Boolean = false,
    qqVersion: Int = 0,
    hazeState: HazeState? = null,
    onLoginClick: () -> Unit = {},
    onAddToQueueNext: ((SongInfo) -> Unit)? = null,
    listState: LazyListState = rememberLazyListState()
) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("qq_home", android.content.Context.MODE_PRIVATE) }
    val settingsPrefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val gson = remember { Gson() }
    val scope = rememberCoroutineScope()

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

    val cred = remember(qqVersion) {
        QqAuth.init(context)
        QqAuth.load(context)?.takeIf { it.valid }
    }
    val loggedIn = cred != null
    val qqUid = cred?.musicId ?: 0L
    val identity = qqUid

    // 首帧先铺缓存（进程级 store 优先，其次 qq_home prefs），避免切 tab 回来先空白再刷新
    val initialDaily = remember {
        val store = QqHomeStore
        when {
            store.identity != null && store.identity != identity -> emptyList()
            store.identity == identity && store.dailyDate == today() -> store.dailySongs
            loggedIn -> loadCachedDaily(prefs, gson, qqUid)
            else -> emptyList()
        }
    }
    val initialFm = remember {
        val store = QqHomeStore
        when {
            store.identity != null && store.identity != identity -> emptyList()
            store.identity == identity && loggedIn && store.fmOwnerUid == qqUid -> store.fmSongs
            loggedIn -> loadCachedFm(prefs, gson, qqUid)
            else -> emptyList()
        }
    }

    var dailySongs by remember { mutableStateOf(initialDaily) }
    var fmSongs by remember { mutableStateOf(initialFm) }
    var dailyLoading by remember { mutableStateOf(false) }
    var fmLoading by remember { mutableStateOf(false) }
    // 每日推荐「重试」只重拉每日推荐；切 tab 不受影响
    var dailyReloadKey by remember { mutableIntStateOf(0) }
    // 刷新状态 + 翻页器世代号：刷新时清掉心动推荐页码并回到第 0 页
    var isRefreshing by remember { mutableStateOf(false) }
    var refreshGeneration by remember { mutableIntStateOf(0) }
    val lastManualRefreshAt = remember { AtomicLong(0L) }
    var showRoaming by remember { mutableStateOf(false) }
    var contentVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { contentVisible = true }

    // 拉取每日推荐；失败返回 null（调用方保留旧数据）
    suspend fun requestDaily(c: QqCredential): List<SongInfo>? {
        return withContext(Dispatchers.IO) {
            runCatching { QqDirectClient.dailySongs(c) }.getOrNull()?.takeIf { it.isNotEmpty() }
        }?.also {
            saveCachedDaily(prefs, gson, it, qqUid)
        }
    }

    // 拉取心动推荐；失败返回 null（调用方保留旧数据）
    suspend fun requestFm(c: QqCredential): List<SongInfo>? {
        return withContext(Dispatchers.IO) {
            runCatching {
                QqDirectClient.personalFm(c, poolId = "", sceneId = "17", page = 1)
            }.getOrNull()?.takeIf { it.isNotEmpty() }
        }?.also {
            saveCachedFm(prefs, gson, it, qqUid)
        }
    }

    // 进入首页 / 登录态变化：只有缓存为空或登录身份变化时才自动拉取；
    // 切底部 tab 回来数据都在 store 里，直接命中，不重新请求、不空白。
    LaunchedEffect(identity) {
        val prevIdentity = QqHomeStore.identity
        val identityChanged = prevIdentity != null && prevIdentity != identity
        QqHomeStore.identity = identity
        val c = cred
        if (!loggedIn || c == null) {
            dailySongs = emptyList()
            fmSongs = emptyList()
            dailyLoading = false
            fmLoading = false
            QqHomeStore.dailySongs = emptyList()
            QqHomeStore.dailyDate = null
            QqHomeStore.fmSongs = emptyList()
            QqHomeStore.fmOwnerUid = 0L
            return@LaunchedEffect
        }
        if (identityChanged) {
            dailySongs = emptyList()
            fmSongs = emptyList()
        }
        // 把本次组合已有的缓存同步进 store（首次从 prefs 读出来也记上）
        if (dailySongs.isNotEmpty()) {
            QqHomeStore.dailySongs = dailySongs
            QqHomeStore.dailyDate = today()
        }
        if (fmSongs.isNotEmpty()) {
            QqHomeStore.fmSongs = fmSongs
            QqHomeStore.fmOwnerUid = qqUid
        }
        val needDaily = dailySongs.isEmpty()
        val needFm = fmSongs.isEmpty()
        if (needDaily) dailyLoading = true
        if (needFm) fmLoading = true
        if (needDaily || needFm) {
            try {
                coroutineScope {
                    // 两个请求并行，转圈时长 = 最慢的一个
                    val dailyJob = if (needDaily) async { requestDaily(c) } else null
                    val fmJob = if (needFm) async { requestFm(c) } else null
                    val dailyList = dailyJob?.await()
                    if (dailyList != null) {
                        dailySongs = dailyList
                        QqHomeStore.dailySongs = dailyList
                        QqHomeStore.dailyDate = today()
                    }
                    dailyLoading = false
                    val fmList = fmJob?.await()
                    if (fmList != null) {
                        fmSongs = fmList
                        QqHomeStore.fmSongs = fmList
                        QqHomeStore.fmOwnerUid = qqUid
                    }
                    fmLoading = false
                }
            } finally {
                dailyLoading = false
                fmLoading = false
            }
        }
    }

    // 每日推荐失败后的重试（只重拉每日推荐，不影响其他分区）
    LaunchedEffect(dailyReloadKey) {
        val c = cred
        if (dailyReloadKey == 0 || !loggedIn || c == null) return@LaunchedEffect
        dailyLoading = true
        try {
            val list = requestDaily(c)
            if (list != null) {
                dailySongs = list
                QqHomeStore.dailySongs = list
                QqHomeStore.dailyDate = today()
            }
        } finally {
            dailyLoading = false
        }
    }

    // 下拉刷新：一次全量刷新两块内容；失败保留旧数据不清空；结束后心动推荐回到第 0 页
    fun performRefresh(isAuto: Boolean = false) {
        // 手动刷新去抖：一次下拉手势可能连续触发两次 onRefresh
        if (!isAuto) {
            val now = System.currentTimeMillis()
            if (now - lastManualRefreshAt.get() < MANUAL_REFRESH_DEBOUNCE_MS) return
            lastManualRefreshAt.set(now)
        }
        if (isRefreshing) return
        isRefreshing = true
        HomePagerStateStore.states.remove("qq_fm")
        refreshGeneration++
        val c = cred
        scope.launch {
            try {
                if (loggedIn && c != null) {
                    coroutineScope {
                        val dailyJob = async {
                            dailyLoading = true
                            requestDaily(c)?.also {
                                dailySongs = it
                                QqHomeStore.dailySongs = it
                                QqHomeStore.dailyDate = today()
                            }
                        }
                        val fmJob = async {
                            fmLoading = true
                            requestFm(c)?.also {
                                fmSongs = it
                                QqHomeStore.fmSongs = it
                                QqHomeStore.fmOwnerUid = qqUid
                            }
                        }
                        dailyJob.await()
                        dailyLoading = false
                        fmJob.await()
                        fmLoading = false
                    }
                }
            } finally {
                dailyLoading = false
                fmLoading = false
                isRefreshing = false
            }
        }
    }

    val contentAlpha by animateFloatAsState(
        targetValue = if (isRefreshing) 0f else if (contentVisible) 1f else 0f,
        animationSpec = tween(if (isRefreshing) 250 else 400),
        label = "qqHomeAlpha"
    )

    @Composable
    fun QqSongSection(
        title: String,
        sectionKey: String,
        songs: List<SongInfo>,
        onSongClick: (Int) -> Unit,
        loading: Boolean,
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
                subtitle = "按你的口味推荐",
                songs = shown,
                loading = loading,
                currentPlayingPath = currentPlayingPath,
                isPlaying = isPlaying,
                onSongClick = onSongClick,
                action = action
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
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
                        val fraction = if (isRefreshing) 0f else pullRefreshState.distanceFraction
                        IntOffset(0, (pullShiftPx * fraction).roundToInt())
                    }
                    .graphicsLayer { alpha = contentAlpha }
                    .then(if (hazeState != null) Modifier.hazeSource(hazeState, zIndex = 1f) else Modifier),
                contentPadding = PaddingValues(top = topContentPadding, bottom = 180.dp)
            ) {
                item(key = "qq_daily_hero") {
                    val heroSongs = remember(dailySongs) {
                        dailySongs.map { s ->
                            DailyHeroSong(
                                id = s.filePath.hashCode().toLong(),
                                title = s.title.ifBlank { "未知歌曲" },
                                artist = s.artist.ifBlank { "未知艺术家" },
                                coverUrl = s.albumArtUri.orEmpty(),
                                durationMs = s.duration
                            )
                        }
                    }
                    DailyRecommendHero(
                        songs = heroSongs,
                        loading = dailyLoading,
                        isLoggedIn = loggedIn,
                        isPlaying = isPlaying,
                        currentPlayingPath = currentPlayingPath,
                        onPlay = { index ->
                            val song = dailySongs.getOrNull(index)
                            if (song != null) {
                                if (currentPlayingPath == song.filePath) onTogglePlayPause()
                                else onPlaySong(dailySongs, index)
                            }
                        },
                        onOpen = { if (dailySongs.isNotEmpty()) onOpenSongs(dailySongs) },
                        onRetry = { dailyReloadKey++ },
                        onLogin = onLoginClick,
                        dateLabel = remember { SimpleDateFormat("M月d日", Locale.CHINA).format(Date()) },
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (roamingController != null) {
                    item(key = "qq_roaming_entry") {
                        val roaming by roamingController.state.collectAsState()
                        QqRoamingEntry(
                            active = roaming.active,
                            isPlaying = roaming.active && isPlaying,
                            title = if (roaming.active) "漫游中 · ${roaming.choice.title}" else "私人漫游",
                            subtitle = if (roaming.active) "点开查看模式或场景，结束漫游会恢复原队列"
                            else "按你的喜好，连续听点好音乐",
                            onClick = {
                                if (!loggedIn) onLoginClick() else showRoaming = true
                            },
                            onPlayClick = {
                                when {
                                    roaming.active -> onTogglePlayPause()
                                    !loggedIn -> onLoginClick()
                                    else -> roamingController.start(roaming.catalog.modes.first())
                                }
                            }
                        )
                    }
                }

                item(key = "qq_fm") {
                    QqSongSection(
                        title = "心动推荐",
                        sectionKey = "qq_fm",
                        songs = if (loggedIn) fmSongs else emptyList(),
                        loading = fmLoading || !loggedIn,
                        onSongClick = { index ->
                            if (index in fmSongs.indices) onPlaySong(fmSongs, index)
                        },
                        action = if (!loggedIn) {
                            { LxTextButton(onClick = onLoginClick) { Text("去登录") } }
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
            isLoggedIn = loggedIn,
            onDismiss = { showRoaming = false },
            onLogin = {
                showRoaming = false
                onLoginClick()
            }
        )
    }
}

@Composable
private fun QqRoamingEntry(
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
            .clip(LxRadius.lg)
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
        LxFilledTonalIconButton(onClick = onPlayClick, modifier = Modifier.size(36.dp)) {
            Icon(
                imageVector = if (isPlaying) LxIcons.Pause else LxIcons.PlayArrow,
                contentDescription = if (isPlaying) "暂停漫游" else "开始私人漫游",
                modifier = Modifier.size(20.dp),
                tint = accent
            )
        }
    }
}

/**
 * QQ 音乐首页进程级状态：切走底部 tab 时 QqHomePage 组合会被销毁，
 * remember 状态全丢（表现为切回来先空白再刷新、翻页进度丢失）。
 * 这里像网易云首页的 NeteaseHomeStore 一样，把列表放在进程级 store，
 * 配合 qq_home prefs 落盘：切回来优先命中 store，冷启动命中缓存。
 */
object QqHomeStore {
    /** 上次应用的登录身份（未登录 0，已登录 musicId）；null 表示本进程还没进过 QQ 音乐首页 */
    var identity: Long? = null
    var dailySongs: List<SongInfo> = emptyList()
    var dailyDate: String? = null
    var fmSongs: List<SongInfo> = emptyList()
    var fmOwnerUid: Long = 0L
}

private fun today(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date())

private fun loadCachedDaily(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    uid: Long
): List<SongInfo> {
    if (uid <= 0L) return emptyList()
    val raw = prefs.getString(KEY_DAILY_JSON, null) ?: return emptyList()
    if (prefs.getString(KEY_DAILY_DATE, null) != today()) return emptyList()
    if (prefs.getLong(KEY_DAILY_UID, 0L) != uid) return emptyList()
    return loadCachedSongInfos(prefs, gson, KEY_DAILY_JSON)
}

private fun saveCachedDaily(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    songs: List<SongInfo>,
    uid: Long
) {
    if (uid <= 0L) return
    runCatching {
        prefs.edit()
            .putString(KEY_DAILY_JSON, gson.toJson(songs))
            .putString(KEY_DAILY_DATE, today())
            .putLong(KEY_DAILY_UID, uid)
            .apply()
    }
}

private fun loadCachedFm(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    uid: Long
): List<SongInfo> {
    if (uid <= 0L || prefs.getLong(KEY_FM_UID, 0L) != uid) return emptyList()
    return loadCachedSongInfos(prefs, gson, KEY_FM_JSON)
}

private fun saveCachedFm(
    prefs: android.content.SharedPreferences,
    gson: Gson,
    songs: List<SongInfo>,
    uid: Long
) {
    if (uid <= 0L) return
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
private const val KEY_DAILY_UID = "daily_songs_uid"
private const val KEY_FM_JSON = "fm_songs_json"
private const val KEY_FM_UID = "fm_songs_uid"
private const val MANUAL_REFRESH_DEBOUNCE_MS = 3_500L
