package com.diankao.assistant.nativeui

import android.graphics.BitmapFactory
import androidx.core.text.HtmlCompat
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun PracticeScreen(repo:StudyRepository,paper:JSONObject,initial:JSONObject,
    initialReport:Boolean,onExit:()->Unit,onLegacy:()->Unit) {
    val work=rememberCoroutineScope()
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
    var elapsed by remember{mutableIntStateOf(initial.optInt("elapsedSeconds"))}
    var index by remember{mutableIntStateOf(questions.indexOfFirst{ q->
        (if(essayMode)essays else answers)[q.text("id")].isNullOrBlank()
    }.coerceAtLeast(0))}
    var inForeground by remember{mutableStateOf(true)}
    var report by remember{mutableStateOf(initial.optJSONObject("scoreSummary"))}
    var submitted by remember{mutableStateOf(initialReport)}
    var showReport by remember{mutableStateOf(initialReport)}
    var showSheet by remember{mutableStateOf(false)}
    var showMaterial by remember{mutableStateOf(false)}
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
        "shenlunAnswers" to JSONObject(essays.toMap()),"uncertain" to JSONObject(marks.toMap()),
        "questionTimes" to JSONObject(times.toMap()))
    suspend fun flush() {
        if(submitted)return
        jobMutex.withLock { if(!submitted) {repo.save(payload()); savedText="已保存"} }
    }
    fun saveNow() {
        if(submitted)return
        changed++
        savedText="保存中…"
        work.launch { try{flush();error=""}catch(e:Exception){error="保存失败："+ (e.message?:"请重试");savedText="未保存"} }
    }
    fun leave(legacy:Boolean=false) {
        if(saving)return
        work.launch {
            saving=true
            try{if(!submitted)flush();if(legacy)onLegacy() else onExit()}
            catch(e:Exception){error=e.message?:"保存失败，请重试"}
            finally{saving=false}
        }
    }
    BackHandler { if(showMaterial)showMaterial=false else if(showSheet)showSheet=false else if(submitted)onExit() else exitConfirm=true }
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
    val related=if(essayMode)materials else materials.filter{it.text("id")==q.text("materialId")}
    var drag by remember{mutableFloatStateOf(0f)}
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal=7.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically) {
            IconButton({if(submitted)onExit() else exitConfirm=true}){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"返回")}
            Column(Modifier.weight(1f)) {
                Text(paper.text("shortTitle").ifBlank{paper.text("title")},fontSize=15.sp,fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
                Text(if(submitted)"已交卷 · 参考答案" else "${duration(elapsed)} · $savedText",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if(submitted&&!showReport)IconButton({showReport=true}){Icon(Icons.Outlined.Insights,"查看报告")}
            IconButton({showSheet=true}){Icon(Icons.Outlined.Apps,"答题卡")}
        }
        StudyProgress(answered.toFloat()/questions.size)
        if(error.isNotBlank()) Row(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically){
            Text(error,Modifier.weight(1f),color=MaterialTheme.colorScheme.error,fontSize=12.sp)
            TextButton(onClick={saveNow()}){Text("重试")}
        }
        if(showReport) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(19.dp),verticalArrangement=Arrangement.spacedBy(15.dp)){
                Text(if(essayMode)"申论作答已保存" else "本次练习完成",fontSize=26.sp,fontWeight=FontWeight.Bold)
                CardGroup{
                    Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                        Text(if(essayMode)"申论不自动评分" else "参考估分",color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if(essayMode)"$answered / ${questions.size} 题" else String.format("%.1f",report?.optDouble("weightedScore",0.0)?:0.0),
                            fontSize=39.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                        if(!essayMode) Text("正确 ${report?.optInt("correctCount")?:0} · 错误 ${report?.optInt("wrongCount")?:0} · 未答 ${report?.optInt("unansweredCount")?:0}")
                        Text("耗时 ${duration(elapsed)} · 非官方估分",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                report?.items("sections")?.forEach{section->
                    CardGroup { Column(Modifier.padding(15.dp)){
                        Text(section.text("name"),fontWeight=FontWeight.Medium)
                        Text("得分 ${String.format("%.1f",section.optDouble("score",0.0))}",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }}
                }
                Text(paper.text("sourceNote"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                InkButton("查看逐题解析",Modifier.fillMaxWidth()){index=0;showReport=false}
                OutlinedButton(onClick=onExit,modifier=Modifier.fillMaxWidth()){Text("返回学习")}
            }
        } else {
            val scroll=rememberScrollState()
            LaunchedEffect(index){scroll.scrollTo(0)}
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(horizontal=19.dp,vertical=15.dp)
                .pointerInput(index,essayMode){if(!essayMode)detectHorizontalDragGestures(
                    onDragStart={drag=0f},onHorizontalDrag={change,amount->change.consume();drag+=amount},
                    onDragEnd={
                        if(drag>90&&index>0)index--
                        else if(drag< -90&&index<questions.lastIndex)index++
                    })},verticalArrangement=Arrangement.spacedBy(15.dp)) {
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                    Text("${index+1} / ${questions.size}",fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.secondary)
                    Spacer(Modifier.width(9.dp))
                    Text(if(essayMode)"申论" else q.text("sectionName"),fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f))
                    if(!essayMode) TextButton(onClick={
                        marks[qid]=!(marks[qid]?:false);view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);saveNow()
                    },enabled=!submitted){
                        Icon(if(marks[qid]==true)Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,"标记",Modifier.size(18.dp))
                        Text(if(marks[qid]==true)"已标记" else "存疑",fontSize=12.sp)
                    }
                }
                if(related.isNotEmpty()) {
                    CardGroup {RowCell(if(essayMode)"阅读给定资料" else "阅读本题材料",if(essayMode)"${related.size} 则材料 · 可随时返回" else "资料分析 · 展开完整材料",Icons.Outlined.Article){showMaterial=true}}
                }
                RichStudyText(if(essayMode)q.text("prompt") else q.text("stem"),fontSize=17)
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
                    }
                } else {
                    (listOf(q.text("img"))+q.strings("imgs")).filter{it.isNotBlank()}.distinct().forEach{AssetImage(it)}
                    val options=q.optJSONObject("options")?:JSONObject()
                    options.keys().asSequence().sorted().forEach {letter->
                        val chosen=answers[qid]==letter
                        val correct=submitted&&q.text("answer")==letter
                        val incorrect=submitted&&chosen&&!correct
                        val accent=when{correct->MaterialTheme.colorScheme.secondary;incorrect->MaterialTheme.colorScheme.error;else->MaterialTheme.colorScheme.primary}
                        val bg=if(chosen||correct)accent.copy(alpha=.10f) else MaterialTheme.colorScheme.surface
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(15.dp)).background(bg)
                            .border(if(chosen||correct)1.3.dp else .75.dp,if(chosen||correct)accent else MaterialTheme.colorScheme.outline,RoundedCornerShape(15.dp))
                            .clickable(enabled=!submitted&&!saving) {
                                answers[qid]=letter;view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);saveNow()
                            }.padding(14.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(29.dp).clip(CircleShape)
                                .background(if(chosen||correct)accent else MaterialTheme.colorScheme.surfaceVariant),contentAlignment=Alignment.Center) {
                                Text(letter,fontWeight=FontWeight.SemiBold,color=if(chosen||correct)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                            }
                            Column(Modifier.weight(1f)){RichStudyText(options.text(letter),16)}
                            if(chosen||correct)Icon(Icons.Outlined.CheckCircle,null,Modifier.size(19.dp),tint=accent)
                        }
                    }
                    if(submitted) {
                        SectionLabel("题目解析")
                        Text("参考答案  ${q.text("answer")}　你的选择  ${answers[qid]?:"未答"}",color=MaterialTheme.colorScheme.secondary,fontWeight=FontWeight.Medium)
                        if(q.optBoolean("disputed"))Text("此题存在答案争议",color=MaterialTheme.colorScheme.error)
                        RichStudyText(q.text("analysis"),15)
                        q.strings("analysisImgs").forEach{AssetImage(it)}
                    }
                }
                Text(paper.text("sourceNote"),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=16.sp)
                if(!submitted&&!paper.optBoolean("isVirtual")) TextButton(onClick={leave(true)}){Text("完整排版 / 高级操作（兼容版）")}
                Spacer(Modifier.height(10.dp))
            }
            HorizontalDivider(color=MaterialTheme.colorScheme.outline)
            Row(Modifier.fillMaxWidth().padding(13.dp),horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                OutlinedButton(onClick={index--},enabled=index>0,shape=RoundedCornerShape(14.dp)){Text("上一题")}
                OutlinedButton(onClick={showSheet=true},modifier=Modifier.weight(1f),shape=RoundedCornerShape(14.dp)){Text("答题卡")}
                if(index<questions.lastIndex)InkButton("下一题",enabled=!saving){index++}
                else InkButton(if(submitted)"报告" else "交卷",enabled=!saving){if(submitted)showReport=true else confirm=true}
            }
        }
    }
    if(showSheet) ModalBottomSheet(onDismissRequest={showSheet=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Text("答题卡",fontSize=23.sp,fontWeight=FontWeight.Bold)
            Text("已答 $answered / ${questions.size} · 存疑 ${marks.count{it.value}}",color=MaterialTheme.colorScheme.onSurfaceVariant,fontSize=13.sp)
            LazyVerticalGrid(GridCells.Adaptive(46.dp),modifier=Modifier.heightIn(max=285.dp),horizontalArrangement=Arrangement.spacedBy(7.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                items(questions.size){i->
                    val k=questions[i].text("id"); val done=!(if(essayMode)essays[k] else answers[k]).isNullOrBlank()
                    val fill=if(i==index)MaterialTheme.colorScheme.primary else if(done)MaterialTheme.colorScheme.secondary.copy(alpha=.18f) else MaterialTheme.colorScheme.surfaceVariant
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(fill)
                        .border(if(marks[k]==true)2.dp else 0.dp,if(marks[k]==true)Color(0xFFC09144) else Color.Transparent,RoundedCornerShape(10.dp))
                        .clickable{index=i;showSheet=false;showReport=false},contentAlignment=Alignment.Center) {
                        Text("${i+1}",fontSize=13.sp,color=if(i==index)MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            InkButton(if(submitted)"查看报告" else "交卷",Modifier.fillMaxWidth(),!saving){showSheet=false;if(submitted)showReport=true else confirm=true}
            Spacer(Modifier.height(14.dp))
        }
    }
    if(showMaterial) ModalBottomSheet(onDismissRequest={showMaterial=false},sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().heightIn(max=650.dp).verticalScroll(rememberScrollState()).padding(22.dp),
            verticalArrangement=Arrangement.spacedBy(14.dp)) {
            Text("给定资料",fontSize=23.sp,fontWeight=FontWeight.Bold)
            related.forEach {m->
                Text(m.text("title"),fontWeight=FontWeight.SemiBold)
                RichStudyText(m.text("html"),16)
                m.strings("paragraphs").forEach{RichStudyText(it,16)}
                m.strings("imgs").forEach{AssetImage(it)}
            }
            InkButton("返回作答",Modifier.fillMaxWidth()){showMaterial=false}
        }
    }
    if(confirm)AlertDialog(onDismissRequest={if(!saving)confirm=false},title={Text("确认交卷？")},
        text={Text("已作答 $answered / ${questions.size} 题，未作答 ${questions.size-answered} 题。交卷后可查看参考解析。")},
        confirmButton={TextButton(enabled=!saving,onClick={
            work.launch {
                saving=true
                try {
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
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).border(.75.dp,MaterialTheme.colorScheme.outline,RoundedCornerShape(12.dp))
        .horizontalScroll(rememberScrollState())) {
        rows.forEachIndexed{ri,row->
            Row(Modifier.background(if(ri==0)MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface)){
                row.forEach {cell->Box(Modifier.width(126.dp).heightIn(min=40.dp)
                    .border(.5.dp,MaterialTheme.colorScheme.outlineVariant).padding(9.dp)){
                    RichStudyText(cell, minOf(fontSize,13))
                }}
            }
        }
    }
    Text("表格可横向滑动；需要原始复杂排版时使用兼容版。",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun NativeReadableText(raw:String,fontSize:Int) {
    val content=remember(raw){
        if(raw.contains(Regex("<[a-zA-Z][^>]*>"))) HtmlCompat.fromHtml(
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
    if(b==null) { Text("配图加载中或需在兼容版查看",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant) }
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
