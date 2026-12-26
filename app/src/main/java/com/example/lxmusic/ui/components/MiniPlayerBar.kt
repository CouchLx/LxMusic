package com.example.lxmusic.ui.components
import com.example.lxmusic.ui.design.lxClickable

import com.example.lxmusic.ui.icons.LxIcons

import android.net.Uri
import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.lxmusic.ui.animation.LocalSharedCoverFlight
import com.example.lxmusic.ui.animation.sharedCoverSource
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import coil.compose.rememberAsyncImagePainter
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.PlayerProgress
import com.example.lxmusic.R
import com.example.lxmusic.ui.effect.LiquidGlassTokens
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 重写的播放条组件 - 简化实现，彻底解决低透明度下的视觉问题
 * 新增：进度条、上滑展开播放器、喜欢按钮
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MiniPlayerBar(
    song: SongInfo,
    isPlaying: Boolean,
    progress: StateFlow<PlayerProgress> = MutableStateFlow(PlayerProgress()),
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit = {},
    onClick: () -> Unit = {},
    onMenuClick: () -> Unit = {},
    // 纵向跟手拖动（上滑展开播放器）：开始/每帧位移(上滑为负)/结束/取消
    onVerticalDragStart: () -> Unit = {},
    onVerticalDrag: (Float) -> Unit = {},
    onVerticalDragEnd: () -> Unit = {},
    onVerticalDragCancel: () -> Unit = {},
    bottomPadding: Dp = 120.dp,
    isFloatingBottomBar: Boolean = false,
    followThemeColor: Boolean = false,
    playerBarOpacity: Float = 1f,
    playerBarWhiteBlend: Float = 0.8f,
    liquidGlass: Boolean = false,
    // 原生主题下液态玻璃播放条会出显示 bug：降级成「毛玻璃」（只模糊、不做透镜折射）。
    // 由调用方按主题传入；现代主题仍走液态玻璃。其它组件/布局完全不受影响。
    frostedGlass: Boolean = false,
    // 有自定义壁纸才启用玻璃；纯色主题改用实色播放条，避免糊成灰块
    hasCustomWallpaper: Boolean = false,
    backdrop: Backdrop? = null,
    // 上报播放条本体（不含底部留白）在根坐标系中的矩形（px）：
    // 播放页从这里长出来；只读测量，不影响任何视觉
    onBoundsChanged: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    // 上报封面矩形（px，根坐标）：展开时封面从这里飞向播放页
    onCoverBounds: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    // 飞行期间隐藏真实封面（由飞行的封面接管），1=正常显示
    coverAlpha: () -> Float = { 1f },
    // 上报歌名/副标题文字矩形（px，根坐标）：展开时文字从条上飞到播放页顶栏
    onTitleTextBounds: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    onSubtitleTextBounds: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val progressState by progress.collectAsState()
    val currentPosition = progressState.positionMs
    val totalDuration = progressState.durationMs
    val scope = rememberCoroutineScope()
    // 横滑跟手位移（歌名信息跟手平移；0 = 归位）
    val dragOffset = remember { Animatable(0f) }
    // 切换触发距离（跟手位移超过该值，松手即切换）
    val switchThresholdPx = with(LocalDensity.current) { 48.dp.toPx() }
    // 速度阈值统一用 dp/s，避免不同屏幕密度下手感飘/太灵敏
    val switchVelocityThresholdPx = with(LocalDensity.current) { 600.dp.toPx() }
    // 横滑速度追踪：轻快滑动（位移小但速度快）也能触发切换
    val swipeVelocityTracker = remember { VelocityTracker() }
    // 拖动方向（-1=下一首左滑，1=上一首右滑，0=无）；derivedStateOf 只在方向变化时触发重组
    val dragDirection by remember {
        derivedStateOf {
            when {
                dragOffset.value < -1f -> -1
                dragOffset.value > 1f -> 1
                else -> 0
            }
        }
    }

    // 尺寸配置（自适应缩放已统一由主题的 Density 承担，这里全部用固定 dp）
    // 原生主题（非悬浮）：对齐 Neri 风格（顶部圆角 20dp、封面 40dp、无阴影）
    // 现代化主题（悬浮）：保持原有胶囊样式
    val cornerRadius = if (isFloatingBottomBar) 32.dp else 20.dp
    // 悬浮模式阴影：减小高度 + 半透明柔和色，避免突兀的纯黑阴影
    val shadowElevation = if (isFloatingBottomBar) 3.dp else 0.dp
    val albumCornerRadius = if (isFloatingBottomBar) 10.dp else 8.dp
    // 形状：悬浮=全圆角胶囊；原生=仅顶部圆角（贴底卡片）
    val barShape = if (isFloatingBottomBar) {
        RoundedCornerShape(cornerRadius)
    } else {
        RoundedCornerShape(topStart = cornerRadius, topEnd = cornerRadius)
    }
    // 内容颜色：原生主题用 onSecondaryContainer（对齐 Neri）
    val titleColor = if (isFloatingBottomBar) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }
    val artistColor = if (isFloatingBottomBar) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
    }

    // ===== NeriPlayer 共享封面飞行：源端 =====
    // 容器矩形 + 胶囊底色给 morph 当起点；封面用位图单独飞（缩放时仍然清晰）
    val coverFlightState = LocalSharedCoverFlight.current
    // 封面模型统一走 resolveCoverModel()：blank albumArtUri 不再被当成 Uri.EMPTY/File("netease://...")，
    // 且按 filePath 重置飞行位图，避免上一首的封面在切歌瞬间被当成新歌封面使用。
    val flightModel: Any? = remember(song.filePath, song.albumArtUri) {
        song.resolveCoverModel()
    }
    var flightBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(song.filePath, flightModel) {
        flightBitmap = null
        val model = flightModel ?: return@LaunchedEffect
        val request = ImageRequest.Builder(context)
            .data(model).size(800).allowHardware(false).build()
        val result = context.imageLoader.execute(request)
        flightBitmap = (result as? SuccessResult)?.drawable?.toBitmap()?.asImageBitmap()
    }

    // 间距保持固定（不随屏幕变化）
    val horizontalPadding = 14.dp
    val verticalPadding = if (isFloatingBottomBar) 4.dp else 8.dp

    // 背景色计算：直接使用 MaterialTheme.colorScheme.secondaryContainer，随主题/专辑封面实时变色
    val barOpacity = playerBarOpacity.coerceIn(0f, 1f)
    val backgroundColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = barOpacity)

    // 进度计算
    val progress = if (totalDuration > 0) {
        (currentPosition.toFloat() / totalDuration.toFloat()).coerceIn(0f, 1f)
    } else 0f

    // 主题色
    val primaryColor = MaterialTheme.colorScheme.primary

    // 液态玻璃：开启且背景层可用时启用（与导航栏保持一致的苹果风格）
    val isDarkTheme = isSystemInDarkTheme()
    // 不再要求必须有自定义壁纸：纯色主题下也要有玻璃质感，否则开关看起来像没生效
    val glassActive = liquidGlass && backdrop != null
    // 毛玻璃降级（原生主题）：只模糊背板，不做透镜折射
    val frostedActive = !glassActive && frostedGlass && backdrop != null
    // 玻璃容器色：与悬浮底栏/胶囊同一套表面洗色（0.4 档）；0.24 太薄，边光一提亮就发灰
    val glassContainerColor = LiquidGlassTokens.surfaceColor(
        base = MaterialTheme.colorScheme.surfaceContainer,
        isDark = isDarkTheme,
        opacity = barOpacity
    )

    // 适配后的底部间距：直接使用调用方传入的实测值（已在 MainActivity 统一处理缩放）
    val adaptedBottomPadding = bottomPadding

    Box(
        modifier = modifier
            .then(
                if (isFloatingBottomBar) {
                    Modifier.fillMaxWidth()
                } else {
                    Modifier.fillMaxWidth()
                }
            )
            .navigationBarsPadding()
            .padding(
                start = if (isFloatingBottomBar) 16.dp else 6.dp,
                end = if (isFloatingBottomBar) 16.dp else 6.dp,
                bottom = if (adaptedBottomPadding == 0.dp && isFloatingBottomBar) 8.dp else adaptedBottomPadding
            )
            .onGloballyPositioned { coordinates ->
                // morph 以这里为起点：卡片从播放条这张"牌"长到全屏
                if (coordinates.isAttached) {
                    coverFlightState?.reportMiniPlayerContainer(coordinates.boundsInWindow())
                }
            }
    ) {
        SideEffect { coverFlightState?.miniPlayerContainerColor = backgroundColor }
        // 主容器 - 使用 Box 包裹，进度条绝对贴在最底部，没有任何底部空隙/白边
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isFloatingBottomBar) 64.dp else 58.dp)
                .onGloballyPositioned { coordinates ->
                    onBoundsChanged(
                        if (coordinates.isAttached) coordinates.boundsInRoot() else null
                    )
                }
                .then(
                    if (glassActive) {
                        // 液态玻璃：鲜明度 + 2dp 轻模糊 + 边缘折射（带色散）+ 细边光 + 内侧暗边
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { barShape },
                            effects = {
                                vibrancy()
                                blur(LiquidGlassTokens.SurfaceBlur.toPx())
                                lens(
                                    LiquidGlassTokens.ShellLensHeight.toPx(),
                                    LiquidGlassTokens.ShellLensAmount.toPx()
                                )
                            },
                            highlight = {
                                Highlight.Default.copy(
                                    width = LiquidGlassTokens.HighlightWidth,
                                    alpha = LiquidGlassTokens.highlightAlpha(isDarkTheme)
                                )
                            },
                            shadow = {
                                Shadow.Default.copy(color = LiquidGlassTokens.shadowColor(isDarkTheme))
                            },
                            innerShadow = {
                                InnerShadow(
                                    radius = LiquidGlassTokens.InnerShadowRadius,
                                    alpha = LiquidGlassTokens.innerShadowAlpha(isDarkTheme),
                                    color = Color.Black
                                )
                            },
                            onDrawSurface = {
                                drawRect(glassContainerColor)
                                drawRect(LiquidGlassTokens.tintWash(primaryColor, isDarkTheme))
                            }
                        )
                    } else if (frostedActive) {
                        // 毛玻璃降级（原生主题）：背板模糊 + 半透明表面，不做透镜折射
                        Modifier.drawBackdrop(
                            backdrop = backdrop,
                            shape = { barShape },
                            effects = {
                                blur(18.dp.toPx())
                            },
                            highlight = {
                                Highlight.Default.copy(
                                    alpha = if (isDarkTheme) 0.10f else 0.16f
                                )
                            },
                            shadow = {
                                Shadow.Default.copy(
                                    color = Color.Black.copy(if (isDarkTheme) 0.12f else 0.06f)
                                )
                            },
                            onDrawSurface = {
                                drawRect(glassContainerColor)
                                // 轻微跟随主题色（只是一点点染色，不改变磨砂观感）
                                drawRect(
                                    primaryColor.copy(
                                        alpha = if (isDarkTheme) 0.08f else 0.05f
                                    )
                                )
                            }
                        )
                    } else {
                        Modifier
                            .shadow(
                                elevation = shadowElevation,
                                shape = barShape,
                                clip = false,
                                // 柔和阴影色（半透明黑），避免突兀的纯黑阴影
                                ambientColor = Color.Black.copy(alpha = 0.18f),
                                spotColor = Color.Black.copy(alpha = 0.22f)
                            )
                            .clip(barShape)
                            .drawBehind {
                                drawRect(backgroundColor)
                            }
                    }
                )
                // 统一手势 + 方向锁定：横滑（切歌）与上拉（展开）互不误触。
                // 累计位移超过 touchSlop 时按 |dx| vs |dy| 锁定方向，锁定后只分发该轴，
                // 斜向滑动的另一方向分量被丢弃
                .pointerInput(Unit) {
                    // 从按下点就累计位移并做方向锁定：
                    // 不再等 detectDragGestures 吃掉一层 touchSlop 才锁轴，起手更跟手；
                    // 只有某一轴明显占优（>= 另一轴 1.15 倍）才接管，斜向不误触。
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        swipeVelocityTracker.resetTracking()
                        swipeVelocityTracker.addPosition(down.uptimeMillis, down.position)
                        var lockedAxis = 0  // 0=未锁定, 1=水平, 2=垂直
                        var lastY = down.position.y
                        var dragAccumulated = 0f
                        var ended = false

                        fun animateBack() {
                            scope.launch {
                                dragOffset.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                        }

                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                swipeVelocityTracker.addPosition(change.uptimeMillis, change.position)
                                if (!change.pressed) {
                                    ended = true
                                    when (lockedAxis) {
                                        1 -> {
                                            // 水平结束：切歌判定（位移阈值或轻快速度）
                                            val current = dragOffset.value
                                            val velocityX = swipeVelocityTracker.calculateVelocity().x
                                            val shouldSwitch =
                                                abs(current) > switchThresholdPx * 0.65f ||
                                                    abs(velocityX) > switchVelocityThresholdPx
                                            if (shouldSwitch) {
                                                context.performHapticFeedback(HapticFeedbackEffect.Click)
                                                if (current < 0) onNext() else onPrevious()
                                            }
                                            animateBack()
                                        }
                                        2 -> onVerticalDragEnd()
                                    }
                                    break
                                }
                                if (lockedAxis == 0) {
                                    if (change.isConsumed) break
                                    val totalX = change.position.x - down.position.x
                                    val totalY = change.position.y - down.position.y
                                    lastY = change.position.y
                                    val absX = abs(totalX)
                                    val absY = abs(totalY)
                                    val slop = viewConfiguration.touchSlop
                                    if (absX <= slop && absY <= slop) continue
                                    when {
                                        absX >= absY * 1.15f -> {
                                            // 水平锁定：跟手切换歌曲
                                            lockedAxis = 1
                                            dragAccumulated = 0f
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                dragOffset.stop()
                                            }
                                            dragAccumulated = totalX
                                            scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                                dragOffset.snapTo(dragAccumulated)
                                            }
                                            change.consume()
                                        }
                                        absY >= absX * 1.15f -> {
                                            // 垂直锁定：上拉展开
                                            lockedAxis = 2
                                            onVerticalDragStart()
                                            onVerticalDrag(totalY)
                                            change.consume()
                                        }
                                        else -> {
                                            // 接近 45° 斜向：继续观察，不抢轴
                                        }
                                    }
                                } else if (lockedAxis == 1) {
                                    change.consume()
                                    dragAccumulated = change.position.x - down.position.x
                                    // 跟手：立即更新歌名位移（UNDISPATCHED，无动画延迟）
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) {
                                        dragOffset.snapTo(dragAccumulated)
                                    }
                                } else {
                                    change.consume()
                                    val dy = change.position.y - lastY
                                    lastY = change.position.y
                                    onVerticalDrag(dy)
                                }
                            }
                        } finally {
                            if (!ended) {
                                when (lockedAxis) {
                                    1 -> animateBack()
                                    2 -> onVerticalDragCancel()
                                }
                            }
                        }
                    }
                }
                .lxClickable(
                    indication = null,
                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                ) { onClick() }
        ) {
            // 内容区域
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = if (isFloatingBottomBar) 10.dp else 12.dp,
                        end = if (isFloatingBottomBar) 10.dp else 12.dp,
                        top = 4.dp,
                        bottom = 4.dp
                    ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 专辑封面：切歌时自然淡入淡出刷新（不滑动，渐变过渡）
                // 展开动画期间真实封面让位给飞行层（对齐 CurrentMusicX 的共享元素）
                Box(
                    modifier = Modifier
                        .onGloballyPositioned { coordinates ->
                            onCoverBounds(
                                if (coordinates.isAttached) coordinates.boundsInRoot() else null
                            )
                        }
                        .sharedCoverSource(
                            cornerRadius = if (isFloatingBottomBar) 12.dp else 8.dp,
                            bitmap = flightBitmap
                        )
                        .graphicsLayer { alpha = coverAlpha() }
                ) {
                    // 直接跟随单一 song 状态渲染（不再做跨歌曲淡入淡出）：封面、歌名、歌手、
                    // 播放状态必须同一帧切换，避免过渡动画里出现「旧封面 + 新文字 / 半新半旧」。
                    AlbumCoverSimple(
                        filePath = song.filePath,
                        albumArtUri = song.albumArtUri,
                        size = if (isFloatingBottomBar) 48.dp else 40.dp,
                        cornerRadius = if (isFloatingBottomBar) 12.dp else 8.dp
                    )
                }

                Spacer(modifier = Modifier.width(LxSpacing.m))

                // 中间"卡片窗口"：歌名/歌手居中对齐，左右滑动时歌名被推挤出视野，下一首/上一首文本跟手推入
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clipToBounds(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val currentDrag = dragOffset.value

                    // 右滑时：从左侧推入"上一首"
                    Text(
                        text = "上一首",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = primaryColor,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .graphicsLayer {
                                translationX = -switchThresholdPx + currentDrag
                                alpha = if (currentDrag > 0f) {
                                    (currentDrag / (switchThresholdPx * 0.6f)).coerceIn(0f, 1f)
                                } else 0f
                            }
                    )

                    // 歌名/歌手信息：垂直居中，跟手平移被推挤出视野；与封面同帧直接切换
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .graphicsLayer {
                                translationX = currentDrag
                                alpha = coverAlpha()
                            },
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = song.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (isFloatingBottomBar) 14.5.sp else 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 18.sp
                            ),
                            color = titleColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.onGloballyPositioned { c ->
                                onTitleTextBounds(if (c.isAttached) c.boundsInRoot() else null)
                            }
                        )
                        Spacer(modifier = Modifier.height(LxSpacing.xxs))
                        Text(
                            text = song.artist,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.sp,
                                lineHeight = 15.sp
                            ),
                            color = artistColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.onGloballyPositioned { c ->
                                onSubtitleTextBounds(if (c.isAttached) c.boundsInRoot() else null)
                            }
                        )
                    }

                    // 左滑时：从右侧推入"下一首"
                    Text(
                        text = "下一首",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = primaryColor,
                        maxLines = 1,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .graphicsLayer {
                                translationX = switchThresholdPx + currentDrag
                                alpha = if (currentDrag < 0f) {
                                    (abs(currentDrag) / (switchThresholdPx * 0.6f)).coerceIn(0f, 1f)
                                } else 0f
                            }
                    )
                }

                // 播放/暂停按钮
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .lxClickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            context.performHapticFeedback(HapticFeedbackEffect.Click)
                            onPlayPause()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) LxIcons.Pause else LxIcons.PlayArrow,
                        contentDescription = if (isPlaying) stringResource(R.string.action_pause) else stringResource(R.string.action_play),
                        modifier = Modifier.size(26.dp),
                        tint = titleColor
                    )
                }

                // 更多/播放列表按钮
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .lxClickable(
                            indication = null,
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                        ) {
                            context.performHapticFeedback(HapticFeedbackEffect.Click)
                            onMenuClick()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = LxIcons.Menu,
                        contentDescription = stringResource(R.string.action_more),
                        modifier = Modifier.size(22.dp),
                        tint = titleColor
                    )
                }
            }

            // 进度条（绝对贴紧最底部边缘，裁切为胶囊圆角，无任何白边与间隙）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .height(2.5.dp)
                    .clip(barShape)
            ) {
                // 背景轨道
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.15f))
                )
                // 进度
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .background(primaryColor)
                )
            }
        }
    }
}

/**
 * 统一的封面加载模型：
 * - 本地封面路径 / file:// → File
 * - 网络 / content:// 等非空 URI → Uri
 * - 没有封面（blank）时，本地音频回退到音频文件本身；在线歌曲（netease:// 等）返回 null，
 *   避免把空串拼成 Uri.EMPTY、或把 "netease://id" 当成文件路径去加载（既加载失败，
 *   又可能在复用 painter 时把上一首的封面残留在播放条上）。
 */
internal fun resolveCoverModel(filePath: String, albumArtUri: String?): Any? {
    val cover = albumArtUri?.trim().orEmpty()
    return when {
        cover.startsWith("file://") -> File(cover.removePrefix("file://"))
        cover.startsWith("/") -> File(cover)
        cover.isNotBlank() -> Uri.parse(cover)
        filePath.startsWith("file://") -> File(filePath.removePrefix("file://"))
        filePath.startsWith("/") -> File(filePath)
        else -> null
    }
}

internal fun com.example.lxmusic.model.SongInfo.resolveCoverModel(): Any? =
    resolveCoverModel(filePath, albumArtUri)

/**
 * 迷你播放条封面图：加载失败或长时间停在未出图状态时自动重试（最多 [maxRetries] 次）。
 *
 * 切歌瞬间（尤其私人漫游整队替换首曲）封面请求可能被组合波动取消；只靠一次请求失败后
 * 不会自动重新发起，表现为播放条封面一直空白，直到切歌/换模式才恢复。这里按尝试次数
 * 重建 ImageRequest，配合调用方底层的占位图标兜底。
 */
@Composable
internal fun CoverImageWithRetry(
    model: Any,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    maxRetries: Int = 2,
) {
    val context = LocalContext.current
    var attempt by remember(model) { mutableIntStateOf(0) }
    val request = remember(model, attempt) {
        ImageRequest.Builder(context)
            .data(model)
            .crossfade(false)
            .build()
    }
    val painter = rememberAsyncImagePainter(model = request)
    val state = painter.state
    LaunchedEffect(state, attempt, model) {
        if (state is coil.compose.AsyncImagePainter.State.Error && attempt < maxRetries) {
            delay(600L * (attempt + 1))
            if (painter.state is coil.compose.AsyncImagePainter.State.Error) attempt++
        }
    }
    LaunchedEffect(model, attempt) {
        // 兜底：请求被取消/卡在 Empty/Loading 超过 3 秒也重新发起
        delay(3000L)
        if (attempt < maxRetries) {
            val s = painter.state
            if (s is coil.compose.AsyncImagePainter.State.Empty ||
                s is coil.compose.AsyncImagePainter.State.Loading
            ) {
                attempt++
            }
        }
    }
    Image(
        painter = painter,
        contentDescription = contentDescription,
        modifier = modifier,
        contentScale = contentScale,
    )
}

/**
 * 简化的专辑封面组件
 */
@Composable
private fun AlbumCoverSimple(
    filePath: String,
    albumArtUri: String? = null,
    size: Dp = 44.dp,
    cornerRadius: Dp = 10.dp
) {
    // 按歌曲身份重建 painter：同一 composition 槽位切歌时不会带着上一首的加载状态/旧图。
    key(filePath, albumArtUri) {
        val model: Any? = remember(filePath, albumArtUri) {
            resolveCoverModel(filePath, albumArtUri)
        }

        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
                .drawBehind {
                    drawRect(Color.Transparent)
                },
            contentAlignment = Alignment.Center
        ) {
            // 底层：音乐图标（无封面 / 加载中占位，绝不显示上一首的封面）
            Icon(
                imageVector = LxIcons.MusicNote,
                contentDescription = null,
                modifier = Modifier.size(24.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            // 上层：异步封面（仅在当前歌曲有封面模型时绘制）
            if (model != null) {
                CoverImageWithRetry(
                    model = model,
                    contentDescription = "专辑封面",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
    }
}
