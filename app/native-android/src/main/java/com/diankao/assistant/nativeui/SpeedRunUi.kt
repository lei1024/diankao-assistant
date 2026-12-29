package com.diankao.assistant.nativeui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.util.Locale

internal fun speedTime(ms:Long):String {
    val sec=(ms.coerceAtLeast(0)/1000)
    return "%02d:%02d".format(Locale.ROOT,sec/60,sec%60)
}
internal fun speedDecimal(n:Double)=String.format(Locale.ROOT,"%.1f",n)
@Composable internal fun SpeedRunScreen(repo:StudyRepository,initial:JSONObject,onLeave:()->Unit,onComplete:(JSONObject)->Unit){
    val scope=rememberCoroutineScope()
    val mutex=remember{Mutex()}
    var run by remember{mutableStateOf(initial.copyJson())}
    var elapsed by remember{mutableLongStateOf(initial.optLong("elapsedMs"))}
    var raw by remember{mutableStateOf(initial.text("input"))}
    var paused by remember{mutableStateOf(false)}
    var foreground by remember{mutableStateOf(true)}
    var exitDialog by remember{mutableStateOf(false)}
    var finishing by remember{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    val feedback=run.optBoolean("feedback")
    val results=run.items("results")
    val last=results.lastOrNull()
    val p=remember(run){if(run.optBoolean("feedback"))run.items("results").last().getJSONObject("problem")else SpeedEngine.next(run)}
    val timed=run.text("mode")=="time"
    val limit=run.optInt("limit")
    val timeLimit=limit*1000L
    val running=foreground&&!paused&&!exitDialog&&!finishing
    val units=run.text("direction")=="units"&&SpeedEngine.unitInputAllowed(p)
    val entered=SpeedEngine.entered(raw,units,p)
    val done=results.count(SpeedEngine::accurate)
    fun snapshot()=run.copyJson().put("elapsedMs",elapsed).put("input",raw).put("updatedAt",System.currentTimeMillis())
    suspend fun flush(){
        mutex.withLock{repo.saveSpeedRun(snapshot())}
    }
    fun save(){scope.launch{try{flush();error=""}catch(e:Exception){error=e.message?:"保存失败"}}}
    fun finish(){
        if(finishing)return
        finishing=true
        scope.launch{
            try{
                val final=SpeedEngine.finish(snapshot(),elapsed)
                mutex.withLock{repo.saveSpeedRun(final)}
                onComplete(final)
            }catch(e:Exception){finishing=false;error=e.message?:"保存总结失败"}
        }
    }
    fun next(){
        if(finishing||!run.optBoolean("feedback"))return
        if(SpeedEngine.exhausted(snapshot())){finish();return}
        run=SpeedEngine.advance(run,elapsed);raw="";save()
    }
    fun submit(value:String,skip:Boolean=false){
        if(run.optBoolean("feedback")||finishing||paused||exitDialog)return
        if(timed&&elapsed>=timeLimit){finish();return}
        if(!skip&&!SpeedEngine.validInput(p,value))return
        run=SpeedEngine.record(run,value,skip,elapsed);raw="";save()
    }
    fun leave(){
        if(finishing)return
        finishing=true
        scope.launch{try{flush();onLeave()}catch(e:Exception){error=e.message?:"保存失败";finishing=false}}
    }
    BackHandler{exitDialog=true}
    LifecycleResumeEffect(Unit){
        foreground=true
        onPauseOrDispose{foreground=false;save()}
    }
    LaunchedEffect(running) {
        if(running){
            var prev=SystemClock.elapsedRealtime()
            var lastSaved=elapsed
            while(true){
                delay(100)
                val now=SystemClock.elapsedRealtime()
                val delta=(now-prev).coerceAtLeast(0);prev=now
                elapsed=(elapsed+delta).let{if(timed)it.coerceAtMost(timeLimit)else it}
                if(elapsed-lastSaved>=3000){lastSaved=elapsed;save()}
                if(timed&&elapsed>=timeLimit){finish();break}
            }
        }
    }
    LaunchedEffect(raw){delay(450);if(!finishing)save()}
    LaunchedEffect(feedback,results.size,running){
        // A correct problem advances hands-free; incorrect/skip waits for explicit review.
        if(feedback&&running&&last?.optBoolean("correct")==true){delay(280);next()}
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)){
        Row(Modifier.fillMaxWidth().padding(horizontal=8.dp,vertical=5.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={exitDialog=true}){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"返回")}
            Column(Modifier.weight(1f)){
                Text(SpeedEngine.label(run),fontSize=17.sp,fontWeight=FontWeight.Bold,maxLines=1)
                Text(SpeedEngine.difficultyLabel(run.optInt("difficulty"))+" · "+(if(timed)"限时冲刺" else "定量练习"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(if(timed)speedTime((timeLimit-elapsed).coerceAtLeast(0)+999L)else speedTime(elapsed),fontSize=23.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
            IconButton(onClick={paused=!paused;if(paused)save()},enabled=!finishing){Icon(if(paused)Icons.Outlined.PlayArrow else Icons.Outlined.Pause,if(paused)"继续计时" else "暂停计时")}
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=5.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Text(if(timed)"已处理 "+results.size+" 题" else "已处理 "+results.size+" / "+limit+" 题",fontSize=13.sp)
            Text("答对 $done · "+(if(results.isNotEmpty())SpeedEngine.percent(run).toString()+"%" else "待作答"),fontSize=13.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.secondary)
        }
        StudyProgress(if(timed)(elapsed.toFloat()/timeLimit).coerceIn(0f,1f)else results.size.toFloat()/limit,Modifier.padding(horizontal=18.dp,vertical=6.dp))
        if(error.isNotBlank())Text(error,Modifier.padding(horizontal=18.dp,vertical=3.dp),fontSize=12.sp,color=MaterialTheme.colorScheme.error)
        if(paused){
            Column(Modifier.weight(1f).fillMaxWidth().padding(22.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                Icon(Icons.Outlined.TimerOff,null,Modifier.size(64.dp),tint=MaterialTheme.colorScheme.secondary)
                Text("训练已暂停",fontSize=24.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(vertical=12.dp))
                Text("离开应用或暂停时不计入训练时间。",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(20.dp))
                InkButton("继续训练",Modifier.fillMaxWidth()){paused=false}
                TextButton(onClick={exitDialog=true}){Text("本轮结束")}
            }
        }else{
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal=17.dp,vertical=9.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                CardGroup{
                    Column(Modifier.fillMaxWidth().padding(18.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                            Text("第 "+(if(feedback)results.size else results.size+1)+" 题",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                            Text(SpeedEngine.type(p.text("type"))?.title.orEmpty(),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        p.optJSONObject("material")?.let{GeneratedDataTable(it)}
                        Text(p.text("prompt"),fontSize=if(p.text("prompt").contains("\n"))26.sp else 33.sp, fontWeight=FontWeight.Bold,lineHeight=37.sp,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth().padding(vertical=8.dp))
                        Text(p.text("instruction"),fontSize=12.sp,lineHeight=18.sp,textAlign=TextAlign.Center,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        if(!feedback&&p.text("mode")=="number"){
                            Surface(color=MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(13.dp),modifier=Modifier.fillMaxWidth()){
                                Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                                    Text(if(raw.isEmpty())"输入答案" else entered,fontSize=if(raw.isEmpty())18.sp else 31.sp,fontWeight=FontWeight.Bold,
                                        color=if(raw.isEmpty())MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.secondary,modifier=Modifier.weight(1f))
                                    Text(p.text("unit"),fontSize=18.sp,fontWeight=FontWeight.SemiBold)
                                }
                            }
                            if(units)Text("个位→高位输入 · 当前答案已反向排列",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                        }
                        if(feedback&&last!=null){
                            val correct=last.optBoolean("correct")
                            val color=if(correct)MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Icon(if(correct)Icons.Outlined.CheckCircle else Icons.Outlined.Info,null,tint=color)
                                Spacer(Modifier.width(7.dp));Text(if(correct)"正确！" else if(last.optBoolean("skipped"))"已跳过" else "再练一次",fontSize=20.sp,fontWeight=FontWeight.Bold,color=color)
                            }
                            if(!correct||p.optBoolean("estimate")){
                                Text("参考："+SpeedEngine.answerLabel(p),fontSize=22.sp,fontWeight=FontWeight.Bold,color=color)
                                if(!last.optBoolean("skipped"))Text("你的答案："+shownAnswer(last),fontSize=14.sp)
                                Text(p.text("explanation"),fontSize=14.sp,lineHeight=22.sp)
                            }
                            Text("本题用时 "+speedDecimal(last.optLong("timeMs")/1000.0)+" 秒",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            if(feedback){
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                    InkButton(if(SpeedEngine.exhausted(snapshot()))"查看总结" else "下一题",Modifier.fillMaxWidth(),!finishing){next()}
                }
            }else if(p.text("mode")=="choice"){
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    val options=p.optJSONObject("options")?:JSONObject()
                    listOf(listOf("A","B"),listOf("C","D")).forEach{row->
                        Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){
                            row.forEach{letter->OutlinedButton(onClick={submit(letter)},modifier=Modifier.weight(1f).heightIn(min=61.dp),shape=RoundedCornerShape(12.dp)){
                                Text(letter+" · "+options.text(letter),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                            }}
                        }
                    }
                    TextButton(onClick={submit("",true)},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("跳过")}
                }
            }else if(p.text("mode")=="compare"){
                Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        InkButton("左 / 甲更大",Modifier.weight(1f)){submit("L")}
                        InkButton("右 / 乙更大",Modifier.weight(1f)){submit("R")}
                    }
                    OutlinedButton(onClick={submit("E")},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp)){Text("相等")}
                    TextButton(onClick={submit("",true)},modifier=Modifier.align(Alignment.CenterHorizontally)){Text("跳过")}
                }
            }else{
                val digits=remember(p.text("id"),run.text("keyboard")){SpeedEngine.keypad(run.text("keyboard"),run.optLong("seed")+results.size)}
                val decimal=p.optInt("scale")>0||p.optBoolean("estimate")
                fun key(k:String){
                    when(k){
                        "⌫"->raw=raw.dropLast(1)
                        "±"->raw=if(raw.startsWith("-"))raw.removePrefix("-") else "-"+raw
                        "."->if(decimal&&!raw.contains('.')&&raw.length<13)raw+=if(raw.isEmpty()||raw=="-")"0." else "."
                        "清空"->raw=""
                        else->if(raw.length<13)raw+=k
                    }
                }
                Column(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                    val rows=listOf(digits.take(3)+listOf("⌫"),digits.drop(3).take(3)+listOf("±"),digits.drop(6).take(3)+listOf("."))
                    for(row in rows)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        for(k in row)SpeedKey(k,Modifier.weight(1f),k!="."||decimal){key(k)}
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        SpeedKey("跳过",Modifier.weight(1f)){submit("",true)}
                        SpeedKey("0",Modifier.weight(1f)){key("0")}
                        SpeedKey("清空",Modifier.weight(1f)){key("清空")}
                        Button(onClick={submit(entered)},enabled=SpeedEngine.validInput(p,entered)&&!finishing,modifier=Modifier.weight(1.2f).height(57.dp),shape=RoundedCornerShape(12.dp),contentPadding=PaddingValues(horizontal=4.dp)){Text("确认",fontSize=16.sp,fontWeight=FontWeight.Bold)}
                    }
                }
            }
        }
    }
    if(exitDialog)AlertDialog(onDismissRequest={exitDialog=false},title={Text("暂停或结束本轮？")},text={Text("已输入的答案和当前计时保存在本机，可以稍后续练；结束本轮会保存已有成绩。")},
        confirmButton={TextButton(onClick={leave()}){Text("保存并退出")}},
        dismissButton={Row{TextButton(onClick={exitDialog=false}){Text("继续")};TextButton(onClick={finish()}){Text("结束本轮")}}})
}
@Composable private fun SpeedKey(label:String,modifier:Modifier=Modifier,enabled:Boolean=true,action:()->Unit){
    Surface(modifier=modifier.height(57.dp).clip(RoundedCornerShape(12.dp)).clickable(enabled=enabled,onClick=action),
        color=if(enabled)MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant,shape=RoundedCornerShape(12.dp),
        border=BorderStroke(.8.dp,MaterialTheme.colorScheme.outline)){
        Box(contentAlignment=Alignment.Center){
            Text(label,fontSize=if(label.length>1)15.sp else 26.sp,fontWeight=FontWeight.SemiBold,color=if(enabled)MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
internal fun shownAnswer(row:JSONObject):String{
    if(row.optBoolean("skipped"))return "跳过"
    if(row.optJSONObject("problem")?.text("mode")=="choice")return row.text("entered")+" · "+row.optJSONObject("problem")?.optJSONObject("options")?.text(row.text("entered")).orEmpty()
    return when(row.text("entered")){"L"->"左/甲更大";"R"->"右/乙更大";"E"->"相等";else->row.text("entered")+row.optJSONObject("problem")?.text("unit").orEmpty()}
}

@Composable internal fun GeneratedDataTable(material:JSONObject){
    val headers=material.strings("headers");val rows=material.optJSONArray("rows")?:return
    if(headers.isEmpty())return
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).border(.8.dp,MaterialTheme.colorScheme.outline,RoundedCornerShape(10.dp))){
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondary.copy(alpha=.15f)).padding(8.dp)){
            headers.forEach{Text(it,Modifier.weight(1f),fontSize=12.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center)}
        }
        for(i in 0 until rows.length()){
            val row=rows.optJSONArray(i)?:continue
            HorizontalDivider(thickness=.5.dp,color=MaterialTheme.colorScheme.outline)
            Row(Modifier.fillMaxWidth().background(if(i%2==0)MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant).padding(8.dp)){
                for(j in headers.indices)Text(row.optString(j),Modifier.weight(1f),fontSize=13.sp,lineHeight=18.sp,textAlign=TextAlign.Center)
            }
        }
    }
    Text("练习用模拟数据 · 非真实统计资料",fontSize=10.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
