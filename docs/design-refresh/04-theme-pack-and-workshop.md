# dsh-Go「主题包 + 创意工坊」拆解，和 Lxmusic 的落地做法

> 目标：把你在 dsh-Go 外观页最下面看到的那两块——**主题包** 和 **主题创意工坊**——从结构到代码讲清楚，并给出 Lxmusic 版本的实现方案。
> dsh-Go 部分全部来自源码（路径相对 `app/lib/`）。Lxmusic 部分是设计，不是现状。

---

## 一、先看结论

那一屏不是"主题列表"，而是**一套三层结构**：

```
声明层  theme.json（纯数据，没有一行代码）
   ↓  严格校验（schema + 素材字节 + 体积）
存储层  files/themes/user-<id>/  ← 原子安装、崩溃自愈
   ↓  投影（ThemeExtension 接管颜色/形状/字体/材质/组件开关）
渲染层  ThemeData + DshThemeStyle，所有页面自动跟着变
   ↓
分发层  zip 导入导出  ⇄  创意工坊（社区目录、投稿、审核）
```

四个关键点，缺一个就不成体系：

1. **主题是数据，不是代码**。用户装的包不能执行任何东西，最多带图片和字体。
2. **未知字段 = 直接拒绝**。没有"忽略不认识的键"的宽容模式，所以包不会出现"看起来生效了一半"。
3. **安装是原子的**。`staging → rename → .old 备份`，崩在任何一步，下次启动自动回滚。
4. **主题包与"自定义配色"互斥**。选了包就关掉跟随壁纸/自定义色，选了配色就清掉包，不会出现两套规则打架。

---

## 二、那一屏的结构（`ui/settings/appearance/theme_packs_section.dart`）

从上到下的六类行，**点行即应用**，没有"列表 → 详情 → 应用"三段式：

| # | 行 | 行为 |
|---|---|---|
| 1 | 晨雾玻璃（默认） | `selectThemePack(null)` 回到默认；当前是默认时打勾 |
| 2 | 内置包 ×5（纸墨书卷 / 竹韵青瓷 / 极夜终端 / 落樱手账 / 琥珀咖啡馆） | 应用 |
| 3 | 用户包（导入或工坊装的） | 应用；菜单多一项「移除」 |
| 4 | 自定义并创建主题包 | 打开主题工坊（Studio） |
| 5 | 导入主题包 (.zip) | 选文件 → 安装 → 自动应用 |
| 6 | 主题创意工坊 | 打开工坊，并预置筛选 `kind = theme` |

每行右侧菜单：**以此为模板编辑 / 导出 ZIP / 移除**（红色）。

### 2.1 缩略图不是截图，是代码画的

每行的 30×30 小图完全由该包自己的令牌现场绘制：

- 外框：squircle r=9，填 `backdropTop → backdropBottom` 渐变（方向读 `surfaces.backdropGradient`：vertical / diagonal / horizontal / radial）
- 描边：该包的 `seed` 色，选中 1.8dp、未选中 1.0dp 且降透明度
- 内部：上方一条 13×6 圆角块 = 用户气泡色，下方一颗 6dp 主色圆点 + 一条 3.5dp 灰条 = 输入框

**这个做法值得直接抄**：不需要为每个主题出图，不需要 CDN 存缩略图，新增主题零成本，而且永远不会"缩略图和实际效果不一致"。

### 2.2 导入的错误是分类的

```dart
enum ThemeImportProblem { notAZip, noPack, badPack, missingAsset, badAsset, tooLarge, storage }
```

每一类都有中英文文案（`themeImportProblemText`），而不是统一弹"导入失败"。用户能自己判断是"选错文件"还是"包缺素材"。

---

## 三、五层实现

### 3.1 声明层：`theme.json`

顶层字段：

| 键 | 类型/范围 | 必填 | 说明 |
|---|---|---|---|
| `schema` | 必须是 `1` | ✅ | 硬等值，没有"未来版本降级"分支 |
| `id` | `^[a-z0-9]+(-[a-z0-9]+)*$` ≤40 | ✅ | 公共 ID |
| `name` | ≤120 字 | ✅ | 无 `title` 时的名字 |
| `title` | `{zh?, en?}` | | 双语标题 |
| `description` / `tags` | ≤512 / ≤8 个 | | 列表副标题 |
| `author` / `license` / `source` | — | 上架工坊时必填 | |
| `extends` | 内置包 id | | 只继承**外观**，见下 |
| `palette` `surfaces` `typography` `shapes` `components` `emptyState` | 对象 | | 六个分区，各有默认值 |

六个分区里最细的是 `palette`：`seed` + `tintHue` + `tintChroma` + 明暗各 **48 个颜色令牌**（背景渐变、气泡、代码井、语义色、语法高亮…），没写的由 `seed` 推导。

**`extends` 的合并语义**（很容易做错）：

```dart
static Object? _mergeJson(Object? base, Object? over) {
  if (base is! Map || over is! Map) return over;
  if (over.isNotEmpty && over.keys.every((k) => k == 'zh' || k == 'en')) return over; // 双语整体替换
  final merged = {...base};
  for (final e in over.entries) {
    if (e.value == null) merged.remove(e.key);   // null = 回到 App 默认（不是"空值"）
    else merged[e.key] = _mergeJson(merged[e.key], e.value);
  }
  return merged;
}
```

三条规矩：`null` 是**删除**语义；`{zh,en}` 整体替换（只写中文不会残留父包英文）；**合并发生在解析期**，装到磁盘上的 `theme.json` 已经是展开后的完整包，不依赖对方 App 里有没有父包。

**未知键即失败**：`parse` 先遍历所有键，不在白名单里直接抛 `Unknown theme.json field: $key`。分区内同样。拼错枚举、多写字段 → 整包拒绝。

### 3.2 校验层：三道闸

| 闸 | 内容 |
|---|---|
| 结构 | zip 里 `theme.json` 恰好 1 个（可在根或一层目录）；严格 UTF-8 JSON 且是对象 |
| 素材 | 被引用的文件必须存在；PNG 要验头 + 完整性；WebP/GIF 验文件头与扩展名一致；字体验魔数 |
| 体积 | `theme.json` ≤128KB；单图 ≤8MB；单字体 ≤16MB；素材合计 ≤32MB；图片单边 ≤4096 且 `w*h*4 ≤ 16MB`（防"小文件声明巨画布"） |

越界是**拒绝**，不是夹取。真正做 clamp 的是渲染侧（半径夹到 0–44、alpha 夹到 0–1）。

坏包运行时还有三道兜底：`list()` 遇到坏目录跳过；缺素材抛 `FormatException`；`themePackByIdProvider` 兜底 `catch { return null }` → `activeThemePackProvider` 返回 null → 回默认主题。

### 3.3 存储层：前缀 + 原子写 + 自愈

```
files/themes/
  paper/                     ← 内置（其实没有文件夹，是代码常量）
  user-ink/                  ← 用户包：user- + 公共 id
  .staging-<micros>/         ← 安装中
  .old-<stamp>-user-ink/     ← 覆盖前的备份
  .trash-<stamp>-user-ink/   ← 待删除
```

- **`user-` 前缀消歧**：公共 id `ink` → `user-ink`；公共 id `user-ink` → `user-user-ink`，永不撞车。
- **安装原子化**：写 `.staging-*` → 若已存在则把旧目录 rename 成 `.old-*` → `staging` rename 成正式目录 → 删备份。rename 失败就把 `.old-*` 改回来。
- **自愈**：每次 list/load/install 前跑 `_tidy()`——清 `.staging-*`/`.trash-*`；对每个 id，**若正式目录不存在就把最新的 `.old-*` 改回去**（崩溃中断自动回滚）。
- **当前使用**不写在包里，是一个偏好键（`appearance.theme_pack`），值为内置 id 或 `user-xxx`，`null` = 默认。
- **工坊来源**额外有 `.workshop-source.json`（`{schema,kind,id,version,sha256,origin}`），用来区分"工坊包"和"手搓包"，并做降级/重装判定；**导出包时绝不带它**。

### 3.4 投影层：一个 `ThemeExtension` 接管一切

`DshThemeStyle` 是 `ThemeExtension`，`_build()` 里拼进 `ThemeData`，页面统一 `DshThemeStyle.of(context)`。

```dart
double scaleRadius(double base) => (base * shapes.cornerScale).clamp(0.0, 44.0);

double get cardRadius => shapes.cardRadius ?? scaleRadius(AppShape.md);

OutlinedBorder shapeFor(BorderRadius r) => switch (shapes.cornerStyle) {
  squircle => SquircleBorder(borderRadius: r),
  round    => RoundedRectangleBorder(borderRadius: r),
  bevel    => BeveledRectangleBorder(borderRadius: 切半半径(r)),
};
```

三条设计约束，决定它能不能"整套生效"：

1. **`null` 表示"交给组件默认"**，而不是"空值"。
2. **所有尺寸过一个缩放系数再 clamp**，所以包只写"整体圆角 1.15 倍"也能协调。
3. **`lerp` 对 `null` 做硬切**（t<0.5 取一端），避免过渡时变成透明。

### 3.5 编辑层：主题工坊（Studio）

`theme_studio_*` 是同一个 `theme.json` 的可视化编辑器：7 个分组（信息/颜色/材质/字体/形状/组件/空状态）+ 实时预览 + 撤销 + 换模板 + 随机灵感 + **直接编辑 JSON**（带行号定位报错、用同一个 `parse` 校验）。

一个关键性能细节：

> 预览按 80ms 节流重算——"每拖一次滑杆就 build 一次 ThemeData，会把拖拽的帧吃掉"。

---

## 四、创意工坊（workshop）

工坊的规模比主题包大一个量级（21 个 UI 文件 + 11 个状态文件 + 一个 Cloudflare Worker + 一套审核）。但骨架只有三句话：

> **目录是静态 JSON，包是内容寻址的 zip，安装是一次带收据的替换。**

### 4.1 三个页签

| Tab | 职责 | 数据来源 |
|---|---|---|
| 发现 | 搜索 + 种类筛选（宠物 / 伙伴 / 主题包）+ 列表；详情弹层里安装/更新 | `GET /market/workshop.json`（**静态 JSON，不是 API**） |
| 已安装 | 本机已装资源、更新入口、卸载 | 本机收据；目录只用来在行上贴「有更新 / 已撤回」 |
| 我的投稿 | 本人投稿 + 审核状态筛选 + 撤回 | `GET /api/workshop/v1/submissions`（需要登录） |

入口有两处，地址是构建期注入的（`--dart-define=DSH_WORKSHOP_ORIGIN=…`），留空则入口直接不出现——**没有工坊服务的版本不会露出死入口**。

### 4.2 目录与包地址：静态化 + 内容寻址

```
GET /market/workshop.json                      ← 全量目录，带 ETag，可 CDN 缓存
GET /market/workshop/<kind>/<id>/<ver>/<sha256>.zip   ← 不可变，路径里带内容哈希
GET .../<sha256>/preview/<png sha>.png         ← 预览图同样内容寻址
```

两个设计决定省掉了整个后端：

1. **目录是静态文件**，Worker 只在发布/审核时重写它，读侧零计算、可直接 CDN。
2. **包地址含 sha256**，天然不可变（改内容必然换 URL），所以可以永久缓存、可以 Range 续传、可以多镜像。

### 4.3 一条作品的元数据

```dart
class WorkshopMetadata {
  final String kind, id, version, minApp, author, license, source, sha256, description;
  final Map<String, String> title;   // {'zh':…, 'en':…}
  final List<String> tags;
  final int size;
  final String? previewSource;
}
```

硬约束（服务端与客户端**同一套**，客户端先校验再发请求）：

| 字段 | 规则 |
|---|---|
| `kind` | `pet` / `companion` / `theme`，未知 kind 直接当不支持 |
| `id` | `^[a-z0-9]+(-[a-z0-9]+)*$`，≤40 |
| `version` / `minApp` | SemVer，按数字串比较（不要转 int，否则 `1.10 < 1.9`） |
| `license` | 8 个固定 SPDX 白名单，不自由填 |
| `source` | HTTPS、无 userinfo、≤2048 |
| `sha256` / `size` | 64 位小写 hex / ≤50 MiB |

### 4.4 安装：五步，每一步都能失败在一个稳定的错误码上

```
1) 重新拉目录（必须新鲜，不能用缓存装）
      → 核对 kind / version / sha256 / size、是否撤回、minApp
2) 空间预检：size + staging(256MiB) + 运行时复制量 + 4MiB
3) 下载（Range 续传 + 取消），文件名就是 <sha256>.zip
4) 双重校验：长度 == size 且 SHA-256 一致；再复核一次目录
5) 交给安装器：staging 写包 + 写收据 → 一次 rename 上线
```

第 5 步的关键：**收据和包一起进 staging、一起切换**，没有"先装包再补数据库"的双写窗口。

### 4.5 收据与版本围栏

装完在包目录旁写 `.workshop-source.json`：

```json
{ "schema": 1, "kind": "theme", "id": "sakura", "version": "1.2.0", "sha256": "…", "origin": "https://go.dshtui.com" }
```

覆盖安装时用它做三道围栏：

| 情况 | 结果 |
|---|---|
| 身份不同（kind/id）或来源不同 | `install_conflict` → UI 弹"覆盖本机已有的？" |
| 新版本 < 旧版本 | `downgrade` 拒绝 |
| 版本相同但 sha 不同 | `version_rewritten` 拒绝（防"同号换包"投毒） |

### 4.6 发布：draft → 上传 → pending → approved / rejected

- 第一步 `POST /submissions` 建草稿，**用 `requestId` 做幂等键**，服务端 `submissionId = sha256(origin\naccountId\nrequestId)[:32]`，重发不会产生第二条。
- 第二步 `PUT /submissions/<id>/archive` 传 zip 原始字节；服务端验完包转 `pending`。
- 审核通过 → 进目录；驳回 → 原因写回 `reviewReason`，作者在"我的投稿"里看到。
- 作者可撤回；撤回是终态，不可恢复。
- 身份用 **GitHub 设备码登录**（scope 为空），令牌只存本机安全存储，服务端只拿它换 `accountId`，不落库。

### 4.7 服务端校验：三层

| 层 | 内容 |
|---|---|
| metadata 形状 | kind/id/version、中英 title 必填、license 白名单、HTTPS、sha/size、`rightsConfirmed === true` |
| zip 结构 | 定位 EOCD、单磁盘、拒绝 `\` 与 `..`、NFC + casefold 查重名、拒绝加密/符号链接、只允许 store/deflate、展开 ≤256MiB |
| 按 kind 验 manifest | 主题：`schema===1` + 调色板/字体/组件白名单 + 字体魔数；宠物/伙伴各有自己的清单校验 |

批准时**重新读一遍 zip 与预览图的实际摘要并重跑验证器**——不是"信任上传时的那次校验"。

### 4.8 客户端防坏包

1. 严格解析：多字段/缺字段一律 `bad_catalog`，不猜。
2. **目录单调性**：`generatedAt` 不得回退、撤回集合不得变少，否则 `catalog_rollback`（防降级投毒）。
3. 目录与包必须同源、禁止跳转、`accept-encoding: identity`。
4. sha + size 双校验。
5. 卸载要传"观察到的收据"，期间被换过包就拒绝删。
6. 包内脚本/模型/音频一律不执行。

### 4.9 值得单独提的三点

- **"有更新"是算出来的，不是接口给的**：本机收据的 version/sha 与目录对比即可，省一个接口。
- **四态 UI 是标配**：首屏加载（22dp 圆环）、空态（带一句引导）、错误态（带重试）、**陈旧但可用**（保留旧行 + 顶部一条"没能刷新，先显示 X 的缓存"+ 重试）。
- **列表是一张卡切成多行**：相邻行共用一张卡的底，只有首/末行有圆角——比"每行一张卡"干净，比"纯列表"有界。

---
## 五、值得抄的 10 条

1. **主题 = 纯数据 + 素材**，永不执行代码（安全边界）。
2. **未知字段即失败**（避免"半生效"的幽灵 bug）。
3. **`null` = 回到默认**（比"可选字段有默认值"更好组合）。
4. **双语文本整体替换**（不做键级合并）。
5. **装到磁盘的是展开后的包**（不依赖父包存在）。
6. **原子安装 + 启动自愈**（用户永远有一个可用主题）。
7. **`user-` 前缀消歧**（一行代码解决公共 id 与本地 id 的命名空间）。
8. **缩略图用代码画**（零素材成本，永不与实物不符）。
9. **导入错误分类到 7 种用户可理解的文案**。
10. **包与配色来源互斥**（不会两套规则打架）。

---

## 六、Lxmusic 怎么落地

### 6.1 给音乐 App 的 `theme.json`

dsh-Go 的字段是为聊天界面设计的（气泡、代码井、语法高亮）。Lxmusic 需要换成音乐语汇，但**结构完全一样**：

```json
{
  "schema": 1,
  "id": "sakura-note",
  "name": { "zh": "樱色手账", "en": "Sakura Note" },
  "author": "ccch",
  "version": "1.0.0",
  "minApp": 3.7,
  "extends": "default",
  "palette": {
    "hue": 350,
    "chroma": 0.09,
    "light": { "background": "#FFF8F9", "accent": "#C45C7A" },
    "dark":  { "background": "#1E171A", "accent": "#E89AAF" }
  },
  "shapes": { "cornerScale": 1.15, "coverShape": "rounded", "listRadius": 14 },
  "type":    { "headingWeight": 700, "headingTracking": -0.3 },
  "material": { "glass": true, "blurDp": 2, "surfaceAlpha": 0.12, "edgeLight": 0.95 },
  "backdrop": { "image": "bg.webp", "gradient": "vertical", "opacity": 0.35 },
  "player":   { "coverStyle": "circle", "vinyl": true, "waveform": "bars" },
  "components": { "bottomBar": "floating", "tagStyle": "text", "listRow": "two-line" }
}
```

映射到现有代码：

| JSON | 现有实现 |
|---|---|
| `palette.hue / chroma` | `LxPalette.scheme(hue, chroma, dark)` → 整套 `ColorScheme` |
| `shapes.cornerScale` | `LxShapes` 三个半径乘系数后 clamp |
| `type.headingWeight` | `LxType` 的 title/display 字重 |
| `material.*` | `LiquidGlassTokens`（你已有的那张表） |
| `backdrop.image` | `ThemeCustomizationSection` 的壁纸通道 |
| `player.coverStyle` | `VinylPlayerCover` / `AlbumCover` 的形状分支 |
| `components.bottomBar` | `FloatingBottomBar` vs `FloatingGlassBottomBar` |

### 6.2 目录与状态

```
filesDir/themes/
  user-<id>/theme.json + 素材
  .staging-*  .old-*  .trash-*
prefs: "active_theme_id"   // null = 默认（当前 LxPalette 配色）
```

规则：**应用主题包 → 关掉「跟随封面取色」**；反过来手动选配色/开跟随封面 → 清掉 `active_theme_id`。

### 6.3 校验（Kotlin 版要点）

- zip 大小上限 32MB，`theme.json` ≤128KB，单图 ≤8MB
- 引用的素材必须存在；png 验头，webp/gif 验头
- `schema != 1` 直接拒
- 未知键直接拒（`JsonObject.keys` 比对白名单）
- 错误映射成 `ThemeImportProblem` 七种，UI 出中文文案

### 6.4 外观页新增区块（放在"配色"下面、"悬浮底栏"上面）

```
主题包
┌──────────────────────────────────────────┐
│ ◻ 默认                  ✓                │
│ ◻ 樱色手账               ⋮               │
│ ◻ 极夜终端               ⋮               │
│ ＋ 创建主题包                            │
│ ⬇ 导入主题包 (.zip)                      │
│ 🏪 主题创意工坊                          │
└──────────────────────────────────────────┘
```

每行的 30dp 缩略图按 §2.1 的方式，用包自己的 hue/chroma 现场画（背景渐变 + 一个 accent 圆点 + 一条灰条），不要截图。

### 6.5 与现有外观页的关系

- 「明暗 / 配色」照旧，但**一旦选了主题包，这两块显示为"由主题包定义"并置灰**（可点"恢复自定义"解绑）。
- 「悬浮底栏 / 液态玻璃」若包里声明了 `material.glass`，以包为准，开关置灰。

### 6.6 工坊：先做"零服务器"版本

dsh-Go 的工坊是一个 Cloudflare Worker + GitHub 登录 + 人工审核台。**Lxmusic 不需要一上来就这么重**——你已经有的两样东西足够搭一个能用的工坊：

- **GitHub Releases**（你发版就在用）：zip 放 release assets，天然支持 Range 和 CDN；
- **GitHub 仓库 + PR**：投稿就是 PR，审核就是 code review。

**目录 = 一个静态 JSON**，放在仓库里随 release 发布：

```json
{
  "schema": 1,
  "generatedAt": "2026-12-03T00:00:00Z",
  "entries": [
    {
      "kind": "theme",
      "id": "sakura-note",
      "title": { "zh": "樱色手账", "en": "Sakura Note" },
      "version": "1.0.0",
      "minApp": "3.8.0",
      "author": "ccch",
      "license": "CC-BY-4.0",
      "source": "https://github.com/ccch1mneyyy/Lxmusic",
      "sha256": "……64 位小写 hex……",
      "size": 1834201,
      "description": "樱色纸张底纹、圆角封面与细衬线标题。",
      "tags": ["粉色", "纸张", "圆角"],
      "preview": "https://…/themes/sakura-note/preview.png",
      "archive": "https://github.com/…/releases/download/themes/sakura-note-1.0.0.zip"
    }
  ],
  "withdrawn": []
}
```

客户端只做三件事：**拉目录 → 下 zip → 校验 sha256 → 装**。和你现在的"多镜像检查更新"是同一套逻辑，可以直接复用 `UpdateChecker` 的镜像回退。

**上架流水线（零后端）**：

```
作者提 PR：themes/<id>/theme.json + assets/ + preview.png
        ↓  CI（GitHub Actions）
  1. 校验 theme.json（schema/未知键/范围/素材存在）
  2. 打 zip、算 sha256
  3. 生成/更新 catalog.json
  4. 合并后在 release 里挂上 zip
        ↓
  客户端下一次拉目录就能看到
```

**举报/下架**：Issue 模板 + 手工把 id 加进 `withdrawn`，客户端拿到就禁用安装。

**什么时候需要升级成服务端**：当你要"作者自己上传、看审核状态、改价/改介绍"时。那时再按 dsh-Go 的形状补 4 个接口（提交/上传/我的/审核），其余逻辑（收据、版本围栏、sha256、内容寻址）**完全不用改**。
### 6.7 四步实施（每步都能跑）

| 步 | 内容 | 产出 |
|---|---|---|
| 1 | 数据层：`ThemePack` 模型 + `parse`（严格）+ `LxPalette` 投影 | 代码里能内嵌 3 个内置包，改 `active_theme` 就整套变色 |
| 2 | 存储层：zip 导入/导出 + 原子安装 + `tidy()` 自愈 | 能导入自己做的包，重启不丢 |
| 3 | UI 层：外观页"主题包"区块 + 代码画缩略图 + 七类错误文案 | 你能点着换主题 |
| 4 | 工坊：静态 catalog.json + Release 挂 zip + CI 校验上架 + 三 tab | 可分发给朋友 |

---

## 七、坑（dsh-Go 踩过的，直接避开）

1. **别用 `Map` 的宽松解析**：多一个字段就整包失效，比"半生效"好查一百倍。
2. **别把当前主题写进包目录**：放在偏好里，包目录只读。
3. **别在 UI 线程解 zip**：dsh-Go 放在 `compute` isolate；Android 端用 `Dispatchers.IO`。
4. **别省略 `.old` 备份**：安装中断是常态（用户切后台、系统杀进程）。
5. **别让缩略图和实物不一致**：用同一套令牌画，别截图。
6. **别在一次拖动里重建整个 Theme**：预览要节流（dsh-Go 80ms）。
7. **别让"主题包"和"自定义配色"同时生效**：一定二选一，且互相能解绑。
