package com.diankao.assistant.nativeui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.view.HapticFeedbackConstants
import kotlinx.coroutines.launch
import org.json.JSONObject

private data class ActivePaper(val paper:JSONObject,val attempt:JSONObject,val report:Boolean=false)
private data class Nav(val title:String,val icon:ImageVector)
private val navs=listOf(Nav("学习",Icons.Outlined.Home),Nav("题库",Icons.Outlined.LibraryBooks),Nav("复盘",Icons.Outlined.Insights),Nav("我的",Icons.Outlined.Person))
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun StudyApp(repo:StudyRepository) {
    val scope=rememberCoroutineScope()
    var nav by rememberSaveable { mutableIntStateOf(0) }
    var region by rememberSaveable { mutableStateOf("yn") }
    var subject by rememberSaveable { mutableStateOf("xingce") }
    var search by rememberSaveable { mutableStateOf("") }
    var catalog by remember { mutableStateOf(emptyList<JSONObject>()) }
    var modules by remember { mutableStateOf(emptyList<JSONObject>()) }
    var state by remember { mutableStateOf(JSONObject()) }
    var active by remember { mutableStateOf<ActivePaper?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    var topic by remember { mutableStateOf<JSONObject?>(null) }
    var count by remember { mutableIntStateOf(20) }
    var subPage by rememberSaveable { mutableStateOf("") }
    var order by remember { mutableStateOf("shuffle") }
    var years by remember { mutableStateOf("all") }
    var subType by remember { mutableStateOf("all") }
    var prioritize by remember { mutableStateOf(true) }
    var advanced by remember { mutableStateOf(false) }
    var practiceFeedback by rememberSaveable { mutableStateOf(true) }
    var autoNext by rememberSaveable { mutableStateOf(false) }
    var customExpanded by remember { mutableStateOf(false) }
    var goalOpen by remember { mutableStateOf(false) }
    var sprintOpen by rememberSaveable { mutableStateOf(false) }
    var lessonFocus by rememberSaveable{mutableStateOf("")}
    var lessonReturn by rememberSaveable{mutableStateOf("")}
    var mastery by remember{mutableStateOf<MasteryPlan?>(null)}
    LaunchedEffect(region,state){
        mastery=null
        try{mastery=repo.mastery(region,state.items("attempts"),state.items("wrong"))}
        catch(e:kotlinx.coroutines.CancellationException){throw e}
        catch(_:Exception){}
    }
    val snack=remember { SnackbarHostState() }
    suspend fun refresh() { state=repo.state() }
    fun run(block:suspend ()->Unit) {
        if(busy)return
        scope.launch {
            busy=true
            try { block() } catch(e:Exception){ snack.showSnackbar(e.message ?: "操作失败，请重试") }
            finally {busy=false}
        }
    }
    fun load()=run { catalog=repo.catalog(); modules=repo.modules(region);refresh(); error="" }
    LaunchedEffect(Unit) {
        try { catalog=repo.catalog();refresh() } catch(e:Exception){error=e.message ?: "无法初始化"}
    }
    LaunchedEffect(region) { try {modules=repo.modules(region)}catch(e:Exception){error=e.message ?: "题库读取失败"} }
    LifecycleResumeEffect(Unit) {
        scope.launch {runCatching { refresh() }}
        onPauseOrDispose {}
    }
    fun open(meta:JSONObject, attempt:JSONObject?=null, report:Boolean=false)=run {
        val p=repo.paper(meta);val a=attempt ?: repo.draft(p.text("id"));active=ActivePaper(p,a,report)
    }
    fun history(record:JSONObject)=run {
        val a=repo.attempt(record.text("id"))
        val meta=(catalog+state.items("custom")).find {it.text("id")==a.text("paperId")}
            ?: json("id" to a.text("paperId"))
        active=ActivePaper(repo.paper(meta),a,a.text("status")=="submitted")
    }
    val current=catalog.filter {it.text("province")==if(region=="yn")"云南" else "国考"}
    val attempts=state.items("attempts")
    val draft=attempts.firstOrNull{it.text("status")=="draft"}
    val submitted=attempts.filter{it.text("status")=="submitted"}
    val wrong=state.items("wrong").filter{!it.optBoolean("mastered")}
    val scopedModules=modules.filter{it.text("file").startsWith("study-data/banks/$region/")}
    val coach=remember(state,region,scopedModules){CoachEngine.plan(attempts,wrong,scopedModules,region,goal=state.optInt("dailyGoal",20))}
    val plans=state.items("sprints").filter{it.text("region")==region}
    val sprint=plans.firstOrNull{it.text("status")=="active"}
    val lastSprint=plans.firstOrNull{it.text("status")=="complete"}
    val sprintProgress=remember(sprint,attempts){sprint?.let{SprintEngine.progress(it,attempts)}}
    fun startSprintPhase()=run {
        val plan=sprint?:error("请选择冲刺时长")
        val next=sprintProgress?.next?:error("本次训练已完成")
        val phase=next.phase
        val draftStep=next.draft
        if(draftStep!=null){
            val a=repo.attempt(draftStep.text("id"))
            active=ActivePaper(repo.paper(json("id" to a.text("paperId"))),a)
        }else{
            val sprintPaper=if(phase.kind=="due"&&coach.due>0)repo.dueReview(region,phase.count) else{
                val recommendation=coach.recommended?:error("正在准备题库")
                val m=repo.modules(region).firstOrNull{it.text("id")==recommendation.id}?:error("模块暂不可用")
                val subtype=if(phase.kind=="focus")recommendation.weakestType?:"all" else "all"
                repo.topic(region,m,phase.count,TopicFilter(phase.count,"shuffle","all",subtype,true))
            }
            active=ActivePaper(sprintPaper,json("sprintId" to plan.text("id"),"sprintStep" to phase.key,
                "sprintMinutes" to phase.minutes,"practiceFeedback" to true,"autoNext" to false))
        }
        sprintOpen=false
    }
    fun startSmart()=run{
        val target=coach.recommended?:error("正在准备题库")
        val selected=repo.modules(region).firstOrNull{it.text("id")==target.id}?:error("该模块暂不可用")
        val filter=TopicFilter(coach.nextCount,"shuffle","all",target.weakestType?:"all",true)
        active=ActivePaper(repo.topic(region,selected,coach.nextCount,filter),json("practiceFeedback" to true,"autoNext" to false))
    }
    fun startDue()=run{active=ActivePaper(repo.dueReview(region),json("practiceFeedback" to true,"autoNext" to false))}
    fun openModule(id:String){
        scopedModules.firstOrNull{it.text("id")==id}?.let{topic=it;subType="all";advanced=false}
    }
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            if(active!=null) {
                val a=active!!
                key(a.paper.text("id"),a.attempt.text("id"),a.report) {
                    PracticeScreen(repo,a.paper,a.attempt,a.report,onExit={
                        active=null
                        val linked=state.items("sprints").firstOrNull{it.text("id")==a.attempt.text("sprintId")&&it.text("status")=="active"}
                        if(linked!=null){region=linked.text("region");nav=0;sprintOpen=true}
                        scope.launch {runCatching {refresh()}}
                    })
                }
            } else if (subPage.isNotEmpty()) {
                val close = { subPage=""; scope.launch {runCatching{refresh()}}; Unit }
                when(subPage){
                    "import" -> ImportPage(repo,close,close)
                    "settings" -> NativeSettingsPage(repo,close,{scope.launch{runCatching{refresh()}}})
                    "exam" -> NativeExamPage(close)
                    "affairs" -> CurrentAffairsPage(close)
                    "speed" -> SpeedLabPage(repo,close)
                    "sequence" -> SpeedLabPage(repo,close,"sequence")
                    "mind" -> MindLabPage(repo,close)
                    "mastery" -> MasteryPage(mastery,region,close,onLesson={lesson->
                        lessonFocus=lesson.id;lessonReturn="mastery";subPage="lessons"
                    },onPractice={node,guided->
                        run{active=ActivePaper(repo.lessonPaper(region,node.lesson,node.dueWrongUids,precise=!guided),json("practiceFeedback" to true,"autoNext" to false,"stepCoach" to guided))}
                    })
                    "lessons" -> LessonPage(repo,region,{subPage=lessonReturn;lessonFocus="";lessonReturn="";scope.launch{runCatching{refresh()}}},lessonFocus){lesson->
                        run {active=ActivePaper(repo.lessonPaper(region,lesson),json("practiceFeedback" to true,"autoNext" to false,"stepCoach" to true))}
                    }
                    "wrong" -> NativeWrongPage(state.items("wrong"),repo,close,{scope.launch{runCatching{refresh()}}},{field->
                        run {val p=repo.wrong(field);subPage="";active=ActivePaper(p,JSONObject())}
                    })
                }
            } else {
                Scaffold(containerColor=MaterialTheme.colorScheme.background,
                    contentWindowInsets=WindowInsets(0,0,0,0),
                    snackbarHost={GlassSnackbarHost(snack)},
                    bottomBar={
                        MotionNavigationBar(navs.map{it.title to it.icon},nav,onSelected={idx->nav=idx;if(idx==2)scope.launch{runCatching{refresh()}}})
                    }) { pad ->
                    Column(Modifier.fillMaxSize().padding(pad)) {
                        Row(Modifier.fillMaxWidth().padding(horizontal=19.dp,vertical=10.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(if(nav==0)"滇考小助手" else navs[nav].title,fontSize=26.sp,fontWeight=FontWeight.Bold)
                                Text(when(nav){0->"一点一滴，向云南出发";1->"历年真题 · 离线练习";2->"把每一次练习变成进步";else->"个人学习空间"},
                                    color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=12.sp)
                            }
                            IconButton(onClick={nav=3}) {Icon(Icons.Outlined.AccountCircle,"我的",Modifier.size(28.dp))}
                        }
                        if(busy) StatusDots("正在准备学习数据",true,Modifier.padding(horizontal=19.dp,vertical=6.dp))
                        if(error.isNotBlank()) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Text(error,Modifier.weight(1f),color=MaterialTheme.colorScheme.error,fontSize=13.sp)
                            TextButton(onClick={load()}){Text("重试")}
                        }
                        AnimatedContent(targetState=nav,transitionSpec={fadeIn(tween(130)) togetherWith fadeOut(tween(100))},label="tab") { page->
                            when(page){
                                0->LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                                    item {CoachDashboard(coach,region,draft!=null,draft?.text("paperTitle").orEmpty(),busy,
                                        onGoal={goalOpen=true},onContinue={draft?.let{history(it)}},onTraining={startSmart()},onReview={startDue()},onRegion={region=it})}
                                    item {SprintCard(sprint,sprintProgress,onOpen={sprintOpen=true})}
                                    item {SpeedLabCard(repo,onOpen={subPage="speed"})}
                                    item {SequenceLabCard(onOpen={subPage="sequence"})}
                                    item {MindLabCard(onOpen={subPage="mind"})}
                                    item {MasteryCard(mastery,onOpen={subPage="mastery"})}
                                    item {LearnCard(onOpen={lessonFocus="";lessonReturn="";subPage="lessons"})}
                                    item {CurrentAffairsCard(onOpen={subPage="affairs"})}
                                    item {CoachWeek(coach)}
                                    item {
                                        StudyCoverCard("日日有所得","保持节奏，专注当下") {
                                            Hairline()
                                            Row(Modifier.padding(13.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                                Metric("试卷",catalog.size.toString(),Modifier.weight(1f))
                                                Metric("已交卷",submitted.size.toString(),Modifier.weight(1f))
                                                Metric("待复盘",wrong.size.toString(),Modifier.weight(1f))
                                            }
                                        }
                                    }
                                    item {
                                        SectionLabel("专项训练")
                                        CardGroup {
                                            scopedModules.chunked(2).forEachIndexed {idx,pair->
                                                Row(Modifier.fillMaxWidth()) {
                                                    pair.forEach{m->
                                                        val icon=when(m.text("id")){"sec1"->Icons.Outlined.Flag;"sec2"->Icons.Outlined.Lightbulb;"sec3"->Icons.Outlined.FormatQuote;"sec4"->Icons.Outlined.Calculate;"sec5"->Icons.Outlined.Extension;else->Icons.Outlined.BarChart}
                                                        Column(Modifier.weight(1f).clickable{subType="all";advanced=false;topic=m}.padding(16.dp)){
                                                            Icon(icon,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.secondary)
                                                            Spacer(Modifier.height(9.dp))
                                                            Text(m.text("name"),fontWeight=FontWeight.Medium,fontSize=15.sp)
                                                            val stat=coach.modules.firstOrNull{it.id==m.text("id")}
                                                            Text(stat?.percent?.let{"$it% · ${stat.status}"}?:m.optInt("totalQuestions").toString()+" 题 · 待摸底",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                    if(pair.size==1)Spacer(Modifier.weight(1f))
                                                }
                                                if(idx<((scopedModules.size+1)/2)-1) Hairline()
                                            }
                                        }
                                    }
                                    item {
                                        SectionLabel("整套真题")
                                        CardGroup {
                                            RowCell("行测真题",current.count{it.text("subject")=="xingce"}.toString()+" 套 · 模拟考试",Icons.Outlined.Assignment){subject="xingce";nav=1}
                                            Hairline()
                                            RowCell("申论真题",current.count{it.text("subject")=="shenlun"}.toString()+" 套 · 材料与作答",Icons.Outlined.EditNote){subject="shenlun";nav=1}
                                        }
                                    }
                                }
                                1->Column(Modifier.fillMaxSize().padding(horizontal=16.dp)) {
                                    RegionTabs(region){region=it}
                                    Spacer(Modifier.height(10.dp))
                                    GlassSegmentedTabs(listOf("行测","申论"),if(subject=="xingce")0 else 1,{subject=if(it==0)"xingce" else "shenlun"})
                                    MotionSearchField(search,{search=it},Modifier.padding(vertical=10.dp))
                                    val results=current.filter{it.text("subject")==subject && (search.isBlank() ||
                                        (it.text("title")+it.text("year")+it.text("examType")).contains(search,true))}
                                        .sortedByDescending{it.optInt("year")}
                                    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)) {
                                        if(region=="yn"&&search.isBlank())item {
                                            YunnanSceneStrip(YunnanScene.MILE,"云岭真题库","弥勒 · 红砖艺术  /  云南省考")
                                        }
                                        item {
                                            val availableYears=current.filter{it.text("subject")==subject}.map{it.optInt("year")}.toSet()
                                            val missing=(2008..2026).filter{it !in availableYears}
                                            SectionLabel(results.size.toString()+" 套 · "+availableYears.size+"/19 年 · 整理／回忆版")
                                            if(missing.isNotEmpty())Text("暂缺："+missing.joinToString("、"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                        items(results,key={it.text("id")}){m->
                                            CardGroup {
                                                RowCell(m.text("shortTitle").ifBlank{m.text("title")},
                                                    "${m.optInt("questionCount")} 题  ·  ${m.optInt("durationMinutes")} 分钟  ·  ${m.text("examType")}",
                                                    if(subject=="xingce")Icons.Outlined.Assignment else Icons.Outlined.EditNote){open(m)}
                                                if(m.text("title").contains("联考参考")) Text("联考参考（含云南）",Modifier.padding(start=16.dp,bottom=10.dp),fontSize=12.sp,color=MaterialTheme.colorScheme.error)
                                            }
                                        }
                                        if(results.isEmpty())item{EmptyText("没有符合条件的试卷")}
                                        if(state.items("custom").isNotEmpty())item {
                                            FoldPanel("我的导入",state.items("custom").size.toString()+" 套自导试卷",customExpanded,{customExpanded=it}) {
                                                state.items("custom").filter{it.text("subject")==subject}.forEach{m->RowCell(m.text("title"),"自导试卷",Icons.Outlined.Folder){open(m)}}
                                            }
                                        }
                                    }
                                }
                                2->LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                                    item {RegionTabs(region){region=it}}
                                    item {SpeedLabCard(repo,onOpen={subPage="speed"})}
                                    item {SequenceLabCard(onOpen={subPage="sequence"})}
                                    item {MindLabCard(onOpen={subPage="mind"})}
                                    item {MasteryCard(mastery,onOpen={subPage="mastery"})}
                                    item {LearnCard(onOpen={lessonFocus="";lessonReturn="";subPage="lessons"})}
                                    item {CurrentAffairsCard(onOpen={subPage="affairs"})}
                                    item {CoachWeek(coach)}
                                    item {CoachSkills(coach,onModule={openModule(it)})}
                                    item {YunnanSceneStrip(YunnanScene.YUANYANG,"积跬步，至千里","红河 · 元阳哈尼梯田")}
                                    item {
                                        SectionLabel("错题巩固")
                                        CardGroup {
                                            RowCell("智能复习","本考区 ${coach.due} 题到期 · 间隔复习",Icons.Outlined.CalendarToday) {
                                                if(coach.due==0)scope.launch{snack.showSnackbar("暂无到期错题；也可随时打开错题本")}
                                                else startDue()
                                            }
                                            Hairline()
                                            RowCell("错题重刷","待巩固 ${wrong.size} 题",Icons.Outlined.Replay) {
                                                if(wrong.isEmpty()) scope.launch{snack.showSnackbar("暂无待巩固的错题")}
                                                else run {val p=repo.wrong();active=ActivePaper(p,JSONObject())}
                                            }
                                            Hairline();RowCell("错题本","按模块筛选 · 查看解析 · 掌握标记",Icons.Outlined.Insights){subPage="wrong"}
                                        }
                                    }
                                    if(submitted.isNotEmpty())item {
                                        SectionLabel("近期表现")
                                        CardGroup {Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                                            submitted.filter{!it.isNull("totalScore")}.take(5).forEach {r->
                                                Text(r.text("paperTitle"),fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
                                                Row(verticalAlignment=Alignment.CenterVertically){StudyProgress((r.optDouble("totalScore",0.0)/100).toFloat(),Modifier.weight(1f));Text(String.format("%.1f",r.optDouble("totalScore",0.0)),Modifier.padding(start=9.dp),fontSize=13.sp)}
                                            }
                                        }}
                                    }
                                    item {SectionLabel("最近作答")}
                                    if(attempts.isEmpty())item{EmptyText("完成一套试卷后，记录会出现在这里")}
                                    items(attempts,key={it.text("id")}){a->
                                        CardGroup{RowCell(a.text("paperTitle"),
                                            if(a.text("status")=="draft")"未完成 · 继续作答" else "已交卷 · "+(if(a.isNull("totalScore"))"查看作答" else "${String.format("%.1f",a.optDouble("totalScore"))} 参考分"),
                                            if(a.text("status")=="draft")Icons.Outlined.PlayCircle else Icons.Outlined.CheckCircle){history(a)}}
                                    }
                                }
                                else->LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                                    item {YunnanSceneStrip(YunnanScene.BANNA,"云岭自习室","西双版纳 · 雨林与亚洲象")}
                                    item {
                                        SectionLabel("学习管理")
                                        CardGroup{
                                            RowCell("导入试卷","JSON / TXT / Markdown · 文件选择器",Icons.Outlined.FolderOpen){subPage="import"}
                                            Hairline();RowCell("备考信息","云南历史考试合格线参考",Icons.Outlined.Info){subPage="exam"}
                                            Hairline();RowCell("设置、备份及 AI 批改","原生备份合并 · HTTPS 模型",Icons.Outlined.Settings){subPage="settings"}
                                        }
                                    }
                                    item {
                                        SectionLabel("关于")
                                        CardGroup{
                                            Text("个人学习版 · 4.0.0\n本地学习数据；第三方题库不公开分发。\n答案为整理版参考，非官方评分。\n云南风物影像为 AI 创作，非实景照片。",Modifier.padding(16.dp),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=20.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if(sprintOpen&&active==null)SprintSheet(sprint,sprintProgress,lastSprint,coach,busy,
        onDismiss={sprintOpen=false},
        onCreate={minutes->run{repo.startSprint(region,minutes);refresh()}},
        onStart={startSprintPhase()},
        onFinish={sprint?.let{p->run{repo.finishSprint(p.text("id"));refresh();snack.showSnackbar("冲刺总结已保存")}}},
        onEnd={sprint?.let{p->run{repo.endSprint(p.text("id"));refresh()}}})
    if(goalOpen)ModalBottomSheet(onDismissRequest={goalOpen=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface){
        Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Text("每日行测目标",fontSize=24.sp,fontWeight=FontWeight.Bold)
            Text("按已交卷有效作答题数记录学习节奏。目标可以随时调整。",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            GlassSegmentedTabs(listOf("10题","20题","30题","50题"),listOf(10,20,30,50).indexOf(coach.dailyGoal).coerceAtLeast(1),{i->
                val value=listOf(10,20,30,50)[i];goalOpen=false;run{repo.saveSettings(json("ui" to json("dailyGoal" to value)));refresh()}
            })
            Spacer(Modifier.height(14.dp))
        }
    }
    topic?.let { m->
        ModalBottomSheet(onDismissRequest={topic=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().heightIn(max=620.dp).verticalScroll(rememberScrollState()).padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Text(m.text("name"),fontSize=24.sp,fontWeight=FontWeight.Bold)
                Text("保留材料题组 · 训练记录自动存储",color=MaterialTheme.colorScheme.onSurfaceVariant)
                GlassSegmentedTabs(listOf("10题","20题","30题"),listOf(10,20,30).indexOf(count).coerceAtLeast(0),{count=listOf(10,20,30)[it]})
                Text("作答方式",fontWeight=FontWeight.Medium,fontSize=14.sp)
                GlassSegmentedTabs(listOf("即时解析","交卷后解析"),if(practiceFeedback)0 else 1,{practiceFeedback=it==0})
                Row(verticalAlignment=Alignment.CenterVertically){
                    Column(Modifier.weight(1f)){Text("答题后自动切题");Text(if(practiceFeedback)"答对自动下一题，错题停留解析" else "选择答案后自动下一题",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    Switch(autoNext,{autoNext=it})
                }
                FoldPanel("高级筛选","年份、题型与抽题顺序",advanced,{advanced=it}) {
                    Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        GlassSegmentedTabs(listOf("乱序","最新","顺序"),listOf("shuffle","newest","sequential").indexOf(order).coerceAtLeast(0),{order=listOf("shuffle","newest","sequential")[it]})
                        GlassSegmentedTabs(listOf("全部年份","近5年","近3年"),listOf("all","5","3").indexOf(years).coerceAtLeast(0),{years=listOf("all","5","3")[it]})
                        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                            Pill("全部题型",subType=="all",{subType="all"})
                            m.items("subTypes").forEach{v->val n=v.text("name");Pill(n,subType==n,{subType=n})}
                        }
                        Row(verticalAlignment=Alignment.CenterVertically){Text("优先未做题",Modifier.weight(1f));Switch(prioritize,{prioritize=it})}
                    }
                }
                InkButton("开始训练",Modifier.fillMaxWidth(),!busy){topic=null;run {active=ActivePaper(repo.topic(region,m,count,TopicFilter(count,order,years,subType,prioritize)),json("practiceFeedback" to practiceFeedback,"autoNext" to autoNext))}}
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable private fun RegionTabs(region:String,set:(String)->Unit) {
    GlassSegmentedTabs(listOf("云南省考","国家公务员"),if(region=="yn")0 else 1,{set(if(it==0)"yn" else "national")})
}
@Composable private fun Metric(label:String,value:String,modifier:Modifier) {
    Column(modifier) {Text(value,fontSize=25.sp,fontWeight=FontWeight.SemiBold);Text(label,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
}
@Composable internal fun RowCell(title:String,subtitle:String,icon:ImageVector,onClick:()->Unit) {
    val view=LocalView.current
    Row(Modifier.fillMaxWidth().clickable{view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);onClick()}.padding(15.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) {
            Icon(icon,null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f)) {
            Text(title,fontSize=15.sp,fontWeight=FontWeight.Medium,maxLines=2,overflow=TextOverflow.Ellipsis)
            if(subtitle.isNotBlank()) Text(subtitle,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Icon(Icons.Outlined.ChevronRight,null,Modifier.size(18.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable private fun EmptyText(text:String) {
    Box(Modifier.fillMaxWidth().padding(30.dp),contentAlignment=Alignment.Center){
        Text(text,fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
