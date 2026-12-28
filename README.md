# 滇考小助手 · 云南省考与国考
基于 [1Mengjin/minkao-assistant](https://github.com/1Mengjin/minkao-assistant) 的个人学习改造。保留原作者出处。原仓库未声明通用软件再分发许可证；本 fork 不代表获得独立再分发授权。

## Android 2.0 原生客户端
Android 工程位于 `app/native-android`，独立 Kotlin / Jetpack Compose + SQLite，不再由 Capacitor / React 构建。
详细迁移、原生功能及 LeiBox 动效说明见 [Android 原生架构](docs/android-native.md) 和 [LeiBox 组件映射](docs/leibox-native.md)。
桌面 / Web 仍有独立的 React / Tauri 构建，不会打进 Android APK。题库仅在个人学习包内置，请勿公开分发。

## 功能
- 云南省考 / 国考分库，行测六模块、整卷和题型专项训练、错题本、申论练习。
- 云南风格插画与图标，移动端/桌面端布局。
- 2026 云南官方合格线与两科成绩对照。仅作历史参考，不代表进面线，未造岗位预测。
- 作答记录在本地；跨设备手动备份导入。自定义试卷支持 JSON、TXT、Markdown；PDF 文本可复制导入。

## 运行
`cd app && npm ci && npm test && npm run build`。开发模式 `npm run dev`。
用户个人题库位于 `app/public/study-data/`（Git 忽略），须从允许个人学习的来源获取。不要将个人题库、第三方题目或带题库的安装包公开上传。原始福建资料仍见上游历史，不当作云南/国考数据；打包时排除。题库覆盖以实际清单为准。

## 个人题库构建
在有权个人学习的情况下，从原题库仓库取得资料后，运行：

```bash
python3 scripts/import_gwy.py --repo /path/to/gwy-zhenti --out app/public/study-data
cd app && npm ci && npm run build
```
脚本核对源文件散列、题面选项和本地配图、保留题源与缺题审计。没有第三方题库时，本 fork 仅提供导卷和应用代码。
