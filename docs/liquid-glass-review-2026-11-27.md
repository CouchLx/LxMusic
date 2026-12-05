# 液态玻璃（Backdrop）上游更新 + Lxmusic 实现审查

日期：2026-11-27　范围：`Kyant0/AndroidLiquidGlass` 上游、官方文档（kyant.gitbook.io/backdrop）、`Lxmusic` 当前实现

---

## 一、上游更新了什么

仓库已从「Android 专用示例」转为 **Compose Multiplatform 的 Backdrop 库**，默认分支变成 `kmp`（另保留 `android` 分支），文档独立到 GitBook。

| 时间 | 事件 | 实质影响 |
|---|---|---|
| 2026-05-28 | `Bump to 2.0.0` | 大版本，API 定稿（`drawBackdrop` / `drawPlainBackdrop` / `lens` / `highlight` / `shadow` / `innerShadow` / `exportedBackdrop`） |
| 2026-08-26 | `Update dependencies`（= 发布 **2.0.1**） | 只改 gradle/wrapper，**库代码零变化** |
| 2026-11-12 | `fix(backdrop): pass centered coordinates to radiusAt`（PR #134）<br>`style: drop shader comments` | 折射 SDF 里按象限取角半径时用了未居中的坐标。**只影响四角半径不一致的形状**（对称形状/胶囊完全无感）。**尚未发版**，2.0.1 里没有 |

Maven Central 现状：

- `io.github.kyant0:backdrop` → **2.0.1**（2026-08-26）
- `io.github.kyant0:shapes` → **1.2.1**
- Lxmusic 锁的是 `backdrop 2.0.0-alpha03` + `shapes 1.2.0`（见 `Lxmusic/gradle/libs.versions.toml`）

**结论：没有新增"液态玻璃"能力。** alpha03 → 2.0.1 只是内部重构（PlatformCapabilities、KMP 拆分、`RuntimeShader` 抽象），对 Lxmusic 现有调用是编译兼容的。

本地 `AndroidLiquidGlass-2.0.0/` 源码目录实际 ≈ 2.0.1（与上游 HEAD 只差 `backdrop/build.gradle.kts` 和上面那个 `Shaders.kt` 修复），所以「拿本地源码编」等于 2.0.1 且缺 11-12 的修复。

### 官方文档里的硬约束（很多人栽在这）

1. **效果顺序必须是** `color filter ⇒ blur ⇒ lens`（`vibrancy()` → `blur()` → `lens()`）。Lxmusic 顺序是对的。
2. `lens(refractionHeight, refractionAmount)`：`height ∈ [0, shape.minCornerRadius]`，**超过会在部分角上出现断裂/接缝**；`amount ∈ [0, size.minDimension]`。`shape` 必须可解析成角半径（`CornerBasedShape` 或 kyant `RoundedRectangularShape`）。
3. 交互缩放要写进 `drawBackdrop(layerBlock = { ... })`，**不能**写在外层 `graphicsLayer`，否则背板会跟着一起缩放（背板错位）。
4. **不要在 `layerBackdrop(x)` 的子树里再用 `x` 当 backdrop** → 自采样死循环，直接 `Fatal signal 11 (SIGSEGV) in RenderThread`。需要"玻璃叠玻璃"时用 `exportedBackdrop`。
5. `vibrancy()` 等价于 `colorControls(saturation = 1.5f)`。
6. 官方教程的参考配方：`vibrancy() + blur(4dp) + lens(16dp, 32dp)`，表面 `Color.White.copy(alpha = 0.5f)`；官方 Demo（`LiquidBottomTabs`）用 `vibrancy() + blur(8dp) + lens(24dp,24dp)`，表面 `0.4` 中性色，指示器 `lens(10dp,14dp, chromaticAberration = true)`。

---

## 二、Lxmusic 现在到底哪几处是玻璃

真正生效的（`FloatingBottomBar` → `FloatingGlassBottomBar` / `FloatingGlassPlayerCapsule`，原生主题 → `MiniPlayerBar`，顶栏 → `ModernCapsuleContainer`）：

| 表面 | 文件 | vibrancy | blur | lens | 表面色 alpha | 高光 alpha |
|---|---|---|---|---|---|---|
| 悬浮底栏外壳 | `FloatingGlassBottomBar.kt:256` | ✔ | 4dp | 24/24 | `surfaceContainer` **0.18** | 1f |
| 底栏指示器（水滴） | `FloatingGlassBottomBar.kt:347` | — | — | 10/14 + **depthEffect** | — | 随按压 |
| 播放条胶囊 | `FloatingGlassPlayerCapsule.kt:149` | ✔ | 4dp | 24/24 | `surfaceContainer`×opacity | 1f |
| 迷你播放条（原生） | `MiniPlayerBar.kt:288` | ✔ | 4dp | 24/24 | `surfaceContainer` **0.24** | **0.12 / 0.22** |
| 顶栏圆胶囊 | `ModernHomeTopBar.kt:715` | ✔ | 4dp | **22/22** | `surfaceContainer` **0.18** | 1f |

而**没生效**的（死代码）：`KernelSuAlignedBottomBar.kt` 及其 `KernelSuBottomBarShell` / `KernelSuBottomBarIndicatorLayer` / `BottomBarGlassMaterialPolicy` / `BottomBarResolvers` 的玻璃分支（这一整套是「对齐 BiliPai」的 BILIPAI_TUNED / IOS26_REFINED 预设，全项目无调用点）、`LiquidGlassSettingsScreen.kt`（无入口）、`LiquidGlassBackgroundModifier.kt` 里的 AGSL 「scroll 波纹折射」（无调用点）、`LiquidGlassConfig/Intensity/Preset`、两个 `.backup` 文件。

---

## 三、问题清单（按对观感的影响排序）

### P0-1　玻璃"太透、太薄"，所以看着不像玻璃

`FloatingGlassBottomBar.kt:147` 表面色只给了 `surfaceContainer @0.18`，配 4dp 模糊。官方 Demo 是 **0.4 中性色 + 8dp**，教程是 **0.5 + 4dp**。

透明度过低时，`vibrancy()` 提的饱和度、`lens` 的边缘折射都被背景图直接穿透，视觉上退化成"一块半透明色块"，这就是"差一点意思"的第一来源。

### P0-2　同一套材质，四处参数各不相同

0.18 / 0.24 / 0.18 的表面，1f / 0.12 的高光，4dp 全一样但阴影 0.06 / 0.12 / 0.1 各写各的。底栏和播放条并排出现时，两条边的"厚薄"和"反光"对不上，看起来像两套 UI 拼在一起。

`MiniPlayerBar.kt:297` 把高光压到 `0.12 / 0.22`，基本等于没有边缘反光——玻璃最重要的"边缘亮线"消失了。

### P0-3　指示器把色散传成了景深（参数按位置错位）

`FloatingGlassBottomBar.kt:353`：

```kotlin
lens(10.dp.toPx() * progress, 14.dp.toPx() * progress, true)
```

第三个位置参数是 `depthEffect`，不是色散。官方 Demo 是 `chromaticAberration = true`（`depthEffect` 保持 false）。

结果是水滴在按压时"鼓起来"但**没有色边**——少了那圈彩边，玻璃的"液体感"就少一半。建议改成 `lens(h, a, chromaticAberration = true)`（想更明显再加 `depthEffect = true`，但两个同时开会糊）。

### P0-4　顶栏圆胶囊违反 `lens` 的半径约束

`ModernHomeTopBar.kt:715` 用 `CircleShape`，容器高度 42dp（`ModernHomeTopBar.kt:453`、`548`），角半径 = 21dp，但 `lens(22dp, 22dp)`。

文档明确：`height > minCornerRadius` 会在角上出现不连续。21 vs 22 只差 1dp，但圆形边缘四个象限都有接缝，且这种接缝会随缩放/滚动闪。建议 `lens(16dp, 20dp)`（height 留余量），或把胶囊抬到 44dp。

### P1-1　设置页整套「预设 / 强度」是空转的

- `LiquidGlassSettingsScreen.kt` 全项目**无调用点**，用户进不去；
- 即便进去，写入的是 `liquid_glass_settings` 这组 prefs（`intensity/preset/refract/blur/corner/…`），**渲染端一个都没读**。`MainActivity.kt:1126-1127` 只取了 `_enabled`；
- 底栏实际用的是硬编码的 `BILIPAI_TUNED` 规格，而那套又属于死代码。

也就是说：现在"液态玻璃"只有一个开关，用户调不了、也看不出差别 → 自然会觉得"差一点"。

### P1-2　折射"厚度"取的是 1:1，缺凸透镜感

外壳和播放条都是 `lens(24, 24)`。`amount` 只等于 `height` 时是轻微的边缘弯折；教程用的是 `16 / 32`（amount 是 height 的 2 倍），中心会更"凸"、放大更明显。这不是错，是配方选择——想更"苹果"就往 `height 16 / amount 28~32` 调，前提仍是 `height ≤ 角半径`。

### P1-3　900+ 行死代码在误导后续维护

`KernelSu*` 一族（含 `KernelSuAlignedBottomBar.kt.backup`、`LiquidGlassBottomBar.kt.backup`）是另一套完整实现，注释里写着"对齐 BiliPai / 对齐官方"，函数名还是 `resolveBottomBarGlassMaterialSpec(BILIPAI_TUNED)`——**看代码的人（包括以后的你）会以为改这里就生效，实际改的是死路径**。这次审查里我先踩了一遍。

### P1-4　版本落后，且 `shapes` 依赖是空的

`backdrop 2.0.0-alpha03`（`libs.versions.toml`）→ 可升 `2.0.1`（无 API 破坏，纯内部重构，风险很低）。

`io.github.kyant0:shapes:1.2.0` 声明了但**全项目零 import**；`ui/theme/ContinuousRoundedCornerShape.kt` 是自己从 miuix-squircle 抄的连续曲率形状。这带来一个隐性问题：裁剪用 squircle、`lens` 的 SDF 用圆角矩形，四角的折射边缘和实际轮廓对不齐。换成 kyant `Capsule()/ContinuousCapsule` 可让「形状 / 折射 / 高光 / 阴影」走同一套几何。

### P2-1　文案与实现不一致

- `ui/theme/ThemeConfigGuide.md:297` 写 `LiquidGlassTheme.kt`，文件不存在；
- 设置项描述「底栏启用 Shader 流体折射与高级毛玻璃模糊」（`SettingsPage.kt:1578`）——实际是 backdrop 库的 `lens`，不是自研 Shader；那句 AGSL 只在失败/死代码里；
- `README.md:10` 只写了「液态玻璃效果」，没有说明它依赖 Android 12+（模糊）/13+（折射）。

### P2-2　性能

一帧内最多 4 处 `drawBackdrop`（底栏外壳 + 指示器 + 播放胶囊 + 顶栏 2 个圆钮），每处一个离屏 `GraphicsLayer` + `RenderEffect` 链。中低端机上"滑动时掉帧"会被感知成"不跟手"，同样属于"差一点"。建议加一个"高质量玻璃"开关（或按 `Build.VERSION` + 设备等级降级：API<33 只保留模糊，指示器回退成纯色块）。

---

## 四、建议的最小改动集（能立刻看出差别）

| # | 位置 | 现在 | 建议 | 理由 |
|---|---|---|---|---|
| 1 | `FloatingGlassBottomBar.kt:147` | `surfaceContainer @0.18` | 浅色 `Color(0xFFF7F7F9) @0.42` / 深色 `Color(0xFF1B1B1D) @0.40`（或保持主题色但提到 0.35~0.42） | 对齐 Demo 的 0.4，玻璃"立"起来 |
| 2 | `FloatingGlassBottomBar.kt:262` | `blur(4dp)` | `blur(8dp)` | Demo 值；0.18+4dp 太薄 |
| 3 | `FloatingGlassBottomBar.kt:353` | `lens(h,a,true)` | `lens(h, a, chromaticAberration = true)` | 加回色散 |
| 4 | `ModernHomeTopBar.kt:721` | `lens(22,22)` | `lens(16, 20)` | 满足 `height ≤ 角半径(21)` |
| 5 | `MiniPlayerBar.kt:297` | 高光 `0.12/0.22` | `0.7`（或与底栏统一 1f） | 边缘亮线是玻璃的灵魂 |
| 6 | 三处表面 | 0.18/0.24/0.18 | 抽 `LiquidGlassTokens`：surfaceAlpha / blur / lens(h,a) / highlight 一套值 | 材质统一 |
| 7 | `FloatingGlassBottomBar.kt:263` 等 | `lens(24,24)` | `lens(18dp, 28dp)` | 更凸的透镜感（可选，先对比再定） |
| 8 | 死代码 | KernelSu 一族 / SettingsScreen / AGSL / .backup | 删除；`LiquidGlassSettingsScreen` 要么接到设置页"高级"入口并真正驱动参数，要么删 | 减少误导 |
| 9 | `libs.versions.toml` | `alpha03` / `shapes 1.2.0` | `2.0.1` / `shapes 1.2.1`（并用 `Capsule()` 替换自绘 squircle） | 低风险升级 + 几何统一 |
| 10 | 顶栏/底栏 | 无性能开关 | 加"高质量玻璃"开关或按 API/设备降级 | 低端机不掉帧 |

建议顺序：**3 → 1 → 2 → 4 → 5**（纯参数，改动 5 行以内，观感提升最大），再做 **6/8/9**（结构清理），最后 **10**（性能兜底）。

> ⚠️ 2026-11-28 实机校准推翻本节第 1、2 条的表面 alpha / 模糊建议：按官方 Demo 取 `0.40 + 8dp` 在实机上是一块实心板。正确方向见第七节。

---

## 五、一句话总结

上游这两个月**没有新能力**（2.0.1 只换了依赖，11-12 的修复还没发版且只管"四角半径不一致"的形状）；Lxmusic 这边的问题不是"库旧"，而是**用得太保守 + 材质参数散落 + 一半玻璃代码是死路径**：表面太透、模糊太薄、指示器少了色散、顶栏胶囊 lens 超半径、高光被压到看不见、设置页调了不生效。按第四节前 5 条改完，就会从"半透明色块"变成"有厚度、有边光、有水感"的玻璃。

---

## 六、实施记录（2026-11-27 已落地）

备份：`backups/pre-liquid-glass-tune-20261127/`（源码树 217 文件 + `libs.versions.toml` + README 回滚说明）

| 项 | 结果 |
|---|---|
| 统一参数 | 新增 `ui/effect/LiquidGlassTokens.kt`：表面 alpha 0.10/0.12（按主题）、模糊 2dp、外壳 lens 22/30、顶栏 lens 16/26、指示器 lens 10/14、高光 0.95/0.80、内侧暗边 0.12/0.22、阴影 0.07/0.14 |
| 底栏 | `FloatingGlassBottomBar`：表面 0.18 → 0.10；模糊 4 → 2dp；lens 24/24 → 22/30 + 色散；加内侧暗边；指示器 `depthEffect` → `chromaticAberration` |
| 播放胶囊 | `FloatingGlassPlayerCapsule`：与底栏同一套 token，lens 22/30 + 色散 + 内侧暗边 |
| 迷你播放条 | `MiniPlayerBar`：表面 0.24 → 0.10，模糊 4 → 2dp，高光 0.12 → 0.95（边光找回） |
| 顶栏圆钮 | `ModernHomeTopBar`：lens 22/22 → 16/26（不再超过 42dp 圆钮 21dp 的半径），模糊 1.5dp |
| 版本 | `backdrop 2.0.0-alpha03 → 2.0.1`，`shapes 1.2.0 → 1.2.1` |
| 死代码 | 删除 12 个文件：`KernelSu*` 四件套、`BottomBarGlassMaterialPolicy` / `BottomBarResolvers` / `BottomBarPulseTransforms`、`LiquidGlassSettingsScreen`、`LiquidGlassBackgroundModifier`（AGSL）、`LiquidGlassConfig`、两个 `.backup` |
| 设置 API | `LiquidGlassSettings` 从 140 行收敛到 30 行（只留 enabled）；设置项文案改成真实行为（Android 12+ 模糊 / 13+ 折射） |
| 文档 | `ThemeConfigGuide.md` 里不存在的 `LiquidGlassTheme.kt` 换成 `LiquidGlassTokens.kt` |

验证：`:app:compileDebugKotlin` **BUILD SUCCESSFUL**；`:app:assembleDebug` 装机（Xiaomi 14 / Android 15）实拍验证。

后续可选：① 表面色改成中性白/黑（更接近 iOS，但与 Material You 主题色脱钩，需实机对比）；② 用 kyant `shapes` 的 `Capsule()` 替掉自绘 squircle，让裁剪与 lens 用同一套几何；③ 加"高质量玻璃"开关做低端机降级。

---

## 七、实机校准记录（2026-11-28，Xiaomi 14 / Android 15）

第一版按官方 Demo 抄了 `表面 0.40 + 模糊 8dp`，装上手机后**是一块实心灰板**，折射完全不可见。

### 对照实验（决定性）

把 `表面 alpha / 模糊 / 高光 / 阴影` 全部归零、只留 `lens(28,56)` 后重新装机：底栏里能清晰看到**被强烈扭曲、镜像翻转的正文**（"一定要爱你（烟嗓版）"被拉成两行镜像）。

结论：
1. **库没问题**，`drawBackdrop + lens` 一直在工作，`layerBackdrop` 采样也正确；
2. 把玻璃"糊死"的是 **8dp 模糊 + 40% 洗色**：模糊把背景抹成均匀色，洗色再压一层，边缘折射自然看不见。

### 最终配方（实拍确认）

- 表面洗色 **0.10 / 0.12**（只负责文字可读性）
- 模糊 **2dp**（>4dp 背景细节就没了）
- 外壳 lens **22 / 30** + `chromaticAberration = true`（色散是"液态"的视觉签名，30dp 刚好淡淡一圈彩边，40dp 会变成彩虹边）
- 边光 **0.95**、内侧暗边 **10dp / 0.12**（"厚度"来源，缺了像贴纸）
- 顶栏圆钮不加色散（面积小，彩边反而脏）

对比图：[liquid-glass-compare-20261128.png](liquid-glass-compare-20261128.png)（上=0.40+8dp，下=最终）；整屏：[liquid-glass-final-20261128.png](liquid-glass-final-20261128.png)

