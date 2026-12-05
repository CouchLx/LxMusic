# Lxmusic 诊断：为什么"全 Material3"用久了没有新鲜感

> 这份文档只讲"为什么现在是这样"，不讲怎么改（改法在 `03-blueprint.md`）。
> 所有数字来自对 `app/src/main/java/com/example/lxmusic/` 的静态统计（`ui/` 下 107 个 `.kt`、51,342 行）。

---

## 0. 一句话结论

**你的项目不缺"效果"，缺"度量"。**

玻璃、mesh 渐变、唱片架、封面飞行，这些都是"效果"，而且其中玻璃的调校精度（见 `docs/liquid-glass-review-2026-11-27.md`）超过绝大多数开源项目。但**效果是不可复用的**——每一屏都要重新决定一次"这个卡片多圆、这行多高、这个标题多大、这段动画多快"。决定次数一多，一致性就崩了，崩了之后用户读到的不是"设计"，而是"拼贴"。

Material3 之所以用久了没新鲜感，是因为它给的是**规范（spec）**，不是**风格（style）**。规范保证你不难看，也保证你和另外十万个 App 长得一样。真正让人"觉得现代"的东西，是规范之上那层**约束**：只允许 3 种圆角、6 种字号、1 个彩色来源、1 张动效表。

---

## 1. 体检表

| 指标 | 现状 | 说明 |
|---|---|---|
| `.dp` 字面量 | **2841** | 平均每 18 行代码一个魔法数 |
| 手写圆角 `RoundedCornerShape(` | **341** 处，**19 种**取值 | 12×93、20×49、8×45、24×37、16×37、10×28、14×20…还有 22/18/14 这类"凭感觉"值 |
| `Color(0x…)` 硬编码 | **319** 处 | 与 1173 处 `colorScheme.` 并行，双轨制 |
| `MaterialTheme.colorScheme.` | 1173 | 颜色是最成熟的一层 |
| `MaterialTheme.typography.` | 596 | 但见下一行 ↓ |
| `Type.kt` 实际自定义 | **1 条**（`bodyLarge`），且 = M3 出厂值 | 净自定义字阶 = 0 |
| `fontSize = ` 字面量 | **109** 处，**18 种**字号（含 10.5 / 11.5 / 12.5 / 13.5 / 14.5 / 18.5 六个半像素） | 字阶名义存在、实际被逐点捅穿 |
| `MaterialTheme.shapes.` | **0** | 从没接入 |
| `AppDimensions.` 引用 | **0** | 18 个尺寸 token 定义完就是死的；而且 `TopCardWidth=130×150` 早已和实际 `168×168` 不符 |
| `tween(` | 167 个，其中 **124 个没写 duration** | 吃 Compose 默认 300ms |
| 显式 tween 时长 | **21 种**（100 / 150 / 200 / 240 / 300 / 420 / 560 / 900 / 9000 / 23000ms…） | |
| `spring(` | 35 个，**23 种参数组合** | 相邻两个 tab 的阻尼比是 0.78 / 0.82 / 0.94 |
| 页面转场 | `SharedTransitionLayout` 0、`enterTransition` 0、`AnimatedNavHost` 0 | 手写 `fadeIn/slideInHorizontally` 大 if-else，位移 `it/14`、`it/18` |
| 图标族 | `Icons.Default` 323 / `Rounded` 47 / `Outlined` 5 / 自绘 6 | 同屏混用 |
| 底栏实现 | 2 套（M3 `NavigationBar` 80dp / 玻璃胶囊 64dp） | 图标 26 同，label 一个默认 12sp 一个 11sp，选中态一个 pill 一个透镜 |
| 顶栏高度 | 3 种（状态栏+54 / +64 / 发现页手工补 `Box`） | 靠"占位 Box + 注释"维持对齐 |
| 歌曲行规格 | 4 套（首页 50dp/r10、发现 46dp/r8、歌单卡 64dp/r8、榜单 `Surface` 无 shape → 直角） | 同一信息层级四种长相 |
| 通用组件库 | `CommonComponents.kt` 423 行（`AppCard/AppAlertDialog/AppButton`…）**调用点 0** | 写了没人用，而且渲染的是 2014 年 M3 紫 |

---

## 2. 六个根因

### 根因一：token 只做了"颜色"一层，其余全是字面量

一个设计系统要有六层：**字 / 形 / 距 / 色 / 层 / 动**。你现在：

| 层 | 状态 |
|---|---|
| 色 | ✅ 真做了（material-kolor + 封面取色 + `MonoTheme` 66 色灰阶） |
| 字 | ❌ `Type.kt` 只改了 `bodyLarge`，值与 M3 默认逐项相同 |
| 形 | ❌ 341 处手写，19 种值，`MaterialTheme.shapes` 从未传入 |
| 距 | ❌ `AppDimensions` 零引用，页面里 `Spacer(height=…)` 280 次 |
| 层 | ⚠️ 只有"表面色"，`shadow()` 全项目 10 次、`tonalElevation` 10 次 |
| 动 | ❌ 无表，23 种弹簧 |

**只有颜色被管住的时候，界面就会呈现"颜色是对的，但一切都松松垮垮"的状态**——这恰好是你截图给人的感觉。

### 根因二：两套主题系统并存，而且第二套是坏的

- 主线：`LxMusicTheme` → `MaterialTheme.colorScheme`（1173 处使用）。
- 副线：`AppThemeConfig.kt` + `getCurrentThemeConfig()`，里面躺着 `#6750A4`（M3 出厂紫）、`#D0BCFF`、`#F5F5F5`、`#121212`。

```kotlin
// CommonComponents.kt:235
fun getCurrentThemeConfig(): AppThemeConfig = getConfig()   // ← 不传任何参数
```

`isFloatingBottomBar` / `isDynamicColor` / `customPrimaryColor` 全部走默认值。也就是说：如果哪天有人真去用 `AppCard`，他拿到的是**和当前主题无关的紫色卡片**。

这解释了为什么 `CommonComponents` 调用点为 0——不是大家不想用，是用了会出错。

### 根因三：同一个信息层级有 4 套长相

"一首歌"这件事，在四个页面是四种规格：

| 页面 | 容器 | 封面 | 标题 |
|---|---|---|---|
| `HomePage.kt:528` | r10 | 50dp / r10 | 15sp |
| `DiscoverPage.kt:978` | r10 | 46dp / r8 | 15sp |
| `PlaylistCard.kt:41` | r12 | 64dp / r8 | `titleMedium` |
| `RankDetailPage.kt:491` | `Surface` 不给 shape（**直角**） | 52dp / r8 | — |

同类元素不统一，用户的潜意识会读到"这不是一个 App"。**这是"拼贴感"最直接的技术来源**，比配色问题严重得多。

### 根因四：视觉层级只靠字号，不靠字重/颜色/留白

你现在建立层级的唯一手段是"字号变大 + 加粗"。证据：`fontWeight = ` 325 次、`lineHeight = ` 只有 21 次、`letterSpacing = ` 10 次。

结果就是：**标题和正文的差别只有大小，一眼看过去是一堆同样密度的字**。而 dsh-Go 的做法是三层叠加：字号（22 vs 15）× 字重（600 vs 400）× 颜色（94% vs 78% vs 56% 透明度），再加留白（分区之间 28dp）。单看任何一层都不明显，叠起来就有"呼吸"。

还有一条中文特有的坑：**500 和 400 在中文上几乎看不出差别**（AOSP 只带 Regular，500 被就近映射）。你写了 5 档字重，用户只看到 2 档。

### 根因五：材质参数是"实拍调"的，但材质本身没有分级

`docs/liquid-glass-review-2026-11-27.md` 里那条实拍结论非常专业：

> 表面 alpha / 模糊 / 高光 / 阴影全部归零、只留 `lens(28,56)` 后，底栏里能清晰看到被强烈扭曲的正文……把玻璃"糊死"的是 **8dp 模糊 + 40% 洗色**。

最终配方：洗色 0.10/0.12 + 模糊 2dp + lens 22/30 + 色散 + 边光 0.95 + 内侧暗边 10dp/0.12。

**问题是：这套配方被用在了 4~5 个地方（底栏、播放胶囊、迷你播放条、两个顶栏圆钮），每一处都是"悬浮 chrome"。** 而一个界面里，如果所有东西都是玻璃，玻璃就不再是"贵"，而是"糊"。dsh-Go 的 tier 划分恰好相反：

| 层级 | 模糊 | 理由 |
|---|---|---|
| chrome（浮在滚动内容上） | ✅ | 需要实时采样 |
| sheet（弹层/菜单） | ✅ | 同上 |
| card（躺在静态背景上） | ❌ | 半透明白已经读作磨砂，再模糊是白烧 GPU |
| pill（小胶囊/chip） | ❌ | 列表里几十个 = 几十次模糊 |

**"少用"才是材质变贵的唯一办法。** 你现在是"处处玻璃 + 处处渐变 + 处处圆角"，等于没有重点。

### 根因六：装饰色和语义色打架

首页顶部 7 张卡各写死一个色相（`HomePage.kt:1398-1495`：粉/橙/紫/青/蓝/绿），下面区块全是灰阶 token。同屏两套语言：**上一半是糖果色海报，下一半是 Material 列表。**

一旦用户切到单色主题（你有这个功能），上面那 7 张卡依然是糖色——这就是"主题不像主题"的原因。

---

## 3. "Material3 必然没新鲜感"吗？不完全是

M3 本身在演进。你现在依赖的是 `material3 1.5.0-alpha22`（`gradle/libs.versions.toml:12`），这个版本已经包含 **Material 3 Expressive** 的能力：

| 能力 | 它能解决你哪个问题 |
|---|---|
| `MaterialExpressiveTheme` | 换掉 `MaterialTheme` 的默认密度与形状，一行切换"更外放"的基础调性 |
| `MotionScheme.expressive()` | 把动效从"每个页面自己写 tween"收敛成一套官方弹簧/时长令牌 |
| `MaterialShapes` + 形状变形 | 播放/暂停按钮、选中态可以用形状动画而不是换图标 |
| `ButtonGroup` / `FloatingToolbar` / `SplitButton` | 替换你现在手搓的胶囊按钮组与底部操作条 |
| `LoadingIndicator` | 替换各种自绘 loading |

也就是说：**你可以不离开 M3，也能拿到"新"的东西**——但前提还是那句：先把度量收敛，否则 Expressive 的新组件会被你现有的 19 种圆角稀释掉。

---

## 4. 你其实已经有的资产（别浪费）

| 资产 | 位置 | 为什么有价值 |
|---|---|---|
| 玻璃 token 表 | `ui/effect/LiquidGlassTokens.kt` | 已经是"一张表"，只差按 tier 分级 |
| 连续曲率形状 | `ui/theme/ContinuousRoundedCornerShape.kt`（191 行，注释自称可作 `MaterialTheme.shapes`） | **从没接进主题**，接上就是现成的 squircle 词汇 |
| 封面飞行动画 | `ui/animation/SharedCoverFlight.kt` | 已经是共享元素，只被 4 处用 |
| 动态取色 | `Theme.kt` 封面取色 + `material-kolor` | 方向对，缺"守卫"（对比度）与"中性色整条重染" |
| 屏幕自适应 | `ScreenAdapter` + `Density` 覆盖 | 设计得比 dsh-Go 还细，但页面仍在手写 2841 个 dp |
| 单色主题 | `MonoTheme.kt` 66 色灰阶 | 已经证明"去掉彩色"是可行的方向 |

**结论：你不缺零件，缺装配图。**

---

## 5. 改哪一处，观感提升最大（按性价比排序）

| 优先级 | 动作 | 工作量 | 观感收益 |
|---|---|---|---|
| P0 | **统一歌曲行**（1 套规格替换 4 套） | 1 天 | ★★★★★ 一眼可见 |
| P0 | **字号 6 档 + 两档字重**，删掉 109 处 `fontSize=` | 1 天 | ★★★★★ 全站气质 |
| P0 | **圆角 3 档**（341 → 收敛），删 19 种值 | 1 天 | ★★★★ |
| P1 | **顶栏统一**（3 种高度 → 1 个组件） | 1 天 | ★★★★ |
| P1 | **动效常量表**（124 个裸 tween 补齐 + 23 种弹簧收敛到 3） | 1 天 | ★★★ |
| P1 | **删掉装饰渐变**（7 张卡改封面取色） | 半天 | ★★★★ |
| P2 | 底栏二选一（不要两套并存） | 1 天 | ★★★ |
| P2 | `AppThemeConfig` 双轨制清理 | 半天 | ★★ |
| P3 | 接入 Expressive（`MotionScheme` / `MaterialShapes`） | 2 天 | ★★★ |

一句话：**P0 三项做完（约 3 天），你会觉得像换了个 App；P3 是加分项，不是救命项。**
