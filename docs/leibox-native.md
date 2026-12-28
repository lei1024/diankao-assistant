# LeiBox → 滇考小助手原生动效

2026-12-28 检索 LeiBox 实时搜索索引（revision
`bac22f90f6cd5013ca6f81a9bd6619c0c3f77a65d941c26789494836772da7fa`，129 个条目），
再读取下列具体组件 JSON 详情。目录只有 Web 框架包，没有 Kotlin/Compose 适配版。本项目以
原生 Compose 的状态、布局和 Canvas 自行实现相同交互目的；不使用 WebView、React、WebGL
或下载第三方源代码、表情、模型、商标、原插图。

## 实际映射

| LeiBox 详情／设计参考 | 滇考原生组件 | 取舍 |
|---|---|---|
| [玻璃分段标签](https://leibox.pantoria.cn/ai/components/liquid-glass-tabs.json) / [Bilal Abdullah Gürşen](https://liquidglass.onemorethink.dev/docs/tabs) | `GlassSegmentedTabs` / `MotionNavigationBar` | 同一个选中胶囊用 Compose 弹簧平移；原生浅渐变，不模拟折射或实时 WebGL。 |
| [玻璃标签栏展开菜单](https://leibox.pantoria.cn/ai/components/glass-tab-menu.json) / [solutionb](https://x.com/SolutionB2u/status/2113575003341881728/video/1) | `MotionNavigationBar` | 保留四项真实学习页面，借鉴通透滑动选中块。无创建六宫格，不伪装未实现的导航。 |
| [立体按压按钮](https://leibox.pantoria.cn/ai/components/tactile-push-button.json) / 少荃 | `InkButton`、`Pill`、`AnswerChoiceCard` | 小幅下压、释放回弹、Android 触觉反馈；不用金属光泽或影响阅读的变化。 |
| [渐变卡片跟随](https://leibox.pantoria.cn/ai/components/gradient-cover-wall.json) | `StudyCoverCard` / `YunnanEditorialCover` | 2.1 使用本地 AI 创作摄影级影像，手动轮播与缩略图切换，跟随系统动效偏好，不自动轮播。 |
| [Dot 工作状态](https://leibox.pantoria.cn/ai/components/dot-status.json) / [Samir](https://x.com/_samirism/status/2127501855140061519/video/1) | `StatusDots` | 真实操作期间显示三点，停用/离开组合后结束动画；不下载未授权 emoji。 |
| [玻璃文件夹展开](https://leibox.pantoria.cn/ai/components/glass-folder.json) | `FoldPanel` | 扇层文件夹的简单原创图形，原生真实内容折叠；无系统文件权限行为。 |
| [点阵波纹与旋涡](https://leibox.pantoria.cn/ai/components/dot-matrix-trio.json) / [Chris Halaska](https://x.com/chalaska/status/2096917032621199665/video/1) | `CompletionBadge` | 交卷时仅一次点阵扩散，展示真实完成状态；不用品牌资产，不在刷题页面循环。 |
| [玻璃消息通知](https://leibox.pantoria.cn/ai/components/liquid-glass-toast.json) / [Bilal Abdullah Gürşen](https://liquidglass.onemorethink.dev/docs/toast) | `GlassSnackbarHost` | 保留 Material 原生通知动画、无障碍超时和操作，仅改柔和圆角与颜色；不挤压页面。 |
| [列表卡片堆叠切换](https://leibox.pantoria.cn/ai/components/collection-layout-morph.json) / [Previous Leon](https://x.com/shawn_kel/status/2087937950424129978/video/1) | `FoldPanel` | 用可展开的真实卡组延续同一组数据/布局，不额外引入图标素材或不必要的列表模式。 |
| [地标语言切换菜单](https://leibox.pantoria.cn/ai/components/country-menu.json) | `StudyCoverCard` 的独立云南插画方向 | 上游再分发权限未核实；仅借鉴地域图形方向，不翻转文字、不使用原代码和地标模型。 |

`MotionSearchField` 采用原生文本框清除动作；`StudyProgress` 采用原生进度语义与有限渐变进度，
不是下载代码。普通题干、选项、解释、答题卡不放装饰背景；所有按压和一次性动画都读取系统
动画缩放比例，关闭动画时直接显示最终状态；加载三点在 active=false 或关闭系统动画时静止。

## 调用速查

```kotlin
MotionNavigationBar(navs.map { it.title to it.icon }, nav, onSelected = { nav = it })
GlassSegmentedTabs(listOf("云南省考", "国考"), if (region == "yn") 0 else 1,
    onSelected = { region = if (it == 0) "yn" else "national" })
MotionSearchField(search, { search = it }, modifier = Modifier.padding(vertical = 10.dp))
AnswerChoiceCard(
    letter = letter, selected = chosen, correct = correct, incorrect = incorrect,
    enabled = !submitted && !saving, onClick = { answers[qid] = letter; saveNow() }
) { RichStudyText(options.text(letter), 16) }
StudyCoverCard("日日有所得", "保持节奏，专注当下") {
    Hairline()
    // Existing metric row
}
if (busy) StatusDots("读取题库…", active = true)
CompletionBadge("本次练习完成", "本地记录已保存")
FoldPanel("参考答案", "展开查看解析", expanded, { expanded = it }) {
    // Put real answer/notes here. No extra data writes.
}
GlassSnackbarHost(snack)
```

兼容旧版签名：`CardGroup`、`SectionLabel`、`Hairline`、`InkButton`、`Pill`、
`StudyProgress`、`StudyCoverCard`。所有新的选择、导航和按压组件都把实际事件交给调用方，
不自行修改答题状态、分数、网络请求或数据库。请在接入后以 Android 实际入口验证点击、返回、
屏幕旋转、主题和无障碍状态。
