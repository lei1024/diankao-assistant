package com.diankao.assistant.nativeui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.ByteArrayOutputStream

@Composable internal fun NativePageTitle(title:String,subtitle:String="",onBack:()->Unit){
    Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
        IconButton(onClick=onBack){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"返回")}
        Column(Modifier.weight(1f)){Text(title,fontSize=24.sp,fontWeight=FontWeight.Bold);if(subtitle.isNotBlank())Text(subtitle,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}
    }
}
private suspend fun readDocument(context:android.content.Context,uri:android.net.Uri):String=withContext(Dispatchers.IO){
    context.contentResolver.openInputStream(uri)?.use {input->
        val out=ByteArrayOutputStream();val b=ByteArray(32768);var n:Int
        while(input.read(b).also{n=it}>=0){if(n>0)out.write(b,0,n);require(out.size()<40*1024*1024){"文件大于 40 MB，请拆分导入"}}
        out.toString("UTF-8")
    }?:error("无法读取文件")
}
@Composable internal fun ImportPage(repo:StudyRepository,onBack:()->Unit,onDone:()->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();val snack=remember{SnackbarHostState()}
    var raw by remember{mutableStateOf("")};var title by remember{mutableStateOf("我的自导试卷")};var preview by remember{mutableStateOf<JSONObject?>(null)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{
        try{raw=readDocument(ctx,uri);preview=NativeImport.parse(raw,title)}catch(e:Exception){snack.showSnackbar(e.message?:"无法导入")}
    }}
    BackHandler(onBack=onBack)
    Scaffold(snackbarHost={GlassSnackbarHost(snack)},containerColor=MaterialTheme.colorScheme.background,contentWindowInsets=WindowInsets(0,0,0,0)){padding->
        Column(Modifier.fillMaxSize().padding(padding)){
            NativePageTitle("导入题目","JSON / TXT / Markdown · 原生文件选择",onBack)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                CardGroup{RowCell("选择文件","从手机或网盘的文件选择器读取",Icons.Outlined.FolderOpen){picker.launch(arrayOf("application/json","text/*","application/octet-stream"))}}
                OutlinedTextField(title,{title=it},label={Text("文本试卷标题")},modifier=Modifier.fillMaxWidth(),singleLine=true)
                OutlinedTextField(raw,{raw=it;preview=null},label={Text("粘贴题目文本或 JSON")},modifier=Modifier.fillMaxWidth().heightIn(min=180.dp),placeholder={Text("1. 题干\nA. 选项\nB. 选项\nC. 选项\nD. 选项\n答案：A")})
                InkButton("解析预览",Modifier.fillMaxWidth(),raw.isNotBlank()){scope.launch{try{preview=NativeImport.parse(raw,title)}catch(e:Exception){snack.showSnackbar(e.message?:"解析失败")}}}
                preview?.let{p->
                    CardGroup{Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
                        Text(p.text("title"),fontWeight=FontWeight.Bold);Text("科目：${if(p.text("subject")=="shenlun")"申论" else "行测"}  ·  ${p.items(if(p.text("subject")=="shenlun")"tasks" else "questions").size} 题")
                        RichStudyText((p.items("questions").firstOrNull()?.text("stem")?:p.items("tasks").firstOrNull()?.text("prompt")).orEmpty(),14)
                        Text("按预览确认题目，解析不能保证原始文档结构识别完整。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                    }}
                    InkButton("确认入库",Modifier.fillMaxWidth()){scope.launch{try{repo.saveCustom(p);onDone()}catch(e:Exception){snack.showSnackbar(e.message?:"保存失败")}}}
                }
            }
        }
    }
}
@Composable internal fun NativeSettingsPage(repo:StudyRepository,onBack:()->Unit,onChanged:()->Unit){
    val ctx=LocalContext.current;val scope=rememberCoroutineScope();val snack=remember{SnackbarHostState()}
    var model by remember{mutableStateOf("")};var endpoint by remember{mutableStateOf("")};var proxy by remember{mutableStateOf("")};var key by remember{mutableStateOf("")}
    var protocol by remember{mutableStateOf("openai")};var provider by remember{mutableStateOf("deepseek")};var reveal by remember{mutableStateOf(false)}
    var busy by remember{mutableStateOf(false)};var showTimer by remember{mutableStateOf(true)};var fontSize by remember{mutableStateOf("md")}
    var advanced by remember{mutableStateOf(false)};var loaded by remember{mutableStateOf(false)};var testConfirm by remember{mutableStateOf(false)}
    fun config()=json("providerId" to provider,"protocol" to protocol,"baseUrl" to endpoint,"proxyUrl" to proxy,"apiKey" to key,"model" to model)
    suspend fun reload(){val s=repo.settings();val b=s.optJSONObject("byok")?:JSONObject();model=b.text("model");endpoint=b.text("baseUrl");proxy=b.text("proxyUrl");key=b.text("apiKey");provider=b.text("providerId");protocol=b.text("protocol").ifBlank{"openai"};showTimer=s.optJSONObject("ui")?.optBoolean("showTimer",true)?:true;fontSize=s.optJSONObject("ui")?.text("fontSize").orEmpty().ifBlank{"md"};loaded=true}
    LaunchedEffect(Unit){reload()}
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->if(uri!=null)scope.launch{
        try{val bytes=repo.backup(false).toString(2).toByteArray(Charsets.UTF_8);withContext(Dispatchers.IO){ctx.contentResolver.openOutputStream(uri)?.use{it.write(bytes)}?:error("无法写入文件")};snack.showSnackbar("学习备份已保存，默认不含 API Key")}
        catch(e:Exception){snack.showSnackbar(e.message?:"备份失败")}
    }}
    val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->if(uri!=null)scope.launch{
        try{val n=repo.importBackup(JSONObject(readDocument(ctx,uri)));reload();onChanged();snack.showSnackbar("已合并 $n 条记录")}
        catch(e:Exception){snack.showSnackbar(e.message?:"导入失败")}
    }}
    BackHandler(onBack=onBack)
    Scaffold(snackbarHost={GlassSnackbarHost(snack)},containerColor=MaterialTheme.colorScheme.background,contentWindowInsets=WindowInsets(0,0,0,0)){padding->
        Column(Modifier.fillMaxSize().padding(padding)){
            NativePageTitle("设置与备份","全原生 · 学习数据留在本机",onBack)
            LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(16.dp)){
                item{
                    SectionLabel("学习数据")
                    CardGroup{
                        RowCell("导出学习备份","JSON · 默认排除 API Key",Icons.Outlined.SaveAlt){export.launch("滇考学习备份.json")}
                        Hairline();RowCell("导入/合并备份","支持旧版本与桌面版备份；保留较新的记录",Icons.Outlined.FolderOpen){import.launch(arrayOf("application/json","text/plain","application/octet-stream"))}
                    }
                }
                item{
                    SectionLabel("阅读与练习")
                    CardGroup{Column(Modifier.padding(16.dp)){
                        Row(verticalAlignment=Alignment.CenterVertically){Text("显示作答计时",Modifier.weight(1f));Switch(showTimer,{showTimer=it;scope.launch{repo.saveSettings(json("ui" to json("showTimer" to it)))}})}
                        Spacer(Modifier.height(10.dp))
                        Text("题目字号",fontSize=13.sp)
                        GlassSegmentedTabs(listOf("小","标准","大"),listOf("sm","md","lg").indexOf(fontSize).coerceAtLeast(0),{fontSize=listOf("sm","md","lg")[it];scope.launch{repo.saveSettings(json("ui" to json("fontSize" to fontSize)))}})
                    }}
                }
                item{
                    SectionLabel("AI 解题与申论批改")
                    CardGroup{Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(11.dp)){
                        Text("仅在你主动点击讲解、批改并确认时向自己配置的模型发送对应题目、文本材料和作答。AI 反馈非官方。",fontSize=13.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                        GlassSegmentedTabs(listOf("OpenAI 兼容","Gemini"),if(protocol=="gemini")1 else 0,{protocol=if(it==1)"gemini" else "openai"})
                        OutlinedTextField(endpoint,{endpoint=it},label={Text("HTTPS 接口地址")},modifier=Modifier.fillMaxWidth(),singleLine=true)
                        OutlinedTextField(model,{model=it},label={Text("模型名称")},modifier=Modifier.fillMaxWidth(),singleLine=true)
                        OutlinedTextField(key,{key=it},label={Text("API Key")},modifier=Modifier.fillMaxWidth(),singleLine=true,
                            visualTransformation=if(reveal)VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon={IconButton({reveal=!reveal}){Icon(if(reveal)Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,"显示或隐藏密钥")}})
                        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                            InkButton("保存配置",Modifier.weight(1f),loaded&&!busy){scope.launch{repo.saveSettings(json("byok" to config()));snack.showSnackbar("配置保存在本机")}}
                            OutlinedButton(onClick={testConfirm=true},enabled=loaded&&!busy,modifier=Modifier.weight(1f)){Text("测试连接")}
                        }
                        if(busy)StatusDots("正在连接模型",true)
                    }}
                }
                item{
                    FoldPanel("高级接口配置","可选 HTTPS 中转；不允许明文 HTTP",advanced,{advanced=it}){
                        Column(Modifier.padding(16.dp)){OutlinedTextField(proxy,{proxy=it},label={Text("HTTPS 中转地址")},modifier=Modifier.fillMaxWidth());Spacer(Modifier.height(8.dp));InkButton("保存中转",Modifier.fillMaxWidth()){scope.launch{repo.saveSettings(json("byok" to config()));snack.showSnackbar("已保存")}}}
                    }
                }
            }
        }
    }
    if(testConfirm)AlertDialog(onDismissRequest={testConfirm=false},title={Text("测试模型连接？")},text={Text("将发送一条仅包含 OK 测试指令的 API 请求，可能使用少量模型额度。")},
        confirmButton={TextButton(onClick={testConfirm=false;scope.launch{busy=true;try{ByokNative.test(config());snack.showSnackbar("模型连接成功")}catch(e:Exception){snack.showSnackbar(e.message?:"连接失败")}finally{busy=false}}}){Text("测试")}},
        dismissButton={TextButton(onClick={testConfirm=false}){Text("取消")}})
}
@Composable internal fun NativeWrongPage(records:List<JSONObject>,repo:StudyRepository,onBack:()->Unit,onChanged:()->Unit,onPractice:(String)->Unit){
    val scope=rememberCoroutineScope();var selected by remember{mutableStateOf<JSONObject?>(null)}
    var showMastered by remember{mutableStateOf(false)};var filter by remember{mutableStateOf("all")}
    var local by remember(records){mutableStateOf(records)}
    LaunchedEffect(records){local=records}
    val filtered=local.filter{it.optBoolean("mastered")==showMastered&&(filter=="all"||it.text("sectionId")==filter)}
    BackHandler {if(selected!=null)selected=null else onBack()}
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)){
        NativePageTitle("错题本","巩固每一道错题与存疑题",onBack)
        Column(Modifier.fillMaxWidth().padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
            GlassSegmentedTabs(listOf("待巩固","已掌握"),if(showMastered)1 else 0,{showMastered=it==1})
            Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)){
                Pill("全部",filter=="all",{filter="all"})
                local.distinctBy{it.text("sectionId")}.forEach{r->Pill(r.text("sectionName").ifBlank{"综合"},filter==r.text("sectionId"),{filter=r.text("sectionId")})}
            }
            if(!showMastered)InkButton("重刷当前错题（最多30题）",Modifier.fillMaxWidth(),filtered.isNotEmpty()){onPractice(filter)}
        }
        LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(9.dp)){
            items(filtered,key={it.text("id")}){r->
                CardGroup{RowCell(r.optJSONObject("questionSnapshot")?.text("stem")?.replace(Regex("<[^>]+>"),"")?.take(75).orEmpty().ifBlank{"原题"},
                    "${r.text("sectionName")} · 错 ${r.optInt("wrongCount")} 次 / 存疑 ${r.optInt("uncertainCount")} 次"+r.text("lastWrongReason").let{if(it.isBlank())"" else " · $it"},Icons.Outlined.BookmarkBorder){selected=r}}
            }
            if(filtered.isEmpty())item{Text("暂无记录",Modifier.padding(24.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)}
        }
    }
    selected?.let{r->
        val q=r.optJSONObject("questionSnapshot")?:JSONObject()
        AlertDialog(onDismissRequest={selected=null},title={Text("错题详情")},text={Column(Modifier.heightIn(max=400.dp).verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
            RichStudyText(q.text("stem"),15)
            q.optJSONObject("options")?.let{o->o.keys().forEach{k->Text("$k. ${o.text(k)}")}}
            Text("参考答案：${r.text("correctAnswer")} · 最近错误答案：${r.text("lastWrongAnswer")}",fontWeight=FontWeight.Medium)
            RichStudyText(q.text("analysis"),14)
        }},confirmButton={TextButton(onClick={scope.launch{
            val mastered=!r.optBoolean("mastered");repo.markWrong(r.text("id"),mastered);local=local.map{if(it.text("id")==r.text("id"))it.copyJson().put("mastered",mastered) else it};selected=null;onChanged()
        }}){Text(if(r.optBoolean("mastered"))"恢复待巩固" else "标为已掌握")}},dismissButton={TextButton({selected=null}){Text("关闭")}})
    }
}
@Composable internal fun NativeExamPage(onBack:()->Unit){
    var score by remember{mutableStateOf("")}
    val thresholds=listOf("省级机关" to 110,"州市级机关" to 105,"县级机关" to 95,"非边远乡镇" to 90,"艰苦边远乡镇" to 85,"行政执法类／省属监狱基层" to 100)
    BackHandler(onBack=onBack)
    Column(Modifier.fillMaxSize()){
        NativePageTitle("云南考情","仅展示 2026 年历史合格线，不是进面分",onBack)
        LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(15.dp)){
            item{YunnanSceneStrip(YunnanScene.MILE,"家乡的方向","弥勒 · 红砖艺术")}
            item{CardGroup{Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                Text("2026 云南省考",fontSize=22.sp,fontWeight=FontWeight.Bold)
                Text("公共科目行测+申论合计 200 分制。以下是笔试合格线，不代表具体岗位入围分数。",fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(score,{score=it},label={Text("输入两科合计参考分")},singleLine=true,modifier=Modifier.fillMaxWidth())
            }}}
            items(thresholds){(label,value)->CardGroup{Column(Modifier.padding(16.dp)){
                Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f),fontWeight=FontWeight.Medium);Text("$value",fontSize=23.sp,fontWeight=FontWeight.Bold)}
                score.toDoubleOrNull()?.let{s->if(s in 0.0..200.0){StudyProgress((s/200).toFloat());Text(if(s>=value)"达到该历史合格线" else "距历史合格线 ${String.format("%.1f",value-s)} 分",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)}}
            }}}
            item{Text("公安机关执法勤务类还需专业科目，2026 年三科合计合格线 145/300。请以当年招录公告及岗位实际要求为准。\n来源：蒙自市政府 2026 年云南省考笔试合格分数线公告（hhmz.gov.cn/info/57511/653351.htm）。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,lineHeight=18.sp)}
        }
    }
}
