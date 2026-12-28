# Android 原生客户端 (1.4)

## 参考
Alma 本机 Android 源码：Kotlin、Jetpack Compose、Material 3、自定义 design tokens、原生页面堆栈/底部弹层、系统触感、深浅色。Alma 的 MIT 源码仅作结构和设计参考；滇考的组件、插画、数据和品牌独立实现。

## 分层
- `MainActivity.kt`：原生 Compose 入口，系统状态栏、安全区域、回退和旧页面接入。
- `Design.kt`：统一灰阶、云南湖绿色、发丝边框、圆角、语义触控和原生进度动效；适配系统深浅色及文字缩放。
- `StudyApp.kt`：学习首页、分区题库、专项选择、历史和个人管理；页面数据通过 repository 获取。
- `PracticeScreen.kt`：逐题作答、草稿、计时、存疑、答题卡、材料阅读、配图缩放、交卷及逐题解析。
- `StudyRepository.kt`：原生读取 APK 本地题库；在 IO dispatcher 解析 JSON；专项快照保存于私有目录；建立受限的异步数据操作接口。
- `nativeStudyBridge.js`：白名单命令，复用现有应用 IndexedDB、错题和参考评分算法。没有复制存储库，不需要卸载、清理或上传记录。
- Android APK 主界面采用原生 UI；旧 WebView 保留为数据兼容服务与高级功能（题库导入、复杂排版、申论划线、完整复盘、BYOK AI 批改、备份等），不是完全移除 WebView 的重写。Mac/网页功能继续使用原有 React 实现。
- 源码位于 `app/native-android`；Capacitor 平台目录仍是生成物。 `npm run cap:prepare` 幂等同步版本、Gradle 和原生源文件。

## 升级
1. 保持 applicationId com.diankao.assistant 和上一版相同签名证书。
2. 不卸载旧版，覆盖安装，保持 WebView origin 及 IndexedDB 名称。
3. 验证真题列表、继续作答、交卷计分、错题、兼容版、系统深色和返回操作。
4. 旧版高级功能可从「我的」进入，Android 系统返回键可回到新版。
5. 题库仅打包个人本地版本，不提交题库、签名材料或私有 APK 至 Git。

## 构建
`cd app && npm ci && npm test && npm run build && npm run cap:prepare`，随后在 `app/android` 用 Java 21 执行 `./gradlew assembleRelease`。签名环境变量同上一版。

## 验证记录
- Node 75 个测试通过，包括原生操作入口与原有 IndexedDB 草稿、参考评分、错题本、申论旧数据兼容。
- Android API 35 ARM64 独立模拟器：1.3.0 同签名覆盖安装 1.4.0，保留旧版答题与存疑标记；恢复到未答题，新增作答，答题卡正确展示两道已答和一道存疑，交卷显示报告并生成错题复盘记录。
- 模拟器打开 AI/备份兼容页并返回原生页面，真题筛选和年份覆盖可用。系统深色主题已实际查看。
- 未在用户的真实手机上安装；所有模拟器练习记录为独立测试数据。
