package com.diankao.assistant.nativeui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable private fun statusColor(node:MasteryNode)=when(node.status){
    "优先突破"->MaterialTheme.colorScheme.error
    "正确但偏慢","信心待巩固"->Color(0xFFB77E39)
    "相对熟练"->MaterialTheme.colorScheme.secondary
    else->MaterialTheme.colorScheme.onSurfaceVariant
}
private fun labelTime(seconds:Int?)=seconds?.let{if(it>=60)(it/60).toString()+"分"+(it%60).toString()+"秒" else it.toString()+"秒"}?:"暂无"
@Composable private fun SkillChip(node:MasteryNode){
    val color=statusColor(node)
    Text(node.status,fontSize=12.sp,color=color,fontWeight=FontWeight.SemiBold,modifier=Modifier
        .background(color.copy(alpha=.13f),RoundedCornerShape(9.dp)).padding(horizontal=8.dp,vertical=5.dp))
}
@Composable internal fun MasteryCard(plan:MasteryPlan?,onOpen:()->Unit) {
    CardGroup(Modifier.clickable(onClick=onOpen)){
        Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(48.dp).background(Color(0xFFD7E8DF),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                    Icon(Icons.Outlined.Hub,null,tint=Color(0xFF255E4C),modifier=Modifier.size(27.dp))
                }
                Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                    Text("个人知识图谱",fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Text(if(plan==null)"从真实作答建立证据" else "已摸底 "+plan.covered+"/"+plan.eligible+" 可诊断 · 到期 "+plan.due+" 个考点",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight,null)
            }
            if(plan!=null){
                StudyProgress(plan.covered.toFloat()/plan.eligible.coerceAtLeast(1))
                plan.recommended.firstOrNull()?.let{node->
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)){
                            Text("今天优先  "+node.lesson.title,fontSize=14.sp,fontWeight=FontWeight.Medium)
                            Text(node.action,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        SkillChip(node)
                    }
                }
            }
        }
    }
}
@Composable internal fun MasteryPage(plan:MasteryPlan?,region:String,onBack:()->Unit,onLesson:(VisualLesson)->Unit,onPractice:(MasteryNode,Boolean)->Unit){
    var module by rememberSaveable{mutableStateOf("all")}
    var selected by rememberSaveable{mutableStateOf("")}
    var onlyDue by rememberSaveable{mutableStateOf(false)}
    val node=plan?.nodes?.firstOrNull{it.lesson.id==selected}
    BackHandler{if(node!=null)selected="" else onBack()}
    Column(Modifier.fillMaxSize()){
        NativePageTitle(node?.lesson?.title?:"个人知识图谱",if(node!=null)"考点证据 · 复习行动" else (if(region=="yn")"云南省考" else "国家公务员考试")+" · 近90天真实作答"){if(node!=null)selected=""else onBack()}
        if(plan==null){
            Column(Modifier.fillMaxWidth().padding(18.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                StatusDots("正在计算考点关联与有效样本",true);Text("如果没有练习记录，会显示待摸底，而非虚构掌握度。",fontSize=13.sp)
            }
        }else if(node!=null){
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                    Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f)){
                        SectionLabel("独立能力证据")
                        Text(node.percent?.let{"$it%"}?:"待摸底",fontSize=34.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                    };SkillChip(node)}
                    if(node.independent>0)StudyProgress((node.percent?:0)/100f)
                    Text("有效独立题 "+node.independent+" 道 · 答对 "+node.correct+" 道",fontSize=14.sp)
                    Text("可关联题 "+node.bankSize+" 道 · 可诊断 "+node.diagnosticBankSize+" 道",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("关联题已练 "+node.relatedAnswered+" 道 · 最近辅助 "+node.assisted+" 道 · 提示后独立复做答对 "+node.recovered+" 道",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    if(node.diagnosticBankSize==0)Text("此考点只有宽泛题型关联，暂不据此推断细分方法掌握度。",fontSize=13.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.secondary)
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                        MasteryMetric("耗时中位数",labelTime(node.medianSec),Modifier.weight(1f))
                        MasteryMetric("信心存疑",node.unsure.toString()+" 题",Modifier.weight(1f))
                        MasteryMetric("到期错题",node.dueWrongUids.size.toString()+" 题",Modifier.weight(1f))
                    }
                    Text("速度阈值 "+node.speedTarget+"秒仅作练习参考，非正式考试标准。至少5道独立有效题才开始诊断，3道有计时的样本才显示中位数。同一题24小时内复做记为学习进展，不新增独立样本。",fontSize=12.sp,lineHeight=19.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }}
                CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    SectionLabel("你卡在解题哪一步")
                    if(node.reportedTraces==0)Text("尚无逐步解题自评。下一轮打开解题教练后，这里会记录真实卡点。",fontSize=14.sp,lineHeight=21.sp)
                    else{
                        Text("最近 "+node.reportedTraces+" 道记录了过程自评的题",fontSize=12.sp)
                        for(step in SolveStep.entries){
                            val n=node.stuck[step]?:0
                            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                                Text(step.label,fontSize=13.sp,modifier=Modifier.width(78.dp))
                                StudyProgress((n.toFloat()/node.reportedTraces.coerceAtLeast(1)).coerceIn(0f,1f),Modifier.weight(1f))
                                Text(" $n 次",fontSize=12.sp,modifier=Modifier.width(43.dp))
                            }
                        }
                        node.bottleneck?.let{Text("优先练习："+it.label,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)}
                        Text("以上为自身标记的卡住次数，不是模型推断的失败原因。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if(node.selfReasons.isNotEmpty()){
                        HorizontalDivider();Text("已记录错因",fontWeight=FontWeight.Bold,fontSize=13.sp)
                        Text(node.selfReasons.entries.sortedByDescending{it.value}.joinToString(" · "){it.key+" "+it.value+"次"},fontSize=13.sp,lineHeight=19.sp)
                    }
                }}
                CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    SectionLabel("下一步行动")
                    Text(node.action,fontSize=19.sp,fontWeight=FontWeight.SemiBold)
                    Text(if(node.due(plan.now))"今日有到期复习，练习优先抽取关联到期错题。" else if(node.reviewAt>0)"建议下次回顾："+SimpleDateFormat("MM月dd日",Locale.CHINESE).format(Date(node.reviewAt)) else "先独立摸底，建立自己的能力基线。",fontSize=13.sp,lineHeight=20.sp)
                    InkButton("打开图解课",Modifier.fillMaxWidth()){onLesson(node.lesson)}
                    OutlinedButton(onClick={onPractice(node,true)},enabled=node.bankSize>0,modifier=Modifier.fillMaxWidth()){Text("逐步解题 · 5 道相关真题")}
                    OutlinedButton(onClick={onPractice(node,false)},enabled=node.bankSize>0,modifier=Modifier.fillMaxWidth()){Text(if(node.diagnosticBankSize==0)"独立关联练习 · 不做窄考点诊断" else if(node.due(plan.now))"独立复习 · 到期题优先" else "独立验证 · 5 道真题")}
                    Text("相关题按标签和题干特征匹配；保留材料组，题数可能略超5道。",fontSize=11.sp,lineHeight=17.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }}
            }
        }else{
            LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123F35),Color(0xFF397867))),RoundedCornerShape(22.dp)).padding(19.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
                        Text("不是刷了多少，而是掌握了多少",fontSize=22.sp,fontWeight=FontWeight.Bold,color=Color.White,lineHeight=29.sp)
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(14.dp)){
                            listOf("已摸底" to plan.covered,"相对熟练" to plan.fluent,"待复习" to plan.due).forEach{(t,n)->
                                Column(Modifier.weight(1f)){Text(n.toString(),fontSize=30.sp,fontWeight=FontWeight.Bold,color=Color.White);Text(t,color=Color(0xFFD4EDE2),fontSize=12.sp)}
                            }
                        }
                        Text("近90天精确关联、独立作答才用于判断；24小时内复做和宽泛关联只记录学习进展。同题可能关联多个考点。",fontSize=12.sp,color=Color(0xFFE0F2EA),lineHeight=19.sp)
                    }
                }
                if(plan.recommended.isNotEmpty())item{
                    SectionLabel("今日建议 · 按证据动态调整")
                    CardGroup{
                        plan.recommended.forEachIndexed{i,n->
                            if(i>0)Hairline()
                            Row(Modifier.fillMaxWidth().clickable{selected=n.lesson.id}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                                Text((i+1).toString().padStart(2,'0'),fontSize=19.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                                Column(Modifier.weight(1f).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
                                    Text(n.lesson.title,fontWeight=FontWeight.SemiBold,fontSize=15.sp)
                                    Text(if(n.due(plan.now))"到期复习 · "+n.action else n.action,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Icon(Icons.Outlined.ChevronRight,null)
                            }
                        }
                    }
                }
                item{MasteryHeatmap(plan,onSelect={selected=it.lesson.id})}
                item{
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        item{Pill("全部",module=="all",{module="all"})}
                        items(LessonCatalog.modules.entries.toList()){e->Pill(e.value,module==e.key,{module=e.key})}
                    }
                    Row(Modifier.fillMaxWidth().padding(top=6.dp),verticalAlignment=Alignment.CenterVertically){
                        Text("考点能力证据",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.weight(1f))
                        FilterChip(selected=onlyDue,onClick={onlyDue=!onlyDue},label={Text("只看到期")})
                    }
                }
                val rows=plan.nodes.filter{(module=="all"||it.lesson.module==module)&&(!onlyDue||it.due(plan.now))}
                if(rows.isEmpty())item{Text("当前没有符合条件的考点",Modifier.padding(16.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)}
                items(rows,key={it.lesson.id}){n->
                    CardGroup(Modifier.clickable{selected=n.lesson.id}){
                        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text(n.lesson.title,Modifier.weight(1f),fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                                SkillChip(n)
                            }
                            if(n.independent>0)StudyProgress((n.percent?:0)/100f)
                            Text((n.percent?.let{"独立正确率 $it% · "}?: "暂无独立作答 · ")+"有效 "+n.independent+" 题 / 关联 "+n.bankSize+" 题",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            if(n.due(plan.now)||n.bottleneck!=null)Text(listOfNotNull(if(n.due(plan.now))"待复习" else null,n.bottleneck?.let{"常见卡点："+it.label}).joinToString(" · "),fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable private fun MasteryMetric(label:String,value:String,modifier:Modifier){
    Column(modifier,verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text(value,fontSize=17.sp,fontWeight=FontWeight.SemiBold)
        Text(label,fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Every colored cell is a real lesson; tap reveals its evidence, no synthetic percentages. */
@Composable private fun MasteryHeatmap(plan:MasteryPlan,onSelect:(MasteryNode)->Unit){
    val maxCells=plan.nodes.groupBy{it.lesson.module}.values.maxOfOrNull{it.size}?:8
    val neutral=MaterialTheme.colorScheme.surfaceContainerHighest
    val weak=MaterialTheme.colorScheme.error.copy(alpha=.78f)
    val learning=Color(0xFFD7A35C)
    val fluent=MaterialTheme.colorScheme.secondary
    val related=Color(0xFF7286A5)
    fun cellColor(n:MasteryNode)=when(n.status){
        "相对熟练"->fluent
        "优先突破"->weak
        "关联学习","题源不足"->related
        "待摸底","暂无题源"->neutral
        else->learning
    }
    CardGroup{
        Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Text("六维考点热力图",fontSize=18.sp,fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                Text("点格查看证据",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LessonCatalog.modules.forEach{(module,name)->
                val rows=plan.nodes.filter{it.lesson.module==module}
                val diagnosed=rows.count{it.independent>=5}
                val eligible=rows.count{it.diagnosticBankSize>=5}
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                    Text(name,Modifier.width(70.dp),fontSize=12.sp)
                    rows.forEach{n->
                        Box(Modifier.weight(1f).padding(horizontal=2.dp).height(27.dp).background(cellColor(n),RoundedCornerShape(5.dp))
                            .semantics{contentDescription=n.lesson.title+"，"+n.status}.clickable{onSelect(n)},contentAlignment=Alignment.Center){
                            if(n.due(plan.now))Box(Modifier.size(6.dp).background(Color.White,RoundedCornerShape(50)))
                        }
                    }
                    if(rows.size<maxCells)repeat(maxCells-rows.size){Spacer(Modifier.weight(1f))}
                    Text("$diagnosed/$eligible",Modifier.width(32.dp).padding(start=3.dp),fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                listOf(neutral to "待摸底",weak to "弱项",learning to "巩固",fluent to "熟练",related to "关联").forEach{(c,t)->
                    Row(verticalAlignment=Alignment.CenterVertically){Box(Modifier.size(9.dp).background(c,RoundedCornerShape(2.dp)));Spacer(Modifier.width(3.dp));Text(t,fontSize=10.sp)}
                }
            }
            Text("灰色不代表能力差；蓝色表示关联学习或题源不足。白点是到期复习。",fontSize=11.sp,lineHeight=17.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
