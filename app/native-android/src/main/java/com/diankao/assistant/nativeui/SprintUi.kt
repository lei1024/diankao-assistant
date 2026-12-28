package com.diankao.assistant.nativeui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Timelapse
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONObject

@Composable
internal fun SprintCard(plan:JSONObject?,progress:SprintProgress?,onOpen:()->Unit){
    val c=MaterialTheme.colorScheme
    CardGroup{
        Column(Modifier.fillMaxWidth().padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                Box(Modifier.size(45.dp).clip(RoundedCornerShape(13.dp)).background(c.secondaryContainer),contentAlignment=Alignment.Center){
                    Icon(Icons.Outlined.Bolt,null,tint=c.onSecondaryContainer,modifier=Modifier.size(25.dp))
                }
                Column(Modifier.weight(1f)){
                    Text("智能冲刺",fontWeight=FontWeight.Bold,fontSize=19.sp)
                    Text(if(plan!=null&&progress!=null)"${plan.optInt("minutes")} 分钟 · 已完成 ${progress.done}/2 个训练阶段"
                        else "有 15、25 或 45 分钟？安排一次高效训练",fontSize=12.sp,color=c.onSurfaceVariant)
                }
            }
            if(plan!=null&&progress!=null) {
                StudyProgress(progress.done/2f)
                Text(if(progress.finished)"训练完成，查看本次总结"
                    else "下一步："+(progress.next?.phase?.label?:"准备"),fontSize=13.sp,color=c.onSurfaceVariant)
            }
            OutlinedButton(onOpen,modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(13.dp)){
                Text(if(plan==null)"安排一次冲刺" else if(progress?.finished==true)"完成冲刺总结" else "继续本次冲刺",fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.width(6.dp));Icon(Icons.Outlined.ChevronRight,null,Modifier.size(18.dp))
            }
        }
    }
}

@Composable private fun PhaseLine(number:Int,title:String,detail:String,done:Boolean,current:Boolean){
    val c=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
        .background(if(current)c.secondaryContainer.copy(alpha=.50f) else c.surfaceVariant.copy(alpha=.28f))
        .border(.75.dp,if(current)c.secondary else c.outlineVariant,RoundedCornerShape(14.dp)).padding(12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)){
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(if(done||current)c.secondary else c.surfaceVariant),contentAlignment=Alignment.Center){
            if(done)Icon(Icons.Outlined.CheckCircle,null,tint=c.onSecondary,modifier=Modifier.size(22.dp))
            else Text(number.toString().padStart(2,'0'),fontWeight=FontWeight.Bold,
                color=if(current)c.onSecondary else c.onSurface)
        }
        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
            Text(title,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
            Text(detail,fontSize=12.sp,color=c.onSurfaceVariant)
        }
        Text(if(done)"完成" else if(current)"当前" else "待开始",fontSize=12.sp,color=if(done||current)c.secondary else c.onSurfaceVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun SprintSheet(plan:JSONObject?,progress:SprintProgress?,last:JSONObject?,coach:CoachPlan,
    busy:Boolean,onDismiss:()->Unit,onCreate:(Int)->Unit,onStart:()->Unit,onFinish:()->Unit,onEnd:()->Unit){
    var minutes by rememberSaveable{mutableIntStateOf(25)}
    var endConfirm by remember{mutableStateOf(false)}
    val c=MaterialTheme.colorScheme
    val active=plan!=null&&progress!=null
    ModalBottomSheet(onDismissRequest=onDismiss,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),containerColor=c.surface){
        Column(Modifier.fillMaxWidth().heightIn(max=720.dp).verticalScroll(rememberScrollState()).padding(horizontal=20.dp,vertical=10.dp),
            verticalArrangement=Arrangement.spacedBy(13.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
                Icon(Icons.Outlined.Timelapse,null,tint=c.secondary,modifier=Modifier.size(28.dp))
                Text(if(active)"${plan!!.optInt("minutes")} 分钟冲刺" else "今天想投入多少时间？",fontSize=24.sp,fontWeight=FontWeight.Bold)
            }
            Text("先热身、再按表现自适应训练、最后复盘。记录自动保存，随时中断或继续。题组完整优先，题数及耗时为建议。",fontSize=13.sp,color=c.onSurfaceVariant,lineHeight=19.sp)
            if(!active){
                if(last!=null&&last.text("status")=="complete")CardGroup{
                    Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                        Text("上次冲刺已完成",fontWeight=FontWeight.SemiBold)
                        Text("作答 ${last.optInt("answered")} 题 · 答对 ${last.optInt("correct")} 题 · 用时 ${last.optInt("elapsedSeconds")/60} 分钟",fontSize=12.sp,color=c.onSurfaceVariant)
                    }
                }
                GlassSegmentedTabs(listOf("15 分钟","25 分钟","45 分钟"),SprintEngine.durations.indexOf(minutes).coerceAtLeast(0),{minutes=SprintEngine.durations[it]})
                val phases=SprintEngine.phases(minutes,coach.due>0)
                phases.forEachIndexed{i,p->PhaseLine(i+1,p.label,"约 ${p.count} 题 · ${p.minutes} 分钟",false,i==0)}
                PhaseLine(3,"复盘与掌握度","剩余 ${minutes-phases.sumOf{it.minutes}} 分钟 · 检查信心和错因",false,false)
                Text("本次推荐："+(coach.recommended?.name?:"正在准备题库"),fontSize=13.sp,color=c.secondary)
                InkButton("生成专属冲刺",Modifier.fillMaxWidth(),!busy&&coach.recommended!=null){onCreate(minutes)}
            }else{
                val p=progress!!
                StudyProgress(p.done/2f)
                p.phases.forEachIndexed{i,status->
                    val phase=status.phase
                    val description=if(status.done)"已答 ${status.submitted?.optJSONObject("scoreSummary")?.optInt("answeredCount")?:0} 题"
                        else if(status.draft!=null)"草稿已保存，继续当前位置"
                        else "约 ${phase.count} 题 · ${phase.minutes} 分钟"
                    PhaseLine(i+1,phase.label,description,status.done,p.next?.phase?.key==phase.key)
                }
                PhaseLine(3,"复盘与掌握度",if(p.finished)"训练已完成 · 核对本次结果" else "两段训练提交后解锁",false,p.finished)
                if(p.done>0)CardGroup{
                    Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween){
                        Column{Text("已答",fontSize=12.sp,color=c.onSurfaceVariant);Text(p.answered.toString(),fontSize=24.sp,fontWeight=FontWeight.Bold)}
                        Column{Text("答对",fontSize=12.sp,color=c.onSurfaceVariant);Text(p.correct.toString(),fontSize=24.sp,fontWeight=FontWeight.Bold)}
                        Column{Text("练习分钟",fontSize=12.sp,color=c.onSurfaceVariant);Text(String.format(java.util.Locale.ROOT,"%.1f",p.seconds/60.0),fontSize=24.sp,fontWeight=FontWeight.Bold)}
                    }
                }
                if(p.finished){
                    CardGroup{Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                        Text("本次信心校准",fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                        Text("确定却错 ${p.sureWrong} · 猜测答对 ${p.guessCorrect} · 犹豫答对 ${p.unsureCorrect} · 有提示 ${p.assisted}",fontSize=13.sp)
                        Text(when{
                            p.sureWrong>0->"下一步：优先回顾有把握却做错的题，检查自己错误的假设。"
                            p.guessCorrect+p.unsureCorrect+p.assisted>0->"下一步：重做猜测、犹豫或提示题，不看解析确认自己真的会。"
                            else->"下一步：查看各阶段的错题或模块诊断，保持准确率再提高速度。"
                        },fontSize=12.sp,color=c.onSurfaceVariant,lineHeight=18.sp)
                    }}
                    InkButton("完成并保存冲刺总结",Modifier.fillMaxWidth(),!busy){onFinish()}
                }else InkButton(if(p.next?.draft!=null)"继续当前阶段" else "开始 · "+(p.next?.phase?.label?:"训练"),Modifier.fillMaxWidth(),!busy){onStart()}
                TextButton(onClick={endConfirm=true},modifier=Modifier.align(Alignment.CenterHorizontally),enabled=!busy){Text("结束本次安排")}
            }
            Spacer(Modifier.height(10.dp))
        }
    }
    if(endConfirm)AlertDialog(onDismissRequest={endConfirm=false},title={Text("结束本次安排？")},text={Text("只结束冲刺计划，已完成的成绩和未交卷草稿都保留，可以从复盘继续。")},
        confirmButton={TextButton({endConfirm=false;onEnd()}){Text("结束安排")}},dismissButton={TextButton({endConfirm=false}){Text("继续冲刺")}})
}
