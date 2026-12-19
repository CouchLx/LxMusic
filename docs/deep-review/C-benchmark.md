# C · 开源对标 / 借鉴溯源 / 未来路线图（只读评审）

> 评审范围：`D:/Porject/Android/Lxmusic`（工作区快照：`HEAD = 8012106`，58 次提交，2026-08-16 → 2026-12-12，`versionName 3.7.65 / versionCode 12`）
> 评审方式：**只读**。仅使用本地文件与只读检索（`find / grep / wc / sed`），未修改任何源码、未执行 Gradle、**未联网**。
> 说明：本报告不做逐行挑刺（那是 B 评审员的职责），只回答三件事：**这些设计到底从哪里来、离标杆差多少、接下来往哪里走**。所有"外部项目能力"判断基于我已有的开源生态知识，凡不能离线核实的（例如某项目的确切许可证）都显式标注「需核实」。

---

## ① 一句话总评

**这是一个"用 GPL 开源项目的器官拼出来的、外观已接近旗舰但工程与合规都还没落地"的个人作品**：UI 与音频体验层面（USB 独占 UAC1/UAC2 + 逐字卡拉OK + 液态玻璃 + 主题工坊）已经超过绝大多数开源播放器，但 50 个文件带 NeriPlayer 的 GPLv3 版权头、18 个文件移植自 CurrentMusicX（GPL-3.0-only）、17 个文件移植自 MeiloX（GPL-3.0）、56 个 native 文件是 NeriPlayer 的 `neri::usb` 命名空间，而**根目录没有 LICENSE、README 写"仅供学习交流"、还挂着 VIP 激活码收费**——合规上是"已违法但没人管"的状态，且作者"越看越不顺眼"的根源不是能力不够，而是**借来的东西没有内化成自己的系统**（4 套设计系统、2 套皮肤、1 份 4034 行的 MainActivity）。

战略结论一句话：**先花两周把"借来的"合法化 + 内化，再用两个月补齐产品闭环，最后半年只做 2–3 个别人抄不走的护城河（USB 独占 / 逐字歌词引擎 / 主题工坊），其余全部冻结。**

---

## ② 借鉴 / 来源溯源表

### 2.1 先看总账（这些数字决定了后面所有建议）

| 指标 | 实测值 | 命令依据 |
|---|---|---|
| 主工程 Kotlin/Java 文件 / 行数 | **248 个 `.kt` / 91,401 行**（不含 `backups/`） | `find app/src/main -name "*.kt"` + `wc -l` |
| C/C++ 文件 | 104 个（其中 libusb 官方源码 + 自研/移植 `usb/` + `crash/`） | `find app/src/main/cpp` |
| 提到 **NeriPlayer** 的源文件 | **50 个**（33 个带完整 GPLv3 版权头） | `grep -rl "NeriPlayer"` |
| 提到 **CurrentMusicX** 的源文件 | **18 个**（注释明写 `GPL-3.0-only`） | `grep -rl "CurrentMusicX"` |
| 提到 **MeiloX** 的源文件 | **17 个**（注释明写 `GPL-3.0`） | `grep -rl "MeiloX"` |
| 提到 **BoomingMusic** 的源文件 | 7 个 | `grep -rl "BoomingMusic"` |
| 提到 **dsh-Go** 的源文件 | 4 个 + `docs/design-refresh/*` 全 5 篇拆解文档 | `grep -rl "dsh-Go"` |
| C++ 里 `namespace neri::usb` 的文件 | **56 个** | `grep -rl "namespace neri"` |
| 直接内嵌 `com.mocharealm.accompanist` 歌词库 | **42 个 `.kt`**（`lyrics-core` + `lyrics-ui`） | `find app/src/main/java/com/mocharealm` |
| 根目录 `LICENSE` | **不存在**（只有 `np-submodule/*/LICENSE` 是 Apache-2.0） | `find . -iname "LICENSE*"` |
| 仓库可见性 | **公开**（`git remote = https://github.com/CouchLx/LxMusic.git`，`UpdateChecker` 里 `GITHUB_OWNER = "CouchLx"`） | `git remote -v` |

> 结论：**Lxmusic 的"骨架"来自 NeriPlayer，"脸面"来自 CurrentMusicX + MeiloX + dsh-Go，"音效与均衡器"来自 BoomingMusic，"歌词解析内核"来自 Mocha-Realm/Accompanist-Lyrics，"USB 底层"直接是 NeriPlayer 的 C++ 栈。**这已经不是"借鉴"，是**代码级再分发**，法律性质由 GPL 决定。

### 2.2 主溯源表（置信度：高＝有版权头/文件名/函数名/数值级证据；中＝结构性+参数吻合；低＝风格相似无法证实）

| # | 本仓库位置 | 疑似来源项目 | 置信度 | 依据（本地证据） |
|---|---|---|---|---|
| 1 | `ui/lyrics/{LyricModels,LyricParser,LyricPlaybackPosition,LyricSeekHaptics,LyricSeekPreview,SyncedLyricsView}.kt` | **cwuom/NeriPlayer**（GPL-3.0） | **高** | 文件头原文 `NeriPlayer ... Copyright (C) 2025-2025 NeriPlayer developers` / `it under the terms of the GNU General Public License`；注明原路径 `moe.ouom.neriplayer.ui.component.lyrics/SyncedLyricsView` |
| 2 | `ui/lyrics/NeriAdvancedLyricsView.kt` | **NeriPlayer** `AdvancedLyricsView` | **高** | 注释 `移植自 NeriPlayer AdvancedLyricsView，GPLv3` |
| 3 | `ui/view/BgEffectPainter.java`、`ui/view/HyperBackground.kt` | NeriPlayer（其自身又注明 `Reference: https://github.com/ReChronoRain/HyperCeiler`） | **高** | 同款 GPLv3 头 + HyperCeiler 引用注释（三层来源：HyperCeiler → NeriPlayer → Lxmusic） |
| 4 | `ui/components/WaveformSlider.kt` | **NeriPlayer** | **高** | 头部注释 + `https://github.com/cwuom/NeriPlayer`，原文 `moe.ouom.neriplayer.ui.component.playback/WaveformSlider (adapted for LxMusic)` |
| 5 | `usb/**`（24 个 kt）+ `cpp/usb/**`（56 个 cpp） | **NeriPlayer 的 USB 独占栈** | **高** | 全部 kt 带 NeriPlayer GPL 头；cpp 里 `namespace neri::usb::{uac1,uac2,feedback,pcm,iso}`、`NeriUsbExclusive`/`NeriNativeCrash` 日志 TAG；`CMakeLists.txt` 里 `NERI_USB_DIR/NERI_USB_FEEDBACK_DIR` 等变量名未改 |
| 6 | `cpp/crash/native_crash_handler.cpp` | **NeriPlayer** `util/crash/NativeCrashHandler` | **高** | JNI 符号仍是 `Java_moe_ouom_neriplayer_util_crash_NativeCrashHandler_nativeInstall`（包名硬编码残留）；日志打印 `output=lib_neri.so` |
| 7 | `ui/shelf/{RecordShelfGeometry,RecordShelfLighting,RecordShelfPickButton,RecordShelfView,RecordShelfPreview}.kt`、`ui/shelf/PlaylistRecordShelf.kt` | **CurrentMusicX**（注释自称 GPL-3.0-only） | **高** | 注释：`移植自 CurrentMusicX 的 RecordShelfGeometry.kt（GPL-3.0-only），数值逐项保留`、`着色器逐字保留`、`绘制与动画数值逐项保留` |
| 8 | `ui/roaming/{PlayerSidePage,PlayerSideContent,RoamingCoverPuzzle}.kt` | **CurrentMusicX** | **高** | `逐行移植自 CurrentMusicX PlayerSidePage.kt（GPL-3.0-only）` |
| 9 | `data/roaming/PersonalRoamingController.kt` | **CurrentMusicX** | **高** | `私人漫游引擎（移植自 CurrentMusicX 的 PersonalRoamingController）` |
| 10 | `ui/player/PlayerPagerArtwork.kt`、`ui/components/daily/DailyRecommendHero.kt`、`ui/pages/PlayerStage.kt`、`MainActivity.kt`（3344–3800 行区间） | **CurrentMusicX** 的容器形变/共享元素/`PlayerSheetTransition`/`PlayerSheetDragController`/`playerSheetContentAlpha` | **高** | 注释大量保留上游标识符与数值：`CubicBezierEasing(.2f,0f,0f,1f)` 展开 420ms、收起 360ms `(.3,0,.2,1)`、`playerSheetSurfaceAlpha` 线性 `p/0.14`、`playerSheetElementArc`、`dock` 行为；`MainActivity.kt:735` 另写"沿用 NeriPlayer 的共享封面飞行 + 容器形变"（两份参考叠加） |
| 11 | `ui/effect/FluidMeshBackground.kt`、`ui/effect/mesh/MeshGradientRenderer.kt`、`ui/effect/FluidAmbientBackground.kt` | **NEORUAA/MeiloX**（GPL-3.0） | **高** | `移植自 https://github.com/NEORUAA/MeiloX，GPL-3.0`、`Copyright (C) NEORUAA`、`着色器/精度/细分对齐 MeiloX`；`ui/lyrics/MeiloxLiquidLyricsView.kt` 直接以 MeiloX 命名 |
| 12 | `data/qq/QRCUtils.kt`、`ui/lyrics/QRCParser.kt`、`data/qq/QQMusicApi.kt`、`ui/lyrics/TranslationHelper.kt` | **MeiloX** | **高** | `移植自开源项目 MeiloX (GPLv3)`、`参考 MeiloX`、`移植自 MeiloX` |
| 13 | `audio/eq/{EqEngine,EqModel,EqualizerController}.kt`、`ui/pages/{EqualizerPage,SoundSettingsPage}.kt`、`ui/components/AudioSettingsComponents.kt` | **BoomingMusic** | **高** | `移植自 BoomingMusic 的 EQEngine / EqBand / EqualizerManager / EqualizerScreen / SoundSettingsSheet 下半区 / EqualizerWaveform`，预设与压缩器参数"与 BoomingMusic 一致，仅名称中文化" |
| 14 | `ui/design/{LxDesignSystem,LxPalette,ThemePackJson}.kt`、`ui/settings/{ThemePackStudio,ThemePackSection}.kt`、`ui/theme/*`、`docs/design-refresh/**`（5 篇拆解 + 2 份 `snippets/Lx*.kt`） | **ccch1mneyyy/dsh-Go**（Flutter，GitHub） | **高（设计/结构级，非逐行代码）** | `docs/design-refresh/README.md` 自述"拆了 dsh-Go 的前端与设计系统"；`reference/dsh-go-design-system.md` 是从 `raw.githubusercontent.com/.../dsh-Go/main/...` 抓下来的逐项取证（字号阶梯、玻璃配方、OKLCH、动效常量）；`snippets/` 两份文件自述"直接拷进项目"；代码注释多处 `对齐 dsh-Go` |
| 15 | `ui/theme/ContinuousRoundedCornerShape.kt` | **compose-miuix-ui / miuix-squircle**（Apache-2.0） | **高** | 文件头 `adapted from miuix-squircle (Apache-2.0, compose-miuix-ui contributors)` |
| 16 | `ui/settings` + `ui/design` 的双皮肤/主题包/工坊 schema | dsh-Go 的主题包 + 工坊（元数据上限、安装时序、审核状态机、Worker 校验） | 中 | `docs/design-refresh/04/05` 与 `reference/dsh-go-workshop.md` 的拆解点与代码里的 `ThemePackJson`/`ThemePackStudio` 分组一一对应 |
| 17 | `app/src/main/java/com/mocharealm/accompanist/**`（42 文件） | **Mocha-Realm/Accompanist-Lyrics**（Apache-2.0，上游 `6xingyv/Accompanist-Lyrics`；本仓库为 **NeriPlayer 维护的 fork**，见 `np-submodule/*/README.md`） | **高** | 包名、目录结构、`README.md` 徽章与说明原样在内；`np-submodule/` 有独立 `.git` 与 `LICENSE`（Apache-2.0） |
| 18 | `cpp/libusb/**`（core/descriptor/io/hotplug/os 等 20+ 文件） | **libusb-1.0**（LGPL-2.1） | **高** | 源码内 `libusb` 头与文档注释原样；但**仓库内找不到 libusb 的 COPYING**（只剩源码） |
| 19 | `ui/pages/PlayerStage.kt:456,597` 横屏双栏 | **folia**（某开源播放器"宽屏双栏/宽屏沉浸歌词"） | 中 | 注释 `参考 folia 宽屏双栏`、`参考 folia 宽屏沉浸歌词`；无版权头、无文件级移植痕迹 |
| 20 | `ui/theme/Theme.kt:39,111`、`ui/components/ThemeModeToggleButton.kt`、`ui/components/ThemeRevealOverlay.kt`、`ui/components/Haptics.kt`、`util/{AudioReactive,PlaybackEffects,PreferredRefreshRate,UsbAudioManager}.kt`、`data/SettingsRepository.kt`（大量"对齐 Neri/MeiloX"默认值） | **NeriPlayer / MeiloX** | **高** | 逐条注释 `对齐 Neri 的 ThemeDefaults.PALETTE_STYLES`、`对齐 Neri 的 animateColorScheme`、`100% 对齐 NeriPlayer 的 ThemeModeActionButton 动画设计`、`对齐 NeriPlayer 的 ThemeRevealOverlay 算法`、`默认值全部对齐 MeiloX 原版` |
| 21 | `MainActivity.kt`、`PlayerService.kt`、`UsbDeviceAttachHandling.kt`、`data/StorageUsageAnalyzer.kt`、`ui/pages/SettingsUsbContent.kt`、`ui/pages/SettingsWidgets.kt` | **NeriPlayer** | **中–高** | `对齐 NeriPlayer 的 UsbDeviceAttachHandling / bottomBarLayoutInsets / DpiSettingDialog / 插入即授权 3s 冷却 / 采样确认防误判`；`参考 NeriPlayer 的 StorageUsageAnalyzer`；MainActivity/PlayerService 本身带 NeriPlayer GPL 头 |
| 22 | `KuGouApi.kt`（2869 行）、`NeteaseApi.kt`、`NeteaseAuth.kt`、`SongDataSource.kt`、`BffApi.kt` | 协议层知识来自 **MakcRe/KuGouMusicApi**（README 明写推荐部署）+ 网易云 API 社区实现（`/api/song/lyric/v1` 版本参数"对照官方客户端/参考实现"） | 中 | README「自建后端」段落 + `NeteaseApi.kt:340` 注释；本地无第三方版权头，属"协议对接"而非代码搬运 |
| 23 | `data/plugin/*`、`docs/music-source-plugin-design.md` | **落雪音乐（LX Music）** 的 JS 自定义源格式 | 中 | 文档标题「音乐源插件（兼容落雪音乐 JS 自定义源）」；`QuickJsPump` 把 `globalThis` 最小兼容集做出来。**注意：本项目名 `Lxmusic` 与"落雪音乐 LX Music"撞名，在中文社区极易被误认/被当作仿品** |
| 24 | 依赖线与视觉配方：`io.github.kyant0:backdrop 2.0.1`、`io.github.kyant0:shapes`、`com.materialkolor`、`dev.chrisbanes.haze 1.7.2`、`io.github.om252345:composemeshgradient` | **kyant0/AndroidLiquidGlass（backdrop）**、chrisbanes/haze、material-kolor（这些是"被使用"的开源库，不是抄袭） | 高（依赖事实） | `gradle/libs.versions.toml`；`docs/liquid-glass-review-2026-11-27.md` 已把上游 2.0.1 的约束逐条抄录。**注意：作者把"液态玻璃"理解为可调参数，实际官方文档有硬约束（`lens` 高度 ≤ 最小圆角等）** |
| 25 | `ui/components/bottombar/DampedDragAnimation.kt`、`ui/animation/SharedCoverFlight.kt`、`ui/view/*` 等 | 可能来自 NeriPlayer / 上游 Material 动效示例（`DampedDragAnimation` 是 Android 官方 Compose 示例里的同名类） | 低–中 | 类名与 AOSP `DampedDragAnimation` 示例一致；无版权头、无移植注释，无法离线坐实 |

**次级观察（同样重要）**

- **未改的命名残留本身就是"来源指纹"**：`neri::usb`、`lib_neri.so`、`NeriNativeCrash`、`NERI_USB_*`、`Java_moe_ouom_neriplayer_*`。这类残留说明"整包拷贝后改包名"的做法，法律上属于**未署名的再分发**，且给未来的自己留下巨大的阅读噪声。
- **代码里保留的是上游的"数值/曲线/着色器"，而不是上游的"抽象"**：诸如"着色器逐字保留""数值逐项保留""100% 对齐"的注释，反映的是**逐像素复刻**的工作方式；这也是"越看越不顺眼"的心理来源——你自己也说不出这些数字为什么是 420ms / `.2,0,0,1`。
- **"5 套来源 × 5 套参数"叠加**：`ui/theme`（Neri 的原生主题）+ `ui/design`（dsh-Go 的 Lx 设计系统）+ 现代化三原色（`docs/theme-three-color.md`）+ 液态玻璃（kyant backdrop）+ haze 模糊 = 五套材质语言共存，`docs/ui-audit-2026-12-06.md` 已自证"设计系统有 4 套，实际只有 1 套在用"。

### 2.3 许可证与合规风险（务实版，非法律意见）

**事实认定**

1. NeriPlayer 文件头写明 **GPLv3（或更高版本）**；CurrentMusicX 注释写明 **GPL-3.0-only**；MeiloX 写明 **GPL-3.0**；BoomingMusic 亦为 GPL 系（需核实具体版本）。
2. GPL 是**传染性（copyleft）**许可：把这些代码编进同一个 APK 并对外分发（GitHub Releases + 自建更新通道），整个 `app` 模块的衍生作品**必须以 GPL 兼容许可对外提供完整对应源码**，且**不得附加额外限制**。
3. 现实状态：
   - 根目录**没有 LICENSE**，README 写「本项目代码仅供学习交流使用」→ 这是**额外的使用限制**，与 GPL 直接冲突；
   - 仓库里存在 **VIP 激活码/激活门禁**（`VipConfigManager.kt`、`server_vip_api.js`、`BffApi.kt`）→ 是否构成"收费分发"取决于是否对价交换，但**即便免费，GPL 也要求源码可用且不附加限制**；
   - `com.mocharealm.accompanist`（Apache-2.0）被拷进 `app/src/main/java` 而非以依赖引入，**Apache-2.0 要求保留版权与 NOTICE**，目前 `app` 内这些文件**没有版权头**（`AutoParser.kt` 首行直接是 `package`），属于 Apache 2.0 §4 的归属缺失；
   - `libusb`（LGPL-2.1）被**静态编译进 `.so`**，仓库内**没有 COPYING**，LGPL 2.1 §6 要求允许用户用修改过的库重新链接（需提供目标文件或可重链接形式）。这是被投诉概率最低但最"硬"的一条；
   - `backups/` 目录里有历史快照（含第三方 GPL 代码与服务器配置），虽在 `.gitignore`（`git ls-files backups` = 0），**但本地目录仍存在**，一旦打包/zipalg 就会外泄；
   - 仓库中**无 `LICENSE`/`NOTICE`/`THIRD-PARTY.md`**，`keystore.properties` 与 `release.jks` 在本地存在但已被 ignore（`git ls-files` 未包含，✅ 做对了）。
4. **风险等级排序（真实世界概率）**：
   - 🔴 **高（几乎必然被指出）**：公开仓库 + 明显 GPL 头 → 社区一旦发现就是"偷代码还收费"的舆论事件；上游作者（NeriPlayer/CurrentMusicX/MeiloX）有权发 DMCA。
   - 🟠 **中**：Apache-2.0 的 accompanist 歌词库未保留版权头 → 合规瑕疵，易补。
   - 🟡 **低但硬**：libusb LGPL 静态链接未提供重链接材料。
   - ⚪ **产品风险（不是法律）**：VIP 激活码 + 共享 VIP token（README 明写 `VIP_TOKEN=你的酷狗VIP账号token`）违反平台 ToS，且"激活码"模式在一个 GPL 项目里天然站不住脚（别人可以直接编译全功能版）。

**务实处理建议（按成本从低到高，2 周内可全部完成）**

| 优先级 | 动作 | 成本 | 说明 |
|---|---|---|---|
| P0 | 根目录加 `LICENSE`（**GPL-3.0**，与最强传染源 NeriPlayer 对齐） | 10 分钟 | 一旦加了 GPL-3.0，所有 GPL 来源就都合法了（GPLv3 代码可以并入 GPLv3 作品）；这是**唯一不需要重写代码就能解决 90% 风险的方案** |
| P0 | 加 `THIRD-PARTY.md` / `NOTICE.md`：逐项列出 NeriPlayer、CurrentMusicX、MeiloX、BoomingMusic、Accompanist-Lyrics(Apache-2.0)、miuix-squircle(Apache-2.0)、libusb(LGPL-2.1)、backdrop/haze/material-kolor 等，含仓库地址、许可证、被修改说明（GPLv3 §5a 要求标注修改） | 1–2 小时 | 把"注释里的感谢"升级成法律文件 |
| P0 | README 的「License / 免责声明」改写：删掉"仅供学习交流"这类限制性措辞；保留"音乐内容版权归平台、不提供内容"的免责声明（这条可以留，因为它不限制**代码**许可） | 30 分钟 | GPL 允许免责，不允许限制代码使用权 |
| P1 | 恢复被拷进 `app/src/main/java/com/mocharealm/**` 的 Apache-2.0 版权头/来源说明，或**改回 Maven 依赖** `com.mocharealm.accompanist:lyrics-core/lyrics-ui`（推荐） | 1 小时 | 同时解决"42 个文件被拷进来后与上游脱节"的维护问题 |
| P1 | libusb：附上 `COPYING`；若要彻底合规，把 libusb 以**动态库（`libusb-1.0.so`）**形式打包，或公开 `.o`/构建脚本 | 2–4 小时 | 或至少在 `THIRD-PARTY.md` 里写明静态链接与重链接方式（提供 gradle 任务） |
| P1 | **删除 VIP 激活码机制**（或至少从公开仓库剥离到私有分支） | 半天 | 见 §⑥ 的战略建议：它与 GPL 精神冲突、与个人项目定位冲突、也不是护城河 |
| P2 | 代码里 50+ 处 `neri`/`moe.ouom.neriplayer` 残留命名，**保留版权头，但把技术标识符改成自己的**（`neri::usb` → `lx::usb`，`lib_neri.so` → `liblxusb.so`），并在 `THIRD-PARTY.md` 注明"改写自 NeriPlayer" | 1 天（机械替换 + 回归测试） | 版权头**不能删**（GPL 要求保留），但**命名可以改**，这能消除"一眼看出抄"的心理负担 |
| P2 | `backups/` 目录加进 `.gitignore`（已有）并考虑移出工作区；确认 `.github/workflows/release.yml` 不会打包它 | 10 分钟 | 防泄漏 |

> ⚠️ 一句话提醒：**开源合规里最贵的不是"抄了 GPL"，而是"抄了 GPL 却假装没抄"。**老老实实加 GPL-3.0 + THIRD-PARTY.md，这套代码立刻从"灰色"变"合法"，而且对个人项目没有任何实质损失（你本来也没在卖闭源授权）。

---

## ③ 标杆横向对比表

**对标对象（5 个）**

| 代号 | 项目 | 类型 | 定位 | 许可证（需核实，按已知） |
|---|---|---|---|---|
| **Neri** | cwuom/NeriPlayer | 开源 Android | **本项目最大的"器官捐献者"**：USB 独占 + 高级歌词 + 主题机制 | GPL-3.0（本地文件头自证） |
| **CMX** | CurrentMusicX | 开源 Android | 唱片架/容器形变/私人漫游/侧页，动效与视觉天花板 | GPL-3.0-only（本地注释自证） |
| **MeiloX** | NEORUAA/MeiloX | 开源 Android | Mesh 网格渐变/流体背景/QQ 逐字歌词解析 | GPL-3.0（本地文件头自证） |
| **Retro** | RetroMusicPlayer | 开源 Android（体量最大、最"产品化"） | 本地播放器的事实标杆：稳定、i18n、Widget、车机 | GPL-3.0（需核实） |
| **Poweramp** | Poweramp / Symfonium（商业） | 闭源商业旗舰 | 音频引擎/输出/格式/标签管理的工业标杆，付费 $5–10 | 商业 |
| **Lxmusic** | 本仓库 | 个人开源（待定许可证） | USB 独占 + 逐字歌词 + 主题工坊 + 液态玻璃 | **无 LICENSE** |

**能力矩阵**（✓＝做到；△＝部分/不稳；✗＝缺失；★＝明显超出同档）

| 能力 | Lxmusic 现状 | Neri | CMX | MeiloX | Retro | Poweramp/Symfonium |
|---|---|---|---|---|---|---|
| **本地播放**（MediaStore 扫描、排序、筛选） | △ `util/MusicScanner.kt` 有扫描，但无标签编辑、无文件夹视图/多级筛选 | △ | ✗（在线为主） | ✗ | ★ 完整（文件夹、标签编辑、排除目录） | ★ |
| **在线播放（平台源）** | △ **酷狗为主 + 网易云部分 + QQ 歌词；依赖自建 BFF/激活门禁，源不稳定** | ★ 多平台统一抽象 | ★ | ★ | ✗ | ✗（合法源） |
| **音频解码格式** | △ 靠 ExoPlayer 默认（FLAC/MP3/AAC/OPUS 可，DSD/APE/WavPack/ALAC 不确定） | △ | △ | △ | △ | ★ 全格式 + 32bit float 输出 |
| **USB DAC 独占 / UAC1/UAC2** | ★★ **nas 级：UAC1/UAC2、显式反馈（explicit feedback）、iso 调度、PCM 管线、采样率/位深、系统音量锚点** —— 全开源圈只有 Neri 同款 | ★（来源） | ✗ | ✗ | ✗ | ★（商业实现） |
| **音效 / EQ / 重采样 / 增益** | △ `audio/eq/*`（5/10/15 段 + MBC 压缩器，来自 BoomingMusic）；无重采样、无 ReplayGain、无 DSD、无 A-B 重复 | △ | ✗ | △ 频谱律动 | △ | ★★ |
| **逐字（卡拉OK）歌词** | ★★ **krc/yrc/qrc/lrc/TTML/enhanced-LRC + 音节对齐 + 翻译合并 + 本地/在线融合**（42 文件 accompanist + MeiloX/Neri 移植） | ★（来源） | △ | ★ | ✗ | ★（商业） |
| **歌词体验**（滚动曲线、模糊、呼吸点、拖拽 seek、触感） | ★ 有（`NeriAdvancedLyricsView`、`MeiloxLiquidLyricsView`、`LyricSeekPreview/Haptics`） | ★ | △ | ★ | ✗ | ★ |
| **缓存 / 离线下载** | △ 有在线缓存清理（`OnlineCacheCleaner`）、无"显式下载到本地曲库 + 离线可用队列" | △ | △ | △ | n/a | ★ |
| **歌单 / 曲库管理** | △ 在线歌单 CRUD、本地收藏；**无 M3U 导入导出、无智能歌单**；`CollectionBackup` 有（加分） | △ | ★ | △ | ★ | ★ |
| **元数据刮削 / 标签编辑** | ✗ 无（只读 MediaStore + API 元数据）；无专辑艺术家/多碟/年份规范化 | △ | ✗ | ✗ | ★ | ★ |
| **播放队列** | △ `PlayerViewModel` 有队列/待播；**无队列持久化恢复（只有 15s 位置保存）**、无拖拽重排？`reorderable` 依赖在，测试无 | △ | ★ | △ | ★ | ★ |
| **断点续播 / 上次播放恢复** | △ 位置 15s 存一次；未见"启动恢复上次队列+位置"的测试 | ✓ | ✗ | △ | ✓ | ✓ |
| **车机 / Android Auto / MediaBrowser** | ✗ 无 `MediaBrowserService`/`MediaLibraryService`（`grep` 0 命中） | ✓ | ✗ | ✗ | ✓ | ✓ |
| **Widget（桌面小组件）** | ✗ 无 Glance/AppWidget | ✗ | ✗ | ✗ | ★ 4×2/4×1 多尺寸 | ★ |
| **耳机/蓝牙/焦点** | ★ `PlayerService` 里焦点租约、蓝牙断开采样确认、跨 ROM 自动暂停兜底、淡入淡出/交叉淡化（均来自 Neri） | ★ | △ | ✗ | ✓ | ✓ |
| **通知栏媒体控制** | ✓ Media3 `MediaSessionService`；近期在修"切歌整块消失" | ✓ | ✓ | ✓ | ✓ | ✓ |
| **平板 / 折叠 / 横屏** | △ 横屏双栏（参考 folia），**无窗格/后置屏/折叠姿态/大屏适配测试** | △ | △ | ✗ | ✓ | ★ |
| **无障碍（TalkBack / 对比度 / 触控目标）** | △ 323 处 `contentDescription`（好基数），但**无 Compose UI 测试校验、无动态字体缩放回归、对比度靠 `onPrimary` 自动选色** | △ | △ | △ | ✓ | ★ |
| **国际化（i18n）** | ✗ **全硬编码中文，无 `values-en`**（`docs/ui-audit` 已自证"i18n 完全缺失"） | △ | ✗ | ✗ | ★ 40+ 语言 | ★ |
| **冷启动 / 性能** | ✗ 未知且不可测：`isMinifyEnabled = false`、无 Baseline Profile、无宏基准；MainActivity 4034 行 + 5 套背景渲染同时存在（Mesh + backdrop + haze + 封面模糊 + 频谱） | △ | △ | ★（Shader 性能） | ✓ | ★ |
| **崩溃率 / 可观测性** | △ 有 native crash handler（Neri 移植）+ 日志，但**无崩溃上报/匿名统计**，native handler 包名还是 `moe.ouom.neriplayer` | ✓ | ✓ | ✓ | ✓ | ★（Sentry/Firebase） |
| **测试** | △ 4 个 JVM 单测 + 13 个 instrumented（含 AudioFocus/插件/在线源探针），**对 91k 行代码而言覆盖率极低**；且 instrumented 测试大量依赖真实网络/真机 | △ | △ | △ | ✓ | ★ |
| **发布 / 更新** | △ GitHub Actions 自动构建 + `publish/version.json` + 多镜像更新 + 应用内安装；**但 R8 关闭、无 ABI split、无 Play 上架、无签名校验** | ✓ | ✓ | ✓ | ★ | ✓ |
| **隐私合规** | △ 无隐私政策；直连酷狗/网易/QQ 与自建 BFF；`REQUEST_INSTALL_PACKAGES` + `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` + `BROADCAST_STICKY`（权限面偏大） | △ | △ | △ | ✓ | ★ |
| **UI 一致性与动效** | ★ 视觉密度/材质/动效（共享封面飞行、容器形变、唱片架、主题揭示、液态玻璃）已接近商业旗舰；**但 4 套设计系统 + 2 套皮肤 = 一致性最差环节** | △ | ★ | ★ | △ | ★ |

**识读要点**

1. **"已超出"清单只有三块**（也是唯一该继续加码的）：**USB 独占输出**、**逐字歌词引擎（多格式 + 翻译对齐）**、**动效/材质表现力（液态玻璃 + Mesh + 唱片架 + 容器形变）**。
2. **"差得最远"的不是视觉，而是"产品闭环"**：队列持久化、下载离线、标签/元数据、Widget/Auto、i18n、无障碍、测试、R8/性能 —— 这些是"专业开源项目"的入场券，而且**都不需要天赋、只需要纪律**。
3. **最尴尬的一项**：搜索/数据层（`KuGouApi.kt` 2869 行 + BFF + VIP 激活）是全项目最重、最不稳、最容易违规的代码，但它既不是护城河，也不是差异化。
4. **对个人项目，'Poweramp 级'不现实也没必要**：它的强项（DSD/全格式/32bit float 输出/10 年打磨）需要专业 DSP 团队；你不可能赢，**但你可以赢"USB DAC 用户 + 逐字歌词党 + 主题定制党"这三个高黏性人群**。

---

## ④ 旗舰级验收清单（4 维度，可衡量）

> 用法：每条都写成"**可被第三方验证的事实**"，而不是"我觉得做好了"。左列为"旗舰级门槛"，右列为"Lxmusic 现状判定（✅通过 / 🔶部分 / ❌未达）"。

### 维度 A｜工程质量（工程可维护性）

| # | 验收标准（可验证） | 现状 |
|---|---|---|
| A1 | 单文件 ≤ 1000 行；`MainActivity ≤ 400`、`SettingsPage ≤ 500`（或拆成 N 个 feature 模块） | ❌（SettingsPage 4376、MainActivity 4034、KuGouApi 2869、PlayerStage 2602、PlaylistDetailPage 2785） |
| A2 | 单一模块结构：`:core:design/:core:data/:core:playback/:core:usb/:feature:*`（或至少 `:app` + 4 个模块） | ❌ 全部挤在 `:app`（1 个模块） |
| A3 | 0 个 `backups/`、`*.bak`、死代码（`sqrt`：`AppDimensions` 等 0 引用文件已清理） | 🔶（backups 已 ignore，但 `ui/theme` 仍残留 4 套设计系统） |
| A4 | 单一状态源：`SettingsRepository` 之外无直接 `getSharedPreferences`（`grep` 计数 ≤ 3） | ❌（`grep` 出 40+ 处直接 `getSharedPreferences`，散落在 Activity/Service/ViewModel） |
| A5 | 测试金字塔：`core` 层单测行覆盖 ≥ 60%，关键路径（解析/队列/USB 状态机/歌词对齐）有回归测试；CI 跑 `< 5 分钟` | ❌（4 个 JVM 单测 + 13 个依赖真机/网络的 instrumented） |
| A6 | 0 处 GPL 未归属/未标注的移植（`THIRD-PARTY.md` 覆盖 100% 来源） | ❌（无 LICENSE、无 NOTICE） |
| A7 | 静态分析：`ktlint` + `detekt` 或 Android Lint `warnings` 清零（`lint { warningsAsErrors = true }`） | ❌（`lint` 只 disable 了一条） |
| A8 | Release 可复现：`isMinifyEnabled = true` + R8 规则完整、无反射崩；`dependencies` 用 version catalog 且无 `+`/SNAPSHOT | 🔶（version catalog 有；R8 关闭） |
| A9 | 无敏感信息入库：`keystore.properties`、`release.jks`、`server_vip_api.js` 均未 tracked | ✅（`git ls-files` 已确认排除） |
| A10 | 构建：`assembleRelease` 在干净机器 + CI 上 ≤ 10 分钟成功，产物有 SHA256 | 🔶（有 workflow，无校验和/无 Lint/无测试 gate） |

**门槛线结论**：A 维度目前约 **2/10**，目标 **9/10**；这一维度**不需要新技术**，只需要纪律。

### 维度 B｜产品功能闭环

| # | 验收标准 | 现状 |
|---|---|---|
| B1 | **"打开就能用"旅程**：冷启动 → 首页 2s 内出内容 → 搜索 → 播放 → 锁屏控制 → 队列重排 → 重启还原（含队列+位置） | 🔶（缺队列持久化；首页/网络强依赖 BFF） |
| B2 | 本地曲库闭环：扫描 → 排序/筛选（专辑/艺术家/文件夹/格式）→ 标签编辑 → 歌单 M3U 导入导出 | ❌（缺标签编辑、M3U、文件夹视图） |
| B3 | 下载/离线闭环：单曲/歌单/专辑批量下载 → 离线队列 → 缓存上限与清理策略可视化 | 🔶（只有缓存清理，无离线下载模型） |
| B4 | 播放能力：无缝播放、淡入淡出、交叉淡化、ReplayGain、速度/音调、睡眠定时、A-B 重复 | 🔶（前 3 项有；缺 ReplayGain、A-B、单曲循环语义统一） |
| B5 | 输出能力：USB 独占（UAC1/2）+ 采样率/位深选择 + 独占失败回退 + 设备热插拔恢复 | ✅/★（全项目完成度最高的一项，需补**回归测试**与**失败降级文案**） |
| B6 | 系统集成：通知栏（Media3）、耳机/蓝牙、Widget（Glance 2 尺寸）、Android Auto/MediaLibraryService、快捷设置磁贴 | ❌（缺 Widget / Auto / Tile） |
| B7 | 歌词闭环：在线拉取（多源 + 文本校验防串版本）→ 逐字渲染 → 翻译 → 手动偏移/搜索/本地导入 → 缓存 | ✅/★（`CrossSourceLyric` 文本重合率校验是真正的高级货） |
| B8 | 首次启动引导 + 权限说明（通知/存储/USB/电池优化）+ 空状态/错误状态/离线状态都有明确文案 | ❌（权限大面积直接请求，无 onboarding） |
| B9 | 无障碍：TalkBack 全路径可用、动态字体 200% 不截断、触控目标 ≥ 48dp、对比度 ≥ 4.5:1 | 🔶（contentDescription 有基数，无验证） |
| B10 | i18n：`strings.xml` 全量外置 + 至少 zh/en 双语 | ❌（全硬编码中文，`values-*` 目录 0 个） |

**门槛线结论**：B 维度约 **4/10**（强项极强（B5/B7），弱项是"闭环"）。

### 维度 C｜设计系统与体验

| # | 验收标准 | 现状 |
|---|---|---|
| C1 | **只有 1 套 token 系统**（`LxColors/LxType/LxShapes/LxSpace/LxMotion`），页面里 0 处硬编码 `.dp` 圆角/颜色/字号（`grep -c "RoundedCornerShape(" == 0`） | ❌（`docs/ui-audit` 自证 341 处手写圆角、19 种半径、4 套设计系统） |
| C2 | 组件库 ≥ 20 个标准件（Button/Chip/Card/ListRow/TopBar/Tab/Sheet/Dialog/Empty/Error/Skeleton…），页面只用组件、不直接拼 `Row/Column` 版式 | ❌（`LxComponents.kt` 是蓝本，落地未全量） |
| C3 | 动效有"语言"：进/出场曲线、时长、层级（dialog/sheet/page）统一，并写进 `docs/`；无"每次从别的项目抄一条曲线"的散装 easing | 🔶（有 3–4 条曲线来源混杂：CurrentMusicX `.2,0,0,1`、`Neri` 420ms、`settle` 等） |
| C4 | 玻璃/材质：材质层 ≤ 3（实色/玻璃/极光），且参数来自官方文档约束（`lens.height ≤ minCornerRadius`、不在 `layerBackdrop` 子树复用同一 backdrop） | 🔶（`docs/liquid-glass-review` 已识别 P0 问题，部分已修） |
| C5 | 深色/浅色/动态取色/纯黑 AMOLED/主题包五条路径视觉一致，切换无闪白、无残影 | 🔶（有 `animateColorScheme` 和主题揭示，无快照测试） |
| C6 | 关键页面有 golden 截图测试（Paparazzi/Roborazzi）或人工基线图，改动可回归 | ❌ |
| C7 | 首屏视觉层级：一屏只有一个"焦点"（Hero），且信息密度符合 M3 阅读节奏 | 🔶（首页/发现/我的/播放页都在争夺注意力） |

**门槛线结论**：C 维度约 **4/10**；但**底子最好**（组件与动效素材已经存在），"减法 + 统一"就能到 8/10。

### 维度 D｜工程化与发布运维

| # | 验收标准 | 现状 |
|---|---|---|
| D1 | CI 四件套：`lint + unitTest + assembleDebug`（PR 必跑）+ `release`（tag 触发） | 🔶（只有 `release.yml`，无 PR 门禁） |
| D2 | 版本策略：`versionCode` 单调、CHANGELOG、GitHub Release Notes 自动生成、发版可回滚（保留前 2 个 APK） | 🔶（有 `version.json` 与镜像；曾出现"3.7.65 因 bug 撤下"→ 缺少回滚流程） |
| D3 | 崩溃可观测：崩溃率 ≥ 99.5% 无崩溃会话（或自建崩溃收集/匿名统计上报，含设备型号/Rom/ABI 维度） | ❌（只有本地 handler，无上报） |
| D4 | 性能预算：冷启动 P50 < 1.2s、TTI < 2s、播放页掉帧率 < 1%（JankStats/宏基准 + Baseline Profile） | ❌（无任何基线） |
| D5 | 依赖治理：每季度升级 Review、锁定版本、无已知 CVE、明确台账（含"哪些库只为 1 个效果引入"） | 🔶（catalog 规范；但 `material3 1.5.0-alpha22`、`compose-bom 2026.06` 是 alpha 线） |
| D6 | 供应链：release 签名密钥只在 Secrets、APK SHA256 校验、更新包签名一致校验 | 🔶（Secrets 有；**应用内更新未校验 APK 签名/哈希**，属安全缺口） |
| D7 | 隐私合规：隐私政策 + 数据清单（收集什么/发到哪）+ 权限最小化（去掉 `BROADCAST_STICKY`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 改为引导） | ❌ |
| D8 | 文档：README 含架构图 + 构建 + 许可 + 贡献指南；`docs/` 有 ADR（架构决策记录）而非只有 review | 🔶（`docs/` 很丰富，但都是"事后 review"，没有 ADR） |

**门槛线结论**：D 维度约 **2/10**，是最短板，也是"个人项目 vs 专业开源"最大的分野。

> **四维总评**：A 2 / B 4 / C 4 / D 2（满分 10）。**旗舰级门槛 = 每维 ≥ 8**。这不是"再写 5 个功能"能到达的，而是"停止加功能、开始建规矩"才能到达的。

---

## ⑤ 三阶段路线图

> 原则：每一阶段都**先减后加**；每项标 P0/P1/P2 与"做了会怎样 / 不做会怎样"。工作量按"个人业余时间"估算。

### 阶段一｜0–2 周：止血立规矩（目标：合法 + 可回归 + 停止恶化）

| # | 任务 | 优先级 | 做了会怎样 | 不做会怎样 |
|---|---|---|---|---|
| 1 | **加 `LICENSE`（GPL-3.0）+ `THIRD-PARTY.md` + 改 README License 段**；删除"仅供学习交流"限制性表述 | **P0** | 一次性消除 90% 合规风险，仓库性质从"灰色"变"合法开源" | 一旦被扒，就是"抄 GPL 还收费"的社死 + DMCA |
| 2 | **冻结新功能 2 周**（写进 README/issues 公告） | **P0** | 给"减法"腾出窗口；打断"越看越不顺眼→再加一个效果"的循环 | 每个新功能都长在 4 套设计系统上，技术债复利增长 |
| 3 | **删除/停用 VIP 激活码 + BFF 门禁**（或整体挪到 `private/` 分支，不随公开仓库分发） | **P0** | 去掉最重、最不稳、最违规、最不差异化的 2000+ 行；与 GPL 不再冲突 | 合规冲突持续存在；且"激活门禁"对开源项目毫无防护力（别人可自编全功能版） |
| 4 | **CI 加门禁**：`./gradlew lint testDebugUnitTest assembleDebug` 在 PR/push 必跑；`release.yml` 加 `test` 依赖与 SHA256 | **P0** | 任何回归在合并前被挡住；发布可验证 | 靠"跑一遍真机看看"发布，3.7.65 撤版会重演 |
| 5 | **修 5 个已知 P0 体验 bug 清单化**（例：通知栏切歌整块消失、底栏/玻璃状态错判、展开动画中切歌封面错位）写入 issue 跟踪并逐个关 | P1 | 把"情绪化修 bug"变成"可结算的债" | 每次改一处崩一处，信心继续被消耗 |
| 6 | **命名去来源化**：`neri::usb → lx::usb`、`lib_neri.so → liblxusb.so`、`Java_moe_ouom_neriplayer_*` 重写，**保留版权头**并在 `THIRD-PARTY.md` 标注 | P1 | 消灭"一眼看出抄"的心理负担；同时保留合法性 | 每次打开 usb 目录都在提醒自己"这是别人的" |
| 7 | **`isMinifyEnabled = true` 试跑 release + 补 R8 keep 规则** | P1 | 包体↓30–50%、冷启动↑、代码不被反编译（含 42 个拷入的歌词库） | 包越来越大、性能无改善、代码裸奔 |
| 8 | 立即把 `backups/`、`ui-test-shots/`、`docs/*.png`（约 3MB 截图）移出工作区/忽略 | P2 | 仓库干净，克隆体积↓ | 新人/未来的自己第一次 clone 就迷路 |

**阶段一验收**：`LICENSE` + `THIRD-PARTY.md` 存在；CI 绿灯门禁生效；`assembleRelease` 体积与崩溃无回归；README 无合规矛盾。

### 阶段二｜1–2 月：架构与体验补课（目标：把"借来的"内化成"自己的系统"）

| # | 任务 | 优先级 | 做了会怎样 | 不做会怎样 |
|---|---|---|---|---|
| 1 | **单源设置**：所有 `getSharedPreferences` 收敛到 `SettingsRepository`（40+ → ≤3 处），并加 `DataStore` 或至少 typed key | P0 | 状态可预测、可测、可迁移；是后面所有重构的地基 | 每个功能各自读 prefs，改一个默认值要全项目搜 |
| 2 | **拆分 5 个巨文件**：`MainActivity`（4034）拆成 `AppShell/RootScaffold/NavHost`；`SettingsPage`（4376）按分组拆文件；`KuGouApi`（2869）拆 `client/dto/api`；`PlayerStage`（2602）拆 `Artwork/Lyrics/Controls` | P0 | 单文件 < 800 行；可并行改；review 可读；崩溃栈可定位 | 任何小改动都在 4000 行里找锚点，改一次怕一次 |
| 3 | **设计系统收口到 1 套**：`ui/design` 为唯一 token 源；`ui/theme` 降级为"映射层"；删掉第 2/3 套形状与字号表；`docs/ui-audit` 列出的 341 处圆角按"页"分批迁（**一次一页，禁止全量替换**） | P0 | 视觉一致性从"靠自觉"变"靠编译器"；换皮肤不再缝缝补补 | 永远"半新半旧"，永远有"改主题不生效"的诡异 bug |
| 4 | **队列与状态持久化**：播放队列 + 当前位置 + 播放模式 + 睡眠定时 落到 Room/DataStore，冷启可恢复；加单测 | P1 | 达到"重启还原上次播放"的入场券；这是用户最常抱怨的缺失 | 每次杀后台回来都像"新装的 App" |
| 5 | **建立测试底座**：给 4 个核心纯函数域（歌词解析/对齐、跨源校验、USB 状态机、队列）补到 ≥ 60% 行覆盖；instrumented 测试与真机解耦（用 Fake/Mock 源） | P1 | 敢重构了；阶段三的大改不再靠"真机点一遍" | 每次重构 = 赌博；作者会越来越不敢动 |
| 6 | **i18n 起步**：抽 `strings.xml`（先抽 20 个最常用页面），加 `values-en`；禁止新代码硬编码中文（Lint 自定义规则或 code review 清单） | P1 | 打开"非中文用户"与"Play 上架"的门；也顺带治好"文案写死在布局里"的病 | 永远是中文个人作品，且文案与实现容易不一致 |
| 7 | **性能预算**：Baseline Profile + 宏基准（冷启动/首页/播放页）；用 JankStats 记录掉帧；给 Mesh/backdrop/haze 同时启用加"效果预算"（最多 2 层） | P1 | 有"冷启动 < 1.2s"的可测目标；避免中端机播放页掉帧 | 功能越堆越卡，在低端机/长列表上翻车 |
| 8 | **首次启动引导 + 权限理由 + 错误/空状态规范**（4 类页面至少各 1 个统一组件） | P2 | 第一次打开不再"一屏请求 5 个权限"；减少用户流失 | 装机即劝退；评分被"要权限太多"拖累 |

**阶段二验收**：单文件全部 ≤ 1000 行；`ui` 里硬编码圆角/颜色基本清零；队列可恢复；`core` 单测 ≥ 60%；`values-en` 可用；有冷启动基线数字。

### 阶段三｜3–6 月：旗舰化（目标：把 3 个护城河做到"别人抄不动"）

| # | 任务 | 优先级 | 做了会怎样 | 不做会怎样 |
|---|---|---|---|---|
| 1 | **护城河①：USB 独占播放做到"行业最全"** — UAC1/UAC2 全参数（采样率/位深/通道）枚举与动态切换、explicit feedback 稳定性、独占失败自动回退+明确提示、热插拔恢复、**完整回归测试矩阵（真机×DAC 型号）**、公开支持设备列表 | **P0** | 成为"Android USB DAC 独占"的事实标杆（对标 USB Audio Player PRO 的开源替代）；发烧友会主动来测 | 现在这套 56 个 cpp 是 NeriPlayer 的拷贝，不加固就是"别人的护城河放在你仓库里"；一个 DAC 不兼容就全盘崩 |
| 2 | **护城河②：逐字歌词引擎做成"独立产品"** — 支持 krc/yrc/qrc/lrc/TTML/enhanced-LRC、音节对齐、翻译偏移合并、跨源文本校验、**本地歌词库导入/导出的开放格式**、可被外部项目使用的 KDoc/API 文档 | **P0** | 其它播放器反过来依赖你（就像你今天依赖 accompanist）；这是唯一能"出圈"的技术资产 | 永远只是"内部实现"，别人换个名字就能再造一个 |
| 3 | **护城河③：主题工坊做成"内容生态"** — 主题包 JSON schema 冻结 v1 + 校验器 + 导入导出 + 内置 8–12 个精品主题 + 社区投稿流程（不必做在线商店，先做"文件即主题包"） | **P1** | 用户能产出内容，形成口碑传播；这是审美型项目的增长飞轮 | 主题系统只是"设置项多一点"，永远缺内容；且 schema 再变一次就破坏兼容 |
| 4 | **平台集成补齐**：Glance Widget（2 尺寸）、MediaLibraryService（Auto/车机入口）、快捷设置磁贴、系统均衡器入口 | **P1** | 从"一个 App"变成"系统级播放器"；车机/桌面场景留存 | 用户每次都要解锁→开 App→点歌，留存天花板极低 |
| 5 | **本地曲库专业化**：文件夹视图、标签编辑（ID3/Vorbis）、M3U 导入导出、排除目录、重复曲目合并、专辑艺术家规范化 | **P1** | 通吃"本地党"，与 USB 独占形成组合拳（本地无损 → 独占输出 → 逐字歌词） | 本地播放始终是"能播但不好用"，浪费了 USB 独占的最大卖点 |
| 6 | **稳定性与可观测性**：崩溃上报（可自建/可关）+ 匿名统计 + 崩溃率目标 ≥99.5% + 发版前灰度（先发 10% 用户或 pre-release） | **P1** | 有数据地修 bug，不再"听说崩了"；发版不再靠勇气 | 3.7.65 撤版类事故会周期性复发 |
| 7 | **性能与体量**：R8 全开 + ABI split + 资源压缩 + 图片/Shader 预算 + 冷启动 P50 < 1.2s 达标 | **P1** | 装机体积合理、低端机可用；商店/用户第一印象 | 包大、启动慢，"功能很多但很卡"的评价 |
| 8 | **国际化与上架**：完成英文版 + 隐私政策 + 权限最小化 + F-Droid / GitHub Release 双通道（若上 Play 则去 `REQUEST_INSTALL_PACKAGES` 自更新） | **P2** | 用户量级跃升；从"中文圈作品"变"国际开源项目" | 永远困在中文小圈子，也永远过不了任何商店审核 |

**阶段三验收**：3 个护城河各有一份"对外可引用"的文档/测试矩阵；崩溃率、冷启动、测试覆盖有连续 2 个月的曲线；有 1 个以上外部项目/贡献者因护城河而来。

---

## ⑥ 该砍掉 / 该守住的取舍建议

### 6.1 建议**主动砍掉或冻结**（先减后加，这些是"越做越乱"的直接来源）

| 对象 | 位置 | 建议 | 理由 |
|---|---|---|---|
| **VIP 激活码 / 激活门禁 / 管理员密码** | `VipConfigManager.kt`、`server_vip_api.js`、`BffApi.kt`、`SettingsPage` 管理员验证 | **砍掉**（或移到私有分支） | 与 GPL 冲突；对开源无防护力（可自编全功能）；把用户变成"客户"却没提供客户价值；还拖着一个自建后端 |
| **酷狗/网易/QQ 三源同时在线** | `KuGouApi.kt`（2869）、`NeteaseApi.kt`、`NeteaseAuth.kt`、`data/qq` | **冻结多源扩张**，只稳 1 个主源；其余标"实验" | 在线源是合规雷区 + 维护黑洞；每加一个源就多一套鉴权/风控/字段映射；**这不是差异化** |
| **第二套皮肤（原生 vs 现代化双轨）** | `ui/theme` 与 `ui/design` | **合并成 1 套**（保留可切换的"密度/材质档位"，而非两套平行实现） | `ui-audit` 自证"4 套设计系统只有 1 套在用"；双轨 = 每个新页面要写两遍 |
| **落雪音乐插件兼容（QuickJS 音乐源）** | `data/plugin/*`、`docs/music-source-plugin-design.md` | **冻结**（文档保留但不投入） | 需要 JS 引擎 + 宿主 API 持续追上游格式；维护成本高、合规风险高（来源不明的音源脚本）；且与"三个护城河"无关 |
| **更多材质/背景效果** | `ui/effect/*`（Mesh + 流体 + haze + backdrop + 封面模糊 + 频谱） | **冻结新增**，改为"效果预算"（同时最多 2 层 + 可一键省电） | 这是性能/电量的黑洞；也是"越看越花"的来源。材质已够多，下一步收益在**减法** |
| **自研"液态玻璃参数调优"** | `ui/components/*Glass*` | 冻结，跟随上游 `backdrop` 版本与官方配方 | 上游已把约束写进文档（`lens.height ≤ minCornerRadius`），自己调只会碰硬约束；这类视觉不该由个人重造 |
| **`backups/`、`ui-test-shots/`、`docs/*.png`** | 仓库根与 docs | 移出工作区（保留本地 git 历史即可） | 3MB 截图 + 历史快照让仓库臃肿、让"读代码"变成"读考古现场" |

### 6.2 作者可能陷进去的误区（逐条对照，都是真实征兆）

1. **"再换一个开源项目抄一抄就能追上"** — 已经抄了 6 个项目（Neri / CMX / MeiloX / dsh-Go / Booming / accompanist），结果是 4 套设计系统与 5 种动效曲线。**抄得越多，越不像自己的产品。**第 7 个开源项目解决不了任何问题。
2. **"把视觉做到 100% 复刻就是旗舰"** — 旗舰感 70% 来自"一致性 + 手感稳定性 + 不闪不卡"，不是"参数精确"。CurrentMusicX 的 `playerSheetSurfaceAlpha` 线性 `p/0.14` 抄得再准，如果你的页面在低端机上掉帧，用户只会觉得"卡"，不会觉得"高级"。
3. **"功能越多越像大厂"** — 对比表里你已经"超出"的三项全是体验型（USB/歌词/动效），而缺的十项全是**闭环型**（队列恢复、下载、标签、Widget、i18n、测试）。旗舰是**没有短板**，不是**有长板**。
4. **"性能/测试/CI 是'以后再说'"** — 91k 行、4 个单测、R8 关闭、无崩溃上报，这个组合意味着**你现在的速度会越来越慢**。工程纪律不是负担，是让你敢改代码的前提。
5. **"合规是小问题，反正没人管"** — 你的仓库是公开的，50 个文件带别人的 GPL 头，注释里还写着"100% 对齐 NeriPlayer"。这属于把证据整理好放在门口。**加一个 LICENSE 文件 10 分钟就解决 90%，没有理由不做。**
6. **"要把 Poweramp 的全格式/DSD 都做了才算强"** — 那是需要 DSP 团队与十年积累的赛道；个人开发者在这一维度追平的概率接近 0，而"USB 独占 + 逐字歌词 + 主题工坊"这三项**你已经有领先身位**。
7. **"用'学习交流'当许可证"** — 「仅供学习交流」在法律上不是许可证，反而构成 GPL 禁止的额外限制。要么 GPL-3.0（推荐），要么别分发。
8. **"审美焦虑"** — "越看越不顺眼"通常不是审美变了，而是**同一屏上存在 3 种以上的圆角/字号/曲线来源**。解法是删掉多余的，不是再引入一种新风格。

### 6.3 独立开发者该守住什么（3 个护城河 + 3 条取舍原则）

**只守这 3 个护城河（其余一切为它们服务）**

1. **USB DAC 独占输出（UAC1/UAC2 + 显式反馈 + 热插拔恢复）**
   - 为什么是你：全开源圈这套栈只有 NeriPlayer 同款，商业上只有 USB Audio Player PRO / Poweramp 做得好；**这是"技术门槛型"护城河**，抄的人要读 56 个 cpp + 真机矩阵。
   - 该做什么：把"设备兼容性矩阵 + 失败回退 + 采样率自动匹配"做成公开文档与自动化测试；做**"插上就自动独占"**的零配置体验。
2. **逐字（音节级）歌词引擎与渲染**
   - 为什么是你：krc/yrc/qrc/TTML/enhanced-LRC 全格式 + 翻译对齐 + 跨源文本校验（`CrossSourceLyric` 的 `textMatchRatio` 防串版本）——这是"数据工程型"护城河，比 UI 难抄得多。
   - 该做什么：把 `lyrics-core` 抽成**可独立发布的 Kotlin 库**（KDoc + 版本号 + 示例），让别人来依赖你。
3. **主题工坊 / 主题包（文件即主题，schema v1 冻结）**
   - 为什么是你：这是"内容生态型"护城河，成本最低、传播性最强（用户产内容 → 分享 → 拉新）；且设计系统收口后它才真正能"一套 schema 驱动全 App"。
   - 该做什么：冻结 schema、给 8–12 个精品主题、做导入导出与冲突合并；**不做在线商店**（那是运营，不是个人项目该碰的）。

**三条取舍原则（贴在显示器上）**

- **原则 1｜"能不能只靠一个人维护 5 年？"** —— 任何需要持续追上游（酷狗签名、落雪 JS 插件、第三方源协议）的功能，一律不做或明确标"实验性"。**在线源是租来的，不是资产。**
- **原则 2｜"加一个功能，必须删一个功能或一个实现路径。"** —— 已经 4 套设计系统、2 套皮肤、5 层材质；预算固定，不删就不加。
- **原则 3｜"能用开源库/社区标准解决的，绝不自己造。"** —— 你的强项是 USB/歌词/主题；Media3、Room、DataStore、Glance、Baseline Profile、R8、Detekt 这些全是"照着做就对"的东西，不要在这里发明轮子，也不要抄别人抄歪了的部分。

---

## 附录：证据索引（便于下一步取证/整改）

| 主题 | 文件/路径 |
|---|---|
| 三方版权头（GPLv3，33 个） | 例：`ui/components/WaveformSlider.kt:4-22`、`ui/lyrics/*.kt:1-25`、`usb/**/*.kt:3-20`、`ui/view/HyperBackground.kt:1-25` |
| JNI 包名残留（NeriPlayer） | `app/src/main/cpp/crash/native_crash_handler.cpp:1007,1035`；`CMakeLists.txt:11-17` |
| `neri::usb` 命名空间（56 个 cpp） | `app/src/main/cpp/usb/**`（如 `usb/exclusive/usb_exclusive_bridge.cpp:43,180-244`、`usb/uac2/usb_uac2_format.cpp:10-22`） |
| CurrentMusicX 移植点（GPL-3.0-only） | `ui/shelf/*.kt`、`ui/roaming/{PlayerSidePage,PlayerSideContent,RoamingCoverPuzzle}.kt`、`ui/player/PlayerPagerArtwork.kt:48`、`data/roaming/PersonalRoamingController.kt:87` |
| MeiloX 移植点 | `ui/effect/FluidMeshBackground.kt:4`、`ui/effect/mesh/MeshGradientRenderer.kt:2-6`、`data/qq/QRCUtils.kt:9`、`ui/lyrics/QRCParser.kt:10`、`ui/lyrics/MeiloxLiquidLyricsView.kt` |
| BoomingMusic 移植点 | `audio/eq/{EqEngine,EqModel,EqualizerController}.kt`、`ui/pages/{EqualizerPage,SoundSettingsPage}.kt`、`ui/components/AudioSettingsComponents.kt:59,259` |
| dsh-Go 设计系统拆解 | `docs/design-refresh/{README,01..05}.md`、`docs/design-refresh/reference/*`、`docs/design-refresh/snippets/Lx*.kt` |
| 官方约束与自有审查 | `docs/liquid-glass-review-2026-11-27.md`、`docs/ui-audit-2026-12-06.md`、`docs/theme-three-color.md`、`docs/music-source-plugin-design.md` |
| 许可证现状 | 根目录无 `LICENSE`；`np-submodule/accompanist-lyrics-{core,ui}/LICENSE`（Apache-2.0）；`cpp/libusb/` 下无 COPYING |
| 工程化现状 | `.github/workflows/release.yml`；`app/build.gradle.kts:74` `isMinifyEnabled = false`；`app/src/main/AndroidManifest.xml:4-21` 权限清单 |
| 测试现状 | `app/src/test`（4 个）、`app/src/androidTest`（13 个，多为真机/网络探针） |
| 应用内更新（无签名校验） | `UpdateChecker.kt:20-60`、`publish/version.json` |

> 本报告为只读评审产物，未修改任何源码，未联网抓取。所有外部项目能力/许可证描述如未经离线核实，已标注「需核实」。
