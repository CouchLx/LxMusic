package com.example.lxmusic.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.lxmusic.data.SettingsRepository
import com.example.lxmusic.ui.design.LxTheme
import com.example.lxmusic.ui.design.lxClickable
import com.example.lxmusic.ui.icons.LxIcons

/**
 * 「页面布局 → 底栏与页面」底部面板：
 * 低频的设备级观感设置（底栏形态 / 高度 / 不透明度 / 指示器 / 我的页面样式），
 * 不再堆在外观页里。内容复用 [GlobalAppearanceGroup]。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceLayoutSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { SettingsRepository.get(context) }
    val colors = LxTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.canvas,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = "底栏与页面",
                        style = LxTheme.type.title,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = "设备级观感，不随主题包导出",
                        style = LxTheme.type.meta,
                        color = colors.textTertiary,
                    )
                }
                Icon(
                    imageVector = LxIcons.Close,
                    contentDescription = "关闭",
                    tint = colors.iconMuted,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .lxClickable(onClick = onDismiss)
                        .padding(8.dp),
                )
            }
            Spacer(Modifier.height(8.dp))
            GlobalAppearanceGroup(repo = repo, accent = colors.accent, context = context)
        }
    }
}
