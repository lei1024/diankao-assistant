package com.diankao.assistant.nativeui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import org.json.JSONObject

@Composable internal fun StepCoachPanel(q:JSONObject,trace:JSONObject,onUpdate:(JSONObject)->Unit,defaultOpen:Boolean){
    var open by rememberSaveable(q.text("id")){mutableStateOf(defaultOpen||trace.optJSONObject("steps")?.length()?.let{it>0}==true)}
    val cursor=StepTrace.cursor(trace)
    val done=SolveStep.entries.count{StepTrace.state(trace,it)=="done"}
    val helped=StepTrace.helped(trace)
    CardGroup{
        Column(Modifier.padding(14.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            Row(Modifier.fillMaxWidth().clickable{open=!open},verticalAlignment=Alignment.CenterVertically){
                Icon(Icons.Outlined.Route,null,tint=MaterialTheme.colorScheme.secondary,modifier=Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)){
                    Text("逐步解题教练",fontWeight=FontWeight.Bold,fontSize=15.sp)
                    Text(if(helped)"已用引导 · 不计独立能力" else if(open)"自评定位 · 不自动判定思路正误" else "五步拆解 · 卡住时再打开",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(if(open)Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,if(open)"收起" else "展开")
            }
            if(open){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
                    SolveStep.entries.forEachIndexed{i,step->
                        val status=StepTrace.state(trace,step)
                        val active=i==cursor
                        val color=when{status=="help"||step in StepTrace.stuck(trace)->Color(0xFFD49B52);status=="done"->MaterialTheme.colorScheme.secondary;active->MaterialTheme.colorScheme.primary;else->MaterialTheme.colorScheme.outline}
                        Column(Modifier.weight(1f).clickable{onUpdate(StepTrace.move(trace,step))},horizontalAlignment=Alignment.CenterHorizontally){
                            Box(Modifier.fillMaxWidth().height(5.dp).background(color,RoundedCornerShape(3.dp)))
                            Spacer(Modifier.height(5.dp))
                            Text((i+1).toString(),fontSize=12.sp,fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,color=MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
                if(cursor==SolveStep.entries.size){
                    Text("完成五步自评 · 独立完成 $done / 5",fontWeight=FontWeight.SemiBold)
                    Text("现在独立选择答案。已使用的引导会保留记录，不影响参考得分。",fontSize=12.sp,lineHeight=19.sp)
                    TextButton(onClick={open=false}){Text("收起并作答")}
                }else{
                    val step=SolveStep.entries[cursor]
                    val status=StepTrace.state(trace,step)
                    Text("第 "+(cursor+1)+" 步 · "+step.label, fontSize=18.sp,fontWeight=FontWeight.Bold)
                    Text(step.selfCheck,fontSize=14.sp,lineHeight=21.sp)
                    if(status=="help"){
                        Column(Modifier.fillMaxWidth().background(Color(0xFFD49B52).copy(alpha=.14f),RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                            Text("通用思路引导 · 不揭晓答案",fontWeight=FontWeight.Bold,fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                            Text(StepTrace.guide(q,step),fontSize=14.sp,lineHeight=22.sp)
                        }
                        InkButton("理解后继续下一步",Modifier.fillMaxWidth()){onUpdate(StepTrace.record(trace,step,"done"))}
                    } else{
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            InkButton("我能完成",Modifier.weight(1f)){onUpdate(StepTrace.record(trace,step,"done"))}
                            OutlinedButton(onClick={onUpdate(StepTrace.record(trace,step,"help"))},modifier=Modifier.weight(1f).heightIn(min=48.dp)){
                                Text("卡住 · 看引导",fontSize=13.sp)
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                        TextButton(onClick={if(cursor>0)onUpdate(StepTrace.move(trace,SolveStep.entries[cursor-1]))},enabled=cursor>0){Text("上一步")}
                        TextButton(onClick={onUpdate(StepTrace.record(trace,step,"skip"))}){Text("暂跳过")}
                    }
                }
                Text("这是你的过程自评；是否掌握仍由未用提示的真题作答来验证。",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=17.sp)
            }
        }
    }
}
@Composable internal fun StepReview(trace:JSONObject){
    val steps=trace.optJSONObject("steps")?:return
    if(steps.length()==0)return
    val stuck=StepTrace.stuck(trace)
    CardGroup{
        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("本题解题路径",fontWeight=FontWeight.Bold)
            for(s in SolveStep.entries){
                val code=StepTrace.state(trace,s)
                if(code.isBlank()&&s !in stuck)continue
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
                    Text(s.label,fontSize=13.sp)
                    Text(if(s in stuck)"曾卡住 / 已用引导" else if(code=="done")"自评可完成" else "跳过",fontSize=12.sp,color=if(s in stuck)MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary)
                }
            }
            if(stuck.isNotEmpty())Text("这些环节会进入考点图谱的卡点统计，不作为错误答案的自动归因。",fontSize=12.sp,lineHeight=18.sp)
        }
    }
}
