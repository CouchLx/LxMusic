package com.example.lxmusic.ui.design

/*
 * Lxmusic 设计系统 —— 仍在使用的组件
 *
 * 说明（2026-12-06 UI 整治）：本文件原为 714 行的组件层（LxPage/LxTopBar/LxMediaRow/
 * LxChip/LxTile… 共 15 个组件），除 LxSongTag 外全部从未被任何页面调用，已删除。
 * 新组件请直接基于 ui/theme 的 Material3 token 与 ui/design/LxDesignSystem 的
 * LxTheme 规格实现，不要再往这里堆"另一套行规格"。
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.lxmusic.ui.theme.LxRadius

// ---------------------------------------------------------------------------
// 歌曲推荐标签：三种形态由主题包的 tagStyle 决定
// ---------------------------------------------------------------------------

@Composable
fun LxSongTag(text: String, modifier: Modifier = Modifier) {
    val colors = LxTheme.colors
    when (LocalLxComponents.current.tagStyle) {
        LxTagStyle.Text -> Text(
            text = text,
            style = LxTheme.type.meta,
            color = colors.accent,
            maxLines = 1,
            modifier = modifier,
        )

        LxTagStyle.Pill -> Box(
            modifier = modifier
                .clip(LxTheme.shapes.pill)
                .background(colors.accentSoft)
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Text(text = text, style = LxTheme.type.label, color = colors.accent, maxLines = 1)
        }

        LxTagStyle.Badge, LxTagStyle.Default -> Box(
            modifier = modifier
                .clip(LxRadius.xs)
                .background(colors.accentSoft)
                .padding(horizontal = 5.dp, vertical = 2.dp),
        ) {
            Text(text = text, style = LxTheme.type.label, color = colors.accent, maxLines = 1)
        }
    }
}