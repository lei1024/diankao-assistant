<div align="center">
  <img src="app/public/icons/icon-192.png" alt="滇考小助手" width="96" />

  <h1>滇考小助手</h1>

  <p>山水之间，日日有所得。</p>
  <p>面向云南省考与国考的个人离线备考工具</p>
  <p><strong>Android 7.0.0</strong> · Kotlin / Jetpack Compose · SQLite · 云南风物主题</p>

  <a href="#界面预览">界面预览</a> ·
  <a href="#核心功能">核心功能</a> ·
  <a href="#题库覆盖">题库覆盖</a> ·
  <a href="#本地构建">本地构建</a> ·
  <a href="#技术架构">技术架构</a>
</div>

---

## 项目简介

滇考小助手专注于云南省考和国家公务员考试的行测、申论练习，把整卷模考、专项训练、错题复盘和学习记录集中在一个离线优先的应用中。

Android 客户端从 2.0 起使用独立的 Kotlin、Jetpack Compose 和 SQLite 实现，不再使用 Capacitor 或 React 渲染界面。2.1 新增云南风物主题，以滇池红嘴鸥、西双版纳亚洲象、元阳哈尼梯田和弥勒红砖艺术为灵感，提供摄影级原创影像和手动切换交互。2.1.1 统一推出“梯田书页 + 红嘴鸥”立体珐琅质感品牌图标，支持 Android 自适应启动图标，并同步 Web/PWA 和桌面图标源。2.2 重做刷题动线：今日练习优先、材料与题目可拖动分屏、每题手写草稿、专项即时解析以及错题筛选复盘。3.0 引入本地智能备考教练：基于实际作答的分模块诊断、学习路线、间隔复习与错因建议，并提供主动授权的 BYOK AI 解题辅导。4.0 将学习闭环扩展为可中断续练的 15/25/45 分钟智能冲刺：热身、根据新作答自适应专项、保存总结；增加作答信心、无答案思路提示、信心校准报告及参考倒计时。5.0 增加六大模块 29 节原创图解考点、自测与真题关联，以及每日时政、申论素材和闭眼回忆。6.0 以考点能力证据为核心，新增长期知识图谱、五步解题教练、到期与薄弱考点推荐；增加估算误差演示、11种可折叠六面体展开图及数量关系动态时间轴。7.0 新增独立原生速算训练：40类原创随机题、基础运算/技巧/资料分析专项、定量/限时、可切换键盘和个位优先输入、错题复练与本机训练档案；补齐一表多算、资料图表实战、10类数字推理与10种独立思维训练。

## 界面预览

<div align="center">
  <img src="docs/screenshots/android-v700-speed.png" alt="7.0 原生速算键盘" width="190" />
  <img src="docs/screenshots/android-v700-data.png" alt="7.0 一表通算实战选择" width="190" />
  <img src="docs/screenshots/android-v700-sequence.png" alt="7.0 数字推理" width="190" />
  <img src="docs/screenshots/android-v700-mind.png" alt="7.0 舒尔特方格" width="190" />
  <img src="docs/screenshots/android-v700-summary.png" alt="7.0 速算训练复盘" width="190" />
</div>

<div align="center">
  <img src="docs/screenshots/android-v600-mastery.png" alt="6.0 六维考点热力图" width="235" />
  <img src="docs/screenshots/android-v600-stages.png" alt="6.0 独立能力证据和自评卡点" width="235" />
  <img src="docs/screenshots/android-v600-estimate.png" alt="6.0 估算误差交互" width="235" />
  <img src="docs/screenshots/android-v600-cube.png" alt="6.0 多种六面体折叠" width="235" />
</div>

<div align="center">
  <img src="docs/screenshots/android-v500-growth.png" alt="5.0 资料分析互动公式实验室" width="250" />
  <img src="docs/screenshots/android-v500-cube.png" alt="5.0 六面体三维折叠" width="250" />
  <img src="docs/screenshots/android-v500-affairs.png" alt="5.0 时政申论知识卡片" width="250" />
</div>

<div align="center">
  <img src="docs/screenshots/android-v400-sprint-plan.png" alt="4.0 自适应冲刺计划" width="280" />
  <img src="docs/screenshots/android-v400-sprint-summary.png" alt="4.0 冲刺总结和信心校准" width="280" />
</div>

<div align="center">
  <img src="docs/screenshots/android-v300-coach-home.png" alt="3.0 智能教练首页" width="250" />
  <img src="docs/screenshots/android-v300-coach-dark.png" alt="3.0 深色教练首页" width="250" />
  <img src="docs/screenshots/android-v300-coach-skills.png" alt="3.0 学习热力图与能力图谱" width="250" />
</div>

<div align="center">
  <img src="docs/screenshots/android-v220-home.png" alt="浅色首页：昆明滇池红嘴鸥" width="250" />
  <img src="docs/screenshots/android-banna-light.png" alt="风物切换：西双版纳亚洲象" width="250" />
  <img src="docs/screenshots/android-mile-dark.png" alt="深色首页：弥勒红砖艺术" width="250" />
</div>

<div align="center">
  <img src="docs/screenshots/android-paper-library.png" alt="云南真题题库" width="250" />
  <img src="docs/screenshots/android-review.png" alt="学习复盘与错题本" width="250" />
  <img src="docs/screenshots/android-profile.png" alt="个人学习管理" width="250" />
</div>

> 首行来自 Android 7.0.0（原创训练题与测试记录），随后为 Android 6.0.0、5.0.0、4.0.0、3.0.0，最后两行保留 2.2.0 / 2.1.0 测试模拟器的云南风物与题库预览，统计数字为测试记录。云南风物影像为 AI 创作，并非实际景区摄影。

## 核心功能

| 功能 | 说明 |
| --- | --- |
| 知识实验室 | 30 节原创微课，互动公式、可自由旋转和折叠的六面体（11种有效形态）、三视图、估算误差上下界、数量关系动态时间轴；原创自测、云南/国考题库按标签与题干匹配、答题解析反向链接 |
| 每日时政 | 公开权威来源定时采集、精选解读与申论素材、收藏和闭眼回忆；首次内置、联网更新、离线缓存，事实和分析分开 |
| 速算训练 | 40类离线随机题，5/10/15/20/25/30/50或1–100题自定义或30秒/1/3/5分钟，三档难度、自定义组合、正序/倒序/乱序键盘、整数从个位输入；正确自动切题、错题反馈、暂停续练、历史和同配置个人基线 |
| 数字推理与思维训练 | 10类原创数列、舒尔特/滚动舒尔特、文字找茬、数独、猜数字、24点、瞬间记忆、闪电心算、斯特鲁普、图形旋转；单独记录，不混入速算或真题成绩 |
| 个人知识图谱 | 按稳定真题 UID 和精确关联统计近90天独立作答，六模块可点击热力图、正确率、速度、信心、真实卡点、自适应今日推荐、到期考点训练 |
| 五步解题教练 | 识别题型→提取条件→选择方法→推演计算→校验答案，自评及按需无答案引导，草稿保存恢复；辅助痕迹不计独立能力、模考不提前提示 |
| 智能冲刺 | 15 / 25 / 45 分钟学习预算，两段训练和复盘；分阶段提交、退出续练、总结保存；题组完整优先 |
| 信心校准 | 可选有把握 / 犹豫 / 猜测，逐步本地提示不揭晓答案；提示题不计独立能力、猜测答对仍进入待巩固 |
| 智能学习教练 | 分考区推荐适合当前进度的模块、优先未做题、可调整每日目标、7 日热力图、有效样本不足则先摸底 |
| 间隔复习 | 新错题次日复习，连续答对后按 3/7/14/30 天间隔复习；自记错因及针对性检查建议 |
| 省考 / 国考题库 | 分区浏览行测与申论，按年份和试卷类型搜索，明确标记资料覆盖缺口 |
| 整卷练习 | 逐题作答、计时、存疑标记、答题卡、材料分屏、配图与表格放大、每题手写草稿、精确恢复作答位置 |
| 行测专项 | 政治理论、常识判断、言语理解、数量关系、判断推理、资料分析；支持年份、题型、顺序和优先未做题筛选；即时解析 / 交卷后解析，可选自动切题 |
| 学习复盘 | 参考估分、模块正确率与耗时、薄弱项、错题筛选复盘、错题重刷和历史记录 |
| 申论练习 | 原生材料阅读、段落标记、文字作答、参考答案、自评与可选 BYOK AI 批改 |
| 自定义试卷 | 原生文件选择与入库预览，支持结构化 JSON、TXT、Markdown；PDF 可复制文本导入，不是 PDF 阅读器 |
| 学习数据 | SQLite 本地保存，支持 JSON 备份与合并恢复，默认不导出 API Key |
| 云南考情 | 2026 年官方笔试合格线的历史参考，不将合格线当成岗位进面分 |
| 云南风物 | 四景手动轮播、缩略图切换、浅色 / 深色主题，保留原生弹性反馈与无障碍选择语义 |

基础刷题和推荐无需网络；教练诊断使用近90天最新的独立有效题目作答（不计争议、缺参考答案或使用提示的题），最少8道样本才做模块判断。可选 AI 解题与申论批改仅在用户主动确认时使用自己配置的 HTTPS 模型接口（OpenAI Compatible / Gemini）；行测 AI 仅发送本题、材料文本、参考解析、用户选择与自记错因，不上传图片，反馈非官方。

## 知识实验室与每日时政

图解课参考[陈怀安资料分析公开课程目录](https://www.bilibili.com/list/500971120?bvid=BV1RmKJ6YE1Q&oid=116934595051653)、[陈怀安判断推理](https://www.bilibili.com/video/BV11n8R6GEjR/)、[公考齐麟数量关系](https://www.bilibili.com/video/BV1wu4y187Tn/)及[郭文言语理解](https://www.bilibili.com/video/BV13G4y1W7bV/)的教学主题，图形、公式模型和练习为本项目原创组织，不是课程转录。相关真题按已有题型标签与题干关键词匹配，题型可能重叠，不能等同于专家逐题标注。选择云南或国考后，进入相应题库。

[每日时政采集工作流](https://github.com/lei1024/diankao-assistant/actions/workflows/current-affairs.yml)使用 GitHub 标准 Linux Runner，计划北京时间每日 06:17（执行可能延后），只采集公开来源的标题、发布日期、链接，分类生成学习提示，不保存文章正文。自动线索与精选解读区分显示，每条可追溯原文；独立的 [current-affairs 分支](https://github.com/lei1024/diankao-assistant/tree/current-affairs)仅存公共时政数据，不包含个人题库、学习记录或凭据。精选编辑另行更新；网络或站点失败保留缓存并展示更新状态，不虚构内容。应用打开首页/时政页时尝试通过 GitHub Raw、GitHub API 或 jsDelivr 备用路径同步，也可手动刷新；无需模型 API Key。自动采集不是预测命题或人工核验全文的承诺。

## 7.0 速算手感训练

- 基础口算覆盖两位/三位数加减、凑整百、多个数相加、混合运算、乘法及整数除法；速算技巧包含乘11/15、乘除5/25/125、估算、百化分与分数比较；资料专项覆盖基期、增长量、增速、现期与基期比重、平均量、年均及隔年增长率、增量比较、基期差/比较、混合增长率、百化分计算、一表通算等，支持公式填空、图表填空与四选一实战形式。同张原创模拟统计表连续5问。
- 题目通过独立的可测试随机算术引擎生成，不复制第三方小程序题库或界面。整数/规定小数位按数值判分，标明“估算”的题目按明确的相对误差≤3%判断；比较题允许相等。
- 独立 SQLite 训练会话保存种子、当前进度、输入及每题耗时，前台计时，暂停和切到后台不计时；正确自动切题，错题与跳过显示参考结果。支持同题型、同难度、同模式和题量/时限的90%以上正确率完整训练个人基线比较，错题复练不计新题最佳。
- 训练数据只用于计算手感，不计入真题作答数量、分数或考点掌握证据；随 JSON 备份导入/导出。本模块不调用外部模型，不需要网络与模型额度。数字推理独立提供基础、多级、幂次、递推、因数、分数、数位分组、交替、数字阵列、周期规律训练；十种思维游戏单独保存用时与结果。数独逐格验算唯一解，24点使用精确有理数，图形旋转严格排除镜像。小游戏表现不等同于考试能力或认知测评。
- 交互参考微信公开展示的“行测小助手”（网友红领巾）基础计算训练分类与键盘选择，以及用户提供的资料分析、数字推理和思维训练截图；原创实现，并补充精准判分、局部错题复盘与趋势。

## 6.0 学习证据与复习逻辑

- 每个考点保留两个关联集合：可用于学习的题型/关键词匹配题，和更严格的可诊断真题子集。通用估算、平面图形等宽泛关联不会被自动判定为掌握；可诊断题源不足5道也仅提示学习和复习。
- 对有足够题源的考点，统计近90天独立作答的稳定 UID；争议、缺参考答案、提示作答不作为独立证据，同一题24小时内复做仅记学习进展。至少5道独立样本才形成初步判断，至少8道且有3条计时样本才可能标为相对熟练（仍非官方能力评估）。
- 逐步解题自评与卡点不等同于答案判定。提示后完成某一步仍保留曾卡住的记录；辅助题参考得分本身不变。已有草稿和备份通过 JSON 字段兼容保存步骤。
- 图谱优先安排到期错题关联考点、已有证据的失分考点、未摸底考点；独立验证优先严格匹配题，相关到期错题优先保留材料分组。速度阈值、复习间隔仅是本地学习建议，并非考试官方标准。
- 11种六面体展开图通过枚举35种自由六连方、验证六个面法向和折叠中心生成；估算实验展示正数比值舍入上下界及最近选项中点的关系。样例和图形均为原创。

## 题库覆盖

以下为 **已导入并进行结构验收的个人学习题库**（2008—2026 年范围），不是 GitHub 仓库内公开附带的数据。

| 考区 | 科目 | 试卷 | 可用题量 | 年份覆盖 |
| --- | --- | ---: | ---: | --- |
| 云南省考 | 行测 | 18 | 2,091 | 18 / 19 年，缺 2010 |
| 云南省考 | 申论 | 23 | 91 道大题 | 16 / 19 年，缺 2008、2009、2026 |
| 国考 | 行测 | 36 | 4,785 | 19 / 19 年 |
| 国考 | 申论 | 43 | 211 道大题 | 19 / 19 年 |
| 合计 |  | **120** | **6,876 道行测 + 302 道申论** |  |

云南 2011—2013 年行测中有联考参考资料，未独立确认是云南同年完整原卷；部分早期申论也为联考参考。题库包含整理版、回忆版与不同卷别，存在重合或缺题的可能，**不代表每年每个卷别完整收录**。缺少参考答案的题目不判定正误，参考答案与估分非官方认证。

个人数据目录：`app/public/study-data/`（Git 忽略）。仓库不公开分发新增第三方试卷、个人题库、带个人题库的安装包或签名凭据。无本地内置题库时，可通过应用导入自行获权使用的试卷。

## 本地构建

### Android 原生客户端（推荐）

要求：JDK 21、Android SDK 36、Gradle Wrapper（随仓库提供）。支持 Android 6.0（API 23）及以上。

```bash
git clone https://github.com/lei1024/diankao-assistant.git
cd diankao-assistant/app/native-android
./gradlew testDebugUnitTest assembleDebug
```

Debug APK 位于 `app/native-android/build/outputs/apk/debug/`，发行包位于 `app/native-android/build/outputs/apk/release/`。

若需发行签名版，请用自己的签名证书，并从环境变量或安全的本地配置提供以下参数，再执行 `./gradlew assembleRelease`：

- `ANDROID_KEYSTORE_PATH`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

已有个人版的用户应使用同一签名证书覆盖安装，不要卸载旧版，以保留学习数据。

### 导入个人题库（可选）

在确认拥有个人学习使用权限的前提下，将适配的源资料仓库下载至本地，与本项目分开存放，然后导入：

```bash
# 在项目根目录执行
python3 scripts/import_gwy.py --repo /path/to/gwy-zhenti --out app/public/study-data
# 如已手动补充经授权的标准 JSON 试卷，重建区域索引
python3 scripts/reindex_study_data.py --root app/public/study-data
```

导入器保留题源、原题号、材料关联和缺题审计；构建 Android 时会将本地 `study-data` 复制进个人 APK。上表中的完整个人学习包还包含经核验的补充资料，运行基础导入器并不保证得到相同数量。

### Web / 桌面客户端

原有 React / Vite 与 Tauri 桌面端独立维护，Android 不依赖它们，也不会打包旧网页资源。Android 2.1 的界面和动效目前以原生客户端为准。

```bash
cd app
npm ci
npm test
npm run dev       # Web 开发
npm run build     # Web 构建
npm run tauri:build  # 已配置 Rust / Tauri 工具链时构建桌面端
```

## 技术架构

```text
app/native-android/
├── src/main/java/.../nativeui/
│   ├── StudyApp.kt          # 原生页面导航与学习流程
│   ├── PracticeScreen.kt    # 行测 / 申论答题、报告、材料
│   ├── StudyRepository.kt  # SQLite 仓储、草稿、备份与错题
│   ├── StudyDomain.kt      # 原生评分、组卷和题目 UID
│   ├── NativeExtras.kt     # 导入、设置、错题本、考情页
│   ├── NativeServices.kt   # 本地导入与可选 HTTPS AI 服务
│   ├── LeiBoxMotion.kt     # 原生交互动效
│   └── YunnanVisuals.kt    # 云南风物影像与原生轮播
└── src/main/res/drawable-nodpi/  # 离线 WebP 影像资源
```

- **Android**：Kotlin 2.2、Jetpack Compose、Material 3、SQLite、AGP 8.12。
- **数据**：本地题库 JSON + SQLite 学习记录，交卷和错题归档在事务内同步写入。
- **升级**：首次从旧版覆盖安装时，使用一次性、不可见且禁止联网的 IndexedDB 迁移读取器，迁移完成后销毁；正常启动与所有页面均不依赖 WebView。
- **设计**：参考 Alma 的原生设计方式及 [LeiBox](https://leibox.pantoria.cn/) 组件与动效，按 Compose 重写，而非嵌入 Web 组件。风物影像以 WebP 本地打包，不自动播放，也不遮挡答题内容。

更多细节：[原生架构与升级说明](docs/android-native.md) · [LeiBox 组件映射](docs/leibox-native.md)。

## 验证记录

- Android 2.1 本地签名构建与原生单元测试通过。
- 使用可用的 54 套行测资料对照原先评分引擎，评分、正确数、错误数和未作答数一致。
- 独立 Android API 35 模拟器验证旧版覆盖升级、历史记录迁移、题库导入、草稿恢复、交卷及错题归档。
- 2.1 模拟器验证四景切换、横向滑动、深色主题及各学习页面；尚未覆盖所有真实机型。

## 致谢与使用边界

本项目基于 [1Mengjin/minkao-assistant](https://github.com/1mengjin/minkao-assistant) 进行个人学习改造，保留原作者出处和感谢。原仓库未明确声明通用软件再分发许可证，本 fork 不代表获得原项目或第三方题库的独立再分发授权。

题目、参考解析及相关素材权利归各自权利人；请仅在获得相应许可的范围内用于学习和研究，不公开分发题库或未经授权的安装包。云南风物影像为原创 AI 视觉素材，仅用于本项目界面演示。
