# 主题与配色改造：三原色 + 双皮肤契约

> 改造日期：2026-12-18
> 改造前完整备份：`backups/pre-theme-rewrite-20261218-233413/`（含相关源码与 `worktree.patch`）

## 一、配色模型（现代化主题）

现代化主题只允许三类颜色，页面里不再出现第二、第三个色相：

| 类别 | 角色 | 浅色 | 深色 |
|---|---|---|---|
| 背景 | `background`（页面画布） | `#F6F6F7` | `#0E0F10` |
| 背景 | `surface` / `surfaceContainer*`（卡片、选项块） | `#FFFFFF` 纯白 | `#17181A` |
| 背景 | `surfaceVariant` / `surfaceContainerHighest` | `#F1F1F3` | `#26272A` |
| 按键 | `primary` / `primaryContainer` | 种子色相 + 受控彩度（上限 0.12） | 同色相提亮 |
| 图标/文字 | `onSurface` | `#17181A` | `#F2F2F3` |
| 图标/文字 | `onSurfaceVariant` | `#6B6E76` | `#A6A9B0` |
| 图标/文字 | `outline` / `outlineVariant` | `#D7D8DD` / `#E8E8EC` | `#3A3C41` / `#2A2C30` |

规则：

1. 背景是固定中性色表，**不随种子色染色**；
2. `secondary` / `tertiary` 强制中性灰，不再偏移色相（旧实现 tertiary 会 +42°）；
3. `surfaceContainerLowest/Low/Container/High` 浅色下全部纯白 → 选项块、按钮底、设置行可以拿到纯白；
4. `onPrimary` 根据 WCAG 对比度自动选黑/白，换主色不牺牲可读性。

原生主题不受影响：仍走 materialkolor 的 Material3 tonal 推导。

## 二、双皮肤契约

| | 原生主题 | 现代化主题 |
|---|---|---|
| 配色 | materialkolor M3 tonal | 上述三原色固定表 |
| 图标 | Filled 实心 | Outlined 线性 |
| 字体 | M3 默认 | Lx 6 档字阶 |
| 形状 | M3 默认（4/8/12/16/28） | Lx 圆润形状（10/14/16/20/24） |
| 卡片/选项块 | 着色块 | 纯白卡片 + 细描边 + 轻阴影 |
| 底栏 | 贴底导航栏 | 悬浮胶囊 |

实现位置：

- `ui/design/LxPalette.kt`：现代化三原色引擎
- `ui/design/LxDesignSystem.kt`：`LxColors` 增加 `icon` / `iconMuted`；`LxShapes.toMaterialShapes()`
- `ui/theme/Theme.kt`：现代化下发字阶 + 形状；删除遗留的 `customPrimaryColor` 覆盖分支
- `ui/icons/LxIcons.kt`：皮肤感知图标表（118 个图标，原生 Filled / 现代化 Outlined）；全项目 435 处图标引用统一走 `LxIcons.*`
- `ui/settings/ModernAppearance.kt`：外观页合并为单一入口
- `ui/design/ThemePack.kt`：主题包缩略图改中性白灰底

## 三、外观设置页简化

主界面只保留：

1. **主题风格**：原生 / 现代化
2. **明暗**：浅色 / 深色 / 跟随系统
3. **主题色**：8 个低彩度预设 + 跟随封面 + 自定义主色
4. **高级选项（默认折叠）**：颜色过渡动画、原生取色算法、主题包 / 工坊 / 导入

已从主界面移除：旧的三根色相/亮度/强度滑杆、重复的 16 色预设入口、取色算法入口（现代化下）、工坊与设备观感重复项。

## 四、约定

- 新代码取色统一用 `MaterialTheme.colorScheme` 或 `LxTheme.colors`（背景 / 按键 / 图标三类），不要再写 `Color(0x…)`；
- 新代码取图标统一用 `LxIcons.XXX`，不要直接写 `Icons.Default.XXX`；
- 只有需要跨两套皮肤都生效的参数才放进 `ThemePack`；设备级开关（底栏、明暗、模糊）留在全局设置。
