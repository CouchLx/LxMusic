package com.example.lxmusic.ui.settings

import com.example.lxmusic.ui.icons.LxIcons

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FileDownload
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Storefront
import com.example.lxmusic.ui.design.LxAlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.ui.design.LxCoverStyle
import com.example.lxmusic.ui.design.LxTagStyle
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.LxThemePacks
import com.example.lxmusic.ui.design.ThemePack
import com.example.lxmusic.ui.design.ThemePackException
import com.example.lxmusic.ui.design.ThemePackJson
import com.example.lxmusic.ui.design.ThemePackStore
import kotlinx.coroutines.launch
import com.example.lxmusic.ui.theme.LxRadius
import com.example.lxmusic.ui.theme.LxSpacing

/**
 * 「主题包」区块：内置包 + 已安装包，点行即应用。
 *
 * 缩略图不是截图，而是用该包自己的种子色现画的 30dp 小图：
 * 浅底 + 主色圆点 + 一圈描边。新增包零素材成本，也永远不会和实际效果不一致。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
internal fun ThemePackSection(
    modifier: Modifier = Modifier,
    openStudioRequest: Int = 0,
    openStudioGroupIndex: Int = 0,
) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository.get(context) }

    // 读一次 revision，安装/删除后自动重组
    ThemePackStore.revision
    val userPacks = remember(ThemePackStore.revision) { ThemePackStore.userPacks(context) }
    val activeId = repo.themePackId

    var editorText by remember { mutableStateOf<String?>(null) }
    var studioOpen by remember { mutableStateOf(false) }
    // 从哪一行打开创作器：null = 新建（用当前生效的包做起点）
    var studioInitial by remember { mutableStateOf<ThemePack?>(null) }
    var studioInitialGroup by remember { mutableStateOf(0) }

    LaunchedEffect(openStudioRequest) {
        if (openStudioRequest > 0) {
            studioInitial = null
            studioInitialGroup = openStudioGroupIndex
            studioOpen = true
        }
    }
    // 当前打开"更多操作"抽屉的包（一次只处理一个）
    var menuPack by remember { mutableStateOf<ThemePack?>(null) }
    var deleteTarget by remember { mutableStateOf<ThemePack?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var editorError by remember { mutableStateOf<String?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: throw ThemePackException("读不到文件内容")
            val name = uri.lastPathSegment
            val pack = ThemePackStore.install(context, bytes, name)
            applyPack(context, repo, pack)
            Toast.makeText(context, "已导入并启用「${pack.name}」", Toast.LENGTH_SHORT).show()
        }.onFailure { e ->
            Toast.makeText(context, "导入失败：${e.message ?: "未知错误"}", Toast.LENGTH_LONG).show()
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        LxThemePacks.all().forEach { pack ->
            ThemePackRow(
                pack = pack,
                isBuiltIn = true,
                selected = activeId == pack.id,
                onClick = {
                    // 选包 = 整套一起换：包含默认的「晨雾蓝」也写实 id，
                    // 否则会掉回用户自定义种子色，包名和实际配色对不上。
                    applyPack(context, repo, pack)
                },
                onMenu = { menuPack = pack },
            )
        }

        userPacks.forEach { pack ->
            ThemePackRow(
                pack = pack,
                isBuiltIn = false,
                selected = activeId == pack.id,
                onClick = {
                    applyPack(context, repo, pack)
                },
                onMenu = { menuPack = pack },
            )
        }

        Spacer(Modifier.height(4.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(LxTheme.colors.hairline.copy(alpha = LxTheme.colors.hairline.alpha * 0.6f)),
        )
        Spacer(Modifier.height(4.dp))

        ActionRow(
            icon = LxIcons.Add,
            title = "打开主题工坊",
            subtitle = "调颜色 / 材质 / 组件",
        ) {
            studioInitial = null
            studioInitialGroup = 0
            studioOpen = true
        }
        ActionRow(
            icon = LxIcons.FileUpload,
            title = "导入主题包（.zip / .json）",
            subtitle = "",
        ) {
            picker.launch(arrayOf("application/zip", "application/json", "text/plain", "*/*"))
        }
    }

    if (studioOpen) {
        androidx.compose.ui.window.Dialog(
            onDismissRequest = { studioOpen = false },
            properties = androidx.compose.ui.window.DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxSize(),
                // 现代化皮肤跟「外观与个性化」同底色；原生皮肤保持工坊原来的 canvas
                color = if (
                    com.example.lxmusic.ui.theme.LocalLxChrome.current.skin ==
                    com.example.lxmusic.ui.theme.LxSkin.Modern
                ) {
                    androidx.compose.material3.MaterialTheme.colorScheme.background
                } else {
                    LxTheme.colors.canvas
                },
            ) {
                ThemePackStudio(
                    context = context,
                    initial = studioInitial ?: remember(activeId, ThemePackStore.revision) {
                        activeId?.let { id -> ThemePackStore.find(context, id) }
                    },
                    initialGroup = studioInitialGroup,
                    onSaved = { pack ->
                        applyPack(context, repo, pack)
                        studioOpen = false
                        Toast.makeText(context, "已保存并启用「${pack.name}」", Toast.LENGTH_SHORT).show()
                    },
                    onOpenJson = { json ->
                        studioOpen = false
                        editorError = null
                        editorText = json
                    },
                    onCancel = { studioOpen = false },
                )
            }
        }
    }

    // ---------- 每个主题包的「更多操作」抽屉（对齐 dsh-Go：一个菜单键 → 二次操作） ----------
    val menu = menuPack
    val scope = rememberCoroutineScope()
    // 抽屉还在收起来的动画里就开新窗口（全屏创作器 / AlertDialog），新窗口会被一起带走；
    // 所以统一"先把抽屉收完，再执行动作"。
    fun actAfterSheetHide(action: () -> Unit) {
        scope.launch {
            runCatching { sheetState.hide() }
            menuPack = null
            action()
        }
    }
    if (menu != null) {
        val isBuiltIn = LxThemePacks.all().any { it.id == menu.id }
        PackActionsSheet(
            pack = menu,
            selected = activeId == menu.id,
            isBuiltIn = isBuiltIn,
            sheetState = sheetState,
            onDismiss = { menuPack = null },
            onEditStudio = {
                actAfterSheetHide {
                    studioInitial = menu
                    studioOpen = true
                }
            },
            onEditJson = {
                actAfterSheetHide {
                    editorError = null
                    editorText = ThemePackJson.toJson(menu)
                }
            },
            onExport = {
                actAfterSheetHide {
                    runCatching { ThemePackStore.exportZip(context, menu) }
                        .onSuccess {
                            Toast.makeText(context, "已导出：${it.absolutePath}", Toast.LENGTH_LONG).show()
                        }
                        .onFailure {
                            Toast.makeText(context, "导出失败：${it.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            },
            onDelete = if (isBuiltIn) {
                null
            } else {
                { actAfterSheetHide { deleteTarget = menu } }
            },
        )
    }

    // ---------- 删除二次确认（内置包不给删，用户包才问） ----------
    val deleting = deleteTarget
    if (deleting != null) {
        LxAlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除主题包？") },
            text = { Text("「${deleting.name}」会从本机移除，已导出的 .zip 不受影响。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        ThemePackStore.remove(context, deleting.id)
                        if (repo.themePackId == deleting.id) repo.themePackId = null
                        deleteTarget = null
                        Toast.makeText(context, "已删除「${deleting.name}」", Toast.LENGTH_SHORT).show()
                    },
                ) { Text("删除", color = LxTheme.colors.accent) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            },
            containerColor = LxTheme.colors.surface,
            titleContentColor = LxTheme.colors.textPrimary,
            textContentColor = LxTheme.colors.textSecondary,
        )
    }

    val draft = editorText
    if (draft != null) {
        ModalBottomSheet(
            onDismissRequest = { editorText = null },
            containerColor = LxTheme.colors.surface,
        ) {
            ThemePackEditor(
                text = draft,
                error = editorError,
                onTextChange = {
                    editorText = it
                    editorError = null
                },
                onCancel = { editorText = null },
                onSave = {
                    runCatching {
                        val pack = ThemePackJson.parse(draft)
                        ThemePackStore.install(context, draft.toByteArray(), null)
                        applyPack(context, repo, pack)
                        editorText = null
                        Toast.makeText(context, "已保存并启用「${pack.name}」", Toast.LENGTH_SHORT).show()
                    }.onFailure { e ->
                        editorError = e.message ?: "格式有误"
                    }
                },
            )
        }
    }
}

// ---------------------------------------------------------------------------

@Composable
private fun ThemePackRow(
    pack: ThemePack,
    isBuiltIn: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onMenu: () -> Unit,
) {
    val colors = LxTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LxRadius.md)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemePackThumb(pack = pack, selected = selected)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = pack.name,
                style = LxTheme.type.headline,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pack.description,
                style = LxTheme.type.meta,
                color = colors.textTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            // 不点菜单也能看出这个包会改什么：来源 / 材质（+外壳、组件）
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                packMetaChips(pack, isBuiltIn = isBuiltIn).forEach { chip ->
                    Text(
                        text = chip,
                        style = LxTheme.type.label,
                        color = colors.textSecondary,
                        maxLines = 1,
                        modifier = Modifier
                            .clip(RoundedCornerShape(5.dp))
                            .background(colors.textTertiary.copy(alpha = 0.10f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                }
            }
        }
        if (selected) {
            Icon(
                imageVector = LxIcons.Check,
                contentDescription = "当前主题包",
                tint = colors.accent,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(4.dp))
        }
        // 一个"更多"键：编辑 / JSON / 导出 / 删除都在里面（和 dsh-Go 一致）
        Box(
            modifier = Modifier
                // 视觉 20dp，点击热区补到 44dp，避免点不中
                .size(44.dp)
                .clip(CircleShape)
                .clickable(onClick = onMenu),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = LxIcons.MoreVert,
                contentDescription = "主题包操作",
                tint = colors.textTertiary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** 主题包行里的参数小标签：来源 / 材质（非默认时补外壳、封面、标签）。圆角已不在工坊里编辑，不再展示。 */
private fun packMetaChips(pack: ThemePack, isBuiltIn: Boolean): List<String> {
    val chips = mutableListOf<String>()
    if (!isBuiltIn) chips += "自定义"
    // 皮肤不再随主题包切换（工坊里固定 Follow），不再给每个包都挂一条"跟随当前皮肤"
    when (pack.skin) {
        com.example.lxmusic.ui.design.PackSkin.Modern -> chips += "现代化"
        com.example.lxmusic.ui.design.PackSkin.Native -> chips += "原生"
        com.example.lxmusic.ui.design.PackSkin.Follow -> Unit
    }
    chips += pack.material.label
    pack.chromeMaterial?.let { chrome ->
        if (chrome != pack.material) chips += "外壳 ${chrome.label}"
    }
    when (pack.coverStyle) {
        LxCoverStyle.Circle -> chips += "圆形封面"
        LxCoverStyle.Vinyl -> chips += "黑胶封面"
        LxCoverStyle.Rounded -> chips += "圆角封面"
        LxCoverStyle.Default -> Unit
    }
    when (pack.tagStyle) {
        LxTagStyle.Pill -> chips += "胶囊标签"
        LxTagStyle.Badge -> chips += "角标标签"
        LxTagStyle.Text -> chips += "纯文字标签"
        LxTagStyle.Default -> Unit
    }
    return chips
}

/**
 * 主题包的二次操作抽屉：一个入口收掉"编辑 / 导出 / 删除"，
 * 顶部把包的身份和参数（材质、外壳、封面、标签）摊开，避免用户猜。
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun PackActionsSheet(
    pack: ThemePack,
    selected: Boolean,
    isBuiltIn: Boolean,
    sheetState: SheetState,
    onDismiss: () -> Unit,
    onEditStudio: () -> Unit,
    onEditJson: () -> Unit,
    onExport: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    val colors = LxTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ThemePackThumb(pack = pack, selected = selected)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = pack.name,
                            style = LxTheme.type.title,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (selected) {
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "使用中",
                                style = LxTheme.type.label,
                                color = colors.accent,
                                modifier = Modifier
                                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(6.dp))
                                    .background(colors.accent.copy(alpha = 0.12f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                    Text(
                        text = pack.description,
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // 参数摘要：一眼看出这个包到底改了什么
            Text(
                text = packMetaLine(pack),
                style = LxTheme.type.meta,
                color = colors.textTertiary,
            )

            Spacer(Modifier.height(14.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(colors.hairline.copy(alpha = colors.hairline.alpha * 0.6f)),
            )
            Spacer(Modifier.height(6.dp))

            ActionRow(
                icon = LxIcons.Create,
                title = if (isBuiltIn) "另存一份" else "编辑主题包",
                subtitle = if (isBuiltIn) "保存后成为你的主题包" else "",
                onClick = onEditStudio,
            )
            ActionRow(
                icon = LxIcons.Code,
                title = if (isBuiltIn) "查看 theme.json" else "用 JSON 编辑",
                subtitle = "",
                onClick = onEditJson,
            )
            ActionRow(
                icon = LxIcons.FileDownload,
                title = "导出主题包",
                subtitle = "打包为 .zip",
                onClick = onExport,
            )
            if (onDelete != null) {
                ActionRow(
                    icon = LxIcons.Delete,
                    title = "删除主题包",
                    subtitle = "不可恢复",
                    danger = true,
                    onClick = onDelete,
                )
            }
        }
    }
}

/** 参数摘要：自定义 · 卡片 纸面 · 圆形封面 · 胶囊标签 */
private fun packMetaLine(pack: ThemePack): String {
    val cover = when (pack.coverStyle) {
        LxCoverStyle.Default -> "默认封面"
        LxCoverStyle.Rounded -> "圆角封面"
        LxCoverStyle.Circle -> "圆形封面"
        LxCoverStyle.Vinyl -> "黑胶封面"
    }
    val tag = when (pack.tagStyle) {
        LxTagStyle.Default -> "默认标签"
        LxTagStyle.Text -> "文字标签"
        LxTagStyle.Pill -> "胶囊标签"
        LxTagStyle.Badge -> "角标标签"
    }
    val builtIn = LxThemePacks.all().any { it.id == pack.id }
    val parts = mutableListOf<String>()
    if (!builtIn) parts += "自定义"
    parts += "卡片 ${pack.material.label}"
    pack.chromeMaterial?.let { chrome ->
        if (chrome != pack.material) parts += "外壳 ${chrome.label}"
    }
    parts += cover
    parts += tag
    when (pack.skin) {
        com.example.lxmusic.ui.design.PackSkin.Modern -> parts += "现代化皮肤"
        com.example.lxmusic.ui.design.PackSkin.Native -> parts += "原生皮肤"
        com.example.lxmusic.ui.design.PackSkin.Follow -> Unit
    }
    return parts.joinToString(" · ")
}

@Composable
private fun ThemePackThumb(pack: ThemePack, selected: Boolean) {
    val colors = LxTheme.colors
    val bg = LxThemePacks.thumbnailBackground(pack, colors.isDark)
    val accent = LxThemePacks.accentOf(pack)
    // 缩略图也体现圆角系数，圆润/方正一眼可辨
    val shape = RoundedCornerShape((10f * pack.cornerScale).coerceIn(4f, 14f).dp)
    val dotShape = when (pack.coverStyle) {
        LxCoverStyle.Circle, LxCoverStyle.Vinyl -> CircleShape
        else -> LxRadius.xs
    }

    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(bg, bg.copy(alpha = 0.75f))))
            .border(
                width = if (selected) 1.8.dp else 1.dp,
                color = if (selected) accent else accent.copy(alpha = if (colors.isDark) 0.35f else 0.22f),
                shape = shape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(7.dp)
                .clip(dotShape)
                .background(accent),
        )
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String? = null,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = LxTheme.colors
    val dangerColor = Color(0xFFD1462F)
    val iconTint = when {
        danger -> dangerColor
        badge == null -> colors.accent
        else -> colors.textTertiary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(LxRadius.md)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = LxTheme.type.body,
                color = if (danger) dangerColor else colors.textPrimary,
                maxLines = 1,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = LxTheme.type.meta,
                    color = colors.textTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (badge != null) {
            Text(
                text = badge,
                style = LxTheme.type.label,
                color = colors.textTertiary,
                modifier = Modifier
                    .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(6.dp))
                    .background(colors.textTertiary.copy(alpha = 0.10f))
                    .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

@Composable
private fun ThemePackEditor(
    text: String,
    error: String?,
    onTextChange: (String) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit,
) {
    val colors = LxTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
    ) {
        Text("编辑 theme.json", style = LxTheme.type.title, color = colors.textPrimary)
        Spacer(Modifier.height(4.dp))
        Text(
            "字段：palette.seed / material / chromeMaterial / components",
            style = LxTheme.type.meta,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 220.dp, max = 380.dp)
                .clip(com.example.lxmusic.ui.design.LxTheme.shapes.rounded(14.dp))
                .background(colors.surfaceElevated)
                .padding(LxSpacing.m),
        ) {
            BasicTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = colors.textPrimary,
                ),
                cursorBrush = SolidColor(colors.accent),
            )
        }

        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(text = error, style = LxTheme.type.meta, color = colors.accent)
        }

        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(colors.accent)
                    .clickable(onClick = onSave),
                contentAlignment = Alignment.Center,
            ) {
                Text("保存并启用", style = LxTheme.type.headline, color = colors.onAccent)
            }
            Spacer(Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(23.dp))
                    .background(colors.surfaceElevated)
                    .clickable(onClick = onCancel),
                contentAlignment = Alignment.Center,
            ) {
                Icon(LxIcons.Close, contentDescription = null, tint = colors.textTertiary, modifier = Modifier.size(20.dp))
            }
        }
    }
}


// ---------------------------------------------------------------------------
// 主题包自带的皮肤：启用包时一并切过去
// ---------------------------------------------------------------------------

/** 所有入口共用：启用包、关闭动态取色，并应用包携带的皮肤套餐。 */
private fun applyPack(
    context: android.content.Context,
    repo: SettingsRepository,
    pack: ThemePack,
) {
    repo.themePackId = pack.id
    repo.dynamicColor = false
    // 启用包后材质恢复「跟随主题包」：清掉之前的手动覆盖，由包的卡片/外壳材质决定。
    repo.uiMaterial = ""
    repo.chromeMaterial = ""
    // 不再改动皮肤（原生 / 现代化）：主题包只影响配色、材质与组件形态，
    // 用户当前选的是原生就保持原生，是现代化就保持现代化。
}

/**
 * 把主题包的皮肤写进设置。
 *
 * 为什么需要这一步：主题包里的「配色 / 圆角 / 材质 / 组件形态」只在**现代化皮肤**下被消费
 * （MainActivity 里 4 处 isModernThemeActive 门禁）。包不带皮肤信息时，用户在原生皮肤下
 * 改工坊完全看不到变化 —— 这就是之前"改了没反应"的根因。
 *
 * · Modern → themeMode=modern + 液态玻璃 + 悬浮底栏（"现代化磨砂"整套）
 * · Native → themeMode=dynamic + 关玻璃 + 贴底底栏
 * · Follow → 不动用户选择
 */
internal fun applyPackSkin(
    context: android.content.Context,
    repo: SettingsRepository,
    pack: ThemePack,
) {
    when (pack.skin) {
        com.example.lxmusic.ui.design.PackSkin.Modern -> {
            repo.themeMode = "modern"
            repo.floatingBottomBar = true
            repo.liquidGlass = true
            // 液态玻璃的实时状态还存在单独一份 prefs 里，得一起写，否则要重启才生效
            com.example.lxmusic.data.LiquidGlassSettings(context).saveEnabled(true)
        }

        com.example.lxmusic.ui.design.PackSkin.Native -> {
            repo.themeMode = "dynamic"
            repo.floatingBottomBar = false
            repo.liquidGlass = false
            com.example.lxmusic.data.LiquidGlassSettings(context).saveEnabled(false)
        }

        com.example.lxmusic.ui.design.PackSkin.Follow -> Unit
    }
}

/**
 * 由现有包复制一份、只换种子色，保存并立即启用。
 *
 * 用在「配色」里改色时发现主题包正在生效：不再静默退出包，而是把包（含圆角 / 材质 /
 * 皮肤 / 组件形态）复制成用户自己的包，只替换配色 —— 用户看到的就是"只改颜色，别的都没变"。
 */
internal fun duplicatePackAsUser(
    context: android.content.Context,
    repo: SettingsRepository,
    source: ThemePack,
    description: String,
): ThemePack {
    val copy = source.copy(
        id = "studio-" + java.util.UUID.randomUUID().toString().replace("-", "").take(10),
        name = "${source.name} · 我的",
        description = description,
    )
    ThemePackStore.save(context, copy)
    repo.themePackId = copy.id
    return copy
}

internal fun duplicatePackWithSeed(
    context: android.content.Context,
    repo: SettingsRepository,
    source: ThemePack,
    seedHex: String,
): ThemePack {
    val copy = duplicatePackAsUser(
        context = context,
        repo = repo,
        source = source,
        description = "从「${source.name}」复制，只改了配色",
    ).copy(seedHex = seedHex.removePrefix("#").uppercase())
    ThemePackStore.save(context, copy)
    repo.themePackId = copy.id
    repo.dynamicColor = false
    return copy
}
