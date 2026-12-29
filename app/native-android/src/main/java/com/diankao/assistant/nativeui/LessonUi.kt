package com.diankao.assistant.nativeui

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*

private fun lessonPrefs(c:Context)=c.getSharedPreferences("lesson_progress_v1",Context.MODE_PRIVATE)
private fun mastered(c:Context,id:String)=lessonPrefs(c).getBoolean(id,false)
private fun mastered(c:Context,id:String,yes:Boolean){lessonPrefs(c).edit().putBoolean(id,yes).apply()}
@Composable internal fun LearnCard(onOpen:()->Unit){
    val context=LocalContext.current
    val done=remember{LessonCatalog.all.count{mastered(context,it.id)}}
    CardGroup(Modifier.clickable(onClick=onOpen)){
        Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Row(verticalAlignment=Alignment.CenterVertically){
                Box(Modifier.size(48.dp).background(Color(0xFFDFE8F8),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){Icon(Icons.Outlined.AutoStories,null,tint=Color(0xFF385A8E),modifier=Modifier.size(27.dp))}
                Column(Modifier.weight(1f).padding(horizontal=13.dp)){
                    Text("图解考点 · 知识实验室",fontSize=17.sp,fontWeight=FontWeight.Bold)
                    Text("六大模块 · "+LessonCatalog.all.size+" 节 · 直接关联真题",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight,null)
            }
            StudyProgress(done.toFloat()/LessonCatalog.all.size)
            Text("自测通过 $done / "+LessonCatalog.all.size+"  ·  先理解，再练习",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
@Composable internal fun LessonPage(repo:StudyRepository,region:String,onBack:()->Unit,initialLesson:String="",onPractice:(VisualLesson)->Unit){
    val c=LocalContext.current
    var module by rememberSaveable{mutableStateOf(LessonCatalog.find(initialLesson)?.module?:"sec6")}
    var selected by rememberSaveable{mutableStateOf(initialLesson)}
    var choice by rememberSaveable{mutableIntStateOf(-1)}
    var revision by remember{mutableIntStateOf(0)}
    var counts by remember{mutableStateOf(mapOf<String,Int>())}
    var countError by remember{mutableStateOf(false)}
    LaunchedEffect(region){
        try{counts=repo.lessonCounts(region);countError=false}catch(e:Exception){countError=true}
    }
    val lesson=LessonCatalog.find(selected)
    BackHandler{if(lesson!=null){selected="";choice=-1}else onBack()}
    Column(Modifier.fillMaxSize()){
        NativePageTitle(if(lesson==null)"知识实验室" else lesson.title,if(lesson==null)"原创图解 · 题型匹配 · 即学即练" else (LessonCatalog.modules[lesson.module] ?: "")){if(lesson!=null){selected="";choice=-1}else onBack()}
        if(lesson==null){
            LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF1D3F59),Color(0xFF375E79))),RoundedCornerShape(22.dp)).padding(19.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                        Text("先理解，再提速",fontSize=25.sp,color=Color.White,fontWeight=FontWeight.Bold)
                        Text("拖动公式、折叠立方体、画出条件。每节课都有独立小测和相关真题。",fontSize=14.sp,color=Color(0xFFDFEDF6),lineHeight=21.sp)
                        val completed=remember(revision){LessonCatalog.all.count{mastered(c,it.id)}}
                        Text("自测通过 $completed / "+LessonCatalog.all.size,color=Color(0xFFDFEDF6),fontSize=12.sp)
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(7.dp)){items(LessonCatalog.modules.entries.toList()){e->Pill(e.value,module==e.key,{module=e.key})}}
                }
                items(LessonCatalog.all.filter{it.module==module},key={it.id}){row->
                    CardGroup(Modifier.clickable{selected=row.id;choice=-1}){
                        Row(Modifier.padding(16.dp),verticalAlignment=Alignment.CenterVertically){
                            val done=remember(revision,row.id){mastered(c,row.id)}
                            Icon(if(done)Icons.Outlined.CheckCircle else Icons.Outlined.PlayCircleOutline,null,tint=MaterialTheme.colorScheme.secondary,modifier=Modifier.size(30.dp))
                            Column(Modifier.weight(1f).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
                                Text(row.title,fontWeight=FontWeight.SemiBold,fontSize=17.sp)
                                Text(row.anchor,fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                val n=counts[row.id]
                                Text(if(n==null)if(countError)"题数暂不可用" else "正在匹配题库" else "相关真题 $n 道 · "+(if(done)"自测已通过" else "3–5 分钟"),fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
                            }
                            Icon(Icons.Outlined.ChevronRight,null)
                        }
                    }
                }
                item{
                    CourseReferences()
                }
            }
        }else key(lesson.id){
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                LessonVisual(lesson)
                CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    SectionLabel("一眼识别模型")
                    Text(lesson.rule,fontSize=18.sp,fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.secondary,lineHeight=27.sp)
                    lesson.steps.forEachIndexed{i,s->Text((i+1).toString()+". "+s,fontSize=15.sp,lineHeight=23.sp)}
                    HorizontalDivider()
                    Text("易错边界",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.error)
                    Text(lesson.trap,fontSize=15.sp,lineHeight=23.sp)
                }}
                CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    SectionLabel("原创小测 · 先自己推演")
                    Text(lesson.example,fontSize=17.sp,fontWeight=FontWeight.SemiBold,lineHeight=25.sp)
                    lesson.choices.forEachIndexed{i,a->
                        val bg=when{choice<0->MaterialTheme.colorScheme.surfaceVariant;i==lesson.correct->Color(0xFF479D7E).copy(alpha=.22f);i==choice->MaterialTheme.colorScheme.errorContainer;else->MaterialTheme.colorScheme.surfaceVariant}
                        Row(Modifier.fillMaxWidth().background(bg,RoundedCornerShape(12.dp)).clickable(enabled=choice<0){choice=i;if(i==lesson.correct){mastered(c,lesson.id,true);revision++}}.padding(14.dp),verticalAlignment=Alignment.CenterVertically){
                            Text(('A'+i).toString(),fontWeight=FontWeight.Bold,modifier=Modifier.padding(end=12.dp));Text(a,fontSize=15.sp,modifier=Modifier.weight(1f))
                        }
                    }
                    if(choice>=0){
                        Text(if(choice==lesson.correct)"理解正确" else "再看一下推导",color=if(choice==lesson.correct)MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error,fontWeight=FontWeight.Bold)
                        Text(lesson.explanation,fontSize=15.sp,lineHeight=24.sp)
                        TextButton(onClick={choice=-1}){Text("重新自测")}
                    }
                }}
                CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                    SectionLabel("对应真题 · "+if(region=="yn")"云南" else "国考")
                    val n=counts[lesson.id]
                    Text(if(n!=null)"相关题目 $n 道" else "正在查找相关题目",fontSize=20.sp,fontWeight=FontWeight.Bold)
                    Text("根据现有题型标签与题干特征关联；图推和综合分析存在题目类型重合。优先未做，保留原题材料。",fontSize=13.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    InkButton("开始 5 道相关真题",Modifier.fillMaxWidth(),enabled=n!=null&&n>0){onPractice(lesson)}
                }}
            }
        }
    }
}
@Composable private fun CourseReferences(){
    val context=LocalContext.current
    CardGroup{
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            SectionLabel("课程主题与延伸学习")
            Text("参考公开课程目录的教学主题，重新组织为原创模型、图解、例题。不是视频/讲义的转录，也不声称复现老师的独家技巧。",fontSize=13.sp,lineHeight=20.sp)
            val refs=listOf("陈怀安 · 资料分析系统课" to "https://www.bilibili.com/list/500971120?bvid=BV1RmKJ6YE1Q&oid=116934595051653",
                "陈怀安 · 判断推理系统课" to "https://www.bilibili.com/video/BV11n8R6GEjR/",
                "公考齐麟 · 数量赋值法与工程" to "https://www.bilibili.com/video/BV1wu4y187Tn/",
                "公考言语郭文 · 言语理解系统课" to "https://www.bilibili.com/video/BV13G4y1W7bV/")
            refs.forEach{(name,url)->TextButton(onClick={runCatching{context.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(url)))}}){Text(name+" ↗")}}
        }
    }
}
@Composable internal fun LessonReviewDialog(lesson:VisualLesson,onClose:()->Unit){
    DialogLikeLesson(lesson,onClose)
}
@Composable private fun DialogLikeLesson(lesson:VisualLesson,onClose:()->Unit){
    AlertDialog(onDismissRequest=onClose,title={Text(lesson.title)},text={
        Column(Modifier.heightIn(max=530.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(9.dp)){
            LessonVisual(lesson);Text(lesson.rule,fontWeight=FontWeight.Bold);Text(lesson.trap,lineHeight=22.sp)
        }
    },confirmButton={TextButton(onClick=onClose){Text("回到解析")}})
}
