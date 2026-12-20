package com.example.lxmusic.ui.components.bottombar

import com.example.lxmusic.ui.icons.LxIcons

import com.example.lxmusic.ui.design.LxChrome

import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.lxmusic.ui.animation.LocalSharedCoverFlight
import com.example.lxmusic.ui.animation.sharedCoverSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.lxmusic.PlayerProgress
import com.example.lxmusic.model.SongInfo
import com.example.lxmusic.ui.components.resolveCoverModel
import com.example.lxmusic.ui.effect.LiquidGlassTokens
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import kotlin.math.abs

@Composable
fun FloatingGlassPlayerCapsule(
    song: SongInfo,
    isPlaying: Boolean,
    progress: StateFlow<PlayerProgress> = MutableStateFlow(PlayerProgress()),
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onClick: () -> Unit,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    isBlurEnabled: Boolean = true,
    navBarOpacity: Float = 1f,
    // 纵向跟手拖动（上拉展开播放器）：开始 / 每帧位移（上滑为负）/ 结束 / 取消。
    // 与 MiniPlayerBar 同一套回调，保证两套主题的播放条手感一致。
    onVerticalDragStart: () -> Unit = {},
    onVerticalDrag: (Float) -> Unit = {},
    onVerticalDragEnd: () -> Unit = {},
    onVerticalDragCancel: () -> Unit = {},
    // 上报自身在根坐标系中的矩形（px）：播放页从这里生长出来，不改任何视觉
    onBoundsChanged: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    // 上报封面矩形（px，根坐标）：展开时封面从这里飞向播放页
    onCoverBounds: (androidx.compose.ui.geometry.Rect?) -> Unit = {},
    // 飞行期间隐藏真实封面，1=正常显示
    coverAlpha: () -> Float = { 1f }
) {
    val progressState by progress.collectAsStateWithLifecycle()
    val positionMs = progressState.positionMs
    val durationMs = progressState.durationMs
    val progressFraction = if (durationMs > 0) {
        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    val isDarkTheme = isSystemInDarkTheme()
    // 与底栏/迷你播放条同一套表面洗色（LiquidGlassTokens），不再各写一份 0.35/0.40
    val containerColor = LiquidGlassTokens.surfaceColor(
        base = MaterialTheme.colorScheme.surfaceContainer,
        isDark = isDarkTheme,
        opacity = navBarOpacity
    )
    val primaryColor = MaterialTheme.colorScheme.primary
    val fallbackColor = MaterialTheme.colorScheme.secondaryContainer.copy(
        // 毛玻璃关闭时也要保留材质的「透不透」：玻璃 40% / 纸面与纯平 100%
        alpha = (0.94f * navBarOpacity * LiquidGlassTokens.SurfaceOpacity).coerceIn(0.05f, 1f)
    )

    // 封面旋转动画
    val rotation = remember { Animatable(0f) }
    // 切歌时把旋转角归零，新歌封面从 0° 开始，不会沿用上一首的角度
    LaunchedEffect(song.filePath) {
        rotation.snapTo(0f)
    }
    LaunchedEffect(isPlaying, song.filePath) {
        if (isPlaying) {
            while (true) {
                rotation.animateTo(
                    targetValue = rotation.value + 360f,
                    animationSpec = tween(18000, easing = LinearEasing)
                )
                rotation.snapTo(0f)
            }
        }
    }

    // 封面模型统一走 resolveCoverModel()：blank albumArtUri 不会变成 Uri.EMPTY，
    // 在线歌曲没有封面时返回 null 走音符占位，而不是拿 "netease://id" 当文件。
    val albumModel: Any? = remember(song.filePath, song.albumArtUri) {
        song.resolveCoverModel()
    }

    // ===== NeriPlayer 共享封面飞行：源端（悬浮胶囊）=====
    val coverFlightState = LocalSharedCoverFlight.current
    val capsuleContext = LocalContext.current
    var flightBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(song.filePath, albumModel) {
        // 切歌先清掉上一首的飞行位图，避免展开动画在加载新图前带着旧封面飞
        flightBitmap = null
        val model = albumModel ?: return@LaunchedEffect
        val request = ImageRequest.Builder(capsuleContext)
            .data(model).size(800).allowHardware(false).build()
        val result = capsuleContext.imageLoader.execute(request)
        flightBitmap = (result as? SuccessResult)?.drawable?.toBitmap()?.asImageBitmap()
    }
    SideEffect { coverFlightState?.miniPlayerContainerColor = containerColor }

    val glassModifier = if (isBlurEnabled && backdrop != null) {
        Modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { CircleShape },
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
                drawRect(containerColor)
                drawRect(LiquidGlassTokens.tintWash(primaryColor, isDarkTheme))
            }
        )
    } else {
        Modifier
            .background(fallbackColor, CircleShape)
            .then(
                if (LiquidGlassTokens.BorderScale > 0f) {
                    Modifier.border(
                        width = 1.5.dp,
                        color = MaterialTheme.colorScheme.outline.copy(
                            alpha = 0.55f * LiquidGlassTokens.BorderScale
                        ),
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
    }

    Box(
        modifier = modifier
            .height(LxChrome.barHeight)
            .onGloballyPositioned { coordinates ->
                if (coordinates.isAttached) {
                    coverFlightState?.reportMiniPlayerContainer(coordinates.boundsInWindow())
                }
            }
            .clip(CircleShape)
            .then(glassModifier)
            .onGloballyPositioned { coordinates ->
                onBoundsChanged(if (coordinates.isAttached) coordinates.boundsInRoot() else null)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            // 上拉跟手展开：方向锁定纵向拖拽（超过 touchSlop 且纵向明显占优才接管，点击/横滑不受影响）
            .pointerInput(Unit) {
                val reportDragStart = onVerticalDragStart
                val reportDrag = onVerticalDrag
                val reportDragEnd = onVerticalDragEnd
                val reportDragCancel = onVerticalDragCancel
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var locked = false
                    var ended = false
                    var lastY = down.position.y
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (locked) {
                                    ended = true
                                    reportDragEnd()
                                }
                                break
                            }
                            if (!locked) {
                                if (change.isConsumed) break
                                val dx = abs(change.position.x - down.position.x)
                                val dy = abs(change.position.y - down.position.y)
                                val slop = viewConfiguration.touchSlop
                                if (dx > slop || dy > slop) {
                                    when {
                                        dy >= dx * 1.15f -> {
                                            locked = true
                                            lastY = change.position.y
                                            reportDragStart()
                                            reportDrag(change.position.y - down.position.y)
                                            change.consume()
                                        }
                                        dx >= dy * 1.15f -> break
                                        else -> Unit
                                    }
                                }
                            } else {
                                change.consume()
                                val dyy = change.position.y - lastY
                                lastY = change.position.y
                                reportDrag(dyy)
                            }
                        }
                    } finally {
                        if (!ended && locked) reportDragCancel()
                    }
                }
            }
            .padding(start = 8.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // 专辑封面 + 环形进度圈
            Box(
                modifier = Modifier.size(LxChrome.progressRing),
                contentAlignment = Alignment.Center
            ) {
                // 环形播放进度条
                CircularProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    strokeWidth = LxChrome.ringStroke,
                    strokeCap = StrokeCap.Round
                )

                // 旋转圆形封面
                Box(
                    modifier = Modifier
                        .size(LxChrome.playerCover)
                        .clip(CircleShape)
                        .onGloballyPositioned { coordinates ->
                            onCoverBounds(
                                if (coordinates.isAttached) coordinates.boundsInRoot() else null
                            )
                        }
                        .sharedCoverSource(cornerRadius = 20.dp, bitmap = flightBitmap)
                        .graphicsLayer {
                            rotationZ = rotation.value
                            alpha = coverAlpha()
                        }
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    // 按歌曲身份重建图片子组合：同一槽位切歌时不会复用上一首的 painter，
                    // 封面与歌名/歌手/播放状态在同一帧一起切换。
                    key(song.filePath, song.albumArtUri) {
                        if (albumModel != null) {
                            AsyncImage(
                                model = albumModel,
                                contentDescription = song.title,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = LxIcons.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            // 播放/暂停 快捷按钮
            Box(
                modifier = Modifier
                    .size(LxChrome.playerButton)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onPlayPause
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPlaying) LxIcons.Pause else LxIcons.PlayArrow,
                    contentDescription = if (isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(LxChrome.capsuleIcon),
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}
