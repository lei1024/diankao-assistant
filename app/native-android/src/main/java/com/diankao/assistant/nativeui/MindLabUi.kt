package com.diankao.assistant.nativeui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.LifecycleResumeEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import kotlin.random.Random

@Composable internal fun MindLabCard(onOpen:()->Unit){
    CardGroup(Modifier.clickable(onClick=onOpen)){
        Row(Modifier.padding(17.dp),verticalAlignment=Alignment.CenterVertically){
            Box(Modifier.size(48.dp).background(Color(0xFFE8DDF2),RoundedCornerShape(15.dp)),contentAlignment=Alignment.Center){
                Icon(Icons.Outlined.Psychology,null,tint=Color(0xFF765B91),modifier=Modifier.size(27.dp))
            }
            Column(Modifier.weight(1f).padding(horizontal=12.dp)){
                Text("思维训练室",fontSize=17.sp,fontWeight=FontWeight.Bold)
                Text("找数、推理、工作记忆、注意力 · 10种原创任务",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.Outlined.ChevronRight,null)
        }
    }
}
@Composable internal fun MindLabPage(repo:StudyRepository,onBack:()->Unit){
    val scope=rememberCoroutineScope()
    var level by rememberSaveable{mutableIntStateOf(1)}
    var selected by remember{mutableStateOf<MindType?>(null)}
    var result by remember{mutableStateOf<JSONObject?>(null)}
    var history by remember{mutableStateOf(emptyList<JSONObject>())}
    var records by rememberSaveable{mutableStateOf(false)}
    var error by remember{mutableStateOf("")}
    LaunchedEffect(result){runCatching{repo.mindRuns()}.onSuccess{history=it}}
    if(selected!=null){
        val game=selected!!
        key(game.id){MindGame(game,level,onBack={selected=null},onResult={row->
            scope.launch{try{repo.saveMindRun(row);result=row;selected=null;error=""}catch(e:Exception){error=e.message?:"保存失败";selected=null}}
        })}
        return
    }
    BackHandler{if(result!=null)result=null else onBack()}
    Column(Modifier.fillMaxSize()){
        NativePageTitle(if(result!=null)"训练总结" else "思维训练室","独立小游戏 · 不作为公考能力或认知测评"){if(result!=null)result=null else onBack()}
        if(error.isNotBlank())Text(error,Modifier.padding(14.dp),color=MaterialTheme.colorScheme.error)
        val r=result
        if(r!=null){
            Column(Modifier.fillMaxSize().padding(17.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                CardGroup{Column(Modifier.padding(20.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
                    Text(MindEngine.type(r.text("kind"))?.title.orEmpty(),fontSize=24.sp,fontWeight=FontWeight.Bold)
                    Text(r.text("outcome"),fontSize=28.sp,color=MaterialTheme.colorScheme.secondary,fontWeight=FontWeight.Bold)
                    Text("有效操作 "+r.optInt("attempts")+" 次 · 正确 "+r.optInt("correct")+" 次",fontSize=16.sp)
                    Text("活动用时 "+speedTime(r.optLong("elapsedMs")),fontSize=17.sp,fontWeight=FontWeight.Medium)
                    Text("不同游戏的操作定义不同；仅在同一游戏、同难度下观察变化，不与真题分数合并。",fontSize=13.sp,lineHeight=21.sp)
                    InkButton("再练一轮",Modifier.fillMaxWidth()){selected=MindEngine.type(r.text("kind"));result=null}
                    OutlinedButton(onClick={result=null},modifier=Modifier.fillMaxWidth()){Text("返回训练室")}
                }}
            }
        }else{
            LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
                item{
                    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondary.copy(alpha=.12f),RoundedCornerShape(18.dp)).padding(18.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
                        Text("让脑子进入学习状态",fontSize=23.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
                        Text("把找数、逻辑、短时记忆和注意力做成独立短练习。用作热身与趣味练习，不用它替代真题训练。",fontSize=14.sp,lineHeight=22.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
                        (1..3).forEach{n->Pill(SpeedEngine.difficultyLabel(n),level==n,{level=n},Modifier.weight(1f))}
                    }
                    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
                        Text("选择训练",fontWeight=FontWeight.Bold,modifier=Modifier.weight(1f))
                        TextButton(onClick={records=!records}){Text(if(records)"收起记录" else "训练记录")}
                    }
                }
                if(records){
                    items(history.take(50),key={it.text("id")}){row->
                        CardGroup(Modifier.clickable{result=row}){
                            Column(Modifier.padding(14.dp)){
                                Text(MindEngine.type(row.text("kind"))?.title.orEmpty(),fontWeight=FontWeight.Bold)
                                Text(row.text("outcome")+" · "+speedTime(row.optLong("elapsedMs"))+" · "+SpeedEngine.difficultyLabel(row.optInt("difficulty")),fontSize=12.sp)
                            }
                        }
                    }
                    if(history.isEmpty())item{Text("还没有思维训练记录",Modifier.padding(16.dp))}
                }
                for((group,ts) in MindEngine.types.groupBy{it.group}){
                    item{SectionLabel(group)}
                    items(ts.chunked(2),key={it.first().id}){pair->
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                            pair.forEach{t->CardGroup(Modifier.weight(1f).clickable{selected=t}){
                                Column(Modifier.padding(15.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
                                    Text(t.title,fontSize=16.sp,fontWeight=FontWeight.SemiBold)
                                    Text(t.description,fontSize=12.sp,lineHeight=18.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }}
                            if(pair.size==1)Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
@Composable private fun MindGame(game:MindType,level:Int,onBack:()->Unit,onResult:(JSONObject)->Unit){
    var elapsed by remember{mutableLongStateOf(0)}
    var attempts by remember{mutableIntStateOf(0)}
    var correct by remember{mutableIntStateOf(0)}
    var paused by remember{mutableStateOf(false)}
    var foreground by remember{mutableStateOf(true)}
    var confirm by remember{mutableStateOf(false)}
    var ending by remember{mutableStateOf(false)}
    val active=foreground&&!paused&&!confirm&&!ending
    val seed=remember{Random.nextLong()}
    fun mark(ok:Boolean){if(!ending){attempts++;if(ok)correct++}}
    fun end(label:String){if(!ending){ending=true;onResult(MindEngine.result(game.id,level,correct,attempts,elapsed,label))}}
    LifecycleResumeEffect(Unit){foreground=true;onPauseOrDispose{foreground=false}}
    LaunchedEffect(active){if(active){var t=SystemClock.elapsedRealtime();while(true){delay(100);val now=SystemClock.elapsedRealtime();elapsed+=(now-t).coerceAtLeast(0);t=now}}}
    BackHandler{confirm=true}
    Column(Modifier.fillMaxSize()){
        Row(Modifier.fillMaxWidth().padding(8.dp),verticalAlignment=Alignment.CenterVertically){
            IconButton(onClick={confirm=true}){Icon(Icons.AutoMirrored.Outlined.ArrowBack,"返回")}
            Column(Modifier.weight(1f)){Text(game.title,fontSize=20.sp,fontWeight=FontWeight.Bold);Text(SpeedEngine.difficultyLabel(level),fontSize=12.sp)}
            Text(speedTime(elapsed),fontSize=22.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
            IconButton(onClick={paused=!paused}){Icon(if(paused)Icons.Outlined.PlayArrow else Icons.Outlined.Pause,if(paused)"继续计时" else "暂停计时")}
        }
        Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=6.dp),horizontalArrangement=Arrangement.SpaceBetween){
            Text("正确 $correct / 操作 $attempts",fontSize=13.sp,color=MaterialTheme.colorScheme.secondary)
            TextButton(onClick={confirm=true}){Text("结束训练")}
        }
        Box(Modifier.weight(1f).fillMaxWidth()){
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
                when(game.id){
                    "schulte","rolling"->SchulteGame(seed,level,game.id=="rolling",::mark,{end("完成全部数字")})
                    "odd"->OddGame(seed,level,::mark,{end("完成全部找茬")})
                    "sudoku"->SudokuGame(seed,level,::mark,{end("唯一解验证完成")})
                    "guess"->GuessGame(seed,level,::mark,{end("成功猜出数字")})
                    "24"->TwentyFourGame(seed,::mark,{end(it)})
                    "memory","flash"->MemoryGame(seed,level,game.id=="flash",active,::mark,{end("完成全部轮次")})
                    "stroop"->StroopGame(seed,level,::mark,{end("完成墨色判断")})
                    "rotation"->RotationGame(seed,level,::mark,{end("完成图形旋转")})
                }
            }
            if(paused)Surface(Modifier.fillMaxSize().clickable{paused=false},color=MaterialTheme.colorScheme.background){
                Column(Modifier.fillMaxSize().padding(20.dp),verticalArrangement=Arrangement.Center,horizontalAlignment=Alignment.CenterHorizontally){
                    Text("训练已暂停",fontSize=25.sp,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.height(12.dp));Text("点击继续",color=MaterialTheme.colorScheme.secondary)
                }
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("结束当前思维练习？")},text={Text("可保存已经完成的操作及活动用时。短时游戏不保存未完成的棋盘或记忆内容。")},
        confirmButton={TextButton(onClick={end("提前结束")}){Text("结束并记录")}},dismissButton={Row{TextButton(onClick={confirm=false}){Text("继续")};TextButton(onClick=onBack){Text("不保存返回")}}})
}
@Composable private fun SchulteGame(seed:Long,level:Int,rolling:Boolean,onMark:(Boolean)->Unit,onDone:()->Unit){
    val n=level+2;val r=remember{Random(seed)}
    var grid by remember{mutableStateOf((1..n*n).shuffled(r))}
    var target by remember{mutableIntStateOf(1)}
    Text("下一目标：$target",fontSize=29.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
    Text(if(rolling)"每次命中后重新排列数字，继续寻找下一目标。" else "从1开始，按顺序点击所有数字。",fontSize=14.sp,lineHeight=21.sp)
    grid.chunked(n).forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        row.forEach{v->Surface(Modifier.weight(1f).height(63.dp).clickable(enabled=v>=target){
            val ok=v==target;onMark(ok);if(ok){target++;if(target>n*n)onDone()else if(rolling)grid=grid.shuffled(r)}
        },color=if(v<target)MaterialTheme.colorScheme.secondary.copy(alpha=.2f) else MaterialTheme.colorScheme.surface,shape=RoundedCornerShape(9.dp),border=BorderStroke(.7.dp,MaterialTheme.colorScheme.outline)){
            Box(contentAlignment=Alignment.Center){Text(if(v<target)"✓"else v.toString(),fontSize=24.sp,fontWeight=FontWeight.Bold)}
        }}
    }}
}
@Composable private fun OddGame(seed:Long,level:Int,onMark:(Boolean)->Unit,onDone:()->Unit){
    var round by remember{mutableIntStateOf(0)}
    val n=if(level==1)4 else 5;val total=if(level==3)12 else 8
    val pair=remember(round){listOf("未" to "末","土" to "士","己" to "已","日" to "曰","人" to "入","大" to "太","木" to "术","戊" to "戌").random(Random(seed+round))}
    val index=remember(round){Random(seed xor round.toLong()*314159).nextInt(n*n)}
    Text("找出唯一的「"+pair.second+"」",fontSize=21.sp,fontWeight=FontWeight.Bold)
    Text("第 "+(round+1)+" / $total 题",fontSize=13.sp)
    repeat(n){i->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(5.dp)){
        repeat(n){j->val k=i*n+j
            OutlinedButton(onClick={val ok=k==index;onMark(ok);if(ok){if(round+1>=total)onDone()else round++}},modifier=Modifier.weight(1f).height(55.dp),shape=RoundedCornerShape(8.dp),contentPadding=PaddingValues(0.dp)){
                Text(if(k==index)pair.second else pair.first,fontSize=21.sp)
            }
        }
    }}
}
@Composable private fun SudokuGame(seed:Long,level:Int,onMark:(Boolean)->Unit,onDone:()->Unit){
    val block=if(level==1)2 else 3;val puzzle=remember{MindEngine.sudoku(block,Random(seed),level)};val n=block*block
    val board=remember{puzzle.clues.toMutableStateList()}
    var chosen by remember{mutableIntStateOf(puzzle.clues.indexOf(0))}
    var note by remember{mutableStateOf("每行、每列、每宫都不能重复。")}
    Text("$n × $n 数独 · 唯一解",fontSize=22.sp,fontWeight=FontWeight.Bold)
    Text(note,fontSize=14.sp)
    repeat(n){i->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
        repeat(n){j->
            val k=i*n+j;val clue=puzzle.clues[k]!=0
            Surface(Modifier.weight(1f).aspectRatio(1f).clickable(enabled=!clue){chosen=k},shape=RoundedCornerShape(4.dp),
                color=when{chosen==k->MaterialTheme.colorScheme.secondary.copy(alpha=.25f);clue->MaterialTheme.colorScheme.surfaceVariant;else->MaterialTheme.colorScheme.surface},
                border=BorderStroke(if(j%block==0||i%block==0)1.5.dp else .5.dp,MaterialTheme.colorScheme.outline)){
                Box(contentAlignment=Alignment.Center){Text(if(board[k]==0)""else board[k].toString(),fontSize=if(n==9)17.sp else 25.sp,fontWeight=if(clue)FontWeight.Bold else FontWeight.Medium)}
            }
        }
    }}
    Text("剩余 "+board.count{it==0}+" 格",fontSize=13.sp,color=MaterialTheme.colorScheme.secondary)
    (1..n).toList().chunked(if(n==9)3 else 4).forEach{row->Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
        row.forEach{v->InkButton(v.toString(),Modifier.weight(1f),enabled=chosen>=0&&board[chosen]==0){
            val ok=puzzle.solution[chosen]==v;onMark(ok)
            if(ok){board[chosen]=v;note="填入正确";chosen=board.indexOf(0);if(chosen<0)onDone()}else note="该数不符合唯一解，检查同行、列与宫。"
        }}
    }}
}
@Composable private fun MindDigits(raw:String,sign:Boolean=false,onChange:(String)->Unit){
    val rows=listOf(listOf("1","2","3","4"),listOf("5","6","7","8"),listOf(if(sign)"±"else"清空","9","0","⌫"))
    rows.forEach{row->Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(7.dp)){
        row.forEach{k->OutlinedButton(onClick={onChange(when(k){"⌫"->raw.dropLast(1);"清空"->"";"±"->if(raw.startsWith("-"))raw.removePrefix("-")else "-"+raw;else->if(raw.length<12)raw+k else raw})},
            modifier=Modifier.weight(1f).height(51.dp),shape=RoundedCornerShape(10.dp),contentPadding=PaddingValues(4.dp)){Text(k,fontSize=if(k.length==1)21.sp else 13.sp,fontWeight=FontWeight.Bold)}}
    }}
}
@Composable private fun GuessGame(seed:Long,level:Int,onMark:(Boolean)->Unit,onDone:()->Unit){
    val size=level+2
    val secret=remember{(0..9).shuffled(Random(seed)).take(size).joinToString("")}
    var raw by remember{mutableStateOf("")}
    val guesses=remember{mutableStateListOf<Triple<String,Int,Int>>()}
    Text("猜 $size 位互不相同的数字",fontSize=22.sp,fontWeight=FontWeight.Bold)
    Text("A 表示数字与位置都正确；B 表示数字正确但位置不同。",fontSize=13.sp,lineHeight=20.sp)
    Text(raw.ifBlank{"_".repeat(size)},fontSize=32.sp,fontWeight=FontWeight.Bold,textAlign=TextAlign.Center,modifier=Modifier.fillMaxWidth())
    MindDigits(raw,onChange={raw=it.take(size)})
    InkButton("提交猜测",Modifier.fillMaxWidth(),enabled=raw.length==size&&raw.toSet().size==size){
        val (a,b)=MindEngine.bulls(secret,raw);guesses.add(Triple(raw,a,b));onMark(a==size);raw="";if(a==size)onDone()
    }
    guesses.reversed().take(12).forEach{(g,a,b)->CardGroup{Row(Modifier.padding(12.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(g,Modifier.weight(1f),fontWeight=FontWeight.Bold);Text(a.toString()+"A "+b+"B",color=MaterialTheme.colorScheme.secondary)}}}
}
@Composable private fun TwentyFourGame(seed:Long,onMark:(Boolean)->Unit,onDone:(String)->Unit){
    val original=remember{MindEngine.numbers24(Random(seed)).map{MindEngine.Term(MindEngine.Rational.of(it.toLong()),it.toString())}}
    var terms by remember{mutableStateOf(original)}
    var selected by remember{mutableStateOf(emptyList<Int>())}
    val history=remember{mutableStateListOf<List<MindEngine.Term>>()}
    var note by remember{mutableStateOf("选两个数（顺序决定减除方向），再选择运算。")}
    var shown by remember{mutableStateOf(false)}
    Text("用四个数得到 24",fontSize=24.sp,fontWeight=FontWeight.Bold)
    Text("原数字："+original.joinToString(" · "){it.value.toString()},fontSize=17.sp)
    Text(note,fontSize=14.sp,lineHeight=22.sp)
    terms.chunked(2).forEachIndexed{i,row->Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        row.forEachIndexed{j,t->val index=i*2+j;Pill(t.value.toString(),index in selected,{
            selected=if(index in selected)selected.filter{it!=index}else (selected+index).takeLast(2)
        },Modifier.weight(1f))}
    }}
    Row(horizontalArrangement=Arrangement.spacedBy(7.dp)){
        listOf("+","−","×","÷").forEach{op->InkButton(op,Modifier.weight(1f),selected.size==2){
            val i=selected[0];val j=selected[1];val a=terms[i];val b=terms[j];val value=a.value.apply(b.value,op)
            if(value==null){note="除数不能为0";return@InkButton}
            history.add(terms);val expr="("+a.expression+" "+op+" "+b.expression+")"
            terms=terms.filterIndexed{k,_->k!=i&&k!=j}+MindEngine.Term(value,expr);selected=emptyList()
            note=expr+" = "+value.toString()
            if(terms.size==1){val ok=terms.first().value==MindEngine.Rational.of(24);onMark(ok);if(ok)onDone("用四个数得到24")else note+=" · 不是24，可撤销再试"}
        }}
    }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        OutlinedButton(onClick={if(history.isNotEmpty()){terms=history.removeAt(history.lastIndex);selected=emptyList();note="已撤销"}},enabled=history.isNotEmpty(),modifier=Modifier.weight(1f)){Text("撤销")}
        OutlinedButton(onClick={terms=original;history.clear();selected=emptyList();note="已复位"},modifier=Modifier.weight(1f)){Text("复位")}
    }
    if(shown){Text("参考解法："+MindEngine.find24(original),fontSize=16.sp,lineHeight=24.sp);InkButton("结束参考练习",Modifier.fillMaxWidth()){onDone("已查看参考解法")}}
    else TextButton(onClick={shown=true;onMark(false)}){Text("卡住了 · 查看一个解法")}
}
@Composable private fun MemoryGame(seed:Long,level:Int,flash:Boolean,running:Boolean,onMark:(Boolean)->Unit,onDone:()->Unit){
    var round by remember{mutableIntStateOf(0)}
    val values=remember(round){val r=Random(seed+round*71);List(if(flash)level+3 else level*2+2){if(flash)r.nextInt(-9,10).takeIf{it!=0}?:1 else r.nextInt(0,10)}}
    var phase by remember{mutableStateOf("show")}
    var cursor by remember{mutableIntStateOf(0)}
    val duration=if(flash)when(level){1->1250L;2->900L;else->650L}else (level+2)*700L
    var left by remember{mutableLongStateOf(duration)}
    var raw by remember{mutableStateOf("")}
    val correct=if(flash)values.sum().toString()else values.joinToString("")
    LaunchedEffect(round,phase,cursor,running){
        if(phase=="show"&&running){
            while(left>0){delay(50);left=(left-50).coerceAtLeast(0)}
            if(flash&&cursor<values.lastIndex){cursor++;left=duration}else phase="input"
        }
    }
    Text("第 "+(round+1)+" / 5 轮",fontSize=15.sp)
    when(phase){
        "show"->{
            Text(if(flash)"依次心算这些数的和"else"记住整个数字序列",fontSize=19.sp,fontWeight=FontWeight.Bold)
            CardGroup{Box(Modifier.fillMaxWidth().height(155.dp),contentAlignment=Alignment.Center){
                Text(if(flash)values[cursor].toString()else values.joinToString(" "),fontSize=if(flash)46.sp else 31.sp,fontWeight=FontWeight.Bold)
            }}
            StudyProgress((left.toFloat()/duration).coerceIn(0f,1f))
        }
        "input"->{
            Text(if(flash)"请输入累计和"else"请按原顺序输入数字",fontSize=21.sp,fontWeight=FontWeight.Bold)
            Text(raw.ifBlank{"_"},fontSize=31.sp,modifier=Modifier.fillMaxWidth(),textAlign=TextAlign.Center)
            MindDigits(raw,flash){raw=it}
            InkButton("确认",Modifier.fillMaxWidth(),raw.isNotEmpty()&&raw!="-"){val ok=if(flash)raw.toIntOrNull()==values.sum()else raw==correct;onMark(ok);phase="review"}
        }
        else->{
            Text("参考答案："+correct,fontSize=24.sp,color=MaterialTheme.colorScheme.secondary,fontWeight=FontWeight.Bold)
            if(flash)Text(values.joinToString(" + ")+" = "+correct,fontSize=16.sp)
            Text("你的答案："+raw,fontSize=16.sp)
            InkButton(if(round==4)"完成训练"else"下一轮",Modifier.fillMaxWidth()){
                if(round==4)onDone()else{round++;phase="show";cursor=0;left=duration;raw=""}
            }
        }
    }
}
@Composable private fun StroopGame(seed:Long,level:Int,onMark:(Boolean)->Unit,onDone:()->Unit){
    val labels=listOf("红色","绿色","蓝色","橙色")
    val colors=listOf(Color(0xFFD14D50),Color(0xFF24845F),Color(0xFF386CC5),Color(0xFFB87523))
    var round by remember{mutableIntStateOf(0)}
    val count=if(level==1)10 else if(level==2)15 else 20
    val r=remember(round){Random(seed+round)}
    val word=remember(round){r.nextInt(4)}
    val ink=remember(round){if(level==1&&r.nextInt(3)==0)word else (word+1+r.nextInt(3))%4}
    Text("选择文字的墨色，不是文字的意思",fontSize=20.sp,fontWeight=FontWeight.Bold,lineHeight=27.sp)
    Text("第 "+(round+1)+" / $count 题")
    CardGroup{Box(Modifier.fillMaxWidth().height(145.dp),contentAlignment=Alignment.Center){Text(labels[word],fontSize=46.sp,fontWeight=FontWeight.Bold,color=colors[ink])}}
    labels.chunked(2).forEachIndexed{i,row->Row(horizontalArrangement=Arrangement.spacedBy(10.dp)){
        row.forEachIndexed{j,label->OutlinedButton(onClick={onMark(i*2+j==ink);if(round+1>=count)onDone()else round++},modifier=Modifier.weight(1f).height(58.dp)){Text(label,fontSize=18.sp,fontWeight=FontWeight.Bold)}}
    }}
}
@Composable private fun ShapePanel(shape:Set<NetCell>,mod:Modifier=Modifier){
    val color=MaterialTheme.colorScheme.secondary;val bg=MaterialTheme.colorScheme.surfaceVariant
    Canvas(mod.background(bg,RoundedCornerShape(12.dp))){
        val cell=kotlin.math.min(size.width,size.height)/5
        val w=shape.maxOf{it.x}+1;val h=shape.maxOf{it.y}+1
        val x=(size.width-w*cell)/2;val y=(size.height-h*cell)/2
        for(p in shape)drawRect(color,Offset(x+p.x*cell+1,y+p.y*cell+1),Size(cell-2,cell-2))
    }
}
@Composable private fun RotationGame(seed:Long,level:Int,onMark:(Boolean)->Unit,onDone:()->Unit){
    var round by remember{mutableIntStateOf(0)}
    val total=if(level==1)6 else if(level==2)8 else 10
    val trial=remember(round){MindEngine.rotationTrial(Random(seed+round*177))}
    Text("哪个图形只经过旋转，没有镜像翻转？",fontSize=20.sp,fontWeight=FontWeight.Bold,lineHeight=28.sp)
    Text("第 "+(round+1)+" / $total 题")
    ShapePanel(trial.target,Modifier.fillMaxWidth().height(140.dp))
    trial.options.chunked(2).forEachIndexed{i,row->Row(horizontalArrangement=Arrangement.spacedBy(9.dp)){
        row.forEachIndexed{j,shape->Column(Modifier.weight(1f).clickable{onMark(i*2+j==trial.correct);if(round+1>=total)onDone()else round++}.padding(3.dp),horizontalAlignment=Alignment.CenterHorizontally){
            ShapePanel(shape,Modifier.fillMaxWidth().height(105.dp));Text(('A'+i*2+j).toString(),fontWeight=FontWeight.Medium)
        }}
    }}
    Text("用于空间方向辨别热身；正式图推能力仍以真题为准。",fontSize=12.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
}
