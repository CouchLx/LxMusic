# Lxmusic 三路并行评审 · 总评与行动计划

> 来源：三位并行只读评审员（结构 / 代码质量 / 开源对标），完整报告见同目录
> - `A-structure.md` — 架构与结构体检（claude）
> - `B-quality.md` — 代码质量、正确性、安全与隐患审计（opencode）
> - `C-benchmark.md` — 开源对标、借鉴溯源、许可证与路线图（pi）
> 全部结论均基于静态只读证据（file:line），未运行构建、未联网、未改任何源码。

---

## 0. 一句话结论

**功能纵深已经很强（USB 独占 UAC1/UAC2、逐字歌词、液态玻璃、主题工坊在开源圈都算领先），但工程上是一个"用多个 GPL 开源项目的器官拼出来的、按时间堆叠的 UI 驱动单体"：单模块 9.1 万行 Kotlin、无分层、无路由、无统一状态/存储，92% 的代码不是自己写的，而根目录却没有 LICENSE、还挂着 VIP 激活码收费。**
你"越看越不顺眼、不知道往哪走"的根因不是能力，而是：**借来的东西没被内化成自己的系统 + 没立工程规矩 + 没有战略取舍。**

**成熟度：L2 / L5**（能跑、有真实用户，但架构上还没进入"有边界的中型产品"）。
四维自评：工程质量 A2 / 功能闭环 B4 / 设计体验 C4 / 工程化发布 D2。

---

## 1. 最差的 10 处（按危害排序）

| # | 问题 | 证据 | 后果 |
|---|---|---|---|
| 1 | **应用内更新零校验**：APK 经 5 个第三方镜像代理下载，下完只查 `length() > 0` 就直接安装，无 SHA-256、无签名比对，镜像列表由服务端任意下发 | `UpdateChecker.kt:230-248/284-346`、`AppUpdateDialog.kt:302-346` | 唯一能"装新代码"的入口可被投毒，一条链路拿下全量用户 |
| 2 | **激活码/VIP Token 走明文 HTTP**，且 `network_security_config` 全域名允许 cleartext | `VipConfigManager.kt:171-177/294/379`、`res/xml/network_security_config.xml:3`、`KuGouApi.kt:1870`、`NeteaseApi.kt:471` | 公共 Wi-Fi 可截激活码/token、伪造 BFF |
| 3 | **全部凭据明文 SharedPreferences + `allowBackup=true` + 空备份规则**（酷狗 token/t1/vip_token 整段 JSON、网易云 MUSIC_U、激活码、VIP token） | `MainActivity.kt:291-296/1350-1368`、`NeteaseAuth.kt`、`VipConfigManager.kt:51-57`、`AndroidManifest.xml:27` | 云备份/设备迁移/adb backup 即泄露账号与付费凭据 |
| 4 | **签名私钥 + 管理员口令 + 激活码表与源码同目录**；后端 `/vip/config` 无限流、非原子写库、明文口令 `===` 比较 | `release.jks`、`keystore.properties`、`server_vip_api.js:20-40/157-260` | 拿到目录就能签"正版包"、刷接口、清空激活库 |
| 5 | **GPL 合规：仓库公开、无 LICENSE、README 写"仅供学习交流"、还带 VIP 收费** | 50 个文件提及 NeriPlayer（32/33 带 GPLv3 头）、18 个来自 CurrentMusicX(GPL-3.0-only)、17 个来自 MeiloX(GPL-3.0)、7 个 BoomingMusic、56 个 cpp 仍是 `neri::usb`、42 个 `com.mocharealm.accompanist` 文件无版权头 | 被扒即"偷 GPL 还收费" + DMCA；libusb LGPL 被静态编译未附重链接材料 |
| 6 | **发布工程裸奔**：`isMinifyEnabled=false`、包名 `com.example.lxmusic`、`rootProject.name="MyComposeApp"`、`gradle.properties:17` 写死本机 JDK 路径、CI 无测试/lint、单测 ≈249 行 / 91,401 行（0.27%） | `app/build.gradle.kts:27/74`、`gradle.properties:17`、`.github/workflows` | 逆向 0 成本（改一个布尔即解锁 VIP）、包体大、任何改动无回归网 |
| 7 | **巨型 Composable + God Activity**：`AppScaffold` 单函数 3,357 行；`MainActivity` 4,034 行同时管导航（`selectedTab` 0..19 + 十几个布尔旗标 + 手写 BackHandler）+ 启动恢复 + 根状态；`SettingsPage` 4,376 行；`PlayerStage` 2,602 行 / 70 参数 | `MainActivity.kt:244/655/2394-3275`、`SettingsPage.kt`、`PlayerStage.kt:200-293` | 加一个页面要改 5 处；全量重组；改一次怕一次 |
| 8 | **全局 `object` 状态网 + 存储碎片化**：77–79 个顶层 object 当状态容器（`KuGouApi` 20+ `@Volatile var`、`BffApi`、`VipConfigManager`、`ActivationState`）；19 个 prefs 文件、`settings` 被 36 个文件直读（`SettingsRepository` 自己还 import Compose）；播放队列整段 Gson 塞 prefs | `KuGouApi.kt:1955-1965`（记录过串号 bug）、`PlayerViewModel.kt:735-750`、`MainActivity.kt:285-298` | "改了没反应/两处不一致/串号"是结构必然；正确性依赖初始化顺序 |
| 9 | **播放热路径裸 `runBlocking` + 静默吞异常**：`SongDataSource` 6 个阻塞点位于 ExoPlayer 加载路径 + `!!` + 全局 `lastBitRate`；152 个 catch 中 35 个未用变量、31 个空 catch | `SongDataSource.kt:76/126/152/199/253/294/302/306`；全项目 | 卡播放/ANR/并发错乱；线上故障现场只剩"播放失败" |
| 10 | **插件运行时信任边界外置**：导入的第三方 JS 可获得任意 URL HTTP + 任意 Cookie 注入的宿主桥；`LxPluginRuntime` 跨上下文共享全局、`lateinit` 未保护、`PluginStore` 并发非原子；release 日志打印 token/响应体 | `LxPluginRuntime.kt:234-309/601-640`、`VipConfigManager.kt:300/385`、`LoginTokenKeeper.kt:90` | 用户导入一个脚本 = 交出登录态；反馈日志即泄露 |

---

## 2. 借鉴 / 抄袭溯源（置信度：高=有版权头/文件名/函数名/数值级证据）

| 本仓库位置 | 疑似/确认来源 | 置信度 | 依据 |
|---|---|---|---|
| 32–50 个 Kotlin 文件版权头 | **NeriPlayer**（GPLv3） | 高 | 文件头原文 GPLv3、`neri` 命名、注释"与 NeriPlayer 100% 对齐" |
| `app/src/main/cpp/usb/**` 56 个文件 | NeriPlayer C++ USB 栈 | 高 | `namespace neri::usb`、`lib_neri.so`、`Java_moe_ouom_neriplayer_*` |
| 18 个 Kotlin 文件 | **CurrentMusicX**（GPL-3.0-only） | 高 | 注释明写；液态玻璃/展开动画参数如 `CubicBezier(.2,0,0,1)`、`playerSheetSurfaceAlpha` `p/0.14`、`PlayerSheetText` |
| 17 个 Kotlin 文件 | **MeiloX**（GPL-3.0） | 高 | 注释明写 |
| 7 个文件（音效/均衡器） | **BoomingMusic**（GPL 系） | 高 | 引用头 |
| 4 个文件 + `docs/design-refresh/*` 5 篇拆解文档 | **dsh-Go** | 中 | 引用 + 拆解文档 |
| `com/mocharealm/accompanist` 42 个文件（lyrics-core / lyrics-ui） | Mocha-Realm **Accompanist-Lyrics**（Apache-2.0） | 高（包名） | 直接拷进主源码且删了版权头 → Apache §4 归属缺失 |
| `cpp/libusb` | libusb（LGPL-2.1） | 高 | 静态编进 `.so`，无 COPYING/重链接材料 |

> 定性：这已经不是"借鉴"，是**代码级再分发**，法律性质由 GPL 决定。**10 分钟加一个 GPL-3.0 `LICENSE` 就能一次性解决 90% 合规风险**——你本来也没卖闭源授权（VIP 激活属于另一件事，见下）。

---

## 3. 该砍掉 / 该冻结（先减后加）

- **砍掉 VIP 激活码 / BFF 门禁 / 管理员验证**（`VipConfigManager.kt`、`server_vip_api.js`、`BffApi.kt`）：与 GPL 冲突；对开源无防护力（别人可自编全功能）；是 2000+ 行最不稳的来源。
- **冻结多源扩张**：酷狗/网易/QQ 只稳 1 个主源，其余标"实验"；在线源是租来的不是资产。
- **合并双轨皮肤**（`ui/theme` 与 `ui/design` 两套同名 `LxChrome`/4 套设计系统并存）为一套，保留"密度/材质档位"。
- **冻结落雪 JS 插件兼容、冻结新增材质/背景效果**（Mesh/流体/haze/backdrop/模糊/频谱），改"同时最多 2 层效果 + 一键省电"。
- **断开自研液态玻璃调参**，跟随上游 backdrop 官方配方。
- **把 `backups/`、`ui-test-shots/`、`docs/*.png` 移出工作区**。

## 4. 该守住（只守 3 个护城河）

1. **USB DAC 独占输出**（UAC1/UAC2 参数枚举与动态切换、explicit feedback、失败自动回退、热插拔恢复、真机×DAC 兼容矩阵公开）。技术门槛最高、抄的人要读 56 个 cpp + 真机矩阵。
2. **逐字音节级歌词引擎**（krc/yrc/qrc/lrc/TTML/enhanced-LRC、翻译偏移、跨源文本校验防串版本）→ 抽成可独立发布的 Kotlin 库，让别人来依赖你。
3. **主题工坊**（主题包 JSON schema 冻结 v1 + 校验器 + 导入导出 + 8–12 个精品主题；不做在线商店）。

三条取舍原则：① 能不能一个人维护 5 年？② 加一个功能必须删一个实现路径；③ 能用开源库/标准解决的绝不自己造。

---

## 5. 三阶段路线图

### 阶段一｜0–2 周：止血立规矩（合法 + 可回归 + 停止恶化）
1. 加 `LICENSE`（GPL-3.0）+ `THIRD-PARTY.md`（逐项列 NeriPlayer/CurrentMusicX/MeiloX/BoomingMusic/Accompanist-Lyrics/miuix-squircle/libusb 等，含仓库地址、许可证、修改说明）；README 删掉"仅供学习交流"这类额外限制，保留内容版权免责。
2. 冻结新功能 2 周（公告）。
3. 砍掉/私有化 VIP 激活码 + BFF 门禁。
4. CI 门禁：`lint + testDebugUnitTest + assembleDebug` 必跑；release 流程输出 APK SHA-256。
5. 修 5 个已知 P0 体验 bug 并建 issue 跟踪。
6. 命名去来源化：`neri::usb → lx::usb`、`lib_neri.so → liblxusb.so`、`Java_moe_ouom_neriplayer_*` 重写（**版权头保留**，THIRD-PARTY.md 注明改写自 NeriPlayer）。
7. 开 R8（`isMinifyEnabled=true`）+ 补 keep 规则试跑 release；改正式 `applicationId`。
8. 把 `backups/`、`ui-test-shots/`、大截图移出工作区/忽略。

### 阶段二｜1–2 月：架构与体验补课（把借来的内化成自己的系统）
1. **单源设置**：40+ 处 `getSharedPreferences` 收敛到 `SettingsRepository`/DataStore（≤3 处），凭据拆 `CredentialStore`（EncryptedSharedPreferences/Keystore）。
2. **拆 5 个巨文件**到 ≤800 行：`MainActivity`→ AppShell/RootScaffold/NavHost + 每页 ViewModel；`SettingsPage` 按分组拆；`KuGouApi` 拆 client/dto/api + 显式会话参数（去全局可变 token）；`PlayerStage` 拆 Artwork/Lyrics/Controls；`usb_exclusive_bridge.cpp`（6,747 行）拆。
3. **导航与状态**：引入 Navigation/NavHost 或至少路由表，替代 `selectedTab: Int 0..19` + 布尔旗标；状态改不可变 `StateFlow` 快照。
4. **设计系统收口到 1 套**（`ui/design` 唯一 token 源），按页分批迁 341 处硬编码圆角/颜色。
5. **修 P0 安全**：`cleartextTrafficPermitted=false`（仅 debug 白名单）；激活/BFF 强制 HTTPS；`allowBackup=false` + 备份规则显式排除凭据；更新清单带 SHA-256/签名 + 镜像白名单 + 安装前签名比对；密钥移出项目树；release 关日志脱敏。
6. **播放热路径去 `runBlocking`**（改 `ResolvingDataSource` 或预解析），统一 `Result`/`AppError` + `AppLog`，清空 catch（加 lint `EmptyCatchBlock`）。
7. **测试底座**：歌词解析/对齐、跨源校验、USB 状态机、队列 4 个纯函数域补到 ≥60% 覆盖；队列/播放位置/模式落 Room/DataStore 冷启可恢复；Baseline Profile + 冷启动预算。
8. i18n 起步（`strings.xml` + `values-en`，禁新代码硬编码中文）。

### 阶段三｜3–6 月：旗舰化（护城河做到别人抄不动）
1. USB 独占做到行业最全 + 公开兼容性矩阵与回归测试。
2. 逐字歌词引擎抽为独立可发布库（KDoc/版本/示例/开放格式）。
3. 主题工坊 schema v1 冻结 + 校验器 + 导入导出 + 精品主题包。
4. 平台集成：Glance Widget、MediaLibraryService（Auto/车机）、快捷设置磁贴、系统均衡器入口。
5. 本地曲库专业化：文件夹视图、标签编辑（ID3/Vorbis）、M3U 导入导出、排除目录、重复合并。
6. 稳定性与可观测：可关的崩溃上报 + 崩溃率目标 ≥99.5% + 发版灰度/pre-release。
7. 性能与体量：R8 全开 + ABI split + 资源压缩 + 冷启动 P50 < 1.2s。
8. 英文版 + 隐私政策 + 权限最小化 + F-Droid/GitHub Release 双通道。

---

## 6. 一句话给作者

> **先花两周把"借来的"合法化 + 减法，再用两个月把边界和闭环补齐，最后半年只做 USB 独占 / 逐字歌词 / 主题工坊这三件别人抄不动的事。**
> 别再引入第 7 个开源项目来抄——旗舰感 70% 来自一致性、稳定性和没有短板，而不是像素级复刻和功能清单长度。

---

## 附：三份完整报告索引
- `docs/deep-review/A-structure.md`（375 行）：结构图、Top20 巨型文件与职责数、God Object 清单、存储碎片化、P0/P1/P2 结构问题（带 file:line）、目标模块划分（:core:designsystem / :core:data / :feature:* 等）与三步渐进迁移。
- `docs/deep-review/B-quality.md`（341 行）：量化扫描表、危险模式计数、P0×4 / P1×15 / P2×14 清单、最差设计模式 Top5、必改 10 处、验收基线。
- `docs/deep-review/C-benchmark.md`（348 行）：来源溯源总账与主表、许可证合规风险与处理成本表、5 个标杆播放器横向对比、四维旗舰验收清单、三阶段路线图、该砍/该守取舍与误区对照。
