# dsh-Go Flutter 设计系统拆解

> 面向安卓 Compose 开发者的技术报告。所有结论只来自源码，路径均相对 `app/lib/`。

## 0. 取源与读取范围

- 取源：`https://ghproxy.net/https://raw.githubusercontent.com/ccch1mneyyy/dsh-Go/main/<path>`。
- 精读：`ui/theme/typography.dart`、`shapes.dart`、`squircle.dart`、`motion.dart`、`glass.dart`、`surfaces.dart`、`semantic_colors.dart`、`palette.dart`、`oklch.dart`、`page_transitions.dart`、`app_theme.dart`、`themes/theme_pack.dart`（注意不在 `ui/theme/` 下，barrel 用 `../../themes/theme_pack.dart` 导出）、`ui/theme/theme_style.dart`、`ui/theme/backdrop.dart`、`ui/shell/page_frame.dart`。
- 消费端选读：`ui/settings/settings_widgets.dart`、`ui/chat/chat_header.dart`。
- **取不到**：`ui/settings/settings_page.dart` 返回 404（该路径不存在），故改用 `settings_widgets.dart`。
- **未读**：`feather.dart`、`frame_clock.dart`、`highlight_theme.dart`、`ink_glow.dart`、`theme_reveal.dart`（报告不涉及）。`theme_pack.dart` 单次抓取被截断，已从本地缓存续读 `ThemeTypographySpec` / `ThemeShapeSpec` 段。

---

## 1. 字号阶梯

`ui/theme/typography.dart` 的 `AppType.textTheme` 直接铺满 M3 十五个角色，全部带 `leadingDistribution: TextLeadingDistribution.even`。

| 角色 | 字号 / 行高 | 字重 | 字距 | 用途（注释原文） |
|---|---|---|---|---|
| displayLarge | 36 / 1.2 | w300 | — | — |
| displayMedium | 32 / 1.2 | w300 | — | — |
| displaySmall | 28 / 1.25 | w300 | — | 欢迎语、安装完成大字 |
| headlineLarge | 26 / 1.3 | w600 | — | 二级页大标题 |
| headlineMedium | 22 / 1.3 | w600 | — | 页面标题（设置、引擎） |
| headlineSmall | 20 / 1.35 | w600 | — | 对话框标题 |
| titleLarge | 18 / 1.4 | w600 | — | 弹层标题、顶栏会话名 |
| titleMedium | 16 / 1.45 | w600 | — | 卡片 / 列表标题 |
| titleSmall | 14 / 1.45 | w600 | — | 工具行名、分组名 |
| bodyLarge | 16 / 1.65 | w400 | — | 聊天正文 |
| bodyMedium | 14 / 1.55 | w400 | — | 界面正文 |
| bodySmall | 12 / 1.5 | w400 | — | 说明、元信息 |
| labelLarge | 14 / 1.4 | w600 | 0.1 | 按钮 |
| labelMedium | 12 / 1.35 | w600 | 0.2 | Chip、胶囊 |
| labelSmall | 11 / 1.35 | w400 | 0.2 | 时间戳、角标 |

三条硬规则写在文件头注释里：

1. **字重只用两档**：AOSP/Pixel 只带 Noto Sans CJK Regular，w500 会被就近映射回 Regular，w600+ 走合成加粗，所以层级只靠 400 / 600 + 字号 + 颜色；展示字用 300。
2. **不打包中文字体、不用衬线标题**（单字重 10–20 MB；国产 ROM 已把系统字体换成 MiSans/OPPO Sans/vivo Sans/HarmonyOS Sans）。
3. **汉字字形**：`withGlyphLocale` 把 `Locale('zh','CN')` 合进全部样式，否则非中文系统会取到日文字形。

```dart
// ui/theme/typography.dart
static TextTheme tracked(TextTheme t) {
  if (defaultTargetPlatform != TargetPlatform.iOS) return t;
  const none = TextStyle(letterSpacing: 0);
  const tight = TextStyle(letterSpacing: -0.2);
  return t.merge(const TextTheme(
    displayLarge: tight, displayMedium: tight, displaySmall: tight,
    headlineLarge: tight, headlineMedium: tight, headlineSmall: tight,
    titleLarge: tight, titleMedium: none, titleSmall: none,
    bodyLarge: none, bodyMedium: none, bodySmall: none,
    labelLarge: none, labelMedium: none, labelSmall: none,
  ));
}
```

等宽是独立出口，业务代码禁止写 `fontFamily` 字面量：

```dart
static const monoFamily = 'JetBrainsMono';
static const monoFeatures = [FontFeature.disable('calt'), FontFeature.disable('liga')];
static const monoFallback = <String>['monospace', 'Noto Sans Mono CJK SC', 'Noto Sans CJK SC'];

static TextStyle mono({double size = 13, FontWeight? weight, Color? color, double height = 1.55}) =>
    TextStyle(fontFamily: monoFamily, fontFeatures: monoFeatures, fontFamilyFallback: monoFallback,
      fontSize: size, fontWeight: weight, color: color, height: height,
      leadingDistribution: TextLeadingDistribution.even);

static TextStyle monoSmall({Color? color}) => mono(size: 12, color: color, height: 1.5);
static TextStyle monoLabel({Color? color, FontWeight? weight}) =>
    mono(size: 12, color: color, weight: weight, height: 1.35);
```

另有四个语义样式：`eyebrow`（12 / w600 / ls 0.8，用来替代粗分割线）、`wordmark`（18 / w600 / ls 0.6）、`display`（28 / w300 / 1.25）、`tabular`（`FontFeature.tabularFigures()`，防计时器数字抖动）。聊天正文 `chatBody(context, scale, height)` 基于 `bodyLarge` 乘用户倍率（注释给的范围 0.85–1.3 / 行高 1.5–1.9），主题本身不持有状态。

---

## 2. 形状阶梯与 squircle

`ui/theme/shapes.dart`：五档 + 胶囊，相邻约 1.4 倍。

| 档 | 半径 | 用途 |
|---|---|---|
| xs | 6 | 行内代码、角标、进度条端头 |
| sm | 10 | Chip、工具图标块、小按钮、菜单项高亮 |
| md | 14 | 卡片、代码井、输入框、菜单、主按钮 |
| lg | 20 | 用户气泡、审批卡、设置分组卡 |
| xl | 28 | 输入条、底部弹层、对话框 |
| pill | — | 顶栏胶囊、模型胶囊、发送键（`StadiumBorder`） |

```dart
abstract final class AppShape {
  static const xs = 6.0; static const sm = 10.0; static const md = 14.0;
  static const lg = 20.0; static const xl = 28.0;
  static const card = SquircleBorder(borderRadius: radiusMd);
  static const bubble = SquircleBorder(borderRadius: radiusLg);
  static const dialog = SquircleBorder(borderRadius: radiusXl);
  static const sheet = SquircleBorder(borderRadius: BorderRadius.vertical(top: Radius.circular(xl)));
  static const pill = StadiumBorder();
  static SquircleBorder outlined(Color color, {double radius = md, double width = 1}) =>
      SquircleBorder(borderRadius: BorderRadius.all(Radius.circular(radius)),
        side: BorderSide(color: color, width: width));
}
```

**squircle 的实现不是自绘超椭圆**，而是 Flutter 引擎原生的连续曲率圆角：

```dart
// ui/theme/squircle.dart
/// 用引擎原生的 `RoundedSuperellipseBorder`：
/// - 曲线与 iOS 连续圆角同款，而不是近似的 n=5 超椭圆；
/// - Impeller 有专门的快路径，描边与抗锯齿由引擎处理；
/// - 支持 `lerp`：`AnimatedContainer` / `ShapeBorderTween` 的形状动画不跳变；
/// - 描边按 `strokeAlign` 正确内缩。
typedef SquircleBorder = RoundedSuperellipseBorder;

abstract final class Squircle {
  static RoundedSuperellipseBorder border(double radius, {BorderSide side = BorderSide.none}) =>
      RoundedSuperellipseBorder(borderRadius: BorderRadius.all(Radius.circular(radius)), side: side);

  static Widget clip({required double radius, required Widget child, Clip clipBehavior = Clip.antiAlias}) =>
      ClipRSuperellipse(borderRadius: BorderRadius.all(Radius.circular(radius)),
        clipBehavior: clipBehavior, child: child);
}
```

对应到 Compose：不是 `Modifier.clip(RoundedCornerShape)` 能等价的东西——Android 侧只有 `RoundedCornerShape` 的圆弧，连续曲率要么用 `Path` + 超椭圆采样，要么放弃。

## 3. 间距阶梯

```dart
// ui/theme/shapes.dart
abstract final class AppSpace {
  static const xxs = 2.0; static const xs = 4.0; static const sm = 8.0;
  static const md = 12.0; static const lg = 16.0; static const xl = 20.0;
  static const xxl = 24.0; static const xxxl = 32.0;

  static const gutter = 16.0;        // 页面水平留白
  static const inTurn = 8.0;         // 同一轮内部竖向间距
  static const betweenTurns = 24.0;  // 换轮竖向间距
  static const readingWidth = 720.0; // 正文最大阅读宽度（官方 Web 为 748px 同档）
  static const floatInset = 12.0;    // 浮在阅读列上的控件离列两边
  static const floatingWidth = readingWidth - 2 * floatInset; // 696
}
```

阶梯是 4 的倍数为主，2 / 6 只用于紧凑行内。

---

## 4. 动效时长、曲线、弹簧

`ui/theme/motion.dart` 的原则：反馈类 ≤160ms，结构类 240–340ms，环境类 2.4s。

| 常量 | 值 | 用途 |
|---|---|---|
| `press` | 90ms | 按压缩放、水波起始 |
| `quick` | 160ms | 淡入淡出、图标交叉切换 |
| `standard` | 240ms | 小块展开收起、列表项进出 |
| `collapse` | 280ms | 思考块 / 工具行折叠 |
| `emphasized` | 340ms | 胶囊变形、抽屉落位 |
| `sheetIn` / `sheetOut` | 380 / 260ms | 底部弹层进 / 出 |
| `glassIn` | 120ms | 弹层停稳后模糊透出 |
| `slow` | 480ms | 页面级过场、安装步骤 |
| `breath` | 2400ms | 环境呼吸 |
| `page` / `push` / `pushFluid` | 300 / 300 / 360ms | 页面切换、二级页推入 |
| `stagger` | 30ms，限前 8 项 | 首次出现逐项错开 |

曲线：`std = Easing.standard`（M3 standard，与官方 Web 的 `cubic-bezier(.4,0,.2,1)` 同族）、`enter = Easing.emphasizedDecelerate`、`exit = Easing.emphasizedAccelerate`、`collapseCurve = Curves.easeInOutCubic`、`glide = Cubic(0.32, 0.72, 0.0, 1.0)`（长尾减速，用于抽屉、胶囊位移）、`sheetRise = Cubic(0.2, 0.9, 0.25, 1.0)`、`sheetFall = Curves.easeOutCubic`。

弹簧全部用 `SpringDescription.withDurationAndBounce`（回弹为 0 是默认）：按压 150ms、布局 350ms、弹层 / 返回手势 500ms、甩出 500ms + bounce 0.15；「灵动档」另加 release 320/0.45、pop 380/0.2、thumb 320/0.15、rise 420/0.18。

两个可复用的数学件：

```dart
/// 弹簧落位：朝落点冲太快时，回弹为 0 的弹簧也会越界，所以速度封顶。
static SpringSimulation settle(SpringDescription spring, double from, double to, double velocity,
    {bool landing = true, double extent = 1}) {
  var start = velocity;
  if (landing) {
    final limit = (to - from) * spring.damping / (2 * spring.mass);
    start = limit > 0 ? math.min(velocity, limit) : math.max(velocity, limit);
  }
  return SpringSimulation(spring, from, to, start, snapToEnd: true,
      tolerance: Tolerance(distance: 0.001 * extent, velocity: double.infinity));
}

/// 橡皮筋：越拉越沉，不超过 limit。
static double rubberBand(double x, {double limit = 48}) => (1 - 1 / (x * 0.55 / limit + 1)) * limit;
```

无障碍：`reduced(context)` 读 `MediaQuery.maybeDisableAnimationsOf`，`of(context, d)` 在减少动画时返回 `Duration.zero`。`AppMotionScope`（InheritedWidget）承载「灵动档」开关，`fluid(context) = !reduced && scope.fluid`。`SpringCurve` 把弹簧采样成「曲线 + 时长」，供只认曲线和时长的接口（`AnimatedSwitcher`、`AnimationStyle`）使用，注释明确它只可用于位移 / 缩放，不可喂透明度。

---

## 5. 色彩系统

### 5.1 OKLCH 引擎

`ui/theme/oklch.dart` 是整套配色的底层，矩阵取 Björn Ottosson (2020) 的公有领域系数。

```dart
/// 转回 sRGB。超出色域时**只降彩度**（明度和色相不动），所以对比度不受影响。
Color toColor({double alpha = 1}) {
  final l = this.l.clamp(0.0, 1.0);
  var c = math.max(0.0, this.c);
  var rgb = _linear(l, c, h);
  if (!_inGamut(rgb)) {
    var lo = 0.0, hi = c;
    for (var i = 0; i < 24; i++) {
      final mid = (lo + hi) / 2;
      if (_inGamut(_linear(l, mid, h))) { lo = mid; } else { hi = mid; }
    }
    c = lo;
    rgb = _linear(l, c, h);
  }
  int channel(double v) => (_toGamma(v.clamp(0.0, 1.0)) * 255).round().clamp(0, 255);
  return Color.fromARGB((alpha * 255).round(), channel(rgb.$1), channel(rgb.$2), channel(rgb.$3));
}

/// 换色调：明度不变，色相转 hueShift 度，彩度乘 chromaScale，透明度保留。
Color retint(Color color, {required double hueShift, required double chromaScale}) {
  if (hueShift == 0 && chromaScale == 1) return color;
  final o = Oklch.fromColor(color);
  return o.copyWith(c: o.c * chromaScale, h: (o.h + hueShift) % 360).toColor(alpha: color.a);
}
```

`_toLinear` / `_toGamma` 是标准 sRGB 传递函数（0.04045 / 1.055 / 2.4 / 0.0031308）。gamut 处理只动彩度这一点很关键：**同一明度在任何色相上看起来一样亮**，所以「换色相、留明度」就能让六套配色的对比度落在同一档。

### 5.2 中性色阶：整条转色相

`ui/theme/palette.dart` 里的 `DshPalette` 是手工常量（浅色「晨雾」、深色「深海石板」），`NeutralTones` 把它们打包成 52 个槽位，并以 `baseHue = 266°` 为基准相位。

```dart
/// 转到 [tintHue]、彩度乘 [tintChroma] 的整条中性色。结果按参数缓存。
static NeutralTones of({required double tintHue, required double tintChroma}) {
  if (tintHue == baseHue && tintChroma == 1) return defaults;
  return _cache.putIfAbsent((tintHue, tintChroma), () {
    if (_cache.length > 32) _cache.clear();
    final shift = tintHue - baseHue;
    Color t(Color c) => retint(c, hueShift: shift, chromaScale: tintChroma);
    const m = defaults;
    return NeutralTones(mistTop: t(m.mistTop), mist: t(m.mist), ink: t(m.ink), /* …52 项… */);
  });
}
```

明度一点不动，因此各级文字对比度、玻璃层次在每套配色里完全一致（注释称测试逐条验）。具体数值：浅色页面渐变 `#EBF1FE → #F6F7FC`，面色五档 `#FBFCFF / #F6F9FE / #EEF1F9 / #E7EBF4 / #DFE4EE`；文字 `#1E232E`（≥13）、`#4F5562`（≥6.2）、`#646974`（≥4.6）、`#A1A5AC`（约 2.5，仅装饰）；阴影基色 `#0B152D`（带蓝的冷墨）。深色 `#1D222C → #1B1C23`，五档 `#14171E … #343944`，文字 `#E6E9F0`（≥10.5）/ `#B6BBC5` / `#9A9EA9` / `#656971`。

浅色 / 深色的 `ColorScheme` 全部手写，明确不用 `ColorScheme.fromSeed`（tonalSpot 会把任何种子推成高彩度色阶，抹掉低饱和），且 `surfaceTint: Colors.transparent`——**关掉 M3 的 elevation 着色**。

### 5.3 强调色推导与对比度守卫

`ui/theme/accent.dart` 的推导表（L 为 OKLCH 明度，彩度为强调彩度的倍数）：

| 角色 | L | 彩度比 |
|---|---|---|
| seed / pressed | 0.53 / 0.47 | 1 / 0.95 |
| container / onContainer | 0.93 / 0.33 | 0.26 / 0.70 |
| bubble / glow | 0.918 / 0.819 | 0.29 / 0.68 |
| seedDark / pressedDark | 0.764 / 0.704 | 0.76 |
| onSeedDark | 0.231 | 0.39 |
| containerDark / onContainerDark | 0.361 / 0.909 | 0.51 / 0.24 |
| bubbleDark / glowDark | 0.314 / 0.52 | 0.29 / 0.72 |

任意取色 → 整套餐：取该色色相，彩度封顶 `maxChroma = 0.13`（品牌蓝 `#4D6BFE` 是 OKLCH(0.59,0.22,270)，注释称"饱和度几乎顶格，大面积看久了刺眼"，默认雾蓝保留其色相、彩度压到 0.125），明度夹在 0.30–0.60，深色再提 `darkLift = 0.234`。

```dart
/// 对比度守卫：色相、彩度不动，只沿明度移动，直到
/// 强调色对 surface ≥ 3:1，且 onAccent 对强调色 ≥ 4.5:1。
static Color guard(Oklch start, {required Brightness brightness, required Color surface, required Color onAccent}) {
  bool ok(Color c) => contrastRatio(c, surface) >= minOnSurface && contrastRatio(onAccent, c) >= minText;
  final first = start.toColor();
  if (ok(first)) return first;
  final dark = brightness == Brightness.dark;
  var pass = dark ? 1.0 : 0.0;
  var fail = start.l;
  for (var i = 0; i < 24; i++) {
    final mid = (pass + fail) / 2;
    if (ok(start.copyWith(l: mid).toColor())) { pass = mid; } else { fail = mid; }
  }
  return start.copyWith(l: pass).toColor();
}
```

六套预设：`mist`(266°, chroma×1)、`daiqing`(238°, ×0.9)、`dusk`(295°, ×0.85)、`turquoise`(190°, ×0.7)、`amber`(75°, ×0.75)、`graphite`(262°, ×0.25)。每套同时带 `haze`（左下角光晕，色相 +33° 的邻近色）。

### 5.4 语义角色

`ui/theme/semantic_colors.dart` 的 `DshColors`（ThemeExtension）定义了这些角色：

- 文字层级：`textTertiary`（≥4.5，仍承载信息）、`textDisabled`（不得承载必要信息）。
- 状态四组，每组四个槽：`success/onSuccess/successContainer/onSuccessContainer`，`warning/…`，`danger/…`（与 `colorScheme.error` 同值），`info/infoContainer/onInfoContainer`。注释："状态色一律低饱和：鲜绿 / 鲜红一出现，界面立刻变成运维面板。"
- diff：`diffAddBg/Fg`、`diffDelBg/Fg`、`diffHunkFg`。
- 代码井：`codeWellBg`、`codeWellHeader`、`codeWellFg`、`codeWellBorder`、`lineNumberFg`。
- `ansi`：16 色（SGR 30–37 + 90–97），对 `codeWellBg` 全部 ≥4.5；浅色井底的「白」被映射成深灰 `#1E232E`，否则看不见。
- `identity` / `onIdentity`：8 组容器 / on-容器，固定不随 accent 转；下标用固定 FNV-1a（`0x811c9dc5` / `0x01000193`），注释明确不用 `String.hashCode`，因为 Dart 不保证跨进程稳定、重启后颜色会整体重排。
- `toolContainers` / `onToolContainers`：按 `ToolTone` 顺序的 8 类（terminal / read / edit / search / web / agent / plan / neutral），"一张 `bash` 行在任何配色下都必须长得一样：色相本身就是语义"。

**随配色变的只有中性格**，语义色原样不动：

```dart
static DshColors forAccent(Brightness brightness, AppAccent accent) {
  final dark = brightness == Brightness.dark;
  final base = dark ? DshColors.dark : DshColors.light;
  final n = NeutralTones.forAccent(accent);
  if (identical(n, NeutralTones.defaults)) return base;
  return dark
      ? base.copyWith(textTertiary: n.paperFaint, textDisabled: n.paperGhost, diffHunkFg: n.paperMuted,
          codeWellBg: n.codeWellDark, codeWellHeader: n.codeWellHeaderDark, codeWellFg: n.paper,
          codeWellBorder: n.codeWellBorderDark, lineNumberFg: n.lineNumberDark)
      : base.copyWith(textTertiary: n.inkFaint, textDisabled: n.inkGhost, diffHunkFg: n.inkMuted,
          codeWellBg: n.codeWell, codeWellHeader: n.codeWellHeader, codeWellFg: n.ink,
          codeWellBorder: n.codeWellBorder, lineNumberFg: n.lineNumber);
}
```

两条硬约束写在类注释里：所有 mono / 代码 / diff / ANSI **必须**铺在 `codeWellBg` 上，不能直接放在玻璃或页面渐变上；文字类前景对底色 ≥4.5，容器上的 on-色 ≥7。`palette.dart` 末尾导出了 `contrastRatio(a, b)`（WCAG 2.x 相对亮度）"给测试和运行时断言用"。

### 5.5 明暗配对

不是「浅色反相」，而是两套独立手调的印次：

| 维度 | 浅色 | 深色 |
|---|---|---|
| 页面 | 晨雾渐变 `#EBF1FE→#F6F7FC`，彩度 ≤0.019 | 深海石板 `#1D222C→#1B1C23`，明度 0.23–0.25（"不是纯黑科技风"） |
| 主文字 | `ink #1E232E` | `paper #E6E9F0`（对深色面 ≥10.5，不是纯白） |
| 主色 | `seed`（L 0.53） | `seedDark`（L 0.764）+ `onSeedDark` 深墨字 |
| 玻璃 | 白玻璃（白 62%–70%）+ 白高光 | 烟灰玻璃 `smoke #292E39` + 白 5%–12% 高光 |
| 描边 | 冷墨 6%–8% | 白 7%–9% |
| 遮罩 | `#0B111F` @32% | 纯黑 @48% |
| 阴影 | 冷墨 `#0B152D` @8% | 纯黑 @35% |
| 光晕 | 主色 42% + 邻近色 38% | 28% / 24% |

`tertiary`（暮紫 `#6B578F`）与 `error`（砖玫红 `#A54743`）在两套方案里都固定，不随 accent 转——它们是语义色。深色方案里 `primary` 提亮后配套 `onPrimary` 换成同色相深墨，形成「浅底深字」的深色按钮。

---

## 6. 玻璃 / 材质配方

`ui/theme/surfaces.dart` 定义 `GlassTier` 四层，`ui/theme/glass.dart` 负责渲染。关键取舍：**只有 chrome / sheet 真模糊**。

| 层级 | 用在哪 | 模糊 |
|---|---|---|
| chrome | 顶栏胶囊、圆钮、输入条、底栏（浮在滚动内容上） | 有 |
| sheet | 底部弹层、菜单、抽屉 | 有 |
| card | 设置卡、审批卡、工具组（躺在页面背景上） | 无 |
| pill | 思考胶囊、模型胶囊、状态 chip | 无 |

理由是 card / pill 背后只是静态渐变，"半透明白就已经读作磨砂，再上 `BackdropFilter` 只是白白烧 GPU（列表里几十个就是几十次模糊）"。

具体数值（`DshSurfaces.light` / `.dark`）：

| 层级 | 填充 | 无模糊兜底 | 发丝 / 宽 | 顶边高光 | σ | 饱和度 | 投影 |
|---|---|---|---|---|---|---|---|
| chrome 浅 | 白 70% | `#FBFCFF` 96% | 冷墨 8% / 0.5 | 白 85% | 18 | 1.3 | 冷墨 8% b24 y8 + 5% b3 y1 |
| sheet 浅 | `#F6F9FE` 82% | 不透明 | 7% / 0.5 | 白 90% | 24 | 1.4 | 冷墨 10% b32 y8 |
| card 浅 | 白 62% | 白 72% | 6% / 0.5 | 白 70% | — | — | 无 |
| pill 浅 | 白 55% | 白 66% | 7% / 0.5 | 白 75% | — | — | 无 |
| chrome 深 | `#292E39` 72% | 97% | 白 9% | 白 12% | 18 | 1.2 | 黑 35% b24 y8 + 25% b3 y1 |
| sheet 深 | `#232832` 86% | 不透明 | 白 8% | 白 10% | 24 | 1.2 | 黑 40% b32 y8 |
| card 深 | 白 5% | 白 6% | 白 7% | 白 6% | — | — | 无 |
| pill 深 | 白 6% | 白 7% | 白 8% | 白 8% | — | — | 无 |

绘制顺序：**模糊背后内容 → 叠半透明填充 → 发丝描边 + 顶边高光 → 外投影**。

```dart
// ui/theme/glass.dart
static ImageFilterConfig _filterFor(double sigma, double saturation) {
  final blur = ImageFilterConfig.blur(sigmaX: sigma, sigmaY: sigma, bounded: true);
  if (saturation == 1) return blur;
  return ImageFilterConfig.compose(
      outer: ImageFilterConfig(ColorFilter.matrix(_saturate(saturation))), inner: blur);
}

/// 保亮度的饱和度矩阵（Rec. 709 权重）。
static List<double> _saturate(double s) {
  final r = 0.2126 * (1 - s), g = 0.7152 * (1 - s), b = 0.0722 * (1 - s);
  return <double>[
    r + s, g, b, 0, 0,  r, g + s, b, 0, 0,
    r, g, b + s, 0, 0,  0, 0, 0, 1, 0,
  ];
}
```

四个易漏的细节：

1. `blur(bounded: true)`——采样不越出形状边界，边缘不会被外面的颜色"渗"进来。
2. **描边画在形状内侧**：`shape.getOuterPath(rect.deflate(width/2))`，线宽 `max(hairlineWidth, 0.5)`；顶边高光用 `LinearGradient(top→bottom, [rim, rim透明], stops [0, 0.45])`，线宽 `max(width, 0.8)`。
3. **阴影单独画**：玻璃内部半透明，普通 `BoxShadow` 画在形状下方会透过玻璃、又被模糊一次，中间发灰。所以用 even-odd 路径只裁形状外部：`extent = max(blurRadius*2 + |spreadRadius| + |offset|)`，`addRect(rect.inflate(extent+2))` 减去形状自身再 `clipPath`。
4. **降级**：`!surfaces.blurEnabled || highContrast || uiTraceNoBlur` 时不创建 `BackdropFilter`，改近乎不透明的 `fallbackFill`（"观感是磨砂纸，可读性不降"）。同屏多个互不重叠的模糊件放进一个 `BackdropGroup` 并传 `grouped: true`，引擎只采一次背景；`settled` 0→1 用 `glassIn = 120ms` 把不透明填充渐变回玻璃，模糊层始终留在树里，子树不重建；`GlassOverNativeView` 在原生 View 上方直接去掉模糊。

---

## 7. 页面骨架：`AppPage`

`ui/shell/page_frame.dart`。设计意图写在文件头：没有 AppBar 色块，左上角一颗浮动玻璃返回键，标题是内容顶部的大标题（详情页可换成 `hero`），滚动是连续系统滚动，标题滑到栏下时淡出、紧凑标题升进栏里。

```dart
class AppPage extends StatefulWidget {
  const AppPage({super.key, required this.title, this.subtitle, this.hero,
    this.slivers = const [], this.actions = const [], this.showLargeTitle = true,
    this.padBottom = true, this.solidBar = true, this.leading});
  static const contentWidth = AppSpace.readingWidth; // 720
  static double sideFor(double width, {double inset = 0}) =>
      math.max(inset, (width - contentWidth) / 2).floorToDouble();
}
```

提供的能力与对应数值：

- **安全区**：`padding.top + barHeight(56)` 作为列表首项 `SliverToBoxAdapter`；底部 `padding.bottom + 32`；`sideInsetFor(padding)` 处理横屏刘海 / 导航栏，`sideFor` 让内容在 720 列内居中，栏上的键仍贴窗口边。
- **大标题滚动淡出**：整页偏移写进 `ValueNotifier`，钳到 `_maxHeaderHeight = 400`；透明度 `1 - offset/(headerHeight*0.6)`；栏内标题 `(offset - headerHeight*0.4)/20` 并伴随 `Transform.translate(Offset(0, 6*(1-t)))`。
- **回拉放大**：`Transform.scale(1 + (-offset/900).clamp(0.0, 0.1))`，对齐 `topStart`；标题淡出后 `TickerMode(enabled: opacity > 0)` 让里面的动画停住。
- **顶部渐隐**：`solidBar ? BackdropVeil.top(height: top, feather: 12) : TopFade(height: top + 12)`，不透明度 `(offset/24).clamp(0,1)`——静止时不画，避免给光晕加色。
- **浮层结构**：`AppBackdrop → Scaffold(backgroundColor: transparent) → Stack[CustomScrollView, veil, header]`，header 是 `BackdropGroup > NavigationToolbar(centerMiddle: true, middleSpacing: 8)`，左右内边距 `12 + inset`。
- **返回**：`GlassIconButton(icon: AppIcons.back)` → `Navigator.maybePop()`；`leading` 可整颗替换（如网页模式的宿主控制条）。
- **转场**：不自己写，靠主题的 `PageTransitionsBuilder`（见下）；`AppMotion.scrollPhysics` 在灵动档换成 `BouncingScrollPhysics`。
- 无障碍：`Semantics(header: true, namesRoute: true)`、标题 `maxLines: 1` + 省略号、`AnnotatedRegion<SystemUiOverlayStyle>(dshSystemOverlay(...))`。

```dart
double _headerOpacity(double offset) => (1 - offset / (_headerHeight * 0.6)).clamp(0.0, 1.0);

double _barTitle(double offset) {
  if (!_hasHeader) return 1;
  return ((offset - _headerHeight * 0.4) / 20).clamp(0.0, 1.0);
}

// 栏中标题：只改不透明度 + 6dp 位移，不做阈值切换
final t = _barTitle(offset);
return Opacity(opacity: t,
    child: Transform.translate(offset: Offset(0, 6 * (1 - t)), child: child));
```

`GlassIconButton`：44dp 圆形 chrome 玻璃，22dp 字形，`grouped: true`，按下反馈加在内容上而不是玻璃上（"缩放任一模糊面都会每帧重新采样背后的内容"）。

## 8. 二级页转场

`ui/theme/page_transitions.dart`：iOS 式水平推入，新页从右滑入并在前缘带柔和阴影，底页左移四分之一并变暗。返回两条路径共用一套跟手逻辑——Android 14+ 预测返回（`android:enableOnBackInvokedCallback`，走 `PredictiveBackRoute` 钩子）与前缘 20dp 的应用内横滑。松手过半或右甩（≥1 屏宽/秒）即离场，否则用 `sheetSpring` 落回。

数值：`push = 300ms`（灵动档 `pushFluid = 360ms`，`instant` 为 0）；推入曲线 `AppMotion.glide`；前缘阴影宽 14dp，渐变到黑 6%（浅）/ 22%（深）；底页 `Offset(-0.25, 0)` + 黑 10% / 32%；卡片起的页面在灵动档从卡片矩形长大（先 `_fadeBy = 0.3` 淡入），底页改为 `SnapshotWidget` 快照，避免玻璃每帧重采样背景。

---

## 9. Token 如何被消费

`ui/settings/settings_widgets.dart` 把几何独立成一个类，注释里直接画了行结构图：

```dart
abstract final class SettingsMetrics {
  static const inset = 16.0;      // 卡片边 → 图标盘 / 开关轨道
  static const trailingPad = ListPageRow.trailingPad;
  static const icon = 32.0;       // 图标盘直径
  static const iconGlyph = 18.0;  // 盘内字形
  static const lineGlyph = 20.0;  // 二级页无线图标
  static const iconGap = 12.0;
  static const textStart = inset + icon + iconGap; // 60
  static const rowHeight = 52.0;
  static const rowHeightTwoLine = 64.0;
}

const kSettingsGroupMargin = EdgeInsets.fromLTRB(16, 0, 16, 24);
TextStyle? settingsTitleStyle(BuildContext context) =>
    Theme.of(context).textTheme.bodyLarge?.copyWith(fontSize: 15, height: 1.4);
```

图标盘取 `DshColors.identity[tint]` / `onIdentity[tint]`（危险行动 `dangerContainer` / `onDangerContainer`）；行高由 `ConstrainedBox(minHeight: …52/64)` 给，内边距 `fromLTRB(16, 6, endsInGlyph ? trailingPad : 16, 6)`，副标题用 `bodySmall + textTertiary`，值用 `bodyMedium + onSurfaceVariant`；`InfoRow` 的数值可选 `AppType.monoLabel(height: 1.6)` 或 `AppType.tabular(...)`。分组标题 `labelLarge + onSurfaceVariant`，组间距 24，卡片到脚注 8。

`ui/chat/chat_header.dart` 是玻璃 + 动效的典型消费：整条栏由若干 `GlassSurface(tier: GlassTier.chrome, grouped: true)` 组成（44dp 圆键、`stadium: true` 的标题胶囊），共用一个 `BackdropGroup`；标题 `titleSmall.copyWith(fontSize: 15, height: 1.3)`，状态行 `labelSmall.copyWith(fontSize: 11, height: 1.25)`，状态点 6dp、间距 5dp；胶囊高度随字号伸缩 `max(44, 15*1.3 + 11*1.25 + 8)`；宽度变化走 `SmoothSize(duration: AppMotion.of(context, AppMotion.standard), curve: AppMotion.std)`。`ChatHeader.barHeight = 56.0`，与二级页返回键栏同一个数。

---

## 10. 声明式主题包（`themes/theme_pack.dart`）

主题不是编译期常量，而是一份 `theme.json`（schema 1）投影出来的。`extends` 只允许继承内置包，且"只有外观被继承，永远不继承内置包的 id、name 等元数据"。

可覆盖的分区与取值范围（来自各 `parse`）：

- `palette`：`seed` / `seedDark` / `tintHue`(0–360) / `tintChroma`(0–2) / `glowOpacity`(0–1) + `light`/`dark` 各自最多 48 个颜色 token（`#RRGGBB` 或 `#AARRGGBB`），含 `syntaxKeyword/String/Number/Comment/Function/Type`。
- `surfaces`：`preset`（glass / paper / flat / outlined）、`chromeBlur` / `sheetBlur`(0–40)、`cardOpacity` / `pillOpacity`(0–1)、`hairlineWidth`(0–3)、`rimOpacity`、`shadowOpacity`、`backdropImage`(仅 .png/.webp/.gif)、`pattern`(none/dots/grid/lines/diagonal/grain)、`patternOpacity`、`patternScale`(0.5–3)、`glowLayout`(corners/top/bottom/center)、`backdropBlur`(0–40)。
- `typography`：四个字体角色（`system` / `serif` / `mono` / 本地 .ttf/.otf 文件名）、`readingScale`(0.85–1.25)、`readingLineHeight`(1.2–2.0)、`headingScale`(0.85–1.35)、`readingLetterSpacing`(-0.5–2.0)、`headingLetterSpacing`(-1.0–4.0)、`headingWeight`(300–900 的百位倍数)、`codeScale`(0.85–1.2)。
- `shapes`：`cornerScale`(0–1.6)、`borderWidth`(0–2.5)、`turnGap`(12–40)、`inTurnGap`(4–20)、`gutter`(10–28)、`cornerStyle`(squircle/round/bevel)、`bubbleCorners`(uniform/tail/leaf)、四个绝对半径（`bubbleRadius` 等 0–36）、气泡内边距。
- `components`：约 20 个枚举（顶栏样式与标题字体、输入条样式、发送键样式与形状、用户气泡样式、助手样式、建议卡、代码块、代码头、轮次分隔、标题样式、项目符号、空状态布局与 hero 样式等）。
- `emptyState`：布局、hero、问候语与副标题（`ThemeLocalizedText` 只带 zh / en）。

`theme_style.dart` 负责把它投影到 Flutter：`scaleRadius(base) = (base * cornerScale).clamp(0.0, 44.0)`；`bevel` 的切角是 `(r.x * 0.5).clamp(0.0, 10.0)`（"切半个半径读作倒角，切满半径会把小方块变成菱形"）；`bubbleCorners.tail` 把右下角固定 4dp，`leaf` 把右上/左下固定 6dp。

内置五套：`paper`（纸墨书卷，朱砂印、衬线、cornerScale 0.7）、`bamboo-celadon`（竹韵青瓷，cornerScale 1.05 + leaf 气泡）、`terminal-noir`（极夜终端，全等宽、bevel、cornerScale 0.5、gutter 14）、`sakura-card`（落樱手账，cornerScale 1.32 + tail 气泡）、`amber-cafe`（琥珀咖啡馆，flat 预设）。

---

## 11. 相对原生 Material3 到底多做了什么

1. **高程体系被整体替换。** M3 用 `elevation` + `surfaceTint` 着色表达层级；这套把所有组件 `elevation: 0`、`surfaceTint: Colors.transparent`（`app_theme.dart` 逐组件设置，含 `Card`、`Dialog`、`BottomSheet`、`PopupMenu`、`Menu`、`FAB`、`NavigationBar`），层级改由「渐变背景 ↔ 真模糊玻璃 ↔ 半透明卡 ↔ 发丝线」四层材质表达，唯一的阴影只画在玻璃外沿且很淡。
2. **形状是连续曲率，不是圆弧。** M3 的 `RoundedCornerShape` 在直线与圆弧接缝处曲率突变；这里全部走引擎原生 `RoundedSuperellipseBorder`，且五档半径 + 胶囊构成固定词汇，业务代码不写半径字面量。
3. **字重只有两档，且是为 CJK 字体现实做的取舍。** M3 的 type scale 默认 w400/w500 并用；这里全局 400/600（展示 300），因为 AOSP 只带 Regular、w500 在中文上看不出差别，层级改由字号 + 颜色承担（外加 `eyebrow` 这种"小字号 + 字距"的替代分割线手段）。
4. **色彩不是 `fromSeed` 生成的。** M3 的 tonalSpot 会把任何种子推成高彩度色阶；这套手写 15 个 `ColorScheme` 槽 + 用 OKLCH 只换色相保明度地重染整条中性色，使「换配色 = 换色调，对比度不变」成立，并有 `guard()` 用 24 步二分把主色逼进 3:1 / 4.5:1。
5. **语义色是一等公民，且与强调色解耦。** M3 只有 error 一组；这里是 success / warning / danger / info 四组四槽 + diff 五槽 + 代码井五槽 + 16 色 ANSI + 8 组身份色 + 8 类工具色，并规定「代码必须铺在 `codeWellBg` 上」「容器 on-色 ≥7」。
6. **玻璃是一套有成文规则的材质层。** M3 没有 backdrop blur；这里定义了四个 tier 的填充 / 模糊 / 描边 / 高光 / 投影完整配方，并自带降级（无模糊兜底填充）、分组采样（`BackdropGroup`）、动画期不采样（`settled`）、原生 View 上方去模糊（`GlassOverNativeView`）。
7. **动效是带物理的常量表。** M3 只有 duration / easing 令牌；这里额外有 8 个 `SpringDescription`、`settle()` 的速度封顶与容差、`rubberBand()`、`SpringCurve` 弹簧转曲线、`reduced()` 全链路归零、以及独立的「灵动档」开关（`AppMotionScope`）。
8. **页面骨架是自己写的，不是 `Scaffold` + `AppBar`。** M3 的 `LargeAppBar` 是折叠 toolbar；`AppPage` 提供的是「浮动玻璃返回键 + 内容内大标题 + 连续滚动淡出 + 双标题交接 + 回拉放大 + 顶部 veil 对齐背景」的组合，宽度在 720 列居中、栏键仍贴窗口边，并统一接管二级页转场与预测返回。

---

### 附：本报告未能覆盖的部分

`feather.dart`、`frame_clock.dart`、`highlight_theme.dart`、`ink_glow.dart`、`theme_reveal.dart` 未读取（不在本次指定范围）；`ui/settings/settings_page.dart` 在该路径不存在（404），其角色由同级 `settings_widgets.dart` 代表。`ui/chat/chat_screen.dart` 抓取成功但被工具截断，报告只引用了其中可见的 `AppSpace` / `AppMotion` / `GlassTier` 消费点。
