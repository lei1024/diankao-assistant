package com.diankao.assistant.nativeui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*

@Composable
internal fun CoachDashboard(plan:CoachPlan,region:String,hasDraft:Boolean,draftTitle:String,busy:Boolean,
    onGoal:()->Unit,onContinue:()->Unit,onTraining:()->Unit,onReview:()->Unit,onRegion:(String)->Unit){
    val c=MaterialTheme.colorScheme
    val jade=Color(0xFF174D43)
    val mint=Color(0xFFA6DCC4)
    val gradient=Brush.linearGradient(listOf(Color(0xFF123830),jade,Color(0xFF286B5D)))
    val progress=(plan.todayCount.toFloat()/plan.dailyGoal).coerceIn(0f,1f)
    val animated by animateFloatAsState(progress,if(studyMotionEnabled())tween(420) else snap(),label="daily ring")
    val module=plan.recommended
    var scopeOpen by remember{mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(11.dp)){
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
            Column(Modifier.weight(1f)){
                Text("今日学习路线",fontWeight=FontWeight.Bold,fontSize=21.sp)
                Box {
                    Text(if(region=="yn")"云南省考 ▾ · 本地备考教练" else "国家公务员 ▾ · 本地备考教练",
                        fontSize=12.sp,color=c.onSurfaceVariant,modifier=Modifier.clip(RoundedCornerShape(6.dp))
                            .clickable{scopeOpen=true}.padding(top=7.dp,bottom=7.dp,end=9.dp))
                    DropdownMenu(expanded=scopeOpen,onDismissRequest={scopeOpen=false}){
                        DropdownMenuItem(text={Text("云南省考")},onClick={scopeOpen=false;onRegion("yn")})
                        DropdownMenuItem(text={Text("国家公务员")},onClick={scopeOpen=false;onRegion("national")})
                    }
                }
            }
            TextButton(onGoal){Icon(Icons.Outlined.Settings,null,Modifier.size(16.dp));Spacer(Modifier.width(4.dp));Text("目标")}
        }
        Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(23.dp)).background(gradient)){
            YunnanPhoto(YunnanScene.YUANYANG,Modifier.matchParentSize().alpha(.18f))
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(listOf(jade.copy(alpha=.40f),Color(0xFF123830).copy(alpha=.72f)))))
            Column(Modifier.fillMaxWidth().padding(17.dp),verticalArrangement=Arrangement.spacedBy(13.dp)){
            Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(14.dp)){
                Box(Modifier.size(97.dp).semantics{progressBarRangeInfo=ProgressBarRangeInfo(progress,0f..1f)},contentAlignment=Alignment.Center){
                    Canvas(Modifier.fillMaxSize().padding(5.dp)){
                        val margin=6.dp.toPx()
                        val origin=Offset(margin,margin)
                        val bounds=Size(size.width-2*margin,size.height-2*margin)
                        drawArc(Color.White.copy(alpha=.19f),-90f,360f,false,origin,bounds,style=Stroke(8.dp.toPx(),cap=StrokeCap.Round))
                        if(animated>0)drawArc(mint,-90f,animated*360f,false,origin,bounds,style=Stroke(8.dp.toPx(),cap=StrokeCap.Round))
                    }
                    Column(horizontalAlignment=Alignment.CenterHorizontally){
                        Text(plan.todayCount.toString(),color=Color.White,fontSize=27.sp,fontWeight=FontWeight.Bold)
                        Text("/ ${plan.dailyGoal} 题",color=Color.White.copy(alpha=.72f),fontSize=12.sp)
                    }
                }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Icon(Icons.Outlined.AutoAwesome,null,tint=mint,modifier=Modifier.size(16.dp));Spacer(Modifier.width(5.dp))
                        Text(if(plan.remaining==0)"今日目标已完成" else "智能建议",color=mint,fontSize=12.sp,fontWeight=FontWeight.Medium)
                    }
                    Text(module?.name?.let{if(module.attempted<8)"摸底 · $it" else "训练 · $it"}?:"准备学习数据",fontSize=23.sp,fontWeight=FontWeight.Bold,color=Color.White)
                    Text(plan.reason,fontSize=12.sp,color=Color.White.copy(alpha=.82f),lineHeight=17.sp)
                }
            }
            if(hasDraft) {
                Button(onClick=onContinue,enabled=!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                    colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF2F5F0),contentColor=jade),shape=RoundedCornerShape(13.dp)){
                    Text("继续上次练习",fontWeight=FontWeight.Bold)
                }
                Text(draftTitle,color=Color.White.copy(alpha=.72f),fontSize=12.sp,maxLines=1,overflow=TextOverflow.Ellipsis)
            } else Button(onClick=onTraining,enabled=module!=null&&!busy,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
                colors=ButtonDefaults.buttonColors(containerColor=Color(0xFFF2F5F0),contentColor=jade),shape=RoundedCornerShape(13.dp)){
                Text("开始智能训练 · 约 ${plan.nextCount} 题",fontWeight=FontWeight.Bold)
                Spacer(Modifier.width(5.dp));Icon(Icons.Outlined.ChevronRight,null,Modifier.size(19.dp))
            }
            if(hasDraft&&module!=null)TextButton(onTraining,enabled=!busy,modifier=Modifier.align(Alignment.CenterHorizontally),
                colors=ButtonDefaults.textButtonColors(contentColor=Color.White)){Text("另开一次智能训练")}
            }
        }
        CardGroup{
            Row(Modifier.fillMaxWidth().padding(13.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)){
                Box(Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)).background(c.secondaryContainer),contentAlignment=Alignment.Center){
                    Icon(Icons.Outlined.CalendarToday,null,tint=c.onSecondaryContainer)
                }
                Column(Modifier.weight(1f)){
                    Text(if(plan.due>0)"${plan.due} 道错题到期" else "没有到期错题",fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                    Text(if(plan.due>0)"按遗忘节奏回顾 · 优先最早到期" else "新错题次日复习，答对后拉长间隔",fontSize=12.sp,color=c.onSurfaceVariant)
                }
                TextButton(onReview,enabled=plan.due>0&&!busy){Text("复习")}
            }
        }
        if(plan.topError!=null)CardGroup{
            Row(Modifier.padding(13.dp),verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Outlined.Bolt,null,tint=c.secondary,modifier=Modifier.size(20.dp));Spacer(Modifier.width(8.dp))
                Column{Text("常见失分原因 · ${plan.topError}",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
                    Text(when(plan.topError){
                        "读题失误"->"读题先圈时间、对象与否定词，选项对照题干。"
                        "知识盲区"->"先用解析补一个概念，再做同类题验证。"
                        "方法不会"->"复盘时写下解法的第一步，再尝试另一道。"
                        "计算失误"->"先列式、核对单位，最后快速估算验证量级。"
                        "时间不足"->"先限时短练，超过预算先存疑跳过。"
                        else->"下一次先排除不合理选项，记下猜测依据。"
                    },fontSize=11.sp,color=c.onSurfaceVariant)}
            }
        }
    }
}

@Composable
internal fun CoachWeek(plan:CoachPlan,modifier:Modifier=Modifier){
    val c=MaterialTheme.colorScheme
    CardGroup{
        Column(modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Column(Modifier.weight(1f)){Text("最近 7 天",fontWeight=FontWeight.SemiBold,fontSize=17.sp)
                    Text("仅统计已交卷的本考区行测作答",fontSize=12.sp,color=c.onSurfaceVariant)}
                Text("连续 ${plan.streak} 天",fontSize=13.sp,color=c.secondary,fontWeight=FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                plan.days.forEach{d->
                    val strength=(d.count.toFloat()/plan.dailyGoal).coerceIn(0f,1f)
                    val bg=if(d.count==0)c.surfaceVariant else c.secondary.copy(alpha=.16f+.70f*strength)
                    Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Box(Modifier.fillMaxWidth().height(39.dp).clip(RoundedCornerShape(9.dp)).background(bg)
                            .then(if(d.today)Modifier.border(1.4.dp,c.secondary,RoundedCornerShape(9.dp)) else Modifier),contentAlignment=Alignment.Center){
                            Text(d.count.toString(),fontSize=12.sp,fontWeight=FontWeight.SemiBold,
                                color=if(strength>.55f)c.onSecondary else c.onSurface)
                        }
                        Text(d.label,fontSize=11.sp,color=if(d.today)c.secondary else c.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
internal fun CoachSkills(plan:CoachPlan,onModule:(String)->Unit){
    val c=MaterialTheme.colorScheme
    CardGroup{
        Column(Modifier.padding(horizontal=15.dp,vertical=13.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Text("能力图谱",fontWeight=FontWeight.Bold,fontSize=18.sp)
            Text("近90天 · 每道题取最近一次有效作答；争议／缺答案不计",fontSize=11.sp,color=c.onSurfaceVariant)
            plan.modules.forEachIndexed{index,m->
                if(index>0)Hairline()
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable{onModule(m.id)}.padding(vertical=5.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text(m.name,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
                            Spacer(Modifier.width(7.dp))
                            Text(m.status,fontSize=10.sp,color=if(m.status=="优先突破")c.error else c.secondary)
                        }
                        StudyProgress((m.percent?:0)/100f)
                        Text(if(m.attempted==0)"暂无有效作答 · ${m.bankSize} 题可练" else
                            "${m.correct}/${m.attempted} 题答对"+(m.medianSeconds?.let{" · 中位 $it 秒/题"}?:"")+
                                (if(m.due>0)" · ${m.due} 题待复习" else ""),color=c.onSurfaceVariant,fontSize=11.sp)
                    }
                    Text(m.percent?.let{"$it%"}?:"—",fontSize=18.sp,fontWeight=FontWeight.Bold,color=c.secondary)
                    Icon(Icons.Outlined.ChevronRight,null,tint=c.onSurfaceVariant,modifier=Modifier.size(16.dp))
                }
            }
        }
    }
}
