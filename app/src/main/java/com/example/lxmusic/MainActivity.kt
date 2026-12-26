@file:androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)

package com.example.lxmusic
import com.example.lxmusic.ui.design.LxIconButton
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.AnimatedContent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.nestedscroll.nestedScroll
import com.example.lxmusic.ui.gestures.PlayerCollapseGesture
import com.example.lxmusic.ui.gestures.PlayerCollapseNestedScrollConnection
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource

import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MyLocation
import com.example.lxmusic.ui.components.ThemeModeToggleButton
import com.example.lxmusic.ui.components.wallpaper.WallpaperBackdrop
import com.example.lxmusic.ui.components.ThemeRevealOverlay
import com.example.lxmusic.ui.components.AppUpdateDialog
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_NETEASE
import com.example.lxmusic.ui.components.activePlatformToSearchSource
import com.example.lxmusic.ui.components.activePlatformToDiscoverKey
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_KUGOU
import com.example.lxmusic.ui.components.ACCOUNT_PLATFORM_QQ
import com.example.lxmusic.ui.components.topbar.ModernHomeTopBar
import com.example.lxmusic.ui.components.topbar.ModernMineTopBar
import com.example.lxmusic.ui.components.topbar.TopBarFadeTailHeight
import com.example.lxmusic.ui.components.topbar.lyricEdgeFadeMask
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.graphics.asImageBitmap
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.zIndex
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.media3.common.util.UnstableApi
import coil.compose.rememberAsyncImagePainter
import coil.ImageLoader
import coil.compose.LocalImageLoader
import coil.request.ImageRequest
import com.example.lxmusic.coil.AudioArtFetcher
import com.example.lxmusic.ui.theme.LxMusicTheme
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.FloatingBottomBar
import com.example.lxmusic.ui.components.BottomBarTab
import com.example.lxmusic.ui.icons.NavIcons
import com.example.lxmusic.data.LiquidGlassSettings
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.data.netease.NeteaseLibrary
import com.example.lxmusic.ui.components.LocalMusicSidePanel
import com.example.lxmusic.ui.components.MiniPlayerBar
import com.example.lxmusic.ui.components.resolveCoverModel
import com.example.lxmusic.ui.components.HapticsProvider
import com.example.lxmusic.ui.components.PlaylistSheet
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.example.lxmusic.ui.pages.HomePage
import com.example.lxmusic.ui.pages.NeteaseHomePage
import com.example.lxmusic.ui.pages.QqHomePage
import com.example.lxmusic.data.roaming.PersonalRoamingController
import com.example.lxmusic.data.roaming.NeteaseRoamingRepository
import com.example.lxmusic.data.roaming.KuGouRoamingRepository
import com.example.lxmusic.ui.pages.DiscoverPage
import com.example.lxmusic.ui.pages.CollectionCircleButton
import com.example.lxmusic.ui.pages.CollectionTopBar
import com.example.lxmusic.ui.pages.CollectionShareSheet
import com.example.lxmusic.ui.pages.RankDetailPage
import com.example.lxmusic.ui.pages.SearchPage
import com.example.lxmusic.ui.pages.LoginPage
import com.example.lxmusic.ui.pages.NeteaseLoginPage
import com.example.lxmusic.ui.pages.discoverPlatform
import com.example.lxmusic.ui.pages.QQMusicLoginPage
import com.example.lxmusic.ui.pages.PlayerStage
import com.example.lxmusic.ui.pages.PlayerCoverTarget
import com.example.lxmusic.ui.pages.PlayerTextFlightTarget
import com.example.lxmusic.ui.animation.LocalSharedCoverFlight
import com.example.lxmusic.ui.animation.SharedCoverFlightState
import com.example.lxmusic.ui.animation.shouldOpenNowPlayingFromDrag
import com.example.lxmusic.ui.pages.playback.NowPlayingContainerMorph
import com.example.lxmusic.ui.pages.playback.rememberNowPlayingMorphState
import com.example.lxmusic.ui.shelf.ShelfPlaybackBridge
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.SuccessResult
import com.example.lxmusic.ui.pages.SongListPage
import com.example.lxmusic.ui.pages.PlaylistManagePage
import com.example.lxmusic.data.search.PublicPlaylistProviders
import com.example.lxmusic.ui.pages.PlaylistDetailPage
import com.example.lxmusic.ui.pages.PublicPlaylistDetailPage
import com.example.lxmusic.ui.pages.PublicAlbumDetailPage
import com.example.lxmusic.ui.pages.GuestMinePage
import com.example.lxmusic.ui.pages.CollectionDetailPage
import com.example.lxmusic.ui.pages.SearchPlaylistDetailPage
import com.example.lxmusic.ui.pages.MinePage
import com.example.lxmusic.ui.pages.ListeningRankPage
import com.example.lxmusic.ui.pages.SearchSourceOption
import com.example.lxmusic.ui.pages.PlaylistManagerPage
import com.example.lxmusic.ui.effect.PlayerBackdrop
import com.example.lxmusic.ui.pages.LocalMusicPage
import com.example.lxmusic.ui.pages.LocalMusicTopBar
import com.example.lxmusic.ui.pages.SearchTopBar
import com.example.lxmusic.ui.pages.SettingsPage
import com.example.lxmusic.ui.pages.EqualizerPage
import com.example.lxmusic.ui.pages.SoundSettingsPage
import com.example.lxmusic.util.applyPreferredHighRefreshRate
import com.example.lxmusic.MusicDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

// ==================== 入口 ====================

/**
 * 底部 tab 切换动画的时长（ms）。取 transitionSpec 里最长的那个动画：
 * 顶层 tab 横移 280ms / 普通页面整页滑动 300ms。
 *
 * 页面入场后的首次数据加载原本要等这段动画完全跑完（300ms），实测这段时间里
 * 「发现」页是空态/骨架，观感像“切过去了但没内容”。现在改为 180ms 放行：
 * 请求发出到返回通常 >100ms，列表更新会落在 280ms 动画结束之后，仍不会顶掉入场帧，
 * 但首次内容提前约 120ms 出现。
 */
private const val TAB_SWITCH_ANIM_MS = 180L

/** 播放器展开态：舞台共享背景 + 单页面卡片翻页（0=封面卡 1=歌词卡） */

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // 强制导航栏透明（兼容小米 MIUI）
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightNavigationBars = true
        }
        // 应用高刷新率偏好
        val activitySettings = SettingsRepository.get(this)
        applyPreferredHighRefreshRate(activitySettings.preferHighRefreshRate)
        // USB 独占：前后台切换时调整原生缓冲（前台 250ms / 后台 1500ms）
        lifecycle.addObserver(object : androidx.lifecycle.LifecycleEventObserver {
            override fun onStateChanged(
                source: androidx.lifecycle.LifecycleOwner,
                event: androidx.lifecycle.Lifecycle.Event
            ) {
                when (event) {
                    androidx.lifecycle.Lifecycle.Event.ON_START -> {
                        com.example.lxmusic.usb.session.UsbExclusiveSessionController
                            .setAppInForeground(true, this@MainActivity)
                        PlayerService.setAppInForeground(true)
                    }
                    androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
                        com.example.lxmusic.usb.session.UsbExclusiveSessionController
                            .setAppInForeground(false, this@MainActivity)
                        PlayerService.setAppInForeground(false)
                    }
                    else -> {}
                }
            }
        })
        // 缓存上限（MB→字节，0=不缓存）
        val configuredCacheBytes = activitySettings.maxCacheSizeBytes
        // 插件运行时需要 Application Context（DataSource/歌词仓库无 Context）
        com.example.lxmusic.data.plugin.PluginContext.init(this)
        // 在线服务地址必须在 setContent 之前就绪：启动门禁弹窗需要立即判断是否有内置后端
        KuGouApi.bffUrl = getSharedPreferences("settings", MODE_PRIVATE)
            .getString("bff_url", null)
            ?: BuildConfig.LX_BFF_URL.trim()
        // 身份与激活态同样要在首帧之前恢复到静态变量：
        // 首页首帧就会消费「刷新标记」发起请求，晚一步就会用空身份拉到空数据
        KuGouApi.audioQuality = activitySettings.audioQuality
        val bootAuthPrefs = getSharedPreferences("auth", MODE_PRIVATE)
        val bootToken = bootAuthPrefs.getString("token", "") ?: ""
        if (bootToken.isNotBlank()) {
            KuGouApi.token = bootToken
            KuGouApi.userid = bootAuthPrefs.getLong("userid", 0L).toString()
        }
        // 网易云登录态同样首帧前恢复（cookie 存在 prefs "netease_auth"）
        NeteaseAuth.restore(this)
        VipConfigManager.applySavedVipToApi(this)
        setContent {
            // 配置 Coil ImageLoader，注册音频封面解码器 + 缓存。
            // 必须 remember：之前每次重组都新建 ImageLoader（新内存缓存 + 新 OkHttp），
            // 切歌/状态刷新时会打断播放条正在加载的封面，导致首曲封面长时间空白。
            val imageLoader = remember {
                ImageLoader.Builder(this)
                    .components { add(AudioArtFetcher.Factory()) }
                    .memoryCache {
                        coil.memory.MemoryCache.Builder(this)
                            .maxSizePercent(0.25)
                            .build()
                    }
                    .diskCache {
                        coil.disk.DiskCache.Builder()
                            .directory(cacheDir.resolve("image_cache"))
                            .maxSizePercent(0.05)
                            .maxSizeBytes(if (configuredCacheBytes > 0L) configuredCacheBytes else 100L * 1024 * 1024)
                            .build()
                    }
                    .build()
            }

            CompositionLocalProvider(LocalImageLoader provides imageLoader) {
                val ctx = LocalContext.current
                val settingsRepository = remember { SettingsRepository.get(ctx) }

                // 原先这里有一段「首次启动强制原生主题 + 关悬浮底栏」的初始化，
                // 与 2026-11-19 的新默认（现代化主题 / 悬浮底栏 / 液态玻璃）冲突：
                // 新装用户会被它按回原生主题，出现「设置里显示现代化、界面还是原生」的错位。
                // 默认值统一由 SettingsRepository 的 key 默认值 + SETTINGS_DEFAULT_V7 迁移负责，
                // 这里不再覆盖。

                var dynamicColor by remember { mutableStateOf(settingsRepository.dynamicColor) }
                 // 主题包、外观页和工坊都可能直接写 Repository；反向同步保证
                 // 选包后不用杀进程，封面取色立即关掉，界面马上使用主题包种子色。
                 LaunchedEffect(settingsRepository.dynamicColor) {
                     dynamicColor = settingsRepository.dynamicColor
                 }
                var themeColorHex by remember { mutableStateOf(settingsRepository.themeColorHex) }
                // 主题设置（Neri 风格：种子色 / 取色风格 / 明暗模式 / 颜色动画）
                var themeSeedColor by remember { mutableStateOf(settingsRepository.themeSeedColor) }
                var themePaletteStyle by remember { mutableStateOf(settingsRepository.themePaletteStyle) }
                var themeDarkMode by remember { mutableStateOf(settingsRepository.themeDarkMode) }
                var themeColorAnimation by remember { mutableStateOf(settingsRepository.themeColorAnimation) }
                // 通用设置
                var uiDensityScale by remember { mutableFloatStateOf(settingsRepository.uiDensityScale) }
                // 原生底栏高度缩放（通用设置里可调，0.8~1.2）
                var bottomBarHeightScale by remember { mutableFloatStateOf(settingsRepository.bottomBarHeightScale) }
                // 主题工坊的「原生调校」是直接写 SettingsRepository 的（见 ThemePackStudio.NativeTuningGroup），
                // 而界面上读的是上面这些本地快照 —— 不同步就会出现"工坊里拖完滑块界面毫无变化，
                // 要杀进程重启才生效"。对外部写入统一做一次反向同步。
                LaunchedEffect(settingsRepository.uiDensityScale) {
                    uiDensityScale = settingsRepository.uiDensityScale
                }
                LaunchedEffect(settingsRepository.bottomBarHeightScale) {
                    bottomBarHeightScale = settingsRepository.bottomBarHeightScale
                }
                LaunchedEffect(settingsRepository.themeDarkMode) {
                    themeDarkMode = settingsRepository.themeDarkMode
                }
                var hapticEnabled by remember { mutableStateOf(settingsRepository.hapticFeedback) }
                var preferHighRefreshRate by remember { mutableStateOf(settingsRepository.preferHighRefreshRate) }
                var favoriteToKugou by remember { mutableStateOf(settingsRepository.favoriteToKugou) }
                var favoriteToNetease by remember { mutableStateOf(settingsRepository.favoriteToNetease) }
                var favoriteToQq by remember { mutableStateOf(settingsRepository.favoriteToQq) }
                var favoriteSyncLocal by remember { mutableStateOf(settingsRepository.favoriteSyncLocal) }
                // 高刷新率实时生效
                LaunchedEffect(preferHighRefreshRate) {
                    applyPreferredHighRefreshRate(preferHighRefreshRate)
                }
                // 动态取色 = 根据当前歌曲专辑封面取色（对齐 NeriPlayer）。
                // 监听当前播放歌曲，从其专辑封面提取种子色，随切歌实时变化。
                val playerViewModel: PlayerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
                val playerUiState by playerViewModel.uiState.collectAsState()
                val currentSong = playerUiState.currentSong
                // 供插件解析播放地址时补全 musicInfo（歌名/歌手/时长）
                LaunchedEffect(currentSong?.filePath) {
                    com.example.lxmusic.data.plugin.PluginPlayback.currentSong = currentSong
                }
                var albumSeedColorHex by remember { mutableStateOf<String?>(null) }
                // 明暗模式：自动 / 浅色 / 深色（提前算好，供封面色预热使用）
                val resolvedDarkTheme = when (themeDarkMode) {
                    "light" -> false
                    "dark" -> true
                    else -> isSystemInDarkTheme()
                }
                LaunchedEffect(currentSong?.filePath, currentSong?.albumArtUri) {
                    albumSeedColorHex = null
                    val song = currentSong ?: return@LaunchedEffect
                    val albumModel: Any = song.resolveCoverModel() ?: return@LaunchedEffect
                    albumSeedColorHex = com.example.lxmusic.ui.effect.extractAlbumSeedHex(ctx, imageLoader, albumModel)
                    // 预热背景提色缓存：打开播放器首帧直接用封面色，避免先闪一帧深色兜底
                    com.example.lxmusic.ui.effect.warmAlbumColorCache(ctx, imageLoader, albumModel)
                    // 灵动流体背景的 4 色配色同样预热（否则会先显示默认紫蓝再渐变 1.2s）
                    com.example.lxmusic.ui.effect.warmFluidColorCache(
                        ctx, imageLoader, albumModel, resolvedDarkTheme
                    )
                }

                val view = androidx.compose.ui.platform.LocalView.current
                if (!view.isInEditMode) {
                    androidx.compose.runtime.SideEffect {
                        val window = (view.context as? android.app.Activity)?.window
                        if (window != null) {
                            val insetsController = androidx.core.view.WindowCompat.getInsetsController(window, view)
                            insetsController.isAppearanceLightStatusBars = !resolvedDarkTheme
                            insetsController.isAppearanceLightNavigationBars = !resolvedDarkTheme
                        }
                    }
                }

                val isModernThemeActive = settingsRepository.themeMode == "modern"
                // 主题包优先：启用包时用包里的种子色与圆角系数，否则用「配色」里的自定义值
                com.example.lxmusic.ui.design.ThemePackStore.revision // 安装/卸载后让主题重新取包
                val activeThemePack = com.example.lxmusic.ui.design.ThemePackStore.find(ctx, settingsRepository.themePackId)
                // 材质拆成两条独立设置：卡片材质 + 外壳材质（底栏/播放条）。
                // 两者都可以「跟随主题包」或手动指定，自由搭出「纸面底栏 + 玻璃卡片」这种组合。
                val uiMaterialKey = settingsRepository.uiMaterial
                val chromeMaterialKey = settingsRepository.chromeMaterial
                androidx.compose.runtime.LaunchedEffect(
                    activeThemePack?.material,
                    activeThemePack?.chromeMaterial,
                    uiMaterialKey,
                    chromeMaterialKey,
                    settingsRepository.liquidGlass,
                ) {
                    val packCard = activeThemePack?.material
                        ?: com.example.lxmusic.ui.design.PackMaterial.Glass
                    val packChrome = activeThemePack?.chromeMaterial ?: packCard
                    val cardMaterial = if (uiMaterialKey.isNotBlank()) {
                        com.example.lxmusic.ui.design.PackMaterial.fromKey(uiMaterialKey)
                    } else {
                        packCard
                    }
                    val chromeMaterial = if (chromeMaterialKey.isNotBlank()) {
                        com.example.lxmusic.ui.design.PackMaterial.fromKey(chromeMaterialKey)
                    } else {
                        packChrome
                    }
                    com.example.lxmusic.ui.effect.LiquidGlassTokens.applyPreset(chromeMaterial)
                    com.example.lxmusic.ui.effect.LiquidGlassTokens.applyCardMaterial(cardMaterial)
                    // 玻璃外壳必须搭配毛玻璃（否则透明底栏不模糊就发灰）；
                    // 纸面/纯平外壳不需要模糊，顺手关掉，避免两套管线互相干扰。
                    val needGlass = chromeMaterial == com.example.lxmusic.ui.design.PackMaterial.Glass
                    if (settingsRepository.liquidGlass != needGlass) {
                        settingsRepository.liquidGlass = needGlass
                        com.example.lxmusic.data.LiquidGlassSettings(ctx).saveEnabled(needGlass)
                    }
                }
                LxMusicTheme(
                    darkTheme = resolvedDarkTheme,
                    dynamicColor = dynamicColor,
                    albumSeedColorHex = albumSeedColorHex,
                    // 配色两套皮肤共用：主题包有种子色时以包为准，原生皮肤同样生效
                    seedColorHex = activeThemePack?.seedHex ?: themeSeedColor,
                    paletteStyle = themePaletteStyle,
                    modernPalette = isModernThemeActive,
                    // 主题包的圆角与组件形态现在两套皮肤都生效（旧设计在原生下也保留）
                    cornerScale = activeThemePack?.cornerScale ?: 1f,
                    components = com.example.lxmusic.ui.design.LxComponents(
                        // 播放页封面形态不再由主题包覆盖，统一由「播放界面与动效」控制
                        tagStyle = activeThemePack?.tagStyle ?: com.example.lxmusic.ui.design.LxTagStyle.Default,
                    ),
                    colorAnimation = themeColorAnimation,
                    uiDensityScale = uiDensityScale
                ) {
                    CompositionLocalProvider(
                        androidx.compose.material3.LocalContentColor provides MaterialTheme.colorScheme.onBackground,
                    ) {
                        HapticsProvider(enabled = hapticEnabled) {
                            AppScaffold(
                                onDynamicColorChange = { enabled ->
                                    dynamicColor = enabled
                                    settingsRepository.dynamicColor = enabled
                                    // 不再自动退出主题包：材质 / 组件 / 圆角由主题包保留，只切换主色来源
                                },
                                onThemeColorChange = { hex ->
                                    themeColorHex = hex
                                    settingsRepository.themeColorHex = hex
                                },
                                themeSeedColor = themeSeedColor,
                                onThemeSeedColorChange = { value ->
                                    themeSeedColor = value
                                    settingsRepository.themeSeedColor = value
                                    // 手动配色与主题包互斥：改色即退出当前主题包
                                    settingsRepository.themePackId = null
                                },
                                themePaletteStyle = themePaletteStyle,
                                onThemePaletteStyleChange = { value ->
                                    themePaletteStyle = value
                                    settingsRepository.themePaletteStyle = value
                                },
                                themeDarkMode = themeDarkMode,
                                onThemeDarkModeChange = { value ->
                                    themeDarkMode = value
                                    settingsRepository.themeDarkMode = value
                                },
                                themeColorAnimation = themeColorAnimation,
                                onThemeColorAnimationChange = { enabled ->
                                    themeColorAnimation = enabled
                                    settingsRepository.themeColorAnimation = enabled
                                },
                                uiDensityScale = uiDensityScale,
                                onUiDensityScaleChange = { value ->
                                    uiDensityScale = value
                                    settingsRepository.uiDensityScale = value
                                },
                                bottomBarHeightScale = bottomBarHeightScale,
                                onBottomBarHeightScaleChange = { value ->
                                    bottomBarHeightScale = value
                                    settingsRepository.bottomBarHeightScale = value
                                },
                                hapticEnabled = hapticEnabled,
                                onHapticEnabledChange = { enabled ->
                                    hapticEnabled = enabled
                                    settingsRepository.hapticFeedback = enabled
                                },
                                preferHighRefreshRate = preferHighRefreshRate,
                                onPreferHighRefreshRateChange = { enabled ->
                                    preferHighRefreshRate = enabled
                                    settingsRepository.preferHighRefreshRate = enabled
                                },
                                favoriteToKugou = favoriteToKugou,
                                onFavoriteToKugouChange = { enabled ->
                                    favoriteToKugou = enabled
                                    settingsRepository.favoriteToKugou = enabled
                                },
                                favoriteToNetease = favoriteToNetease,
                                onFavoriteToNeteaseChange = { enabled ->
                                    favoriteToNetease = enabled
                                    settingsRepository.favoriteToNetease = enabled
                                },
                                favoriteToQq = favoriteToQq,
                                onFavoriteToQqChange = { enabled ->
                                    favoriteToQq = enabled
                                    settingsRepository.favoriteToQq = enabled
                                },
                                favoriteSyncLocal = favoriteSyncLocal,
                                onFavoriteSyncLocalChange = { enabled ->
                                    favoriteSyncLocal = enabled
                                    settingsRepository.favoriteSyncLocal = enabled
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        // USB DAC 插入时，alias 拉起 MainActivity → 处理 intent → PlayerService 已在广播里处理 attach
        // 这里额外处理：如果应用已在前台，跳转到 USB 设置页
        if (intent?.action == android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED) {
            val usbEnabled = getSharedPreferences("settings", MODE_PRIVATE)
                .getBoolean("usb_exclusive_playback", false)
            if (usbEnabled) {
                // 通知 PlayerService 处理 attach（已在广播中处理，这里双保险）
                com.example.lxmusic.usb.session.UsbExclusiveSessionController
                    .handleUsbDeviceAttached(this)
            }
        }
    }
}

private suspend fun captureActivitySnapshot(activity: android.app.Activity): androidx.compose.ui.graphics.ImageBitmap? {
    return try {
        val window = activity.window ?: return null
        val decorView = window.decorView ?: return null
        if (decorView.width <= 0 || decorView.height <= 0) return null

        val bitmap = android.graphics.Bitmap.createBitmap(
            decorView.width,
            decorView.height,
            android.graphics.Bitmap.Config.ARGB_8888
        )

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            suspendCancellableCoroutine<androidx.compose.ui.graphics.ImageBitmap?> { continuation ->
                android.view.PixelCopy.request(
                    window,
                    bitmap,
                    { copyResult ->
                        if (copyResult == android.view.PixelCopy.SUCCESS) {
                            continuation.resume(bitmap.asImageBitmap())
                        } else {
                            try {
                                val canvas = android.graphics.Canvas(bitmap)
                                decorView.draw(canvas)
                                continuation.resume(bitmap.asImageBitmap())
                            } catch (_: Exception) {
                                continuation.resume(null)
                            }
                        }
                    },
                    android.os.Handler(android.os.Looper.getMainLooper())
                )
            }
        } else {
            val canvas = android.graphics.Canvas(bitmap)
            decorView.draw(canvas)
            bitmap.asImageBitmap()
        }
    } catch (_: Exception) {
        null
    }
}

// ==================== 主框架 ====================

/**
 * 顶栏胶囊左侧的迷你律动条：播放时跳动，暂停时静止为三根小矮条。
 * 暂停分支不建 infiniteTransition，不耗电。
 */
@Composable
private fun HomeEqBars(heights: List<Float>, alpha: Float, tint: Color) {
    Row(
        modifier = Modifier.height(16.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(LxSpacing.xxs)
    ) {
        heights.forEach { h ->
            Box(
                modifier = Modifier
                    .width(2.5.dp)
                    .fillMaxHeight(h.coerceIn(0.05f, 1f))
                    .clip(RoundedCornerShape(1.dp))
                    .background(tint.copy(alpha = alpha))
            )
        }
    }
}

@Composable
private fun HomePlayEqIcon(
    playing: Boolean,
    tint: Color = MaterialTheme.colorScheme.primary
) {
    if (playing) {
        val transition = rememberInfiniteTransition(label = "home_eq")
        val b1 by transition.animateFloat(
            initialValue = 0.25f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq1"
        )
        val b2 by transition.animateFloat(
            initialValue = 0.9f, targetValue = 0.3f,
            animationSpec = infiniteRepeatable(tween(560, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq2"
        )
        val b3 by transition.animateFloat(
            initialValue = 0.45f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(380, easing = LinearEasing), RepeatMode.Reverse),
            label = "eq3"
        )
        HomeEqBars(listOf(b1, b2, b3), 1f, tint)
    } else {
        // 未播放：显示音符图标（固定尺寸，不参与自适应）
        Icon(
            LxIcons.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = tint.copy(alpha = 0.9f)
        )
    }
}

/**
 * 应用壁纸统一画法：填充 + 可选模糊（0..24dp）+ 不透明度。
 * 模糊时轻微放大 1.06 倍，避免边缘采样出透明/黑边。
 */
private fun Modifier.wallpaperImage(alpha: Float, blurFraction: Float): Modifier {
    val radius = (blurFraction.coerceIn(0f, 1f) * 24f).dp
    return this
        .fillMaxSize()
        .then(
            if (radius > 0.dp) {
                Modifier
                    .graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                    }
                    .blur(radius, androidx.compose.ui.draw.BlurredEdgeTreatment.Unbounded)
            } else Modifier
        )
        .alpha(alpha)
}

/**
 * 全屏覆盖页统一容器（榜单 / 公开歌单 / 专辑 / 登录页）：
 * - 背景透明，直接透出全局唯一的壁纸层，页面切换不会重载图片 / 重启视频 / 重播 GIF；
 * - 进入：右侧滑入 + 淡入；返回：滑出 + 淡出，与二级页面切换保持同一套动效；
 * - 底层页面在覆盖期间只隐藏绘制（保留组合与滚动位置），退出时立刻露出来；
 * - 空白区域拦截触摸，避免点到隐藏的底层页面。
 */
@Composable
private fun <T : Any> PageOverlay(
    target: T?,
    label: String,
    content: @Composable (T) -> Unit,
) {
    AnimatedContent(
        targetState = target,
        transitionSpec = {
            // 与「酷狗歌单详情」等二级 tab 页同一套动效：整页从右侧滑入 + 淡入，返回时向右滑出 + 淡出
            (
                slideInHorizontally(tween(300, easing = FastOutSlowInEasing)) { it } +
                    fadeIn(tween(300))
                ) togetherWith (
                slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { it } +
                    fadeOut(tween(220))
                )
        },
        label = label,
        modifier = Modifier.fillMaxSize(),
    ) { item ->
        if (item != null) {
            Box(Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    awaitPointerEvent().changes.forEach { it.consume() }
                                }
                            }
                        }
                )
                content(item)
            }
        } else {
            // 空状态也占满全屏，避免 AnimatedContent 尺寸从 0 动画到全屏导致收页时裁切/跳动
            Box(Modifier.fillMaxSize())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun AppScaffold(
    onDynamicColorChange: (Boolean) -> Unit = {},
    onThemeColorChange: (String) -> Unit = {},
    themeSeedColor: String = "FF0087",
    onThemeSeedColorChange: (String) -> Unit = {},
    themePaletteStyle: String = "Vibrant",
    onThemePaletteStyleChange: (String) -> Unit = {},
    themeDarkMode: String = "auto",
    onThemeDarkModeChange: (String) -> Unit = {},
    themeColorAnimation: Boolean = true,
    onThemeColorAnimationChange: (Boolean) -> Unit = {},
    uiDensityScale: Float = 1f,
    onUiDensityScaleChange: (Float) -> Unit = {},
    bottomBarHeightScale: Float = 1f,
    onBottomBarHeightScaleChange: (Float) -> Unit = {},
    hapticEnabled: Boolean = true,
    onHapticEnabledChange: (Boolean) -> Unit = {},
    preferHighRefreshRate: Boolean = false,
    onPreferHighRefreshRateChange: (Boolean) -> Unit = {},
    favoriteToKugou: Boolean = true,
    onFavoriteToKugouChange: (Boolean) -> Unit = {},
    favoriteToNetease: Boolean = true,
    onFavoriteToNeteaseChange: (Boolean) -> Unit = {},
    favoriteToQq: Boolean = true,
    onFavoriteToQqChange: (Boolean) -> Unit = {},
    favoriteSyncLocal: Boolean = false,
    onFavoriteSyncLocalChange: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // 横屏检测：页面内容限宽居中用（旋转时 LocalConfiguration 变化会自动重组）
    val isLandscape = androidx.compose.ui.platform.LocalConfiguration.current.orientation ==
        android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val playerViewModel: PlayerViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    // 私人漫游：会话级控制器，切 tab 不中断漫游（按平台各一个，各自持久化）
    val roamingController = remember {
        PersonalRoamingController(
            context.applicationContext, playerViewModel, scope,
            NeteaseRoamingRepository(), prefsName = "roaming"
        )
    }
    val kugouRoamingController = remember {
        PersonalRoamingController(
            context.applicationContext, playerViewModel, scope,
            KuGouRoamingRepository(), prefsName = "roaming_kugou",
            initialCatalog = KuGouRoamingRepository.catalog
        )
    }
    val qqRoamingController = remember {
        val app = context.applicationContext
        PersonalRoamingController(
            app, playerViewModel, scope,
            com.example.lxmusic.data.roaming.QqRoamingRepository(app),
            prefsName = "roaming_qq",
            initialCatalog = com.example.lxmusic.data.roaming.QqRoamingRepository.cachedCatalog(app)
                ?: com.example.lxmusic.data.roaming.QqRoamingRepository.placeholder
        )
    }
    // QQ 音乐直连登录态初始化（重启后从 prefs 恢复凭证）
    LaunchedEffect(Unit) { com.example.lxmusic.data.qq.QqAuth.init(context.applicationContext) }
    val uiState by playerViewModel.uiState.collectAsState()
    val audioFormat by playerViewModel.audioFormat.collectAsState()
    // 未激活 = 「本地/插件模式」：有在线服务（BFF）但未激活时启用精简界面。
    // 开源构建（无 BFF）不做激活门禁，isGuest 恒为 false，保持原有界面与逻辑。
    val isGuest = KuGouApi.bffUrl.isNotBlank() && !ActivationState.canUseVip
    // 初始 tab 按模式选择：未激活直接落在搜索（11），避免冷启动先组合一帧首页触发首页请求
    var selectedTab by rememberSaveable { mutableIntStateOf(if (isGuest) 11 else 0) }
    // 两种模式的顶层 tab 集合（未激活没有首页，搜索成为顶层 tab）
    val topLevelTabs = remember(isGuest) { if (isGuest) setOf(11, 1, 2) else setOf(0, 1, 2) }
    // 未激活搜索音源：本地 + 公开元数据搜索 + 已启用插件。
    // selectedTab 变化时重算：从设置页导入插件后回到搜索即可见。
    val guestSearchSources: List<SearchSourceOption>? = if (isGuest) {
        remember(selectedTab) {
            buildList {
                add(SearchSourceOption("local", "本地"))
                add(SearchSourceOption("kugou", "酷狗"))
                add(SearchSourceOption("netease", "网易云"))
                add(SearchSourceOption("tx", "QQ音乐"))
                add(SearchSourceOption("kw", "酷我音乐"))
                com.example.lxmusic.data.plugin.PluginStore.enabled(context).forEach { plugin ->
                    add(
                        SearchSourceOption(
                            "plugin:${plugin.id}",
                            "插件·${plugin.name.ifBlank { plugin.fileName }}"
                        )
                    )
                }
            }
        }
    } else null
    val bottomTabs = if (isGuest) listOf(
        BottomBarTab(11, NavIcons.SearchFilled, NavIcons.SearchOutline, stringResource(R.string.title_search)),
        BottomBarTab(1, NavIcons.DiscoverFilled, NavIcons.DiscoverOutline, stringResource(R.string.nav_discover)),
        BottomBarTab(2, NavIcons.MineFilled, NavIcons.MineOutline, stringResource(R.string.nav_mine))
    ) else listOf(
        BottomBarTab(0, NavIcons.HomeFilled, NavIcons.HomeOutline, stringResource(R.string.nav_home)),
        BottomBarTab(1, NavIcons.DiscoverFilled, NavIcons.DiscoverOutline, stringResource(R.string.nav_discover)),
        BottomBarTab(2, NavIcons.MineFilled, NavIcons.MineOutline, stringResource(R.string.nav_mine))
    )
    var settingsSubPage by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(selectedTab) { if (selectedTab != 12) settingsSubPage = null }
    var isThemeRevealing by remember { mutableStateOf(false) }
    var themeRevealSnapshot by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var themeRevealOrigin by remember { mutableStateOf<Offset?>(null) }
    var themeRevealStartRadius by remember { mutableFloatStateOf(18f) }
    var themeRevealFallbackColor by remember { mutableStateOf<Color?>(null) }
    val currentBgColor = MaterialTheme.colorScheme.background
    var showPlayerPage by rememberSaveable { mutableStateOf(false) }
    // 播放器侧页（私人漫游 / 歌曲详情）是否打开：打开期间禁用整页下拉收起，避免手势冲突
    var playerSidePageActive by remember { mutableStateOf(false) }
    // ===== 展开/收起：沿用 NeriPlayer 的「共享封面飞行 + 容器形变」=====
    // 整页作为一张卡片从播放条矩形缩放到全屏（progress 0..1）；
    // 手指拖动时直接拥有 progress，松手交给 spring/250ms。
    val coverFlight = remember { SharedCoverFlightState() }
    // 封面位图缓存在根层：迷你条在播放页打开期间会离开组合，
    // 若把位图放在它内部（remember），收起时来不及重新加载 → 收起就没有封面飞行
    //（对应 NeriPlayer 的 RetainedPlaybackCoverBitmapCache）
    var flightArtwork by remember { mutableStateOf<ImageBitmap?>(null) }
    // 歌词页状态：由播放器翻页器驱动，此处仅作进程重建时的持久化镜像
    var showLyricsPage by rememberSaveable { mutableStateOf(false) }
    // 播放器翻页器：封面 0 / 歌词 1。私人漫游是封面页右滑拉出的侧页，不占页码。
    val playerCoverPageIndex = 0
    val playerLyricsPageIndex = 1
    val playerPagerState = rememberPagerState(
        initialPage = if (showLyricsPage) playerLyricsPageIndex else playerCoverPageIndex
    ) { 2 }
    // 展开/收起唯一进度源：拖动时读手指值、松手交给 spring / 250ms；
    // 上拉展开、下拉收起、返回键收起全部走这一个状态机。
    // 现代悬浮胶囊（右下角圆形胶囊）：封面**完整缩放**（直线插值保证不飞出卡片），
    // 卡面直接用深色纸面（胶囊的玻璃色会让卡片先灰一下）。原生主题保持原有表现不变。
    val settingsRepository = remember { SettingsRepository.get(context) }
    val capsuleMorphEntry = settingsRepository.floatingBottomBar
    // 歌词页收起时封面页在翻页器左边、并不在屏幕上，
    // 共享封面的落点会跑到屏幕外（就是「专辑图飞在卡片外面」）——胶囊模式下这一程不飞。
    val lyricsPageActive = playerPagerState.currentPage != playerCoverPageIndex
    val morphFlight = if (capsuleMorphEntry && lyricsPageActive) null else coverFlight
    val playerMorph = rememberNowPlayingMorphState(
        visible = showPlayerPage,
        flight = morphFlight,
        artwork = { flightArtwork }
    )
    // 重背景（GL 网格）：胶囊展开时等动画落地再挂，否则 GL 首帧会把展开动画堵住（点了半天才动）
    var heavyEffectsReady by remember { mutableStateOf(!capsuleMorphEntry) }
    LaunchedEffect(capsuleMorphEntry) {
        if (!capsuleMorphEntry) {
            heavyEffectsReady = true
            return@LaunchedEffect
        }
        // 迟滞：展开动画落地后才挂 GL 网格；收起要等几乎完全闭合才拆，
        // 否则收起过程中背景会在「网格↔渐变」之间切一次，看起来又是一次闪烁。
        androidx.compose.runtime.snapshotFlow { playerMorph.value }.collect { v ->
            val ready = when {
                v >= .995f -> true
                v <= .05f -> false
                else -> heavyEffectsReady
            }
            if (heavyEffectsReady != ready) heavyEffectsReady = ready
        }
    }
    // 播放器菜单 → 独立页面（声音设置 / 均衡器）：覆盖在播放器之上，返回键优先关闭
    var showSoundSettingsPage by rememberSaveable { mutableStateOf(false) }
    var showEqualizerPage by rememberSaveable { mutableStateOf(false) }
    // 「我的」账号卡当前平台（kugou / netease）：顶栏切换胶囊与卡片共用同一个状态，
    // 持久化在 mine_state/account_card_selected，重启后保持上次选择。
    // 声明放在播放器页索引之前：页数/页码都由它直接推导，切平台当帧就是新值，
    // 不会再出现「先按旧页数滚一次、下一帧页数才变」导致停在漫游/歌词页的问题。
    var mineAccountPlatform by rememberSaveable {
        mutableStateOf(
            context.getSharedPreferences("mine_state", android.content.Context.MODE_PRIVATE)
                .getString("account_card_selected", "kugou") ?: "kugou"
        )
    }
    // 在线歌单管理页当前打开的账号平台（酷狗 / 网易云 / QQ）
    var managePlaylistPlatform by rememberSaveable { mutableStateOf(ACCOUNT_PLATFORM_KUGOU) }
    fun setMineAccountPlatform(platform: String) {
        if (platform == mineAccountPlatform) return
        mineAccountPlatform = platform
        context.getSharedPreferences("mine_state", android.content.Context.MODE_PRIVATE)
            .edit().putString("account_card_selected", platform).apply()
    }
    // 切平台：回到封面页，避免下次打开播放器停在歌词页
    LaunchedEffect(mineAccountPlatform) {
        if (playerPagerState.currentPage != playerCoverPageIndex) {
            playerPagerState.scrollToPage(playerCoverPageIndex)
        }
    }
    LaunchedEffect(playerPagerState.currentPage, playerLyricsPageIndex) {
        showLyricsPage = playerPagerState.currentPage == playerLyricsPageIndex
    }
    // 收起落地后把翻页器复位到封面页：
    // 否则下次展开会停在歌词页，共享封面的落点（在封面页上）跑到屏外，展开动画就错位了。
    // 等 morph 完全卸载再复位，收起过程不会突然翻页。
    LaunchedEffect(showPlayerPage, playerMorph.mounted) {
        if (!showPlayerPage && !playerMorph.mounted && playerPagerState.currentPage != playerCoverPageIndex) {
            playerPagerState.scrollToPage(playerCoverPageIndex)
        }
    }
    // 播放器展开/收起共用的屏幕高度
    val configuration = LocalConfiguration.current
    val screenHeightPx = with(LocalDensity.current) { configuration.screenHeightDp.dp.toPx() }
    val screenWidthPx = with(LocalDensity.current) { configuration.screenWidthDp.dp.toPx() }
    var previousTab by rememberSaveable { mutableIntStateOf(0) }

    // 进程重建后，依赖非持久化数据的子页面（4-7 每日/历史/风格列表、8-10 歌单详情）
    // 数据已丢失，回退到父级页面，避免显示空白列表。
    // 未激活模式没有首页（0）及其子页，统一落到搜索（11）。
    LaunchedEffect(Unit) {
        if (isGuest) {
            when (selectedTab) {
                0, 13, 18, 19, in 4..7 -> selectedTab = 11
                in 8..10 -> selectedTab = 2
            }
        } else {
            when (selectedTab) {
                in 4..7 -> selectedTab = 0
                13 -> selectedTab = 0
                18 -> selectedTab = 0
                19 -> selectedTab = 0
                in 8..10 -> selectedTab = 2
            }
        }
    }

    // 激活成功后立即切到完整版首页；解绑（Activity.recreate 重建）时由上面的恢复逻辑落到搜索
    var wasGuest by remember { mutableStateOf(isGuest) }
    LaunchedEffect(isGuest) {
        if (wasGuest && !isGuest) selectedTab = 0
        wasGuest = isGuest
    }

    val currentSong = uiState.currentSong
    val currentSongList = uiState.queue
    val currentSongIndex = uiState.currentIndex
    val isPlaying = uiState.isPlaying
    val currentPlayingPath = uiState.currentPlayingPath
    val playMode = uiState.playMode

    var showPlaylistSheet by remember { mutableStateOf(false) }
    // 播放队列的 CD 唱片墙（从播放列表面板顶栏进入）
    var showQueueShelf by remember { mutableStateOf(false) }
    // 在线歌词（播放页与全屏歌词页共享）
    // 首帧只读内存缓存（0ms）；磁盘命中挪到 LaunchedEffect 的 IO 里回填——
    // 原实现组合期同步 readText，每次切歌都在主线程做文件 IO（冷盘拖慢首帧）
    val initialCachedLyric = remember(currentSong?.filePath) {
        currentSong?.let { song ->
            com.example.lxmusic.data.LyricRepository.getMemoryCachedLyric(song)
                ?: song.lyrics?.takeIf { it.isNotBlank() }
        }
    }
    var onlineLyrics by remember(currentSong?.filePath) { mutableStateOf(initialCachedLyric) }

    // 翻译（LRC 文本，来自网易云 tlyric / QQ trans）：独立于主歌词的内存通路
    var onlineTranslationText by remember(currentSong?.filePath) {
        mutableStateOf(currentSong?.let { com.example.lxmusic.data.LyricRepository.getTranslationMemory(it) })
    }

    LaunchedEffect(currentSong?.filePath) {
        val song = currentSong ?: return@LaunchedEffect

        // 0. 内存未命中时从磁盘缓存回填（IO）：补回原先组合期同步读盘的能力，
        //    且发生在下方"最高精度已缓存可跳过网络"判定之前，行为与原实现一致
        if (onlineLyrics == null) {
            val disk = withContext(Dispatchers.IO) {
                runCatching {
                    com.example.lxmusic.data.LyricRepository.getCachedLyric(context, song)
                }.getOrNull()
            }
            if (!disk.isNullOrBlank() &&
                currentSong?.filePath == song.filePath &&
                onlineLyrics == null
            ) {
                onlineLyrics = disk
            }
        }

        // 1. 立即在后台静默预加载后续曲目与前一首曲目，确保连续切歌 0ms 秒开
        val next1 = currentSongList.getOrNull(currentSongIndex + 1)
        val next2 = currentSongList.getOrNull(currentSongIndex + 2)
        val prev1 = currentSongList.getOrNull(currentSongIndex - 1)
        launch(Dispatchers.IO) {
            com.example.lxmusic.data.LyricRepository.preload(context, next1)
            com.example.lxmusic.data.LyricRepository.preload(context, next2)
            com.example.lxmusic.data.LyricRepository.preload(context, prev1)
        }

        // 2. 若已有最高精度逐字歌词（TTML、YRC 或 QRC），无需重复发起网络拉取；
        //    但翻译仍要补拉（翻译不落盘，重启后内存为空）
        val currentHasVerbatim = com.example.lxmusic.data.LyricRepository.isVerbatimLyric(onlineLyrics)
        // 本进程内已确认这首歌拿不到逐字（既无 AMLL 也无 YRC，多为老歌）：
        // 已有整行歌词就不再重复打 AMLL 双镜像 + /lyric/new（一次播放可省 4-6 个请求）
        val verbatimGaveUp = !currentHasVerbatim && !onlineLyrics.isNullOrBlank() &&
            com.example.lxmusic.data.LyricRepository.isVerbatimUnavailable(song)
        if (currentHasVerbatim || verbatimGaveUp) {
            if (onlineTranslationText == null) {
                launch(Dispatchers.IO) {
                    val t = runCatching {
                        com.example.lxmusic.data.LyricRepository.fetchTranslation(song)
                    }.getOrNull()
                    if (!t.isNullOrBlank()) {
                        withContext(Dispatchers.Main) {
                            if (onlineTranslationText == null) onlineTranslationText = t
                        }
                    }
                }
            }
            return@LaunchedEffect
        }

        // 3. 双通路并发拉取（Native 极速通道 ~150ms 先顶上 + 高画质逐字通道平滑升级）
        kotlinx.coroutines.coroutineScope {
            // 通路 A：原生平台歌词（网易云或酷狗），通常 150ms 内极速返回
            launch(Dispatchers.IO) {
                try {
                    val nativeContent = com.example.lxmusic.data.LyricRepository.fetchNativeLyric(song)
                    if (!nativeContent.isNullOrBlank()) {
                        withContext(Dispatchers.Main) {
                            // 仅当当前还没有获取到更高规格的逐字时先展示原生歌词
                            if (onlineLyrics == null || (!com.example.lxmusic.ui.lyrics.isTtmlLyrics(onlineLyrics!!) && !com.example.lxmusic.ui.lyrics.isNeteaseYrc(onlineLyrics!!) && !com.example.lxmusic.ui.lyrics.isQrcLyrics(onlineLyrics!!) && !com.example.lxmusic.ui.lyrics.isKrcLyrics(onlineLyrics!!))) {
                                onlineLyrics = nativeContent
                            }
                            // fetchNativeLyric 顺带缓存了 tlyric，回填翻译
                            if (onlineTranslationText == null) {
                                onlineTranslationText =
                                    com.example.lxmusic.data.LyricRepository.getTranslationMemory(song)
                            }
                        }
                        com.example.lxmusic.data.LyricRepository.putCachedLyric(context, song, nativeContent)
                    }
                } catch (_: Exception) {}
            }

            // 通路 B：最高品质逐字通道（AMLL TTML -> 网易云 YRC -> QQ音乐 QRC）
            launch(Dispatchers.IO) {
                try {
                    val bestVerbatim = com.example.lxmusic.data.LyricRepository.fetchAmllLyric(song)
                    if (!bestVerbatim.isNullOrBlank()) {
                        withContext(Dispatchers.Main) {
                            onlineLyrics = bestVerbatim
                            // QQ 通路在 fetchAmllLyric 内经 onTranslation 回填了翻译
                            if (onlineTranslationText == null) {
                                onlineTranslationText =
                                    com.example.lxmusic.data.LyricRepository.getTranslationMemory(song)
                            }
                        }
                        com.example.lxmusic.data.LyricRepository.putCachedLyric(context, song, bestVerbatim)
                    }
                } catch (_: Exception) {}
            }
        }

        // 通路 C：跨源逐字兜底（官方 YRC 无 + AMLL 未收录 → 借酷狗 KRC，时长±2s + 文本重合率双校验）
        // 必须在 A/B 都结束后才跑：它是最后一档，前两档已有逐字就不浪费请求
        val textBeforeCross = onlineLyrics
        if (!com.example.lxmusic.data.LyricRepository.isVerbatimLyric(textBeforeCross) &&
            !textBeforeCross.isNullOrBlank() &&
            currentSong?.filePath == song.filePath
        ) {
            val cross = kotlin.runCatching {
                com.example.lxmusic.data.LyricRepository.fetchCrossSourceVerbatim(song, textBeforeCross)
            }.getOrNull()
            if (!cross.isNullOrBlank()) {
                onlineLyrics = cross
                com.example.lxmusic.data.LyricRepository.putCachedLyric(context, song, cross)
            }
        }

        // 三条通道都结束：若最终只有整行歌词拿不到逐字（AMLL 未收录 + /lyric/new 无 yrc + 跨源未命中），
        // 本次进程内结案——否则老歌每次播放都会重打 AMLL 双镜像 + /lyric/new。
        if (!onlineLyrics.isNullOrBlank() &&
            !com.example.lxmusic.data.LyricRepository.isVerbatimLyric(onlineLyrics) &&
            currentSong?.filePath == song.filePath
        ) {
            com.example.lxmusic.data.LyricRepository.markVerbatimUnavailable(song)
        }
    }
    val currentSongLyrics = currentSong?.lyrics
    val currentLyricsText = when {
        !onlineLyrics.isNullOrBlank() && (com.example.lxmusic.ui.lyrics.isTtmlLyrics(onlineLyrics!!) || com.example.lxmusic.ui.lyrics.isNeteaseYrc(onlineLyrics!!) || com.example.lxmusic.ui.lyrics.isQrcLyrics(onlineLyrics!!) || com.example.lxmusic.ui.lyrics.isKrcLyrics(onlineLyrics!!)) -> onlineLyrics
        !currentSongLyrics.isNullOrBlank() && (com.example.lxmusic.ui.lyrics.isTtmlLyrics(currentSongLyrics) || com.example.lxmusic.ui.lyrics.isNeteaseYrc(currentSongLyrics) || com.example.lxmusic.ui.lyrics.isQrcLyrics(currentSongLyrics) || com.example.lxmusic.ui.lyrics.isKrcLyrics(currentSongLyrics)) -> currentSongLyrics
        !onlineLyrics.isNullOrBlank() -> onlineLyrics
        else -> currentSongLyrics
    }
    // 翻译条目（±450ms 容差与主歌词行对齐，attachTranslations 消费）
    val currentTranslationEntries = remember(onlineTranslationText) {
        onlineTranslationText?.let { text ->
            com.example.lxmusic.ui.lyrics.parseNeteaseLrc(text).takeIf { it.isNotEmpty() }
        }
    }
    var showRankDetail by remember { mutableStateOf<RankItem?>(null) }
    var showPublicPlaylist by remember { mutableStateOf<PublicPlaylistProviders.PublicPlaylist?>(null) }
    // 「我的」页网易云 / QQ 我的歌单：走二级 tab（和酷狗平台我的歌单同一套切页动画），不再用覆盖层
    var selectedPublicPlaylist by remember { mutableStateOf<PublicPlaylistProviders.PublicPlaylist?>(null) }
    var tabPublicPlaylistTitle by remember { mutableStateOf("") }
    var tabPublicPlaylistMenuAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showPublicAlbum by remember { mutableStateOf<SearchAlbumItem?>(null) }
    var showLoginPage by rememberSaveable { mutableStateOf(false) }
    var loginVersion by rememberSaveable { mutableIntStateOf(0) }
    // 网易云登录页（与酷狗登录页互不干扰，各自独立的覆盖层与版本号）
    var showNeteaseLoginPage by rememberSaveable { mutableStateOf(false) }
    var neteaseVersion by rememberSaveable { mutableIntStateOf(0) }
    // QQ 音乐登录页（独立覆盖层 + 版本号）
    var showQqLoginPage by rememberSaveable { mutableStateOf(false) }
    var qqVersion by rememberSaveable { mutableIntStateOf(0) }

    // 激活成功但未登录时，弹窗里点「去登录」→ 打开登录页
    LaunchedEffect(com.example.lxmusic.ui.components.AppUiEvents.requestLogin) {
        if (com.example.lxmusic.ui.components.AppUiEvents.requestLogin) {
            com.example.lxmusic.ui.components.AppUiEvents.requestLogin = false
            showLoginPage = true
        }
    }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchSelectedType by rememberSaveable { mutableStateOf("song") }
    // 搜索音源：默认跟随当前账号平台；手动切换后记住，直到下次切换账号平台再恢复跟随
    // （持久化在 prefs "music_source"，启动时恢复）
    var searchSource by rememberSaveable { mutableStateOf("kugou") }
    var searchPlaylistId by rememberSaveable { mutableLongStateOf(0L) }
    var searchPlaylistName by rememberSaveable { mutableStateOf("") }
    var searchPlaylistCover by rememberSaveable { mutableStateOf("") }
    var searchPlaylistAuthor by rememberSaveable { mutableStateOf("") }
    var searchPlaylistGid by rememberSaveable { mutableStateOf("") }
    var dailySongsForList by remember { mutableStateOf<List<DailyRecommendSong>>(emptyList()) }
    // 网易云每日推荐的列表页数据（非空时 tab 4 优先展示它，酷狗入口会把它清空）
    var neteaseDailyForList by remember { mutableStateOf<List<SongInfo>?>(null) }
    var vipSongsForList by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    var millionSongsForList by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    var networkSongsForList by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    var customSongsForList by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    var historySongsForList by remember { mutableStateOf<List<DailyRecommendSong>>(emptyList()) }
    var styleSongsForList by remember { mutableStateOf<List<DailyRecommendSong>>(emptyList()) }
    var selectedPlaylist by remember { mutableStateOf<UserPlaylistItem?>(null) }
    var selectedCollectionType by rememberSaveable { mutableStateOf("") }  // "favorites" 或 "playlist"
    var homeAllSongs by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    var homeScrollIndex by rememberSaveable { mutableIntStateOf(0) }
    var homeScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    val homeListState = rememberLazyListState(initialFirstVisibleItemIndex = homeScrollIndex, initialFirstVisibleItemScrollOffset = homeScrollOffset)
    // 首页顶部推荐栏横滑进度（与首页外层列表一致：状态对象只建一次，切 tab 复用同一对象）
    var homeRecommendIndex by rememberSaveable { mutableIntStateOf(0) }
    var homeRecommendOffset by rememberSaveable { mutableIntStateOf(0) }
    val homeRecommendListState = rememberLazyListState(homeRecommendIndex, homeRecommendOffset)
    // QQ 音乐首页滚动位置：提到 MainActivity 层，切 tab 回来复用同一状态对象
    val qqHomeListState = rememberLazyListState()
    var discoverScrollIndex by rememberSaveable { mutableIntStateOf(0) }
    var discoverScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    val discoverListState = rememberLazyListState(initialFirstVisibleItemIndex = discoverScrollIndex, initialFirstVisibleItemScrollOffset = discoverScrollOffset)
    // 发现页推荐子页滚动进度（与排行榜列表一致：状态对象只建一次，切底栏 tab 复用同一对象）
    var discoverRecommendScrollIndex by rememberSaveable { mutableIntStateOf(0) }
    var discoverRecommendScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    val discoverRecommendListState = rememberLazyListState(initialFirstVisibleItemIndex = discoverRecommendScrollIndex, initialFirstVisibleItemScrollOffset = discoverRecommendScrollOffset)
    // 我的页滚动进度（与发现页一致：LazyListState 提升到外层只建一次，切 tab 复用同一对象）
    var mineScrollY by rememberSaveable { mutableIntStateOf(0) }
    val mineListState = rememberLazyListState(
        initialFirstVisibleItemIndex = 0,
        initialFirstVisibleItemScrollOffset = mineScrollY
    )
    LaunchedEffect(mineListState.firstVisibleItemScrollOffset) {
        mineScrollY = mineListState.firstVisibleItemScrollOffset
    }
    val neteaseLoggedIn = remember(neteaseVersion, mineAccountPlatform) {
        NeteaseAuth.isLoggedIn(context)
    }
    val qqLoggedIn = remember(qqVersion, mineAccountPlatform) {
        com.example.lxmusic.data.qq.QqAuth.isLoggedIn(context)
    }
    LaunchedEffect(qqLoggedIn) {
        if (qqLoggedIn) {
            qqRoamingController.refreshCatalog()
            // 补拉/刷新 QQ 昵称与头像（老登录态可能只存了头像）
            scope.launch {
                val before = com.example.lxmusic.data.qq.QqAuth.profile
                val fresh = runCatching { com.example.lxmusic.data.qq.QqDirectClient.refreshProfile() }.getOrNull()
                if (fresh != null && (fresh.nickname != before.nickname || fresh.avatarUrl != before.avatarUrl)) {
                    qqVersion++
                }
            }
        }
    }
    // 切换平台会改变播放器页数与页码顺序（网易云多一页漫游），
    // 统一回到封面页，否则下次打开播放器会停在漫游/歌词页
    LaunchedEffect(mineAccountPlatform) {
        if (playerPagerState.currentPage != playerCoverPageIndex) {
            playerPagerState.scrollToPage(playerCoverPageIndex)
        }
    }
    // 歌单详情列表滚动保留（返回重进同歌单不丢位置；换歌单回到顶部）
    var playlistDetailScrollIndex by rememberSaveable { mutableIntStateOf(0) }
    var playlistDetailScrollOffset by rememberSaveable { mutableIntStateOf(0) }
    val playlistDetailListState = rememberLazyListState(
        initialFirstVisibleItemIndex = playlistDetailScrollIndex,
        initialFirstVisibleItemScrollOffset = playlistDetailScrollOffset
    )
    LaunchedEffect(
        playlistDetailListState.firstVisibleItemIndex,
        playlistDetailListState.firstVisibleItemScrollOffset
    ) {
        playlistDetailScrollIndex = playlistDetailListState.firstVisibleItemIndex
        playlistDetailScrollOffset = playlistDetailListState.firstVisibleItemScrollOffset
    }
    val playlistDetailId = selectedPlaylist?.listid
    LaunchedEffect(playlistDetailId) {
        if (playlistDetailId != null) playlistDetailListState.scrollToItem(0)
    }
    var homeClickRefresh by remember { mutableStateOf<(() -> Unit)?>(null) }
    var isHomeRefreshing by remember { mutableStateOf(false) }
    var isSelectionModeActive by remember { mutableStateOf(false) }
    LaunchedEffect(selectedTab) {
        isSelectionModeActive = false
    }
    var selectedCollectionPlaylistId by rememberSaveable { mutableLongStateOf(0L) }
    var onlineSongList by remember { mutableStateOf<List<SongInfo>>(emptyList()) }
    val settingsPrefs = remember { context.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE) }
    val authPrefs = remember { context.getSharedPreferences("auth", android.content.Context.MODE_PRIVATE) }
    // 账号平台 → 搜索音源 / 发现页平台联动（手动切换保留；切换账号平台后重置为跟随）
    var lastSyncedPlatform by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(mineAccountPlatform, isGuest) {
        if (isGuest) {
            lastSyncedPlatform = mineAccountPlatform
            return@LaunchedEffect
        }
        if (lastSyncedPlatform == null) {
            val savedDiscover = settingsPrefs.getString("discover_platform", null)
            discoverPlatform = savedDiscover
                ?.takeIf { it == "kg" || it == "wy" || it == "tx" }
                ?: activePlatformToDiscoverKey(mineAccountPlatform)
        } else if (lastSyncedPlatform != mineAccountPlatform) {
            // 账号平台切换：搜索 / 发现 / 首页 / 漫游全部跟随新平台
            discoverPlatform = activePlatformToDiscoverKey(mineAccountPlatform)
            searchSource = activePlatformToSearchSource(mineAccountPlatform)
            settingsPrefs.edit()
                .putString("discover_platform", discoverPlatform)
                .putString("music_source", searchSource)
                .apply()
        }
        lastSyncedPlatform = mineAccountPlatform
    }
    var blurNavBar by remember { mutableStateOf(settingsRepository.blurNavBar) }
    // 默认关闭悬浮底栏（原生主题下使用传统导航栏）
    var floatingBottomBar by remember { mutableStateOf(settingsRepository.floatingBottomBar) }
    // 主题包可以整套切换皮肤（现代化 ⇄ 原生），会改写仓库里的这两项。
    // 这两个本地状态是"快照"，不加同步的话切换要重启才可见。
    LaunchedEffect(settingsRepository.floatingBottomBar) {
        floatingBottomBar = settingsRepository.floatingBottomBar
    }
    var navBarOpacity by remember { mutableFloatStateOf(settingsRepository.navBarOpacity) }
    var playerBarOpacity by remember { mutableFloatStateOf(settingsRepository.playerBarOpacity) }
    var followThemeColor by remember { mutableStateOf(settingsRepository.followThemeColor) }
    var playerBarWhiteBlend by remember { mutableFloatStateOf(settingsRepository.playerBarWhiteBlend) }
    var floatingBarOpacity by remember { mutableFloatStateOf(settingsRepository.floatingBarOpacity) }
    // 底栏 / 播放条的几何与透明度：工坊「原生调校」与设置页都会写仓库，
    // 本地快照必须跟仓库走，否则工坊里调完看不出变化（原先只有 floatingBottomBar
    // 与 liquidGlass 两处有同步，其余全靠设置页的回调同时改两份）。
    LaunchedEffect(settingsRepository.blurNavBar) {
        blurNavBar = settingsRepository.blurNavBar
    }
    LaunchedEffect(settingsRepository.navBarOpacity) {
        navBarOpacity = settingsRepository.navBarOpacity
    }
    LaunchedEffect(settingsRepository.playerBarOpacity) {
        playerBarOpacity = settingsRepository.playerBarOpacity
    }
    LaunchedEffect(settingsRepository.playerBarWhiteBlend) {
        playerBarWhiteBlend = settingsRepository.playerBarWhiteBlend
    }
    LaunchedEffect(settingsRepository.floatingBarOpacity) {
        floatingBarOpacity = settingsRepository.floatingBarOpacity
    }
    val glassBackdrop = rememberLayerBackdrop()
    // 只捕获壁纸层的 backdrop：供内容区内的玻璃圆钮采样，避免采样到包含自身的祖先层造成 RenderNode 循环
    val wallpaperBackdrop = rememberLayerBackdrop()
    // 首页顶栏磨砂采样源：壁纸（zIndex 0）+ 首页列表（zIndex 1），
    // 顶栏用渐进模糊实时采样这两层，内容滑到顶栏下方时会一起被磨砂掉。
    val homeTopHazeState = rememberHazeState()
    
    // 本地音乐左侧面板状态（提升到 MainActivity，顶栏汉堡按钮与页面共享）
    var localShowSidePanel by remember { mutableStateOf(false) }
    val localPanelOffset = remember { Animatable(0f) }
    val localPanelWidthPx = with(LocalDensity.current) { 200.dp.toPx() }
    var localDrawerSection by remember { mutableIntStateOf(0) }
    var localScanTrigger by remember { mutableIntStateOf(0) }
    var locatePlayingSong by remember { mutableIntStateOf(0) }

    // 离开本地音乐页时收起侧边栏
    LaunchedEffect(selectedTab) {
        if (selectedTab != 3) {
            localShowSidePanel = false
        }
    }
    
    // 液态玻璃设置
    val liquidGlassSettings = remember { LiquidGlassSettings(context) }
    var liquidGlass by remember { mutableStateOf(liquidGlassSettings._enabled) }
    LaunchedEffect(settingsRepository.liquidGlass) {
        liquidGlass = settingsRepository.liquidGlass
    }
    
    var playerBgOpacity by remember { mutableFloatStateOf(settingsRepository.playerBgOpacity) }
    var playerBlur by remember { mutableStateOf(settingsRepository.playerBlur) }
    var playerDynamicBg by remember { mutableStateOf(settingsRepository.playerDynamicBg) }
    var playerRoundAlbum by remember { mutableStateOf(settingsRepository.playerRoundAlbum) }
    // 工坊「原生调校」里的封面形状开关写的也是仓库，这里同样反向同步
    LaunchedEffect(settingsRepository.playerRoundAlbum) {
        playerRoundAlbum = settingsRepository.playerRoundAlbum
    }
    var playerRotate by remember { mutableStateOf(settingsRepository.playerRotate) }
    var playerVinylStyle by remember { mutableStateOf(settingsRepository.playerVinylStyle) }
    var playerVinylPointer by remember { mutableStateOf(settingsRepository.playerVinylPointer) }
    var playerVinylBase by remember { mutableStateOf(settingsRepository.playerVinylBase) }
    var playerBgEnhance by remember { mutableStateOf(settingsRepository.playerBgEnhance) }
    var playerHyperBg by remember { mutableStateOf(settingsRepository.playerHyperBg) }
    var playerFluidAmbientBg by remember { mutableStateOf(settingsRepository.playerFluidAmbientBg) }
    var playerMeshBg by remember { mutableStateOf(settingsRepository.playerMeshBg) }
    // 频谱律动（Mesh）高级参数
    var meshFlowSpeed by remember { mutableFloatStateOf(settingsRepository.meshFlowSpeed) }
    var meshRenderScale by remember { mutableFloatStateOf(settingsRepository.meshRenderScale) }
    var meshSensitivity by remember { mutableFloatStateOf(settingsRepository.meshSensitivity) }
    var meshSubdivision by remember { mutableIntStateOf(settingsRepository.meshSubdivision) }
    var meshStaticMode by remember { mutableStateOf(settingsRepository.meshStaticMode) }
    var meshAnimation by remember { mutableStateOf(settingsRepository.meshAnimation) }
    var playerWaveformSlider by remember { mutableStateOf(settingsRepository.playerWaveformSlider) }
    var playerLyricsWordEffect by remember { mutableStateOf(settingsRepository.playerLyricsWordEffect) }
    var playerMeiloxLyrics by remember { mutableStateOf(settingsRepository.playerMeiloxLyrics) }
    var playerLyricsSeekPreview by remember { mutableStateOf(settingsRepository.playerLyricsSeekPreview) }
    var playerCoverBlurBg by remember { mutableStateOf(settingsRepository.playerCoverBlurBg) }
    var playerCoverBlurAmount by remember { mutableFloatStateOf(settingsRepository.playerCoverBlurAmount) }
    var playerCoverBlurDarken by remember { mutableFloatStateOf(settingsRepository.playerCoverBlurDarken) }
    var playerAudioReactive by remember { mutableStateOf(settingsRepository.playerAudioReactive) }
    var playerLyricBlur by remember { mutableStateOf(settingsRepository.playerLyricBlur) }
    var playerLyricBlurAmount by remember { mutableFloatStateOf(settingsRepository.playerLyricBlurAmount) }
    var playerTapCoverToLyrics by remember { mutableStateOf(settingsRepository.playerTapCoverToLyrics) }
    var playerMinimalistControls by remember { mutableStateOf(settingsRepository.playerMinimalistControls) }
    var playerShowTopFavorite by remember { mutableStateOf(settingsRepository.playerShowTopFavorite) }
    var playerLyricsHideControls by remember { mutableStateOf(settingsRepository.lyricsHideControls) }
    var playerLyricFontSize by remember { mutableFloatStateOf(settingsRepository.playerLyricFontSize) }
    var playerLyricFontWeight by remember { mutableFloatStateOf(settingsRepository.playerLyricFontWeight) }
    var playerLyricAlignment by remember { mutableStateOf(settingsRepository.playerLyricAlignment) }
    var playerCoverLyricFontSize by remember { mutableFloatStateOf(settingsRepository.playerCoverLyricFontSize) }
    var playerCoverLyricFontWeight by remember { mutableFloatStateOf(settingsRepository.playerCoverLyricFontWeight) }
    var playerCoverLyricAlignment by remember { mutableStateOf(settingsRepository.playerCoverLyricAlignment) }
    var playbackKeepProgress by remember { mutableStateOf(settingsRepository.playbackKeepProgress) }
    var playbackKeepMode by remember { mutableStateOf(settingsRepository.playbackKeepMode) }
    var playbackBluetoothStop by remember { mutableStateOf(settingsRepository.playbackBluetoothStop) }
    var playbackFadeIn by remember { mutableStateOf(settingsRepository.playbackFadeIn) }
    var playbackFadeInMs by remember { mutableIntStateOf(settingsRepository.playbackFadeInMs) }
    var playbackCrossfadeNext by remember { mutableStateOf(settingsRepository.playbackCrossfadeNext) }
    var playbackCrossfadeInMs by remember { mutableIntStateOf(settingsRepository.playbackCrossfadeInMs) }
    var playbackVolumeNormalization by remember { mutableStateOf(settingsRepository.playbackVolumeNormalization) }
    var playbackVolumeBalance by remember { mutableFloatStateOf(settingsRepository.playbackVolumeBalance) }
    var playbackHighRes by remember { mutableStateOf(settingsRepository.playbackHighRes) }
    var playbackPreemptFocus by remember { mutableStateOf(settingsRepository.playbackPreemptFocus) }
    var playbackPauseOnOtherApp by remember { mutableStateOf(settingsRepository.playbackPauseOnOtherApp) }
    var backgroundImageUri by remember {
        // 兼容旧版本的 filesDir/bg_image.jpg；新版本统一为 filesDir/bg_media.<ext>
        val legacy = File(context.filesDir, "bg_image.jpg")
        val saved = settingsRepository.bgImagePath
            ?: legacy.takeIf { it.exists() }?.absolutePath?.also { settingsRepository.bgImagePath = it }
        mutableStateOf(saved?.let { Uri.fromFile(File(it)).toString() })
    }
    var bgOpacity by remember { mutableFloatStateOf(settingsRepository.bgOpacity) }
    var bgBlur by remember { mutableFloatStateOf(settingsRepository.bgBlur) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val applied = com.example.lxmusic.data.WallpaperStore.importUriToApplied(context, uri)
            if (applied != null) {
                backgroundImageUri = Uri.fromFile(File(applied)).toString() + "?t=${System.currentTimeMillis()}"
                settingsRepository.bgImagePath = applied
                settingsRepository.bgLuminance = com.example.lxmusic.data.WallpaperStore.luminanceOf(applied)
            }
        }
    }

    // 收藏状态
    val db = remember { MusicDatabase.getDatabase(context) }
    val collectionDao = remember { db.collectionDao() }
    var isCurrentSongFavorite by remember { mutableStateOf(false) }
    // 开启「收藏到酷狗」时每次增删后 +1，强制重查一次红心状态
    var kugouLikeTick by remember { mutableStateOf(0) }
    // 网易云 / 酷狗官方喜欢状态（内存镜像 + 本地缓存，点击即时亮、后台校准）
    val neteaseAuthState = remember(neteaseVersion) { NeteaseAuth.load(context) }
    val neteaseLikedIds by NeteaseLibrary.likedIds.collectAsState()
    val neteaseLikePending by NeteaseLibrary.pendingLikes.collectAsState()
    val kugouLikedHashes by com.example.lxmusic.data.kugou.KuGouLibrary.likedHashes.collectAsState()
    val kugouLikePending by com.example.lxmusic.data.kugou.KuGouLibrary.pendingHashes.collectAsState()
    val kugouAuthUidNow = KuGouApi.userid.toLongOrNull() ?: 0L
    // QQ 官方喜欢状态
    val qqLikedMids by com.example.lxmusic.data.qq.QqLibrary.likedMids.collectAsState()
    val qqLikePendingMids by com.example.lxmusic.data.qq.QqLibrary.pendingMids.collectAsState()
    LaunchedEffect(
        currentSong?.filePath, favoriteToKugou, favoriteToNetease, favoriteToQq, kugouLikeTick,
        neteaseLoggedIn, neteaseVersion, neteaseLikedIds,
        kugouAuthUidNow, kugouLikedHashes,
        qqLoggedIn, qqVersion, qqLikedMids
    ) {
        val fp = currentSong?.filePath ?: return@LaunchedEffect
        val isSchemeSong = fp.contains("://")
        val isLocalFile = fp.startsWith("/")
        val parts = fp.split("|")
        val hash = if (isSchemeSong || isLocalFile) "" else parts.getOrElse(0) { "" }
        val audioId = if (isSchemeSong || isLocalFile) 0L else parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
        if (!isSchemeSong && !isLocalFile && hash.isBlank()) {
            isCurrentSongFavorite = false
            return@LaunchedEffect
        }
        val key = if (isSchemeSong || isLocalFile) fp else "${hash}|${audioId}"
        if (favoriteToNetease && neteaseLoggedIn && NeteaseApi.isNeteasePath(fp)) {
            val sid = NeteaseApi.neteaseSongIdOf(fp) ?: 0L
            NeteaseLibrary.prime(context, neteaseAuthState.uid)
            NeteaseLibrary.ensureLoaded(context, neteaseAuthState.uid)
            isCurrentSongFavorite = sid > 0L && sid in neteaseLikedIds
            return@LaunchedEffect
        }
        if (favoriteToKugou && !isSchemeSong && !fp.startsWith("/") && kugouAuthUidNow > 0L && KuGouApi.token.isNotBlank()) {
            val norm = KuGouApi.normalizedHash(fp)
            com.example.lxmusic.data.kugou.KuGouLibrary.prime(context, kugouAuthUidNow)
            com.example.lxmusic.data.kugou.KuGouLibrary.ensureLoaded(context, kugouAuthUidNow)
            isCurrentSongFavorite = norm.isNotBlank() && norm in kugouLikedHashes
            return@LaunchedEffect
        }
        if (favoriteToQq && qqLoggedIn && fp.startsWith("tx://")) {
            val mid = com.example.lxmusic.data.qq.QqDirectClient.midOfPath(fp)
            com.example.lxmusic.data.qq.QqLibrary.prime(
                context,
                com.example.lxmusic.data.qq.QqLibrary.currentUid(context)
            )
            com.example.lxmusic.data.qq.QqLibrary.ensureLoaded(context)
            isCurrentSongFavorite = mid.isNotBlank() && mid in qqLikedMids
            return@LaunchedEffect
        }
        isCurrentSongFavorite = collectionDao.isSongCollected(key) ||
            (isLocalFile && collectionDao.isSongCollected("$key|0"))
    }

    var launchUpdateInfo by remember { mutableStateOf<UpdateInfo?>(null) }

    // 初始化 API 认证信息和设备注册
    LaunchedEffect(Unit) {
        // 加载自定义服务器地址
        // 历史迁移：曾把指向旧默认服务器的自定义 server_url 清掉，让用户回落 DEFAULT_BASE_URL。
        // 旧服务器地址已不在开源代码中，迁移列表留空保持逻辑兼容。
        val MIGRATION_KEY = "server_url_migrated_v4"
        val OLD_DEAD_URLS = emptyList<String>()
        if (!settingsPrefs.getBoolean(MIGRATION_KEY, false)) {
            val saved = settingsRepository.serverUrl
            if (saved != null && OLD_DEAD_URLS.any { saved.trimEnd('/') == it.trimEnd('/') }) {
                settingsRepository.serverUrl = null
                android.util.Log.i("LxMusic", "已迁移旧服务器地址 $saved -> ${KuGouApi.DEFAULT_BASE_URL}")
            }
            settingsPrefs.edit().putBoolean(MIGRATION_KEY, true).apply()
        }
        val savedServerUrl = settingsRepository.serverUrl
        if (!savedServerUrl.isNullOrBlank()) {
            KuGouApi.baseUrl = savedServerUrl
        }
        // 在线服务：优先用户自定义后端，其次使用编译内置后端；都为空 = 无在线服务
        KuGouApi.bffUrl = settingsPrefs.getString("bff_url", null)
            ?: BuildConfig.LX_BFF_URL.trim()
        if (KuGouApi.bffUrl.isNotBlank()) {
            android.util.Log.d(
                "LxMusic",
                "在线服务已启用（${if (settingsPrefs.getString("bff_url", null).isNullOrBlank()) "内置" else "自定义"}）"
            )
        }
        // 网易云 API：自定义地址优先，否则自动跟随酷狗（同一主机 + 3001 端口）
        val savedNeteaseUrl = settingsPrefs.getString("netease_server_url", null) ?: ""
        NeteaseApi.setCustomServerUrl(savedNeteaseUrl.ifBlank { null })
        NeteaseApi.baseUrl = NeteaseApi.effectiveBaseUrl()
        android.util.Log.d("LxMusic", "网易云 API 地址: ${NeteaseApi.baseUrl}")
        // 恢复搜索音源（手动改过的保留）；没有记录或值无效时跟随当前账号平台
        val savedSearchSource = settingsPrefs.getString("music_source", null)?.takeIf { it.isNotBlank() }
        searchSource = when {
            isGuest -> savedSearchSource ?: "local"
            savedSearchSource != null && savedSearchSource in setOf("kugou", "netease", "tx", "kw") ->
                savedSearchSource
            else -> activePlatformToSearchSource(mineAccountPlatform)
        }
        // VIP userid 由 ownerToken/ownerUserid 统一处理，不再单独加载
        KuGouApi.vipUserid = ""

        val savedToken = authPrefs.getString("token", "") ?: ""
        val savedUserid = authPrefs.getLong("userid", 0)
        if (savedToken.isNotBlank()) {
            KuGouApi.token = savedToken
            KuGouApi.userid = savedUserid.toString()
        }
        // 加载音质设置
        KuGouApi.audioQuality = settingsRepository.audioQuality

        // 清除旧的 owner_token 系统（已改用手动设置）
        if (!authPrefs.getString("owner_token", "").isNullOrBlank()) {
            authPrefs.edit().remove("owner_token").remove("owner_userid").apply()
        }
        // 加载 VIP 配置（新版：优先使用 VipConfigManager）
        VipConfigManager.applySavedVipToApi(context)
        val vipStatus = VipConfigManager.getStatus(context)
        android.util.Log.d("LxMusic", "VIP 状态: activated=${vipStatus.isActivated}, bound=${vipStatus.isDeviceBound}, canUse=${vipStatus.canUseVip}")

        // 如果已激活且需要自动刷新，在后台刷新 token
        if (VipConfigManager.shouldAutoRefresh(context)) {
            scope.launch(Dispatchers.IO) {
                try {
                    val result = VipConfigManager.refreshToken(context)
                    android.util.Log.d("LxMusic", "自动刷新 VIP token: ${result.getOrElse { it.message ?: "失败" }}")
                } catch (e: Exception) {
                    android.util.Log.e("LxMusic", "自动刷新 VIP token 失败", e)
                }
            }
        }
        // 服务端会话 Cookie 持久化：登录/设备注册时服务器下发的 t1、vip_token 等凭证
        // 存进 prefs，重启后恢复——概念版 /login/token 刷新登录需要登录时的 t1，
        // 只放内存 cookieStore 会随进程重启丢失，导致刷新永远失败（实测 error_code=20018）
        val cookieGson = com.google.gson.Gson()
        var lastCookieJson: String? = null
        KuGouApi.onServerCookiesChanged = { cookies ->
            runCatching {
                val json = cookieGson.toJson(cookies)
                if (json != lastCookieJson) {
                    lastCookieJson = json
                    settingsPrefs.edit().putString("kugou_server_cookies", json).apply()
                }
            }
        }
        // 获取或注册 dfid
        KuGouApi.clearServerCookies()
        // 恢复上次持久化的服务端 Cookie（核心是登录下发的 t1）
        runCatching {
            val saved = settingsPrefs.getString("kugou_server_cookies", null)
            if (!saved.isNullOrBlank()) {
                val type = object : com.google.gson.reflect.TypeToken<Map<String, String>>() {}.type
                KuGouApi.restoreServerCookies(cookieGson.fromJson(saved, type))
            }
        }
        try {
            val resp = KuGouApi.service.registerDev()
            val newDfid = resp.data?.dfid
            // 服务器 /register/dev 偶发返回空或 "undefined"（其调酷狗失败时的容错缺陷）：
            // 无效时回退到本地保存的 dfid，避免 Cookie/请求缺失设备标识
            if (!newDfid.isNullOrBlank() && newDfid != "undefined") {
                KuGouApi.dfid = newDfid
                settingsRepository.dfid = newDfid
            } else {
                val savedDfid = settingsRepository.dfid
                if (!savedDfid.isNullOrBlank()) KuGouApi.dfid = savedDfid
            }
        } catch (_: Exception) {
            val savedDfid = settingsRepository.dfid
            if (!savedDfid.isNullOrBlank()) KuGouApi.dfid = savedDfid
        }
        // 登录 token 保活：距上次续期超过 7 天则（后台）调酷狗 /login/token 延长过期时间，
        // 避免用户 token 过期后必须重新验证码登录（酷狗 token 约 1 个月过期）。
        // 必须放在 registerDev 之后：概念版(lite)刷新要用 dfid + 服务器下发的设备指纹
        // cookie（KUGOU_API_GUID/DEV/MAC），提前发会因缺设备参数被拒（实测 502/20018）
        if (LoginTokenKeeper.shouldRefresh(context)) {
            scope.launch(Dispatchers.IO) {
                try {
                    val result = LoginTokenKeeper.refresh(context)
                    android.util.Log.d("LxMusic", "登录 token 保活: ${result.getOrElse { it.message ?: "失败" }}")
                } catch (e: Exception) {
                    android.util.Log.e("LxMusic", "登录 token 保活失败", e)
                }
            }
        }
        // 网易云登录态校验（30 分钟节流；cookie 已被官方端注销时清掉本地态并刷新账号卡）
        scope.launch(Dispatchers.IO) {
            val before = NeteaseAuth.isLoggedIn(context)
            NeteaseAuth.verifyOnStartup(context)
            if (before && !NeteaseAuth.isLoggedIn(context)) {
                withContext(Dispatchers.Main) { neteaseVersion++ }
            }
        }
        playerViewModel.onApiReady()
        android.util.Log.d("LxMusic", "API就绪: dfid=${KuGouApi.dfid}, owner=${KuGouApi.ownerUserid}")

        // 启动时自动检查 GitHub 更新（默认开启）
        if (settingsRepository.autoCheckUpdateDialog) {
            scope.launch(Dispatchers.IO) {
                try {
                    val info = UpdateChecker.checkForUpdate()
                    if (info != null && !UpdateChecker.isVersionIgnored(context, info.versionName)) {
                        withContext(Dispatchers.Main) {
                            launchUpdateInfo = info
                        }
                    }
                } catch (e: Exception) {
                    android.util.Log.w("LxMusic", "启动自动检查更新失败: ${e.message}")
                }
            }
        }
    }

    // 本地音乐排序/定位回调
    // 排行榜 / 歌单详情页的"定位播放"回调（替代全局单例，避免数据竞争）
    var rankLocateAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // 榜单详情头部滚出后，顶栏接管标题 + 播放全部
    var rankHeaderCollapsed by remember { mutableStateOf(false) }
    var rankPlayAllAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // 各类歌单详情（首页推荐 / 平台歌单 / 本地收藏 / 搜索歌单）共用
    var playlistHeaderCollapsed by remember { mutableStateOf(false) }
    var playlistPlayAllAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var playlistBatchAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    // 通用「更多」菜单（目前提供系统分享；各平台歌单后续可在此扩展收藏等）
    var collectionShareTitle by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(showRankDetail?.rankid) {
        rankHeaderCollapsed = false
        if (showRankDetail == null) rankPlayAllAction = null
    }
    var playlistLocateAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var playlistMenuAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    // 手机返回键：统一的返回处理，替代原先散落的多个 BackHandler
    // 未激活时搜索是顶层 tab：不拦截系统返回，直接退出应用
    val backEnabled = showLoginPage || showNeteaseLoginPage || showQqLoginPage || showRankDetail != null || showPublicPlaylist != null ||
        showPublicAlbum != null || showPlayerPage ||
        // morph 已挂载但 showPlayerPage 还没落定（动画态/状态恢复）时也要接管返回键，
        // 否则播放器可见却没人处理返回，会直接退出到桌面
        playerMorph.mounted ||
        showSoundSettingsPage || showEqualizerPage ||
        selectedTab == 3 || selectedTab in 4..7 || selectedTab in 8..10 ||
        (selectedTab == 11 && !isGuest) ||
        selectedTab == 12 || selectedTab == 13 || selectedTab == 14 ||
        selectedTab == 15 || selectedTab == 16 || selectedTab == 17 || selectedTab == 18 ||
        selectedTab == 19 || selectedTab == 20 || selectedTab == 21
    // 展开/收起只切状态：动画由 morph 自己跑（spring / 250ms）
    suspend fun expandPlayer(@Suppress("UNUSED_PARAMETER") fromY: Float? = null) {
        playerMorph.keepOpen = true
        showPlayerPage = true
    }

    suspend fun collapsePlayer() {
        playerMorph.keepOpen = false
        showPlayerPage = false
    }

    androidx.activity.compose.BackHandler(enabled = backEnabled) {
        when {
            showLoginPage -> showLoginPage = false
            showNeteaseLoginPage -> showNeteaseLoginPage = false
            showQqLoginPage -> showQqLoginPage = false
            // 播放器菜单弹出的独立页面在最上层：先关页面，再处理播放器
            showEqualizerPage -> showEqualizerPage = false
            showSoundSettingsPage -> showSoundSettingsPage = false
            // 播放器在最上层：先处理播放器，避免一次返回先把下层榜单/歌单关掉
            showPlayerPage || playerMorph.mounted -> {
                // 返回键两级：非封面页（歌词/漫游）先回封面页，封面页再收起（带滑出动画）
                if (playerPagerState.currentPage != playerCoverPageIndex) {
                    scope.launch { playerPagerState.animateScrollToPage(playerCoverPageIndex) }
                } else {
                    scope.launch { collapsePlayer() }
                }
            }
            showPublicAlbum != null -> showPublicAlbum = null
            showPublicPlaylist != null -> showPublicPlaylist = null
            showRankDetail != null -> {
                rankLocateAction = null
                showRankDetail = null
            }
            selectedTab == 3 -> selectedTab = 2
            selectedTab in 4..7 -> selectedTab = 0
            selectedTab == 13 -> selectedTab = 0
            selectedTab == 18 -> selectedTab = 0
            selectedTab == 19 -> selectedTab = 0
            selectedTab in 8..10 -> selectedTab = 2
            selectedTab == 11 -> {
                selectedTab = previousTab
                searchQuery = ""
                searchSelectedType = "song"
            }
            selectedTab == 12 -> selectedTab = 2
            selectedTab == 14 -> selectedTab = 2
            selectedTab == 15 -> selectedTab = 2
            selectedTab == 16 -> selectedTab = 11
            selectedTab == 17 -> selectedTab = previousTab
            selectedTab == 20 -> selectedTab = 2
            selectedTab == 21 -> {
                tabPublicPlaylistMenuAction = null
                selectedTab = 2
            }
        }
    }

    // 下一首
    fun playNext() = playerViewModel.playNext()

    // 上一首
    fun playPrevious() = playerViewModel.playPrevious()

    // 实测底栏高度（px），用于迷你播放条贴住底栏（对齐 NeriPlayer 的 bottomBarLayoutInsets）
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val navBarInsetPx = WindowInsets.navigationBars.getBottom(density)

    // 迷你播放条底部间距：原生主题下用实测底栏高度（含导航栏 inset 的差值），
    // 保证与底栏严丝合缝；悬浮主题保持胶囊悬浮间距
    val showNavBar = selectedTab in topLevelTabs && showRankDetail == null &&
        showPublicPlaylist == null && showPublicAlbum == null && !showLoginPage && !showNeteaseLoginPage && !showQqLoginPage
    val miniPlayerBottomPadding by animateDpAsState(
        targetValue = when {
            !showNavBar -> 0.dp
            floatingBottomBar -> 66.dp
            else -> with(density) {
                // 底栏实测总高度减去底部系统导航条 inset，
                // 得到与 MiniPlayerBar 内部 navigationBarsPadding 叠加后正好贴住底栏的偏移
                (bottomBarHeightPx - navBarInsetPx).coerceAtLeast(0).toDp()
            }
        },
        animationSpec = tween(durationMillis = 300),
        label = "miniPlayerBottom"
    )

    // 播放歌曲的回调
    fun playSong(songs: List<SongInfo>, index: Int) = playerViewModel.play(songs, index)

    // 播放在线歌曲 - 设置完整播放列表
    fun playOnlineSong(songs: List<SongInfo>, index: Int) = playerViewModel.playOnline(songs, index)

    // 唱片架试听：浏览时临时压住主播放器，关闭架子后恢复，不改变队列。
    // 入口分布在歌单/榜单/本地等多个页面，这里注册一次全局桥，页面不必逐层传回调。
    // pauseMain 返回「是否真的暂停了」：没在播就返回 false，关闭架子不会去"恢复"一首本来没放的歌。
    ShelfPlaybackBridge.pauseMain = {
        if (playerViewModel.uiState.value.isPlaying) {
            playerViewModel.playPause()
            true
        } else false
    }
    ShelfPlaybackBridge.resumeMain = {
        playerViewModel.resumePlayback()
    }
    // 试听确认后从试听到的位置继续，而不是从头播
    ShelfPlaybackBridge.playSongAt = { songs, index, startPositionMs ->
        playerViewModel.playOnline(songs, index, startPositionMs)
    }

    // 添加到下一首播放
    fun addToQueueNext(song: SongInfo) = playerViewModel.addToQueueNext(song)

    // ===== 外壳模型（M1）：把"两套皮肤"的四个开关收成一份数据 =====
    // 页面/组件一律读 LocalLxChrome.current，不要再自己拼 theme_mode + floatingBottomBar。
    val lxChrome = com.example.lxmusic.ui.theme.resolveLxChrome(
        themeMode = settingsRepository.themeMode,
        floatingBottomBar = floatingBottomBar,
        liquidGlassEnabled = liquidGlass,
        blurNavBar = blurNavBar,
        hasWallpaper = backgroundImageUri != null,
        barOpacity = if (floatingBottomBar) floatingBarOpacity else navBarOpacity,
        barHeightScale = bottomBarHeightScale,
    )

    // 共享封面飞行的状态挂到整棵树上（迷你条 = 源，播放页封面 = 目标）
    CompositionLocalProvider(
        LocalSharedCoverFlight provides coverFlight,
        com.example.lxmusic.ui.theme.LocalLxChrome provides lxChrome,
    ) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            // 主框架底色跟随主题（种子色 / 莫奈取色），背景图存在时由上层图片覆盖
            .background(MaterialTheme.colorScheme.background)
    ) {
        // 背景图片（铺满整个屏幕，包括标题栏区域，始终显示）。
        // 现代主题 + 壁纸时，这一层同时作为顶栏磨砂的采样源：
        // 必须自带不透明基座，否则顶栏渐隐段会透出下层同一张壁纸，出现"重影"。
        // 顶栏磨砂：皮肤套餐决定"要不要做"，背景决定"有没有东西可采"
        val captureTopBarHaze = com.example.lxmusic.ui.theme.lxChromeTokens().topBarHaze &&
            lxChrome.backdrop == com.example.lxmusic.ui.theme.LxBackdrop.Wallpaper
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
        val overlayActive = showRankDetail != null || showPublicPlaylist != null ||
            showPublicAlbum != null || showLoginPage || showNeteaseLoginPage || showQqLoginPage
        // 覆盖层打开时，底层顶栏跟着淡出（即使当前 tab 的顶栏会被覆盖页顶栏取代，也先淡出而不是瞬间消失），
        // 避免“外层页面/顶栏闪一下”再进入覆盖层。
        val overlayTopBarAlpha by animateFloatAsState(
            targetValue = if (overlayActive) 0f else 1f,
            animationSpec = tween(if (overlayActive) 160 else 220),
            label = "overlayTopBarAlpha"
        )
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                AnimatedContent(
                    targetState = selectedTab,
                    modifier = Modifier.graphicsLayer { alpha = overlayTopBarAlpha },
                    transitionSpec = {
                        // 顶层 tab（首页/发现/我的）统一用同向横移 + 交叉淡化，
                        // 并且三段顶栏高度一致（现代 = 状态栏 + 54dp，原生 = 状态栏 + 64dp），
                        // 切换时不会出现高度压缩/内容跳动。
                        val topLevelOrder = if (isGuest) listOf(11, 1, 2) else listOf(0, 1, 2)
                        val fromPos = topLevelOrder.indexOf(initialState)
                        val toPos = topLevelOrder.indexOf(targetState)
                        val isTopLevelSwitch = fromPos >= 0 && toPos >= 0 && fromPos != toPos
                        val isSearch = targetState == 11 || initialState == 11
                        when {
                            isTopLevelSwitch -> {
                                val dir = if (toPos > fromPos) 1 else -1
                                (
                                    fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { dir * it / 14 }
                                    ) togetherWith (
                                    fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                                        slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -dir * it / 18 }
                                    )
                            }
                            isSearch -> {
                                (fadeIn(tween(260)) + slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { if (targetState == 11) it / 6 else -it / 6 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutHorizontally(tween(180, easing = FastOutSlowInEasing)) { if (targetState == 11) -it / 6 else it / 6 })
                            }
                            else -> fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                        }
                    },
                    label = "topBarTransition"
                ) { currentTab ->
                    if (showLoginPage || showNeteaseLoginPage || showQqLoginPage) {
                        // 登录页面不显示标题栏
                    } else if (currentTab == 1) {
                        // 发现页 / 榜单详情 / 公开歌单详情 / 专辑详情：页面自带顶栏，不再显示额外标题栏。
                        // "发现"顶层 tab 补一个等高的透明占位：三个顶层页面的顶栏槽位高度恒定，
                        // 切换时 AnimatedContent 不会压缩/拉伸顶栏区域。
                        // 只要当前是发现页就始终保留等高透明占位（覆盖层打开时也保留）：
                        // 占位本身不可见，但能避免 overlay 打开瞬间 Scaffold innerPadding 从
                        // 顶栏高度骤降到 0，导致底层发现页/内容区重新布局闪一下。
                        if (currentTab == 1) {
                            val statusTop = androidx.compose.foundation.layout.WindowInsets.statusBars
                                .asPaddingValues()
                                .calculateTopPadding()
                            // 胶囊顶栏在两个主题下都是 54dp，占位高度统一
                            val contentHeight = 54.dp
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(statusTop + contentHeight)
                            )
                        }
                    } else if (currentTab == 3) {
                        // 本地音乐页顶栏（汉堡菜单 + 搜索），与页面面板联动；面板展开时随内容右移
                        Box(modifier = Modifier.fillMaxWidth().clipToBounds()) {
                            LocalMusicTopBar(
                                onMenuClick = { localShowSidePanel = !localShowSidePanel },
                                onSearchClick = {
                                    previousTab = selectedTab
                                    searchQuery = ""
                                    searchSelectedType = "song"
                                    selectedTab = 11
                                },
                                onLocateClick = { locatePlayingSong++ },
                                isMenuOpen = localShowSidePanel,
                                modifier = Modifier.offset { IntOffset(localPanelOffset.value.roundToInt(), 0) }
                            )
                        }
                    } else if (currentTab == 4 || currentTab == 5 || currentTab == 6 || currentTab == 7 ||
                        currentTab == 13 || currentTab == 18 || currentTab == 19) {
                        val songListTitle = when (currentTab) {
                            4 -> stringResource(R.string.title_daily_recommend)
                            5 -> stringResource(R.string.title_vip_recommend)
                            6 -> stringResource(R.string.title_history_recommend)
                            7 -> stringResource(R.string.title_style_recommend)
                            13 -> "百万收藏"
                            18 -> "热歌推荐"
                            else -> "定制专区"
                        }
                        CollectionTopBar(
                            label = "歌单",
                            title = songListTitle,
                            collapsed = playlistHeaderCollapsed,
                            onBack = { selectedTab = 0 },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                        ) {
                            CollectionCircleButton(
                                icon = LxIcons.MyLocation,
                                contentDescription = stringResource(R.string.action_locate),
                                onClick = { playlistLocateAction?.invoke() },
                                enabled = playlistLocateAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                            Spacer(Modifier.width(8.dp))
                            CollectionCircleButton(
                                icon = LxIcons.MoreVert,
                                contentDescription = "更多",
                                onClick = { collectionShareTitle = songListTitle },
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                        }
                    } else if (currentTab in 8..10) {
                        val playlistName = when (currentTab) {
                            8 -> stringResource(R.string.title_default_favorites)
                            9 -> stringResource(R.string.title_liked)
                            else -> selectedPlaylist?.listname ?: stringResource(R.string.title_playlist_detail)
                        }
                        CollectionTopBar(
                            label = "歌单",
                            title = playlistName,
                            collapsed = playlistHeaderCollapsed,
                            onBack = { selectedTab = 2 },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                        ) {
                            CollectionCircleButton(
                                icon = LxIcons.MyLocation,
                                contentDescription = stringResource(R.string.action_locate),
                                onClick = { playlistLocateAction?.invoke() },
                                enabled = playlistLocateAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                            Spacer(Modifier.width(8.dp))
                            CollectionCircleButton(
                                icon = LxIcons.MoreVert,
                                contentDescription = "更多",
                                onClick = { collectionShareTitle = playlistName },
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                        }
                    } else if (currentTab == 14) {
                        val collectionTitle =
                            if (selectedCollectionType == "favorites") stringResource(R.string.title_my_favorites)
                            else if (selectedCollectionType == "liked") "我喜欢的"
                            else stringResource(R.string.title_playlist_detail)
                        CollectionTopBar(
                            label = "歌单",
                            title = collectionTitle,
                            collapsed = playlistHeaderCollapsed,
                            onBack = { selectedTab = 2 },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                        ) {
                            CollectionCircleButton(
                                icon = LxIcons.MyLocation,
                                contentDescription = stringResource(R.string.action_locate),
                                onClick = { playlistLocateAction?.invoke() },
                                enabled = playlistLocateAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                            Spacer(Modifier.width(8.dp))
                            CollectionCircleButton(
                                icon = LxIcons.Checklist,
                                contentDescription = "批量管理",
                                onClick = { playlistBatchAction?.invoke() },
                                enabled = playlistBatchAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                            Spacer(Modifier.width(8.dp))
                            CollectionCircleButton(
                                icon = LxIcons.MoreVert,
                                contentDescription = "更多",
                                onClick = {
                                    if (selectedCollectionType == "playlist" && playlistMenuAction != null) {
                                        playlistMenuAction?.invoke()
                                    } else {
                                        collectionShareTitle = collectionTitle
                                    }
                                },
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                        }
                    } else if (currentTab == 11) {
                        SearchTopBar(
                            onBack = {
                                selectedTab = previousTab
                                searchQuery = ""
                                searchSelectedType = "song"
                            },
                            onSearch = { query -> searchQuery = query },
                            externalQuery = searchQuery,
                            searchSource = searchSource,
                            onSourceChange = { source ->
                                searchSource = source
                                settingsPrefs.edit().putString("music_source", source).apply()
                            },
                            sources = guestSearchSources,
                            // 未激活时搜索是顶层 tab：无返回箭头、不自动弹键盘、不请求在线搜索建议
                            showBack = !isGuest,
                            autoFocus = !isGuest,
                            suggestionsEnabled = !isGuest
                        )
                    } else if (currentTab == 12) {
                        TopAppBar(
                            title = {
                                if (settingsSubPage == null) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.title_settings),
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontWeight = FontWeight.Bold
                                            )
                                        )
                                        val isDark = when (themeDarkMode) {
                                            "light" -> false
                                            "dark" -> true
                                            else -> isSystemInDarkTheme()
                                        }
                                        ThemeModeToggleButton(
                                            isDark = isDark,
                                            isAuto = themeDarkMode == "auto",
                                            enabled = !isThemeRevealing,
                                            onClick = { origin, startRadius ->
                                                if (isThemeRevealing) return@ThemeModeToggleButton
                                                isThemeRevealing = true
                                                val activity = context as? android.app.Activity
                                                val nextMode = when (themeDarkMode) {
                                                    "auto" -> if (isDark) "light" else "dark"
                                                    "light" -> "dark"
                                                    "dark" -> "auto"
                                                    else -> "auto"
                                                }

                                                scope.launch {
                                                    val snapshot = activity?.let { captureActivitySnapshot(it) }
                                                    themeRevealSnapshot = snapshot
                                                    themeRevealOrigin = origin
                                                    themeRevealStartRadius = startRadius
                                                    themeRevealFallbackColor = currentBgColor
                                                    onThemeDarkModeChange(nextMode)
                                                }
                                            }
                                        )
                                    }
                                } else {
                                    Text(
                                        text = when (settingsSubPage) {
                                            "appearance", "display", "customize" -> "外观与个性化"
                                            "player_stage", "player", "motion" -> "播放界面与动效"
                                            "playback", "common" -> "声音与播放"
                                            "usb" -> "USB 独占模式"
                                            "general" -> "通用与交互"
                                            "storage" -> "存储与缓存"
                                            "proxy" -> "激活与在线服务"
                                            "plugins" -> "音乐源插件"
                                            "about" -> "关于应用"
                                            "accounts" -> "平台账号管理"
                                            "account_kugou" -> "酷狗音乐"
                                            "account_netease" -> "网易云音乐"
                                            "account_qq" -> "QQ 音乐"
                                            "home_order" -> "首页推荐排序"
                                            else -> stringResource(R.string.title_settings)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            navigationIcon = {
                                if (settingsSubPage != null) {
                                    LxIconButton(onClick = {
                                        settingsSubPage =
                                            if (settingsSubPage?.startsWith("account_") == true) "accounts" else null
                                    }) {
                                        Icon(LxIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                                    }
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    } else if (currentTab == 15) {
                        TopAppBar(
                            title = { Text(stringResource(R.string.title_manage_playlists)) },
                            navigationIcon = {
                                LxIconButton(onClick = { selectedTab = 2 }) {
                                    Icon(LxIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    } else if (currentTab == 16) {
                        CollectionTopBar(
                            label = "歌单",
                            title = searchPlaylistName.ifBlank { stringResource(R.string.title_playlist_detail) },
                            collapsed = playlistHeaderCollapsed,
                            onBack = { selectedTab = 11 },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                        ) {
                            CollectionCircleButton(
                                icon = LxIcons.MyLocation,
                                contentDescription = stringResource(R.string.action_locate),
                                onClick = { playlistLocateAction?.invoke() },
                                enabled = playlistLocateAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                            Spacer(Modifier.width(8.dp))
                            CollectionCircleButton(
                                icon = LxIcons.MoreVert,
                                contentDescription = "更多",
                                onClick = { collectionShareTitle = searchPlaylistName.ifBlank { "歌单详情" } },
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                        }
                    } else if (currentTab == 21) {
                        // 「我的」页网易云/QQ 歌单详情：与酷狗歌单详情（8..10）同一套顶栏结构，
                        // 顶栏固定在 Scaffold、随页面切换只做淡入淡出，不再跟着内容一起滑动。
                        val playlistTitle = tabPublicPlaylistTitle.ifBlank {
                            selectedPublicPlaylist?.name ?: stringResource(R.string.title_playlist_detail)
                        }
                        CollectionTopBar(
                            label = "歌单",
                            title = playlistTitle,
                            collapsed = playlistHeaderCollapsed,
                            onBack = {
                                tabPublicPlaylistMenuAction = null
                                selectedTab = 2
                            },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                        ) {
                            CollectionCircleButton(
                                icon = LxIcons.MyLocation,
                                contentDescription = stringResource(R.string.action_locate),
                                onClick = { playlistLocateAction?.invoke() },
                                enabled = playlistLocateAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                            Spacer(Modifier.width(8.dp))
                            CollectionCircleButton(
                                icon = LxIcons.MoreVert,
                                contentDescription = "更多",
                                onClick = { tabPublicPlaylistMenuAction?.invoke() },
                                enabled = tabPublicPlaylistMenuAction != null,
                                backdrop = glassBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            )
                        }
                    } else if (currentTab == 17) {
                        // 管理歌单页顶栏（与歌单详情页一致：标题 + 返回）
                        TopAppBar(
                            title = { Text("管理歌单") },
                            navigationIcon = {
                                LxIconButton(onClick = { selectedTab = previousTab }) {
                                    Icon(LxIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    } else if (currentTab == 20) {
                        // 听歌排行页顶栏（二级页：透明底 + 返回）
                        TopAppBar(
                            title = { Text("听歌排行") },
                            navigationIcon = {
                                LxIconButton(onClick = { selectedTab = 2 }) {
                                    Icon(LxIcons.ArrowBack, contentDescription = stringResource(R.string.action_back))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                        )
                    } else if (currentTab == 0) {
                        // 首页悬浮顶栏（灵动双胶囊）：现代 / 原生两个主题都用，
                        // 不再只在现代化主题下生效
                        var homePlayMode by remember { mutableIntStateOf(settingsRepository.homePlayMode) }
                        val isThisPlaying = isPlaying && currentSong != null
                        val hasSongs = homeAllSongs.isNotEmpty()
                        val homeScrollProgress by remember {
                            derivedStateOf<Float> {
                                if (homeListState.firstVisibleItemIndex > 0) 1f
                                else (homeListState.firstVisibleItemScrollOffset / 180f).coerceIn(0f, 1f)
                            }
                        }
                        val animatedHomeScrollProgress by animateFloatAsState(
                            targetValue = homeScrollProgress,
                            animationSpec = tween(180),
                            label = "home_scroll_progress"
                        )
                        ModernHomeTopBar(
                            homePlayMode = homePlayMode,
                            onModeChange = { mode ->
                                homePlayMode = mode
                                settingsRepository.homePlayMode = mode
                                if (hasSongs) {
                                    if (mode == 0) playOnlineSong(homeAllSongs, 0)
                                    else playOnlineSong(homeAllSongs.shuffled(), 0)
                                }
                            },
                            isThisPlaying = isThisPlaying,
                            hasSongs = hasSongs,
                            onPlayAll = {
                                if (hasSongs) {
                                    if (homePlayMode == 0) {
                                        playOnlineSong(homeAllSongs, 0)
                                    } else {
                                        playOnlineSong(homeAllSongs.shuffled(), 0)
                                    }
                                }
                            },
                            onSearch = {
                                previousTab = selectedTab
                                searchQuery = ""
                                searchSelectedType = "song"
                                selectedTab = 11
                            },
                            // 网易云首页不显示左上角「顺序/心动/一键播放」
                            showPlayCapsule = mineAccountPlatform != ACCOUNT_PLATFORM_NETEASE,
                            // 首页左上角标注平台名（原生主题同一逻辑在下方 TopAppBar 分支）
                            platformLabel = when (mineAccountPlatform) {
                                ACCOUNT_PLATFORM_NETEASE -> "网易云"
                                ACCOUNT_PLATFORM_QQ -> "QQ音乐"
                                else -> null
                            },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                            hazeState = homeTopHazeState,
                            scrollProgress = animatedHomeScrollProgress
                        )
                    } else if (currentTab == 2) {
                        // 「我的」页悬浮顶栏（左侧固定标题 + 右侧圆形设置键）：两个主题通用
                        // 现代主题「我的」页：左侧固定「我的」标题 + 右侧圆形设置按键
                        ModernMineTopBar(
                            onSettings = { selectedTab = 12 },
                            backdrop = glassBackdrop,
                            liquidGlass = liquidGlass,
                            hasCustomWallpaper = backgroundImageUri != null,
                            hazeState = homeTopHazeState
                        )
                    } else {
                        TopAppBar(
                            title = {
                                // 网易云首页不显示「顺序/心动/一键播放」胶囊（与现代化主题一致）
                                if (currentTab == 0 && mineAccountPlatform != ACCOUNT_PLATFORM_NETEASE) {
                                    var homePlayMode by remember { mutableIntStateOf(settingsRepository.homePlayMode) }
                                    var showModeSheet by remember { mutableStateOf(false) }
                                    val modeLabel = when (homePlayMode) { 1 -> "随机"; 2 -> "心动"; else -> "顺序" }
                                    val isThisPlaying = isPlaying && currentSong != null
                                    // 胶囊常驻：首帧即显示，不再依赖 homeAllSongs 是否就绪，
                                    // 避免冷启动时先闪一下“Lx Music”再跳成胶囊。数据未就绪时置灰不可点。
                                    val hasSongs = homeAllSongs.isNotEmpty()
                                    // 一体式液态胶囊：模式名 + 播放键 + 切换键（播放行为与原来完全一致）
                                    // 点模式名/图标都是按当前模式从头开播，图标只反映播放中/暂停状态
                                    val doPlayAll = {
                                        if (hasSongs) {
                                            if (homePlayMode == 0) {
                                                playOnlineSong(homeAllSongs, 0)
                                            } else {
                                                playOnlineSong(homeAllSongs.shuffled(), 0)
                                            }
                                        }
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.75f))
                                            .alpha(if (hasSongs) 1f else 0.45f)
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                    ) {
                                        // 左侧固定槽：律动条/音符都在 20dp 里居中，切换不改变胶囊尺寸
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.size(20.dp)
                                        ) {
                                            HomePlayEqIcon(playing = isThisPlaying)
                                        }
                                        Spacer(modifier = Modifier.width(LxSpacing.s))
                                        Text(
                                            text = modeLabel,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(LxRadius.sm)
                                                .lxClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { doPlayAll() }
                                                .padding(vertical = 6.dp)
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .lxClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { doPlayAll() }
                                        ) {
                                            Icon(
                                                if (isThisPlaying) LxIcons.Pause else LxIcons.PlayArrow,
                                                contentDescription = if (isThisPlaying) "暂停" else stringResource(R.string.action_play_all),
                                                modifier = Modifier.size(22.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .height(18.dp)
                                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f))
                                        )
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .lxClickable(
                                                    interactionSource = remember { MutableInteractionSource() },
                                                    indication = null
                                                ) { showModeSheet = true }
                                        ) {
                                            Icon(
                                                LxIcons.ExpandMore,
                                                contentDescription = "切换播放模式",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    // 3 种模式切换页：点选即保存（settingsRepository 持久化）
                                    if (showModeSheet) {
                                        ModalBottomSheet(
                                            onDismissRequest = { showModeSheet = false },
                                            containerColor = com.example.lxmusic.ui.design.LxTheme.colors.canvas,
                                            shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
                                        ) {
                                            Text(
                                                text = "一键播放模式",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                                            )
                                            val modes = listOf(
                                                Triple(LxIcons.QueueMusic, "顺序", "按当前列表顺序播放"),
                                                Triple(LxIcons.Shuffle, "随机", "打乱列表顺序播放"),
                                                Triple(LxIcons.Favorite, "心动", "随机播放，遇见心动的歌")
                                            )
                                            modes.forEachIndexed { mode, (icon, label, desc) ->
                                                val isSelected = homePlayMode == mode
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 4.dp)
                                                        .clip(LxRadius.md)
                                                        .background(
                                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                                                            else Color.Transparent
                                                        )
                                                            .clickable {
                                                                homePlayMode = mode
                                                                settingsRepository.homePlayMode = mode
                                                                showModeSheet = false
                                                                // 切完即按新模式开播（无数据时只保存模式，不开播）
                                                                if (!hasSongs) return@clickable
                                                                if (mode == 0) playOnlineSong(homeAllSongs, 0)
                                                                else playOnlineSong(homeAllSongs.shuffled(), 0)
                                                            }
                                                        .padding(LxSpacing.m)
                                                ) {
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                                                        modifier = Modifier.size(40.dp)
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier.fillMaxSize()
                                                        ) {
                                                            Icon(
                                                                icon,
                                                                contentDescription = null,
                                                                modifier = Modifier.size(22.dp),
                                                                tint = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Spacer(modifier = Modifier.width(LxSpacing.m))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = label,
                                                            style = MaterialTheme.typography.bodyLarge,
                                                            fontWeight = FontWeight.Medium,
                                                            color = if (isSelected) MaterialTheme.colorScheme.primary
                                                            else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        Text(
                                                            text = desc,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    }
                                                    if (isSelected) {
                                                        Icon(
                                                            LxIcons.Check,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(22.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(28.dp))
                                        }
                                    }
                                } else if (currentTab == 2) {
                                    // 「我的」标题固定；平台切换已移到账号卡右侧（见 MinePage）
                                    Text(
                                        text = "我的",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                } else if (currentTab == 0) {
                                    // 网易云首页（上面那支已在非网易云时返回）：左上角标注平台名
                                    Text(
                                        text = "网易云",
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
                            actions = {
                                if (currentTab == 0) {
                                    LxIconButton(
                                        onClick = { homeClickRefresh?.invoke() },
                                        enabled = !isHomeRefreshing
                                    ) {
                                        Icon(LxIcons.Refresh, contentDescription = stringResource(R.string.action_refresh))
                                    }
                                }
                                // 未激活时搜索已是最左侧顶层 tab，不再在顶栏重复放搜索入口
                                // （「我的」页只保留设置齿轮，标题固定为「我的」）
                                if (!isGuest && currentTab != 2) {
                                    LxIconButton(onClick = {
                                        previousTab = selectedTab
                                        searchQuery = ""
                                        searchSelectedType = "song"
                                        selectedTab = 11
                                    }) {
                                        Icon(LxIcons.Search, contentDescription = stringResource(R.string.title_search))
                                    }
                                }
                                if (currentTab == 2) {
                                    LxIconButton(onClick = { selectedTab = 12 }) {
                                        Icon(LxIcons.Settings, contentDescription = stringResource(R.string.title_settings))
                                    }
                                }
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.fillMaxSize().layerBackdrop(glassBackdrop)) {

            // 全局唯一壁纸层：图片 / GIF / 视频只渲染这一份。
            // 放在 layerBackdrop 捕获层内，玻璃底栏/圆钮可以直接采样到壁纸；
            // 页面切换、覆盖层进出都只动上层内容，壁纸层保持静止，不会重载/重启/变形。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(wallpaperBackdrop)
                    .then(
                        if (captureTopBarHaze) Modifier.hazeSource(homeTopHazeState, zIndex = 0f)
                        else Modifier
                    )
                    .background(MaterialTheme.colorScheme.background)
            ) {
                WallpaperBackdrop(path = backgroundImageUri, alpha = bgOpacity, blurFraction = bgBlur)
            }

            // 覆盖页右侧滑入/滑出时，底层页面同步向左轻移并淡出（与二级 tab 页切换一致），
            // 避免透明覆盖页滑出时与底层内容重叠发脏
            val underlyingAlpha by animateFloatAsState(
                targetValue = if (overlayActive) 0f else 1f,
                animationSpec = tween(280),
                label = "overlayUnderlyingAlpha"
            )
            val underlyingShift by animateFloatAsState(
                targetValue = if (overlayActive) -0.18f else 0f,
                animationSpec = tween(300, easing = FastOutSlowInEasing),
                label = "overlayUnderlyingShift"
            )

            val layoutDirection = LocalLayoutDirection.current
            // 有背景图时：顶栏不做任何底色遮罩，直接对内容层做「歌词同款」DstIn 渐隐
            // （顶部+底部），渐隐后露出壁纸，与播放器歌词边缘渐隐露背景一致，不会发白。
            val density = LocalDensity.current
            val fadeBarPx = with(density) { innerPadding.calculateTopPadding().toPx() }
            val fadeTailPx = with(density) { TopBarFadeTailHeight.toPx() }
            val fadeBottomPx = with(density) { 150.dp.toPx() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        alpha = underlyingAlpha
                        translationX = underlyingShift * size.width
                    }
                    .padding(
                        start = innerPadding.calculateStartPadding(layoutDirection),
                        end = innerPadding.calculateEndPadding(layoutDirection),
                        bottom = innerPadding.calculateBottomPadding()
                    ),
                contentAlignment = Alignment.Center
            ) {

                // 切 tab 的动画是否已经跑完：动画期间目标页只画骨架，不读缓存/不发请求。
                // 180ms 后放行首屏数据加载：比入场动画（280/300ms）早，让「发现」页少空一拍；
                // 请求往返通常 >100ms，列表更新仍会落在动画结束之后，不会顶掉入场帧
                // （内存缓存命中的内容本来就会同步先铺一层，不会闪空）。
                var tabSwitchSettled by remember { mutableStateOf(true) }
                LaunchedEffect(selectedTab) {
                    tabSwitchSettled = false
                    kotlinx.coroutines.delay(TAB_SWITCH_ANIM_MS)
                    tabSwitchSettled = true
                }

                // 始终显示标签页内容（保持 Composition 不销毁，避免搜索返回后图片闪烁）
                AnimatedContent(
                    targetState = selectedTab,
                    transitionSpec = {
                        // 顶层 tab（首页/发现/我的）用轻量横移 + 交叉淡化，方向与顶栏一致、
                        // 时长对齐，避免"内容整屏滑、顶栏只渐隐"的割裂感；其余页面保持整页滑动。
                        val topLevelOrder = if (isGuest) listOf(11, 1, 2) else listOf(0, 1, 2)
                        val fromPos = topLevelOrder.indexOf(initialState)
                        val toPos = topLevelOrder.indexOf(targetState)
                        val isTopLevelSwitch = fromPos >= 0 && toPos >= 0 && fromPos != toPos
                        if (isTopLevelSwitch) {
                            val forward = toPos > fromPos
                            if (forward) {
                                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 5 } +
                                    fadeIn(tween(240)) togetherWith
                                    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 12 } +
                                    fadeOut(tween(180))
                            } else {
                                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { -it / 5 } +
                                    fadeIn(tween(240)) togetherWith
                                    slideOutHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 12 } +
                                    fadeOut(tween(180))
                            }
                        } else {
                            val forward = if (isGuest && fromPos >= 0 && toPos >= 0) toPos > fromPos
                                else targetState > initialState
                            if (forward) {
                                slideInHorizontally(tween(300)) { it } + fadeIn(tween(300)) togetherWith
                                    slideOutHorizontally(tween(300)) { -it / 3 } + fadeOut(tween(200))
                            } else {
                                slideInHorizontally(tween(300)) { -it } + fadeIn(tween(300)) togetherWith
                                    slideOutHorizontally(tween(300)) { it / 3 } + fadeOut(tween(200))
                            }
                        }
                    },
                    label = "tabTransition"
                ) { tab ->
                    // 横屏：页面内容限宽居中（列表行不被拉宽变形）；顶栏/底栏/播放条仍在 Scaffold 层保持全宽
                    val isThisModernHome = tab == 0
                    // 「我的」页：顶栏只是悬浮胶囊（内容从下方穿过，与首页同一套观感），
                    // 不再把内容整体压到顶栏下面。胶囊顶栏两个主题通用。
                    val isModernMine = tab == 2
                    // 发现页列表自带顶栏，Scaffold 顶栏槽位只是等高占位 → 内容仍从屏幕顶部开始；
                    // 榜单详情打开时顶栏是 Scaffold 里的真实 TopAppBar，仍需按 innerPadding 让位。
                    val isDiscoverList = tab == 1 &&
                        showPublicPlaylist == null && showPublicAlbum == null
                    // 覆盖层打开时 Scaffold 顶栏会被隐藏，innerPadding 顶部会立刻变成 0；
                    // 底层页面（尤其搜索页）如果跟着改 padding 就会在淡出时整体往上跳一下。
                    // 这里在覆盖层期间冻结顶栏高度，等覆盖层关闭后再恢复正常计算。
                    val rawTopPadding = innerPadding.calculateTopPadding()
                    var frozenTopPadding by remember { mutableStateOf(rawTopPadding) }
                    if (!overlayActive) frozenTopPadding = rawTopPadding
                    val effectiveTopPadding = if (overlayActive) frozenTopPadding else rawTopPadding
                    val tabTopPadding = if (isThisModernHome || isModernMine || isDiscoverList) 0.dp
                        else effectiveTopPadding
                    // 悬浮顶栏时首屏内容的下移量（滚动后内容从顶栏下方穿过）——胶囊顶栏两主题通用
                    val floatingTopContentPadding = effectiveTopPadding
                    // 内容层顶部（首页/我的）与底部（显示底栏时）做歌词同款渐隐。
                    // **不再区分有没有壁纸**：无壁纸时渐隐到背景色，有壁纸时露出壁纸，
                    // 保证两种状态下顶栏/底栏的渐变观感一致。
                    val wallpaperMask = run {
                        val topFade = if (tab == 0 || tab == 2) fadeBarPx else 0f
                        val bottomFade = if (showNavBar && !showPlayerPage) fadeBottomPx else 0f
                        if (topFade > 0f || bottomFade > 0f) {
                            Modifier.lyricEdgeFadeMask(
                                topBarPx = topFade,
                                topTailPx = if (topFade > 0f) fadeTailPx else 0f,
                                bottomFadePx = bottomFade
                            )
                        } else Modifier
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .widthIn(max = if (isLandscape) 640.dp else Dp.Infinity)
                            .align(Alignment.TopCenter)
                            .then(wallpaperMask)
                            .padding(top = tabTopPadding)
                    ) {
                    when (tab) {
                        0 -> {
                            // 保存滚动位置
                            LaunchedEffect(homeListState.firstVisibleItemIndex, homeListState.firstVisibleItemScrollOffset) {
                                homeScrollIndex = homeListState.firstVisibleItemIndex
                                homeScrollOffset = homeListState.firstVisibleItemScrollOffset
                            }
                            LaunchedEffect(homeRecommendListState.firstVisibleItemIndex, homeRecommendListState.firstVisibleItemScrollOffset) {
                                homeRecommendIndex = homeRecommendListState.firstVisibleItemIndex
                                homeRecommendOffset = homeRecommendListState.firstVisibleItemScrollOffset
                            }
                            // 首页跟随「我的」页的平台切换：酷狗 = 现有首页，网易云 = 全新首页
                            if (mineAccountPlatform == ACCOUNT_PLATFORM_NETEASE) {
                                NeteaseHomePage(
                                    topContentPadding = innerPadding.calculateTopPadding(),
                                    onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                    onTogglePlayPause = { playerViewModel.playPause() },
                                    onOpenSongs = { songs ->
                                        neteaseDailyForList = songs
                                        selectedTab = 4
                                    },
                                    roamingController = roamingController,
                                    currentPlayingPath = currentSong?.filePath,
                                    isPlaying = isPlaying,
                                    loginVersion = neteaseVersion,
                                    hazeState = if (captureTopBarHaze) homeTopHazeState else null,
                                    onLoginClick = { showNeteaseLoginPage = true },
                                    onAddToQueueNext = { song -> addToQueueNext(song) }
                                )
                            } else if (mineAccountPlatform == ACCOUNT_PLATFORM_QQ) {
                                QqHomePage(
                                    topContentPadding = innerPadding.calculateTopPadding(),
                                    onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                    onTogglePlayPause = { playerViewModel.playPause() },
                                    onOpenSongs = { songs ->
                                        neteaseDailyForList = songs
                                        selectedTab = 4
                                    },
                                    roamingController = qqRoamingController,
                                    currentPlayingPath = currentSong?.filePath,
                                    isPlaying = isPlaying,
                                    qqVersion = qqVersion,
                                    hazeState = if (captureTopBarHaze) homeTopHazeState else null,
                                    onLoginClick = { showQqLoginPage = true },
                                    onAddToQueueNext = { song -> addToQueueNext(song) },
                                    listState = qqHomeListState
                                )
                            } else {
                                HomePage(
                                topContentPadding = innerPadding.calculateTopPadding(),
                                onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                onAddToQueueNext = { song -> addToQueueNext(song) },
                                onRankClick = { showRankDetail = it },
                                onDailyClick = { songs ->
                                    neteaseDailyForList = null
                                    dailySongsForList = songs
                                    selectedTab = 4
                                },
                                onVipClick = { songs ->
                                    vipSongsForList = songs
                                    selectedTab = 5
                                },
                                onMillionClick = { songs ->
                                    millionSongsForList = songs
                                    selectedTab = 13
                                },
                                onNetworkClick = { songs ->
                                    networkSongsForList = songs
                                    selectedTab = 18
                                },
                                onCustomClick = { songs ->
                                    customSongsForList = songs
                                    selectedTab = 19
                                },
                                onHistoryClick = { songs ->
                                    historySongsForList = songs
                                    selectedTab = 6
                                },
                                onStyleClick = { songs ->
                                    styleSongsForList = songs
                                    selectedTab = 7
                                },
                                currentPlayingPath = currentSong?.filePath,
                                isPlaying = isPlaying,
                                onAllSongsReady = { homeAllSongs = it },
                                listState = homeListState,
                                recommendListState = homeRecommendListState,
                                onClickRefresh = { homeClickRefresh = it },
                                onRefreshStateChange = { isHomeRefreshing = it },
                                hazeState = if (captureTopBarHaze) homeTopHazeState else null,
                                loginVersion = loginVersion
                            )
                            }
                        }
                        1 -> {
                            LaunchedEffect(discoverListState.firstVisibleItemIndex, discoverListState.firstVisibleItemScrollOffset) {
                                discoverScrollIndex = discoverListState.firstVisibleItemIndex
                                discoverScrollOffset = discoverListState.firstVisibleItemScrollOffset
                            }
                            LaunchedEffect(discoverRecommendListState.firstVisibleItemIndex, discoverRecommendListState.firstVisibleItemScrollOffset) {
                                discoverRecommendScrollIndex = discoverRecommendListState.firstVisibleItemIndex
                                discoverRecommendScrollOffset = discoverRecommendListState.firstVisibleItemScrollOffset
                            }
                            DiscoverPage(
                                onRankClick = { showRankDetail = it },
                                onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                onPlaylistClick = { playlist ->
                                    searchPlaylistId = playlist.specialid
                                    searchPlaylistName = playlist.specialname ?: "未知歌单"
                                    searchPlaylistCover = playlist.coverUrl
                                    searchPlaylistAuthor = playlist.nickname ?: ""
                                    searchPlaylistGid = playlist.gid ?: ""
                                    previousTab = selectedTab
                                    selectedTab = 16
                                },
                                onPublicPlaylistClick = { showPublicPlaylist = it },
                                currentPlayingPath = currentSong?.filePath,
                                isPlaying = isPlaying,
                                onAddToQueueNext = { song -> addToQueueNext(song) },
                                listState = discoverListState,
                                recommendListState = discoverRecommendListState,
                                // 乐库需要在线服务，未激活隐藏（排行榜/歌单/专区为公开接口）
                                showYueku = !isGuest,
                                // 顶栏高度与首页/我的统一：胶囊顶栏两主题都是 54dp
                                topBarContentHeight = 54.dp,
                                modernTopBar = true,
                                // 入场动画（位移+淡入）跑完再让子页开始加载，
                                // 避免 4 个子页的首次请求/长列表组合压在动画首帧上掉帧
                                contentReady = tabSwitchSettled
                            )
                        }
                        2 -> if (isGuest) {
                            GuestMinePage(
                                onFavoritesClick = {
                                    selectedCollectionType = "favorites"
                                    selectedCollectionPlaylistId = 0L
                                    selectedTab = 14
                                },
                                onLocalClick = { selectedTab = 3 },
                                topContentPadding = floatingTopContentPadding
                            )
                        } else MinePage(
                            loginVersion = loginVersion,
                            neteaseVersion = neteaseVersion,
                            qqVersion = qqVersion,
                            accountTab = mineAccountPlatform,
                            onAccountPlatformChange = { setMineAccountPlatform(it) },
                            onLocalClick = { selectedTab = 3 },
                            onListeningRankClick = { selectedTab = 20 },
                            onAvatarClick = { showLoginPage = true },
                            onNeteaseLoginClick = { showNeteaseLoginPage = true },
                            onQqLoginClick = { showQqLoginPage = true },
                            onQqAuthChanged = { qqVersion++ },
                            onOpenAccountManagement = {
                                selectedTab = 12
                                settingsSubPage = "accounts"
                            },
                            onNeteaseAuthChanged = { neteaseVersion++ },
                            onNeteasePlaylistClick = { id, name, cover, count, creator ->
                                // 与酷狗「我的歌单」一致：走二级 tab 切入（整页滑入 + 顶栏同步过渡）
                                selectedPublicPlaylist = PublicPlaylistProviders.PublicPlaylist(
                                    platform = "wy",
                                    id = id.toString(),
                                    name = name,
                                    coverUrl = cover,
                                    trackCount = count,
                                    creator = creator
                                )
                                tabPublicPlaylistTitle = name
                                tabPublicPlaylistMenuAction = null
                                playlistHeaderCollapsed = false
                                selectedTab = 21
                            },
                            onQqPlaylistClick = { id, name, cover, count ->
                                selectedPublicPlaylist = PublicPlaylistProviders.PublicPlaylist(
                                    platform = "tx",
                                    id = id,
                                    name = name,
                                    coverUrl = cover,
                                    trackCount = count
                                )
                                tabPublicPlaylistTitle = name
                                tabPublicPlaylistMenuAction = null
                                playlistHeaderCollapsed = false
                                selectedTab = 21
                            },
                            onManagePlaylists = { selectedTab = 15 },
                            onManagePlatformPlaylists = { platform ->
                                managePlaylistPlatform = platform
                                previousTab = selectedTab
                                selectedTab = 17
                            },
                            onPlaylistDetailClick = { playlist ->
                                selectedPlaylist = playlist
                                selectedTab = when {
                                    playlist.listname == "默认收藏" -> 8
                                    playlist.listname?.contains("喜欢") == true ->
                                        if (favoriteToKugou) {
                                            // 官方模式：我喜欢的列表走官方喜欢歌单 + 最近写入的乐观补齐
                                            selectedCollectionType = "liked"
                                            14
                                        } else 9
                                    else -> 10
                                }
                            },
                            onCollectionDetailClick = { type, id ->
                                selectedCollectionType = type
                                selectedCollectionPlaylistId = id
                                selectedTab = 14
                            },
                            listState = mineListState,
                            initialScrollOffset = mineScrollY,
                            topContentPadding = floatingTopContentPadding
                        )
                        3 -> LocalMusicPage(
                            currentPlayingPath = currentPlayingPath,
                            isPlaying = isPlaying,
                            onPlaySong = { songs, index -> playSong(songs, index) },
                            onAddToQueueNext = { song -> addToQueueNext(song) },
                            showSidePanel = localShowSidePanel,
                            onShowSidePanelChange = { localShowSidePanel = it },
                            panelOffset = localPanelOffset,
                            panelWidthPx = localPanelWidthPx,
                            scanTrigger = localScanTrigger,
                            locatePlayingSong = locatePlayingSong
                        )
                        4 -> {
                            // 酷狗映射始终计算，避免 remember 出现在条件分支里破坏组合顺序
                            val kugouSongInfos = remember(dailySongsForList) {
                                dailySongsForList.map { song ->
                                    SongInfo(
                                        title = song.title,
                                        artist = song.artist,
                                        filePath = "${song.hash}|${song.album_audio_id}",
                                        albumArtUri = song.coverUrl,
                                        duration = song.durationMs
                                    )
                                }
                            }
                            val songInfos = neteaseDailyForList ?: kugouSongInfos
                            SongListPage(
                                title = stringResource(R.string.title_daily_recommend),
                                songs = songInfos,
                                onBack = { selectedTab = 0 },
                                onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                currentPlayingPath = currentSong?.filePath,
                                isPlaying = isPlaying,
                                onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                                onAddToQueueNext = { song -> addToQueueNext(song) },


                            )
                        }
                        5 -> SongListPage(
                            title = stringResource(R.string.title_vip_recommend),
                            songs = vipSongsForList,
                            onBack = { selectedTab = 0 },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            onAddToQueueNext = { song -> addToQueueNext(song) },


                        )
                        6 -> {
                            val songInfos = remember(historySongsForList) {
                                historySongsForList.map { song ->
                                    SongInfo(
                                        title = song.title,
                                        artist = song.artist,
                                        filePath = "${song.hash}|${song.album_audio_id}",
                                        albumArtUri = song.coverUrl,
                                        duration = song.durationMs
                                    )
                                }
                            }
                            SongListPage(
                                title = stringResource(R.string.title_history_recommend),
                                songs = songInfos,
                                onBack = { selectedTab = 0 },
                                onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                currentPlayingPath = currentSong?.filePath,
                                isPlaying = isPlaying,
                                onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                                onAddToQueueNext = { song -> addToQueueNext(song) },


                            )
                        }
                        7 -> {
                            val songInfos = remember(styleSongsForList) {
                                styleSongsForList.map { song ->
                                    SongInfo(
                                        title = song.title,
                                        artist = song.artist,
                                        filePath = "${song.hash}|${song.album_audio_id}",
                                        albumArtUri = song.coverUrl,
                                        duration = song.durationMs
                                    )
                                }
                            }
                            SongListPage(
                                title = stringResource(R.string.title_style_recommend),
                                songs = songInfos,
                                onBack = { selectedTab = 0 },
                                onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                currentPlayingPath = currentSong?.filePath,
                                isPlaying = isPlaying,
                                onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                                onAddToQueueNext = { song -> addToQueueNext(song) },


                            )
                        }
                        13 -> SongListPage(
                            title = "百万收藏",
                            songs = millionSongsForList,
                            onBack = { selectedTab = 0 },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            onAddToQueueNext = { song -> addToQueueNext(song) },


                        )
                        18 -> SongListPage(
                            title = "热歌推荐",
                            songs = networkSongsForList,
                            onBack = { selectedTab = 0 },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            onAddToQueueNext = { song -> addToQueueNext(song) },


                        )
                        19 -> SongListPage(
                            title = "定制专区",
                            songs = customSongsForList,
                            onBack = { selectedTab = 0 },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            onAddToQueueNext = { song -> addToQueueNext(song) },
                        )
                        8, 9, 10 -> {                            val playlist = when (tab) {
                                8 -> selectedPlaylist
                                9 -> selectedPlaylist
                                else -> selectedPlaylist
                            }
                            if (playlist != null) {
                                PlaylistDetailPage(
                                    playlist = playlist,
                                    onBack = { selectedTab = 2 },
                                    onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                    currentPlayingPath = currentSong?.filePath,
                                    isPlaying = isPlaying,
                                    onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                                    onAddToQueueNext = { song -> addToQueueNext(song) },
                                    onSelectionModeChange = { isSelectionModeActive = it },
                                    listState = playlistDetailListState
                                )
                            }
                        }
                        14 -> CollectionDetailPage(
                            type = selectedCollectionType,
                            playlistId = selectedCollectionPlaylistId,
                            onBack = { selectedTab = 2 },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            onMenuReady = { playlistMenuAction = it },
                            onAddToQueueNext = { song -> addToQueueNext(song) },
                            onSelectionModeChange = { isSelectionModeActive = it }
                        )
                        15 -> PlaylistManagerPage(
                            onBack = { selectedTab = 2 }
                        )
                        11 -> SearchPage(
                            initialQuery = searchQuery,
                            initialSelectedType = searchSelectedType,
                            onBack = {
                                selectedTab = previousTab
                                searchQuery = ""
                                searchSelectedType = "song"
                            },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            onPlaylistClick = { playlist ->
                                searchPlaylistId = playlist.specialid
                                searchPlaylistName = playlist.specialname ?: "未知歌单"
                                searchPlaylistCover = playlist.coverUrl
                                searchPlaylistAuthor = playlist.nickname ?: ""
                                searchPlaylistGid = playlist.gid ?: ""
                                selectedTab = 16
                            },
                            onPublicPlaylistClick = { showPublicPlaylist = it },
                            onAlbumClick = { showPublicAlbum = it },
                            onQueryChange = { query -> searchQuery = query },
                            onSelectedTypeChange = { type -> searchSelectedType = type },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onAddToQueueNext = { song -> addToQueueNext(song) },
                            initialSource = searchSource,
                            onSourceChange = { source ->
                                searchSource = source
                                settingsPrefs.edit().putString("music_source", source).apply()
                            },
                            sourceOptions = guestSearchSources,
                            guestMode = isGuest
                        )
                        16 -> SearchPlaylistDetailPage(
                            playlistId = searchPlaylistId,
                            playlistName = searchPlaylistName,
                            coverUrl = searchPlaylistCover,
                            authorName = searchPlaylistAuthor,
                            gid = searchPlaylistGid,
                            onBack = { selectedTab = 11 },
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying,
                            onLocateReady = { playlistLocateAction = it },
                                onPlayAllReady = { playlistPlayAllAction = it },
                                onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                onBatchManageReady = { playlistBatchAction = it },
                                backdrop = wallpaperBackdrop,
                                liquidGlass = liquidGlass,
                                hasCustomWallpaper = backgroundImageUri != null,
                            onAddToQueueNext = { song -> addToQueueNext(song) },
                            onSelectionModeChange = { isSelectionModeActive = it }
                        )
                        21 -> {
                            val playlist = selectedPublicPlaylist
                            if (playlist != null) {
                                PublicPlaylistDetailPage(
                                    playlist = playlist,
                                    onBack = {
                                        tabPublicPlaylistMenuAction = null
                                        selectedTab = 2
                                    },
                                    onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                                    currentPlayingPath = currentSong?.filePath,
                                    isPlaying = isPlaying,
                                    onLocateReady = { playlistLocateAction = it },
                                    onAddToQueueNext = { song -> addToQueueNext(song) },
                                    onSelectionModeChange = { isSelectionModeActive = it },
                                    backdrop = wallpaperBackdrop,
                                    liquidGlass = liquidGlass,
                                    hasCustomWallpaper = backgroundImageUri != null,
                                    showInternalTopBar = false,
                                    onHeaderCollapsedChange = { playlistHeaderCollapsed = it },
                                    onMenuReady = { tabPublicPlaylistMenuAction = it },
                                    onTitleChange = { tabPublicPlaylistTitle = it },
                                )
                            }
                        }
                        17 -> PlaylistManagePage(
                            onBack = { selectedTab = previousTab },
                            platform = when (managePlaylistPlatform) {
                                ACCOUNT_PLATFORM_NETEASE -> "wy"
                                ACCOUNT_PLATFORM_QQ -> "tx"
                                else -> "kg"
                            }
                        )
                        20 -> ListeningRankPage(
                            onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                            onAddToQueueNext = { song -> addToQueueNext(song) },
                            currentPlayingPath = currentSong?.filePath,
                            isPlaying = isPlaying
                        )
                        12 -> SettingsPage(
                            currentUri = backgroundImageUri,
                            bgOpacity = bgOpacity,
                            bgBlur = bgBlur,
                            onPickImage = { imagePickerLauncher.launch("image/*") },
                            onOpacityChange = { bgOpacity = it; settingsRepository.bgOpacity = it },
                            onBlurChange = { bgBlur = it; settingsRepository.bgBlur = it },
                            onReset = {
                                com.example.lxmusic.data.WallpaperStore.clearApplied(context)
                                backgroundImageUri = null
                                settingsRepository.bgImagePath = null
                                settingsRepository.bgOpacity = 0.5f
                                bgOpacity = 0.5f
                                settingsRepository.bgBlur = 0f
                                bgBlur = 0f
                                settingsRepository.bgOffsetX = 0f
                                settingsRepository.bgOffsetY = 0f
                            },
                            loginVersion = loginVersion,
                            neteaseVersion = neteaseVersion,
                            qqVersion = qqVersion,
                            onOpenPlatformLogin = { platformId ->
                                when (platformId) {
                                    ACCOUNT_PLATFORM_KUGOU -> showLoginPage = true
                                    ACCOUNT_PLATFORM_NETEASE -> showNeteaseLoginPage = true
                                    ACCOUNT_PLATFORM_QQ -> showQqLoginPage = true
                                }
                            },
                            onPlatformAuthChanged = { platformId ->
                                when (platformId) {
                                    ACCOUNT_PLATFORM_KUGOU -> loginVersion++
                                    ACCOUNT_PLATFORM_NETEASE -> neteaseVersion++
                                    ACCOUNT_PLATFORM_QQ -> qqVersion++
                                }
                            },
                            onDynamicColorChange = onDynamicColorChange,
                            onThemeColorChange = onThemeColorChange,
                            // 主题风格切换即时生效：改 SettingsRepository 的 state（它同时写 prefs），
                            // 界面读的就是这个 state，不需要重启 App
                            onThemeModeChange = { mode -> settingsRepository.themeMode = mode },
                            onBackgroundImageChange = { presetImageUri ->
                                if (presetImageUri != null) {
                                    val applied = if (presetImageUri.startsWith("/")) {
                                        com.example.lxmusic.data.WallpaperStore.copyFileToApplied(context, presetImageUri)
                                    } else {
                                        com.example.lxmusic.data.WallpaperStore.importUriToApplied(context, Uri.parse(presetImageUri))
                                    }
                                    if (applied != null) {
                                        backgroundImageUri = Uri.fromFile(File(applied)).toString() + "?t=${System.currentTimeMillis()}"
                                        settingsRepository.bgImagePath = applied
                                        settingsRepository.bgLuminance =
                                            com.example.lxmusic.data.WallpaperStore.luminanceOf(applied)
                                    }
                                } else {
                                    com.example.lxmusic.data.WallpaperStore.clearApplied(context)
                                    backgroundImageUri = null
                                    settingsRepository.bgImagePath = null
                                }
                            },
                            floatingBottomBar = floatingBottomBar,
                            onFloatingBottomBarChange = { enabled ->
                                floatingBottomBar = enabled
                                settingsRepository.floatingBottomBar = enabled
                            },
                            liquidGlass = liquidGlass,
                            onLiquidGlassChange = { enabled ->
                                liquidGlass = enabled
                                liquidGlassSettings.saveEnabled(enabled)
                                settingsRepository.liquidGlass = enabled
                            },
                            navBarOpacity = navBarOpacity,
                            onNavBarOpacityChange = { value ->
                                navBarOpacity = value
                                settingsRepository.navBarOpacity = value
                            },
                            playerBarOpacity = playerBarOpacity,
                            onPlayerBarOpacityChange = { value ->
                                playerBarOpacity = value
                                settingsRepository.playerBarOpacity = value
                            },
                            followThemeColor = followThemeColor,
                            onFollowThemeColorChange = { enabled ->
                                followThemeColor = enabled
                                settingsRepository.followThemeColor = enabled
                            },
                            playerBarWhiteBlend = playerBarWhiteBlend,
                            onPlayerBarWhiteBlendChange = { value ->
                                playerBarWhiteBlend = value
                                settingsRepository.playerBarWhiteBlend = value
                            },
                            floatingBarOpacity = floatingBarOpacity,
                            onFloatingBarOpacityChange = { value ->
                                floatingBarOpacity = value
                                settingsRepository.floatingBarOpacity = value
                            },
                            playerBgOpacity = playerBgOpacity,
                            onPlayerBgOpacityChange = { value ->
                                playerBgOpacity = value
                                settingsRepository.playerBgOpacity = value
                            },
                            playerBlur = playerBlur,
                            onPlayerBlurChange = { enabled ->
                                playerBlur = enabled
                                settingsRepository.playerBlur = enabled
                            },
                            playerDynamicBg = playerDynamicBg,
                            onPlayerDynamicBgChange = { enabled ->
                                playerDynamicBg = enabled
                                settingsRepository.playerDynamicBg = enabled
                            },
                            playerRoundAlbum = playerRoundAlbum,
                            onPlayerRoundAlbumChange = { enabled ->
                                playerRoundAlbum = enabled
                                settingsRepository.playerRoundAlbum = enabled
                                if (enabled) {
                                    // 开启圆形封面时默认连同开启播放旋转（用户仍可手动关闭旋转）
                                    playerRotate = true
                                    settingsRepository.playerRotate = true
                                } else {
                                    playerRotate = false
                                    settingsRepository.playerRotate = false
                                    playerVinylStyle = false
                                    settingsRepository.playerVinylStyle = false
                                    playerVinylPointer = false
                                    settingsRepository.playerVinylPointer = false
                                    playerVinylBase = false
                                    settingsRepository.playerVinylBase = false
                                }
                            },
                            playerRotate = playerRotate,
                            onPlayerRotateChange = { enabled ->
                                playerRotate = enabled
                                settingsRepository.playerRotate = enabled
                            },
                            playerVinylStyle = playerVinylStyle,
                            onPlayerVinylStyleChange = { enabled ->
                                playerVinylStyle = enabled
                                settingsRepository.playerVinylStyle = enabled
                            },
                            playerVinylPointer = playerVinylPointer,
                            onPlayerVinylPointerChange = { enabled ->
                                playerVinylPointer = enabled
                                settingsRepository.playerVinylPointer = enabled
                            },
                            playerVinylBase = playerVinylBase,
                            onPlayerVinylBaseChange = { enabled ->
                                playerVinylBase = enabled
                                settingsRepository.playerVinylBase = enabled
                            },
                            playerBgEnhance = playerBgEnhance,
                            onPlayerBgEnhanceChange = { enabled ->
                                playerBgEnhance = enabled
                                settingsRepository.playerBgEnhance = enabled
                            },
                            playerHyperBg = playerHyperBg,
                            onPlayerHyperBgChange = { enabled ->
                                playerHyperBg = enabled
                                settingsRepository.playerHyperBg = enabled
                            },
                            playerFluidAmbientBg = playerFluidAmbientBg,
                            onPlayerFluidAmbientBgChange = { enabled ->
                                playerFluidAmbientBg = enabled
                                settingsRepository.playerFluidAmbientBg = enabled
                            },
                            playerMeshBg = playerMeshBg,
                            onPlayerMeshBgChange = { enabled ->
                                playerMeshBg = enabled
                                settingsRepository.playerMeshBg = enabled
                            },
                            meshFlowSpeed = meshFlowSpeed,
                            onMeshFlowSpeedChange = { value ->
                                meshFlowSpeed = value
                                settingsRepository.meshFlowSpeed = value
                            },
                            meshRenderScale = meshRenderScale,
                            onMeshRenderScaleChange = { value ->
                                meshRenderScale = value
                                settingsRepository.meshRenderScale = value
                            },
                            meshSensitivity = meshSensitivity,
                            onMeshSensitivityChange = { value ->
                                meshSensitivity = value
                                settingsRepository.meshSensitivity = value
                            },
                            meshSubdivision = meshSubdivision,
                            onMeshSubdivisionChange = { value ->
                                meshSubdivision = value
                                settingsRepository.meshSubdivision = value
                            },
                            meshStaticMode = meshStaticMode,
                            onMeshStaticModeChange = { enabled ->
                                meshStaticMode = enabled
                                settingsRepository.meshStaticMode = enabled
                            },
                            meshAnimation = meshAnimation,
                            onMeshAnimationChange = { enabled ->
                                meshAnimation = enabled
                                settingsRepository.meshAnimation = enabled
                            },
                            playerWaveformSlider = playerWaveformSlider,
                            onPlayerWaveformSliderChange = { enabled ->
                                playerWaveformSlider = enabled
                                settingsRepository.playerWaveformSlider = enabled
                            },
                            playerLyricsWordEffect = playerLyricsWordEffect,
                            onPlayerLyricsWordEffectChange = { enabled ->
                                playerLyricsWordEffect = enabled
                                settingsRepository.playerLyricsWordEffect = enabled
                            },
                            playerMeiloxLyrics = playerMeiloxLyrics,
                            onPlayerMeiloxLyricsChange = { enabled ->
                                playerMeiloxLyrics = enabled
                                settingsRepository.playerMeiloxLyrics = enabled
                            },
                            playerLyricsSeekPreview = playerLyricsSeekPreview,
                            onPlayerLyricsSeekPreviewChange = { enabled ->
                                playerLyricsSeekPreview = enabled
                                settingsRepository.playerLyricsSeekPreview = enabled
                            },
                            playerCoverBlurBg = playerCoverBlurBg,
                            onPlayerCoverBlurBgChange = { enabled ->
                                playerCoverBlurBg = enabled
                                settingsRepository.playerCoverBlurBg = enabled
                            },
                            playerCoverBlurAmount = playerCoverBlurAmount,
                            onPlayerCoverBlurAmountChange = { value ->
                                playerCoverBlurAmount = value
                                settingsRepository.playerCoverBlurAmount = value
                            },
                            playerCoverBlurDarken = playerCoverBlurDarken,
                            onPlayerCoverBlurDarkenChange = { value ->
                                playerCoverBlurDarken = value
                                settingsRepository.playerCoverBlurDarken = value
                            },
                            playerAudioReactive = playerAudioReactive,
                            onPlayerAudioReactiveChange = { enabled ->
                                playerAudioReactive = enabled
                                settingsRepository.playerAudioReactive = enabled
                            },
                            playerLyricBlur = playerLyricBlur,
                            onPlayerLyricBlurChange = { enabled ->
                                playerLyricBlur = enabled
                                settingsRepository.playerLyricBlur = enabled
                            },
                            playerLyricBlurAmount = playerLyricBlurAmount,
                            onPlayerLyricBlurAmountChange = { value ->
                                playerLyricBlurAmount = value
                                settingsRepository.playerLyricBlurAmount = value
                            },
                            playerTapCoverToLyrics = playerTapCoverToLyrics,
                            onPlayerTapCoverToLyricsChange = { enabled ->
                                playerTapCoverToLyrics = enabled
                                settingsRepository.playerTapCoverToLyrics = enabled
                            },
                            playerMinimalistControls = playerMinimalistControls,
                            onPlayerMinimalistControlsChange = { enabled ->
                                playerMinimalistControls = enabled
                                settingsRepository.playerMinimalistControls = enabled
                            },
                            playerShowTopFavorite = playerShowTopFavorite,
                            onPlayerShowTopFavoriteChange = { enabled ->
                                playerShowTopFavorite = enabled
                                settingsRepository.playerShowTopFavorite = enabled
                            },
                            playbackKeepProgress = playbackKeepProgress,
                            onPlaybackKeepProgressChange = { enabled ->
                                playbackKeepProgress = enabled
                                settingsRepository.playbackKeepProgress = enabled
                            },
                            playbackKeepMode = playbackKeepMode,
                            onPlaybackKeepModeChange = { enabled ->
                                playbackKeepMode = enabled
                                settingsRepository.playbackKeepMode = enabled
                            },
                            playbackBluetoothStop = playbackBluetoothStop,
                            onPlaybackBluetoothStopChange = { enabled ->
                                playbackBluetoothStop = enabled
                                settingsRepository.playbackBluetoothStop = enabled
                            },
                            playbackFadeIn = playbackFadeIn,
                            onPlaybackFadeInChange = { enabled ->
                                playbackFadeIn = enabled
                                settingsRepository.playbackFadeIn = enabled
                            },
                            playbackFadeInMs = playbackFadeInMs,
                            onPlaybackFadeInMsChange = { value ->
                                playbackFadeInMs = value
                                settingsRepository.playbackFadeInMs = value
                            },
                            playbackCrossfadeNext = playbackCrossfadeNext,
                            onPlaybackCrossfadeNextChange = { enabled ->
                                playbackCrossfadeNext = enabled
                                settingsRepository.playbackCrossfadeNext = enabled
                            },
                            playbackCrossfadeInMs = playbackCrossfadeInMs,
                            onPlaybackCrossfadeInMsChange = { value ->
                                playbackCrossfadeInMs = value
                                settingsRepository.playbackCrossfadeInMs = value
                            },
                            playbackVolumeNormalization = playbackVolumeNormalization,
                            onPlaybackVolumeNormalizationChange = { enabled ->
                                playbackVolumeNormalization = enabled
                                settingsRepository.playbackVolumeNormalization = enabled
                                // AudioProcessor 全局状态实时生效
                                com.example.lxmusic.util.PlaybackVolumeNormalizationState
                                    .updateEnabled(enabled)
                            },
                            playbackVolumeBalance = playbackVolumeBalance,
                            onPlaybackVolumeBalanceChange = { value ->
                                playbackVolumeBalance = value
                                settingsRepository.playbackVolumeBalance = value
                                com.example.lxmusic.util.PlaybackVolumeBalanceState.update(value)
                            },
                            playbackHighRes = playbackHighRes,
                            onPlaybackHighResChange = { enabled ->
                                playbackHighRes = enabled
                                settingsRepository.playbackHighRes = enabled
                            },
                            playbackPreemptFocus = playbackPreemptFocus,
                            onPlaybackPreemptFocusChange = { enabled ->
                                playbackPreemptFocus = enabled
                                settingsRepository.playbackPreemptFocus = enabled
                                // 立即刷新服务的音频焦点策略（播放中切换也生效）
                                context.sendBroadcast(
                                    android.content.Intent("com.example.lxmusic.SETTINGS_CHANGED")
                                )
                            },
                            playbackPauseOnOtherApp = playbackPauseOnOtherApp,
                            onPlaybackPauseOnOtherAppChange = { enabled ->
                                playbackPauseOnOtherApp = enabled
                                settingsRepository.playbackPauseOnOtherApp = enabled
                                // 立即刷新服务的音频焦点策略（播放中切换也生效）
                                context.sendBroadcast(
                                    android.content.Intent("com.example.lxmusic.SETTINGS_CHANGED")
                                )
                            },
                            themeDarkMode = themeDarkMode,
                            onThemeDarkModeChange = { value ->
                                onThemeDarkModeChange(value)
                                settingsRepository.themeDarkMode = value
                            },
                            themeSeedColor = themeSeedColor,
                            onThemeSeedColorChange = { value ->
                                onThemeSeedColorChange(value)
                                settingsRepository.themeSeedColor = value
                            },
                            themePaletteStyle = themePaletteStyle,
                            onThemePaletteStyleChange = { value ->
                                onThemePaletteStyleChange(value)
                                settingsRepository.themePaletteStyle = value
                            },
                            themeColorAnimation = themeColorAnimation,
                            onThemeColorAnimationChange = { enabled ->
                                onThemeColorAnimationChange(enabled)
                                settingsRepository.themeColorAnimation = enabled
                            },
                            uiDensityScale = uiDensityScale,
                            onUiDensityScaleChange = onUiDensityScaleChange,
                            bottomBarHeightScale = bottomBarHeightScale,
                            onBottomBarHeightScaleChange = onBottomBarHeightScaleChange,
                            hapticEnabled = hapticEnabled,
                            onHapticEnabledChange = onHapticEnabledChange,
                            preferHighRefreshRate = preferHighRefreshRate,
                            onPreferHighRefreshRateChange = onPreferHighRefreshRateChange,
                            favoriteToKugou = favoriteToKugou,
                            onFavoriteToKugouChange = onFavoriteToKugouChange,
                            favoriteToNetease = favoriteToNetease,
                            onFavoriteToNeteaseChange = onFavoriteToNeteaseChange,
                            favoriteToQq = favoriteToQq,
                            onFavoriteToQqChange = onFavoriteToQqChange,
                            favoriteSyncLocal = favoriteSyncLocal,
                            onFavoriteSyncLocalChange = onFavoriteSyncLocalChange,
                            settingsSubPage = settingsSubPage,
                            onSettingsSubPageChange = { settingsSubPage = it }
                        )
                    }
                    } // 关闭横屏限宽容器
                }

            }

                // 覆盖层统一：透明透出全局唯一壁纸层，右侧滑入 + 淡入 / 滑出，与二级页面切换一致
                PageOverlay(target = showRankDetail, label = "rankOverlay") { rank ->
                    RankDetailPage(
                        rank = rank,
                        onBack = {
                            rankLocateAction = null
                            showRankDetail = null
                        },
                        onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                        currentPlayingPath = currentSong?.filePath,
                        isPlaying = isPlaying,
                        onLocateReady = { rankLocateAction = it },
                        onPlayAllReady = { rankPlayAllAction = it },
                        onHeaderCollapsedChange = { rankHeaderCollapsed = it },
                        onAddToQueueNext = { song -> addToQueueNext(song) },
                        backdrop = wallpaperBackdrop,
                        liquidGlass = liquidGlass,
                        hasCustomWallpaper = backgroundImageUri != null,
                    )
                }

                PageOverlay(target = showPublicPlaylist, label = "publicPlaylistOverlay") { playlist ->
                    PublicPlaylistDetailPage(
                        playlist = playlist,
                        onBack = { showPublicPlaylist = null },
                        onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                        currentPlayingPath = currentSong?.filePath,
                        isPlaying = isPlaying,
                        onLocateReady = { playlistLocateAction = it },
                        onAddToQueueNext = { song -> addToQueueNext(song) },
                        onSelectionModeChange = { isSelectionModeActive = it },
                        backdrop = wallpaperBackdrop,
                        liquidGlass = liquidGlass,
                        hasCustomWallpaper = backgroundImageUri != null
                    )
                }

                PageOverlay(target = showPublicAlbum, label = "publicAlbumOverlay") { album ->
                    PublicAlbumDetailPage(
                        albumId = album.albumid,
                        albumName = album.albumname ?: "未知专辑",
                        artist = album.authorname.orEmpty(),
                        coverUrl = album.coverUrl,
                        songCount = album.songcount,
                        onBack = { showPublicAlbum = null },
                        onPlaySong = { songs, index -> playOnlineSong(songs, index) },
                        currentPlayingPath = currentSong?.filePath,
                        isPlaying = isPlaying,
                        onLocateReady = { playlistLocateAction = it },
                        onAddToQueueNext = { song -> addToQueueNext(song) },
                        backdrop = wallpaperBackdrop,
                        liquidGlass = liquidGlass,
                        hasCustomWallpaper = backgroundImageUri != null
                    )
                }

                PageOverlay(target = showLoginPage.takeIf { it }, label = "loginOverlay") {
                    LoginPage(
                        onBack = { showLoginPage = false },
                        onLoginSuccess = { nickname ->
                            showLoginPage = false
                            loginVersion++
                            // 登录成功后请求一次首页自动刷新：
                            // 首页若正挂在组合里由 loginVersion 变化当场消费；
                            // 若在其他 tab，则下次进首页（HomePage 重建）时消费标记
                            settingsRepository.requestHomeRefresh()
                        }
                    )
                }

                PageOverlay(target = showNeteaseLoginPage.takeIf { it }, label = "neteaseLoginOverlay") {
                    NeteaseLoginPage(
                        onBack = { showNeteaseLoginPage = false },
                        onLoginSuccess = {
                            showNeteaseLoginPage = false
                            neteaseVersion++
                        }
                    )
                }

                PageOverlay(target = showQqLoginPage.takeIf { it }, label = "qqLoginOverlay") {
                    QQMusicLoginPage(
                        onBack = { showQqLoginPage = false },
                        onLoginSuccess = {
                            showQqLoginPage = false
                            qqVersion++
                        }
                    )
                }

            // 顶栏渐变统一交给内容层的 DstIn 渐隐（有/无壁纸都一样），
            // 这里不再额外汇一条色带——否则无壁纸时会在顶栏下方出现一条明显的色条。
            } // 关闭外层 Box
        }

    // 本地音乐左侧分类面板（叠加在整个 Scaffold 之上，含顶栏区域；跟随手势平移）
    if (selectedTab == 3) {
        LocalMusicSidePanel(
            currentSection = localDrawerSection,
            onSectionClick = { localDrawerSection = it },
            onScanClick = { localScanTrigger++ },
            onSettingsClick = { selectedTab = 2 },
            modifier = Modifier
                .width(200.dp)
                .offset { IntOffset((localPanelOffset.value - localPanelWidthPx).roundToInt(), 0) }
        )
    }

    CollectionShareSheet(
        visible = collectionShareTitle != null,
        title = collectionShareTitle ?: "",
        onDismiss = { collectionShareTitle = null },
        onBatchManage = if (selectedTab in 8..10 || selectedTab == 16) playlistBatchAction else null,
    )

    // 播放条实际高度（测量）与其顶部位置：跟手展开的起点 = 播放条顶部，
    // 页面顶从播放条位置升起、显示页面顶部内容（播放条即页面的收起形态，
    // 向上拉时播放条淡出变为页面被拉出的部分）
    var miniBarHeightPx by remember { mutableIntStateOf(0) }
    val miniPlayerBottomPaddingPx = with(density) { miniPlayerBottomPadding.toPx() }
    val miniBarTopY = (screenHeightPx - miniPlayerBottomPaddingPx - miniBarHeightPx).coerceAtLeast(0f)
    // 展开/收起手势速度判定（快速滑动提前判定）
    val revealVelocityTracker = remember { VelocityTracker() }
    // 纯数值容器：拖动中每帧读取但不触发重组（之前用 mutableFloatStateOf 会整页重组导致跟手卡顿）
    val miniBarDragAccumulated = remember { floatArrayOf(0f) }
    // 整页下拉收起手势：指针路径 + 歌词置顶后的嵌套滚动路径共用（见 PlayerCollapseGesture）
    val playerCollapseGesture = remember { PlayerCollapseGesture() }
    val playerCollapseNestedScroll = remember {
        PlayerCollapseNestedScrollConnection(playerCollapseGesture)
    }


    // 迷你播放条（带滑入动画 + 上滑手势跟随展开）
    // lastValidSong 只用于播放条退场动画期间保留上一帧内容；currentSong 有效时始终以
    // 单一数据源 currentSong 为准（PlayerViewModel.uiState.queue + currentIndex 原子更新）
    val lastValidSong = remember { mutableStateOf<SongInfo?>(null) }
    if (currentSong != null) lastValidSong.value = currentSong
    val displaySong = currentSong ?: lastValidSong.value

    // 共享封面飞行用的封面位图：按当前歌曲预加载（根层缓存，迷你条离开组合也不丢）
    LaunchedEffect(displaySong?.filePath, displaySong?.albumArtUri) {
        // 切歌先清掉旧位图，避免新封面还没加载完时展开动画把上一首封面带飞
        flightArtwork = null
        val s = displaySong ?: return@LaunchedEffect
        val model: Any = s.resolveCoverModel() ?: return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(model).size(800).allowHardware(false).build()
        val result = context.imageLoader.execute(request)
        (result as? SuccessResult)?.drawable?.toBitmap()?.asImageBitmap()?.let { flightArtwork = it }
    }
    // 展开动画进行中切歌：立刻把飞行中的位图换成新封面，避免旧封面飞到终点再跳图
    LaunchedEffect(flightArtwork) { coverFlight.refreshLinkedArtwork(flightArtwork) }

    // ===== 播放器展开起点几何（两套主题各自的播放条）=====
    // 原生主题：MiniPlayerBar —— 贴底、全宽（左右各 6dp）、58dp 高、顶部 20dp 圆角
    // 悬浮主题：FloatingGlassPlayerCapsule —— 底栏行右侧的 64dp 胶囊（32dp 圆角）
    // 播放页不再“整页从屏底滑上来”，而是从这个矩形长成全屏：
    // 左右/底边从播放条矩形插值到全屏，圆角从播放条圆角一路保持到 94% 再收敛为 0。
    var capsuleBounds by remember { mutableStateOf<Rect?>(null) }
    var miniBarBounds by remember { mutableStateOf<Rect?>(null) }
    // 封面飞行端点：播放条上的小封面 ↔ 播放页封面最终位置（对齐 CurrentMusicX 的共享元素）
    var capsuleCoverBounds by remember { mutableStateOf<Rect?>(null) }
    var miniBarCoverBounds by remember { mutableStateOf<Rect?>(null) }
    var playerCoverTarget by remember { mutableStateOf<PlayerCoverTarget?>(null) }
    // 文字飞行端点：播放条上的歌名/歌手 ↔ 播放页顶栏落点
    var miniTitleBounds by remember { mutableStateOf<Rect?>(null) }
    var miniSubtitleBounds by remember { mutableStateOf<Rect?>(null) }
    var playerTitleTarget by remember { mutableStateOf<PlayerTextFlightTarget?>(null) }
    var playerArtistTarget by remember { mutableStateOf<PlayerTextFlightTarget?>(null) }
    val floatingCapsuleEntry = floatingBottomBar && showNavBar
    val playerEntryRadiusPx = with(density) { (if (floatingCapsuleEntry) 32.dp else 20.dp).toPx() }
    // 优先用播放条自身上报的真实矩形（两套主题各自的测量值）；
    // 首帧还没测到时用估算值兜底，保证起手不跳。
    val playerEntryBounds: Rect? = remember(
        floatingCapsuleEntry, capsuleBounds, miniBarBounds,
        miniBarTopY, miniBarHeightPx, screenWidthPx, density, displaySong
    ) {
        when {
            displaySong == null -> null
            floatingCapsuleEntry -> capsuleBounds
            else -> miniBarBounds ?: run {
                val inset = with(density) { 6.dp.toPx() }
                val barHeight = if (miniBarHeightPx > 0) miniBarHeightPx.toFloat()
                else with(density) { 58.dp.toPx() }
                Rect(inset, miniBarTopY, screenWidthPx - inset, miniBarTopY + barHeight)
            }
        }
    }

    /** 展开进度：0 = 完全收起，1 = 完全展开。手势与动画共用，供 draw/graphicsLayer 阶段读取 */
    fun revealProgress(): Float = playerMorph.value

    // 展开起点的顶边（px）：点击展开 / 跟手展开的 snap 目标
    fun playerEntryTop(): Float = playerEntryBounds?.top ?: miniBarTopY

    // 内容显影曲线（对齐 CurrentMusicX 的 playerSheetContentAlpha）：16%→76% 才完全显影，
    // 中间过程只露出背景 + 飞行的封面，避免“整页布局提前露出来”的幻灯片感
    fun playerSheetContentAlpha(progress: Float): Float = ((progress - .16f) / .6f).coerceIn(0f, 1f)

    // 飞行端点：优先用当前主题真正显示的那个播放条上的封面
    val miniCoverBounds: Rect? = if (floatingCapsuleEntry) capsuleCoverBounds else miniBarCoverBounds
    // 黑胶盘走 VinylDisc 自己的 sharedCoverTarget（不经过 PlayerStage.onCoverTarget），
    // 所以这里也要认 flight 的目标，否则形变期间播放条的封面不会被藏起来 → 两份封面叠着。
    val coverFlightReady = miniCoverBounds != null && (playerCoverTarget != null || coverFlight.hasTarget)

    // 播放条上拉手势（两套主题共用）：卡面顶边 1:1 跟手
    // 分母用「播放条顶边到视口顶边」的距离（参考项目同款），卡面上边缘与手指严格同步
    val openDragDistancePx = (playerEntryBounds?.top?.takeIf { it > 1f }
        ?: with(density) { (configuration.screenHeightDp.dp * 0.5f).toPx() }).coerceAtLeast(1f)
    // 抓取瞬间的 morph 进度：中途反向/二次抓取不会被重置成 0
    val revealDragStart: () -> Unit = {
        miniBarDragAccumulated[0] = 0f
        revealVelocityTracker.resetTracking()
        // 手指直接拥有 morph 进度：从当前进度续接
        playerMorph.beginDrag()
    }
    val revealDrag: (Float) -> Unit = { delta ->
        miniBarDragAccumulated[0] += delta
        revealVelocityTracker.addPosition(
            SystemClock.uptimeMillis(),
            Offset(0f, miniBarDragAccumulated[0])
        )
        playerMorph.drag(-delta / openDragDistancePx)
    }
    val revealDragEnd: () -> Unit = {
        // 速度用 dp/s，屏幕密度不同手感一致
        val velocityDp = revealVelocityTracker.calculateVelocity().y / density.density
        val open = shouldOpenNowPlayingFromDrag(playerMorph.value, velocityDp)
        if (open) scope.launch { expandPlayer() }
        playerMorph.finishDrag(open)
    }
    val revealDragCancel: () -> Unit = {
        playerMorph.finishDrag(open = false)
    }
    // 整页下拉收起：两个输入路径（指针/嵌套滚动）都走这一套回调，避免各自算进度
    playerCollapseGesture.canStart = {
        // 漫游/歌曲详情侧页打开时不允许收起整页（先把侧页收回）
        !playerSidePageActive
    }
    playerCollapseGesture.onStart = {
        playerMorph.beginDrag()
    }
    playerCollapseGesture.onDrag = { deltaY ->
        // 手指往下 = 卡片缩小（1:1 跟手）
        playerMorph.drag(-deltaY / openDragDistancePx)
    }
    playerCollapseGesture.onEnd = { velocityY ->
        // 速度用 dp/s，屏幕密度不同手感一致
        val velocityDp = velocityY / density.density
        val progress = playerMorph.value
        // 与 CurrentMusicX PlayerSheetDragController.end 对齐：
        //  · 甩手 |v| > 600dp/s：向上甩=保持展开，向下甩=收起；
        //  · 否则进度 > 82%（下拉不到 18%）保持展开，<= 82% 收起。
        val shouldCollapse = if (kotlin.math.abs(velocityDp) > 600f) {
            velocityDp > 0f
        } else {
            progress <= 0.82f
        }
        if (shouldCollapse) scope.launch { collapsePlayer() }
        playerMorph.finishDrag(open = !shouldCollapse)
    }
    playerCollapseGesture.onCancel = {
        playerMorph.finishDrag(open = true)
    }
    // 展开/收起动画进行中（底栏/播放条必须保持组合，才能跟手消失/回来，而不是动画结束才弹出）
    val revealBusy = playerMorph.mounted

    AnimatedVisibility(
        visible = currentSong != null && (!showPlayerPage || revealBusy) &&
            selectedTab !in listOf(12, 15, 17) && !isSelectionModeActive &&
            !showLoginPage && !showNeteaseLoginPage && !showQqLoginPage &&
            (!floatingBottomBar || !showNavBar),
        modifier = Modifier.align(Alignment.BottomCenter),
        enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(280)) + fadeIn(tween(220)),
        exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200)) + fadeOut(tween(150))
    ) {
        MiniPlayerBar(
            song = displaySong ?: return@AnimatedVisibility,
            isPlaying = isPlaying,
            progress = playerViewModel.progress,
            onPlayPause = { playerViewModel.playPause() },
            onNext = { playNext() },
            onPrevious = { playPrevious() },
            // 点击 = 从播放条位置生长展开（与上拉跟手共用同一套进度）
            onClick = {
                scope.launch { expandPlayer(playerEntryTop()) }
            },
            onMenuClick = { showPlaylistSheet = true },
            // 上拉跟手展开：页面顶从播放条顶部位置实时跟随手指升起
            onVerticalDragStart = revealDragStart,
            onVerticalDrag = revealDrag,
            onVerticalDragEnd = revealDragEnd,
            onVerticalDragCancel = revealDragCancel,
            // 只在底栏静止（未跟手、未在动画、播放器未打开）时采样起点矩形：
            // 展开/收起过程中底栏自身在位移，采样会污染起点，导致进度来回抖
            onBoundsChanged = { rect -> if (!revealBusy && !showPlayerPage) miniBarBounds = rect },
            // 封面端点 + 飞行期隐藏（只在静止态采样，避免被动画中的位移污染）
            onCoverBounds = { rect -> if (!revealBusy && !showPlayerPage) miniBarCoverBounds = rect },
            onTitleTextBounds = { rect -> if (!revealBusy && !showPlayerPage) miniTitleBounds = rect },
            onSubtitleTextBounds = { rect -> if (!revealBusy && !showPlayerPage) miniSubtitleBounds = rect },
            coverAlpha = { if (morphFlight != null && revealBusy && coverFlightReady) 0f else 1f },
            bottomPadding = miniPlayerBottomPadding,
            isFloatingBottomBar = floatingBottomBar,
            followThemeColor = followThemeColor,
            playerBarOpacity = playerBarOpacity,
            playerBarWhiteBlend = playerBarWhiteBlend,
            // 液态/毛玻璃由外壳模型的 material 统一决定（M1 等价映射，见 resolveLxChrome）
            liquidGlass = lxChrome.material == com.example.lxmusic.ui.theme.LxMaterial.Liquid,
            frostedGlass = lxChrome.material == com.example.lxmusic.ui.theme.LxMaterial.Frosted,
            hasCustomWallpaper = backgroundImageUri != null,
            backdrop = glassBackdrop,
            // 不再淡出：收起态下播放条就是页面的“收起形态”，展开时被页面盖住、
            // 收起时随页面缩小自然露出来（对齐 CurrentMusicX 的 dock 行为）。
            modifier = Modifier.onSizeChanged { miniBarHeightPx = it.height }
        )
    }

    // ===== 全屏播放器：舞台层共享背景 + 单页面卡片翻页（中间封面卡↔歌词卡，四周固定） =====
    // 背景只渲染一份：取色一致、旋转相位连续，卡片翻页时背景与四周 UI 完全静止
    // 展开/收起统一由 playerRevealY 驱动（0=完全展开，screenHeightPx=完全收起）：
    // - mini 播放条上拉 → 页面底部边缘实时跟随手指从屏幕底部升起（跟手展开）
    // - 播放器内下拉 → 页面跟手下移（跟手收起），松手按阈值回弹/收起
    val playerShown = showPlayerPage && currentSong != null
    val playerSong = displaySong
    // 页面顶偏移（px）共享状态：布局阶段写入、流体背景 View 每帧读取做绘制裁剪
    // （引用传递，组合中不读取值 → 不触发重组）
    val hyperClipTopPx = remember { mutableFloatStateOf(0f) }
    // 组合条件用布尔驱动（不读取动画值，避免每帧重组整棵页面树）
    // morph 挂载期间（拖动 / 展开 / 收起）保持组合；收起动画落地后才销毁
    val playerInComposition = (playerMorph.mounted || showPlayerPage) && playerSong != null
    if (playerInComposition) {
        val song = playerSong
        // 背景旋转相位：舞台层统一驱动（原在 PlayerPage 内，翻页后连续不跳变）
        val rotationAngle = remember { Animatable(0f) }
        // 只有切歌才把角度归零；暂停/继续保持当前角度接着转，
        // 避免暂停瞬间封面突然跳回 0°（淡入淡出开启时延迟暂停会更明显，像抽搐）。
        var rotationSongPath by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(isPlaying, playerRotate, playerRoundAlbum, playerVinylStyle, playerVinylPointer, playerVinylBase, song.filePath) {
            val songChanged = rotationSongPath != song.filePath
            if (songChanged) {
                rotationSongPath = song.filePath
                rotationAngle.snapTo(0f)
            }
            if (isPlaying && playerRoundAlbum && (playerRotate || playerVinylStyle || playerVinylPointer || playerVinylBase)) {
                // 切歌时等待进场放大（scaleIn 520ms + delay 180ms = 700ms）动效完全就绪后再从 0 开始；
                // 暂停后继续播放则从当前角度直接接上，不等待也不归零。
                if (songChanged) kotlinx.coroutines.delay(700)
                while (true) {
                    rotationAngle.animateTo(
                        targetValue = rotationAngle.value + 360f,
                        animationSpec = tween(20000, easing = LinearEasing)
                    )
                    rotationAngle.snapTo(0f)
                }
            }
        }
        // 舞台层共享背景 painter（单实例；页面内的封面 painter 各自持有）
        val albumModel: Any? = song.resolveCoverModel()
        val albumPainter = rememberAsyncImagePainter(model = albumModel)
        val bgPainter = rememberAsyncImagePainter(model = backgroundImageUri, placeholder = null)

        // ===== 展开/收起：整页作为一张卡片从播放条矩形缩放到全屏（NeriPlayer 容器形变）=====
        // zIndex 把播放页抬到悬浮底栏之上（对应参考项目里 dock 在 overlay 下面）：
        // 否则底栏的液态玻璃会去采样“正在长大的卡片”，拖动时底部糊成一条，很难看。
        Box(Modifier.fillMaxSize().zIndex(2f)) {
        // 封面形态统一以「播放界面与动效」的用户设置为准（不再被主题包覆盖）
        val morphRoundAlbum = playerRoundAlbum
        val morphVinylStyle = playerVinylStyle && playerRoundAlbum
        NowPlayingContainerMorph(
            morph = playerMorph,
            flight = morphFlight,
            capsuleInWindow = { playerEntryBounds },
            // 播放页是深色 chrome，卡片底色也用深色：p→1 交还给真实背景时不会跳色
            cardColor = Color(0xFF19191C),
            // 卡面圆角直接用播放条真实圆角（原生 20dp / 悬浮胶囊 32dp）
            entryCornerPx = playerEntryRadiusPx,
            // 胶囊：不用胶囊玻璃色做起点（会先灰一下）、封面走直线路径保证完整待在卡片内
            useEntryColor = !capsuleMorphEntry,
            linearCover = capsuleMorphEntry,
            // 圆形 / 黑胶 / 唱片机页面：整页是一张大圆盘，卡片还小时被裁成残缺圆弧很难看 → 延后显影
            contentFadeStart = if (playerRoundAlbum) .5f else null,
            // 黑胶样式：展开/收起时黑胶盘直接跟着飞行封面一起飞，落点无缝交给真实唱盘
            vinylDiscRing = morphRoundAlbum && morphVinylStyle,
            // 飞行封面/黑胶盘同步播放器的旋转角度，落位时不会跳角度闪一下
            artworkRotation = { if (morphRoundAlbum) rotationAngle.value else 0f }
        ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                // 歌词等纵向滚动列表：列表到顶后继续下拉的剩余位移交给收起手势
                .nestedScroll(playerCollapseNestedScroll)
                // 整页下拉收起（纵向；横向翻页在卡片区，歌词滚动优先、滚动到顶后下拉才收起）
                // 自定义方向锁定：必须纵向明显占优才接管，横向/斜向优先让给 Pager 与侧页
                .pointerInput(Unit) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Main)
                        playerCollapseGesture.resetVelocity(
                            down.position.x, down.position.y, down.uptimeMillis
                        )
                        // 可滚动子节点认领后会消费位移（change.isConsumed），此时不再抢麦；
                        // 点击态子节点只消费 down，纵向拉动仍可从卡片/按钮上起手收起（与原手势一致）
                        var decided = false
                        var startedHere = false
                        var totalDx = 0f
                        var totalDy = 0f
                        var finished = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Main)
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                playerCollapseGesture.addVelocitySample(
                                    change.position.x, change.position.y, change.uptimeMillis
                                )
                                if (!change.pressed) {
                                    if (playerCollapseGesture.active) {
                                        playerCollapseGesture.end()
                                        finished = true
                                    }
                                    break
                                }
                                if (startedHere) {
                                    val dy = change.positionChangeIgnoreConsumed().y
                                    playerCollapseGesture.drag(dy)
                                    change.consume()
                                    continue
                                }
                                // 嵌套滚动路径已接管（歌词置顶下拉）：指针只负责跟踪速度与结束
                                if (playerCollapseGesture.active) continue
                                if (decided) continue
                                totalDx = change.position.x - down.position.x
                                totalDy = change.position.y - down.position.y
                                val absX = kotlin.math.abs(totalDx)
                                val absY = kotlin.math.abs(totalDy)
                                if (change.isConsumed) {
                                    decided = true
                                    continue
                                }
                                if (absX > slop || absY > slop) {
                                    val verticalDominant = absY >= absX * 1.15f
                                    if (verticalDominant && totalDy > 0f &&
                                        playerCollapseGesture.canStart()
                                    ) {
                                        startedHere = true
                                        playerCollapseGesture.start()
                                        // 从按下点算起，手指与卡片 1:1 跟手
                                        playerCollapseGesture.drag(totalDy)
                                        change.consume()
                                    } else {
                                        // 横向/斜向/向上：完全放行，不抢 Pager 与侧页的滑动
                                        decided = true
                                    }
                                }
                            }
                        } finally {
                            if (!finished && playerCollapseGesture.active) {
                                playerCollapseGesture.cancel()
                            }
                        }
                    }
                }
        ) {
                    // ===== 播放器单页面（顶栏/进度/控制固定，中间卡片翻页） =====
                    // 网易云平台：封面页左划一格就是「私人漫游」，再划一格是歌词（原生 pager，跟手/吸附/返回都由它保证）
                    PlayerStage(
                        song = song,
                        isPlaying = isPlaying,
                        progress = playerViewModel.progress,
                        audioFormat = audioFormat,
                        pagerState = playerPagerState,
                        roamingController = when (mineAccountPlatform) {
                            ACCOUNT_PLATFORM_NETEASE -> roamingController
                            ACCOUNT_PLATFORM_KUGOU -> kugouRoamingController
                            ACCOUNT_PLATFORM_QQ -> qqRoamingController
                            else -> null
                        },
                        roamingLoggedIn = when (mineAccountPlatform) {
                            ACCOUNT_PLATFORM_KUGOU -> true
                            ACCOUNT_PLATFORM_QQ -> qqLoggedIn
                            else -> neteaseLoggedIn
                        },
                        onRoamingLogin = {
                            when (mineAccountPlatform) {
                                ACCOUNT_PLATFORM_NETEASE -> showNeteaseLoginPage = true
                                ACCOUNT_PLATFORM_QQ -> showQqLoginPage = true
                            }
                        },
                        onSidePageActiveChange = { playerSidePageActive = it },
                        onPlayPause = { playerViewModel.playPause() },
                        onNext = { playNext() },
                        onPrevious = { playPrevious() },
                        onSeek = { position -> playerViewModel.seekTo(position) },
                        onPlaylistClick = { showPlaylistSheet = true },
                        onStartSleepTimer = { minutes, extend ->
                            playerViewModel.startSleepTimer(minutes, extend)
                        },
                        onStopSleepTimer = { playerViewModel.cancelSleepTimer() },
                        onOpenSoundSettings = { showSoundSettingsPage = true },
                        onOpenEqualizer = { showEqualizerPage = true },
                        playMode = playMode,
                        onPlayModeChange = { newMode -> playerViewModel.setPlayMode(newMode) },
                        isFavorite = isCurrentSongFavorite,
                        onFavoriteClick = {
                            val song = currentSong ?: return@PlayerStage
                            // 网易云官方模式：点击立即变红，后台同步官方「我喜欢」，失败回滚并提示
                            if (favoriteToNetease && neteaseLoggedIn && NeteaseApi.isNeteasePath(song.filePath)) {
                                val sid = NeteaseApi.neteaseSongIdOf(song.filePath) ?: 0L
                                if (sid <= 0L) {
                                    android.widget.Toast.makeText(context, "无法识别该网易云歌曲", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerStage
                                }
                                if (sid in neteaseLikePending) {
                                    android.widget.Toast.makeText(context, "正在同步，请稍候", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerStage
                                }
                                val target = !isCurrentSongFavorite
                                isCurrentSongFavorite = target
                                scope.launch(Dispatchers.IO) {
                                    val result = NeteaseLibrary.setLiked(context, neteaseAuthState.uid, sid, target)
                                    result.onSuccess {
                                        // “同步到本地收藏”开启时额外镜像一份到本地收藏（默认关闭）
                                        if (favoriteSyncLocal) {
                                            val entity = com.example.lxmusic.CollectedSongEntity(
                                                filePath = song.filePath,
                                                title = song.title,
                                                artist = song.artist,
                                                albumArtUri = song.albumArtUri,
                                                duration = song.duration,
                                                hash = "",
                                                audioId = 0,
                                                albumId = song.albumId,
                                                mixsongid = song.mixsongid
                                            )
                                            if (target) collectionDao.insertCollectedSong(entity)
                                            else collectionDao.deleteCollectedSong(entity.filePath)
                                        }
                                        withContext(Dispatchers.Main) {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (target) "已添加到喜欢（网易云）" else "已取消喜欢（网易云）",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }.onFailure { e ->
                                        withContext(Dispatchers.Main) {
                                            isCurrentSongFavorite = !target
                                            android.widget.Toast.makeText(
                                                context,
                                                "同步网易云失败，已恢复原状态：${e.message ?: "网络错误"}",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                                return@PlayerStage
                            }
                            // 酷狗官方模式：点击立即变红，后台同步官方「喜欢」歌单，失败回滚并提示
                            if (favoriteToKugou && !song.filePath.contains("://") && !song.filePath.startsWith("/") &&
                                KuGouApi.token.isNotBlank() && kugouAuthUidNow > 0L) {
                                val hash = KuGouApi.normalizedHash(song.filePath)
                                if (hash.isBlank()) {
                                    android.widget.Toast.makeText(context, "无法识别该酷狗歌曲", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerStage
                                }
                                if (hash in kugouLikePending) {
                                    android.widget.Toast.makeText(context, "正在同步，请稍候", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerStage
                                }
                                val target = !isCurrentSongFavorite
                                isCurrentSongFavorite = target
                                scope.launch(Dispatchers.IO) {
                                    val result = com.example.lxmusic.data.kugou.KuGouLibrary.setLiked(context, kugouAuthUidNow, song, target)
                                    result.onSuccess {
                                        if (favoriteSyncLocal) {
                                            val entity = com.example.lxmusic.CollectedSongEntity(
                                                filePath = song.filePath,
                                                title = song.title,
                                                artist = song.artist,
                                                albumArtUri = song.albumArtUri,
                                                duration = song.duration,
                                                hash = song.filePath.substringBefore("|"),
                                                audioId = song.filePath.substringAfter("|", "0").toLongOrNull() ?: 0L,
                                                albumId = song.albumId,
                                                mixsongid = song.mixsongid
                                            )
                                            if (target) collectionDao.insertCollectedSong(entity)
                                            else collectionDao.deleteCollectedSong(entity.filePath)
                                        }
                                        withContext(Dispatchers.Main) {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (target) "已添加到喜欢（酷狗）" else "已取消喜欢（酷狗）",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }.onFailure { e ->
                                        withContext(Dispatchers.Main) {
                                            isCurrentSongFavorite = !target
                                            android.widget.Toast.makeText(
                                                context,
                                                "同步酷狗失败，已恢复原状态：${e.message ?: "网络错误"}",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                                return@PlayerStage
                            }
                            // QQ 音乐官方模式：点击立即变红，后台同步官方「我喜欢」，失败回滚并提示
                            if (favoriteToQq && qqLoggedIn && song.filePath.startsWith("tx://")) {
                                val mid = com.example.lxmusic.data.qq.QqDirectClient.midOfPath(song.filePath)
                                if (mid.isBlank()) {
                                    android.widget.Toast.makeText(context, "无法识别该 QQ 音乐歌曲", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerStage
                                }
                                if (mid in qqLikePendingMids) {
                                    android.widget.Toast.makeText(context, "正在同步，请稍候", android.widget.Toast.LENGTH_SHORT).show()
                                    return@PlayerStage
                                }
                                val target = !isCurrentSongFavorite
                                isCurrentSongFavorite = target
                                scope.launch(Dispatchers.IO) {
                                    val result = com.example.lxmusic.data.qq.QqLibrary.setLiked(context, song, target)
                                    result.onSuccess {
                                        if (favoriteSyncLocal) {
                                            val entity = com.example.lxmusic.CollectedSongEntity(
                                                filePath = song.filePath,
                                                title = song.title,
                                                artist = song.artist,
                                                albumArtUri = song.albumArtUri,
                                                duration = song.duration,
                                                hash = "",
                                                audioId = 0,
                                                albumId = song.albumId,
                                                mixsongid = song.mixsongid
                                            )
                                            if (target) collectionDao.insertCollectedSong(entity)
                                            else collectionDao.deleteCollectedSong(entity.filePath)
                                        }
                                        withContext(Dispatchers.Main) {
                                            android.widget.Toast.makeText(
                                                context,
                                                if (target) "已添加到喜欢（QQ音乐）" else "已取消喜欢（QQ音乐）",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }.onFailure { e ->
                                        withContext(Dispatchers.Main) {
                                            isCurrentSongFavorite = !target
                                            android.widget.Toast.makeText(
                                                context,
                                                "同步 QQ 音乐失败，已恢复原状态：${e.message ?: "网络错误"}",
                                                android.widget.Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                                return@PlayerStage
                            }
                            scope.launch(Dispatchers.IO) {
                                val isSchemeSong = song.filePath.contains("://")
                                val isLocalFile = song.filePath.startsWith("/")
                                val parts = song.filePath.split("|")
                                val hash = if (isSchemeSong || isLocalFile) "" else parts.getOrElse(0) { "" }
                                val audioId = if (isSchemeSong || isLocalFile) 0L else parts.getOrElse(1) { "0" }.toLongOrNull() ?: 0L
                                if (!isSchemeSong && !isLocalFile && hash.isBlank()) return@launch
                                val key = if (isSchemeSong || isLocalFile) song.filePath else "${hash}|${audioId}"
                                if (isCurrentSongFavorite) {
                                    collectionDao.deleteCollectedSong(key)
                                    // 兼容旧版本把本地文件存成 "/path|0" 的记录
                                    if (isLocalFile) collectionDao.deleteCollectedSong("$key|0")
                                    withContext(Dispatchers.Main) { isCurrentSongFavorite = false }
                                } else {
                                    val entity = com.example.lxmusic.CollectedSongEntity(
                                        filePath = key,
                                        title = song.title,
                                        artist = song.artist,
                                        albumArtUri = song.albumArtUri,
                                        duration = song.duration,
                                        hash = hash,
                                        audioId = audioId,
                                        albumId = song.albumId,
                                        mixsongid = song.mixsongid
                                    )
                                    collectionDao.insertCollectedSong(entity)
                                    withContext(Dispatchers.Main) { isCurrentSongFavorite = true }
                                }
                            }
                        },
                        // 传读取提供器：PlayerStage 内只在 graphicsLayer 里调用，
                        // 旋转动画不再以 60fps 重组整页
                        rotationAngle = { rotationAngle.value },
                        isRoundAlbum = playerRoundAlbum,
                        isRotating = playerRotate,
                        isVinylStyle = playerVinylStyle && playerRoundAlbum,
                        isVinylPointer = playerVinylPointer && playerRoundAlbum,
                        isVinylBase = playerVinylBase && playerRoundAlbum,
                        songIndex = currentSongIndex,
                        queueSize = currentSongList.size.coerceAtLeast(1),
                        playerDynamicBg = playerDynamicBg,
                        playerBgEnhance = playerBgEnhance,
                        playerHyperBg = playerHyperBg,
                        playerFluidAmbientBg = playerFluidAmbientBg,
                        playerMeshBg = playerMeshBg,
                        playerCoverBlurBg = playerCoverBlurBg,
                        playerLyricsWordEffect = playerLyricsWordEffect,
                        playerMeiloxLyrics = playerMeiloxLyrics,
                        translatedLyrics = currentTranslationEntries,
                        playerWaveformSlider = playerWaveformSlider,
                        playerLyricsSeekPreview = playerLyricsSeekPreview,
                        playerLyricBlur = playerLyricBlur,
                        playerLyricBlurAmount = playerLyricBlurAmount,
                        playerTapCoverToLyrics = playerTapCoverToLyrics,
                        playerMinimalistControls = playerMinimalistControls,
                        playerShowTopFavorite = playerShowTopFavorite,
                        playerLyricsHideControls = playerLyricsHideControls,
                        onPlayerLyricsHideControlsChange = { enabled ->
                            playerLyricsHideControls = enabled
                            settingsRepository.lyricsHideControls = enabled
                        },
                        lyricFontSize = playerLyricFontSize,
                        onLyricFontSizeChange = { value ->
                            playerLyricFontSize = value
                        },
                        onLyricFontSizePersist = { value ->
                            settingsRepository.playerLyricFontSize = value
                        },
                        lyricFontWeight = playerLyricFontWeight,
                        onLyricFontWeightChange = { value ->
                            playerLyricFontWeight = value
                        },
                        onLyricFontWeightPersist = { value ->
                            settingsRepository.playerLyricFontWeight = value
                        },
                        lyricAlignment = playerLyricAlignment,
                        onLyricAlignmentChange = { value ->
                            playerLyricAlignment = value
                            settingsRepository.playerLyricAlignment = value
                        },
                        coverLyricFontSize = playerCoverLyricFontSize,
                        onCoverLyricFontSizeChange = { value ->
                            playerCoverLyricFontSize = value
                        },
                        onCoverLyricFontSizePersist = { value ->
                            settingsRepository.playerCoverLyricFontSize = value
                        },
                        coverLyricFontWeight = playerCoverLyricFontWeight,
                        onCoverLyricFontWeightChange = { value ->
                            playerCoverLyricFontWeight = value
                        },
                        onCoverLyricFontWeightPersist = { value ->
                            settingsRepository.playerCoverLyricFontWeight = value
                        },
                        coverLyricAlignment = playerCoverLyricAlignment,
                        onCoverLyricAlignmentChange = { value ->
                            playerCoverLyricAlignment = value
                            settingsRepository.playerCoverLyricAlignment = value
                        },
                        lyricsText = currentLyricsText,
                        backdrop = {
                        PlayerBackdrop(
                            backgroundColor = MaterialTheme.colorScheme.background,
                            primaryColor = MaterialTheme.colorScheme.primary,
                            secondaryColor = MaterialTheme.colorScheme.secondary,
                            tertiaryColor = MaterialTheme.colorScheme.tertiary,
                            coverModel = albumModel,
                            dynamicBackground = playerDynamicBg,
                            backgroundEnhance = playerBgEnhance,
                            playerHyperBg = playerHyperBg,
                            playerFluidAmbientBg = playerFluidAmbientBg,
                            playerMeshBg = playerMeshBg,
                            // 胶囊展开期间先不挂 GL 网格，动画落地后再交叉淡入
                            heavyEffectsReady = heavyEffectsReady,
                            meshFlowSpeed = meshFlowSpeed,
                            meshRenderScale = meshRenderScale,
                            meshSensitivity = meshSensitivity,
                            meshSubdivision = meshSubdivision,
                            meshStaticMode = meshStaticMode,
                            meshAnimation = meshAnimation,
                            playerAudioReactive = playerAudioReactive,
                            hyperClipTopProvider = { hyperClipTopPx.floatValue },
                            playerCoverBlurBg = playerCoverBlurBg,
                            playerCoverBlurAmount = playerCoverBlurAmount,
                            playerCoverBlurDarken = playerCoverBlurDarken,
                            playerBgOpacity = playerBgOpacity,
                            playerBlur = playerBlur,
                            // 传读取提供器而不是 .value：组合期读取会让 60fps 旋转动画
                            // 重组整个舞台层（PlayerBackdrop + 2000 行 PlayerStage 每帧重执行）
                            rotationAngle = { rotationAngle.value },
                            playing = isPlaying,
                            bgPainter = bgPainter,
                            wallpaperBlur = bgBlur,
                            albumPainter = albumPainter,
                            modifier = Modifier.fillMaxSize()
                        )
                        },
                )
            }
        }
        }
        }

        // 收起动画进行中：播放条区域盖一层「按下立即反向」的透明热区（对齐 CurrentMusicX）。
        // 否则收缩中的页面会先吃掉这次点击，用户必须等收起动画结束再点第二次才能重新打开。
        val reopenEntry = playerEntryBounds
        if (!showPlayerPage && playerMorph.mounted && reopenEntry != null) {
            Box(
                modifier = Modifier
                    .offset { IntOffset(reopenEntry.left.roundToInt(), reopenEntry.top.roundToInt()) }
                    .requiredSize(
                        with(density) { reopenEntry.width.toDp() },
                        with(density) { reopenEntry.height.toDp() }
                    )
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                                .consume()
                            // 在 DOWN 阶段就反向，不等抬手：此时被点击的图层可能已经随动画移除
                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                expandPlayer()
                            }
                        }
                    }
            )
        }

        // ===== 播放器菜单弹出的独立页面（声音设置 / 均衡器）：覆盖播放器，返回键先关页面 =====
        // ⚠️ 必须比播放器 overlay 的 zIndex(2f) 更高：这两个页面是根 Box 的兄弟节点，
        // 播放器那层带 zIndex(2f)，同层兄弟按 zIndex 排序绘制 —— 用默认 0 会被播放器整层盖住
        //（表现为「点了没反应、返回要按两下」：页面其实开着，只是看不见）。
        // 进场/退场：从下方轻轻推上来 + 淡入（直接闪出整页太生硬）。
        // AnimatedVisibility 的内容在退场动画期间仍需存在，所以用 page 记住最后一次打开的页面。
        androidx.compose.animation.AnimatedVisibility(
            visible = showEqualizerPage || showSoundSettingsPage,
            modifier = Modifier.fillMaxSize().zIndex(3f),
            enter = androidx.compose.animation.slideInVertically(
                animationSpec = tween(280, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                initialOffsetY = { it / 9 }
            ) + fadeIn(tween(200)),
            exit = androidx.compose.animation.slideOutVertically(
                animationSpec = tween(220, easing = androidx.compose.animation.core.FastOutSlowInEasing),
                targetOffsetY = { it / 12 }
            ) + fadeOut(tween(150))
        ) {
            var page by remember { mutableStateOf(if (showEqualizerPage) "eq" else "sound") }
            if (showEqualizerPage) page = "eq"
            if (showSoundSettingsPage) page = "sound"
            Box(Modifier.fillMaxSize()) {
        if (page == "eq") {
            EqualizerPage(onBack = { showEqualizerPage = false })
        }
        if (page == "sound") {
            SoundSettingsPage(
                playerViewModel = playerViewModel,
                audioFormat = audioFormat,
                balance = playbackVolumeBalance,
                onBalanceChange = { value ->
                    playbackVolumeBalance = value
                    settingsRepository.playbackVolumeBalance = value
                    com.example.lxmusic.util.PlaybackVolumeBalanceState.update(value)
                },
                normalization = playbackVolumeNormalization,
                onNormalizationChange = { enabled ->
                    playbackVolumeNormalization = enabled
                    settingsRepository.playbackVolumeNormalization = enabled
                    com.example.lxmusic.util.PlaybackVolumeNormalizationState.updateEnabled(enabled)
                },
                highRes = playbackHighRes,
                onHighResChange = { enabled ->
                    playbackHighRes = enabled
                    settingsRepository.playbackHighRes = enabled
                },
                onBack = { showSoundSettingsPage = false }
            )
        }
            }
        }

        // 播放列表面板
        if (showPlaylistSheet && currentSong != null) {
            android.util.Log.d("LxMusic", "打开播放列表: currentSongList.size=${currentSongList.size}, currentSongIndex=$currentSongIndex")
            PlaylistSheet(
                songs = currentSongList,
                currentIndex = currentSongIndex,
                onSongClick = { index ->
                    android.util.Log.d("LxMusic", "PlaylistSheet onSongClick: index=$index, currentSongIndex=$currentSongIndex, listSize=${currentSongList.size}")
                    if (index != currentSongIndex) {
                        playerViewModel.seekToIndex(index)
                    }
                },
                onDismiss = { showPlaylistSheet = false },
                onReorder = { from, to ->
                    playerViewModel.moveItem(from, to)
                },
                onRemoveSong = { filePath ->
                    playerViewModel.removeItem(filePath)
                },
                onOpenShelf = {
                    // 先收起面板再开唱片墙，避免两层弹层叠着
                    showPlaylistSheet = false
                    showQueueShelf = true
                }
            )
        }

        // 播放队列的 CD 唱片墙：整条队列摆成唱片架，选中即在该队列里续播
        if (showQueueShelf && currentSongList.isNotEmpty()) {
            com.example.lxmusic.ui.shelf.RecordShelfDialog(
                songs = currentSongList,
                onPlaySong = { songs, index -> playerViewModel.playOnline(songs, index) },
                currentPlayingPath = currentSong?.filePath,
                onDismiss = { showQueueShelf = false },
                collectionKey = "播放队列",
                onCommit = { index, startPositionMs ->
                    playerViewModel.playQueueIndex(index, startPositionMs)
                }
            )
        }

        // 纯色主题（无壁纸）：底栏下方铺一层背景色渐变，滚动内容从底栏下柔和淡出。
        // 有壁纸时保持原来的玻璃观感，不加这层遮罩（两种状态互不影响）
        if (lxChrome.backdrop == com.example.lxmusic.ui.theme.LxBackdrop.Flat &&
            lxChrome.style == com.example.lxmusic.ui.theme.LxChromeStyle.Float &&
            showNavBar && !showPlayerPage
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, MaterialTheme.colorScheme.background)
                        )
                    )
            )
        }

        // 导航栏叠加在底部
        AnimatedVisibility(
            // 展开/收起动画期间保持组合：底栏要跟着进度被页面“推走”/“推回来”，
            // 而不是等动画结束才整体弹出（两边主题一致）
            visible = selectedTab in topLevelTabs && (!showPlayerPage || revealBusy) && showRankDetail == null &&
                showPublicPlaylist == null && showPublicAlbum == null && !showLoginPage && !showNeteaseLoginPage && !showQqLoginPage,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { bottomBarHeightPx = it.height },
            enter = slideInVertically(initialOffsetY = { it }, animationSpec = tween(280)) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }, animationSpec = tween(200)) + fadeOut(tween(150))
        ) {
            // 跟手展开时底栏整体滑出屏幕（底栏绘制在播放页之上，必须完整移出，
            // 否则会浮在播放页上）；收起时同一进度反向滑回。
            // progress 在 draw 阶段读取动画值（不触发组合重组）
            Box(
                // 展开/收起：只做 alpha 交叉淡出（不做位移）。
                // 卡片从底栏矩形长出来，两者同一矩形，所以淡出即“底栏变成卡片”
                modifier = Modifier.graphicsLayer {
                    alpha = (1f - revealProgress() / .14f).coerceIn(0f, 1f)
                }
            ) {
                FloatingBottomBar(
                    selectedTabIndex = selectedTab,
                    onTabSelected = { index -> selectedTab = index },
                    tabs = bottomTabs,
                    blurEnabled = blurNavBar,
                    isFloating = floatingBottomBar,
                    // 展开/收起期间不再关掉液态玻璃：采样层（layerBackdrop）里只有 Scaffold 内容，
                    // 播放器 overlay 是它的兄弟节点、根本不参与采样。
                    // 之前置空 backdrop 会让底栏在点击播放条那一瞬间「换一种材质」再换回来 —— 就是闪烁。
                    liquidGlass = liquidGlass,
                    indicatorEnabled = settingsRepository.bottomBarIndicator,
                    indicatorScaleEnabled = settingsRepository.bottomBarIndicatorScale,
                    hasCustomWallpaper = backgroundImageUri != null,
                    backdrop = glassBackdrop,
                    navBarOpacity = if (floatingBottomBar) floatingBarOpacity else navBarOpacity,
                    followThemeColor = followThemeColor,
                    playerBarWhiteBlend = playerBarWhiteBlend,
                    bottomBarHeightScale = bottomBarHeightScale,
                    currentSong = if (selectedTab !in listOf(12, 15, 17) && !isSelectionModeActive) currentSong else null,
                    isPlaying = isPlaying,
                    progress = playerViewModel.progress,
                    onPlayPause = { playerViewModel.playPause() },
                    onNext = { playNext() },
                    onPlayerClick = {
                        scope.launch {
                            // 从播放条顶部起升（两套主题各自的播放条矩形）
                            expandPlayer(playerEntryTop())
                        }
                    },
                    // 悬浮胶囊的上拉跟手：与原生主题的 MiniPlayerBar 共用同一套逻辑
                    onPlayerVerticalDragStart = revealDragStart,
                    onPlayerVerticalDrag = revealDrag,
                    onPlayerVerticalDragEnd = revealDragEnd,
                    onPlayerVerticalDragCancel = revealDragCancel,
                    onPlayerBounds = { rect ->
                        // 同上：只接受静止态采样，避免被底栏自身的滑出/滑回位移动画污染
                        if (!revealBusy && !showPlayerPage) capsuleBounds = rect
                    },
                    onPlayerCoverBounds = { rect ->
                        if (!revealBusy && !showPlayerPage) capsuleCoverBounds = rect
                    },
                    playerCoverAlpha = { if (revealBusy && coverFlightReady) 0f else 1f }
                )
            }
        }

        // 全屏圆形波纹主题揭示过渡（对齐 NeriPlayer）
        val revealOrigin = themeRevealOrigin
        val revealFallback = themeRevealFallbackColor
        if (revealOrigin != null && revealFallback != null) {
            ThemeRevealOverlay(
                snapshot = themeRevealSnapshot,
                fallbackColor = revealFallback,
                originInWindow = revealOrigin,
                startRadiusPx = themeRevealStartRadius,
                durationMillis = 680,
                onFinished = {
                    themeRevealSnapshot = null
                    themeRevealOrigin = null
                    themeRevealFallbackColor = null
                    isThemeRevealing = false
                }
            )
        }

        // 应用启动自动检测到的新版本弹窗
        launchUpdateInfo?.let { info ->
            AppUpdateDialog(
                updateInfo = info,
                onDismiss = { launchUpdateInfo = null },
                onIgnoreVersion = {
                    UpdateChecker.setVersionIgnored(context, info.versionName)
                    Toast.makeText(context, "已忽略 v${info.versionName} 版本提示", Toast.LENGTH_SHORT).show()
                }
            )
        }
    }
    }
}