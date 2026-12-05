# 附录：Lxmusic UI 审计取证（file:line）

> 这份是"证据链"，不是结论。结论在 `../02-diagnosis.md`。
> 统计口径：`ui/` 下 107 个 `.kt`、51,342 行；`MainActivity.kt` 单独标注。

---

## 1. 圆角无标度（19 种值）

`RoundedCornerShape(` 共 341 处。分布：`12`×93、`20`×49、`8`×45、`24`×37、`16`×37、`10`×28、`14`×20、`4`×8、`6`×7、`1`×5、`0`×5、`3`×4、`2`×4、`18`×4、`32`×3、`28`×3、`22`×2、`5`×1、`7`×1。

典型并存：

| 位置 | 值 | 说明 |
|---|---|---|
| `HomePage.kt:1594` | r22 | 顶部推荐卡 |
| `HomePage.kt:1620` | r12 | 同一张卡里的封面 |
| `HomePage.kt:644` | r4 | 标签 |
| `HomePage.kt:890` | r3 | 指示点 |
| `DailyRecommendHero.kt:275` | r18 | 封面 |
| `DailyRecommendHero.kt:519` | r12 | 同组件内层卡 |
| `ModalBottomSheet`（`HomePage.kt:688`、`DiscoverPage.kt:821`、`ModernHomeTopBar.kt:220`） | 20 | 三处各写一遍，没走主题 |

`squircle`：`ContinuousRoundedCornerShape.kt`（191 行，注释自称"exposed as a CornerBasedShape so it can back MaterialTheme.shapes"）除自引用外，只被 `SharedCoverFlight.kt` / `NowPlayingContainerMorph.kt` 当画布工具调用，**从未作为形状 token 接入主题**。

---

## 2. 字号失控（18 种值）

`fontSize = ` 109 处，分布：`12`×31、`15`×14、`13`×13、`14`×8、`11`×8、`16`×5、`10`×4、`22`×2、`20`/`24`/`34`/`18` 各 1，另加半像素 `10.5`/`11.5`/`12.5`/`13.5`/`14.5`/`18.5` 各 1。

`Type.kt:10-17` 只覆写 `bodyLarge`，且 `16sp / 24sp / 0.5sp` 与 M3 出厂值逐项相同 → **净自定义字阶 = 0**。

`MaterialTheme.typography.*.copy(fontSize = …)` 的就地覆盖：`HomePage.kt:628-631`、`DiscoverPage.kt:1025-1028`、`MiniPlayerBar.kt:587-588`。`fontSize = MaterialTheme.typography.*` 出现 **0 次**。

同一元素随开关改变字号：`MiniPlayerBar.kt:588` 歌名 `14.5.sp / 15.sp`（跟 `isFloatingBottomBar` 走）。

---

## 3. 同一信息层级的 4 套规格

| 页面 | 容器 | 封面 | 内边距 | 标题 |
|---|---|---|---|---|
| `HomePage.kt:528` | r10 | 50dp / r10 | — | 15sp |
| `DiscoverPage.kt:978,1002` | r10 | 46dp / r8 | — | 15sp |
| `PlaylistCard.kt:41,53` | r12 | 64dp / r8 | — | `titleMedium` |
| `RankDetailPage.kt:491-505` | `Surface` 不给 shape（**直角**） | 52dp / r8 | `20/16/10/10`（`:509`） | — |

---

## 4. 分组标题 5 种写法

| 位置 | 写法 |
|---|---|
| `HomePage.kt:454-456` | `titleLarge.copy(fontSize = 18.5.sp)`，padding top 22 / bottom 10 |
| `HomePage.kt:757-763` | `titleMedium`，top 20 / bottom 8 |
| `DiscoverPage.kt:657-666` | 20dp Icon + `titleMedium`，padding 16/4 |
| `MinePage.kt:568-574` | `titleMedium`，**无 padding**（靠外层 16dp） |
| `DailyRecommendHero.kt:142-146` | `titleMedium`，start 16 / end 8 / top 4 |

---

## 5. 间距靠字面量硬拼

- `Spacer(height = …)` **280** 次、`Spacer(width = …)` **165** 次；`Arrangement.spacedBy` 只有 144 次。
- `MinePage.kt:455,462,502,561,592,727,786,849,875,928` 同屏 10 个硬 Spacer，间隔 8/16/4 随机。
- 页面底部留白四种口径：`HomePage.kt:1570` 180dp、`DiscoverPage.kt:598` 180dp、`MinePage.kt:400` 120dp+inset、`DiscoverPage.kt:2106` `Spacer(160.dp)`。
- `Dimensions.kt:71-123` 定义 18 个 token，**全项目引用 0 次**；且 `TopCardWidth=130×150`（`:109-110`）与实际 `168×168`（`HomePage.kt:1594-1595`）不符。

---

## 6. 两套主题系统

- 主线：`LxMusicTheme` → `MaterialTheme.colorScheme`，使用 1173 次。
- 副线：`AppThemeConfig.kt`，内含 `#6750A4`（M3 baseline primary，`:109,127`）、`#D0BCFF`（`:164`）、`#F5F5F5`（`:133`）、`#121212`（`:188`）。
- `CommonComponents.kt:235-237` 的 `getCurrentThemeConfig()` 调 `getConfig()` **不传参** → `isFloatingBottomBar` / `isDynamicColor` / `customPrimaryColor` 全走默认。
- `CommonComponents` 的 6 个公共组件（`AppCard` / `AppCardWithTitle` / `AppAlertDialog` / `AppButton` / `AppSectionHeader` …）在 `CommonComponents.kt` 之外**调用点 0**。

---

## 7. 装饰色绕过语义色

- `HomePage.kt:1398,1414,1430,1446,1462,1478,1495`：7 组写死渐变（粉/橙/紫/青/蓝/绿），与专辑封面无关。全项目 `Color(0x…)` **319** 处。
- `MinePage.kt:101` `NeteaseBrand = Color(0xFFE60026)`，`:412` 用作卡片底色 `alpha 0.16`。
- `DiscoverPage.kt:2342-2344` 名次红/橙/黄；`PlayerStage.kt:673` 收藏红 `0xFFE57373`；`SettingsPage.kt:3387-3462` 六套背景渐变。

---

## 8. 顶栏三种高度 / 底栏两套实现

顶栏：

- `ModernHomeTopBar.kt:120-122`：状态栏 + 8 + 46 = **+54dp**
- `MainActivity.kt:2007`：其余页仍用 `TopAppBar` = **+64dp**
- `MainActivity.kt:1631-1636`：发现页手工补 `Box(height = statusTop + 54.dp)` 占位
- 注释自认：`MainActivity.kt:1577` "现代 = 状态栏 + 54dp，原生 = 状态栏 + 64dp"
- 磨砂行为也不一致：`ModernHomeTopBar.kt:130-134` 模糊随滚动 `animateDpAsState(20 + 8*f)`；`MinePage` 侧 `:351` 常量 20dp

底栏：

| | 原生分支 | 悬浮分支 |
|---|---|---|
| 容器 | `FloatingBottomBar.kt:256` M3 `NavigationBar`（80dp） | `FloatingGlassBottomBar.kt:305` 64dp 胶囊 |
| 图标 | `:273` 26dp | `:482` 26dp |
| label | `:276` M3 默认（12sp） | `:498` 11sp |
| 选中态 | `:225` `secondaryContainer @0.72` pill | 移动透镜 + 色散 |

---

## 9. 动效没有语言

- `tween(` **167** 个，其中 **124 个未写 duration**（吃 Compose 默认 300ms）。
- 显式时长 **21 种**：100/150/200/240/250/300/350/380/400/420/500/520/550/560/580/900/9000/15000/18000/23000ms。
- `spring(` **35** 个、**23** 种参数：`DiscoverPage.kt:340` `spring(0.78,520)` vs `:345` `spring(0.82,620)`；`DailyRecommendHero.kt:388` `.94f/135f` vs `:397` `.94f/115f`；`FloatingGlassBottomBar.kt:211` `spring(1f,300f,0.5f)`。
- 转场全手写：`MainActivity.kt:1588-1599` 一个 `fadeIn/slideInHorizontally(tween(240/280/150/260/180/200))` 的 if-else，位移系数 `it/14`、`it/18`。
- `SharedTransitionLayout` / `enterTransition` / `exitTransition` / `AnimatedNavHost` 全为 **0**；唯一共享元素是自研 `SharedCoverFlight.kt`（4 个引用点）。

---

## 10. 图标四族混用

`Icons.Default.` 323、`Icons.Rounded.` 47、`Icons.Outlined.` 5、`Icons.AutoMirrored.` 20、自绘 `NavIcons` 6。
同屏混排例：`HomePage.kt:676` `Icons.Default.MoreVert` 与 `HomePage.kt:46` `AutoAwesome`。

---

## 11. 其余

- `shadow(` 全 `ui/` 只有 10 次、`tonalElevation` 10 次、`shadowElevation` 11 次；表面层级基本只靠 `surfaceContainer*`（159 次）色差表达。
- `MaterialTheme.shapes.` 使用 **0** 次。
- `ListItem(` 仅 1 次（`EqualizerPage`）；`Card(` 仅 7 次。
- `MainActivity.kt` 约 2000 行，含 15 处 `TopAppBar(`。
