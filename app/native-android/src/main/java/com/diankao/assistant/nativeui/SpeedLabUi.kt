package com.diankao.assistant.nativeui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private fun day(ms:Long)=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT).format(Date(ms))
private fun todayRuns(rows:List<JSONObject>)=rows.filter{it.text("status")=="complete"&&day(it.optLong("completedAt",stamp(it)))==day(System.currentTimeMillis())}
@Composable internal fun SpeedLabCard(repo:StudyRepository,onOpen:()->Unit){
    var records by remember{mutableStateOf(emptyList<JSONObject>())}
    LaunchedEffect(Unit){runCatching{repo.speedRuns()}.onSuccess{records=it.filter{SpeedEngine.domain(it)=="speed"}}}
    val today=todayRuns(records).flatMap{it.items("results")}
    CardGroup(Modifier.clickable(onClick=onOpen)){
        Row(Modifier.padding(17.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(48.dp).background(Color(0xFFF2E3CC),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                Icon(Icons.Outlined.Speed,null,tint=Color(0xFF9A6730),modifier=Modifier.size(27.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                Text("速算训练 · 找计算手感",fontSize=17.sp,fontWeight=FontWeight.Bold)
                Text(SpeedEngine.speedTypes.size.toString()+" 类原创随机题 · "+(if(today.isEmpty())"每日3分钟热身" else "今日答对 "+today.count(SpeedEngine::accurate)+"/"+today.size+" 题"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight,null)
        }
    }
}
@Composable internal fun SpeedLabPage(repo:StudyRepository,onBack:()->Unit,domain:String="speed"){
    val scope=rememberCoroutineScope()
    var history by remember{mutableStateOf(emptyList<JSONObject>())}
    var active by remember{mutableStateOf<JSONObject?>(null)}
    var summary by remember{mutableStateOf<JSONObject?>(null)}
    var historyMode by rememberSaveable{mutableStateOf(false)}
    var group by rememberSaveable{mutableStateOf(if(domain=="sequence")"数字推理" else "基础口算")}
    var selected by rememberSaveable{mutableStateOf(arrayListOf(if(domain=="sequence")"seqBase" else "add2"))}
    var mix by rememberSaveable{mutableStateOf(false)}
    var difficulty by rememberSaveable{mutableIntStateOf(2)}
    var mode by rememberSaveable{mutableStateOf("count")}
    var countLimit by rememberSaveable{mutableIntStateOf(10)}
    var customCount by rememberSaveable{mutableStateOf(false)}
    var customRaw by rememberSaveable{mutableStateOf("10")}
    var timeLimit by rememberSaveable{mutableIntStateOf(60)}
    var keyboard by rememberSaveable{mutableStateOf("forward")}
    var direction by rememberSaveable{mutableStateOf("normal")}
    var settingsOpen by rememberSaveable{mutableStateOf(false)}
    var presentation by rememberSaveable{mutableStateOf("formula")}
    val types=if(domain=="sequence")SequenceDrills.types else SpeedEngine.speedTypes
    val groupNames=if(domain=="sequence")listOf("数字推理")else SpeedEngine.groups
    var busy by remember{mutableStateOf(false)}
    var loaded by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    suspend fun refresh(){history=repo.speedRuns().filter{SpeedEngine.domain(it)==domain};loaded=true}
    LaunchedEffect(Unit){try{
        val prefs=repo.settings().optJSONObject("ui")?.optJSONObject("drill_"+domain)
        if(prefs!=null){
            difficulty=prefs.optInt("difficulty",2).coerceIn(1,3)
            mode=prefs.text("mode").takeIf{it in listOf("count","time")}?:mode
            countLimit=prefs.optInt("count",10).coerceIn(1,100);customRaw=countLimit.toString();customCount=countLimit !in listOf(5,10,15,20,25,30,50)
            timeLimit=prefs.optInt("time",60).takeIf{it in listOf(30,60,180,300)}?:60
            keyboard=prefs.text("keyboard").takeIf{it in listOf("forward","reverse","shuffle")}?:keyboard
            direction=prefs.text("direction").takeIf{it in listOf("normal","units")}?:direction
            presentation=prefs.text("presentation").takeIf{it in listOf("formula","material","choice")}?:presentation
            group=prefs.text("group").takeIf{it in groupNames}?:group
            val saved=prefs.strings("selected").filter{SpeedEngine.domainOf(it)==domain&&SpeedEngine.type(it)!=null}
            if(saved.isNotEmpty()){selected=ArrayList(saved);mix=saved.size>1||prefs.optBoolean("mix")}
        }
        refresh()
    }catch(e:Exception){error=e.message?:"训练记录暂不可用"}}
    LaunchedEffect(loaded,difficulty,mode,countLimit,timeLimit,keyboard,direction,presentation,group,selected,mix){
        if(loaded){
            kotlinx.coroutines.delay(400)
            runCatching{repo.saveSettings(json("ui" to json("drill_"+domain to json("difficulty" to difficulty,"mode" to mode,"count" to countLimit,"time" to timeLimit,"keyboard" to keyboard,"direction" to direction,"presentation" to presentation,"group" to group,"selected" to org.json.JSONArray(selected),"mix" to mix))))}
        }
    }
    val draft=history.firstOrNull{it.text("status")=="active"}
    fun start(kinds:List<String>,modeOverride:String=mode,limitOverride:Int=if(mode=="count")countLimit else timeLimit,replay:List<JSONObject> = emptyList(),level:Int=difficulty,keyOrder:String=keyboard,entryDirection:String=direction,displayStyle:String=presentation){
        if(busy||!loaded)return
        if(draft!=null){error="还有未完成的训练，请先继续或结束本轮。";return}
        if(kinds.isEmpty())return
        scope.launch{
            busy=true
            try{val new=SpeedEngine.newRun(kinds,level,modeOverride,limitOverride,keyOrder,entryDirection,replay=replay,presentation=displayStyle);repo.saveSpeedRun(new);active=new;summary=null;error=""}
            catch(e:Exception){error=e.message?:"启动失败"}finally{busy=false}
        }
    }
    if(active!=null){
        val a=active!!
        key(a.text("id")){
            SpeedRunScreen(repo,a,onLeave={active=null;scope.launch{runCatching{refresh()}}},onComplete={record->summary=record;active=null;scope.launch{runCatching{refresh()}}})
        }
        return
    }
    if(summary!=null){
        val s=summary!!
        SpeedSummaryPage(s,history,onBack={summary=null},onRetry={qs->
            val kinds=qs.map{it.text("type")}.distinct()
            start(kinds,"count",qs.size,replay=qs,level=s.optInt("difficulty",2),keyOrder=s.text("keyboard"),entryDirection=s.text("direction"),displayStyle=s.text("presentation"))
        },onAgain={start(s.strings("kinds"),s.text("mode"),s.optInt("limit"),level=s.optInt("difficulty",2),keyOrder=s.text("keyboard"),entryDirection=s.text("direction"),displayStyle=s.text("presentation"))},error=error)
        return
    }
    BackHandler(onBack=onBack)
    Column(Modifier.fillMaxSize()){
        NativePageTitle(if(domain=="sequence")"数字推理训练" else "速算训练","原创随机生成 · 离线练习 · 不计入真题掌握度",onBack)
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=5.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Pill("训练",!historyMode,{historyMode=false},Modifier.weight(1f))
            Pill("训练记录",historyMode,{historyMode=true},Modifier.weight(1f))
        }
        if(error.isNotBlank())Text(error,Modifier.padding(horizontal=17.dp,vertical=6.dp),fontSize=13.sp,color=MaterialTheme.colorScheme.error)
        if(historyMode){
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{SpeedWeek(history)}
                item{SectionLabel("最近训练 · 同一题型与难度比较")}
                if(history.none{it.text("status")=="complete"})item{CardGroup{Text("完成一次练习后，这里会出现你的真实速度与正确率。",Modifier.padding(18.dp),fontSize=14.sp,lineHeight=22.sp)}}
                items(history.filter{it.text("status")=="complete"}.take(80),key={it.text("id")}){row->
                    CardGroup(Modifier.clickable{summary=row}){
                        Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Text(SpeedEngine.label(row),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                                Text(SimpleDateFormat("MM-dd HH:mm",Locale.ROOT).format(Date(stamp(row)))+" · "+SpeedEngine.difficultyLabel(row.optInt("difficulty"))+" · "+(if(row.items("replay").isEmpty())"新题" else "错题复练"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(row.items("results").size.toString()+" 题 · "+speedTime(row.optLong("elapsedMs"))+" · 正确率 "+SpeedEngine.percent(row)+"%",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                            }
                            Icon(Icons.Outlined.ChevronRight,null)
                        }
                    }
                }
            }
        }else{
            LazyColumn(Modifier.weight(1f),contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF174839),Color(0xFF44826B))),RoundedCornerShape(22.dp)).padding(20.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                        Text(if(domain=="sequence")"从数列中寻找规律" else "先把计算练成下意识",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Color.White)
                        Text(if(domain=="sequence")"等差、递推、周期等十类原创数列。先推导预期规律，再输入答案。" else "无需找材料，专练计算。短时间、高频率、先准确再提速。",fontSize=14.sp,lineHeight=21.sp,color=Color(0xFFE1F1E9))
                        val recent=todayRuns(history).flatMap{it.items("results")}
                        Text("今日 "+recent.size+" 题 · 答对 "+recent.count(SpeedEngine::accurate)+" 题",fontSize=12.sp,color=Color(0xFFE1F1E9))
                        Button(onClick={start(SpeedEngine.recommended(history,difficulty,domain),"time",180)},enabled=!busy&&draft==null&&loaded,modifier=Modifier.fillMaxWidth(),colors=ButtonDefaults.buttonColors(containerColor=Color.White,contentColor=Color(0xFF245A49))){
                            Text("智能热身 · 3 分钟",fontWeight=FontWeight.Bold)
                        }
                    }
                }
                if(draft!=null)item{
                    CardGroup{
                        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Text("未完成训练",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                            Text(SpeedEngine.label(draft)+" · 已处理 "+draft.items("results").size+" 题 · "+speedTime(draft.optLong("elapsedMs")),fontSize=13.sp)
                            InkButton("继续上次速算",Modifier.fillMaxWidth()){active=draft}
                            TextButton(onClick={
                                if(!busy)scope.launch{busy=true;try{val r=SpeedEngine.finish(draft,draft.optLong("elapsedMs"));repo.saveSpeedRun(r);refresh();summary=r}catch(e:Exception){error=e.message?:"结束失败"}finally{busy=false}}
                            }){Text("结束本轮并保留记录")}
                        }
                    }
                }
                item{
                    CardGroup{
                        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                            SectionLabel("训练方式")
                            Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                Pill("定量练习",mode=="count",{mode="count"},Modifier.weight(1f))
                                Pill("限时冲刺",mode=="time",{mode="time"},Modifier.weight(1f))
                            }
                            LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                if(mode=="count"){
                                    items(listOf(5,10,15,20,25,30,50)){n->Pill("$n 题",!customCount&&countLimit==n,{countLimit=n;customCount=false;customRaw=n.toString()})}
                                    item{Pill("自定义",customCount,{customCount=true;customRaw=countLimit.toString()})}
                                }
                                else items(listOf(30,60,180,300)){n->Pill(if(n<60)"$n 秒" else (n/60).toString()+" 分钟",timeLimit==n,{timeLimit=n})}
                            }
                            if(mode=="count"&&customCount)OutlinedTextField(customRaw,{v->customRaw=v.filter(Char::isDigit).take(3);customRaw.toIntOrNull()?.takeIf{it in 1..100}?.let{countLimit=it}},modifier=Modifier.fillMaxWidth(),singleLine=true,
                                label={Text("自定义题量（1–100）")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number),isError=customRaw.toIntOrNull()?.let{it !in 1..100}?:true)
                            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                (1..3).forEach{n->Pill(SpeedEngine.difficultyLabel(n),difficulty==n,{difficulty=n},Modifier.weight(1f))}
                            }
                            if(domain=="speed"&&(group=="资料专项"||selected.any{SpeedEngine.type(it)?.group=="资料专项"})){
                                SectionLabel("资料题呈现方式")
                                LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                                    items(listOf("formula" to "公式填空","material" to "图表填空","choice" to "实战选择")){(k,v)->Pill(v,presentation==k,{presentation=k})}
                                }
                            }
                            Row(Modifier.fillMaxWidth().clickable{settingsOpen=!settingsOpen},verticalAlignment=Alignment.CenterVertically){
                                Text("键盘："+when(keyboard){"reverse"->"倒序";"shuffle"->"乱序";else->"正序"}+" · "+if(direction=="units")"个位优先" else "高位优先",fontSize=13.sp,modifier=Modifier.weight(1f))
                                Icon(if(settingsOpen)Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,null)
                            }
                            if(settingsOpen){
                                SectionLabel("数字键位顺序")
                                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    listOf("forward" to "正序","reverse" to "倒序","shuffle" to "乱序").forEach{(k,v)->Pill(v,keyboard==k,{keyboard=k},Modifier.weight(1f))}
                                }
                                SectionLabel("整数答案输入方向")
                                Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                                    Pill("从高位",direction=="normal",{direction="normal"},Modifier.weight(1f))
                                    Pill("从个位",direction=="units",{direction="units"},Modifier.weight(1f))
                                }
                                Text("例如答案123，从个位输入3、2、1，屏幕显示123；小数及估算题使用正常方向。乱序键盘每题固定，不会在输入中变化。",fontSize=12.sp,lineHeight=18.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
                item{
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text("选择专项",fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        FilterChip(selected=mix,onClick={mix=!mix;if(!mix&&selected.size>1)selected=arrayListOf(selected.first())},label={Text("自定义组合")})
                    }
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        items(groupNames){g->Pill(g,group==g,{group=g})}
                    }
                    Text(if(mix)"已选 "+selected.size+" 类，可跨分类选择" else "直接点击一种训练题型",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(vertical=7.dp))
                }
                items(types.filter{it.group==group}.chunked(2),key={it.first().id}){pair->
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(9.dp)){
                        pair.forEach{kind->
                            val chosen=kind.id in selected
                            val c=MaterialTheme.colorScheme
                            Surface(Modifier.weight(1f).heightIn(min=94.dp).clickable{
                                selected=if(mix){if(chosen)ArrayList(selected.filter{it!=kind.id}) else ArrayList(selected+kind.id)}else arrayListOf(kind.id)
                            },shape=RoundedCornerShape(15.dp),color=if(chosen)c.secondary.copy(alpha=.16f) else c.surface,
                                border=BorderStroke(if(chosen)1.5.dp else .75.dp,if(chosen)c.secondary else c.outline)){
                                Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                                    Row(verticalAlignment=Alignment.CenterVertically){
                                        Text(kind.title,fontSize=15.sp,fontWeight=FontWeight.SemiBold,modifier=Modifier.weight(1f))
                                        if(chosen)Icon(Icons.Outlined.CheckCircle,null,tint=c.secondary,modifier=Modifier.size(17.dp))
                                    }
                                    Text(kind.note,fontSize=11.sp,lineHeight=17.sp,color=c.onSurfaceVariant)
                                }
                            }
                        }
                        if(pair.size<2)Spacer(Modifier.weight(1f))
                    }
                }
                item{SpeedWeek(history)}
            }
            Surface(color=MaterialTheme.colorScheme.surface,shadowElevation=6.dp){
                Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                    Text(if(selected.isEmpty())"请选择题型" else if(selected.size==1)SpeedEngine.type(selected.first())?.title.orEmpty() else "组合 "+selected.size+" 类",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                    InkButton("开始练习 · "+if(mode=="count")"$countLimit 题" else if(timeLimit<60)"$timeLimit 秒" else (timeLimit/60).toString()+" 分钟",
                        Modifier.fillMaxWidth(),enabled=selected.isNotEmpty()&&draft==null&&!busy&&loaded&&(mode!="count"||!customCount||customRaw.toIntOrNull()?.let{it in 1..100}==true)){start(selected)}
                }
            }
        }
    }
}
@Composable private fun SpeedWeek(history:List<JSONObject>){
    val complete=history.filter{it.text("status")=="complete"}
    val cal=Calendar.getInstance()
    val now=day(cal.timeInMillis)
    val days=(6 downTo 0).map{offset->(cal.clone() as Calendar).apply{add(Calendar.DAY_OF_YEAR,-offset)}.time}
    val hist=days.map{d->complete.filter{day(it.optLong("completedAt",stamp(it)))==day(d.time)}.flatMap{it.items("results")}}
    val max=hist.maxOfOrNull{it.size}?.coerceAtLeast(1)?:1
    CardGroup{
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            SectionLabel("近7天练习趋势")
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                hist.forEachIndexed{i,rows->
                    val correct=rows.count(SpeedEngine::accurate)
                    val total=rows.size
                    val width=if(total==0)0f else total.toFloat()/max
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                        Text(if(total==0)"—" else (100*correct/total).toString()+"%",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Box(Modifier.fillMaxWidth().height(55.dp),contentAlignment=Alignment.BottomCenter){
                            Column(Modifier.width(18.dp).fillMaxHeight(width.coerceAtLeast(.03f)).clip(RoundedCornerShape(4.dp))){
                                if(total>correct)Box(Modifier.fillMaxWidth().weight((total-correct).toFloat()).background(MaterialTheme.colorScheme.error.copy(alpha=.45f)))
                                if(correct>0)Box(Modifier.fillMaxWidth().weight(correct.toFloat()).background(MaterialTheme.colorScheme.secondary))
                                if(total==0)Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.outline))
                            }
                        }
                        Text(total.toString(),fontSize=11.sp,fontWeight=FontWeight.Medium)
                        Text(if(day(days[i].time)==now)"今" else SimpleDateFormat("E",Locale.CHINESE).format(days[i]).takeLast(1),fontSize=11.sp)
                    }
                }
            }
            Text("显示每日正确率与已处理题数（含跳过），用于观察坚持情况，不与行测真题分数混算。",fontSize=11.sp,lineHeight=17.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable private fun SpeedSummaryPage(run:JSONObject,history:List<JSONObject>,onBack:()->Unit,onRetry:(List<JSONObject>)->Unit,onAgain:()->Unit,error:String){
    BackHandler(onBack=onBack)
    val rows=run.items("results")
    val correct=rows.count(SpeedEngine::accurate)
    val wrong=rows.filterNot(SpeedEngine::accurate)
    val skipped=rows.count{it.optBoolean("skipped")}
    var filter by rememberSaveable{mutableStateOf("wrong")}
    val minutes=run.optLong("elapsedMs")/60000.0
    val full=if(run.text("mode")=="count")rows.size>=run.optInt("limit") else run.optLong("elapsedMs")>=run.optInt("limit")*1000L
    val comparable=history.filter{it.text("status")=="complete"&&it.text("id")!=run.text("id")&&it.optInt("difficulty")==run.optInt("difficulty")&&
        it.text("mode")==run.text("mode")&&it.optInt("limit")==run.optInt("limit")&&it.strings("kinds")==run.strings("kinds")&&it.text("keyboard")==run.text("keyboard")&&it.text("direction")==run.text("direction")&&it.text("presentation").ifBlank{"formula"}==run.text("presentation").ifBlank{"formula"}&&it.items("replay").isEmpty()&&SpeedEngine.percent(it)>=90&&
        (if(it.text("mode")=="count")it.items("results").size>=it.optInt("limit") else it.optLong("elapsedMs")>=it.optInt("limit")*1000L)}
    val bestLabel=if(full&&run.items("replay").isEmpty()&&rows.isNotEmpty()&&SpeedEngine.percent(run)>=90){
        if(run.text("mode")=="count"){
            if(comparable.isEmpty())"已建立本配置的个人基线" else if(run.optLong("elapsedMs")<comparable.minOf{it.optLong("elapsedMs")})"本配置用时创新低" else "本配置历史最佳 "+speedTime(comparable.minOf{it.optLong("elapsedMs")})
        }else{
            if(comparable.isEmpty())"已建立本配置的个人基线" else if(correct>comparable.maxOf{it.items("results").count(SpeedEngine::accurate)})"本配置正确题数创新高" else "本配置历史最佳 "+comparable.maxOf{it.items("results").count(SpeedEngine::accurate)}+" 道正确"
        }
    }else "积累同题型、同难度、同训练设置的90%以上正确率完整训练"
    Column(Modifier.fillMaxSize()){
        NativePageTitle(if(SpeedEngine.domain(run)=="sequence")"数字推理总结" else "速算总结",SpeedEngine.label(run)+" · "+SpeedEngine.difficultyLabel(run.optInt("difficulty")),onBack)
        LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            item{
                Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123F35),Color(0xFF397867))),RoundedCornerShape(22.dp)).padding(19.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(if(rows.isEmpty())"本轮未作答" else "本轮训练已保存",fontSize=23.sp,color=Color.White,fontWeight=FontWeight.Bold)
                    Text(if(rows.isEmpty())"—" else SpeedEngine.percent(run).toString()+"%",fontSize=40.sp,fontWeight=FontWeight.Bold,color=Color.White)
                    Text("正确 $correct / "+rows.size+" · 跳过 $skipped · 用时 "+speedTime(run.optLong("elapsedMs")),fontSize=14.sp,color=Color(0xFFDDF1E8))
                    Text("答对题耗时中位数 "+(SpeedEngine.correctMedian(run)?.let{speedDecimal(it)+" 秒"}?:"—")+" · 每分钟答对 "+if(minutes>0)speedDecimal(correct/minutes)+" 题" else "—",fontSize=13.sp,color=Color(0xFFDDF1E8))
                    Text(bestLabel,fontSize=12.sp,color=Color(0xFFDDF1E8),lineHeight=19.sp)
                }
                if(error.isNotBlank())Text(error,fontSize=12.sp,color=MaterialTheme.colorScheme.error)
            }
            item{
                CardGroup{Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    SectionLabel("分题型反馈")
                    rows.groupBy{it.optJSONObject("problem")?.text("type").orEmpty()}.forEach{(kind,rs)->
                        val good=rs.count(SpeedEngine::accurate)
                        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                            Text(SpeedEngine.type(kind)?.title.orEmpty(),fontSize=13.sp,modifier=Modifier.weight(1f))
                            Text("$good / "+rs.size+" 正确",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                        }
                        StudyProgress(good.toFloat()/rs.size.coerceAtLeast(1))
                    }
                    if(wrong.isNotEmpty())InkButton("错题再练 · "+wrong.size+" 题",Modifier.fillMaxWidth()){onRetry(wrong.mapNotNull{it.optJSONObject("problem")})}
                    OutlinedButton(onClick=onAgain,modifier=Modifier.fillMaxWidth()){Text("重新来一轮 · 随机新题")}
                    Text("错题复练不会计入新题个人最佳；训练数据独立于真题能力图谱。",fontSize=11.sp,lineHeight=17.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }}
            }
            item{Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){Pill("错题 / 跳过",filter=="wrong",{filter="wrong"});Pill("全部",filter=="all",{filter="all"})}}
            val shown=if(filter=="wrong")wrong else rows
            if(shown.isEmpty())item{Text(if(rows.isEmpty())"暂无作答记录" else "本轮没有错题",Modifier.padding(16.dp),color=MaterialTheme.colorScheme.secondary)}
            items(shown){r->
                val p=r.optJSONObject("problem")?:JSONObject()
                CardGroup{Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                    Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()){
                        Text(SpeedEngine.type(p.text("type"))?.title.orEmpty(),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(if(r.optBoolean("correct"))"正确" else if(r.optBoolean("skipped"))"跳过" else "错误",fontSize=12.sp,color=if(r.optBoolean("correct"))MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error)
                    }
                    p.optJSONObject("material")?.let{GeneratedDataTable(it)}
                    Text(p.text("prompt"),fontSize=18.sp,fontWeight=FontWeight.Bold,lineHeight=25.sp)
                    Text("你的答案："+shownAnswer(r)+" · 参考："+SpeedEngine.answerLabel(p),fontSize=13.sp)
                    Text(p.text("explanation"),fontSize=13.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("用时 "+speedDecimal(r.optLong("timeMs")/1000.0)+"秒",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }}
            }
        }
    }
}

@Composable internal fun SequenceLabCard(onOpen:()->Unit){
    CardGroup(Modifier.clickable(onClick=onOpen)){
        Row(Modifier.padding(17.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(48.dp).background(Color(0xFFDEE7F4),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                Icon(Icons.Outlined.Calculate,null,tint=Color(0xFF48658C),modifier=Modifier.size(27.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                Text("数字推理训练",fontSize=17.sp,fontWeight=FontWeight.Bold)
                Text("10 类原创数列 · 专项或自定义组合",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight,null)
        }
    }
}
