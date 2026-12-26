package com.example.lxmusic.ui.components.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.drawable.AnimatedImageDrawable
import android.net.Uri
import android.os.Build
import android.view.TextureView
import android.widget.ImageView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.data.WallpaperFraming
import com.example.lxmusic.data.WallpaperKind
import com.example.lxmusic.data.WallpaperStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * 壁纸统一渲染层（支持静态图片 / GIF / 视频），并叠加：
 * - 取景：缩放 + 位置，公式与 dsh-go 的 CustomWallpaper.windowIn / 编辑器的 InteractiveViewer 一致：
 *   图片先按 cover 铺满屏幕得到「底图尺寸」，屏幕显示底图的窗口 [left, left + W/z] × [top, top + H/z]，
 *   left = spare/2 * (1 + align)，spare = 底图尺寸 - 屏幕/z。所以缩放 1x 时横图也能左右移动，
 *   并且与「调整位置」全屏编辑器完全一致。
 * - 模糊度（0..24dp）
 * - 不透明度
 * - 浅色提亮 / 深色压暗（各自独立强度）
 * - 自动保证文字清晰：逐行平均亮度 + 亮度界限（中间轻遮罩、顶/底加强）
 *
 * 参数 alpha / blur 由调用方传入；其余参数直接读取 [SettingsRepository]（Compose 状态，即时生效）。
 */
@Composable
fun WallpaperBackdrop(
    path: String?,
    alpha: Float,
    blurFraction: Float,
    modifier: Modifier = Modifier,
) {
    if (path.isNullOrBlank()) return
    // 兼容 file:// URI 与带 ?t= 缓存参数的形式（MainActivity 传进来的 backgroundImageUri），统一解析为本地文件路径
    val localPath = remember(path) { resolveLocalPath(path) }
    if (localPath.isNullOrBlank()) return
    val context = LocalContext.current
    val repo = remember(context) { SettingsRepository.get(context) }
    val scheme = MaterialTheme.colorScheme
    val isDark = scheme.background.luminance() < 0.5f
    val kind = remember(localPath) { WallpaperStore.kindOf(localPath) }
    val playMotion = repo.bgPlayMotion
    val zoom = repo.bgZoom.coerceIn(WallpaperFraming.MIN_ZOOM, WallpaperFraming.MAX_ZOOM)
    val alignX = repo.bgOffsetX.coerceIn(-1f, 1f)
    val alignY = repo.bgOffsetY.coerceIn(-1f, 1f)
    val tone = if (isDark) repo.bgToneDark else repo.bgToneLight
    val autoClarity = repo.bgAutoClarity
    val luminance = repo.bgLuminance
    val volume = repo.bgVideoVolume

    val blurRadius = (blurFraction.coerceIn(0f, 1f) * 24f).dp

    // 图片（或视频首帧）的自然尺寸，用来计算 cover 尺寸
    val natural by produceState<Pair<Int, Int>?>(initialValue = null, localPath) {
        value = withContext(Dispatchers.IO) { WallpaperStore.stillSize(localPath) }
    }

    // 逐行平均亮度（图片/动图首帧；视频返回 null 走保守的兜底遮罩）
    val rowLums by produceState<FloatArray?>(initialValue = null, localPath) {
        value = withContext(Dispatchers.IO) { WallpaperStore.rowLuminanceAverages(localPath) }
    }

    Box(modifier = modifier.fillMaxSize().clipToBounds()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val nat = natural
            // cover：刚好铺满屏幕的底图尺寸（整数像素，向上取整，避免取整露边）
            val (coverW, coverH) = WallpaperFraming.coverSize(
                w, h,
                nat?.first ?: 0,
                nat?.second ?: 0,
            )
            // dsh-go 取景公式 + 渲染前再做一次兜底夹取，保证窗口永远不超出底图
            val (left, top) = WallpaperFraming.clampLeftTop(
                coverW, coverH, w, h, zoom,
                WallpaperFraming.leftFromAlign(coverW, w, zoom, alignX),
                WallpaperFraming.leftFromAlign(coverH, h, zoom, alignY),
            )

            val density = LocalDensity.current
            val coverWdp = with(density) { coverW.toDp() }
            val coverHdp = with(density) { coverH.toDp() }

            Box(
                modifier = Modifier
                    .requiredSize(coverWdp, coverHdp)
                    .graphicsLayer {
                        transformOrigin = TransformOrigin(0f, 0f)
                        scaleX = zoom
                        scaleY = zoom
                        translationX = -left * zoom
                        translationY = -top * zoom
                    }
                    .alpha(alpha.coerceIn(0f, 1f))
            ) {
                // 模糊需要轻微放大，避免采样到边缘外
                val mediaWrapper = if (blurRadius > 0.dp) {
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = 1.06f
                        scaleY = 1.06f
                    }
                } else {
                    Modifier.fillMaxSize()
                }
                val mediaModifier = mediaWrapper.then(
                    if (blurRadius > 0.dp) {
                        Modifier.blur(blurRadius, BlurredEdgeTreatment.Unbounded)
                    } else Modifier
                )
                when (kind) {
                    WallpaperKind.VIDEO -> if (playMotion) {
                        VideoWallpaper(path = localPath, volume = volume, modifier = mediaModifier)
                    } else {
                        VideoPosterWallpaper(path = localPath, modifier = mediaModifier)
                    }
                    WallpaperKind.GIF -> if (playMotion) {
                        GifWallpaper(path = localPath, modifier = mediaModifier)
                    } else {
                        PosterWallpaper(path = localPath, modifier = mediaModifier)
                    }
                    WallpaperKind.IMAGE -> PosterWallpaper(path = localPath, modifier = mediaModifier)
                }
            }
        }

        // 色调：浅色模式提亮（白罩），深色模式压暗（黑罩）
        if (tone > 0.001f) {
            val toneColor = if (isDark) Color.Black else Color.White
            Box(
                Modifier
                    .fillMaxSize()
                    .background(toneColor.copy(alpha = (tone.coerceIn(0f, 1f) * 0.55f)))
            )
        }

        // 自动保证文字清晰：
        // 中间区域轻遮罩（最多 22%，保住壁纸观感），顶部/底部（状态栏、顶栏、底栏所在行）
        // 加强到最多 62%；遮罩强度按逐行平均亮度计算，半亮半暗的壁纸只在需要的地方加。
        if (autoClarity) {
            val page = scheme.background
            val veilColor = if (isDark) lerp(page, Color.Black, 0.55f) else page
            val veilLum = veilColor.luminance()
            val target = if (isDark) 0.18f else 0.74f
            val midCap = if (isDark) 0.30f else 0.22f
            val edgeCap = 0.62f

            val lums = rowLums
            if (lums != null && lums.size >= 4) {
                val rows = lums.size
                val raw = FloatArray(rows) { i ->
                    val lum = lums[i].coerceIn(0f, 1f)
                    val isEdge = i < 2 || i >= rows - 2
                    val cap = if (isEdge) edgeCap else midCap
                    val a = if (isDark) {
                        ((lum - target) / (lum - veilLum).coerceAtLeast(0.05f))
                    } else {
                        ((target - lum) / (veilLum - lum).coerceAtLeast(0.05f))
                    }
                    a.coerceIn(0f, cap)
                }
                val smoothed = FloatArray(rows) { i ->
                    var sum = 0f
                    var n = 0
                    for (d in -1..1) {
                        val j = (i + d).coerceIn(0, rows - 1)
                        sum += raw[j]
                        n++
                    }
                    (sum / n).coerceIn(0f, 1f)
                }
                val stops = Array(rows) { i ->
                    (i.toFloat() / (rows - 1).coerceAtLeast(1)) to
                        veilColor.copy(alpha = smoothed[i])
                }
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(*stops))
                )
            } else {
                val scrim = if (isDark) Color.Black else Color.White
                val base = if (isDark) {
                    0.05f + 0.20f * luminance
                } else {
                    0.05f + 0.20f * (1f - luminance)
                }
                val clamped = base.coerceIn(0f, 0.28f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(scrim.copy(alpha = clamped))
                )
                val edge = (clamped + 0.18f).coerceIn(0f, 0.5f)
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to scrim.copy(alpha = edge),
                                0.16f to Color.Transparent,
                                0.82f to Color.Transparent,
                                1f to scrim.copy(alpha = edge),
                            )
                        )
                )
            }
        }
    }
}


/** 把 file:// URI（可能带 ?t= 查询）或纯路径统一解析成绝对文件路径；无法解析返回 null。 */
internal fun resolveLocalPath(path: String?): String? {
    if (path.isNullOrBlank()) return null
    val clean = path.substringBefore('?')
    val raw = if (clean.startsWith("file://")) {
        runCatching { Uri.parse(clean).path }.getOrNull()
    } else clean
    return raw?.takeIf { it.isNotBlank() }
}

@Composable
private fun PosterWallpaper(path: String, modifier: Modifier) {
    val context = LocalContext.current
    val file = remember(path) { File(path) }
    // 同名文件被替换时用 lastModified 作为缓存键，避免 Coil 命中旧图
    val request = remember(path, file.lastModified()) {
        ImageRequest.Builder(context)
            .data(file)
            .memoryCacheKey("${file.absolutePath}#${file.lastModified()}")
            .build()
    }
    Image(
        painter = rememberAsyncImagePainter(model = request),
        contentDescription = null,
        modifier = modifier,
        contentScale = ContentScale.Crop,
    )
}

@Composable
private fun VideoPosterWallpaper(path: String, modifier: Modifier) {
    val poster by produceState<Bitmap?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { WallpaperStore.videoPoster(path, maxSide = 1440) }
    }
    val bmp = poster
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(modifier.background(Color(0xFF1B1E26)))
    }
}

@Composable
private fun GifWallpaper(path: String, modifier: Modifier) {
    // key(path)：换壁纸（GIF→GIF）时重建 ImageView，避免沿用旧 drawable
    key(path) {
        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                }
            },
            update = { view ->
                if (view.drawable == null) {
                    runCatching {
                        if (Build.VERSION.SDK_INT >= 28) {
                            val source = ImageDecoder.createSource(File(path))
                            val drawable = ImageDecoder.decodeDrawable(source)
                            view.setImageDrawable(drawable)
                            if (drawable is AnimatedImageDrawable) {
                                drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                                drawable.start()
                            }
                        } else {
                            view.setImageBitmap(BitmapFactory.decodeFile(path))
                        }
                    }
                }
            },
            onRelease = { view -> view.setImageDrawable(null) },
            modifier = modifier,
        )
    }
}

/**
 * 全局共享的视频壁纸播放器：多个 [WallpaperBackdrop] 实例（根层 + 覆盖页）共用同一个 ExoPlayer，
 * 只把最近挂载的 TextureView 作为输出面，避免同时起多个解码器。
 */
private object WallpaperVideoController {
    private var player: ExoPlayer? = null
    private var currentPath: String? = null
    private val views = ArrayList<TextureView>()
    private var volume = 0f
    private var resumedCount = 0
    var videoSize: IntSize = IntSize.Zero
        private set

    fun ensure(context: Context, path: String) {
        if (player != null && currentPath == path) return
        releasePlayer()
        currentPath = path
        videoSize = IntSize.Zero
        val p = ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(File(path))))
            repeatMode = Player.REPEAT_MODE_ONE
            this.volume = volume
            playWhenReady = resumedCount > 0
            prepare()
        }
        p.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(size: VideoSize) {
                if (size.width > 0 && size.height > 0) {
                    videoSize = IntSize(size.width, size.height)
                    views.lastOrNull()?.let { v -> applyVideoCover(v, videoSize) }
                }
            }
        })
        player = p
        views.lastOrNull()?.let { v -> p.setVideoTextureView(v) }
    }

    fun attach(view: TextureView) {
        views.remove(view)
        views.add(view)
        player?.setVideoTextureView(view)
    }

    fun detach(view: TextureView) {
        views.remove(view)
        val p = player ?: return
        if (views.isNotEmpty()) {
            p.setVideoTextureView(views.last())
        } else {
            p.pause()
        }
    }

    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 1f)
        player?.volume = volume
    }

    fun onStart() {
        resumedCount++
        player?.playWhenReady = true
    }

    fun onStop() {
        resumedCount = (resumedCount - 1).coerceAtLeast(0)
        if (resumedCount == 0) player?.pause()
    }

    private fun releasePlayer() {
        player?.release()
        player = null
    }
}

@Composable
private fun VideoWallpaper(path: String, volume: Float, modifier: Modifier) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(path) {
        WallpaperVideoController.ensure(context, path)
        onDispose { /* 输出面由 AndroidView.onRelease 解绑；播放器留待下次复用或路径切换时释放 */ }
    }

    LaunchedEffect(volume) {
        WallpaperVideoController.setVolume(volume)
    }

    // 切后台暂停，回前台继续播放（省电，不影响音乐播放）
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> WallpaperVideoController.onStart()
                Lifecycle.Event.ON_STOP -> WallpaperVideoController.onStop()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                addOnLayoutChangeListener { v, l, t, r, b, _, _, _, _ ->
                    (v as? TextureView)?.let { applyVideoCover(it, WallpaperVideoController.videoSize) }
                }
            }
        },
        update = { view ->
            WallpaperVideoController.setVolume(volume)
            WallpaperVideoController.attach(view)
            applyVideoCover(view, WallpaperVideoController.videoSize)
        },
        onRelease = { view ->
            WallpaperVideoController.detach(view)
        },
        modifier = modifier,
    )
}

private fun applyVideoCover(view: TextureView, size: IntSize) {
    val vw = size.width
    val vh = size.height
    val w = view.width.toFloat()
    val h = view.height.toFloat()
    if (vw > 0 && vh > 0 && w > 0f && h > 0f) {
        val scale = max(w / vw, h / vh)
        val sx = scale * vw / w
        val sy = scale * vh / h
        val matrix = Matrix()
        matrix.setScale(sx, sy, w / 2f, h / 2f)
        view.setTransform(matrix)
    }
}
