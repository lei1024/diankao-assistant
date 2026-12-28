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
@Composable internal fun StudyApp(repo:StudyRepository,refreshToken:Int,showLegacy:()->Unit) {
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
    LaunchedEffect(refreshToken) {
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
    fun legacy(tab:String,paperId:String="")=run {repo.legacy(tab,paperId); active=null;showLegacy()}
    val current=catalog.filter {it.text("province")==if(region=="yn")"云南" else "国考"}
    val attempts=state.items("attempts")
    val draft=attempts.firstOrNull{it.text("status")=="draft"}
    val submitted=attempts.filter{it.text("status")=="submitted"}
    val wrong=state.items("wrong").filter{!it.optBoolean("mastered")}
    Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
        Box(Modifier.fillMaxSize().safeDrawingPadding()) {
            if(active!=null) {
                val a=active!!
                key(a.paper.text("id"),a.attempt.text("id"),a.report) {
                    PracticeScreen(repo,a.paper,a.attempt,a.report,onExit={
                        active=null;scope.launch {runCatching {refresh()}}
                    },onLegacy={legacy("practice",a.paper.text("id"))})
                }
            } else {
                Scaffold(containerColor=MaterialTheme.colorScheme.background,
                    contentWindowInsets=WindowInsets(0,0,0,0),
                    snackbarHost={SnackbarHost(snack)},
                    bottomBar={
                        Surface(color=MaterialTheme.colorScheme.surface) {
                            Column {
                                HorizontalDivider(color=MaterialTheme.colorScheme.outline,thickness=.75.dp)
                                Row(Modifier.fillMaxWidth().padding(horizontal=9.dp,vertical=6.dp),
                                    horizontalArrangement=Arrangement.SpaceAround) {
                                    val view=LocalView.current
                                    navs.forEachIndexed{idx,item->
                                        Column(Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).clickable {
                                            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);nav=idx
                                            if(idx==2) scope.launch {runCatching{refresh()}}
                                        }.padding(vertical=5.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                                            Box(Modifier.size(width=50.dp,height=30.dp).clip(RoundedCornerShape(13.dp))
                                                .background(if(nav==idx)MaterialTheme.colorScheme.surfaceVariant else Color.Transparent),contentAlignment=Alignment.Center) {
                                                Icon(item.icon,item.title,Modifier.size(22.dp),tint=if(nav==idx)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Text(item.title,fontSize=11.sp,fontWeight=if(nav==idx)FontWeight.SemiBold else FontWeight.Normal,
                                                color=MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }
                            }
                        }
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
                        if(busy) LinearProgressIndicator(Modifier.fillMaxWidth().height(2.dp))
                        if(error.isNotBlank()) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            Text(error,Modifier.weight(1f),color=MaterialTheme.colorScheme.error,fontSize=13.sp)
                            TextButton(onClick={load()}){Text("重试")}
                        }
                        AnimatedContent(targetState=nav,transitionSpec={fadeIn(tween(130)) togetherWith fadeOut(tween(100))},label="tab") { page->
                            when(page){
                                0->LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                                    item {
                                        CardGroup {
                                            Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                                                Column(Modifier.weight(1f)) {
                                                    Text("日日有所得",fontSize=20.sp,fontWeight=FontWeight.SemiBold)
                                                    Spacer(Modifier.height(7.dp))
                                                    Text("保持节奏，专注当下",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                                LakeIllustration(Modifier.width(128.dp).height(84.dp).clip(RoundedCornerShape(14.dp))
                                                    .background(Color(0xFFDDE9E1)))
                                            }
                                            Hairline()
                                            Row(Modifier.padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween) {
                                                Metric("试卷",catalog.size.toString(),Modifier.weight(1f))
                                                Metric("已交卷",submitted.size.toString(),Modifier.weight(1f))
                                                Metric("待复盘",wrong.size.toString(),Modifier.weight(1f))
                                            }
                                        }
                                    }
                                    if(draft!=null)item {
                                        SectionLabel("继续上次练习")
                                        CardGroup {
                                            RowCell(draft.text("paperTitle"),"草稿已保存在本机 · 继续作答",Icons.Outlined.PlayCircle){history(draft)}
                                        }
                                    }
                                    item {
                                        SectionLabel("考试范围")
                                        RegionTabs(region){region=it}
                                    }
                                    item {
                                        SectionLabel("专项训练")
                                        CardGroup {
                                            modules.chunked(2).forEachIndexed {idx,pair->
                                                Row(Modifier.fillMaxWidth()) {
                                                    pair.forEach{m->
                                                        val icon=when(m.text("id")){"sec1"->Icons.Outlined.Flag;"sec2"->Icons.Outlined.Lightbulb;"sec3"->Icons.Outlined.FormatQuote;"sec4"->Icons.Outlined.Calculate;"sec5"->Icons.Outlined.Extension;else->Icons.Outlined.BarChart}
                                                        Column(Modifier.weight(1f).clickable{topic=m}.padding(16.dp)){
                                                            Icon(icon,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.secondary)
                                                            Spacer(Modifier.height(9.dp))
                                                            Text(m.text("name"),fontWeight=FontWeight.Medium,fontSize=15.sp)
                                                            Text(m.optInt("totalQuestions").toString()+" 题",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                                        }
                                                    }
                                                    if(pair.size==1)Spacer(Modifier.weight(1f))
                                                }
                                                if(idx<((modules.size+1)/2)-1) Hairline()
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
                                    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                        Pill("行测",subject=="xingce",{subject="xingce"},Modifier.weight(1f))
                                        Pill("申论",subject=="shenlun",{subject="shenlun"},Modifier.weight(1f))
                                    }
                                    OutlinedTextField(search,{search=it},Modifier.fillMaxWidth().padding(vertical=10.dp),singleLine=true,
                                        leadingIcon={Icon(Icons.Outlined.Search,null)},placeholder={Text("搜索年份、试卷或类型")},shape=RoundedCornerShape(15.dp))
                                    val results=current.filter{it.text("subject")==subject && (search.isBlank() ||
                                        (it.text("title")+it.text("year")+it.text("examType")).contains(search,true))}
                                        .sortedByDescending{it.optInt("year")}
                                    LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(bottom=16.dp)) {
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
                                            SectionLabel("我的导入")
                                            CardGroup {state.items("custom").filter{it.text("subject")==subject}.forEach{m->RowCell(m.text("title"),"自导试卷",Icons.Outlined.Folder){open(m)}}}
                                        }
                                    }
                                }
                                2->LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(18.dp)) {
                                    item {
                                        SectionLabel("错题巩固")
                                        CardGroup {
                                            RowCell("错题重刷","待巩固 ${wrong.size} 题",Icons.Outlined.Replay) {
                                                if(wrong.isEmpty()) scope.launch{snack.showSnackbar("暂无待巩固的错题")}
                                                else run {val p=repo.wrong();active=ActivePaper(p,JSONObject())}
                                            }
                                            Hairline();RowCell("完整复盘","错题筛选 · 诊断图表 · 掌握标记",Icons.Outlined.Insights){legacy("review")}
                                        }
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
                                    item {
                                        SectionLabel("学习管理")
                                        CardGroup{
                                            RowCell("导入试卷与专项高级筛选","JSON / TXT / Markdown",Icons.Outlined.FolderOpen){legacy("practice")}
                                            Hairline();RowCell("备考信息","云南历年考试信息与合格线参考",Icons.Outlined.Info){legacy("kaoqing")}
                                            Hairline();RowCell("备份、导入及 AI 批改","兼容已有笔记和作答数据",Icons.Outlined.Settings){legacy("settings")}
                                        }
                                    }
                                    item {
                                        SectionLabel("关于")
                                        CardGroup{
                                            RowCell("兼容模式","所有原有功能保留，按系统返回键回原生界面",Icons.Outlined.Layers){legacy("practice")}
                                            Hairline()
                                            Text("个人学习版 · 1.4.0\n本地学习数据；第三方题库不公开分发。\n答案为整理版参考，非官方评分。",Modifier.padding(16.dp),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=20.sp)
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
    topic?.let { m->
        ModalBottomSheet(onDismissRequest={topic=null},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface) {
            Column(Modifier.fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Text(m.text("name"),fontSize=24.sp,fontWeight=FontWeight.Bold)
                Text("优先未做题 · 随机抽题 · 保留材料题组",color=MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){listOf(10,20,30).forEach{n->Pill("$n 题",count==n,{count=n},Modifier.weight(1f))}}
                InkButton("开始训练",Modifier.fillMaxWidth(),!busy){topic=null;run {active=ActivePaper(repo.topic(region,m,count),JSONObject())}}
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable private fun RegionTabs(region:String,set:(String)->Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(MaterialTheme.colorScheme.surfaceVariant).padding(3.dp),
        horizontalArrangement=Arrangement.spacedBy(3.dp)) {
        Pill("云南省考",region=="yn",{set("yn")},Modifier.weight(1f))
        Pill("国家公务员",region=="national",{set("national")},Modifier.weight(1f))
    }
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
