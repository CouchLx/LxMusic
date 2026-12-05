# design-refresh — 从「Material3 模板脸」到有设计语言的 App

这套文档是两件事的产物：① 拆了开源项目 [`ccch1mneyyy/dsh-Go`](https://github.com/ccch1mneyyy/dsh-Go) 的前端与设计系统；② 对 Lxmusic 现有 Compose UI 做了一次静态审计。目标不是"换一套皮肤"，而是**让每一屏的长相不再由每页各自决定**。

---

## 目录

| 文件 | 是什么 | 什么时候读 |
|---|---|---|
| `01-dshgo-teardown.md` | dsh-Go 五层结构 + 六组设计约束（字/形/距/色/层/动）+ 底层（PRoot、通道、桥）拆解 | 想学"别人怎么把审美变成工程" |
| `02-diagnosis.md` | Lxmusic 体检表（2841 个 `.dp`、341 处手写圆角、19 种半径、`Type.kt` 净自定义 0）+ 六个根因 | 想知道"为什么没新鲜感" |
| `03-blueprint.md` | 六组 token 表 + 8 个组件规格 + 三个页面重排 + 四个 PR 的迁移路径 + 验收清单 | 准备动手 |
| `04-theme-pack-and-workshop.md` | dsh-Go 的主题包 + 创意工坊整套拆解，以及 Lxmusic 的 schema / 存储 / 校验 / 投影 / 上架流水线方案 | 想做主题包与工坊 |
| `05-theme-pack-coverage.md` | Studio 七个分组逐组拆解；Lxmusic 30 个界面部件的实测清单，与「能不能被主题包驱动」的三档结论 | 想知道要做到什么程度 |
| `snippets/LxDesignSystem.kt` | Token 层：`LxColors / LxType / LxShapes / LxSpace / LxMotion / LxTheme` | 直接拷进项目 |
| `snippets/LxComponents.kt` | 组件层：`LxMediaRow / LxSectionHeader / LxChip / LxIconButton / LxTile / LxHeroCard / LxTopBar / LxPage` | 直接拷进项目 |
| `reference/dsh-go-design-system.md` | dsh-Go 设计系统的逐项取证（字号表、玻璃配方数值、OKLCH、动效常量） | 需要原始数值时查 |
| `reference/dsh-go-workshop.md` | 工坊逐接口拆解（元数据上限、安装时序、审核状态机、Worker 校验） | 要照着实现工坊时查 |

---

## 十分钟读法

1. 看 `02-diagnosis.md` 的「体检表」——12 行数字，基本就说完了问题。
2. 看 `03-blueprint.md` 的「1. 六组 token」——这是唯一需要背下来的东西。
3. 看 `03-blueprint.md` 的「3. 三个页面重排」的 ASCII 线框——这是改造后的样子。
4. 想动手时再看 `snippets/`。

---

## 立刻能做的一件事（约 2 小时，零风险）

把 `snippets/LxDesignSystem.kt` 拷到 `app/src/main/java/com/example/lxmusic/ui/design/`，然后在 `LxMusicTheme` 里包一层：

```kotlin
LxMusicTheme(/* 现有参数全部不动 */) {
    LxTheme(colorScheme = MaterialTheme.colorScheme) {
        // 原来的 content 原样放这里
    }
}
```

此时**外观零变化**（`MaterialTheme` 仍然生效），但 `LxTheme.colors / type / shapes` 已经可用。下一步只需要挑一屏（建议「我的」）用新组件重写，就能看到差别，而不用一次性改 341 处圆角。

---

## 三条不要做的事

1. **不要一次性替换 341 处圆角。** 先加系统，再逐页切换；否则中途会得到一个"半新半旧"的版本，比现在更难看。
2. **不要为了"现代"再加材质。** 你已经有玻璃、mesh、唱片架、封面飞行。下一步的收益在**减法**：删掉 7 张硬编码渐变卡、删掉 4 套行规格里的 3 套、删掉第二套底栏。
3. **不要把 `AppDimensions` 复活。** 它是死的（0 引用）不是偶然——它只有 18 个值且已过期（`TopCardWidth=130×150` vs 实际 168×168）。新的 `LxSpace/LxShapes/LxType` 覆盖它的职责，之后直接删文件。
