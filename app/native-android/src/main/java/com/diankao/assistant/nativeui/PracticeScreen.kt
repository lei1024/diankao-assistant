package com.diankao.assistant.nativeui

import android.graphics.BitmapFactory
import androidx.core.text.HtmlCompat
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import org.json.JSONArray
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.UUID

private fun duration(seconds:Int):String = "%02d:%02d".format(seconds/60,seconds%60)
private fun JSONObject.toStringMap(): Map<String,String> = keys().asSequence().associateWith{ text(it) }

@OptIn(ExperimentalMaterial3Api::class,ExperimentalFoundationApi::class)
@Composable internal fun PracticeScreen(repo:StudyRepository,paper:JSONObject,initial:JSONObject,
    initialReport:Boolean,onExit:()->Unit) {
    val work=rememberCoroutineScope()
    var fontSize by remember{mutableIntStateOf(17)}
    var showTimer by remember{mutableStateOf(true)}
    LaunchedEffect(Unit){val ui=repo.settings().optJSONObject("ui");fontSize=when(ui?.text("fontSize")){"sm"->15;"lg"->20;else->17};showTimer=ui?.optBoolean("showTimer",true)?:true}
    val highlights=remember{mutableStateMapOf<String,List<String>>().apply{initial.optJSONObject("highlights")?.let{j->j.keys().forEach{k->put(k,j.strings(k))}}}}
    val confidence=remember{mutableStateMapOf<String,String>().apply{putAll(initial.optJSONObject("confidence")?.toStringMap().orEmpty())}}
    val hintLevels=remember{mutableStateMapOf<String,Int>().apply{initial.optJSONObject("hintLevels")?.let{j->j.keys().forEach{k->put(k,j.optInt(k))}}}}
    val stepTraces=remember{mutableStateMapOf<String,JSONObject>().apply{initial.optJSONObject("stepTrace")?.let{j->j.keys().forEach{k->j.optJSONObject(k)?.let{put(k,it.copyJson())}}}}}
    val stepCoach=initial.optBoolean("stepCoach",false)

    val wrongReasons=remember{mutableStateMapOf<String,String>().apply{putAll(initial.optJSONObject("wrongReasons")?.toStringMap().orEmpty())}}
    val coachTips=remember{mutableStateMapOf<String,String>().apply{putAll(initial.optJSONObject("coachTips")?.toStringMap().orEmpty())}}
    var coachConfirm by remember{mutableStateOf(false)}
    var coachBusy by remember{mutableStateOf(false)}
    val aiGrades=remember{mutableStateMapOf<String,JSONObject>().apply{initial.optJSONObject("aiGrades")?.let{j->j.keys().forEach{k->j.optJSONObject(k)?.let{put(k,it)}}}}}
    val selfScores=remember{mutableStateMapOf<String,String>().apply{initial.optJSONObject("selfScores")?.let{j->j.keys().forEach{k->put(k,j.text(k))}}}}
    var gradeBusy by remember{mutableStateOf(false)}
    var gradeConfirm by remember{mutableStateOf(false)}
    val jobMutex=remember {Mutex()}
    val view=LocalView.current
    val essayMode=paper.text("subject")=="shenlun"
    val questions=remember(paper){paper.items(if(essayMode)"tasks" else "questions")}
    val materials=remember(paper){paper.items("materials")}
    val id=remember{initial.text("id").ifBlank{"att_"+UUID.randomUUID()}}
    val started=remember{initial.optLong("startedAt",System.currentTimeMillis())}
    val answers=remember{mutableStateMapOf<String,String>().apply{putAll(initial.optJSONObject("answers")?.toStringMap().orEmpty())}}
    val essays=remember{mutableStateMapOf<String,String>().apply{putAll((initial.optJSONObject("shenlunAnswers")?:initial.optJSONObject("taskAnswers"))?.toStringMap().orEmpty())}}
    val marks=remember{mutableStateMapOf<String,Boolean>().apply{
        initial.optJSONObject("uncertain")?.let {j->j.keys().forEach{put(it,j.optBoolean(it))}}
    }}
    val times=remember{mutableStateMapOf<String,Int>().apply{
        initial.optJSONObject("questionTimes")?.let{j->j.keys().forEach{put(it,j.optInt(it))}}
    }}
    val scratch=remember{mutableStateMapOf<String,JSONArray>().apply{initial.optJSONObject("scratch")?.let{j->j.keys().forEach{k->j.optJSONArray(k)?.let{put(k,it)}}}}}
    val dirtyScratch=remember{mutableStateMapOf<String,JSONArray>()}
    val guidedMode=paper.text("mode") in listOf("topic","wrongbook")
    val feedback=remember{!essayMode&&guidedMode&&initial.optBoolean("practiceFeedback",false)}
    val autoNext=remember{!essayMode&&guidedMode&&initial.optBoolean("autoNext",false)}
    var elapsed by remember{mutableIntStateOf(initial.optInt("elapsedSeconds"))}
    val sprintMinutes=initial.optInt("sprintMinutes")
    val budgetMinutes=if(sprintMinutes>0)sprintMinutes else if(!guidedMode)paper.optInt("durationMinutes") else 0
    val remainSeconds=(budgetMinutes*60-elapsed).coerceAtLeast(0)
    var index by remember{mutableIntStateOf(questions.indexOfFirst{it.text("id")==initial.text("currentQid")}.takeIf{it>=0}
        ?:questions.indexOfFirst{q->(if(essayMode)essays else answers)[q.text("id")].isNullOrBlank()}.coerceAtLeast(0))}
    var inForeground by remember{mutableStateOf(true)}
    var report by remember{mutableStateOf(initial.optJSONObject("scoreSummary"))}
    var submitted by remember{mutableStateOf(initialReport)}
    var showReport by remember{mutableStateOf(initialReport)}
    var showSheet by remember{mutableStateOf(false)}
    var showMaterial by remember{mutableStateOf(false)}
    var showScratch by remember{mutableStateOf(false)}
    var splitOpen by remember{mutableStateOf(true)}
    var splitRatio by remember{mutableFloatStateOf(.43f)}
    var sheetFilter by remember{mutableStateOf("all")}
    var wrongOnly by remember{mutableStateOf(false)}
    var confirm by remember{mutableStateOf(false)}
    var exitConfirm by remember{mutableStateOf(false)}
    var saving by remember{mutableStateOf(false)}
    var savedText by remember{mutableStateOf("本地草稿")}
    var changed by remember{mutableIntStateOf(0)}
    var error by remember{mutableStateOf("")}
    fun payload()=json("id" to id,"paperId" to paper.text("id"),"paperTitle" to paper.text("title"),
        "subject" to paper.text("subject"),"mode" to paper.text("mode").ifBlank{"full"},
        "orderMode" to paper.opt("orderMode"),"topicConfig" to paper.opt("topicConfig"),"status" to "draft",
        "startedAt" to started,"elapsedSeconds" to elapsed,"answers" to JSONObject(answers.toMap()),
        "sprintId" to initial.text("sprintId"),"sprintStep" to initial.text("sprintStep"),"sprintMinutes" to sprintMinutes,
        "confidence" to JSONObject(confidence.toMap()),"hintLevels" to JSONObject(hintLevels.toMap()),
        "stepCoach" to stepCoach,"stepTrace" to JSONObject(stepTraces.toMap()),
        "hintUsed" to JSONObject().apply{hintLevels.forEach{(k,v)->put(k,v>0)}
            stepTraces.forEach{(k,v)->if(StepTrace.helped(v))put(k,true)}},
        "shenlunAnswers" to JSONObject(essays.toMap()),"uncertain" to JSONObject(marks.toMap()),
        "questionTimes" to JSONObject(times.toMap()),"wrongReasons" to JSONObject(wrongReasons.toMap()),"coachTips" to JSONObject(coachTips.toMap()),
        "currentQid" to questions.getOrNull(index)?.text("id").orEmpty(),"practiceFeedback" to feedback,"autoNext" to autoNext,

        "aiGrades" to JSONObject(aiGrades.toMap()),"selfScores" to JSONObject(selfScores.toMap()),"highlights" to JSONObject().apply{highlights.forEach{(k,v)->put(k,org.json.JSONArray(v))}})
    suspend fun flush() {
        if(submitted)return
        jobMutex.withLock {
            if(!submitted) {
                for((k,strokes) in dirtyScratch.toMap()){
                    repo.saveSketch(id,k,strokes)
                    if(dirtyScratch[k]===strokes)dirtyScratch.remove(k)
                }
                repo.save(payload()); savedText="已保存"
            }
        }
    }
    fun saveNow() {
        if(submitted)return
        changed++
        savedText="保存中…"
        work.launch { try{flush();error=""}catch(e:Exception){error="保存失败："+ (e.message?:"请重试");savedText="未保存"} }
    }
    fun leave() {
        if(saving)return
        work.launch {
            saving=true
            try{if(!submitted)flush();onExit()}
            catch(e:Exception){error=e.message?:"保存失败，请重试"}
            finally{saving=false}
        }
    }
    BackHandler { if(showScratch)showScratch=false else if(showMaterial)showMaterial=false else if(showSheet)showSheet=false else if(submitted)onExit() else exitConfirm=true }
    LifecycleResumeEffect(Unit) {
        inForeground=true
        onPauseOrDispose { inForeground=false;if(!submitted&&changed>0)work.launch{runCatching{flush()}} }
    }
    LaunchedEffect(inForeground,submitted) {
        if(inForeground&&!submitted)while(true) {
            delay(1000);elapsed++
            val qid=questions.getOrNull(index)?.text("id") ?: ""
            if(qid.isNotBlank())times[qid]=(times[qid]?:0)+1
            if(elapsed%20==0&&changed>0)runCatching{flush()}.onFailure{ error="定时保存失败，请手动保存" }
        }
    }
    // Essay typing is debounced, objective choice/mark is saved immediately.
    LaunchedEffect(changed) { if(essayMode&&changed>0&&!submitted) {delay(500);runCatching{flush()}.onFailure{error="草稿未保存，请重试"}} }
    val answered=(if(essayMode)essays else answers).count{it.value.isNotBlank()}
    if(questions.isEmpty()){
        Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
            Text("暂无可用题目");InkButton("返回",action=onExit)
        };return
    }
    val q=questions[index.coerceIn(0,questions.lastIndex)]
    val qid=q.text("id")
    val related=if(essayMode)materials else listOfNotNull(materialFor(paper,q))
    val materialKey=related.joinToString("|"){it.text("id")}
    val materialScroll=remember(materialKey){ScrollState(0)}
    val revealed=submitted||(feedback&&!answers[qid].isNullOrBlank())
    val analysisAnchor=remember(qid){BringIntoViewRequester()}
    fun isWrong(i:Int):Boolean {
        val item=questions[i];val selected=answer(answers[item.text("id")].orEmpty());val key=answer(item.text("answer"))
        return key.isNotBlank()&&selected.isNotBlank()&&selected!=key
    }
    val visibleIndices=if(wrongOnly)questions.indices.filter(::isWrong) else questions.indices.toList()
    val prevIndex=visibleIndices.lastOrNull{it<index}
    val nextIndex=visibleIndices.firstOrNull{it>index}
    fun go(i:Int){index=i;if(!submitted)saveNow()}
    var drag by remember{mutableFloatStateOf(0f)}
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=7.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton({if(submitted)onExit() else exitConfirm=true}){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"返回")}
            Column(Modifier.weight(1f)) {
                Text(paper.text("shortTitle").ifBlank{paper.text("title")},fontSize=15.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                val timerLabel=if(!showTimer)"" else if(budgetMinutes>0)
                    (if(remainSeconds==0)"参考时限已到 · " else "剩余 ${duration(remainSeconds)} · ")
                    else "${duration(elapsed)} · "
                Text(if(submitted)if(wrongOnly)"错题复盘 · ${visibleIndices.indexOf(index)+1}/${visibleIndices.size}" else "已交卷 · 参考答案" else timerLabel+(if(feedback)"即时解析 · " else "")+savedText,fontSize=12.sp,color=if(!submitted&&showTimer&&budgetMinutes>0&&remainSeconds<=60)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if(submitted&&!showReport)IconButton({showReport=true}){Icon(Icons.Outlined.Insights,"查看报告")}
            if(submitted&&!essayMode&&!showReport)IconButton({showScratch=true}){Icon(Icons.Outlined.Edit,"查看草稿")}
            if(wrongOnly)TextButton({wrongOnly=false}){Text("全部")}
            IconButton({sheetFilter=if(wrongOnly)"wrong" else "all";showSheet=true}){Icon(Icons.Outlined.Apps,"答题卡")}
        }
        StudyProgress(answered.toFloat()/questions.size)
        if(error.isNotBlank()) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
            Text(error,Modifier.weight(1f),color=MaterialTheme.colorScheme.error,fontSize=12.sp)
            TextButton(onClick={saveNow()}){Text("重试")}
        }
        if(showReport) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(19.dp),verticalArrangement=Arrangement.spacedBy(15.dp)){
                CompletionBadge(if(essayMode)"申论作答已保存" else "本次练习完成","本地已保存 · 继续积累")
                CardGroup{
                    Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                        Text(if(essayMode)"申论不自动评分" else "参考估分",color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if(essayMode)"$answered / ${questions.size} 题" else String.format("%.1f",report?.optDouble("weightedScore",0.0)?:0.0),
                            fontSize=39.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                        if(!essayMode) {
                            Text("正确 ${report?.optInt("correctCount")?:0} · 错误 ${report?.optInt("wrongCount")?:0} · 未答 ${report?.optInt("unansweredCount")?:0}")
                            StudyProgress((report?.optDouble("accuracy",0.0)?.div(100)?:0.0).toFloat())
                            val ungraded=(report?.optInt("totalQuestions")?:0)-(report?.optInt("gradableCount")?:0)
                            if(ungraded>0)Text("$ungraded 题缺参考答案，不判定正误",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            report?.optJSONObject("scoreRange")?.takeIf{it.optBoolean("hasDisputedRange")}?.let{r->Text("争议题参考区间：${r.optDouble("minScore")}—${r.optDouble("maxScore")}",fontSize=13.sp)}
                        }
                        Text("耗时 ${duration(elapsed)} · 非官方估分",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                report?.items("sections")?.forEach{section->
                    CardGroup { Column(Modifier.padding(15.dp)){
                        Text(section.text("name"),fontWeight=FontWeight.Medium)
                        Text("正确 ${section.optInt("correct")}/${section.optInt("total")} · 正确率 ${section.optDouble("accuracy",0.0)}%",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("用时 ${duration(section.optInt("totalTimeSec"))} · 平均 ${section.optDouble("avgTimeSec",0.0)} 秒/题",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        StudyProgress((section.optDouble("accuracy",0.0)/100).toFloat())
                    }}
                }
                if(!essayMode) {
                    report?.optJSONObject("calibration")?.let{cal->
                        if(cal.optInt("tagged")>0||cal.optInt("assisted")>0)CardGroup{Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text("信心校准",fontWeight=FontWeight.Bold,fontSize=17.sp)
                            Text("独立、有效并记录信心的题：${cal.optInt("tagged")} 道",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("确定但做错  ${cal.optInt("sureWrong")} 题   ·   猜测答对  ${cal.optInt("guessCorrect")} 题")
                            Text("犹豫答对  ${cal.optInt("unsureCorrect")} 题   ·   使用提示  ${cal.optInt("assisted")} 题",fontSize=13.sp)
                            Text("答对并不总等于掌握。猜测、犹豫和提示题进入待巩固；提示题不计独立能力统计。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }}
                    }
                    report?.items("sections")?.filter{it.optInt("total")>0}?.minByOrNull{it.optDouble("accuracy",0.0)}?.let{weak->
                        CardGroup{Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Text("优先巩固 · "+weak.text("name"),fontWeight=FontWeight.SemiBold)
                            Text("本次正确率 ${weak.optDouble("accuracy",0.0)}% · 建议先复盘错题",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }}
                    }
                    val firstWrong=questions.indices.firstOrNull(::isWrong)
                    if(firstWrong!=null)InkButton("复盘本次错题（${questions.indices.count(::isWrong)}）",Modifier.fillMaxWidth()){wrongOnly=true;index=firstWrong;showReport=false}
                }
                Text(paper.text("sourceNote"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick={wrongOnly=false;index=0;showReport=false},modifier=Modifier.fillMaxWidth()){Text("查看逐题解析")}
                OutlinedButton(onClick=onExit,modifier=Modifier.fillMaxWidth()){Text("返回学习")}
            }
        } else {
            val scroll=rememberScrollState()
            LaunchedEffect(index){scroll.scrollTo(0)}
            val density=LocalDensity.current
            val config=LocalConfiguration.current
            val viewHeight=with(density){config.screenHeightDp.dp.toPx()}.coerceAtLeast(1f)
            val split=splitOpen&&related.isNotEmpty()&&!essayMode
            Column(Modifier.weight(1f).fillMaxWidth()) {
            if(split){
                Column(Modifier.weight(splitRatio).fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha=.42f))){
                    Row(Modifier.fillMaxWidth().padding(start=16.dp,end=4.dp),verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Outlined.Article,null,Modifier.size(17.dp),tint=MaterialTheme.colorScheme.secondary)
                        Text("  本题材料",Modifier.weight(1f),fontWeight=FontWeight.SemiBold,fontSize=13.sp)
                        TextButton({showMaterial=true}){Text("全屏阅读")}
                        IconButton({splitOpen=false}){Icon(Icons.Outlined.ExpandLess,"收起材料")}
                    }
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(materialScroll).padding(horizontal=16.dp,vertical=6.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        related.forEach{m->
                            if(m.text("title").isNotBlank())Text(m.text("title"),fontWeight=FontWeight.Medium,fontSize=14.sp)
                            val body=m.text("html")
                            if(body.isNotBlank())RichStudyText(body,15) else m.strings("paragraphs").forEach{RichStudyText(it,15)}
                            m.strings("imgs").forEach{AssetImage(it)}
                        }
                    }
                }
                Box(Modifier.fillMaxWidth().height(25.dp).background(MaterialTheme.colorScheme.surfaceVariant)
                    .pointerInput(viewHeight){detectVerticalDragGestures{change,amount->change.consume();splitRatio=(splitRatio+amount/viewHeight).coerceIn(.25f,.68f)}},contentAlignment=Alignment.Center){
                    Box(Modifier.width(38.dp).height(4.dp).clip(RoundedCornerShape(4.dp)).background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha=.5f)))
                }
            }
            Column(Modifier.weight(if(split)1f-splitRatio else 1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal=19.dp,vertical=15.dp)
                .pointerInput(index,essayMode,split,wrongOnly){if(!essayMode&&!split&&related.isEmpty()&&!q.text("stem").contains("<table",true))detectHorizontalDragGestures(
                    onDragStart={drag=0f},onHorizontalDrag={change,amount->change.consume();drag+=amount},
                    onDragEnd={
                        if(drag>90)prevIndex?.let(::go)
                        else if(drag< -90)nextIndex?.let(::go)
                    })},verticalArrangement=Arrangement.spacedBy(15.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("${index+1} / ${questions.size}",fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(9.dp))
                    Text(if(essayMode)"申论" else q.text("sectionName"),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f),maxLines=1,overflow=TextOverflow.Ellipsis)
                    if(!essayMode&&!submitted&&showTimer)Text(duration(times[qid]?:0),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(!essayMode&&!submitted&&!revealed&&feedback&&(hintLevels[qid]?:0)<2){
                        TextButton(onClick={hintLevels[qid]=((hintLevels[qid]?:0)+1).coerceAtMost(2);saveNow()},contentPadding=PaddingValues(horizontal=7.dp)){
                            Icon(Icons.Outlined.Lightbulb,null,Modifier.size(16.dp))
                            Text(if((hintLevels[qid]?:0)==0)"思路提示" else "再提示",fontSize=12.sp)
                        }
                    }
                }
                if(related.isNotEmpty()&&!split) {
                    CardGroup {RowCell(if(essayMode)"阅读给定资料" else "展开本题材料",if(essayMode)"${related.size} 则材料 · 可随时返回" else "材料与题目同时阅读",Icons.Outlined.Article){if(essayMode)showMaterial=true else splitOpen=true}}
                }
                RichStudyText(if(essayMode)q.text("prompt") else q.text("stem"),fontSize=fontSize)

                if(!essayMode&&!submitted) {
                    if(!revealed){
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text("作答信心",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(8.dp))
                            val levels=listOf("sure" to "有把握","unsure" to "犹豫","guess" to "猜测")
                            levels.forEach{(code,label)->
                                Box(Modifier.weight(1f).padding(horizontal=2.dp)){
                                    FilterChip(selected=confidence[qid]==code,onClick={confidence[qid]=if(confidence[qid]==code)"" else code;saveNow()},label={Text(label,fontSize=11.sp,maxLines=1)},modifier=Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                    val level=hintLevels[qid]?:0
                    if(level>0){val cue=ThinkingHints.forQuestion(q)
                        CardGroup{Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                            Text("思路提示 · 不揭晓答案",fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.secondary,fontSize=13.sp)
                            Text("1. "+cue.first,fontSize=13.sp)
                            if(level>1)Text("2. "+cue.second,fontSize=13.sp)
                            Text("已记录为辅助作答，独立能力诊断不计此题。",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }}
                    }
                }
                if(essayMode) {
                    q.strings("requirements").forEach{RichStudyText(it,13)}
                    val max=q.optInt("maxChars")
                    Text("我的作答  ${essays[qid].orEmpty().length}"+if(max>0)" / $max 字" else " 字",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(essays[qid].orEmpty(),{essays[qid]=it;changed++;savedText="保存中…"},Modifier.fillMaxWidth().heightIn(min=180.dp),
                        readOnly=submitted,shape=RoundedCornerShape(16.dp),placeholder={Text("在这里作答")})
                    if(submitted){
                        SectionLabel("参考答案（非官方）")
                        RichStudyText(q.text("referenceAnswer").ifBlank{"此卷暂无参考答案"},15)
                        RichStudyText(q.text("analysis"),14)
                        q.strings("analysisImgs").forEach{AssetImage(it)}
                        if(q.optDouble("score",0.0)>0&&!q.optBoolean("scoreUnverified")){
                            OutlinedTextField(selfScores[qid].orEmpty(),{selfScores[qid]=it},label={Text("我的自评（0 至 ${q.optDouble("score")}）")},singleLine=true,modifier=Modifier.fillMaxWidth())
                            TextButton(onClick={work.launch{
                                val number=selfScores[qid]?.toDoubleOrNull()
                                if(number!=null&&number in 0.0..q.optDouble("score")){repo.save(json("id" to id,"selfScores" to json(qid to number)));savedText="自评已保存"}
                                else error="请输入有效的自评分数"
                            }}){Text("保存自评")}
                            InkButton("AI 练习批改",Modifier.fillMaxWidth(),!gradeBusy&&essays[qid].orEmpty().isNotBlank()){gradeConfirm=true}
                            if(gradeBusy)StatusDots("正在分析作答",true)
                            aiGrades[qid]?.let{g->CardGroup{Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Text("AI 参考反馈",fontWeight=FontWeight.Bold)
                                if(!g.isNull("totalScore"))Text("${g.optDouble("totalScore")} / ${g.optDouble("maxScore")}（非官方）",color=MaterialTheme.colorScheme.secondary)
                                g.strings("strengths").forEach{Text("优点：$it")}
                                g.strings("improvements").forEach{Text("改进：$it")}
                                RichStudyText(g.text("rewrittenSample").ifBlank{g.text("rawText")},14)
                            }}}
                        } else Text("该题分值未核实，不提供 AI 估分。",fontSize=12.sp)
                    }
                } else {
                    (listOf(q.text("img"))+q.strings("imgs")).filter{it.isNotBlank()}.distinct().forEach{AssetImage(it)}
                    if(!essayMode&&!submitted&&!revealed&&feedback){
                    StepCoachPanel(q,stepTraces[qid]?:JSONObject(),{next->stepTraces[qid]=next;saveNow()},stepCoach)
                }
                    val options=q.optJSONObject("options")?:JSONObject()
                    options.keys().asSequence().sorted().forEach {letter->
                        val chosen=answers[qid]==letter
                        val key=answer(q.text("answer"))
                        val correct=revealed&&key.isNotBlank()&&key==letter
                        val incorrect=revealed&&key.isNotBlank()&&chosen&&!correct
                        AnswerChoiceCard(letter,chosen,correct,incorrect,!submitted&&!saving&&!revealed,{
                            answers[qid]=letter;saveNow()
                            if(autoNext&&(!feedback||key.isNotBlank()&&key==letter)){
                                val at=index
                                work.launch{delay(if(feedback)850L else 240L);if(index==at&&!submitted&&!showSheet&&!showScratch&&!showMaterial&&!confirm)nextIndex?.let(::go)}
                            }
                        }){
                            RichStudyText(options.text(letter),fontSize-1)
                        }
                    }
                    if(revealed) {
                        Box(Modifier.fillMaxWidth().bringIntoViewRequester(analysisAnchor)){SectionLabel("题目解析")}
                        stepTraces[qid]?.let{StepReview(it)}

                        val related=remember(q){LessonCatalog.related(q).take(3)}
                        if(related.isNotEmpty()){
                            var lessonDialog by remember(qid){mutableStateOf<VisualLesson?>(null)}
                            CardGroup{
                                Column(Modifier.padding(12.dp)){
                                    Text("相关图解考点",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                                    related.forEach{lesson->TextButton(onClick={lessonDialog=lesson}){Text(lesson.title+" ↗")}}
                                }
                            }
                            lessonDialog?.let{LessonReviewDialog(it){lessonDialog=null}}
                        }
                        Text("参考答案  ${q.text("answer").ifBlank{"暂无"}}　你的选择  ${answers[qid]?:"未答"}",color=MaterialTheme.colorScheme.secondary,fontWeight=FontWeight.Medium)
                        if(confidence[qid] in listOf("sure","unsure","guess")||(hintLevels[qid]?:0)>0||StepTrace.helped(stepTraces[qid])){
                            Text("我的信心："+when(confidence[qid]){"sure"->"有把握";"unsure"->"犹豫";"guess"->"猜测";else->"未标记"}+
                                if((hintLevels[qid]?:0)>0||StepTrace.helped(stepTraces[qid]))" · 使用思路引导" else "",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if(answer(q.text("answer")).isBlank())Text("缺少参考答案，本题不判定正误。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(q.optBoolean("disputed"))Text("此题存在答案争议",color=MaterialTheme.colorScheme.error)
                        RichStudyText(q.text("analysis"),15)
                        q.strings("analysisImgs").forEach{AssetImage(it)}
                        val key=answer(q.text("answer"))
                        val selected=answer(answers[qid].orEmpty())
                        if(key.isNotBlank()&&selected.isNotBlank()&&selected!=key&&!q.optBoolean("disputed")){
                            CardGroup{Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Text("为什么做错？",fontWeight=FontWeight.SemiBold)
                                Text("任选一个最接近的原因，教练将据此调整复习建议。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                CoachEngine.reasons.chunked(3).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    row.forEach{reason->Box(Modifier.weight(1f)){
                                        FilterChip(selected=wrongReasons[qid]==reason,onClick={
                                            val value=if(wrongReasons[qid]==reason)"" else reason
                                            if(submitted)work.launch{
                                                try{repo.tagWrongReason(paper,q,id,value);wrongReasons[qid]=value;savedText="已保存"}
                                                catch(e:Exception){error=e.message?:"错因保存失败"}
                                            }else{wrongReasons[qid]=value;saveNow()}
                                        },label={Text(reason,fontSize=11.sp,maxLines=1)},modifier=Modifier.fillMaxWidth())
                                    }}
                                }}
                            }}
                        }
                        if(selected.isNotBlank()){
                            CardGroup{Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                                Row(verticalAlignment=Alignment.CenterVertically){
                                    Icon(Icons.Outlined.AutoAwesome,null,Modifier.size(19.dp),tint=MaterialTheme.colorScheme.secondary)
                                    Spacer(Modifier.width(7.dp));Text("AI 解题教练",fontWeight=FontWeight.SemiBold)
                                }
                                Text("用最短解法理解这道题，并获得针对你的错因建议。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                if(coachBusy)StatusDots("正在生成辅导",true)
                                coachTips[qid]?.takeIf{it.isNotBlank()}?.let{Text("AI 练习反馈（非官方）",fontSize=11.sp,color=MaterialTheme.colorScheme.secondary);RichStudyText(it,14)}
                                OutlinedButton(onClick={coachConfirm=true},enabled=!coachBusy,modifier=Modifier.fillMaxWidth()){Text(if(coachTips[qid].isNullOrBlank())"请 AI 讲解" else "重新讲解")}
                            }}
                        }
                    }
                }
                Text(paper.text("sourceNote"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=16.sp)
                Spacer(Modifier.height(10.dp))
            }
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outline)
            if(!essayMode&&revealed&&!submitted) {
                val chosen=answer(answers[qid].orEmpty());val key=answer(q.text("answer"))
                val known=key.isNotBlank()&&!q.optBoolean("disputed")
                val good=known&&chosen==key
                val cs=MaterialTheme.colorScheme
                Row(Modifier.fillMaxWidth().background(if(!known)cs.surfaceVariant else if(good)cs.secondaryContainer else cs.errorContainer)
                    .padding(start=14.dp,end=6.dp),verticalAlignment=Alignment.CenterVertically){
                    Icon(if(good)Icons.Outlined.CheckCircle else if(known)Icons.Outlined.Info else Icons.Outlined.HelpOutline,null,
                        modifier=Modifier.size(19.dp),tint=if(known&&!good)cs.onErrorContainer else cs.onSurface)
                    Spacer(Modifier.width(7.dp))
                    Text(if(!known)"参考答案待核实" else if(good)"答对了 · 保持方法" else "答错了 · 及时复盘",Modifier.weight(1f),
                        fontWeight=FontWeight.Medium,fontSize=13.sp,color=if(known&&!good)cs.onErrorContainer else cs.onSurface)
                    TextButton(onClick={work.launch{analysisAnchor.bringIntoView()}}){Text("查看解析")}
                }
            }
            if(!essayMode&&!submitted)Row(Modifier.fillMaxWidth().padding(horizontal=9.dp),horizontalArrangement=Arrangement.SpaceEvenly,verticalAlignment=Alignment.CenterVertically){
                TextButton(onClick={marks[qid]=!(marks[qid]?:false);view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);saveNow()}){
                    Icon(if(marks[qid]==true)Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,null,Modifier.size(17.dp));Text(if(marks[qid]==true)"已存疑" else "存疑",fontSize=12.sp)
                }
                TextButton({showScratch=true}){Icon(Icons.Outlined.Edit,null,Modifier.size(17.dp));Text("草稿",fontSize=12.sp)}
                TextButton({sheetFilter="all";showSheet=true}){Icon(Icons.Outlined.Apps,null,Modifier.size(17.dp));Text("答题卡",fontSize=12.sp)}
            }
            Row(Modifier.fillMaxWidth().padding(start=13.dp,end=13.dp,bottom=9.dp,top=3.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                OutlinedButton(onClick={prevIndex?.let(::go)},enabled=prevIndex!=null,modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("上一题")}
                if(essayMode||submitted)OutlinedButton(onClick={sheetFilter=if(wrongOnly)"wrong" else "all";showSheet=true},shape=RoundedCornerShape(14.dp)){Text("答题卡")}
                if(nextIndex!=null)InkButton("下一题",Modifier.weight(1.45f),enabled=!saving){go(nextIndex)}
                else InkButton(if(submitted)"报告" else "交卷",Modifier.weight(1.45f),enabled=!saving){if(submitted)showReport=true else confirm=true}
            }
        }
    }
    if(showSheet) ModalBottomSheet(onDismissRequest={showSheet=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("答题卡",fontSize=23.sp,fontWeight=FontWeight.Bold)
            Text("已答 $answered / ${questions.size} · 存疑 ${marks.count{it.value}}",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
            val filters=if(submitted&&!essayMode)listOf("all" to "全部","unanswered" to "未答","marked" to "存疑","wrong" to "错题") else listOf("all" to "全部","unanswered" to "未答","marked" to "存疑")
            GlassSegmentedTabs(filters.map{it.second},filters.indexOfFirst{it.first==sheetFilter}.coerceAtLeast(0),{sheetFilter=filters[it].first})
            val shown=questions.indices.filter{i->
                val k=questions[i].text("id")
                when(sheetFilter){"unanswered"->(if(essayMode)essays[k] else answers[k]).isNullOrBlank();"marked"->marks[k]==true;"wrong"->isWrong(i);else->true}
            }
            if(shown.isEmpty())Text("没有符合条件的题目",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
            LazyVerticalGrid(GridCells.Adaptive(46.dp),modifier=Modifier.heightIn(max=285.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                items(shown.size){position->
                    val i=shown[position];val k=questions[i].text("id"); val done=!(if(essayMode)essays[k] else answers[k]).isNullOrBlank()
                    val fill=if(i==index)MaterialTheme.colorScheme.primary else if(submitted&&!essayMode&&isWrong(i))MaterialTheme.colorScheme.errorContainer else if(done)MaterialTheme.colorScheme.secondary.copy(alpha=.18f) else MaterialTheme.colorScheme.surfaceVariant
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(fill)
                        .border(if(marks[k]==true)2.dp else 0.dp,if(marks[k]==true)Color(0xFFC09144) else Color.Transparent,RoundedCornerShape(10.dp))
                        .clickable{wrongOnly=submitted&&sheetFilter=="wrong";go(i);showSheet=false;showReport=false},contentAlignment=Alignment.Center) {
                        Text("${i+1}",fontSize=13.sp,color=if(i==index)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            InkButton(if(submitted)"查看报告" else "交卷",Modifier.fillMaxWidth(),!saving){showSheet=false;if(submitted)showReport=true else confirm=true}
            Spacer(Modifier.height(14.dp))
        }
    }
    LaunchedEffect(showScratch,qid){
        if(showScratch&&!scratch.containsKey(qid)){
            try{scratch[qid]=repo.sketch(id,qid)?:JSONArray();error=""}
            catch(e:Exception){error="读取草稿失败："+(e.message?:"请重试");showScratch=false}
        }
    }
    if(showScratch&&!essayMode&&scratch.containsKey(qid)) key(qid){
        ScratchPadSheet(initial=scratch[qid]?:JSONArray(),title="第 ${index+1} 题 · 草稿板",readOnly=submitted,onDismiss={showScratch=false},
            onSave={strokes->scratch[qid]=strokes;dirtyScratch[qid]=strokes;saveNow()})
    }
    if(showMaterial) ModalBottomSheet(onDismissRequest={showMaterial=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().heightIn(max=650.dp).verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text("给定资料",fontSize=23.sp,fontWeight=FontWeight.Bold)
            related.forEach {m->
                Text(m.text("title"),fontWeight=FontWeight.SemiBold)
                RichStudyText(m.text("html"),16)
                m.strings("paragraphs").forEach{paragraph->
                    val key=m.text("id")
                    Column {
                        val marked=highlights[key].orEmpty().contains(paragraph)
                        Column(Modifier.background(if(marked)MaterialTheme.colorScheme.secondary.copy(alpha=.15f) else Color.Transparent,RoundedCornerShape(6.dp)).padding(5.dp)){RichStudyText(paragraph,16)}
                        TextButton(onClick={
                            highlights[key]=if(marked)highlights[key].orEmpty().filter{it!=paragraph} else highlights[key].orEmpty()+paragraph
                            if(submitted)work.launch{repo.save(json("id" to id,"highlights" to JSONObject().apply{highlights.forEach{(k,v)->put(k,org.json.JSONArray(v))}}))}
                            else saveNow()
                        }){Text(if(marked)"取消材料标记" else "标记此段")}
                    }
                }
                m.strings("imgs").forEach{AssetImage(it)}
            }
            InkButton("返回作答",Modifier.fillMaxWidth()){showMaterial=false}
        }
    }
    if(coachConfirm)AlertDialog(onDismissRequest={coachConfirm=false},title={Text("向你的模型请求讲解？")},
        text={Text("会将本题题干、选项、材料文本、参考解析、你的选择及自记错因发送到你在设置中配置的 HTTPS 模型服务，可能消耗额度。图像不会发送，图形题的信息可能不完整。")},
        confirmButton={TextButton(onClick={
            coachConfirm=false;val target=qid;val question=q;val choice=answers[qid].orEmpty();val reason=wrongReasons[qid].orEmpty();val material=related
            work.launch{
                coachBusy=true
                try{
                    val cfg=repo.settings().optJSONObject("byok")?:JSONObject()
                    val tip=ByokNative.explainObjective(cfg,question,material,choice,reason)
                    coachTips[target]=tip
                    if(submitted)repo.save(json("id" to id,"coachTips" to json(target to tip))) else flush()
                    error=""
                }catch(e:Exception){error=e.message?:"AI 辅导失败"}finally{coachBusy=false}
            }
        }){Text("开始讲解")}},dismissButton={TextButton({coachConfirm=false}){Text("取消")}})
    if(gradeConfirm)AlertDialog(onDismissRequest={gradeConfirm=false},title={Text("发送至你配置的模型？")},text={Text("本题材料、题干和你的作答将发送到设置中的 HTTPS 模型服务。可能消耗额度，仅用于非官方练习反馈。")},
        confirmButton={TextButton(onClick={gradeConfirm=false;val taskId=qid;val task=q;val essay=essays[qid].orEmpty();work.launch{
            gradeBusy=true
            try{val config=repo.settings().optJSONObject("byok")?:JSONObject();val result=ByokNative.grade(config,task,materials,essay);aiGrades[taskId]=result;repo.save(json("id" to id,"aiGrades" to JSONObject(aiGrades.toMap())));error=""}
            catch(e:Exception){error=e.message?:"批改失败"}finally{gradeBusy=false}
        }}){Text("开始批改")}},dismissButton={TextButton({gradeConfirm=false}){Text("取消")}})
    if(confirm)AlertDialog(onDismissRequest={if(!saving)confirm=false},title={Text("确认交卷？")},
        text={Text("已作答 $answered / ${questions.size} 题，未作答 ${questions.size-answered} 题。交卷后可查看参考解析。")},
        confirmButton={TextButton(enabled=!saving,onClick={
            work.launch {
                saving=true
                try {
                    flush()
                    val r=jobMutex.withLock {repo.submit(paper,payload()).also{submitted=true}}
                    report=r.optJSONObject("report");showReport=true;confirm=false
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }catch(e:Exception){error="交卷失败：${e.message}";confirm=false}finally{saving=false}
            }
        }){Text(if(saving)"交卷中…" else "交卷")}},
        dismissButton={TextButton(onClick={confirm=false},enabled=!saving){Text("继续作答")}})
    if(exitConfirm)AlertDialog(onDismissRequest={exitConfirm=false},title={Text("保存并退出？")},
        text={Text("作答和存疑标记会保存到本机，下次可以继续。")},
        confirmButton={TextButton(enabled=!saving,onClick={exitConfirm=false;leave()}){Text("保存退出")}},
        dismissButton={TextButton(onClick={exitConfirm=false}){Text("继续练习")}})
}

private val imagePattern=Regex("""!\[[^\]]*]\(([^)]+)\)|<img[^>]+src\s*=\s*["']([^"']+)["'][^>]*>""",RegexOption.IGNORE_CASE)
@Composable internal fun RichStudyText(raw:String,fontSize:Int=16) {
    if(raw.isBlank())return
    val tables=remember(raw){Regex("""<table\b[^>]*>.*?</table>""",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL)).findAll(raw).toList()}
    if(tables.isNotEmpty()){
        var at=0
        tables.forEach{table->
            if(at<table.range.first)RichStudyText(raw.substring(at,table.range.first),fontSize)
            NativeTable(table.value,fontSize)
            at=table.range.last+1
        }
        if(at<raw.length)RichStudyText(raw.substring(at),fontSize)
        return
    }
    val parts=remember(raw){imagePattern.findAll(raw).toList()}
    var cursor=0
    parts.forEach {m->
        val prefix=raw.substring(cursor,m.range.first); if(prefix.isNotBlank()) NativeReadableText(prefix,fontSize)
        AssetImage(m.groupValues[1].ifBlank{m.groupValues[2]})
        cursor=m.range.last+1
    }
    if(cursor<raw.length)NativeReadableText(raw.substring(cursor),fontSize)
}
@Composable private fun NativeTable(html:String,fontSize:Int) {
    val rows=remember(html){
        Regex("""<tr\b[^>]*>(.*?)</tr>""",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
            .findAll(html).map{row->Regex("""<t[dh]\b[^>]*>(.*?)</t[dh]>""",setOf(RegexOption.IGNORE_CASE,RegexOption.DOT_MATCHES_ALL))
            .findAll(row.groupValues[1]).map{it.groupValues[1]}.toList()}.filter{it.isNotEmpty()}.toList()
    }
    if(rows.isEmpty()){NativeReadableText(html,fontSize);return}
    var tableSize by remember(html){mutableIntStateOf(minOf(fontSize,13))}
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
        Text("数据表 · 横向滑动",Modifier.weight(1f),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        TextButton({tableSize=(tableSize-2).coerceAtLeast(11)},enabled=tableSize>11){Text("A−")}
        TextButton({tableSize=(tableSize+2).coerceAtMost(21)},enabled=tableSize<21){Text("A+")}
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(.75.dp,MaterialTheme.colorScheme.outline,RoundedCornerShape(12.dp))
        .horizontalScroll(rememberScrollState())) {
        rows.forEachIndexed{ri,row->
            Row(Modifier.background(if(ri==0)MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)){
                row.forEach {cell->Box(Modifier.width((126f*tableSize/13f).dp).heightIn(min=40.dp)
                    .border(.5.dp,MaterialTheme.colorScheme.outlineVariant).padding(9.dp)){
                    RichStudyText(cell,tableSize)
                }}
            }
        }
    }

}
@Composable private fun NativeReadableText(raw:String,fontSize:Int) {
    val content=remember(raw){
        if(raw.contains(Regex("</?[a-zA-Z][^>]*>"))) HtmlCompat.fromHtml(
            raw.replace(Regex("</t[dh]>",RegexOption.IGNORE_CASE),"　|　").replace(Regex("</tr>",RegexOption.IGNORE_CASE),"<br>"),
            HtmlCompat.FROM_HTML_MODE_LEGACY).toString().trim()
        else raw
    }
    if(content.isNotBlank())SelectionContainer{Text(content,fontSize=fontSize.sp,lineHeight=(fontSize*1.64).sp)}
}
@Composable internal fun AssetImage(path:String) {
    val context=LocalContext.current
    var zoom by remember{mutableStateOf(false)}
    val cleaned=path.removePrefix("./").removePrefix("/")
    val bitmap by produceState<android.graphics.Bitmap?>(null,cleaned){
        value=withContext(Dispatchers.IO){
            if(!cleaned.startsWith("study-data/media/")||cleaned.contains("..")) null
            else runCatching{context.assets.open("public/"+cleaned).use{BitmapFactory.decodeStream(it)}}.getOrNull()
        }
    }
    val b=bitmap
    if(b==null) { Text("配图加载中或文件缺失",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
    if(b!=null) {
        Image(b.asImageBitmap(),"题目配图（点击放大）",Modifier.fillMaxWidth().heightIn(max=340.dp)
            .clip(RoundedCornerShape(12.dp)).clickable{zoom=true}.background(Color.White),contentScale=ContentScale.Fit)
        if(zoom) Dialog(onDismissRequest={zoom=false}){
            var scale by remember{mutableFloatStateOf(1f)}
            var offset by remember{mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)}
            Box(Modifier.fillMaxWidth().height(420.dp).clip(RoundedCornerShape(16.dp)).background(Color.White)){
                Image(b.asImageBitmap(),"放大配图",Modifier.fillMaxSize()
                    .pointerInput(Unit){detectTransformGestures{_,pan,z,_->scale=(scale*z).coerceIn(1f,5f);offset+=pan}}
                    .graphicsLayer{scaleX=scale;scaleY=scale;translationX=offset.x;translationY=offset.y},contentScale=ContentScale.Fit)
                IconButton({zoom=false},Modifier.align(Alignment.TopEnd)){Icon(Icons.Outlined.Close,"关闭",tint=Color.DarkGray)}
            }
        }
    }
}
