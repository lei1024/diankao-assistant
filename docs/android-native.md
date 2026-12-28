# Android 2.0 原生架构

- 独立 Gradle + Kotlin 2.2 / Compose / Material 3，原生 ComponentActivity，独立包签名。Android APK 不包含 Capacitor、React、旧页面 HTML、CSS、JS bundle，不再运行旧评分引擎。
- StudyDomain：原生参考评分（保留争议题估分区间），抽题时材料题组作为单位，稳定题目 UID。
- StudyRepository：SQLite 事务，交卷与错题更新原子提交；草稿、防重复交卷、专项快照、备份合并。原有题库 JSON 独立读取，离线运行。
- NativeExtras：原生题库导入（JSON、结构化 TXT/Markdown，预览确认），设置与备份、错题掌握标记、历史合格线。ByokNative 支持 HTTPS 的 OpenAI 兼容和 Gemini 原生接口，仅在用户主动批改或测试连接时发送内容；不启用明文 HTTP。
- LegacyMigration：首次从旧版本覆盖升级时，临时创建不可见 WebView，仅访问本机先前 `https://localhost` IndexedDB origin，禁网络、文件访问与页面跳转，不加载旧 UI。批量读取四个存储，SQLite 导入事务成功后销毁并记录完成。首次安装和后续普通启动完全不创建 WebView。旧 WebView 数据原样保留；失败可重试或手动导入旧版备份。
- UI：Alma 的 Kotlin/Compose 设计方式，LeiBox 实时目录中的 10 项参考以原生组件重写，不复制来源未明确许可的源码、图像或商标。详见 [LeiBox 映射](leibox-native.md)。
- 浅色、深色、原生状态栏、安全区域和系统动画偏好。资料表格、配图缩放、答题、交卷报告、错题、申论材料标记、模型配置全部使用原生组件。

## 构建和测试

`cd app/native-android && ./gradlew testDebugUnitTest assembleRelease`，JDK 21，Android SDK 36。
使用上一版专用 keystore 与相同 applicationId `com.diankao.assistant`。签名环境变量 ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD, ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD。密钥及个人题库不在 Git 中。
个人题库从 `app/public/study-data` 复制到生成资产目录，不打包任何 web dist。源码中无个人题库、凭据或私有 APK。
测试：原生评分、争议题、材料组不截断、文本导入；本地存在私有题库时可用旧评分引擎生成 54 套试卷评分对照样本。Desktop/web 的 Node 测试和构建独立保留。

## 2.1 云南影像主题
四张原创 AI 生成摄影级影像（昆明滇池红嘴鸥、西双版纳雨林亚洲象、元阳哈尼梯田、弥勒红砖艺术）以 WebP 本地资源打包，不作为真实实景照片或官方地标记录。全部加起来约 0.48 MB。
首页 `YunnanEditorialCover` 提供 Compose HorizontalPager、可直接触摸的四张缩略图、原生触感和透明阅读遮罩。无自动播放；减少动态效果偏好时切换直接定位。题库、复盘、个人与考情各自使用静态风物卡；作答、题干、选项和 AI 批改页面无照片背景，不改变 SQLite 数据或评分逻辑。

## 2.1.1 品牌图标
原创 AI 创作的飞翔红嘴鸥与哈尼梯田书页，表达云南地域与阅读学习。深玉绿色背景、象牙白书页和金绿梯田；Android 按六档 DPI 生成 legacy / round / adaptive 图标，前景按圆形安全区留白，XML 不重复 inset。Web/PWA 提供普通及 maskable 图标，Tauri 图标源同步更新，数据层与练习逻辑无改动。

## 2.2 原生交互优化
- 首页今日交卷题数（默认参考目标 20）与继续练习入口前置，云南风物封面缩小，保留手动切换。
- 行测材料与题面原生独立滚动分屏，可拖动比例、收起、全屏阅读；同组切题保留材料滚动状态，表格 A−/A+ 调整列宽与字号，图片可点开缩放。
- 固定底部作答操作、专项即时解析/交卷后解析、自动切题选项；整卷模拟不提前揭晓答案。答题卡可筛选未答、存疑、交卷后错题；报告显示模块正确率和耗时，并支持只复盘本次错题。
- 每题草稿采用 Compose Canvas 的归一化笔迹，根据 attemptId + qid 单独保存至既有 SQLite 通用 records 表中的 sketches 桶。笔迹含画笔、整笔擦除、撤销和确认清空；新增备份字段兼容旧备份，避免将大量笔迹塞入作答记录。作答记录增加 currentQid 以精确续练，并保存专项反馈模式。无需修改数据库结构或签名。

## 3.0 本地自适应学习教练
- CoachEngine：分考区、按原题 UID 去重、近 90 天仅纳入有效已答题；对争议题、缺答案、未答题不作能力判断。最少 8 道样本，低样本先摸底，充足样本以正确率和中位耗时排序；可用且至少 4 个样本的薄弱题型定向抽题。继续沿用保留材料题组与优先未做题逻辑。
- CoachDashboard / CoachWeek / CoachSkills：原生动态进度环、目标设置、周学习格、能力图谱与到期复习入口。学习目标、作答次数和错因来自本机 SQLite，无需联网。
- 错题间隔：最新错误次日到期，后续答对按 3/7/14/30 天；用户掌握标记优先，不擅自标为掌握。错因由本人选择，可撤销，并与错题记录联动；不推断未填写的错因。
- 练习反馈：即时解析模式底部展示答题反馈，点击定位解析，不在整卷模考中提前揭晓；可选 AI 解题教练在已揭晓答案且用户确认后发送本题文本、材料文本、自记错因与本人选择至自配 HTTPS 接口，图像不上传，AI 不参与官方估分。模型未配置或调用失败保留原解析。
- 数据契约：旧记录无需迁移，新增 wrongReasons、coachTips、subType、dailyGoal 均为可选 JSON 字段；旧备份仍可导入。
