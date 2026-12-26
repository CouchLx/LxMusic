package com.example.lxmusic.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.data.WallpaperFraming
import com.example.lxmusic.data.WallpaperKind
import com.example.lxmusic.data.WallpaperStore
import com.example.lxmusic.ui.components.wallpaper.WallpaperCropDialog
import com.example.lxmusic.ui.design.LxAlertDialog
import com.example.lxmusic.ui.design.LxPressSurface
import com.example.lxmusic.ui.design.LxSlider
import com.example.lxmusic.ui.design.LxSwitch
import com.example.lxmusic.ui.design.LxTextButton
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.lxCombinedClickable
import com.example.lxmusic.ui.icons.LxIcons
import com.example.lxmusic.ui.theme.LxRadius
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max

/** 手机屏幕比例（9:19.5），缩略图与全屏编辑器都按这个比例展示 */
private const val PHONE_ASPECT = 9f / 19.5f
/** 壁纸缩放范围（与 dsh-go 的 CustomWallpaper.maxZoom 一致：1x 刚好铺满，最大 5x） */
private const val MIN_WALLPAPER_ZOOM = 1f
private const val MAX_WALLPAPER_ZOOM = 5f

/**
 * 壁纸条目
 */
data class WallpaperItem(
    val id: String,
    val filePath: String,
    val timestamp: Long = System.currentTimeMillis(),
    val kind: WallpaperKind = WallpaperStore.kindOf(filePath),
)

/**
 * 加载所有已保存的壁纸（图片 / GIF / 视频）
 */
fun loadSavedWallpapers(context: Context): List<WallpaperItem> {
    val dir = File(context.filesDir, "wallpapers")
    if (!dir.exists()) return emptyList()
    return dir.listFiles { file -> WallpaperStore.isSupportedAlbumFile(file) }
        ?.sortedByDescending { it.lastModified() }
        ?.map { file ->
            WallpaperItem(
                id = file.name,
                filePath = file.absolutePath,
                timestamp = file.lastModified(),
            )
        } ?: emptyList()
}

/**
 * 「背景与壁纸」设置区（参考 dsh-go 的壁纸设置，保留 LxMusic 的壁纸库）：
 * - 顶部一行「当前背景」：手机屏幕形状的整图缩略图 + 摘要 + 取消/更换
 * - 已应用壁纸时可调：调整位置（全屏拖动/双指缩放）、模糊、提亮/压暗、
 *   自动保证文字清晰、播放动图/视频、视频声音、不透明度
 * - 壁纸库为手机屏幕形状的缩略图（整图可见），点击即切换，长按删除
 * - 支持图片 / GIF / 视频（图片走裁剪，动图与视频直接应用）
 */
@Composable
fun ThemeCustomizationSection(
    presets: List<Any> = emptyList(),
    isExpanded: Boolean = true,
    onExpandedChange: (Boolean) -> Unit = {},
    onAddPreset: (Any, Boolean) -> Unit = { _, _ -> },
    onDeletePreset: (String) -> Unit = {},
    onApplyPreset: (Any) -> Unit = {},
    onEditPreset: (Any, Boolean) -> Unit = { _, _ -> },
    appliedPresetId: String? = null,
    themeMode: String = "dynamic",
    currentBgImageUri: String? = null,
    hasBackgroundImage: Boolean = false,
    bgOpacity: Float = 0.5f,
    onOpacityChange: (Float) -> Unit = {},
    bgBlur: Float = 0f,
    onBlurChange: (Float) -> Unit = {},
    onResetDefaults: () -> Unit = {},
    onClearBackgroundImage: () -> Unit = {},
    onRegisterPickAction: (() -> Unit) -> Unit = {},
) {
    val context = LocalContext.current
    val settingsPrefs = remember { context.getSharedPreferences("settings", Context.MODE_PRIVATE) }
    val repo = remember { SettingsRepository.get(context) }
    val colors = LxTheme.colors
    val isDark = colors.isDark

    // 当前应用的壁纸 ID
    var appliedWallpaperId by remember {
        mutableStateOf(settingsPrefs.getString("applied_wallpaper_id", null))
    }
    var wallpapers by remember { mutableStateOf(loadSavedWallpapers(context)) }
    var selectedCropUri by remember { mutableStateOf<Uri?>(null) }
    var wallpaperToDelete by remember { mutableStateOf<WallpaperItem?>(null) }
    var showPositionEditor by remember { mutableStateOf(false) }
    var pendingMotionFile by remember { mutableStateOf<File?>(null) }
    var busy by remember { mutableStateOf(false) }
    var albumExpanded by rememberSaveable { mutableStateOf(false) }

    val scope = rememberCoroutineScope()

    // 当前实际应用的媒体路径 / 类型
    val appliedPath = remember(currentBgImageUri) {
        currentBgImageUri?.substringBefore('?')?.let { uriOrPath ->
            if (uriOrPath.startsWith("file://")) Uri.parse(uriOrPath).path else uriOrPath
        }
    }
    val appliedKind = remember(appliedPath) { WallpaperStore.kindOf(appliedPath) }
    val hasWallpaper = hasBackgroundImage || currentBgImageUri != null

    val applyWallpaperFile: (File) -> Unit = { file ->
        val newId = file.name
        appliedWallpaperId = newId
        settingsPrefs.edit().putString("applied_wallpaper_id", newId).apply()
        onAddPreset(file.absolutePath, true)
    }

    // 系统相册选择器（图片或视频）
    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val mime = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty()
            val isMotion = mime.startsWith("video/") || mime == "image/gif"
            if (isMotion) {
                // 动图 / 视频：先存进壁纸库，再进入全屏「调整显示位置」页面，确认后才应用
                busy = true
                scope.launch {
                    val file = withContext(Dispatchers.IO) { saveUriToAlbum(context, uri, mime) }
                    busy = false
                    if (file != null) {
                        wallpapers = loadSavedWallpapers(context)
                        pendingMotionFile = file
                    }
                }
            } else {
                selectedCropUri = uri
            }
        }
    }

    val triggerPickAction: () -> Unit = remember {
        {
            mediaPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
            )
        }
    }
    LaunchedEffect(triggerPickAction) {
        onRegisterPickAction(triggerPickAction)
    }

    // 图片裁剪对话框
    selectedCropUri?.let { uri ->
        WallpaperCropDialog(
            imageUri = uri,
            onDismiss = { selectedCropUri = null },
            onCropSuccess = { croppedFile ->
                selectedCropUri = null
                wallpapers = loadSavedWallpapers(context)
                applyWallpaperFile(croppedFile)
            }
        )
    }

    // 清除壁纸
    val handleClearWallpaper: () -> Unit = {
        appliedWallpaperId = null
        settingsPrefs.edit().remove("applied_wallpaper_id").apply()
        onClearBackgroundImage()
    }

    // 应用壁纸库里的壁纸（点击任意一张即切换为当前壁纸）
    val handleApplyWallpaper: (WallpaperItem) -> Unit = { wallpaper ->
        appliedWallpaperId = wallpaper.id
        settingsPrefs.edit().putString("applied_wallpaper_id", wallpaper.id).apply()
        onAddPreset(wallpaper.filePath, true)
    }

    // 全屏「调整位置」编辑器（拖动 / 双指缩放，参考 dsh-go 的 wallpaper_editor_page）
    if (showPositionEditor && appliedPath != null) {
        WallpaperPositionEditor(
            path = appliedPath,
            kind = appliedKind,
            title = "调整位置",
            confirmLabel = "完成",
            startZoom = repo.bgZoom.coerceIn(MIN_WALLPAPER_ZOOM, MAX_WALLPAPER_ZOOM),
            startOffsetX = repo.bgOffsetX,
            startOffsetY = repo.bgOffsetY,
            onCancel = { showPositionEditor = false },
            onConfirm = { z, ox, oy ->
                repo.bgZoom = z
                repo.bgOffsetX = ox
                repo.bgOffsetY = oy
                showPositionEditor = false
            },
        )
    }

    // 新添加的视频 / 动图：确认显示位置后才应用
    pendingMotionFile?.let { motionFile ->
        WallpaperPositionEditor(
            path = motionFile.absolutePath,
            kind = WallpaperStore.kindOf(motionFile.absolutePath),
            title = "调整显示位置",
            confirmLabel = "确定添加",
            startZoom = 1f,
            startOffsetX = 0f,
            startOffsetY = 0f,
            onCancel = {
                motionFile.delete()
                wallpapers = loadSavedWallpapers(context)
                pendingMotionFile = null
            },
            onConfirm = { z, ox, oy ->
                repo.bgZoom = z
                repo.bgOffsetX = ox
                repo.bgOffsetY = oy
                pendingMotionFile = null
                applyWallpaperFile(motionFile)
            },
        )
    }

    // 删除确认对话框
    wallpaperToDelete?.let { item ->
        LxAlertDialog(
            onDismissRequest = { wallpaperToDelete = null },
            title = { Text("删除壁纸", fontWeight = FontWeight.Bold) },
            text = { Text("确定要从壁纸库中移除此壁纸吗？") },
            confirmButton = {
                LxTextButton(
                    onClick = {
                        val file = File(item.filePath)
                        if (file.exists()) file.delete()
                        wallpapers = loadSavedWallpapers(context)
                        if (appliedWallpaperId == item.id) {
                            handleClearWallpaper()
                        }
                        wallpaperToDelete = null
                    }
                ) {
                    Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                LxTextButton(onClick = { wallpaperToDelete = null }) {
                    Text("取消")
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SurfaceCard {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                // ===== 1. 顶部大预览：默认 / 自定义 两台手机（抄 dsh-go 的 WallpaperPicker 样式） =====
                WallpaperPickerRow(
                    hasWallpaper = hasWallpaper,
                    appliedPath = appliedPath,
                    appliedKind = appliedKind,
                    busy = busy,
                    onDefault = handleClearWallpaper,
                    onCustom = {
                        if (hasWallpaper) {
                            showPositionEditor = true
                        } else {
                            triggerPickAction()
                        }
                    },
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (hasWallpaper) {
                        WallpaperActionButton(
                            text = "取消壁纸",
                            icon = LxIcons.Close,
                            primary = false,
                            modifier = Modifier.weight(1f),
                            onClick = handleClearWallpaper,
                        )
                    }
                    WallpaperActionButton(
                        text = if (hasWallpaper) "更换图片或视频" else "选择图片或视频",
                        icon = LxIcons.Add,
                        primary = true,
                        modifier = Modifier.weight(1f),
                        onClick = triggerPickAction,
                    )
                }

                // ===== 2. 已应用时的参数设置 =====
                if (hasWallpaper) {
                    Spacer(Modifier.height(8.dp))
                    DividerLine()

                    WallpaperValueRow(
                        title = "调整位置",
                        value = if (abs(repo.bgOffsetX) < 0.01f &&
                            abs(repo.bgOffsetY) < 0.01f && repo.bgZoom <= 1.01f
                        ) "居中" else "已调整 · 缩放 ${(repo.bgZoom * 100).toInt()}%",
                        onClick = { showPositionEditor = true },
                    )
                    DividerLine()

                    WallpaperSliderRow(
                        label = "模糊",
                        valueText = "${(bgBlur * 100).toInt()}%",
                        value = bgBlur,
                        range = 0f..1f,
                        steps = 19,
                        onChange = onBlurChange,
                    )
                    DividerLine()

                    WallpaperSliderRow(
                        label = if (isDark) "压暗" else "提亮",
                        valueText = "${((if (isDark) repo.bgToneDark else repo.bgToneLight) * 100).toInt()}%",
                        value = if (isDark) repo.bgToneDark else repo.bgToneLight,
                        range = 0f..1f,
                        steps = 19,
                        onChange = { v ->
                            if (isDark) repo.bgToneDark = v else repo.bgToneLight = v
                        },
                    )
                    DividerLine()

                    WallpaperSwitchRow(
                        title = "自动保证文字清晰",
                        subtitle = "按壁纸明暗自动加一层可读性遮罩",
                        checked = repo.bgAutoClarity,
                        onCheckedChange = { repo.bgAutoClarity = it },
                    )

                    if (appliedKind == WallpaperKind.VIDEO || appliedKind == WallpaperKind.GIF) {
                        DividerLine()
                        WallpaperSwitchRow(
                            title = if (appliedKind == WallpaperKind.VIDEO) "播放视频" else "播放动图",
                            subtitle = "关闭时只显示首帧，省电",
                            checked = repo.bgPlayMotion,
                            onCheckedChange = { repo.bgPlayMotion = it },
                        )
                    }

                    if (appliedKind == WallpaperKind.VIDEO) {
                        DividerLine()
                        WallpaperSliderRow(
                            label = "视频声音",
                            valueText = "${(repo.bgVideoVolume * 100).toInt()}%",
                            value = repo.bgVideoVolume,
                            range = 0f..1f,
                            steps = 19,
                            onChange = { repo.bgVideoVolume = it },
                        )
                    }

                    DividerLine()
                    WallpaperSliderRow(
                        label = "不透明度",
                        valueText = "${(bgOpacity * 100).toInt()}%",
                        value = bgOpacity,
                        range = 0.1f..1.0f,
                        steps = 18,
                        onChange = onOpacityChange,
                    )
                }

                // ===== 3. 壁纸库（手机屏幕形状缩略图，整图可见；点击即切换） =====
                if (wallpapers.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    DividerLine()
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "壁纸库",
                            style = LxTheme.type.meta,
                            color = colors.textSecondary,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = " (${wallpapers.size})",
                            style = LxTheme.type.meta,
                            color = colors.textTertiary,
                        )
                        Spacer(Modifier.weight(1f))
                        if (wallpapers.size > 3) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(colors.surfaceMuted)
                                    .clickable { albumExpanded = !albumExpanded }
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (albumExpanded) "收起" else "展开全部",
                                    style = LxTheme.type.label,
                                    color = colors.textSecondary,
                                    fontWeight = FontWeight.Medium,
                                )
                                Spacer(Modifier.width(2.dp))
                                Icon(
                                    imageVector = if (albumExpanded) LxIcons.ExpandLess else LxIcons.ExpandMore,
                                    contentDescription = null,
                                    tint = colors.textSecondary,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }

                    if (!albumExpanded) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            wallpapers.forEach { wallpaper ->
                                WallpaperThumb(
                                    path = wallpaper.filePath,
                                    kind = wallpaper.kind,
                                    selected = hasWallpaper && appliedWallpaperId == wallpaper.id,
                                    showCheck = false,
                                    modifier = Modifier
                                        .width(76.dp)
                                        .aspectRatio(PHONE_ASPECT),
                                    onClick = { handleApplyWallpaper(wallpaper) },
                                    onLongClick = { wallpaperToDelete = wallpaper },
                                )
                            }
                            AddWallpaperThumb(
                                modifier = Modifier
                                    .width(76.dp)
                                    .aspectRatio(PHONE_ASPECT),
                                onClick = triggerPickAction,
                            )
                        }
                    } else {
                        val columns = 3
                        val rows = (wallpapers.size + 1 + columns - 1) / columns
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            for (rowIndex in 0 until rows) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    for (colIndex in 0 until columns) {
                                        val index = rowIndex * columns + colIndex
                                        if (index < wallpapers.size) {
                                            val wallpaper = wallpapers[index]
                                            WallpaperThumb(
                                                path = wallpaper.filePath,
                                                kind = wallpaper.kind,
                                                selected = hasWallpaper && appliedWallpaperId == wallpaper.id,
                                                showCheck = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(PHONE_ASPECT),
                                                onClick = { handleApplyWallpaper(wallpaper) },
                                                onLongClick = { wallpaperToDelete = wallpaper },
                                            )
                                        } else if (index == wallpapers.size) {
                                            AddWallpaperThumb(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(PHONE_ASPECT),
                                                onClick = triggerPickAction,
                                            )
                                        } else {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "支持 JPG / PNG / GIF / MP4 · 点击应用，长按删除",
            style = LxTheme.type.meta,
            color = colors.textTertiary,
            modifier = Modifier.padding(start = 6.dp),
        )
    }
}

/** 保存系统相册里的 uri 到壁纸库目录（保留扩展名，供动图/视频使用）。 */
private fun saveUriToAlbum(context: Context, uri: Uri, mime: String): File? {
    return try {
        val ext = when {
            mime.startsWith("video/") -> mime.substringAfter('/').substringBefore(';').ifBlank { "mp4" }
            mime == "image/gif" -> "gif"
            mime.startsWith("image/") -> mime.substringAfter('/').substringBefore(';').ifBlank { "jpg" }
            else -> "jpg"
        }
        val dir = File(context.filesDir, "wallpapers").apply { mkdirs() }
        val out = File(dir, "wall_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
        if (out.exists() && out.length() > 0) out else null
    } catch (_: Exception) {
        null
    }
}

// ==================== 顶部大预览：默认 / 自定义 两台手机 ====================

@Composable
private fun WallpaperPickerRow(
    hasWallpaper: Boolean,
    appliedPath: String?,
    appliedKind: WallpaperKind,
    busy: Boolean,
    onDefault: () -> Unit,
    onCustom: () -> Unit,
) {
    val colors = LxTheme.colors
    val context = LocalContext.current
    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val gap = 16.dp
        // 两台手机居中并排，各约占卡片内宽的三分之一（dsh-go 的比例）
        val phoneWidth = minOf(112.dp, (maxWidth - gap * 2) / 3)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.Top,
        ) {
            WallpaperPhoneOption(
                label = "默认",
                selected = !hasWallpaper,
                width = phoneWidth,
                onClick = onDefault,
            ) {
                // 默认背景示意：柔和渐变 + 几块简化的界面占位
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFFF3F5FB), Color(0xFFE4EBF8))))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(phoneWidth * 0.14f),
                        verticalArrangement = Arrangement.spacedBy(phoneWidth * 0.07f),
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth(0.55f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF3B4A6B).copy(alpha = 0.30f))
                        )
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(phoneWidth * 0.34f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color.White.copy(alpha = 0.75f))
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(0.85f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF3B4A6B).copy(alpha = 0.18f))
                        )
                        Box(
                            Modifier
                                .fillMaxWidth(0.65f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(0xFF3B4A6B).copy(alpha = 0.14f))
                        )
                        Spacer(Modifier.weight(1f))
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(phoneWidth * 0.16f)
                                .clip(RoundedCornerShape(50))
                                .background(Color.White.copy(alpha = 0.85f))
                        )
                    }
                }
            }

            WallpaperPhoneOption(
                label = "自定义",
                selected = hasWallpaper,
                width = phoneWidth,
                onClick = onCustom,
            ) {
                when {
                    hasWallpaper && appliedPath != null -> {
                        when (appliedKind) {
                            WallpaperKind.VIDEO -> {
                                val poster = rememberVideoPoster(appliedPath)
                                if (poster != null) {
                                    Image(
                                        bitmap = poster.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    Box(
                                        Modifier.fillMaxSize().background(Color(0xFF1B1E26)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = LxIcons.PlayArrow,
                                            contentDescription = null,
                                            tint = Color.White.copy(alpha = 0.85f),
                                            modifier = Modifier.size(26.dp),
                                        )
                                    }
                                }
                            }
                            else -> {
                                val file = remember(appliedPath) { File(appliedPath) }
                                Image(
                                    painter = rememberAsyncImagePainter(
                                        wallpaperImageRequest(context, file)
                                    ),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                        }
                    }
                    busy -> {
                        Box(
                            Modifier.fillMaxSize().background(colors.surfaceMuted),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("处理中…", style = LxTheme.type.label, color = colors.textTertiary)
                        }
                    }
                    else -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = LxIcons.Add,
                                contentDescription = "添加壁纸",
                                tint = colors.textTertiary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "添加壁纸",
                                style = LxTheme.type.label,
                                color = colors.textTertiary,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperPhoneOption(
    label: String,
    selected: Boolean,
    width: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LxTheme.colors
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier.width(width),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(PHONE_ASPECT)
                .clip(shape)
                .background(colors.surfaceMuted)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) colors.accent else colors.hairline.copy(alpha = 0.7f),
                    shape = shape,
                )
                .clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            style = LxTheme.type.meta,
            color = if (selected) colors.accent else colors.textSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun WallpaperActionButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LxTheme.colors
    val shape = CircleShape
    val bg = if (primary) colors.accent else colors.surfaceMuted
    val fg = if (primary) colors.onAccent else colors.textSecondary
    LxPressSurface(
        onClick = onClick,
        shape = shape,
        color = bg,
        border = if (primary) null else androidx.compose.foundation.BorderStroke(1.dp, colors.hairline.copy(alpha = 0.7f)),
        modifier = modifier.height(44.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(17.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

// ==================== 视频首帧 ====================

@Composable
private fun rememberVideoPoster(path: String?, maxSide: Int = 720): Bitmap? {
    var poster by remember(path, maxSide) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path, maxSide) {
        poster = if (path == null) null else withContext(Dispatchers.IO) {
            WallpaperStore.videoPoster(path, maxSide)
        }
    }
    return poster
}

// ==================== 手机屏幕形状的壁纸缩略图（整图可见） ====================

@Composable
private fun wallpaperImageRequest(context: Context, file: File): ImageRequest =
    remember(file.absolutePath, file.lastModified()) {
        ImageRequest.Builder(context)
            .data(file)
            .memoryCacheKey("${file.absolutePath}#${file.lastModified()}")
            .build()
    }

@Composable
private fun WallpaperThumb(
    path: String,
    kind: WallpaperKind,
    selected: Boolean,
    modifier: Modifier = Modifier,
    showCheck: Boolean = true,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
) {
    val colors = LxTheme.colors
    val context = LocalContext.current
    val shape = RoundedCornerShape(12.dp)
    val clickModifier = if (onClick != null) {
        Modifier.lxCombinedClickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick,
            onLongClick = { onLongClick?.invoke() },
        )
    } else Modifier

    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceMuted)
            .then(
                if (selected) Modifier.border(2.dp, colors.accent, shape)
                else Modifier.border(1.dp, colors.hairline.copy(alpha = 0.6f), shape)
            )
            .then(clickModifier),
    ) {
        when (kind) {
            WallpaperKind.VIDEO -> {
                val poster = rememberVideoPoster(path)
                if (poster != null) {
                    Image(
                        bitmap = poster.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = LxIcons.PlayArrow,
                            contentDescription = null,
                            tint = colors.textTertiary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
            else -> {
                val file = remember(path) { File(path) }
                Image(
                    painter = rememberAsyncImagePainter(wallpaperImageRequest(context, file)),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        if (kind != WallpaperKind.IMAGE) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(4.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Black.copy(alpha = 0.5f))
                    .padding(horizontal = 4.dp, vertical = 1.dp),
            ) {
                Text(
                    text = if (kind == WallpaperKind.VIDEO) "视频" else "动图",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                )
            }
        }

        if (selected && showCheck) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(18.dp)
                    .background(colors.accent, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LxIcons.Check,
                    contentDescription = "已应用",
                    tint = colors.onAccent,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
    }
}

@Composable
private fun AddWallpaperThumb(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = LxTheme.colors
    val shape = RoundedCornerShape(12.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surfaceMuted.copy(alpha = 0.6f))
            .border(1.dp, colors.hairline.copy(alpha = 0.6f), shape)
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = LxIcons.Add,
            contentDescription = "添加壁纸",
            tint = colors.textTertiary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "添加",
            style = LxTheme.type.label,
            color = colors.textTertiary,
        )
    }
}

// ==================== 全屏「调整位置」编辑器 ====================

/**
 * 全屏「调整位置」编辑器，取景模型直接移植 dsh-go 的 WallpaperEditorPage：
 * - 图片按 cover 铺满屏幕得到「底图尺寸」child（可能比屏幕大，横图在竖屏上会更宽）；
 * - 屏幕显示 child 的窗口 [left, left + W/z] × [top, top + H/z]，其中
 *   spare = child - 屏幕/z，left = spare.x/2 * (1 + alignX)，top = spare.y/2 * (1 + alignY)；
 * - 手势用矩阵模型：捏合时固定双指下的内容点，平移/缩放结果立即夹取到窗口边界内，
 *   所以 1x 也能左右拖动横图、缩到最小/放到最大都稳在边界不会来回跳。
 */
@Composable
private fun WallpaperPositionEditor(
    path: String,
    kind: WallpaperKind,
    title: String,
    confirmLabel: String,
    startZoom: Float,
    startOffsetX: Float,
    startOffsetY: Float,
    onCancel: () -> Unit,
    onConfirm: (zoom: Float, offsetX: Float, offsetY: Float) -> Unit,
) {
    val context = LocalContext.current
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    val natural by produceState<Pair<Int, Int>?>(initialValue = null, path) {
        value = withContext(Dispatchers.IO) { WallpaperStore.stillSize(path) }
    }

    // 取景状态（单位：像素，和 dsh-go 的矩阵一致）
    var zoom by remember(path) { mutableFloatStateOf(startZoom.coerceIn(MIN_WALLPAPER_ZOOM, MAX_WALLPAPER_ZOOM)) }
    var left by remember(path) { mutableFloatStateOf(0f) }
    var top by remember(path) { mutableFloatStateOf(0f) }
    var initialized by remember(path) { mutableStateOf(false) }

    fun coverSize(nat: Pair<Int, Int>?): Pair<Float, Float> =
        WallpaperFraming.coverSize(
            boxSize.width.toFloat(),
            boxSize.height.toFloat(),
            nat?.first ?: 0,
            nat?.second ?: 0,
        )

    // 拿到屏幕尺寸 + 图片尺寸后按保存的取景还原 left/top；
    // 之后屏幕或图片尺寸变化（窗口尺寸变化等）时按当前对齐比例重算并重新夹取，避免旧的像素偏移越界露白。
    LaunchedEffect(boxSize, natural, initialized) {
        if (boxSize.width <= 0 || boxSize.height <= 0 || natural == null) return@LaunchedEffect
        val (coverW, coverH) = coverSize(natural)
        val w = boxSize.width.toFloat()
        val h = boxSize.height.toFloat()
        val z = zoom.coerceIn(WallpaperFraming.MIN_ZOOM, WallpaperFraming.MAX_ZOOM)
        if (!initialized) {
            zoom = z
            left = WallpaperFraming.leftFromAlign(coverW, w, z, startOffsetX)
            top = WallpaperFraming.leftFromAlign(coverH, h, z, startOffsetY)
            initialized = true
        } else {
            val ax = WallpaperFraming.alignFromLeft(coverW, w, z, left)
            val ay = WallpaperFraming.alignFromLeft(coverH, h, z, top)
            val (cl, ct) = WallpaperFraming.clampLeftTop(
                coverW, coverH, w, h, z,
                WallpaperFraming.leftFromAlign(coverW, w, z, ax),
                WallpaperFraming.leftFromAlign(coverH, h, z, ay),
            )
            zoom = z
            left = cl
            top = ct
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .onSizeChanged { boxSize = it },
        ) {
            if (natural != null && boxSize.width > 0 && boxSize.height > 0) {
                val (coverW, coverH) = coverSize(natural)
                val w = boxSize.width.toFloat()
                val h = boxSize.height.toFloat()
                val z = zoom.coerceIn(WallpaperFraming.MIN_ZOOM, WallpaperFraming.MAX_ZOOM)
                // 渲染前兜底夹取：无论状态来源如何，窗口都不会超出底图
                val (renderLeft, renderTop) = WallpaperFraming.clampLeftTop(
                    coverW, coverH, w, h, z, left, top,
                )
                WallpaperEditorPreview(
                    path = path,
                    kind = kind,
                    coverW = coverW,
                    coverH = coverH,
                    zoom = z,
                    left = renderLeft,
                    top = renderTop,
                    modifier = Modifier.fillMaxSize(),
                )

                // 手势层：拖动 / 双指缩放（缩放时固定双指下的内容点，边界严格夹取）
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(path, boxSize, natural) {
                            detectTransformGestures { centroid, pan, zoomChange, _ ->
                                val w = boxSize.width.toFloat()
                                val h = boxSize.height.toFloat()
                                if (w <= 0f || h <= 0f) return@detectTransformGestures
                                val (cw, ch) = coverSize(natural)
                                val oldZ = zoom
                                val newZ = (oldZ * zoomChange)
                                    .coerceIn(MIN_WALLPAPER_ZOOM, MAX_WALLPAPER_ZOOM)
                                // 手势前双指中心下的内容点（child 坐标）
                                val px = centroid.x / oldZ + left
                                val py = centroid.y / oldZ + top
                                // 手势后让该点落在 centroid + pan 处
                                var nl = px - (centroid.x + pan.x) / newZ
                                var nt = py - (centroid.y + pan.y) / newZ
                                val maxL = WallpaperFraming.maxOffset(cw, w, newZ)
                                val maxT = WallpaperFraming.maxOffset(ch, h, newZ)
                                nl = nl.coerceIn(0f, maxL)
                                nt = nt.coerceIn(0f, maxT)
                                val (cl, ct) = WallpaperFraming.clampLeftTop(cw, ch, w, h, newZ, nl, nt)
                                zoom = newZ
                                left = cl
                                top = ct
                            }
                        }
                )
            } else {
                Text(
                    text = "加载中…",
                    style = LxTheme.type.meta,
                    color = Color.White.copy(alpha = 0.7f),
                    modifier = Modifier.align(Alignment.Center),
                )
            }

            // 顶栏：关闭（左） / 标题（中） / 完成胶囊（右）
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                        .clickable(onClick = onCancel),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LxIcons.Close,
                        contentDescription = "取消",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = title,
                        style = LxTheme.type.body,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                LxPressSurface(
                    onClick = {
                        if (boxSize.width <= 0 || boxSize.height <= 0) {
                            onCancel()
                            return@LxPressSurface
                        }
                        val (cw, ch) = coverSize(natural)
                        val w = boxSize.width.toFloat()
                        val h = boxSize.height.toFloat()
                        val z = zoom.coerceIn(WallpaperFraming.MIN_ZOOM, WallpaperFraming.MAX_ZOOM)
                        val (cl, ct) = WallpaperFraming.clampLeftTop(cw, ch, w, h, z, left, top)
                        onConfirm(
                            z,
                            WallpaperFraming.alignFromLeft(cw, w, z, cl),
                            WallpaperFraming.alignFromLeft(ch, h, z, ct),
                        )
                    },
                    shape = CircleShape,
                    color = Color.White,
                    modifier = Modifier.height(38.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = confirmLabel,
                            style = LxTheme.type.label,
                            color = Color(0xFF14161A),
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            // 底部：提示 + 复原胶囊
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "双指缩放 · 拖动调整位置",
                    style = LxTheme.type.meta,
                    color = Color.White.copy(alpha = 0.88f),
                )
                Spacer(Modifier.height(10.dp))
                LxPressSurface(
                    onClick = {
                        val (cw, ch) = coverSize(natural)
                        val w = boxSize.width.toFloat()
                        val h = boxSize.height.toFloat()
                        zoom = WallpaperFraming.MIN_ZOOM
                        left = WallpaperFraming.leftFromAlign(cw, w, WallpaperFraming.MIN_ZOOM, 0f)
                        top = WallpaperFraming.leftFromAlign(ch, h, WallpaperFraming.MIN_ZOOM, 0f)
                    },
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.4f),
                    modifier = Modifier.height(38.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "复原",
                            style = LxTheme.type.label,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WallpaperEditorPreview(
    path: String,
    kind: WallpaperKind,
    coverW: Float,
    coverH: Float,
    zoom: Float,
    left: Float,
    top: Float,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    Box(modifier = modifier.clipToBounds()) {
        Box(
            modifier = Modifier
                .requiredSize(
                    with(density) { coverW.toDp() },
                    with(density) { coverH.toDp() },
                )
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = zoom
                    scaleY = zoom
                    translationX = -left * zoom
                    translationY = -top * zoom
                }
        ) {
            when (kind) {
                WallpaperKind.VIDEO -> {
                    val poster = rememberVideoPoster(path, maxSide = 1440)
                    if (poster != null) {
                        Image(
                            bitmap = poster.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Box(Modifier.fillMaxSize().background(Color(0xFF1B1E26)))
                    }
                }
                else -> {
                    val file = remember(path) { File(path) }
                    Image(
                        painter = rememberAsyncImagePainter(wallpaperImageRequest(context, file)),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
        // 顶部/底部微弱渐变，保证白色按钮在亮色壁纸上也看得清
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.42f),
                        0.16f to Color.Transparent,
                        0.82f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.42f),
                    )
                )
        )
    }
}

// ==================== 设置行组件 ====================

@Composable
private fun SurfaceCard(content: @Composable () -> Unit) {
    val colors = LxTheme.colors
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LxRadius.lg)
            .background(colors.surfaceElevated.copy(alpha = 0.55f)),
    ) {
        content()
    }
}

@Composable
private fun DividerLine() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    )
}

@Composable
private fun WallpaperValueRow(
    title: String,
    value: String,
    onClick: () -> Unit,
) {
    val colors = LxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = LxTheme.type.body,
            color = colors.textPrimary,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = LxTheme.type.meta,
            color = colors.textTertiary,
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = LxIcons.ChevronRight,
            contentDescription = null,
            tint = colors.iconMuted,
            modifier = Modifier.size(18.dp),
        )
    }
}

@Composable
private fun WallpaperSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val colors = LxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = LxTheme.type.body,
                color = colors.textPrimary,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                )
            }
        }
        LxSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@Composable
private fun WallpaperSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onChange: (Float) -> Unit,
) {
    val colors = LxTheme.colors
    Column(modifier = Modifier.padding(vertical = 4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = LxTheme.type.body,
                color = colors.textPrimary,
            )
            Text(
                text = valueText,
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )
        }
        LxSlider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            steps = steps,
            colors = SliderDefaults.colors(
                thumbColor = colors.accent,
                activeTrackColor = colors.accent,
            ),
        )
    }
}

/**
 * 兼容旧版的预设模型
 */
data class ThemePreset(
    val id: String = "",
    val name: String = "",
    val backgroundImageUri: String? = null,
)
