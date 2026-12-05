# 拆解 dsh-Go：一个"看起来贵"的 App 是怎么写出来的

> 目标：不是让你去抄 Flutter，而是把它的**分层方法**和**设计系统方法**搬进 Lxmusic 的 Compose 工程。
> 全部结论来自源码（`ccch1mneyyy/dsh-Go` @ `main`），路径都相对 `app/lib/`，行号可能随版本漂移，文件名稳定。

---

## 0. 先看哪四个文件

如果你只有十分钟，按这个顺序读，能拿到这个项目 80% 的"结构感"：

| 顺序 | 文件 | 你会看到什么 |
|---|---|---|
| 1 | `docs/architecture.md` | 一页全貌图 + 每层入口表 + "改哪儿"导航。**这份文档本身就是工程能力**，它让陌生人（或 AI）十分钟能上手 |
| 2 | `app/lib/ui/theme/theme.dart` | 只有 20 行 `export`，但它列出的 19 个文件名就是整套设计系统的目录：`accent / palette / oklch / semantic_colors / typography / shapes / squircle / motion / glass / surfaces / page_transitions / theme_style …` |
| 3 | `app/lib/ui/shell/page_frame.dart` | 所有二级页共用的骨架 `AppPage`：浮动返回键 + 内容内大标题 + 滚动淡出 + 双标题交接 |
| 4 | `packages/dsh_client/lib/dsh_client.dart` | 纯 Dart 客户端（不依赖 Flutter），可以脱离 UI 单独测试 |

第 2 条最重要：**"现代感"不是页面写出来的，是这套东西约定出来的。** 页面只是消费者。

---

## 1. 五层结构：UI 永远不直接碰网络

```
UI (Flutter, lib/ui/)            ← 只画，只读 state
   │  ref.watch / ref.read
state (Riverpod, lib/state/)     ← 唯一 owner，123 个文件
   │  DshClient.prompt / watch
dsh_client (纯 Dart 包)           ← RPC + mux + 事件折叠成 ChatState
   │  HTTP/WS → 127.0.0.1:3080
bridge (Cordis 插件)              ← /dsh-go/v1/*，给插件/文件/媒体用
runtime (PRoot Ubuntu + Node)     ← 真引擎：dsh web --patch
   ↕ MethodChannel / EventChannel
Kotlin 原生层 (app/android/)      ← 运行时安装、无障碍、Shizuku/ADB、更新、桌宠、通知
```

每条线的规矩都很硬：

1. **UI 不持有跨页状态。** `ui/` 可以 import 任何目录，但 `ui/` 之外**不许 import `ui/`**（有 `app/test/arch/import_direction_test.dart` 守着，允许的 56 条历史边"只减不增"）。
2. **一个状态只有一个 owner。** 主机列表归 `hosts_state.dart`，当前会话归 `chat_state.dart`（`autoDispose.family(sessionId)`），当前主机只有 `ActiveHostController` 能改。
3. **事实源在能力更强的那一侧。** 本机引擎状态"只认" Kotlin 的 `RuntimeController.status()`，Dart 的 `LocalRuntimeController` 是**只读镜像**——数据永远是原生 → Dart 单向下行，不会出现两边各改一半。
4. **性能契约写成文档条款。** 聊天页有一条硬约束："`ChatScreen.build` 只 watch 一个 `select` 元组；全量 `ChatState` 只在 `ChatList.build` 里 watch；抽屉/快捷面板共用一组 AnimationController，抽屉移动时聊天不得重建。" 这种条款写在架构文档里，改代码前必须读。

> 对 Lxmusic 的直接映射：你现在是 `MainActivity`（约 2000 行）+ `PlayerViewModel` + 各页面各自 `remember` 状态。缺的不是 Riverpod，而是**"谁能改这个状态"的成文规则**。哪怕只用 `StateFlow`，也先把"owner 表"写出来（第 3 节的蓝图里给了模板）。

---

## 2. 前端：六组约束，不是六套组件

dsh-Go 做"现代感"的方法可以拆成六件事，每件都有具体数值，全都是**常量表**而不是"看着调"。

### 2.1 字：只用两档字重，这是为中文做的取舍

`ui/theme/typography.dart` 铺满 M3 十五个角色，行高全部 `TextLeadingDistribution.even`：

| 角色 | 字号/行高 | 字重 | 用途 |
|---|---|---|---|
| displaySmall | 28 / 1.25 | **300** | 欢迎语、大字 |
| headlineLarge | 26 / 1.3 | 600 | 二级页大标题 |
| headlineMedium | 22 / 1.3 | 600 | 页面标题 |
| titleLarge | 18 / 1.4 | 600 | 弹层标题 |
| titleMedium | 16 / 1.45 | 600 | 卡片/列表标题 |
| bodyLarge | 16 / 1.65 | 400 | 正文 |
| bodyMedium | 14 / 1.55 | 400 | 界面正文 |
| bodySmall | 12 / 1.5 | 400 | 说明、元信息 |
| labelMedium | 12 / 1.35 | 600 | Chip、胶囊 |

文件头写死了三条理由，每一条都直接适用于安卓：

1. **字重只用 400 / 600（展示字 300）。** 因为 AOSP/Pixel 的中文字体只带 Regular 一个字重，`w500` 会被就近映射回 Regular；`w600+` 是合成加粗。也就是说：**在中文里 500 和 400 长得一样，500 和 600 之间才是真实跳变。** 你写 5 档字重，用户只看到 2 档。
2. **不打包中文字体。** 单字重 10–20MB；而且国产 ROM 已经把系统字体换成 MiSans / OPPO Sans / HarmonyOS Sans，强行塞一个 Noto 只会更丑。
3. **把 `Locale('zh','CN')` 合进所有样式**，否则非中文系统会取到日文字形（"直"、"骨"、"写"这些字会变形）。

还有两个"反分割线"的技巧：`eyebrow`（12 / 600 / 字距 0.8）用来替代粗分割线；`tabular`（`FontFeature.tabularFigures()`）给计时器、进度用，避免数字跳动。

> **给 Lxmusic 的结论：** 你的 `Type.kt` 只覆写了 `bodyLarge`，而且 16sp/24sp/0.5sp **和 M3 出厂值逐项相同**——等于自定义字阶是 0。这不是"风格问题"，这是"没写"。

### 2.2 形：五档半径 + 连续曲率

`ui/theme/shapes.dart`，相邻约 1.4 倍，业务代码不许写半径字面量：

| 档 | 半径 | 用途 |
|---|---|---|
| xs | 6 | 行内代码、角标 |
| sm | 10 | Chip、图标块、小按钮 |
| md | 14 | 卡片、输入框、主按钮 |
| lg | 20 | 气泡、设置分组 |
| xl | 28 | 输入条、底部弹层、对话框 |
| pill | 全圆 | 顶栏胶囊、发送键 |

`squircle.dart` 只有一句关键代码：

```dart
typedef SquircleBorder = RoundedSuperellipseBorder;
```

**它没有自绘超椭圆**，而是用引擎原生的连续曲率圆角：Impeller 有快路径、描边与抗锯齿由引擎处理、支持 `lerp`（形状动画不跳变）。

> **给 Lxmusic 的结论：** Compose 侧没有等价物，`RoundedCornerShape` 永远是圆弧。你能做的是：① 老老实实用 3 档半径收敛；② 你已经抄了 miuix 的 `ContinuousRoundedCornerShape`（191 行），但**它从没接进主题**——把它作为 `LxShapes.container` 用起来，比再写第 20 种圆角值有意义。

### 2.3 距：4 的倍数 + 三个语义间距

```dart
abstract final class AppSpace {
  static const xxs = 2.0; static const xs = 4.0; static const sm = 8.0;
  static const md = 12.0; static const lg = 16.0; static const xl = 20.0;
  static const xxl = 24.0; static const xxxl = 32.0;

  static const gutter = 16.0;        // 页面水平留白
  static const inTurn = 8.0;         // 同一轮内部
  static const betweenTurns = 24.0;  // 换轮
  static const readingWidth = 720.0; // 正文最大阅读宽度
}
```

注意 `readingWidth = 720`：**横屏/平板时内容不铺满**，而是居中一条 720 的阅读列，浮在列上的控件（返回键）仍贴窗口边。Lxmusic 的横屏截图里内容是全宽的，这就是"手机 App 拉到平板"的典型观感。

### 2.4 色：OKLCH 只改色相，保住明度

这是全套里最"贵"的一段，也是最能解释"为什么它看起来统一"的一段。

- `ui/theme/oklch.dart` 实现 OKLCH → sRGB。**超出色域时只降彩度，明度和色相不动**（24 步二分），所以换色相不会改变对比度。
- `ui/theme/palette.dart`：整套中性色（52 个槽位）以某个色相为基准，`retint(color, hueShift, chromaScale)` **整条重染**——切主题色时，57 个中性灰一起偏色，而不是只换一个 primary。
- `ui/theme/theme_style.dart`：`surfaceTint: Colors.transparent`，把所有组件的 `elevation` 归零。**M3 的 elevation 着色被整体关掉**，层级改由"渐变背景 ↔ 玻璃 ↔ 半透明卡 ↔ 发丝线"表达。
- `ui/theme/accent.dart`：任意取色 → 一整套色，彩度封顶 `0.13`，明度夹在 0.30–0.60；深色再提亮 0.234。

最关键的是这个守卫：

```dart
/// 对比度守卫：色相、彩度不动，只沿明度移动，直到
/// 强调色对 surface ≥ 3:1，且 onAccent 对强调色 ≥ 4.5:1。
static Color guard(Oklch start, {required Brightness brightness,
    required Color surface, required Color onAccent}) {
  bool ok(Color c) => contrastRatio(c, surface) >= minOnSurface
                   && contrastRatio(onAccent, c) >= minText;
  ...
  for (var i = 0; i < 24; i++) { final mid = (pass + fail) / 2; ... }  // 二分逼进
}
```

`semantic_colors.dart` 里还有一句注释值得抄：「状态色一律低饱和：鲜绿 / 鲜红一出现，界面立刻变成运维面板。」

> **给 Lxmusic 的结论：** 你其实已经有动态取色（material-kolor + 封面取色），比 dsh-Go 更花哨。但你没有"守卫"和"中性色整条重染"，所以换歌时背景会轻微翻色、深色主题下发灰。这两件事 Compose 都能做：`Color.luminance()` + 二分，几十行。

### 2.5 层：四个 tier，只有两个真模糊

`ui/theme/surfaces.dart` 定义 `GlassTier`，`glass.dart` 渲染。**这是性能与观感的取舍，不是审美选择**：

| tier | 用在哪 | 模糊 | 理由 |
|---|---|---|---|
| chrome | 顶栏胶囊、圆钮、输入条、底栏 | ✅ σ=18 | 它浮在**滚动内容**上，必须实时采样 |
| sheet | 弹层、菜单、抽屉 | ✅ σ=24 | 同上 |
| card | 设置卡、工具组 | ❌ | 背后只是静态渐变，半透明白就已经读作磨砂 |
| pill | 思考胶囊、状态 chip | ❌ | 同上，且列表里几十个 = 几十次模糊 |

浅色 chrome 的完整配方：填充 `白 70%`、发丝 `冷墨 8% / 0.5`、顶边高光 `白 85%`、模糊 σ18 + 饱和 1.3、投影 `冷墨 8% b24 y8 + 5% b3 y1`。四个易漏细节：

1. `blur(bounded: true)`：采样不越界，边缘不会被外面颜色渗进来；
2. 描边画在形状**内侧**（`getOuterPath(rect.deflate(width/2))`）；
3. 阴影**单独画**：玻璃内部半透明，普通 BoxShadow 会被模糊一次发灰，所以用 even-odd 路径只裁形状外部；
4. 降级：不支持模糊 / 高对比度 / 用户关动画时，直接换成近乎不透明的 `fallbackFill`——"观感是磨砂纸，可读性不降"。

> **给 Lxmusic 的结论：** 你的 `docs/liquid-glass-review-2026-11-27.md` 已经把玻璃调到"实拍确认"的精度，这部分你比一般项目强。**但你把玻璃当成了主角**，而 dsh-Go 把玻璃当成"两三个 chrome 层"的专用材质，其余全靠排版与留白。这就是"用力方向"的差别，第 3 节展开。

### 2.6 动：一张常量表 + 一条弹簧数学

`ui/theme/motion.dart`：

| 常量 | 值 | 用途 |
|---|---|---|
| press | 90ms | 按压缩放 |
| quick | 160ms | 淡入淡出、图标交叉 |
| standard | 240ms | 展开收起、列表项进出 |
| collapse | 280ms | 折叠 |
| emphasized | 340ms | 胶囊变形、抽屉落位 |
| sheetIn / sheetOut | 380 / 260ms | 弹层（出比进快 32%） |
| page / push | 300ms | 页面切换 |

曲线只用四条：`std`（M3 standard）、`enter`（emphasizedDecelerate）、`exit`（emphasizedAccelerate）、`glide = Cubic(0.32, 0.72, 0, 1)`。

两个可复用的数学件：

```dart
/// 弹簧落位：回弹为 0 的弹簧也会越界，所以把初速度封顶
static SpringSimulation settle(SpringDescription spring, double from, double to, double velocity,
    {bool landing = true}) {
  var start = velocity;
  if (landing) {
    final limit = (to - from) * spring.damping / (2 * spring.mass);
    start = limit > 0 ? math.min(velocity, limit) : math.max(velocity, limit);
  }
  ...
}

/// 橡皮筋：越拉越沉，不超过 limit
static double rubberBand(double x, {double limit = 48}) => (1 - 1 / (x * 0.55 / limit + 1)) * limit;
```

以及一个很多人漏掉的检查：`reduced(context)` 读系统"减少动画"，`of(context, d)` 在开启时返回 `Duration.zero`。

> **给 Lxmusic 的结论：** 你的 167 个 `tween` 里 124 个没写 `duration`（吃 Compose 默认 300ms），显式时长有 21 种（100ms 到 23000ms），35 个 `spring` 有 23 种参数组合。**这不是"动效丰富"，是"没有运动语言"。** 修起来最便宜：一张常量表 + 全项目替换，一天就能做完。

---

## 3. 底层：手机为什么能跑 Node

这一段是"项目功能"的部分，但我只挑对你有用的结构。

### 3.1 PRoot 的三个必要动作

```
runtime/out/<abi>/assets/runtime/
  ├─ manifest.json          # 版本 / baseId / 分层
  └─ rootfs-<abi>.tar.xz    # Ubuntu 24.04 + Node
        ↓ RuntimeInstaller 解到 filesDir/runtime/{rootfs, staging}
        ↓ DshProcess 启动 proot → dsh web --host 127.0.0.1 --port 3080 --no-open
        ↓ 从 stdout 解析 token
```

三个关键约束，缺一个都跑不起来：

1. `targetSdk = 28`（和 Termux 一样）——避开 Android 10+ 对私有目录 exec 的限制；
2. `proot` 等可执行文件以 `lib*.so` 命名放 jniLibs，且 `useLegacyPackaging = true`，让它被解压到 `nativeLibraryDir`（那里才允许执行）；
3. 引擎状态用**运行代**（`runGen/stopGen`）管理，`/proc` 归属清理 + 后台服务 + 分层升级事务，保证"装一半死掉"能续跑。

### 3.2 通道：26 个插件，一次注册

`MainActivity.kt` 只做一件事：单例 `FlutterEngine` + 一次注册 26 个插件。通道按域切片：

| 通道 | 用途 |
|---|---|
| `dsh/runtime` + `/events` | 引擎装/启/停/重置，状态、日志、进度 |
| `dsh/phone` + `/events` + `/preview` | 手机操控方法面、任务事件、预览图 |
| `dsh/update` / `dsh/app` / `dsh/files` / `dsh/notify` / `dsh/voice` … | 各域 |

手机操控是三层漏斗，值得单独看：

```
McpServer / PhonePlugin  →  PhoneCore / PhoneTasks（任务状态机）
   →  SafetyGate（最终审批门）  →  执行器
        ├─ a11y/      无障碍读屏、点按、OCR、浮层、受保护页面
        ├─ background/ 虚拟屏、Shizuku、ADB
        └─ shell/     Android shell 会话
```

**"最终门"只有一处**（`SafetyGate`），任何执行器都不能绕过。这是安全结构的通用范式：能力多点开花，准入单点收敛。

### 3.3 桥：能力协商，而不是版本假设

`runtime/bridge/` 是一个 Cordis 插件，挂 `/dsh-go/v1/*`。它做的第一件事是 `/capabilities`：客户端先问"你支持什么"，再决定要不要显示某个功能；旧桥返回 404 `route-not-found` 就是降级判据。

新增一条路由必须同时改三处：`bridge/lib/index.js`、`docs/design/bridge-contract.md`、客户端消费端。**协议改动不会只改一边。**

---

## 4. 工程手法：把"约定"变成"测试"

这部分最值得抄，因为它是"项目能长大"的原因：

| 手法 | 具体实现 | 你能立刻用的版本 |
|---|---|---|
| 依赖方向守门 | `import_direction_test.dart`，允许的历史边只减不增 | Compose 里用 Konsist/自写单测：`ui/theme` 不许 import `ui/pages` |
| 生成物禁改 | `l10n/gen/`、`sdk/plugin-kit/types/` 只改输入，CI `git diff --exit-code` 卡手改 | 你已有 `schemas/`（Room），同理 |
| 文案流程 | `parts/*_{zh,en}.arb` → `l10n_merge.py` → 产物入库 | 中英同步、占位符一致，脚本校验 |
| 契约文档 | 61 份 `docs/maintenance/*-contract.md`：复现 + 边界 + 测试 | 每个"难复现的 bug"写一份，下次不用重新查 |
| CI 分面 | `paths-filter`，改哪跑哪；真机结论不能由 CI 替代 | 你已有 GitHub Actions 出包，可加一条"只跑 UI 层 lint" |

---

## 5. 抄什么，不抄什么

**抄（按性价比排序）**

1. **六组 token 的"常量表"写法**：字/形/距/色/层/动，每样一张表，页面不许写字面量。
2. **两档字重** + "中文 500≈400"这条现实约束。
3. **页面骨架组件**（`AppPage` 的等价物）：浮动返回 + 大标题淡出 + 双标题交接。你的三个一级页现在有三种顶栏高度，这一条能一次抹平。
4. **单一 owner + 事实源单向下行**：哪怕只用 `StateFlow`。
5. **对比度守卫**：几十行，换掉"随便取个色当 primary"。
6. **动效常量表 + reduced-motion**。
7. **降级思路**：玻璃不可用就换成磨砂填充，而不是"不显示"。
8. **用测试守住约定**（依赖方向、生成物、文案）。

**别抄**

1. **别为了"分层"加框架。** dsh-Go 用 Riverpod 是因为它有 123 个跨页状态；你只有播放状态 + 设置 + 库，`ViewModel + StateFlow` 够了。
2. **别抄它的文件体量。** `ControlOverlay.kt` 97KB、`MainActivity` 2000 行是历史债，不是设计。
3. **别把玻璃当主题。** 见下一节。

---

## 6. 一句话总结

dsh-Go 的"贵"不在组件库，而在**它把审美决定变成了数字和约束**：字号只有 15 级、字重只有 2 档、半径只有 5 档、模糊只有 2 层、动效只有 10 个时长、颜色只有 1 个来源——于是任何一个人新写一个页面，都很难写得难看。

反过来看 Lxmusic：**你的材质（玻璃、mesh、shelf）已经是"贵"的，但你的度量是"散"的**——2841 个 `.dp` 字面量、341 处手写圆角（19 种值）、18 种字号、23 种弹簧参数。这就是"用多了没新鲜感"的技术解释：不是不够花，是**每一屏都在重新决定一次长相**。

下一份文档（`02-diagnosis.md`）把这件事量化，第三份（`03-blueprint.md`）给出替换方案。
