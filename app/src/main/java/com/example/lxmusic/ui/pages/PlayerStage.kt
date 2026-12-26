@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class
)
@file:Suppress("DEPRECATION")

package com.example.lxmusic.ui.pages
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.LxPressSurface
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

/*
 * 播放器单页面（合并原 PlayerPage + LyricsPage）：
 * 顶栏 / 进度条 / 控制栏固定不动，中间区域卡片式翻页（0=封面卡 1=歌词卡）。
 * 背景由 MainActivity 舞台层共享渲染，翻页时背景与四周 UI 完全静止。
 */

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import com.example.lxmusic.ui.design.LxSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import com.example.lxmusic.ui.animation.sharedCoverTarget
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.lxmusic.ui.components.VinylPlayerCover
import androidx.annotation.OptIn as AndroidXOptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.example.lxmusic.KuGouApi
import com.example.lxmusic.PlayerProgress
import com.example.lxmusic.PlayerService
import com.example.lxmusic.R
import com.example.lxmusic.SleepTimerUiState
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.SleepTimerContent
import com.example.lxmusic.ui.components.PlayerAddToPlaylistSheet
import com.example.lxmusic.ui.components.formatSleepRemain
import com.example.lxmusic.ui.components.WaveformSlider
import com.example.lxmusic.ui.components.MinimalistProgressSection
import com.example.lxmusic.ui.components.MinimalistFullControls
import com.example.lxmusic.ui.lyrics.LyricEntry
import com.example.lxmusic.ui.lyrics.LyricSeekHapticFeedback
import com.example.lxmusic.ui.lyrics.NeriAdvancedLyricsView
import com.example.lxmusic.ui.lyrics.MeiloxLiquidLyricsView
import com.example.lxmusic.ui.lyrics.SyncedLyricsView
import com.example.lxmusic.ui.lyrics.hasInstrumentalPlaceholder
import com.example.lxmusic.ui.lyrics.hasOfficialWordTimedLyrics
import com.example.lxmusic.ui.lyrics.parseNeteaseLyricsAuto
import com.example.lxmusic.ui.lyrics.rememberLyricSeekHapticFeedback
import com.example.lxmusic.ui.lyrics.resolveLyricPreviewTimeMs
import com.example.lxmusic.ui.lyrics.shouldReleaseLyricSeekPreview
import com.example.lxmusic.util.formatDuration
import com.example.lxmusic.util.parseLrcLine
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.lxmusic.ui.components.resolveCoverModel
import com.example.lxmusic.ui.player.PlayerFlightPiece
import com.example.lxmusic.ui.player.PlayerFlightText
import com.example.lxmusic.ui.player.PlayerPagerArtworkOverlay
import com.example.lxmusic.ui.player.PlayerPagerArtworkState
import com.example.lxmusic.ui.player.PlayerPagerRole
import com.example.lxmusic.ui.player.playerFlightEndpoint
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 歌词时间提前量（毫秒）：LRC 歌词时间戳普遍比实际演唱滞后，
 * 正值 = 歌词提前显示，弥补滞后感。改这一个值即可同时调整
 * 预览条与歌词卡（逐字与不逐字都生效）。
 */
private val LYRIC_TIME_OFFSET_MS = 300L

/**
 * 播放器单页面：顶栏 / 进度条 / 控制栏固定，中间卡片区 HorizontalPager（0=封面卡 1=歌词卡）。
 * 拖动进度条时封面卡与歌词卡的歌词预览实时联动（共享 isSeeking/sliderPosition）。
 */
/** 播放页封面的最终落点：矩形（根坐标 px）与圆角（px） */
data class PlayerCoverTarget(val bounds: Rect, val cornerRadiusPx: Float)

/** 播放页顶栏文字的最终落点：矩形 + 字号 + 颜色（展开时文字从播放条飞到这里） */
data class PlayerTextFlightTarget(val bounds: Rect, val fontSizeSp: Float, val color: androidx.compose.ui.graphics.Color)

@AndroidXOptIn(UnstableApi::class)
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlayerStage(
    song: SongInfo,
    isPlaying: Boolean,
    progress: StateFlow<PlayerProgress>,
    // 当前解码音频格式（采样率/位深，来自 PlayerService 的 ExoPlayer；仅专辑页显示）
    audioFormat: androidx.media3.common.Format? = null,
    pagerState: PagerState,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onPlaylistClick: () -> Unit = {},
    playMode: Int = 0,
    onPlayModeChange: (Int) -> Unit = {},
    isFavorite: Boolean = false,
    onFavoriteClick: () -> Unit = {},
    // 睡眠定时（菜单-睡眠定时；状态由 PlayerService.sleepTimerFlow 提供，服务内存活）
    onStartSleepTimer: (minutes: Int, extendOnSongEnd: Boolean) -> Unit = { _, _ -> },
    onStopSleepTimer: () -> Unit = {},
    // 播放器菜单 → 独立页面（声音设置 / 均衡器）
    onOpenSoundSettings: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    // 封面/背景旋转相位（由 MainActivity 舞台层统一驱动）
    // 封面/背景旋转相位：延迟读取提供器（MainActivity 舞台层传入 { animatable.value }）。
    // 只允许在 graphicsLayer/drawBehind 等绘制阶段 lambda 里调用——
    // 若在组合期读取（旧实现直接传 Float），无限旋转动画会以 60fps 重组整个播放页
    rotationAngle: () -> Float = { 0f },
    isRoundAlbum: Boolean = false,
    isRotating: Boolean = false,
    isVinylStyle: Boolean = false,
    isVinylPointer: Boolean = false,
    isVinylBase: Boolean = false,
    songIndex: Int = 0,
    queueSize: Int = 1,
    // 仅用于深色背景下的前景取色（背景本体在舞台层）
    playerDynamicBg: Boolean = false,
    playerBgEnhance: Boolean = false,
    playerHyperBg: Boolean = false,
    playerFluidAmbientBg: Boolean = false,
    playerMeshBg: Boolean = false,
    playerCoverBlurBg: Boolean = false,
    playerLyricBlur: Boolean = false,
    playerLyricBlurAmount: Float = 10f,
    // 逐字歌词动效（设置-播放器设置；与 MeiloX 液态歌词互斥，2026-10 起新默认为液态歌词；关闭=整行高亮）
    playerLyricsWordEffect: Boolean = true,
    playerMeiloxLyrics: Boolean = false,
    // 翻译条目（网易云 tlyric / QQ trans 经 ±450ms 容差对齐，两个歌词视图共用）
    translatedLyrics: List<LyricEntry>? = null,
    playerWaveformSlider: Boolean = false,
    playerLyricsSeekPreview: Boolean = true,
    // 播放器 UI 显示设置（设置-播放器设置，默认全开启）
    playerTapCoverToLyrics: Boolean = true,
    playerMinimalistControls: Boolean = true,
    playerShowTopFavorite: Boolean = true,
    // 歌词页「隐藏歌词界面控制面板」（播放器菜单-歌词设置，实时生效并持久化）
    playerLyricsHideControls: Boolean = false,
    onPlayerLyricsHideControlsChange: (Boolean) -> Unit = {},
    // 歌词显示（播放器菜单-歌词设置，实时生效并持久化）
    // 两套独立：lyric* = 歌词页（歌词卡）；coverLyric* = 主页（封面卡歌词预览条），互不互通
    lyricFontSize: Float = 35f,
    onLyricFontSizeChange: (Float) -> Unit = {},
    // 松手才落盘：拖动过程只走 Change（内存态实时预览），避免每帧全文件重写 settings XML
    onLyricFontSizePersist: (Float) -> Unit = {},
    lyricFontWeight: Float = 600f,
    onLyricFontWeightChange: (Float) -> Unit = {},
    onLyricFontWeightPersist: (Float) -> Unit = {},
    lyricAlignment: String = "left",
    onLyricAlignmentChange: (String) -> Unit = {},
    coverLyricFontSize: Float = 16f,
    onCoverLyricFontSizeChange: (Float) -> Unit = {},
    onCoverLyricFontSizePersist: (Float) -> Unit = {},
    coverLyricFontWeight: Float = 500f,
    onCoverLyricFontWeightChange: (Float) -> Unit = {},
    onCoverLyricFontWeightPersist: (Float) -> Unit = {},
    coverLyricAlignment: String = "left",
    onCoverLyricAlignmentChange: (String) -> Unit = {},
    lyricsText: String? = null,
    // ===== 展开动画共享元素（对齐 CurrentMusicX）=====
    // 上报封面最终落点（根坐标 px + 圆角 px）：播放条上的小封面沿弧线飞到这里
    onCoverTarget: (PlayerCoverTarget?) -> Unit = {},
    // 飞行期间隐藏真实封面（1=正常显示）
    coverAlpha: () -> Float = { 1f },
    // 顶栏文字落点（歌名 / 歌手）：展开时文字从播放条飞到这里
    onTitleTarget: ((PlayerTextFlightTarget?) -> Unit)? = null,
    onArtistTarget: ((PlayerTextFlightTarget?) -> Unit)? = null,
    // 私人漫游（按当前平台传入）：作为封面页右滑拉出的侧页
    roamingController: com.example.lxmusic.data.roaming.PersonalRoamingController? = null,
    roamingLoggedIn: Boolean = false,
    onRoamingLogin: () -> Unit = {},
    // 侧页是否打开：上报给播放页外层的下拉收起手势，侧页打开时禁用收起，避免冲突
    onSidePageActiveChange: (Boolean) -> Unit = {},
    // 动态背景（由 MainActivity 传入）：要画在侧页布局的前景层里，这样拖侧页时
    // 背景跟着播放器页面一起缩放/位移；封面页与歌词页共用这一层动态背景。
    backdrop: @Composable () -> Unit = {}
) {
    // 页码：封面 0 / 歌词 1。私人漫游不再是 pager 的一页，改成封面页右滑拉出的侧页
    // （移植参考项目的 PlayerSidePageLayout：跟手拖动 + 前景缩小右移 + 侧页从底下露出）
    val roamingEnabled = roamingController != null
    val coverPageIndex = 0
    val lyricsPageIndex = 1
    val progressState by progress.collectAsState()
    val currentPosition = progressState.positionMs
    val totalDuration = progressState.durationMs
    val scope = rememberCoroutineScope()
    // 方形封面圆角（px）：上报给展开动画的封面飞行层
    val coverCornerPx = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }
    // 睡眠定时状态（PlayerService 静态流：退出页面/重开仍持续显示，任务结束或手动关闭才消失）
    val sleepTimerState by PlayerService.sleepTimerFlow.collectAsState()

    // 切歌方向追踪（用于黑胶唱片飞入/飞出物理动效方向判定）
    var lastSongIndex by remember { mutableIntStateOf(songIndex) }
    var isNextSong by remember { mutableStateOf(true) }
    if (songIndex != lastSongIndex) {
        isNextSong = if (lastSongIndex == queueSize - 1 && songIndex == 0) {
            true
        } else if (lastSongIndex == 0 && songIndex == queueSize - 1) {
            false
        } else {
            songIndex >= lastSongIndex
        }
        lastSongIndex = songIndex
    }

    // ===== 共享状态（进度条 ↔ 歌词预览联动；MutableState 引用供底部组件读写） =====
    val isSeekingState = remember { mutableStateOf(false) }
    var isSeeking by isSeekingState
    val sliderPositionState = remember { mutableFloatStateOf(currentPosition.toFloat()) }
    var sliderPosition by sliderPositionState
    val pendingPreviewState = remember { mutableStateOf<Long?>(null) }
    var pendingSeekPreviewPositionMs by pendingPreviewState
    var showPlayerMenu by remember { mutableStateOf(false) }
    // 播放器菜单 →「添加到歌单」半屏页（当前平台官方自建歌单多选）
    var showAddToPlaylistSheet by remember { mutableStateOf(false) }
    // 菜单直达子页：null = 主菜单；点击顶栏定时图标可直接进睡眠定时页
    var playerMenuSubPage by remember { mutableStateOf<String?>(null) }

    // 歌曲音频规格信息（原子缓存 + 单向锁定，杜绝异步多源竞争和二次跳动）
    val audioInfoCache = remember { mutableMapOf<String, String>() }
    var currentAudioInfo by remember(song.filePath) {
        val staticExt = song.filePath.substringAfterLast('.', "").takeIf { it.isNotBlank() && !it.startsWith("http") }
        val initial = audioInfoCache[song.filePath] ?: buildAudioInfoText(
            audioFormat = audioFormat,
            extName = staticExt ?: KuGouApi.lastExtName,
            bitRate = KuGouApi.lastBitRate,
            filePath = song.filePath
        )
        if (initial != null) {
            audioInfoCache[song.filePath] = initial
        }
        mutableStateOf(initial)
    }

    LaunchedEffect(song.filePath, audioFormat) {
        if (currentAudioInfo != null && audioInfoCache.containsKey(song.filePath)) return@LaunchedEffect
        var resolved = buildAudioInfoText(
            audioFormat = audioFormat,
            extName = KuGouApi.lastExtName ?: song.filePath.substringAfterLast('.', "").takeIf { it.isNotBlank() && !it.startsWith("http") },
            bitRate = KuGouApi.lastBitRate,
            filePath = song.filePath
        )
        if (resolved == null) {
            repeat(10) {
                delay(200)
                resolved = buildAudioInfoText(
                    audioFormat = audioFormat,
                    extName = KuGouApi.lastExtName ?: song.filePath.substringAfterLast('.', "").takeIf { it.isNotBlank() && !it.startsWith("http") },
                    bitRate = KuGouApi.lastBitRate,
                    filePath = song.filePath
                )
                if (resolved != null) return@repeat
            }
        }
        val finalInfo = resolved ?: "44.1kHz 320k MP3"
        audioInfoCache[song.filePath] = finalInfo
        currentAudioInfo = finalInfo
    }

    // 定时更新播放进度
    LaunchedEffect(progressState.positionMs, isSeeking) {
        if (!isSeeking) {
            sliderPosition = progressState.positionMs.toFloat()
        }
    }

    // 歌词解析（两卡共享；拖动进度条时跟随预览）
    val lyricText = lyricsText?.takeIf { it.isNotBlank() }
        ?: song.lyrics?.takeIf { it.isNotBlank() }
    // 歌名带伴奏标记，或歌词内容是音源塞的"无歌词"占位行 → 按"纯音乐"展示
    val isInstrumentalLyric = hasInstrumentalPlaceholder(lyricText.orEmpty()) ||
        song.title.contains("伴奏") ||
        song.title.contains("Instrumental") ||
        song.title.contains("纯音乐")
    val lyricEntries = remember(lyricText) {
        lyricText?.let { parseNeteaseLyricsAuto(it) }?.takeIf { it.isNotEmpty() }
            ?: emptyList()
    }
    // 封面卡歌词预览条是否可启用逐字：只有官方逐字时间轴才开，普通 LRC 退化为整行高亮
    val hasOfficialWordLyrics = remember(lyricText) { hasOfficialWordTimedLyrics(lyricText) }
    val lyricPreviewTimeMs = resolveLyricPreviewTimeMs(
        isDraggingSlider = isSeeking,
        sliderPreviewPositionMs = sliderPosition.toLong(),
        pendingSeekPreviewPositionMs = pendingSeekPreviewPositionMs,
        playbackPositionMs = currentPosition
    )
    LaunchedEffect(currentPosition, pendingSeekPreviewPositionMs) {
        val pending = pendingSeekPreviewPositionMs ?: return@LaunchedEffect
        if (shouldReleaseLyricSeekPreview(currentPosition, pending)) {
            pendingSeekPreviewPositionMs = null
        }
    }

    val durationState = rememberUpdatedState(totalDuration)
    val lyricHaptic = rememberLyricSeekHapticFeedback(lyricEntries)

    // 深色动态背景（流体/封面模糊/动态渐变/背景图片/灵动流体背景/MeiloX 网格渐变）开启时强制白色前景，保证文字与图标可读；
    // 默认关闭背景时跟随主题表面色（浅色主题下为深色/黑色），主页与歌词页保持一致
    val deepBackdrop = playerHyperBg || playerCoverBlurBg || playerDynamicBg || playerBgEnhance || playerFluidAmbientBg || playerMeshBg
    val uiTint = if (deepBackdrop) Color.White else MaterialTheme.colorScheme.onSurface
    val uiTintVariant = if (deepBackdrop) {
        Color.White.copy(alpha = 0.75f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val primaryColor = MaterialTheme.colorScheme.primary
    val progressRatio = if (totalDuration > 0) {
        sliderPosition / totalDuration.toFloat()
    } else 0f

    // 歌词显示配置（菜单实时调节）：粗细 100-900 取整，排版映射到 TextAlign
    val lyricFontWeightValue = FontWeight(lyricFontWeight.roundToInt().coerceIn(100, 900))
    val lyricTextAlign = when (lyricAlignment) {
        "left" -> TextAlign.Start
        "right" -> TextAlign.End
        else -> TextAlign.Center
    }
    // 封面卡歌词预览条配置（独立一套，与歌词页不互通）
    val coverLyricFontWeightValue = FontWeight(coverLyricFontWeight.roundToInt().coerceIn(100, 900))
    val coverLyricTextAlign = when (coverLyricAlignment) {
        "left" -> TextAlign.Start
        "right" -> TextAlign.End
        else -> TextAlign.Center
    }
    // 音频参数文本（仅专辑页显示）：采样率 + 位深 + 格式（如 "44.1kHz 16bit FLAC" 或 "44.1kHz 320k MP3"）；
    val audioInfoText = if (pagerState.currentPage == coverPageIndex) currentAudioInfo else null

    // ===== 封面页 ↔ 歌词页共享飞行（CurrentMusicX PlayerPagerArtwork 移植，混合端点版）=====
    // 所有封面形态都参与共享封面飞行：黑胶/唱片机样式用盘芯封面做飞行端点（与圆形一致），
    // 黑胶盘/指针/底座在滑动开始的那一小段淡出，落到歌词页后由顶部小封面接管。
    val isAnyVinylCover = isRoundAlbum && (isVinylStyle || isVinylPointer || isVinylBase)
    val pagerArtworkState = remember { PlayerPagerArtworkState() }
    pagerArtworkState.enabled = true
    // 只在两页之间（0<progress<1）判定飞行中：在 graphicsLayer 里读，不触发整页重组
    val pagerFlightActive: () -> Boolean = remember(pagerState, pagerArtworkState) {
        {
            val p = pagerState.currentPage + pagerState.currentPageOffsetFraction
            pagerArtworkState.enabled && pagerArtworkState.ready && p > 0.0005f && p < 0.9995f
        }
    }

    // ===== 横屏适配（参考 folia 宽屏双栏）：左栏=信息+封面 | 右栏=进度+歌词+控制 =====
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // 歌词渲染（竖屏 pager 页1 与横屏右栏共用）：含歌曲切换过渡与两种歌词视图分支
    val lyricsStage: @Composable () -> Unit = {
        val smoothGlideEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
        val glideDurationMs = 380

        AnimatedContent(
            targetState = song,
            transitionSpec = {
                if (isNextSong) {
                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                    ) { fullWidth -> (fullWidth * 0.35f).toInt() } + fadeIn(animationSpec = tween(220)))
                        .togetherWith(
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                            ) { fullWidth -> (-fullWidth * 0.35f).toInt() } + fadeOut(animationSpec = tween(180))
                        )
                } else {
                    (slideInHorizontally(
                        animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                    ) { fullWidth -> (-fullWidth * 0.35f).toInt() } + fadeIn(animationSpec = tween(220)))
                        .togetherWith(
                            slideOutHorizontally(
                                animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                            ) { fullWidth -> (fullWidth * 0.35f).toInt() } + fadeOut(animationSpec = tween(180))
                        )
                }
            },
            contentKey = { it.filePath },
            label = "lyricsTransition",
            modifier = Modifier.fillMaxSize()
        ) { targetSong ->
            val currentOrTargetLyricText = remember(targetSong.filePath, lyricsText) {
                if (targetSong.filePath == song.filePath) {
                    lyricsText?.takeIf { it.isNotBlank() } ?: targetSong.lyrics?.takeIf { it.isNotBlank() }
                } else {
                    com.example.lxmusic.data.LyricRepository.getMemoryCachedLyric(targetSong)
                        ?: targetSong.lyrics?.takeIf { it.isNotBlank() }
                }
            }
            val currentOrTargetEntries = remember(currentOrTargetLyricText) {
                currentOrTargetLyricText?.let { parseNeteaseLyricsAuto(it) }?.takeIf { it.isNotEmpty() }
                    ?: emptyList()
            }
            // 翻译只对应当前已拉取的歌曲；过渡目标歌曲翻译未就绪时先不传
            val currentOrTargetTranslations = remember(targetSong.filePath, translatedLyrics) {
                if (targetSong.filePath == song.filePath) translatedLyrics else null
            }

            if (playerMeiloxLyrics) {
                MeiloxLiquidLyricsView(
                    lyrics = currentOrTargetEntries,
                    currentTimeMs = lyricPreviewTimeMs,
                    lyricOffsetMs = LYRIC_TIME_OFFSET_MS,
                    isPlaying = isPlaying,
                    playbackSpeed = 1f,
                    onSeekTo = onSeek,
                    onLyricLongClick = { entry ->
                        onSeek(entry.startTimeMs)
                    },
                    rawLyrics = currentOrTargetLyricText,
                    translatedLyrics = currentOrTargetTranslations,
                    emptyStateText = if (isInstrumentalLyric) "纯音乐" else "暂无歌词",
                    showLyricTranslation = true,
                    textColor = uiTint,
                    fontSize = lyricFontSize.sp,
                    fontWeight = lyricFontWeightValue,
                    textAlign = lyricTextAlign,
                    translationFontSize = (lyricFontSize * 0.7f).sp,
                    // 景深虚化开关/强度：MeiloX 模式原来写死 useBlurEffect=true，设置无效
                    lyricBlurEnabled = playerLyricBlur,
                    lyricBlurAmount = (playerLyricBlurAmount * 0.3f).coerceIn(0f, 8f),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp)
                )
            } else {
                NeriAdvancedLyricsView(
                    lyrics = currentOrTargetEntries,
                    currentTimeMs = lyricPreviewTimeMs,
                    lyricOffsetMs = LYRIC_TIME_OFFSET_MS,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 20.dp),
                    textColor = uiTint,
                    fontSize = lyricFontSize.sp,
                    fontWeight = lyricFontWeightValue,
                    textAlign = lyricTextAlign,
                    translationFontSize = (lyricFontSize * 0.7f).sp,
                    rawLyrics = currentOrTargetLyricText,
                    translatedLyrics = currentOrTargetTranslations,
                    emptyStateText = if (isInstrumentalLyric) "纯音乐" else "暂无歌词",
                    // 这里只传设置开关；视图内部会按目标歌 rawLyrics 是否为官方逐字再判定，
                    // 无官方逐字时自动退整行高亮（切歌过渡时也不会沿用上一首状态）
                    karaokeEnabled = playerLyricsWordEffect,
                    lyricBlurEnabled = playerLyricBlur,
                    lyricBlurAmount = playerLyricBlurAmount,
                    isPlaying = isPlaying,
                    animateViewportScroll = !isSeeking,
                    onSeekTo = onSeek
                )
            }
        }
    }

    // 进度条区域坐标：漫游侧页的手势要避开它（否则拖进度条会被当成「右滑开漫游」）
    // 底部控制区坐标（两页各一份，随页面滑动；侧页手势用当前页的排除区）
    var coverBottomArea by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var lyricsBottomArea by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }

    // 进度条区（歌词卡紧凑模式进度条）：竖屏嵌在控制栏顶部、横屏独立在右栏顶部，提到分支外共用
    val compactProgressSection: @Composable () -> Unit = {
        Box {
        PlayerProgressSection(
            isSeekingState = isSeekingState,
            sliderPositionState = sliderPositionState,
            pendingPreviewState = pendingPreviewState,
            progressRatio = progressRatio,
            totalDuration = totalDuration,
            currentPosition = currentPosition,
            durationState = durationState,
            lyricHaptic = lyricHaptic,
            playerLyricsSeekPreview = playerLyricsSeekPreview,
            playerWaveformSlider = playerWaveformSlider,
            playerMinimalistControls = playerMinimalistControls,
            deepBackdrop = deepBackdrop,
            primaryColor = primaryColor,
            uiTint = uiTint,
            uiTintVariant = uiTintVariant,
            isPlaying = isPlaying,
            isWaiting = progressState.isWaiting,
            onSeek = onSeek,
            audioInfo = null
        )
        }
    }

    // ===== 横屏双栏布局（左：信息+封面；右：进度+歌词+控制；参考 folia 宽屏沉浸歌词） =====
    // ===== 底部控制区（进度条 + 时间 + 控制栏）=====
    // 用户要求：切页时底部控件跟着页面一起横向滑动（不再固定在底部、切完歌词页才消失）。
    // 所以它改成了每一页内容的一部分：封面页 / 歌词页各画一份（滑走滑入都由 Pager 带动）。
    val playerBottomControls: @Composable (onPlaced: (androidx.compose.ui.layout.LayoutCoordinates) -> Unit) -> Unit = { onPlaced ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned(onPlaced)
        ) {
            PlayerProgressSection(
                isSeekingState = isSeekingState,
                sliderPositionState = sliderPositionState,
                pendingPreviewState = pendingPreviewState,
                progressRatio = progressRatio,
                totalDuration = totalDuration,
                currentPosition = currentPosition,
                durationState = durationState,
                lyricHaptic = lyricHaptic,
                playerLyricsSeekPreview = playerLyricsSeekPreview,
                playerWaveformSlider = playerWaveformSlider,
                playerMinimalistControls = playerMinimalistControls,
                deepBackdrop = deepBackdrop,
                primaryColor = primaryColor,
                uiTint = uiTint,
                uiTintVariant = uiTintVariant,
                isPlaying = isPlaying,
                isWaiting = progressState.isWaiting,
                onSeek = onSeek,
                audioInfo = audioInfoText
            )
            Spacer(modifier = Modifier.height(if (playerMinimalistControls) 8.dp else 12.dp))
            PlayerFullControls(
                compactProgressSection = compactProgressSection,
                isLyricsCompact = false,
                isPlaying = isPlaying,
                playMode = playMode,
                onPlayModeChange = onPlayModeChange,
                onPrevious = onPrevious,
                onNext = onNext,
                onPlayPause = onPlayPause,
                onPlaylistClick = onPlaylistClick,
                deepBackdrop = deepBackdrop,
                primaryColor = primaryColor,
                uiTint = uiTint,
                uiTintVariant = uiTintVariant,
                playerMinimalistControls = playerMinimalistControls
            )
            Spacer(modifier = Modifier.height(LxSpacing.s))
        }
    }

    if (isLandscape) {
        // 右栏翻页状态（页0=歌曲信息+进度+控制；页1=歌词）；点击左侧封面可切页
        val landscapePagerState = rememberPagerState(pageCount = { 2 })
        Box(Modifier.fillMaxSize()) {
        backdrop()
        Row(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // ===== 左栏：只有专辑封面本体（自动适配圆形/方形/黑胶等形态，无信息/无歌词预览）=====
            Box(
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
                    // 封面整体缩小：通过加大栏内留白控制（对圆盘/方形/黑胶各种形态统一生效）
                    .padding(start = 34.dp, end = 30.dp, top = 24.dp, bottom = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                PlayerCoverCard(
                    song = song,
                    isRoundAlbum = isRoundAlbum,
                    isRotating = isRotating,
                    isVinylStyle = isVinylStyle,
                    isVinylPointer = isVinylPointer,
                    isVinylBase = isVinylBase,
                    isNextSong = isNextSong,
                    rotationAngle = rotationAngle,
                    uiTint = uiTint,
                    uiTintVariant = uiTintVariant,
                    lyricEntries = lyricEntries,
                    isInstrumentalLyric = isInstrumentalLyric,
                    lyricPreviewTimeMs = lyricPreviewTimeMs,
                    lyricFontSize = coverLyricFontSize,
                    lyricFontWeight = coverLyricFontWeightValue,
                    lyricTextAlign = coverLyricTextAlign,
                    karaokeEnabled = playerLyricsWordEffect && hasOfficialWordLyrics,
                    lyricBlurEnabled = playerLyricBlur,
                    lyricBlurAmount = playerLyricBlurAmount,
                    isPlaying = isPlaying,
                    isSeeking = isSeeking,
                    // 点击封面 = 右栏翻页（信息页 ↔ 歌词页）
                    tapCoverToLyrics = true,
                    onSeekTo = onSeek,
                    onOpenLyrics = {
                        scope.launch {
                            val target = if (landscapePagerState.currentPage == 0) 1 else 0
                            landscapePagerState.animateScrollToPage(target)
                        }
                    },
                    // 横屏左栏只要纯封面：隐藏封面下方歌词预览条
                    showLyricPreview = false,
                    onCoverTarget = onCoverTarget,
                    coverAlpha = coverAlpha
                )
            }
            // ===== 右栏：横向翻页（页0 默认=歌曲信息+进度+控制；页1=歌词，滑动切换）=====
            HorizontalPager(
                state = landscapePagerState,
                modifier = Modifier
                    .weight(0.5f)
                    .fillMaxHeight()
                    .padding(end = 12.dp)
            ) { page ->
                if (page == 0) {
                    // 页0（默认）：歌曲信息 + 进度条 + 播放控制
                    // 统一对齐策略：所有行共用同一水平边距容器（响应式：按栏宽比例、限幅）；
                    // 进度条/控制栏传 Modifier.fillMaxWidth() 关闭各自内置 20dp 边距 →
                    // 歌名/❤️/⋮、进度条两端、时间、模式/列表按钮全部落在同两条竖线上；
                    // 左侧封面点击、右滑/左滑可切到歌词页（page 1）
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        // 响应式水平边距：随栏宽等比缩放（不同屏幕尺寸下观感一致）
                        val hPad = (maxWidth * 0.055f).coerceIn(18.dp, 40.dp)
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                // 右侧再多留一段：距屏幕右边距更大
                                .padding(start = hPad, end = hPad + 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // 顶部弹性 0.9（原 0.35）：照参考图比例——顶部留白加大，整组元素上移
                            Spacer(modifier = Modifier.weight(1.5f))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = song.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Start,
                                        color = uiTint
                                    )
                                    Text(
                                        text = song.artist.ifEmpty { "未知歌手" },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Start,
                                        color = uiTintVariant
                                    )
                                }
                                // 精确 24dp 图标盒（非 48dp 触摸盒）：图标视觉边界与进度条右端严格对齐
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .lxClickable(onClick = onFavoriteClick),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isFavorite) LxIcons.Favorite else LxIcons.FavoriteBorder,
                                        contentDescription = if (isFavorite) "取消喜欢" else "喜欢",
                                        modifier = Modifier.size(24.dp),
                                        tint = if (isFavorite) Color(0xFFE57373) else uiTintVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(LxSpacing.m))
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clickable {
                                            playerMenuSubPage = null
                                            showPlayerMenu = true
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = LxIcons.MoreVert,
                                        contentDescription = stringResource(R.string.action_more),
                                        modifier = Modifier.size(24.dp),
                                        tint = uiTint
                                    )
                                }
                            }
                            // 信息行 ↔ 进度条间距 26dp（原 40dp，贴近参考图比例）
                            Spacer(modifier = Modifier.height(LxSpacing.s))
                            // 进度条：关闭内置边距（modifier 覆盖默认 20dp），与外层容器同边界
                            PlayerProgressSection(
                                isSeekingState = isSeekingState,
                                sliderPositionState = sliderPositionState,
                                pendingPreviewState = pendingPreviewState,
                                progressRatio = progressRatio,
                                totalDuration = totalDuration,
                                currentPosition = currentPosition,
                                durationState = durationState,
                                lyricHaptic = lyricHaptic,
                                playerLyricsSeekPreview = playerLyricsSeekPreview,
                                playerWaveformSlider = playerWaveformSlider,
                                playerMinimalistControls = playerMinimalistControls,
                                deepBackdrop = deepBackdrop,
                                primaryColor = primaryColor,
                                uiTint = uiTint,
                                uiTintVariant = uiTintVariant,
                                isPlaying = isPlaying,
                                isWaiting = progressState.isWaiting,
                                onSeek = onSeek,
                                audioInfo = null,
                                modifier = Modifier.fillMaxWidth()
                            )
                            // 进度条 ↔ 控制块间距缩小：中间弹性（原约 11dp）改为固定 6dp
                            Spacer(modifier = Modifier.height(6.dp))
                            PlayerFullControls(
                                compactProgressSection = compactProgressSection,
                                isLyricsCompact = false,
                                isPlaying = isPlaying,
                                playMode = playMode,
                                onPlayModeChange = onPlayModeChange,
                                onPrevious = onPrevious,
                                onNext = onNext,
                                onPlayPause = onPlayPause,
                                onPlaylistClick = onPlaylistClick,
                                deepBackdrop = deepBackdrop,
                                primaryColor = primaryColor,
                                uiTint = uiTint,
                                uiTintVariant = uiTintVariant,
                                playerMinimalistControls = playerMinimalistControls,
                                modifier = Modifier.fillMaxWidth(),
                                // 横屏：控制键行微上移（4dp，原 20dp 过紧，照参考图放松）
                                playRowLift = 24.dp,
                                // 横屏：模式/列表上移 32dp——缩小与播放键组的空白、加大底部留白
                                bottomRowLift = 32.dp
                            )
                                // 底部弹性 1.6（原 0.75）：照参考图比例——底部留白大幅加大，整组上移
                                Spacer(modifier = Modifier.weight(1.6f))
                        }
                    }
                } else {
                    // 页1：歌词（与竖屏歌词卡一致）；左侧封面点击可切回本页
                    Box(modifier = Modifier.fillMaxSize()) {
                        lyricsStage()
                    }
                }
            }
        }
        }
    }

    if (!isLandscape) {
    // 侧页（还原 CurrentMusicX PlayerSidePageLayout 手感）：
    //  封面页向右滑 → 私人漫游（没有漫游数据源时不允许）
    //  歌词页向左滑 → 歌曲详情（歌曲介绍）
    val sidePageState = remember { com.example.lxmusic.ui.roaming.PlayerSidePageState(scope) }
    val latestOnSidePageActiveChange by rememberUpdatedState(onSidePageActiveChange)
    LaunchedEffect(sidePageState.active) {
        latestOnSidePageActiveChange(sidePageState.active)
    }
    DisposableEffect(Unit) {
        onDispose { latestOnSidePageActiveChange(false) }
    }
    // 侧页打开时，返回键先翻回播放器（而不是直接收起整个播放器）
    androidx.activity.compose.BackHandler(enabled = sidePageState.active) {
        sidePageState.close()
    }
    com.example.lxmusic.ui.roaming.PlayerSidePageLayout(
        state = sidePageState,
        enabled = true,
        openingDirection = {
            // 与参考一致：位置不在停稳态（正在横滑）→ 不允许开侧页；
            // （「封面页滑到歌词页末尾不继续滑出侧页」由 PlayerSidePageLayout 的 gestureStartDirection 处理）
            // 封面页向右（+1，私人漫游，当前平台没有漫游控制器时 0）；歌词页向左（-1，歌曲详情）
            when {
                kotlin.math.abs(pagerState.currentPageOffsetFraction) > 0.001f -> 0f
                pagerState.currentPage == coverPageIndex -> if (roamingController != null) 1f else 0f
                else -> -1f
            }
        },
        pagerScrolling = { pagerState.isScrollInProgress },
        // 底部进度条/控制栏区域排除：从那里起手的横向拖动不翻侧页
        excludedArea = { if (pagerState.currentPage == coverPageIndex) coverBottomArea else lyricsBottomArea },
        side = {
            val controller = roamingController
            if (controller != null && sidePageState.direction > 0f) {
                com.example.lxmusic.ui.roaming.PlayerRoamingPage(
                    controller = controller,
                    isLoggedIn = roamingLoggedIn,
                    onLogin = onRoamingLogin,
                    onBackToPlayer = { sidePageState.close() },
                    modifier = Modifier.fillMaxSize(),
                    tint = uiTint,
                    tintVariant = uiTintVariant
                )
            } else {
                com.example.lxmusic.ui.roaming.PlayerSideContent(
                    song = song,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    ) {
    // 动态背景放进侧页前景层（跟播放器页面一起缩放位移）；封面页 / 歌词页共用。
    Box(Modifier.fillMaxSize()) {
    backdrop()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ===== 顶栏（固定）：歌名 + 歌手两行（无返回箭头，主页/歌词页共用） =====
        Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 顶栏左侧（与右侧喜欢 / 更多同一行）：
            //  · 封面页 = 原来的歌名/歌手（大字），横滑去歌词页时随进度淡出；
            //  · 歌词页 = 小封面 + 歌名/歌手，封面归位（进度 0.7→1）时渐显。
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 8.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                val coverTitleStyle = MaterialTheme.typography.titleLarge
                val coverArtistStyle = MaterialTheme.typography.bodyMedium
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val p = pagerState.currentPage + pagerState.currentPageOffsetFraction
                            alpha = coverAlpha() * (1f - (p * 2.2f).coerceIn(0f, 1f))
                        },
                ) {
                    Text(
                        text = song.title,
                        style = coverTitleStyle,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        color = uiTint,
                        modifier = Modifier.onGloballyPositioned { c ->
                            onTitleTarget?.invoke(
                                if (!c.isAttached) null else PlayerTextFlightTarget(
                                    bounds = c.boundsInRoot(),
                                    fontSizeSp = coverTitleStyle.fontSize.value,
                                    color = uiTint
                                )
                            )
                        },
                    )
                    Text(
                        text = song.artist.ifEmpty { "未知歌手" },
                        style = coverArtistStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Start,
                        color = uiTintVariant,
                        modifier = Modifier.onGloballyPositioned { c ->
                            onArtistTarget?.invoke(
                                if (!c.isAttached) null else PlayerTextFlightTarget(
                                    bounds = c.boundsInRoot(),
                                    fontSizeSp = coverArtistStyle.fontSize.value,
                                    color = uiTintVariant
                                )
                            )
                        },
                    )
                }
                LyricsPageHeader(
                    song = song,
                    flightState = pagerArtworkState,
                    pagerProgress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
                    uiTint = uiTint,
                    uiTintVariant = uiTintVariant,
                    isRoundAlbum = isRoundAlbum,
                    onCoverClick = { scope.launch { pagerState.animateScrollToPage(coverPageIndex) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            // 睡眠定时进行中：在喜欢按钮左侧显示秒表图标 + 实时倒计时（延长态显示 +分:秒），
            // 任务结束或手动关闭才消失；点击直达睡眠定时页。
            // 对齐：容器与三点按钮同高(48dp)，秒表与心形/三点图标同一水平中心线，倒计时贴底缘不占图标行高
            if (sleepTimerState.active) {
                val sleepRemainMs = if (sleepTimerState.extending) {
                    (totalDuration - currentPosition).coerceAtLeast(0L)
                } else {
                    sleepTimerState.remainingMs
                }
                Box(
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .clickable {
                            playerMenuSubPage = "sleep"
                            showPlayerMenu = true
                        }
                        .size(48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LxIcons.Timer,
                        contentDescription = "睡眠定时",
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(22.dp),
                        tint = uiTint
                    )
                    Text(
                        text = formatSleepRemain(sleepRemainMs, plus = sleepTimerState.extending),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            lineHeight = 12.sp
                        ),
                        color = uiTintVariant,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
            // 顶栏右侧：主页 = 收藏按钮常驻（音质标签移除，收藏移至菜单旁）；
            // 歌词页 = 设置决定收藏/音质标签（淡入淡出过渡）
            Box(
                modifier = Modifier.padding(end = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                if (pagerState.currentPage == coverPageIndex) {
                    LxIconButton(
                        onClick = onFavoriteClick,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isFavorite) LxIcons.Favorite else LxIcons.FavoriteBorder,
                            contentDescription = if (isFavorite) "取消喜欢" else "喜欢",
                            modifier = Modifier.size(24.dp),
                            tint = if (isFavorite) Color(0xFFE57373) else uiTintVariant
                        )
                    }
                } else {
                    val showTopFavorite = pagerState.currentPage == lyricsPageIndex && playerShowTopFavorite
                    // 用全限定名：Row 作用域内 AnimatedVisibility 会解析到 RowScope 实验版扩展
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showTopFavorite,
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(150))
                    ) {
                        LxIconButton(
                            onClick = onFavoriteClick,
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(
                                imageVector = if (isFavorite) LxIcons.Favorite else LxIcons.FavoriteBorder,
                                contentDescription = if (isFavorite) "取消喜欢" else "喜欢",
                                modifier = Modifier.size(24.dp),
                                tint = if (isFavorite) Color(0xFFE57373) else uiTintVariant
                            )
                        }
                    }
                    val qualityLabel = remember(currentAudioInfo) {
                        val info = currentAudioInfo ?: ""
                        when {
                            info.contains("FLAC") -> "FLAC"
                            info.contains("APE") -> "APE"
                            info.contains("WAV") -> "WAV"
                            info.contains("24bit") || info.contains("96kHz") || info.contains("192kHz") -> "Hi-Res"
                            info.contains("320k") -> "HQ 320"
                            info.contains("128k") -> "SQ 128"
                            info.contains("256k") -> "256k"
                            else -> info.substringAfterLast(' ', "").takeIf { it.isNotBlank() }
                        }
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = !showTopFavorite && !qualityLabel.isNullOrBlank(),
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(150))
                    ) {
                        if (!qualityLabel.isNullOrBlank()) {
                            Surface(
                                shape = LxRadius.xs,
                                color = primaryColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = qualityLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    color = primaryColor
                                )
                            }
                        }
                    }
                }
            }
            // 菜单按钮（主页/歌词页分别弹各自的菜单；歌词设置两套独立）
            LxIconButton(
                onClick = {
                    playerMenuSubPage = null
                    showPlayerMenu = true
                }
            ) {
                Icon(
                    imageVector = LxIcons.MoreVert,
                    contentDescription = stringResource(R.string.action_more),
                    tint = uiTint
                )
            }
        }

        Spacer(modifier = Modifier.height(LxSpacing.l))
        }

        // ===== 中间翻页区（照 CurrentMusicX PlayerScreen：2 页全幅横滑，不再做离屏卡片缩放补丁）=====
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .onGloballyPositioned { pagerArtworkState.setReferenceRoot(it) }
        ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize(),
            beyondViewportPageCount = 1,
            // 与参考一致：禁用过度滚动光效、固定 240ms LinearOutSlowIn 吸附动画；
            // 侧页打开期间 Pager 不响应横滑（除非这一次滑动就是 Pager 自己在拖）
            overscrollEffect = null,
            userScrollEnabled = !sidePageState.active || sidePageState.pagerDragging,
            flingBehavior = PagerDefaults.flingBehavior(
                state = pagerState,
                snapAnimationSpec = tween(240, easing = LinearOutSlowInEasing)
            )
        ) { page ->
            when (page) {
                lyricsPageIndex -> Box(Modifier.fillMaxSize()) {
                    // 歌词页：歌词 + 自己的底部区域（随页面一起滑动）
                    Column(Modifier.fillMaxSize()) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) { lyricsStage() }
                        if (playerLyricsHideControls) {
                            // 隐藏歌词控制面板：左下角小「词」按钮（样式照参考截图），
                            // 点它直达「歌词设置」页，可在里面关掉隐藏模式
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onGloballyPositioned { lyricsBottomArea = it }
                                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 22.dp),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable {
                                            playerMenuSubPage = "lyrics"
                                            showPlayerMenu = true
                                        }
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(RoundedCornerShape(7.dp))
                                            .background(uiTint.copy(alpha = 0.10f))
                                            .border(
                                                1.dp,
                                                uiTintVariant.copy(alpha = 0.55f),
                                                RoundedCornerShape(7.dp)
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = "词",
                                            color = uiTint,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "歌词设置",
                                        color = uiTintVariant,
                                        fontSize = 12.sp,
                                        letterSpacing = 0.6.sp,
                                    )
                                }
                            }
                        } else {
                            playerBottomControls { lyricsBottomArea = it }
                        }
                    }
                }
                else -> Box(
                    Modifier
                        .fillMaxSize()
                        .onGloballyPositioned { pagerArtworkState.setCoverPage(it) }
                ) {
                    Column(Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                    PlayerCoverCard(
                        song = song,
                        isRoundAlbum = isRoundAlbum,
                        isRotating = isRotating,
                        isVinylStyle = isVinylStyle,
                        isVinylPointer = isVinylPointer,
                        isVinylBase = isVinylBase,
                        isNextSong = isNextSong,
                        rotationAngle = rotationAngle,
                        uiTint = uiTint,
                        uiTintVariant = uiTintVariant,
                        lyricEntries = lyricEntries,
                        isInstrumentalLyric = isInstrumentalLyric,
                        lyricPreviewTimeMs = lyricPreviewTimeMs,
                        lyricFontSize = coverLyricFontSize,
                        lyricFontWeight = coverLyricFontWeightValue,
                        lyricTextAlign = coverLyricTextAlign,
                        karaokeEnabled = playerLyricsWordEffect && hasOfficialWordLyrics,
                        lyricBlurEnabled = playerLyricBlur,
                        lyricBlurAmount = playerLyricBlurAmount,
                        isPlaying = isPlaying,
                        isSeeking = isSeeking,
                        tapCoverToLyrics = playerTapCoverToLyrics,
                        onSeekTo = onSeek,
                        onOpenLyrics = { scope.launch { pagerState.animateScrollToPage(lyricsPageIndex) } },
                        onCoverTarget = onCoverTarget,
                        coverAlpha = coverAlpha,
                        pagerFlightState = pagerArtworkState,
                        pagerFlightHidden = pagerFlightActive,
                        pagerFlightProgress = {
                            pagerState.currentPage + pagerState.currentPageOffsetFraction
                        },
                        onTitleTarget = onTitleTarget,
                        onArtistTarget = onArtistTarget,
                    )
                    }
                    playerBottomControls { coverBottomArea = it }
                    }
                }
            }
        }
        // 共享封面/歌名/歌手浮层（仅两页之间绘制，坐标与页面坐标一致）
        // 封面 painter 在浮层外常驻：不能在条件分支里才创建，否则每次刚开始滑动都要重新
        // 异步加载一帧，出现「封面空一下/闪一下」再出来。
        val pagerFlightPainter = rememberAsyncImagePainter(
            model = remember(song.filePath, song.albumArtUri) { song.resolveCoverModel() },
            contentScale = ContentScale.Crop
        )
        PlayerPagerArtworkOverlay(
            state = pagerArtworkState,
            painter = pagerFlightPainter,
            progress = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            rotationDegrees = {
                if (isRoundAlbum && (isRotating || isVinylStyle || isVinylPointer || isVinylBase)) rotationAngle() else 0f
            },
            startCorner = if (isRoundAlbum) 999.dp else 16.dp,
            endCorner = if (isRoundAlbum) 999.dp else 8.dp,
            modifier = Modifier.fillMaxSize(),
        )
        }
        }
    }
    }
    }

    // ===== 播放器菜单（主页菜单 → 封面卡歌词设置；歌词页菜单 → 歌词页歌词设置，两套独立） =====
    if (showPlayerMenu) {
        val onCoverPage = pagerState.currentPage == coverPageIndex
        PlayerMenuSheet(
            onDismiss = { showPlayerMenu = false },
            initialSubPage = playerMenuSubPage,
            sleepTimer = sleepTimerState,
            sleepProgress = progressState,
            onStartSleepTimer = onStartSleepTimer,
            onStopSleepTimer = onStopSleepTimer,
            onOpenSoundSettings = onOpenSoundSettings,
            onOpenEqualizer = onOpenEqualizer,
            onAddToPlaylistClick = {
                showPlayerMenu = false
                showAddToPlaylistSheet = true
            },
            targetLabel = if (onCoverPage) "封面卡歌词" else "歌词页歌词",
            lyricFontSize = if (onCoverPage) coverLyricFontSize else lyricFontSize,
            onLyricFontSizeChange = if (onCoverPage) onCoverLyricFontSizeChange else onLyricFontSizeChange,
            onLyricFontSizePersist = if (onCoverPage) onCoverLyricFontSizePersist else onLyricFontSizePersist,
            lyricFontWeight = if (onCoverPage) coverLyricFontWeight else lyricFontWeight,
            onLyricFontWeightChange = if (onCoverPage) onCoverLyricFontWeightChange else onLyricFontWeightChange,
            onLyricFontWeightPersist = if (onCoverPage) onCoverLyricFontWeightPersist else onLyricFontWeightPersist,
            lyricAlignment = if (onCoverPage) coverLyricAlignment else lyricAlignment,
            onLyricAlignmentChange = if (onCoverPage) onCoverLyricAlignmentChange else onLyricAlignmentChange,
            // 「隐藏歌词界面控制面板」只在歌词页的歌词设置里出现
            showHideControlsOption = !onCoverPage,
            lyricsHideControls = playerLyricsHideControls,
            onLyricsHideControlsChange = onPlayerLyricsHideControlsChange,
        )
    }

    // 播放器菜单 →「添加到歌单」半屏页（独立于菜单，关闭菜单后再打开）
    if (showAddToPlaylistSheet) {
        PlayerAddToPlaylistSheet(
            song = song,
            onDismiss = { showAddToPlaylistSheet = false }
        )
    }
}

// ==================== 底部区域组件 ====================

/** 进度条 + 时间行（主页与歌词卡共用；拖动状态经 MutableState 引用读写，供歌词预览联动） */
@Composable
private fun PlayerProgressSection(
    isSeekingState: MutableState<Boolean>,
    sliderPositionState: MutableState<Float>,
    pendingPreviewState: MutableState<Long?>,
    progressRatio: Float,
    totalDuration: Long,
    currentPosition: Long,
    durationState: State<Long>,
    lyricHaptic: LyricSeekHapticFeedback,
    playerLyricsSeekPreview: Boolean,
    playerWaveformSlider: Boolean,
    playerMinimalistControls: Boolean = true,
    deepBackdrop: Boolean,
    primaryColor: Color,
    uiTint: Color,
    uiTintVariant: Color,
    isPlaying: Boolean,
    isWaiting: Boolean,
    onSeek: (Long) -> Unit,
    // 时间行中间显示的音频参数（如 "44.1kHz 16bit FLAC"）；null = 不显示
    audioInfo: String? = null,
    // 水平边距：默认 20dp（竖屏现状零变化）；横屏传 Modifier.fillMaxWidth()，
    // 由外层统一容器控制边距，保证与歌曲信息行/控制栏左右边界严格对齐
    modifier: Modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)
) {
    if (playerMinimalistControls) {
        MinimalistProgressSection(
            isSeekingState = isSeekingState,
            sliderPositionState = sliderPositionState,
            pendingPreviewState = pendingPreviewState,
            progressRatio = progressRatio,
            totalDuration = totalDuration,
            currentPosition = currentPosition,
            durationState = durationState,
            lyricHaptic = lyricHaptic,
            playerLyricsSeekPreview = playerLyricsSeekPreview,
            deepBackdrop = deepBackdrop,
            primaryColor = primaryColor,
            uiTint = uiTint,
            uiTintVariant = uiTintVariant,
            onSeek = onSeek,
            formatDuration = { formatDuration(it) },
            audioInfo = audioInfo,
            modifier = modifier
        )
    } else {
        val isSeeking = isSeekingState.value
        val sliderPosition = sliderPositionState.value
        Column(
            modifier = modifier
        ) {
            if (playerWaveformSlider) {
                // 波浪进度条（NeriPlayer 移植）
                WaveformSlider(
                    value = progressRatio,
                    onValueChange = { newValue ->
                        sliderPositionState.value = newValue * durationState.value.toFloat()
                        if (playerLyricsSeekPreview) {
                            lyricHaptic.onSeekMove(sliderPositionState.value.toLong())
                        }
                    },
                    onValueChangeFinished = {
                        isSeekingState.value = false
                        pendingPreviewState.value = sliderPositionState.value.toLong()
                        onSeek(sliderPositionState.value.toLong())
                        if (playerLyricsSeekPreview) lyricHaptic.onSeekEnd()
                    },
                    isPlaying = isPlaying,
                    onValueChangeStarted = { _ ->
                        isSeekingState.value = true
                        if (playerLyricsSeekPreview) {
                            lyricHaptic.onSeekStart(sliderPositionState.value.toLong())
                        }
                    },
                    onValueChangeCanceled = {
                        isSeekingState.value = false
                        pendingPreviewState.value = null
                        if (playerLyricsSeekPreview) lyricHaptic.onSeekEnd()
                    },
                    enabled = totalDuration > 0,
                    isPlaybackWaiting = isWaiting,
                    activeTint = if (deepBackdrop) Color.White else primaryColor,
                    inactiveTint = uiTint
                )
            } else {
                // 自定义进度条
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp)
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val width = size.width.toFloat().coerceAtLeast(1f)
                                fun update(x: Float) {
                                    val max = durationState.value.toFloat().coerceAtLeast(1f)
                                    sliderPositionState.value = (x.coerceIn(0f, width) / width) * max
                                }
                                var started = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (!started) {
                                                // 纯点击：跳转到按下位置
                                                started = true
                                                isSeekingState.value = true
                                                update(down.position.x)
                                            }
                                            break
                                        }
                                        if (!started) {
                                            val dx = abs(change.position.x - down.position.x)
                                            val dy = abs(change.position.y - down.position.y)
                                            val slop = viewConfiguration.touchSlop
                                            if (dx > slop || dy > slop) {
                                                if (dx >= dy * 1.1f) {
                                                    // 水平占优：开始拖进度
                                                    started = true
                                                    isSeekingState.value = true
                                                    update(change.position.x)
                                                    change.consume()
                                                } else {
                                                    // 纵向手势放行给整页下拉收起
                                                    break
                                                }
                                            }
                                        } else {
                                            change.consume()
                                            update(change.position.x)
                                        }
                                    }
                                } finally {
                                    if (started) {
                                        isSeekingState.value = false
                                        onSeek(sliderPositionState.value.toLong())
                                    }
                                }
                            }
                        }
                ) {
                    val boxWidthDp = maxWidth
                    val sliderOffset = progressRatio.coerceIn(0f, 1f)
                    val sliderStart = (boxWidthDp * sliderOffset - 6.dp).coerceIn(0.dp, boxWidthDp - 12.dp)

                    // 背景轨道
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(4.dp)
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(2.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    )
                    // 进度
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progressRatio.coerceIn(0f, 1f))
                            .height(4.dp)
                            .align(Alignment.CenterStart)
                            .clip(RoundedCornerShape(2.dp))
                            .background(primaryColor)
                    )
                    // 滑块
                    Box(
                        modifier = Modifier
                            .padding(start = sliderStart)
                            .size(12.dp)
                            .align(Alignment.CenterStart)
                            .clip(CircleShape)
                            .background(primaryColor)
                    )
                }
            }

            // 时间行：左侧当前时间 / 中间音频参数（仅专辑页） / 右侧总时长
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = formatDuration(if (isSeeking) sliderPosition.toLong() else currentPosition),
                    style = MaterialTheme.typography.bodySmall,
                    color = uiTintVariant,
                    modifier = Modifier.weight(1f)
                )
                // 音频格式信息（居中平滑淡入淡出过渡，如 44.1kHz 16bit FLAC）
                Box(
                    modifier = Modifier.weight(1.5f),
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedContent(
                        targetState = audioInfo,
                        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                        label = "audioInfoDefaultCrossfade"
                    ) { targetInfo ->
                        if (targetInfo != null) {
                            Text(
                                text = targetInfo,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = uiTintVariant.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
                Text(
                    text = formatDuration(totalDuration),
                    style = MaterialTheme.typography.bodySmall,
                    color = uiTintVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * 控制栏（主页与歌词卡共用同一套按钮参数：尺寸/间距/居中布局完全一致）：
 * - 主页：进度条独立在上方，模式/列表显示，控制键垂直居中
 * - 歌词卡（isLyricsCompact）：进度条滑入容器顶部紧贴播放键，模式/列表淡出，控制键平滑下沉贴底
 */
@Composable
private fun PlayerFullControls(
    compactProgressSection: @Composable () -> Unit,
    isLyricsCompact: Boolean,
    isPlaying: Boolean,
    playMode: Int,
    onPlayModeChange: (Int) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onPlayPause: () -> Unit,
    onPlaylistClick: () -> Unit,
    deepBackdrop: Boolean,
    primaryColor: Color,
    uiTint: Color,
    uiTintVariant: Color,
    playerMinimalistControls: Boolean = false,
    // 水平边距：默认 20dp（竖屏现状零变化）；横屏传 Modifier.fillMaxWidth()，
    // 由外层统一容器控制边距，保证与歌曲信息行/进度条左右边界严格对齐
    modifier: Modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
    // 控制键行整体上移量（仅横屏传值收紧"时间行↔控制键"间距；竖屏默认 0 不变）
    playRowLift: Dp = 0.dp,
    // 底部行（模式/列表）上移量（仅横屏传值收紧"控制键↔模式/列表"间距并加大底部留白）
    bottomRowLift: Dp = 0.dp
) {
    if (playerMinimalistControls) {
        MinimalistFullControls(
            compactProgressSection = compactProgressSection,
            isLyricsCompact = isLyricsCompact,
            isPlaying = isPlaying,
            playMode = playMode,
            onPlayModeChange = onPlayModeChange,
            onPrevious = onPrevious,
            onNext = onNext,
            onPlayPause = onPlayPause,
            onPlaylistClick = onPlaylistClick,
            deepBackdrop = deepBackdrop,
            primaryColor = primaryColor,
            uiTint = uiTint,
            uiTintVariant = uiTintVariant,
            modifier = modifier,
            playRowLift = playRowLift,
            bottomRowLift = bottomRowLift
        )
    } else {
        // 控制栏高度：主页 128dp；歌词卡 140dp（容纳顶部进度条 64dp + 4dp 间隙 + 贴底播放键 72dp）
        val ctrlHeight by animateDpAsState(
            targetValue = if (isLyricsCompact) 140.dp else 128.dp,
            animationSpec = spring(dampingRatio = 0.8f),
            label = "ctrlHeight"
        )
        // 控制键从垂直居中平滑下沉到贴底（播放键与上一首/下一首保持同一水平线，同主页的相对位置）
        val playDrop by animateDpAsState(
            targetValue = if (isLyricsCompact) 34.dp else 0.dp,
            animationSpec = spring(dampingRatio = 0.8f),
            label = "playDrop"
        )
        val sideDrop by animateDpAsState(
            targetValue = if (isLyricsCompact) 34.dp else 0.dp,
            animationSpec = spring(dampingRatio = 0.8f),
            label = "sideDrop"
        )

        Box(
            modifier = modifier.height(ctrlHeight),
            contentAlignment = Alignment.Center
        ) {
            // 歌词卡：进度条从上方滑入容器顶部，紧贴播放键（高 40dp，与贴底的播放键间留 16dp）
            AnimatedVisibility(
                visible = isLyricsCompact,
                enter = fadeIn(tween(250)) + slideInVertically(tween(250)) { -it },
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                compactProgressSection()
            }

            // 播放模式 - 左下（歌词卡淡出）
            AnimatedVisibility(
                visible = !isLyricsCompact,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.BottomStart)
            ) {
                LxIconButton(
                    onClick = {
                        val newMode = (playMode + 1) % 3
                        onPlayModeChange(newMode)
                    }
                ) {
                    Icon(
                        imageVector = when (playMode) {
                            1 -> LxIcons.Shuffle
                            2 -> LxIcons.RepeatOne
                            else -> LxIcons.Repeat
                        },
                        contentDescription = stringResource(R.string.action_play_mode),
                        modifier = Modifier.size(24.dp),
                        tint = if (playMode != 0) {
                            if (deepBackdrop) Color.White else primaryColor
                        } else {
                            uiTintVariant
                        }
                    )
                }
            }

            // 上一首 - 左中（歌词卡平滑下沉贴底）
            LxIconButton(
                onClick = onPrevious,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .offset { IntOffset(0, sideDrop.roundToPx()) }
                    .padding(start = 60.dp)
            ) {
                Icon(
                    imageVector = LxIcons.SkipPrevious,
                    contentDescription = stringResource(R.string.action_previous),
                    modifier = Modifier.size(32.dp),
                    tint = uiTint
                )
            }

            // 下一首 - 右中（歌词卡平滑下沉贴底）
            LxIconButton(
                onClick = onNext,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset { IntOffset(0, sideDrop.roundToPx()) }
                    .padding(end = 60.dp)
            ) {
                Icon(
                    imageVector = LxIcons.SkipNext,
                    contentDescription = stringResource(R.string.action_next),
                    modifier = Modifier.size(32.dp),
                    tint = uiTint
                )
            }

            // 播放列表 - 右下（歌词卡淡出）
            AnimatedVisibility(
                visible = !isLyricsCompact,
                enter = fadeIn(tween(200)),
                exit = fadeOut(tween(150)),
                modifier = Modifier.align(Alignment.BottomEnd)
            ) {
                LxIconButton(
                    onClick = onPlaylistClick
                ) {
                    Icon(
                        imageVector = LxIcons.Menu,
                        contentDescription = "播放列表",
                        modifier = Modifier.size(24.dp),
                        tint = uiTintVariant
                    )
                }
            }

            // 播放/暂停（大按钮，居中；歌词卡平滑下沉贴底）
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { IntOffset(0, playDrop.roundToPx()) }
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(primaryColor)
                    .clickable { onPlayPause() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) LxIcons.Pause else LxIcons.PlayArrow,
                    contentDescription = if (isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(36.dp),
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

// ==================== 卡片 1：歌词页头部（小封面 + 歌名/歌手，参考版面） ====================

@Composable
private fun LyricsPageHeader(
    song: SongInfo,
    flightState: PlayerPagerArtworkState,
    pagerProgress: () -> Float,
    uiTint: Color,
    uiTintVariant: Color,
    isRoundAlbum: Boolean,
    onCoverClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val coverModel = remember(song.filePath, song.albumArtUri) { song.resolveCoverModel() }
        // 歌词页顶部封面：停到歌词页才显示（滑动途中由共享封面浮层接管）；
        // 点它回封面页（对应封面页点大封面进歌词页）
        Box(
            modifier = Modifier
                .size(40.dp)
                .playerFlightEndpoint(flightState, PlayerPagerRole.LYRICS, PlayerFlightPiece.COVER)
                .graphicsLayer {
                    // 最后 12% 淡入：共享封面正好落在这里，旋转/材质差异在交接前充分混合
                    val p = pagerProgress()
                    alpha = ((p - .88f) / .12f).coerceIn(0f, 1f)
                }
                .clip(if (isRoundAlbum) CircleShape else LxRadius.sm)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .lxClickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) { onCoverClick() },
            contentAlignment = Alignment.Center,
        ) {
            if (coverModel != null) {
                Image(
                    painter = rememberAsyncImagePainter(model = coverModel),
                    contentDescription = "专辑封面",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = uiTintVariant.copy(alpha = 0.5f),
                )
            }
        }
        Spacer(modifier = Modifier.width(10.dp))
        // 歌名/歌手不飞：随封面归位（进度 0.7→1）渐显，和封面一起出现
        val textAlpha: () -> Float = {
            val p = pagerProgress().coerceIn(0f, 1f)
            ((p - .7f) / .3f).coerceIn(0f, 1f)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.title,
                color = uiTint,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = textAlpha() },
            )
            Text(
                text = song.artist.ifEmpty { "未知歌手" },
                color = uiTintVariant,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = textAlpha() },
            )
        }
    }
}

// ==================== 卡片 0：封面卡 ====================

@Composable
private fun PlayerCoverCard(
    song: SongInfo,
    isRoundAlbum: Boolean,
    isRotating: Boolean,
    isVinylStyle: Boolean = false,
    isVinylPointer: Boolean = false,
    isVinylBase: Boolean = false,
    isNextSong: Boolean = true,
    rotationAngle: () -> Float,
    uiTint: Color,
    uiTintVariant: Color,
    lyricEntries: List<LyricEntry>,
    isInstrumentalLyric: Boolean = false,
    lyricPreviewTimeMs: Long,
    lyricFontSize: Float,
    lyricFontWeight: FontWeight,
    lyricTextAlign: TextAlign,
    karaokeEnabled: Boolean,
    lyricBlurEnabled: Boolean,
    lyricBlurAmount: Float,
    isPlaying: Boolean,
    isSeeking: Boolean,
    tapCoverToLyrics: Boolean,
    onSeekTo: (Long) -> Unit,
    onOpenLyrics: () -> Unit,
    // 是否显示封面下方歌词预览条（横屏左栏只要纯封面：传 false，占位/间距一起隐藏）
    showLyricPreview: Boolean = true,
    // ===== 展开动画共享元素 =====
    // 上报封面最终落点（根坐标 px + 圆角 px）
    onCoverTarget: (PlayerCoverTarget?) -> Unit = {},
    // 飞行期间隐藏真实封面
    coverAlpha: () -> Float = { 1f },
    // 顶栏文字落点（歌名 / 歌手）：展开时文字从播放条飞到这里
    onTitleTarget: ((PlayerTextFlightTarget?) -> Unit)? = null,
    onArtistTarget: ((PlayerTextFlightTarget?) -> Unit)? = null,
    // 封面页 ↔ 歌词页共享飞行（CurrentMusicX PlayerPagerArtwork 混合端点版）
    pagerFlightState: PlayerPagerArtworkState? = null,
    pagerFlightHidden: () -> Boolean = { false },
    pagerFlightProgress: () -> Float = { 0f },
) {
    // 方形封面圆角（px）：上报给展开动画的封面飞行层
    val coverCornerPx = with(androidx.compose.ui.platform.LocalDensity.current) { 16.dp.toPx() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 44.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 封面（自动适配卡片高度，窄屏不溢出）；开启「点击封面切换歌词」时整块可点
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .lxClickable(
                    enabled = tapCoverToLyrics,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onOpenLyrics
                ),
            contentAlignment = Alignment.Center
        ) {
            val isAnyVinyl = isRoundAlbum && (isVinylStyle || isVinylPointer || isVinylBase)
            val overflowDp = 44.dp
            val fullScreenWidth = maxWidth + overflowDp * 2
            val cardWidth = if (isAnyVinyl) maxWidth + 32.dp else maxWidth

            Box(
                modifier = Modifier
                    .requiredWidth(fullScreenWidth)
                    .fillMaxHeight(),
                contentAlignment = Alignment.Center
            ) {
                if (isAnyVinyl) {
                    // 唱片样式（铺满全屏宽 0 边距，底板与指针居中恒定，黑胶唱片全屏无边界裁切自由划出）
                    VinylPlayerCover(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                // 页内翻页只飞圆形封面：黑胶盘/底座/唱臂在滑动最开始 8% 行程
                                // 向盘芯圆心收拢（不透明收缩，不会出现半透明残影），
                                // 收完后完全藏在飞行封面下面；反向滑回时再展开出来。
                                val p = if (pagerFlightState != null) pagerFlightProgress() else 0f
                                val t = (p / .08f).coerceIn(0f, 1f)
                                val eased = t * t * (3f - 2f * t)
                                val sc = (1f - eased).coerceAtLeast(0f)
                                scaleX = sc
                                scaleY = sc
                            },
                        cardWidth = cardWidth,
                        song = song,
                        isPlaying = isPlaying,
                        rotationAngle = rotationAngle,
                        isNextSong = isNextSong,
                        showDisc = isVinylStyle,
                        showPointer = isVinylPointer,
                        showBase = isVinylBase,
                        pagerFlightModifier = if (pagerFlightState != null) Modifier.playerFlightEndpoint(
                            pagerFlightState, PlayerPagerRole.COVER, PlayerFlightPiece.COVER
                        ) else Modifier
                    )
                } else {
                    val smoothGlideEasing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
                    val glideDurationMs = 500

                    AnimatedContent(
                        modifier = Modifier.fillMaxSize(),
                        targetState = song,
                        transitionSpec = {
                            if (isNextSong) {
                                // 下一首：当前封面向左滑出屏幕，新封面从右侧滑入屏幕
                                (slideInHorizontally(
                                    animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                                ) { fullWidth -> fullWidth } + fadeIn(animationSpec = tween(180)) togetherWith
                                        slideOutHorizontally(
                                            animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                                        ) { fullWidth -> -fullWidth } + fadeOut(animationSpec = tween(180)))
                            } else {
                                // 上一首：当前封面向右滑出屏幕，新封面从左侧滑入屏幕
                                (slideInHorizontally(
                                    animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                                ) { fullWidth -> -fullWidth } + fadeIn(animationSpec = tween(180)) togetherWith
                                        slideOutHorizontally(
                                            animationSpec = tween(durationMillis = glideDurationMs, easing = smoothGlideEasing)
                                        ) { fullWidth -> fullWidth } + fadeOut(animationSpec = tween(180)))
                            }
                        },
                        contentKey = { it.filePath },
                        label = "albumAnim"
                    ) { targetSong ->
                        val targetModel: Any? = targetSong.resolveCoverModel()
                        val targetPainter = rememberAsyncImagePainter(model = targetModel)
                        // 封面加载完成前显示音符占位；完成时做一次淡入淡出，
                        // 避免打开播放器瞬间「音符 → 封面」硬切闪一下
                        val coverLoaded =
                            targetPainter.state is coil.compose.AsyncImagePainter.State.Success
                        val coverAlpha by androidx.compose.animation.core.animateFloatAsState(
                            targetValue = if (coverLoaded) 1f else 0f,
                            animationSpec = tween(220),
                            label = "coverFade"
                        )

                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .requiredWidth(cardWidth)
                                    .fillMaxHeight(),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .aspectRatio(1f)
                                        .onGloballyPositioned { coordinates ->
                                            if (!coordinates.isAttached) {
                                                onCoverTarget(null)
                                            } else {
                                                val w = coordinates.size.width
                                                val h = coordinates.size.height
                                                onCoverTarget(
                                                    PlayerCoverTarget(
                                                        bounds = coordinates.boundsInRoot(),
                                                        // 圆盘=圆角取半径；方形封面=16dp 圆角
                                                        cornerRadiusPx = if (isRoundAlbum) minOf(w, h) / 2f
                                                        else coverCornerPx
                                                    )
                                                )
                                            }
                                        }
                                        // 共享封面飞行的目标端：展开/收起时真实封面让位给位图飞行
                                        .sharedCoverTarget(
                                            cornerRadius = if (isRoundAlbum) 999.dp else 16.dp
                                        )
                                        .then(
                                            if (pagerFlightState != null) Modifier.playerFlightEndpoint(
                                                pagerFlightState, PlayerPagerRole.COVER, PlayerFlightPiece.COVER
                                            ) else Modifier
                                        )
                                        .clip(
                                            if (isRoundAlbum) CircleShape else LxRadius.lg
                                        )
                                        // 展开/收起 morph 与 页内翻页飞行 两种情况下都隐藏原生封面
                                        .graphicsLayer {
                                            alpha = coverAlpha() * (if (pagerFlightHidden()) 0f else 1f)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                // 旋转只放在内层：外层节点负责上报飞行目标，
                                // 它一旦跟着转，boundsInWindow 就变成旋转外接矩形（最多 1.41 倍），
                                // 播放中圆封面在转 → 飞行封面按错误大小落点，动画时好时坏。
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            if (isRoundAlbum && isRotating) {
                                                rotationZ = rotationAngle()
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    // 阴影
                                    if (!isRoundAlbum) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(LxSpacing.xs)
                                                .blur(20.dp)
                                                .alpha(0.3f)
                                                .background(Color.Black)
                                        )
                                    }

                                    Image(
                                        painter = targetPainter,
                                        contentDescription = "专辑封面",
                                        modifier = Modifier.fillMaxSize().alpha(coverAlpha),
                                        contentScale = ContentScale.Crop
                                    )

                                    // 默认图标
                                    if (coverAlpha < 1f) {
                                        Icon(
                                            imageVector = LxIcons.MusicNote,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(80.dp)
                                                .alpha(1f - coverAlpha),
                                            tint = uiTintVariant.copy(alpha = 0.5f)
                                        )
                                    }
                                }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 封面下方：歌名 + 歌手（参考版面；同时是「封面页 ↔ 歌词页」共享文字飞行的封面端）
        if (showLyricPreview) {
        Spacer(modifier = Modifier.height(LxSpacing.m))

        // 歌词预览条（铺满屏幕宽度：突破卡片 24dp 与外层 20dp 的左右 padding，
        // 居左/居右时歌词紧靠屏幕左右边缘；点击翻到歌词卡；无歌词时占位防跳动）
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp),
            contentAlignment = Alignment.Center
        ) {
            // 内层突破父约束铺满全屏宽（44dp = 卡片 24dp + 外层 20dp）：
            // contentAlignment=Center 会让加宽后的 Box 自动居中布局，
            // 起点正好落在屏幕左缘，不能再加 offset（否则整体偏左）
            val overflowDp = 44.dp
            // 无歌词时合成一行占位（"纯音乐"/"暂无歌词"），与真歌词走同一个
            // SyncedLyricsView 管线：位置、字号、样式与正常当前行完全一致
            // （原先单独绘制小号灰字居中，观感突兀）；endTime 拉满整曲保持当前行状态
            val displayLyricEntries = remember(lyricEntries, isInstrumentalLyric) {
                if (lyricEntries.isEmpty()) {
                    listOf(
                        LyricEntry(
                            text = if (isInstrumentalLyric) "纯音乐" else "暂无歌词",
                            startTimeMs = 0L,
                            endTimeMs = 6L * 3_600_000L
                        )
                    )
                } else {
                    lyricEntries
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .requiredWidth(maxWidth + overflowDp * 2)
                    .fillMaxHeight()
                    .lxClickable(
                        enabled = displayLyricEntries.isNotEmpty(),
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onOpenLyrics
                    ),
                contentAlignment = Alignment.Center
            ) {
            // NeriPlayer 播放页嵌入式歌词预览同款：stableEmbeddedViewport 稳定视口，
            // 当前行垂直居中（centerPad=(视口高-行高)/2 → 行中心=正中，上下对称留白），
            // 逐字点亮 + 边缘渐隐 + 歌词模糊；点击歌词行 = 跳转；
            // 整条空白处点击 = 翻到歌词卡（外层 clickable）
            SyncedLyricsView(
                lyrics = displayLyricEntries,
                currentTimeMs = lyricPreviewTimeMs,
                lyricOffsetMs = LYRIC_TIME_OFFSET_MS,
                modifier = Modifier.fillMaxSize(),
                textColor = uiTint,
                fontSize = lyricFontSize.sp,
                fontWeight = lyricFontWeight,
                textAlign = lyricTextAlign,
                centerPadding = 8.dp,
                // 当前行微上移：上面显示比下面多，负值=上移（上方空间减小、下方增大）
                centerPaddingOffset = (-4).dp,
                karaokeEnabled = karaokeEnabled,
                visualEffectsEnabled = false,
                scaleActiveLine = false,
                smoothActiveLineProgress = false,
                edgeFadeHeight = 28.dp,
                lyricBlurEnabled = lyricBlurEnabled,
                lyricBlurAmount = lyricBlurAmount,
                isPlaying = isPlaying,
                interpolatePlaybackPosition = isPlaying && !isSeeking,
                playbackSessionKey = song.filePath,
                stableEmbeddedViewport = true,
                userScrollEnabled = false,
                onLyricClick = {
                    // 迷你歌词预览：**取消点击跳播放进度**（用户要求）。
                    // 无歌词时点占位行仍按整块语义翻到歌词页。
                    if (lyricEntries.isEmpty()) onOpenLyrics()
                }
            )
            }
        }
        } // if (showLyricPreview)
    }
}

// ==================== 辅助组件 ====================

/**
 * 音频参数文本：
 * - 无损音频（FLAC / APE / WAV / ALAC / DSD）：
 *   展示：采样率 + 位深 + 格式，如 "44.1kHz 16bit FLAC" 或 "96kHz 24bit FLAC"
 * - 有损音频（MP3 / AAC / OGG / OPUS 等）：
 *   展示：采样率 + 码率 + 格式，如 "44.1kHz 320k MP3" 或 "48kHz 256k AAC" 或 "44.1kHz 128k MP3"
 * - 兜底与容错：采样率、位深、码率与格式名多重互补，保证准确展示
 */
private fun formatSampleRateText(sampleRate: Int): String? {
    if (sampleRate <= 0) return null
    return when (sampleRate) {
        44100 -> "44.1kHz"
        48000 -> "48kHz"
        88200 -> "88.2kHz"
        96000 -> "96kHz"
        176400 -> "176.4kHz"
        192000 -> "192kHz"
        352800 -> "352.8kHz"
        384000 -> "384kHz"
        else -> {
            if (sampleRate % 1000 == 0) {
                "${sampleRate / 1000}kHz"
            } else {
                String.format(java.util.Locale.US, "%.1fkHz", sampleRate / 1000.0)
            }
        }
    }
}

private fun resolveAudioFormatName(
    mime: String?,
    codec: String?,
    ext: String?,
    filePath: String?
): String? {
    val candidates = listOfNotNull(
        ext?.takeIf { it.isNotBlank() },
        mime?.takeIf { it.isNotBlank() && !it.contains("raw", ignoreCase = true) },
        codec?.takeIf { it.isNotBlank() },
        filePath?.substringAfterLast('.', "")?.takeIf { it.isNotBlank() && !it.startsWith("http") }
    )
    for (cand in candidates) {
        val lower = cand.lowercase()
        val resolved = when {
            lower.contains("flac") -> "FLAC"
            lower.contains("mpeg") || lower.contains("mp3") -> "MP3"
            lower.contains("mp4a") || lower.contains("aac") || lower.contains("m4a") -> "AAC"
            lower.contains("ogg") || lower.contains("vorbis") -> "OGG"
            lower.contains("opus") -> "OPUS"
            lower.contains("wav") -> "WAV"
            lower.contains("ape") -> "APE"
            lower.contains("dsd") || lower.contains("dsf") || lower.contains("dff") -> "DSD"
            lower.contains("alac") -> "ALAC"
            else -> cand.substringAfterLast('/').uppercase().takeIf { it.isNotBlank() && it != "RAW" }
        }
        if (resolved != null) return resolved
    }
    return null
}

private fun formatBitRateText(bitrateInBps: Int): String? {
    if (bitrateInBps <= 0) return null
    val kbps = if (bitrateInBps > 1000) (bitrateInBps + 500) / 1000 else bitrateInBps
    return when {
        kbps in 305..330 -> "320k"
        kbps in 245..265 -> "256k"
        kbps in 185..205 -> "192k"
        kbps in 120..135 -> "128k"
        kbps in 90..105 -> "96k"
        kbps in 60..70 -> "64k"
        kbps > 0 -> "${kbps}k"
        else -> null
    }
}

@AndroidXOptIn(UnstableApi::class)
private fun formatBitDepthText(pcmEncoding: Int, isLossless: Boolean, sampleRate: Int): String? {
    return when (pcmEncoding) {
        C.ENCODING_PCM_16BIT -> "16bit"
        C.ENCODING_PCM_24BIT -> "24bit"
        C.ENCODING_PCM_32BIT -> "32bit"
        C.ENCODING_PCM_8BIT -> "8bit"
        else -> {
            if (isLossless) {
                if (sampleRate >= 88200) "24bit" else "16bit"
            } else null
        }
    }
}

@AndroidXOptIn(UnstableApi::class)
private fun buildAudioInfoText(
    audioFormat: androidx.media3.common.Format?,
    extName: String?,
    bitRate: Int,
    filePath: String? = null
): String? {
    val formatName = resolveAudioFormatName(
        mime = audioFormat?.sampleMimeType,
        codec = audioFormat?.codecs,
        ext = extName,
        filePath = filePath
    ) ?: return null

    val isLossless = formatName in listOf("FLAC", "APE", "WAV", "ALAC", "DSD")

    val sampleRate = if (audioFormat != null && audioFormat.sampleRate > 0) {
        audioFormat.sampleRate
    } else 44100
    val sampleRateStr = formatSampleRateText(sampleRate) ?: "44.1kHz"

    val effectiveBitrate = when {
        bitRate > 0 -> bitRate
        audioFormat != null && audioFormat.bitrate > 0 -> audioFormat.bitrate
        else -> 0
    }
    val bitRateStr = formatBitRateText(effectiveBitrate) ?: (if (isLossless) null else "320k")

    val bitDepthStr = formatBitDepthText(
        pcmEncoding = audioFormat?.pcmEncoding ?: androidx.media3.common.Format.NO_VALUE,
        isLossless = isLossless,
        sampleRate = sampleRate
    ) ?: (if (isLossless) "16bit" else null)

    return if (isLossless) {
        listOfNotNull(sampleRateStr, bitDepthStr, formatName).joinToString(" ")
    } else {
        listOfNotNull(sampleRateStr, bitRateStr, formatName).joinToString(" ")
    }
}

/** 将 LyricEntry 列表还原为 LRC 文本（用于回退样式显示） */
@Suppress("unused")
private fun lyricsToText(lyrics: List<LyricEntry>): String {
    return lyrics.joinToString("\n") { line ->
        val m = line.startTimeMs
        val mm = m / 60000
        val ss = (m % 60000) / 1000
        val ms = m % 1000
        "[%02d:%02d.%03d]%s".format(mm, ss, ms, line.text)
    }
}


/**
 * 歌词显示组件 - 高亮当前行（关闭逐字卡拉OK时的回退样式）
 */
@Suppress("unused")
@Composable
internal fun LyricsDisplay(
    lyrics: String,
    currentPosition: Long,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    inactiveColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
    fontSize: TextUnit = 16.sp,
    fontWeight: FontWeight = FontWeight.Normal,
    textAlign: TextAlign = TextAlign.Center
) {
    val lines = remember(lyrics) {
        lyrics.lines().mapNotNull { line ->
            parseLrcLine(line)
        }.sortedBy { it.first }
    }

    var currentLineIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(currentPosition, lines) {
        val idx = lines.indexOfLast { it.first <= currentPosition }
        if (idx >= 0) currentLineIndex = idx
    }

    val listState = rememberLazyListState()

    LaunchedEffect(currentLineIndex) {
        if (currentLineIndex >= 0) {
            listState.animateScrollToItem(currentLineIndex)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        contentPadding = PaddingValues(vertical = 32.dp)
    ) {
        items(lines.size) { index ->
            val (_, text) = lines[index]
            val isCurrent = index == currentLineIndex
            Text(
                text = text,
                // 注意：textAlign 只放在 style 里（Text 参数会覆盖 style 的同名属性）
                style = (if (isCurrent) MaterialTheme.typography.bodyLarge else MaterialTheme.typography.bodyMedium)
                    .copy(fontSize = fontSize, fontWeight = fontWeight, textAlign = textAlign),
                color = if (isCurrent) activeColor else inactiveColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .alpha(if (isCurrent) 1f else 0.6f)
            )
        }
    }
}

/**
 * 播放器菜单 BottomSheet（功能已迁移至 设置-播放器设置，暂时留空）
 */
@OptIn(ExperimentalMaterial3Api::class)
/** 播放器菜单行：图标 + 标题/副标题 + 右箭头（四个入口共用，统一间距） */
@Composable
private fun PlayerMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .lxClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = com.example.lxmusic.ui.design.LxTheme.colors.accent
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = com.example.lxmusic.ui.design.LxTheme.colors.textPrimary
            )
            Spacer(modifier = Modifier.height(LxSpacing.xxs))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = com.example.lxmusic.ui.design.LxTheme.colors.textSecondary
            )
        }
        Spacer(modifier = Modifier.width(LxSpacing.s))
        Icon(
            imageVector = LxIcons.KeyboardArrowRight,
            contentDescription = null,
            tint = com.example.lxmusic.ui.design.LxTheme.colors.iconMuted
        )
    }
}

@Composable
private fun PlayerMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp, end = 16.dp),
        color = com.example.lxmusic.ui.design.LxTheme.colors.hairline
    )
}

@Composable
private fun PlayerMenuSheet(
    onDismiss: () -> Unit,
    // 直达子页（null = 主菜单）：顶栏睡眠定时图标点击时直达 "sleep"
    initialSubPage: String? = null,
    // 睡眠定时（"sleep" 子页用；状态由 PlayerService 提供）
    sleepTimer: SleepTimerUiState = SleepTimerUiState(),
    sleepProgress: PlayerProgress = PlayerProgress(),
    onStartSleepTimer: (minutes: Int, extendOnSongEnd: Boolean) -> Unit = { _, _ -> },
    onStopSleepTimer: () -> Unit = {},
    // 独立页面入口（声音设置 / 均衡器）
    onOpenSoundSettings: () -> Unit = {},
    onOpenEqualizer: () -> Unit = {},
    // 「添加到歌单」半屏页入口
    onAddToPlaylistClick: () -> Unit = {},
    // 当前菜单对应的歌词对象（封面卡歌词 / 歌词页歌词），两套设置独立
    targetLabel: String,
    lyricFontSize: Float,
    onLyricFontSizeChange: (Float) -> Unit,
    onLyricFontSizePersist: (Float) -> Unit = {},
    lyricFontWeight: Float,
    onLyricFontWeightChange: (Float) -> Unit,
    onLyricFontWeightPersist: (Float) -> Unit = {},
    lyricAlignment: String,
    onLyricAlignmentChange: (String) -> Unit,
    // 仅歌词页显示：隐藏歌词界面控制面板（开关）
    showHideControlsOption: Boolean = false,
    lyricsHideControls: Boolean = false,
    onLyricsHideControlsChange: (Boolean) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    // null = 主菜单；"lyrics" = 歌词设置子页；"sleep" = 睡眠定时节（子页退出直接关闭菜单）
    var subPage by remember { mutableStateOf(initialSubPage) }
    // 拖动中的最新值：onValueChangeFinished 触发时参数可能还停在上一帧重组的值，
    // 用本地态才能保证松手落盘的是最终值
    var latestFontSize by remember { mutableFloatStateOf(lyricFontSize) }
    var latestFontWeight by remember { mutableFloatStateOf(lyricFontWeight) }

    val menuColors = com.example.lxmusic.ui.design.LxTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = menuColors.canvas,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = {}
    ) {
        if (subPage == null) {
            // ===== 主菜单（主页） =====
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Text(
                    text = "播放设置",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(bottom = 8.dp))

                // 顶部快捷入口：5 列等宽方形槽位，最左「添加到歌单」，右侧 4 格留白
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f).aspectRatio(1f)) {
                        LxPressSurface(
                            onClick = onAddToPlaylistClick,
                            shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(16.dp),
                            color = menuColors.surface,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = LxIcons.PlaylistPlay,
                                    contentDescription = "添加到歌单",
                                    modifier = Modifier.size(24.dp),
                                    tint = menuColors.accent
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "添加到歌单",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        lineHeight = 12.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                    repeat(4) {
                        Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                    }
                }

                // 四个入口收进同一张圆角卡，用分隔线隔开：
                // 原来每项各自一张卡片且首尾紧贴，观感拥挤（用户反馈"太紧凑"）
                Surface(
                    shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(18.dp),
                    color = menuColors.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        PlayerMenuRow(
                            icon = LxIcons.Settings,
                            title = "歌词设置",
                            subtitle = "$targetLabel：字体大小、粗细与排版",
                            onClick = { subPage = "lyrics" }
                        )
                        PlayerMenuDivider()
                        PlayerMenuRow(
                            icon = LxIcons.Timer,
                            title = "睡眠定时",
                            subtitle = "定时暂停播放，可自动延长到整首播完",
                            onClick = { subPage = "sleep" }
                        )
                        PlayerMenuDivider()
                        PlayerMenuRow(
                            icon = LxIcons.VolumeUp,
                            title = "声音设置",
                            subtitle = "音量、声道平衡、速度与音调、输出选项",
                            onClick = {
                                onDismiss()
                                onOpenSoundSettings()
                            }
                        )
                        PlayerMenuDivider()
                        PlayerMenuRow(
                            icon = LxIcons.Equalizer,
                            title = "均衡器",
                            subtitle = "多段均衡、低音增强、环绕声与专业模式",
                            onClick = {
                                onDismiss()
                                onOpenEqualizer()
                            }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(LxSpacing.l))
            }
        } else if (subPage == "sleep") {
            // ===== 睡眠定时（未定时=设置视图；定时中=倒计时视图，由 sleepTimer.active 驱动） =====
            SleepTimerContent(
                sleepTimer = sleepTimer,
                progress = sleepProgress,
                onStart = { minutes, extend -> onStartSleepTimer(minutes, extend) },
                // 停止 = 清定时 + 关闭弹窗回播放器页面
                onStop = {
                    onStopSleepTimer()
                    onDismiss()
                }
            )
        } else {
            // ===== 歌词设置子页（退出 = 关闭菜单，直接回播放器主页） =====
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LxIconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = LxIcons.ArrowBack,
                            contentDescription = "退出",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = "${targetLabel}设置",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(LxSpacing.s))

                // 三项设置收进同一张卡，用分隔线隔开；数值挪到标题行右侧、与滑杆拉开间距。
                // 原来是「4dp 间距 + 滑杆后 48dp 值」的紧凑堆叠，观感拥挤。
                Surface(
                    shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(18.dp),
                    color = menuColors.surface,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        // 字体大小（实时生效）
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "字体大小",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${lyricFontSize.roundToInt()} sp",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = menuColors.accent
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LxSlider(
                                value = lyricFontSize,
                                onValueChange = {
                                    latestFontSize = it
                                    onLyricFontSizeChange(it)
                                },
                                onValueChangeFinished = { onLyricFontSizePersist(latestFontSize) },
                                valueRange = 14f..50f
                            )
                        }
                        PlayerMenuDivider()
                        // 字体粗细（实时生效，100-900 步进 100）
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "字体粗细",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${lyricFontWeight.roundToInt()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = menuColors.accent
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LxSlider(
                                value = lyricFontWeight,
                                onValueChange = {
                                    latestFontWeight = it
                                    onLyricFontWeightChange(it)
                                },
                                onValueChangeFinished = { onLyricFontWeightPersist(latestFontWeight) },
                                valueRange = 100f..900f,
                                steps = 7
                            )
                        }
                        PlayerMenuDivider()
                        // 歌词排版（居左/居中/居右）
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)) {
                            Text(
                                text = "歌词排版",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(LxSpacing.s)) {
                                listOf("left" to "居左", "center" to "居中", "right" to "居右")
                                    .forEach { (value, label) ->
                                        val selected = lyricAlignment == value
                                        Surface(
                                            shape = com.example.lxmusic.ui.design.LxTheme.shapes.rounded(10.dp),
                                            color = if (selected) {
                                                menuColors.accentSoft
                                            } else {
                                                menuColors.surfaceMuted
                                            },
                                            modifier = Modifier
                                                .weight(1f)
                                                .clickable { onLyricAlignmentChange(value) }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 10.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = label,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (selected) {
                                                        menuColors.accent
                                                    } else {
                                                        menuColors.textSecondary
                                                    }
                                                )
                                            }
                                        }
                                    }
                            }
                        }
                        if (showHideControlsOption) {
                            PlayerMenuDivider()
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onLyricsHideControlsChange(!lyricsHideControls) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "隐藏歌词界面控制面板",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "开启后歌词页底部隐藏进度条和播放按键，只保留「显示控制面板」入口；顶栏收藏/更多保留",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Switch(
                                    checked = lyricsHideControls,
                                    onCheckedChange = onLyricsHideControlsChange,
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(LxSpacing.l))
            }
        }
    }
}
