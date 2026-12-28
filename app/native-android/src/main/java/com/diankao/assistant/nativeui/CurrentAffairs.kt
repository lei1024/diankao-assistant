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
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object AffairsStore {
    const val root="https://raw.githubusercontent.com/lei1024/diankao-assistant/current-affairs/"
    private fun prefs(c:Context)=c.getSharedPreferences("affairs_v1",Context.MODE_PRIVATE)
    fun validLink(s:String):Boolean=runCatching {
        val u=java.net.URI(s);val h=u.host.orEmpty()
        u.scheme=="https"&&u.userInfo==null&&(h.endsWith(".gov.cn")||h in setOf("yn.yunnan.cn","www.yunnan.cn","news.yunnan.cn"))
    }.getOrDefault(false)
    fun validate(j:JSONObject):JSONObject {
        require(j.optInt("schema")==1 && j.text("date").matches(Regex("\\d{4}-\\d{2}-\\d{2}"))){"时政源格式异常"}
        require(j.items("cards").size in 1..500)
        require(j.items("cards").all{row->row.text("id").matches(Regex("[a-f0-9]{20}"))&&validLink(row.text("url"))&&
            row.text("title").length in 1..150&&row.text("date").matches(Regex("\\d{4}-\\d{2}-\\d{2}"))&&
            row.text("kind") in setOf("editorial","metadata")&&row.text("region") in setOf("全国","云南")&&
            listOf("summary","exam","essay","recall").all{k->row.text(k).length in 1..700}})
        return j
    }
    private fun source(c:Context,file:String):JSONObject {
        val cached=prefs(c).getString(file,null)
        return runCatching{validate(JSONObject(cached?:error("no cache")))}.getOrElse{
            validate(c.assets.open("current-affairs/$file").bufferedReader().use{JSONObject(it.readText())})
        }
    }
    fun read(c:Context):List<JSONObject>{
        val data=source(c,"feed.json").items("cards")+source(c,"editorial.json").items("cards")
        return data.reversed().distinctBy{it.text("url")}.sortedWith(compareByDescending<JSONObject>{it.text("date")}.thenByDescending{it.text("kind")=="editorial"})
    }
    fun updated(c:Context)=source(c,"feed.json").text("date")
    fun editorialDate(c:Context)=source(c,"editorial.json").text("date")
    fun favorite(c:Context,id:String)=prefs(c).getStringSet("favorites",emptySet())?.contains(id)==true
    fun readQuiz(c:Context,id:String)=prefs(c).getStringSet("reviewed",emptySet())?.contains(id)==true
    fun mark(c:Context,key:String,id:String,value:Boolean){
        val set=prefs(c).getStringSet(key,emptySet()).orEmpty().toMutableSet()
        if(value)set.add(id)else set.remove(id);prefs(c).edit().putStringSet(key,set).apply()
    }
    private fun remote(file:String):JSONObject {
        require(file in setOf("feed.json","editorial.json"))
        val endpoints=listOf(root+file,
            "https://api.github.com/repos/lei1024/diankao-assistant/contents/"+file+"?ref=current-affairs",
            "https://cdn.jsdelivr.net/gh/lei1024/diankao-assistant@current-affairs/"+file)
        for(url in endpoints){
            runCatching{download(url)}.getOrNull()?.let{return it}
        }
        error("更新服务暂不可达")
    }
    private fun download(url:String):JSONObject{
        val con=URL(url).openConnection() as HttpsURLConnection
        con.connectTimeout=4500;con.readTimeout=6500;con.instanceFollowRedirects=false
        con.setRequestProperty("User-Agent","DianKaoStudy/5.0")
        if(URL(url).host=="api.github.com")con.setRequestProperty("Accept","application/vnd.github.raw+json")
        try {
            require(con.responseCode==200){"更新服务暂不可达"}
            val b=con.inputStream.use{input->
                val out=java.io.ByteArrayOutputStream();val buf=ByteArray(8192)
                while(true){val n=input.read(buf);if(n<0)break;require(out.size()+n<=2_000_000);out.write(buf,0,n)}
                out.toString("UTF-8")
            }
            return validate(JSONObject(b))
        }finally{con.disconnect()}
    }
    suspend fun refresh(c:Context,force:Boolean=false):String=withContext(Dispatchers.IO){
        val p=prefs(c)
        if(!force && System.currentTimeMillis()-p.getLong("lastAttempt",0)<6*60*60*1000)return@withContext ""
        p.edit().putLong("lastAttempt",System.currentTimeMillis()).apply()
        val fetched=listOf("feed.json","editorial.json").map{file->async{file to runCatching{remote(file)} }}.awaitAll()
        var successes=0
        for((file,res) in fetched)res.getOrNull()?.let{j->
            if(j.text("date")>=source(c,file).text("date")){
                p.edit().putString(file,j.toString()).apply();successes++
            }
        }
        if(successes==0)"更新暂不可用，正在显示已缓存资料" else if(successes==1)"部分来源成功更新，其他资料保留缓存" else "已同步最新时政资料"
    }
}
@Composable internal fun CurrentAffairsCard(onOpen:()->Unit){
    val c=LocalContext.current
    var date by remember{mutableStateOf(AffairsStore.updated(c))}
    var total by remember{mutableIntStateOf(AffairsStore.read(c).size)}
    LaunchedEffect(Unit){
        AffairsStore.refresh(c,false);date=AffairsStore.updated(c);total=AffairsStore.read(c).size
    }
    CardGroup(Modifier.clickable(onClick=onOpen)){
        Row(Modifier.padding(17.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(48.dp).background(Color(0xFFD9E8DB),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                Icon(Icons.Outlined.Newspaper,null,tint=Color(0xFF215D4B),modifier=Modifier.size(27.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal=13.dp)){
                Text("每日时政 · 申论素材",fontSize=17.sp,fontWeight=FontWeight.Bold)
                Text("权威来源 · $total 条 · $date",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight,null)
        }
    }
}
@Composable internal fun CurrentAffairsPage(onBack:()->Unit){
    val c=LocalContext.current;val scope=rememberCoroutineScope()
    var cards by remember{mutableStateOf(AffairsStore.read(c))}
    var filter by rememberSaveable{mutableStateOf("精选")}
    var selected by rememberSaveable{mutableStateOf("")}
    var showAnswer by rememberSaveable{mutableStateOf(false)}
    var status by remember{mutableStateOf("")}
    var busy by remember{mutableStateOf(false)}
    var revision by remember{mutableIntStateOf(0)}
    fun refresh(force:Boolean){
        if(busy)return
        scope.launch{busy=true;try{status=AffairsStore.refresh(c,force);cards=AffairsStore.read(c)}finally{busy=false}}
    }
    LaunchedEffect(Unit){refresh(false)}
    BackHandler {if(selected.isNotEmpty()){selected="";showAnswer=false}else onBack()}
    val item=cards.firstOrNull{it.text("id")==selected}
    Column(Modifier.fillMaxSize()){
        NativePageTitle(if(item==null)"每日时政" else "知识卡片",if(item==null)"每天更新 · 先理解再记忆" else item.text("theme")){if(item!=null){selected="";showAnswer=false}else onBack()}
        if(item==null){
            val shown=when(filter){
                "精选"->cards.filter{it.text("kind")=="editorial"}
                "云南","全国"->cards.filter{it.text("region")==filter}
                "收藏"->remember(cards,revision){cards.filter{AffairsStore.favorite(c,it.text("id"))}}
                "待回忆"->remember(cards,revision){cards.filter{it.text("kind")=="editorial"&&!AffairsStore.readQuiz(c,it.text("id"))}}
                else->cards
            }
            LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Column(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF123E35),Color(0xFF306C59))),RoundedCornerShape(23.dp)).padding(20.dp)){
                        Text("今日阅读室",color=Color(0xFFD4EEE4),fontSize=13.sp)
                        Text("把时事变成答题素材",color=Color.White,fontSize=23.sp,fontWeight=FontWeight.Bold)
                        Text("采集 "+AffairsStore.updated(c)+" · 精选 "+AffairsStore.editorialDate(c),color=Color(0xFFD4EEE4),fontSize=12.sp,modifier=Modifier.padding(top=7.dp))
                        Row(verticalAlignment=Alignment.CenterVertically){
                            Text("不转载新闻全文 · 不预测命题",color=Color(0xFFD4EEE4),fontSize=12.sp,modifier=Modifier.weight(1f))
                            TextButton(onClick={refresh(true)},enabled=!busy){Text(if(busy)"更新中…" else "刷新",color=Color.White)}
                        }
                    }
                    if(status.isNotBlank())Text(status,fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant,modifier=Modifier.padding(6.dp))
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp),contentPadding=PaddingValues(top=12.dp)){
                        items(listOf("精选","云南","全国","全部","收藏","待回忆")){f->Pill(f,filter==f,{filter=f})}
                    }
                }
                if(shown.isEmpty())item{Text("这里还没有资料",Modifier.padding(20.dp),color=MaterialTheme.colorScheme.onSurfaceVariant)}
                items(shown,key={it.text("id")}){row->
                    CardGroup(Modifier.clickable{selected=row.text("id");showAnswer=false}){
                        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text(row.text("theme")+" · "+row.text("region"),fontSize=12.sp,color=MaterialTheme.colorScheme.secondary,modifier=Modifier.weight(1f))
                                Text(if(row.text("kind")=="editorial")"精选解读" else "自动线索",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(row.text("title"),fontSize=17.sp,fontWeight=FontWeight.SemiBold)
                            Text(row.text("source")+"  ·  "+row.text("date"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                            if(row.text("kind")=="editorial")Text(row.text("summary"),fontSize=14.sp,maxLines=3,lineHeight=21.sp)
                            Row(verticalAlignment=Alignment.CenterVertically){
                                Text(if(remember(revision,row.text("id")){AffairsStore.readQuiz(c,row.text("id"))})"已回忆" else "阅读 / 自测",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary,modifier=Modifier.weight(1f))
                                IconButton(onClick={val id=row.text("id");AffairsStore.mark(c,"favorites",id,!AffairsStore.favorite(c,id));revision++}){
                                    val saved=remember(revision,row.text("id")){AffairsStore.favorite(c,row.text("id"))}
                                    Icon(if(saved)Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,if(saved)"取消收藏" else "收藏")
                                }
                            }
                        }
                    }
                }
            }
        }else{
            val id=item.text("id")
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                Text(item.text("title"),fontSize=24.sp,fontWeight=FontWeight.Bold,lineHeight=33.sp)
                Text(item.text("source")+" · "+item.text("date")+" · "+(if(item.text("kind")=="editorial")"精选解读" else "标题线索，需查原文"),fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                for((label,key) in listOf("事实与背景" to "summary","行测怎么考" to "exam","申论怎么用" to "essay")){
                    CardGroup{Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){SectionLabel(label);Text(item.text(key),fontSize=16.sp,lineHeight=25.sp)}}
                }
                CardGroup{
                    Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                        Text("闭眼回忆",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                        Text(item.text("recall"),fontSize=16.sp,lineHeight=24.sp)
                        if(showAnswer){
                            Text(item.text("answer").ifBlank{"打开来源，核对你的复述是否符合原文。"},fontSize=15.sp,lineHeight=23.sp)
                            InkButton("已完成回忆",Modifier.fillMaxWidth()){AffairsStore.mark(c,"reviewed",id,true);revision++;selected="";showAnswer=false}
                        }else InkButton("查看参考",Modifier.fillMaxWidth()){showAnswer=true}
                    }
                }
                OutlinedButton(onClick={if(AffairsStore.validLink(item.text("url")))runCatching{c.startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(item.text("url"))))}},modifier=Modifier.fillMaxWidth()){Icon(Icons.Outlined.OpenInNew,null);Spacer(Modifier.width(8.dp));Text("查看来源原文")}
                val saved=remember(revision,id){AffairsStore.favorite(c,id)}
                OutlinedButton(onClick={AffairsStore.mark(c,"favorites",id,!saved);revision++},modifier=Modifier.fillMaxWidth()){
                    Text(if(saved)"取消收藏" else "收藏为申论素材")
                }
                Text("素材分析为学习建议；观点、指标和生效日期以原文为准。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
