# dsh-Go「创意工坊」实现拆解与技术规格

**取材**：`github.com` HTML 503、`raw.githubusercontent.com` 直连不可用；全部源码经 `https://ghproxy.net/https://raw.githubusercontent.com/ccch1mneyyy/dsh-Go/main/<path>` 与 `api.github.com` 取得（21 个 UI/workshop/state 文件、11 个 state、8 个 lib/workshop、4 篇文档、8 个 Worker 源文件、1 份 schema）。行号对应 `main` 分支 2026-12-03 快照。未取到的内容单列在文末，未做推断。

---

## A. 信息架构

工坊是一个列表页 + 三个页签 + 一个详情弹层，入口挂两处（宠物设置页、伙伴小屋菜单）。

`app/lib/ui/workshop/workshop_screen.dart:28`（三页签枚举与切换）：

```dart
enum WorkshopTab { browse, installed, mine }
...
child: SegmentedPill<WorkshopTab>(
  segments: [
    PillSegment(WorkshopTab.browse, l10n.workshopTabBrowse),
    PillSegment(WorkshopTab.installed, l10n.commonInstalled),
    PillSegment(WorkshopTab.mine, l10n.workshopTabMine),
  ],
  selected: _tab,
  onChanged: (t) => setState(() => _tab = t),
),
```

| Tab | 文件 | 职责 | 数据来源 |
|---|---|---|---|
| 发现 | `workshop_browse.dart`、`workshop_item_sheet.dart` | 搜索 + 种类筛选（全部/像素宠物/伙伴/主题包）+ 行列表；详情弹层里安装/更新 | `workshopCatalogProvider` ← `GET /market/workshop.json` |
| 已安装 | `workshop_installed.dart`、`workshop_installed_sheet.dart` | 本机已装资源、更新入口、卸载 | `workshopInstalledProvider` ← 本机收据（`PetLibrary`/`CompanionPackStore`/`ThemeLibrary`）；目录只往行上贴「有更新/已撤回」 |
| 我的投稿 | `workshop_mine.dart`、`workshop_mine_sheet.dart` | 本人投稿 + 审核状态筛选 + 撤回 | `workshopSubmissionsProvider` ← `GET /api/workshop/v1/submissions` |

入口与地址：`docs/design/workshop-app.md:171` 说明两处入口，默认地址 `https://go.dshtui.com`，构建期 `--dart-define=DSH_WORKSHOP_ORIGIN=<地址>` 覆盖，设空串则入口不出现；对应代码 `app/lib/state/workshop_dependencies.dart:24`：

```dart
const configured = String.fromEnvironment('DSH_WORKSHOP_ORIGIN', defaultValue: 'https://go.dshtui.com');
if (configured.isEmpty) return null;
```

「发现」的发布入口只在发现页顶部出现（`workshop_screen.dart:122-132`，`TextButton.icon(AppIcons.add, l10n.workshopMinePublish)`）；投稿页返回时若结果页要求「查看我的投稿」，页签自动切到「我的投稿」（`workshop_screen.dart:80-83`：`if (mounted && openMine == true) setState(...)`）。下拉刷新按当前页签分别处理（发现只刷目录；已安装先刷目录再刷本机；我的投稿重读列表）。

---

## B. 数据模型

一条作品 = **metadata（公开字段）+ 条目包装（url/blockedVersions/preview）**；服务端不存 submissionId 到目录，客户端只用 `(kind,id,version,sha256,size)` 判断是否当前公开。

`app/lib/workshop/workshop_models.dart:149-199`（真实结构与上限）：

```dart
class WorkshopMetadata {
  final String kind, id, version, minApp, author, license, source, sha256, description;
  final Map<String, String> title;      // {'zh': ..., 'en': ...}
  final List<String> tags;
  final int size;
  final String? previewSource;          // pet-idle | companion-preview | theme-preview
  String get identity => '$kind/$id';
  String get release => '$identity/$version';
  bool get supported => kind == 'pet' || kind == 'companion' || kind == 'theme';
  String get archivePath => '/market/workshop/$release/$sha256.zip';
}
```

约束（`workshop_models.dart:4-13`、`workshop-common.ts:3-15`）：

| 字段 | 规则 |
|---|---|
| `kind` | `pet` / `companion` / `theme`（app 未知 kind 按不支持处理，不猜） |
| `id` | `^[a-z0-9]+(?:-[a-z0-9]+)*$`，≤40 |
| `version` / `minApp` | SemVer，≤80 字符，无 build metadata，按数字串比较（不转 int） |
| `title` | `zh`/`en` 各 ≤120 码点，两者必填 |
| `author` | ≤256 |
| `license` | 8 个固定 SPDX：CC0-1.0、CC-BY-4.0、CC-BY-SA-4.0、MIT、Apache-2.0、BSD-2-Clause、BSD-3-Clause、LicenseRef-Author-Permission |
| `source` | HTTPS、无 userinfo、≤2048 |
| `sha256` / `size` | 64 位小写 hex / 1..50 MiB |
| `description` | ≤512，可省略 |
| `tags` | ≤8 条、每条 ≤32、原字符串唯一、不归一化 |
| `previewSource` | 与 kind 一一绑定；省略=无公开图 |

派生模型：`WorkshopEntry{metadata, blockedVersions, preview}`、`WorkshopPreview{path,sha256,size,width,height}`（path 被强制绑定成 `/market/workshop/<release>/<zip sha>/preview/<png sha>.png`，`workshop_models.dart:204-215`）、`WorkshopWithdrawal{kind,id,version,reason,at}`、`WorkshopCatalog{generatedAt,features,entries,withdrawn}`（合并 `entries` + `largeEntries`，`workshop_models.dart:256-269`）、`WorkshopSubmission{id(32hex),metadata,status,ownerOrigin,ownerId,username,reviewReason,withdrawalReason,preview}`、`WorkshopReceipt{kind,id,version,sha256,origin}`（落盘 `.workshop-source.json`，`workshop_receipt.dart:7`）。

---

## C. 接口

基址 `/api/workshop/v1`（`services/share-worker/src/workshop.ts:23`）。**匿名**：目录、ZIP、公开预览、`capabilities`；**作者**：Bearer + `X-Workshop-Account-Origin`；**管理员**：`X-Admin-Key`。

| 方法 | 路径 | 要点 |
|---|---|---|
| GET | `/api/workshop/v1/capabilities` | `{schema,features{uploads,companion},kinds,licenses,account{origin,clientId},maxMocVersion,preview{...},limits{archiveBytes,expandedBytes,...}}` |
| GET/HEAD | `/market/workshop.json` | 目录：`{schema,generatedAt,features,entries[],largeEntries?,withdrawn[]}`，条件 ETag，`Cache-Control: no-cache, must-revalidate` |
| GET/HEAD | `/market/companions.json` | companion 过滤投影；关闭时 503 |
| GET/HEAD | `/market/workshop/<kind>/<id>/<ver>/<sha>.zip` | 必须匹配当前条目与不可变绑定、未撤回；支持 Range/If-Range；`private, no-store` |
| GET/HEAD | `.../<sha>/preview/<png sha>.png` | 公开预览，`image/png`、无 Range/304 |
| POST | `/api/workshop/v1/submissions` | `{requestId, ...metadata}`；首次 201 draft，同 requestId 同 metadata 重试 200 |
| PUT | `/api/workshop/v1/submissions/<sid>/archive` | `application/zip` 原始字节；验证后 pending |
| GET | `/api/workshop/v1/submissions?limit&cursor&status` | 仅本人，按 createdAt 降序、同毫秒按 id 升序 |
| GET | `/api/workshop/v1/submissions/<sid>` | 仅本人 |
| POST | `/api/workshop/v1/submissions/<sid>/withdraw` | `{reason}` 1..2000 码点；已撤回幂等 |
| POST | `/api/workshop/v1/reports` | `{kind,id,version,reason}` → `201 {reportId}`；不自动下架 |
| GET/POST | `/api/workshop/v1/admin/submissions[/<sid>/{archive,review,withdraw,rework,preview,public-preview}]` | 审核台：队列、包内文件预览、ZIP、批准/驳回/撤回/修正 |
| GET/POST | `/api/workshop/v1/admin/{reports,reports/<id>/resolve,audit,releases/withdraw}` | 举报处理与审计，动作与审计同次 CAS |

鉴权细节（`services/share-worker/src/workshop-auth.ts:27-61`）：

```ts
// 节选：省略了「已有 requestId 复用 / 限流」等分支
const token = request.headers.get('Authorization')?.match(/^Bearer ([A-Za-z0-9_]{1,255})$/)?.[1];
need(token, 'account_auth_required', 401);
need(request.headers.get('X-Workshop-Account-Origin') === ACCOUNT_ORIGIN, 'account_origin', 409);
const response = await fetch(githubApi(env) + '/user', { method: 'GET', redirect: 'manual', ... });
if (response.status === 401) throw new WorkshopError('account_auth_invalid', 401);
return { accountOrigin: ACCOUNT_ORIGIN, accountId: value.id, username: value.login };
```

- **没有设备绑定**：身份 = GitHub 数字用户 id，作者绑定在 id 首次批准时建立；令牌不落 R2/KV/日志。App 用 GitHub 设备码拿令牌（`github_device_flow.dart:4-8`：`POST github.com/login/device/code` → 轮询 `login/oauth/access_token` → `GET api.github.com/user`，**scope 为空**），令牌存本机安全存储（`workshop_account_state.dart:2-4`、`workshop_preferences.dart:40`）。
- 作者请求额外要求 `X-Workshop-Account-Origin: https://github.com`，不等即 409 且**尚未向 GitHub 发请求**。
- 本人列表可分种类：`X-Workshop-Supported-Kinds: pet,companion,theme`，缺省按 `{pet,companion}` 兼容旧端（`workshop.ts:58-68`）。
- 失败统一 `{"error":"workshop_<code>"}`（`workshop.ts:519`），HTTP 与码表见 `services/share-worker/docs/workshop-api.md` 末节（400/401/404/409/413/415/422/429/503）。

---

## D. 安装链路（点「获取」→ 本机可用）

1. UI 只调用控制器：`workshop_item_sheet.dart:74-78` → `workshopInstallProvider.notifier.install(entry)`；同一时刻只允许一个安装/卸载（`workshopMutationProvider` 令牌门）。
2. 目录**重新验证**（不能用缓存装）：`_current()` 用 `requireFresh: true` 拉目录，逐项核对 kind/version/sha256/size，撤回/下架/最小版本都在此拒绝（`workshop_repository.dart:277-289`）。
3. 空间预检：`size + (256 MiB staging + companion runtime 复制量 + 4 MiB)`，不足 → `workshop_no_space`。
4. 下载：复用 `ApkDownloader`（Range 续传、取消、SHA-256），文件名 `<sha256>.zip`，目录里只保留本摘要的槽位（`_keepDownload` 只清理匹配 `^[a-f0-9]{64}\.zip(\.part)?$` 的他人残留）。
5. 长度与字节双重校验 + 下载后再次 `_current(entry)`，然后交给安装器。

`workshop_repository.dart:309-345`（压缩过，保留控制流）：

```dart
final transport = _WorkshopDownloadHttp(client.http, client.origin.resolve(meta.archivePath), meta.size);
final outcome = await downloader.download(fileName: '${meta.sha256}.zip', sha256: meta.sha256,
  urls: [DownloadUrl(client.origin.resolve(meta.archivePath), mirrorId: null, label: 'Workshop')],
  expectedSize: meta.size, cancel: cancel, onProgress: onProgress, onVerifying: onVerifying);
switch (outcome) {
  case DownloadFailed(:final failure):
    workshopInvalid(switch (failure) {
      DownloadFailure.network => 'workshop_network', DownloadFailure.unavailable => 'workshop_download_unavailable',
      DownloadFailure.checksum => 'workshop_sha_mismatch', DownloadFailure.storage => 'workshop_storage',
    });
  case DownloadDone(:final file):
    if (await file.length() != meta.size) workshopInvalid('workshop_size_mismatch');
    await _space(installSpace);
    await _current(entry);            // 交接前最后一次新鲜度检查
    return packages.install(file, WorkshopReceipt(kind: meta.kind, id: meta.id, version: meta.version,
      sha256: meta.sha256, origin: client.origin), replaceExisting: replaceExisting);
}
```

6. 落盘：`LocalWorkshopPackages.install` 按 kind 分派（pet / theme / companion）；收据在 **staging 中写好、随目录一起切换**，没有「先装包再补数据库」的双写窗口（`docs/design/workshop-app.md:47`）。companion 缺 runtime 时先装载 App 内置 runtime（`workshop_repository.dart:141-159`）。
7. 覆盖/降级围栏（`workshop_receipt.dart:47-62`）：

```dart
final old = await WorkshopReceipt.read(live);
if (old == null || old.identity != next.identity || old.origin != next.origin) {
  if (!replaceExisting) workshopInvalid('workshop_install_conflict');   // → UI 弹「覆盖本机已有的？」
  return;
}
final c = WorkshopVersion.tryParse(next.version)!.compareTo(WorkshopVersion.tryParse(old.version)!);
if (c < 0) workshopInvalid('workshop_downgrade');
if (c == 0 && next.sha256 != old.sha256) workshopInvalid('workshop_version_rewritten');
```

8. 注册/生效：写完后 `workshopPackageChangedProvider` 让现有消费者重读（宠物 `invalidate(petPackProvider)`、`petOverlayChannel.reloadPack`；主题 `userThemesProvider` + 若当前主题被删则 `selectThemePack(null)`，`workshop_dependencies.dart:142-172`），随后 `installedController.refresh()` + `catalogController.reloadLocal()`；失败只标 `refreshError: 'workshop_local_refresh'`，**不回滚已装的包**。
9. 回滚语义：下载失败/校验失败在完成安装前发生，落盘只有 `.part` 与 staging，安装器事务失败不替换 live 目录；安装器接手后发生的撤回不会取消这次在途安装（`docs/design/workshop-app.md:45`）。取消 → `workshop_cancelled`，且「已提交的安装无法被取消撤销」（`workshop_install_state.dart:131-135`）。

---

## E. 发布链路

**步骤**（`workshop_publish_page.dart:54-68` 的 `_Step`）：工坊关闭 → GitHub 登录 → 凭据说明（disclosure）→ 未完成投稿检查 → 选来源 → 填表 → 查看打包结果 + 权利勾选 → 发送 → 结果。

**表单字段**（`app/lib/state/workshop_publication.dart:5-27`，与 metadata 一一对应）与逐字校验码：

```dart
// 节选（原文 11 条字段，此处留 6 条）
Map<String, String> errors({bool includeRights = true}) => Map.unmodifiable({
  if (!workshopId(id)) 'id': 'workshop_bad_id',
  if (WorkshopVersion.tryParse(version) == null) 'version': 'workshop_bad_version',
  if (!workshopText(titleZh, 120)) 'titleZh': 'workshop_bad_title',
  if (!workshopLicenses.contains(license)) 'license': 'workshop_bad_license',
  if (!workshopSource(source)) 'source': 'workshop_bad_source',
  if (tags.length > 8 || tags.any((t) => !workshopText(t, 32))) 'tags': 'workshop_bad_tags',
  if (includeRights && !rightsConfirmed) 'rightsConfirmed': 'workshop_rights_required',
});
```

留空自动补默认：id 取英文名 slug（≤40）、version `1.0.0`、author 取 GitHub login、license 默认 `LicenseRef-Author-Permission`、source 默认 `https://github.com/<login>`（`workshop_publication.dart:56-71`）。

**预览**：来源选定后启动一次自动封面——宠物取待机首帧、主题渲染固定示例聊天、伙伴只在隔离舞台抓角色画布（`workshop_auto_cover.dart:19-74`、`workshop_theme_auto_cover.dart:13`）；也可手选图片（≤32 MiB/5000 万像素，缩成 ≤512×512 静态 PNG）。**每次改动都会丢弃已打好的包并收回权利勾选**。

**提交**（`workshop_client.dart:315-325` + `workshop_publish_state.dart:480-594`）：`POST /submissions` 建 draft → `PUT .../archive` 上传 → 服务端验证转 pending（或 `WORKSHOP_AUTO_APPROVE=1` 时同事务直接 approved）→ 客户端用返回记录覆写结果。幂等键是 `requestId`（`^[A-Za-z0-9_-]{16,128}$`），服务端 `submissionId = sha256(origin\naccountId\nrequestId)[0:32]`（`workshop.ts:220`），所以重发不会产生第二条草稿。

**审核状态机**：`draft → pending → approved / rejected`，任一状态作者可撤回；`withdrawn` 不可恢复（`docs/design/workshop-worker.md:15`）。批准时的不变式（`workshop-state.ts:173-184`）：

```ts
need(submission.status === 'pending', 'submission_state', 409);
need(!state.withdrawn.some(w => releaseId(w) === key), 'version_withdrawn', 409);
need(!owner || sameOwner(owner, submission.owner), 'owner_conflict', 409);
need(!existing || existing.sha256 === meta.sha256 && existing.size === meta.size, 'version_rewritten', 409);
```

**驳回/撤回原因**回显在「我的投稿」：`WorkshopSubmission.reviewReason` / `withdrawalReason`（≤2000 码点），详情弹层里以 `_Said` 段落展示；「已通过 ≠ 当前公开」，页面必须回目录核对（`workshop_mine_text.dart:26-27` 的注释即此约定）。

**恢复未完成发布**：本机 journal 存 `requestId + fingerprint + directoryName + metadata + files`（`workshop_publish_state.dart:521-534`），进入投稿页先 `restorePending()`；重试沿用同一 requestId，且**创建先于打开归档**（`submit()` 注释 `workshop_publish_state.dart:478-480`）。只有「确认创建从未发出」时才给「回去修改」：`canDiscardUnsentSubmission = !working && hasPending && pendingKnownUnsent`（`workshop_publish_state.dart:57`）；结果未知时页面只提供「查询同一请求」，另有一条「放下这条记录」（清理本机记录，明说不会向工坊发取消，`workshop_publish_recovery.dart:92-95`）。

---

## F. 审核与安全

**服务端三层校验**

1. **metadata 形状**：`validMeta`（`workshop-common.ts:43-56`）——kind/id/version、中英 title、license 白名单、HTTPS 无凭据、SHA、size、`rightsConfirmed === true`、tags 唯一、previewSource 与 kind 匹配。
2. **包校验**：先 ZIP 结构（`workshop-archive.ts:121-172`：EOCD 定位、单磁盘、条目上限、路径拒绝 `\`、`..`、盘符、NFC+casefold 重名、局部头一致、区间不重叠、拒绝加密/符号链接、仅 store/deflate、展开 ≤256 MiB、目录项不得夹带载荷），再按 kind 验 manifest：pet 的 `pack.id/author/license/source` 必须与 metadata 完全一致、动画引用与 atlas 边界、Float32 几何；theme 的 `pack.schema===1` + 调色板/字体/组件白名单 + 字体魔数；companion 只收 `character/` 下白名单扩展、`character.json` schema 1、`model3.json` 的 `Version===3` 与纹理/表情/动作引用、`moc3` 魔数与版本 ≤6（`workshop-pack.ts:302-406`）。PNG 走完整 CRC/chunk 顺序/zlib/ADLER/逐像素重建，拒绝 APNG。
3. **人工审核 + 自动通过**：审核台 `GET /workshop/admin`（内联 CSP + 内存密钥）；批准时**重新读取 ZIP 与登记 PNG 的实际摘要/尺寸并重跑当前验证器**（`workshop.ts:452-475`）；`WORKSHOP_AUTO_APPROVE=1` 时在成为 pending 的同一次 CAS 里直接批准，冲突则留待人工（`workshop.ts:288,495-502`）。管理员还有 `rework`：沿用原 ZIP/作者，只换 version（id 不能换，因为包内 manifest 绑定了 id），并可直接批准。

**举报**：只接受「曾获批准发布过」的版本（`state.releases` 命中，否则 404，`workshop.ts:241`），1..2000 码点理由，每小时 20 次；处理为 `handled/dismissed` 终态，**不会自动下架**，下架走 `/admin/releases/withdraw`（`workshop-state.ts:185-193` 会同时清 current 并把同 release 的已批准投稿置 withdrawn）。

**其它服务端防线**：权威状态单对象 CAS（`workshop/state-v1.json`，`If-Match` / 首写 `If-None-Match: *`，输家 409）、审计 7 个动作至少留 186 天、容量硬上限（1000 当前 / 10000 绑定 / 4000 撤回 / 20000 审计，8 MiB，预留 24 KiB/投稿、12 KiB/release、20 KiB/举报）、同一 isolate 内 >16 MiB 包单请求独占（其余 429 + Retry-After 60）、限流 create 5/h、archive/report/withdraw 各 20/h per GitHub 用户、上传关闭/伙伴关闭两个紧急开关。

**客户端防坏包**：① 严格解析，任何多余/缺失字段都 `workshop_bad_catalog`/`bad_response`，不猜（`workshop_models.dart` 全篇）；② 目录单调性——`generatedAt` 不得回退、撤回集合不得变少，否则 `workshop_catalog_rollback`（`workshop_client.dart:176-185`）；③ 目录地址与包地址同源、禁止跳转、`accept-encoding: identity`（`workshop_http.dart:53,70`）；④ SHA + size 双重校验；⑤ 收据围栏（卸载传「观察到的收据」，期间被换包则拒绝删除）；⑥ 本地导入器本身再做一次包校验并映射成 `workshop_<kind>_*` 稳定码（`workshop_repository.dart:486-522`）；⑦ 包内脚本/模型/音频一律不执行。

---

## G. UI 细节

**卡片与行**（发现/已安装同构，`workshop_browse.dart:160-184`）：

```dart
Material(
  color: DshSurfaces.of(context).card.fill,
  clipBehavior: Clip.antiAlias,
  shape: RoundedSuperellipseBorder(borderRadius: BorderRadius.vertical(
    top: first ? AppShape.radiusLg.topLeft : Radius.zero,
    bottom: last ? AppShape.radiusLg.bottomLeft : Radius.zero)),
  child: Padding(padding: EdgeInsets.only(top: first ? 4 : 0, bottom: last ? 4 : 0),
    child: WorkshopItemRow(...)),
)
```

- 列表外边距 `horizontal: 16`；同组行共用一张卡，仅首/末行有圆角，首末行上下各 4 内边距。
- 行结构：`ListPageRow(leading: 40dp 方块, title, subtitle: "作者 · 简介首行", trailing: 胶囊)`。方块是 **squircle，圆角 = size×0.25**，无图时用标题首字着色块（`workshop_widgets.dart:95-114`）。
- 胶囊按钮（`workshop_widgets.dart:184-195`）：`FilledButton.tonal`，最小 68×30，水平内边距 14，`StadiumBorder`，字号 13.5（`labelLarge`），四态 获取/更新/已安装/安装中（安装中为 12dp 环 + 文字，`strokeWidth: 1.8`）。
- 详情弹层：`showAppSheet(heightFactor: 0.82)`；`PluginHero` 头像 64、`PluginStats` 三格 = 版本/大小/许可；预览大图 `height: 176`、内边距 12、底色 `onSurface 4%`（`workshop_widgets.dart:119-153`）；底部主按钮高 48。
- 筛选条：发现页高 52（padding 16/10/16/8），我的投稿高 60（padding 16/16/16/12），均为横向滚动的 `CapsuleChoiceChip`，右间距 8。
- 进度：`LinearProgressIndicator(minHeight: 4)`，只有已知总字节才画比例，旁边是 `received / total` 等宽数字与「取消」。

**四种态**

| 态 | 画法 |
|---|---|
| 首屏加载（无缓存） | 22dp 圆环、`strokeWidth 2`、距顶 64（`workshop_browse.dart:67-75`） |
| 空态 | `EmptyView`，距顶 40；发现页文案「这里还空着 / 暂时还没人投稿，来做第一个分享作品的人吧。」，筛选无结果「没有找到 / 换个名字或作者再试试。」，未接入工坊「工坊还没有开放 / 这个版本还没有接入工坊服务。」 |
| 错误 | `EmptyView` + 一个「重试」；网络类「网络不通，稍后再试。」「请求超时，稍后再试。」「工坊服务暂时异常，稍后再试。」 |
| 陈旧但可用 | 保留旧行，顶部 `WorkshopNote`：「没能刷新，先显示 {when} 缓存的内容。」+「重试」；本机状态读不出时另一条「读不出本机已装了哪些，「已安装」状态可能不准。」 |

`WorkshopNote` 三档（quiet/warning/danger）对应 `textTertiary/warning/danger`，16dp 图标 + 8dp 间距 + `bodySmall` 行高 1.5，内边距默认 `fromLTRB(24,0,16,12)`（`workshop_widgets.dart:223-283`）。

---

## H. 时序：安装一个主题

```
用户          发现页/详情弹层        workshopInstallProvider      WorkshopRepository         Worker
 |  点「获取」 ->|                        |                            |                       |
 |              | install(entry) -------> | claim(install, theme/id)   |                       |
 |              |                        | phase=preparing ----------> | _current(): GET 目录(requireFresh, If-None-Match)
 |              |                        |                            |<---- 200 目录 ---------|
 |              |                        |                            | 核对 kind/ver/sha/size、撤回、minApp
 |              |                        |                            | 空间预检 size+256MiB+4MiB
 |              |                        |<-- onProgress -------------| GET /market/workshop/theme/<id>/<v>/<sha>.zip (Range)
 |              | phase=downloading      |                            |<---- 206/200 字节流 ----|
 |              |                        |<-- onVerifying ------------| 长度=size? SHA-256=sha?
 |              | phase=verifying        |                            | 再 _current() 复核目录
 |              |                        |                            | ThemeLibrary.install(staging→live, .workshop-source.json)
 |              |                        |                            |   └ 已存在则 workshopCheckReplacement（冲突→awaitingReplacement）
 |              |                        |<-- WorkshopInstalled ------| 
 |              |                        | workshopPackageChanged     |  invalidate(userThemesProvider) / 若当前主题被删→selectThemePack(null)
 |              |                        | installed.refresh() + catalog.reloadLocal()
 |              | phase=succeeded         |                            |                       |
 |  提示「装好了」|<-----------------------|                            |                       |
```

失败分支：下载/校验失败 → `phase=failed` + 稳定码（详情页底部红字 `WorkshopNote`）；覆盖冲突 → `awaitingReplacement` 弹「覆盖本机已有的？」；取消 → `cancelled`（已提交的安装不回滚）；本机重读失败 → 仍显示 `succeeded`，只多一条 `refreshError`。

---

## 未取到 / 未验证（不做推断）

1. `services/share-worker/wrangler.jsonc` 未取（受代理限制较多），其变量与桶在 `docs/ops/workshop-deploy.md:38-63` 有转述：`BUCKET=dshgo-share`（私有）、`WORKSHOP_UPLOAD_ENABLED`、`WORKSHOP_COMPANION_ENABLED`、`WORKSHOP_GITHUB_CLIENT_ID`、`ADMIN_KEY`(≥32)、`WORKSHOP_AUTO_APPROVE`。
2. `market/` 里与工坊相关的**只有** `market/schema/workshop.schema.json`；对 `market/README.md`、`market/scripts/check.mjs`、`market/scripts/core.mjs` 做全量 grep，**没有任何 workshop 引用**，即工坊目录不是由 market 构建脚本生成的，这份 schema 是协议合同（`$id: https://go.dshtui.com/schemas/workshop-v1.json`），权威在 Worker 运行时校验。
3. 项目自述未上真机：`docs/design/workshop-app.md:213-215`（工坊未部署、App 未连真实工坊与 GitHub），`services/share-worker/docs/workshop-api.md` 开头同样标注「未在真机上验证，也尚未部署」。
4. l10n 只取到 `workshop_zh.arb`（完整）与 `workshop_mine_zh.arb`；`workshop_installed_zh.arb`、`workshop_publish_zh.arb` 取回为空响应，本文对应文案取自 `workshop_zh.arb` 与代码注释。
5. UI goldens 与真机尺寸未验证（`docs/design/workshop-app.md:222` 明说页面没有 goldens）。
