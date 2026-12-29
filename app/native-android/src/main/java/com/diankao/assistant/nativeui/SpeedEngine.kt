package com.diankao.assistant.nativeui

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.UUID
import kotlin.random.Random
import kotlin.math.abs
import kotlin.math.roundToInt

internal data class SpeedType(val id:String,val title:String,val group:String,val note:String)
internal object SpeedEngine {
    val types=listOf(
        SpeedType("add2","两位数加减","基础口算","进位、借位与从高位拆分"),
        SpeedType("hundred","凑整百","基础口算","快速找补数"),
        SpeedType("add3","三位数加法","基础口算","拆百十个，减少进位负担"),
        SpeedType("sub3","三位数减法","基础口算","借位、凑整再调整"),
        SpeedType("mix3","三位数加减","基础口算","快速切换符号"),
        SpeedType("sum","多数相加","基础口算","配对凑整"),
        SpeedType("mixed","混合加减","基础口算","正负分组再求差"),
        SpeedType("mul21","两位数 × 一位数","基础口算","拆成十位与个位"),
        SpeedType("mul31","三位数 × 一位数","基础口算","分配律"),
        SpeedType("mul11","两位数 × 11","速算技巧","中间相加，注意进位"),
        SpeedType("mul15","两位数 × 15","速算技巧","乘10再加一半"),
        SpeedType("mul22","两位数 × 两位数","基础口算","拆因数、分配律"),
        SpeedType("div31","三位数 ÷ 一位数","基础口算","整除训练"),
        SpeedType("div32","三位数 ÷ 两位数","基础口算","试商、整除训练"),
        SpeedType("mulEst","乘法估算","速算技巧","相对误差≤3%"),
        SpeedType("div53","五位数 ÷ 三位数","速算技巧","估算相对误差≤3%"),
        SpeedType("div34","三位数 ÷ 四位数","速算技巧","求百分比，精确到0.1%"),
        SpeedType("factor","乘除 5/25/125","速算技巧","用10、100、1000转换"),
        SpeedType("f2p","分数化百分数","速算技巧","常用分数，保留1位小数"),
        SpeedType("p2f","百化分 · 找分母","速算技巧","从百分数反推单位分数"),
        SpeedType("fracCmp","分数比大小","速算技巧","比较与交叉相乘"),
        SpeedType("fracCalc","分数加减","速算技巧","通分，化成百分数"),
        SpeedType("base","估算基期量","资料专项","现期÷(1+r)，误差≤3%"),
        SpeedType("change","估算增长量","资料专项","现期×r/(1+r)，误差≤3%"),
        SpeedType("growth","增长率","资料专项","差值÷基期，保留1位小数"),
        SpeedType("share","现期比重","资料专项","部分÷整体"),
        SpeedType("pastShare","基期比重","资料专项","还原部分和整体"),
        SpeedType("average","平均量","资料专项","总量÷数量"),
        SpeedType("avgGrowth","平均数增长率","资料专项","(1+a)/(1+b)−1"),
        SpeedType("twoGrowth","隔年增长率","资料专项","(1+r₁)(1+r₂)−1"),
        SpeedType("annual","年均增长率","资料专项","复利模型"),
        SpeedType("incrementCmp","增长量比大小","资料专项","基期×增长率"),
        SpeedType("baseDiff","基期差","资料专项","分别还原基期再作差"),
        SpeedType("baseCmp","基期比大小","资料专项","比较两个基期量"),
        SpeedType("mixedGrowth","混合增长率","资料专项","基期加权"),
        SpeedType("ratioLess","分数计算 · 分子小于分母","资料专项","百分比"),
        SpeedType("ratioGreater","分数计算 · 分子大于分母","资料专项","倍数与小数"),
        SpeedType("annualAvg","年平均量","资料专项","总量除以年数"),
        SpeedType("percentCalc","百化分计算","资料专项","用常见单位分数估算"),
        SpeedType("table","一表通算","资料专项","每张表连练5个统计问题")
    )+SequenceDrills.types
    val groups=listOf("基础口算","速算技巧","资料专项")
    val speedTypes get()=types.filter{it.group!="数字推理"}
    fun domainOf(id:String)=if(type(id)?.group=="数字推理")"sequence" else "speed"
    fun domain(run:JSONObject)=run.text("domain").ifBlank{if(run.strings("kinds").all{domainOf(it)=="sequence"})"sequence"else"speed"}
    val defaultMix=listOf("add2","hundred","mix3","mul21","mul11","div31","f2p","fracCmp")
    fun type(id:String)=types.firstOrNull{it.id==id}
    fun difficultyLabel(n:Int)=when(n){1->"入门";2->"常规";else->"进阶"}
    fun bd(n:Long)=BigDecimal.valueOf(n)
    private fun ratio(n:Long,d:Long,scale:Int=12)=bd(n).divide(bd(d),scale,RoundingMode.HALF_UP)
    private fun pct(n:Long,d:Long)=ratio(n*100,d)
    private fun round(n:BigDecimal,scale:Int)=n.setScale(scale,RoundingMode.HALF_UP)
    private fun display(n:BigDecimal)=n.stripTrailingZeros().toPlainString()
    internal fun numeric(kind:String,prompt:String,value:BigDecimal,unit:String="",scale:Int=0,estimate:Boolean=false,explanation:String):JSONObject{
        val answer=if(estimate)round(value,6) else round(value,scale)
        return json("type" to kind,"prompt" to prompt,"unit" to unit,"mode" to "number","answer" to answer.toPlainString(),"scale" to scale,"estimate" to estimate,
            "instruction" to (if(estimate)"估算 · 与实际值相对误差不超过3%" else if(scale==0)"输入整数答案" else "四舍五入保留 "+scale+" 位小数")+(if(unit.isNotBlank())" · 单位 "+unit else ""),
            "explanation" to explanation)
    }
    internal fun integer(kind:String,prompt:String,n:Long,explanation:String)=numeric(kind,prompt,bd(n),explanation=explanation)
    internal fun comparison(kind:String,prompt:String,left:Long,right:Long,explanation:String)=json("type" to kind,"prompt" to prompt,"mode" to "compare",
        "unit" to "","answer" to when{left>right->"L";left<right->"R";else->"E"},"instruction" to "比较左右两个量","explanation" to explanation)
    fun problem(kind:String,difficulty:Int,r:Random):JSONObject {
        require(type(kind)!=null)
        val level=difficulty.coerceIn(1,3)
        fun two()=r.nextInt(10,when(level){1->45;2->85;else->100})
        fun three()=r.nextInt(100,when(level){1->450;2->800;else->1000})
        fun digit()=r.nextInt(if(level==1)2 else 3,10)
        fun rate(negative:Boolean=false):Int {
            val v=r.nextInt(if(level==1)5 else 3,when(level){1->16;2->36;else->61})
            return if(negative&&r.nextInt(5)==0)-v else v
        }
        fun grouped(n:Long)=n.toString()
        fun addSub(a:Int,b:Int,add:Boolean):JSONObject{
            val x=if(add)a else maxOf(a,b);val y=if(add)b else minOf(a,b)
            return integer(kind,"$x "+(if(add)"+" else "−")+" $y",(if(add)x+y else x-y).toLong(),
                if(add)"先加高位，再加低位；也可将第二个数凑整后扣回差额。" else "先减整十或整百，再调整余下个位；检查借位。")
        }
        return when(kind){
            "add2"->addSub(two(),two(),r.nextBoolean())
            "hundred"->{val target=r.nextInt(1,if(level==1)4 else if(level==2)8 else 11)*100;val a=r.nextInt(target-99,target);integer(kind,"$a + ? = $target",(target-a).toLong(),"用 $target 减 $a，找整百补数。")}
            "add3"->addSub(three(),three(),true)
            "sub3"->addSub(three(),three(),false)
            "mix3"->addSub(three(),three(),r.nextBoolean())
            "sum"->{val xs=List(if(level==1)3 else if(level==2)4 else 5){two()};integer(kind,xs.joinToString(" + "),xs.sum().toLong(),"优先将个位互补或十位接近整百的数配对，再求和。")}
            "mixed"->{val a=three();val b=two();val c=two();val d=if(level==3)two() else 0;integer(kind,"$a + $b − $c"+if(d>0)" − $d" else "",(a+b-c-d).toLong(),"把正数合并，负数合并，再求差。")}
            "mul21","mul31","mul22","mul11","mul15"->{
                val a=if(kind=="mul31")three()else two();val b=when(kind){"mul22"->two();"mul11"->11;"mul15"->15;else->digit()}
                val method=when(kind){"mul11"->"$a × (10+1) = "+a*10+" + $a";"mul15"->"$a × (10+5) = "+a*10+" + "+a*5;else->"将因数拆成十位、个位，分配乘法后相加。"}
                integer(kind,"$a × $b",a.toLong()*b,method)
            }
            "div31"->{val d=digit();val a=r.nextInt((100+d-1)/d,999/d+1);integer(kind,""+a*d+" ÷ $d",a.toLong(),"分段试商；用商乘除数回验。")}
            "div32"->{val d=two();val minQ=maxOf(2,(100+d-1)/d);val maxQ=999/d;val a=r.nextInt(minQ,maxQ+1);integer(kind,""+a*d+" ÷ $d",a.toLong(),"先估商，再用乘法反验。")}
            "mulEst"->{val a=three();val b=if(level==1)two()else three();numeric(kind,"$a × $b",bd(a.toLong()*b),estimate=true,explanation="把因数凑整，注意两次舍入造成的误差；精确乘积为 "+a.toLong()*b+"。")}
            "div53"->{val a=r.nextInt(10000,when(level){1->40000;2->70000;else->100000});val b=three();numeric(kind,"$a ÷ $b",ratio(a.toLong(),b.toLong()),scale=2,estimate=true,explanation="分母截取有效位估商，选项接近时提高精度。")}
            "div34"->{val a=three();val b=r.nextInt(1000,when(level){1->3500;2->7000;else->10000});numeric(kind,"$a ÷ $b × 100%",pct(a.toLong(),b.toLong()),"%",1,explanation="先估算比值，再乘100转为百分数。")}
            "factor"->{val d=listOf(5,25,125).random(r);val a=if(level==1)two() else three();if(r.nextBoolean()){
                integer(kind,"$a × $d",a.toLong()*d,"利用 "+when(d){5->"×10÷2";25->"×100÷4";else->"×1000÷8"}+"。")
            }else integer(kind,""+a*d+" ÷ $d",a.toLong(),"利用 "+when(d){5->"×2÷10";25->"×4÷100";else->"×8÷1000"}+"。")}
            "f2p"->{val ds=if(level==1)listOf(2,3,4,5,8,10) else if(level==2)listOf(3,6,7,8,9,11,12,16,20) else (7..25).toList();val d=ds.random(r);val a=r.nextInt(1,d);numeric(kind,"$a/$d = ?%",pct(a.toLong(),d.toLong()),"%",1,explanation="分子÷分母，再乘100；常用单位分数可以直接联想。")}
            "p2f"->{val ds=if(level==1)listOf(2,3,4,5,6,8,10) else if(level==2)(3..16).toList() else (7..25).toList();val d=ds.random(r);val p=round(pct(1,d.toLong()),1);integer(kind,"约 "+display(p)+"% ≈ 1 / ?",d.toLong(),"常用单位分数：1/$d ≈ "+display(p)+"%。")}
            "fracCmp"->{val b=two();val a=r.nextInt(1,b);val d=if(r.nextInt(6)==0)b*2 else two();val c=if(d==b*2)a*2 else r.nextInt(1,d);comparison(kind,"$a/$b   ?   $c/$d",a.toLong()*d,c.toLong()*b,"分母均为正；比较交叉积 "+a.toLong()*d+" 与 "+c.toLong()*b+"。")}
            "fracCalc"->{val b=r.nextInt(2,if(level==1)9 else if(level==2)16 else 26);val d=r.nextInt(2,if(level==1)9 else if(level==2)16 else 26);var a=r.nextInt(1,b);var c=r.nextInt(1,d);val add=r.nextBoolean();val n=if(add)a*d+c*b else a*d-c*b;numeric(kind,"$a/$b "+(if(add)"+"else"−")+" $c/$d = ?%",pct(n.toLong(),b.toLong()*d),"%",1,explanation="先通分，分母为两分母的公倍数；合并分子，再转换成百分数。")}
            "base"->{val a=if(level==1)three()*10 else three()*100;val g=rate(true);numeric(kind,"现期量 $a\n同比"+(if(g>=0)"增长 " else "下降 ")+abs(g)+"%\n基期量 ≈ ?",ratio(a.toLong()*100,(100+g).toLong()),estimate=true,scale=2,explanation="基期量 = 现期量 ÷ (1 + 带符号增速)。下降时增速为负。")}
            "change"->{val a=three()*10;val g=rate();numeric(kind,"现期量 $a\n增长率 $g%\n增长量 ≈ ?",ratio(a.toLong()*g,(100+g).toLong()),estimate=true,scale=2,explanation="增长量 = 现期量 × r/(1+r)，不能直接用现期量乘r。")}
            "growth"->{val b=three()*10;val a=b+r.nextInt(-b/4,b/2+1);numeric(kind,"基期量 $b\n现期量 $a\n增长率 = ?%",pct((a-b).toLong(),b.toLong()),"%",1,explanation="增长率=（现期−基期）÷基期×100%。")}
            "share"->{val b=three()*10;val a=r.nextInt(b/10,b*8/10);numeric(kind,"部分量 $a\n整体量 $b\n比重 = ?%",pct(a.toLong(),b.toLong()),"%",1,explanation="同一统计期的部分量 ÷ 整体量，再乘100。")}
            "pastShare"->{val b=three()*10;val ra=rate(true);val rb=rate(true);val maxPart=minOf(b/2,b*(100+ra)/(100+rb));val a=r.nextInt(b/10,maxPart+1);numeric(kind,"现期部分 $a，增速 $ra%\n现期整体 $b，增速 $rb%\n基期比重 = ?%",ratio(a.toLong()*100*(100+rb),b.toLong()*(100+ra)),"%",1,explanation="基期比重 = 现期部分/现期整体 × (1+整体增速)/(1+部分增速)。")}
            "average"->{val count=two();val total=three()*10;numeric(kind,"总量 $total\n份数 $count\n平均量 = ?",ratio(total.toLong(),count.toLong()),scale=1,explanation="总量÷份数。确认分子和分母属于同一口径。")}
            "avgGrowth"->{val a=rate(true);val b=rate(true);numeric(kind,"总量增速 $a%\n份数增速 $b%\n平均数增长率 = ?%",ratio((a-b).toLong()*100,(100+b).toLong()),"%",1,explanation="(1+总量增速)/(1+份数增速)−1 = (a−b)/(1+b)。")}
            "twoGrowth"->{val a=rate(true);val b=rate(true);numeric(kind,"第一年增速 $a%\n第二年增速 $b%\n两年累计增长率 = ?%",ratio((100L+a)*(100+b)-10000,100),"%",1,explanation="累计增长率 = (1+r₁)(1+r₂)−1；不能直接相加。")}
            "annual"->{val r0=listOf(2,3,4,5,6,8,10,12,15,20,25).random(r);val years=if(level==3)3 else 2;val b=if(years==2)10000L else 1000000L;var a=b;repeat(years){a=a*(100+r0)/100};numeric(kind,"起始量 $b\n"+years+" 年后为 $a\n年均增长率 = ?%",bd(r0.toLong()),"%",1,explanation="年均增长率 = (末期/初期)^(1/"+years+")−1。")}
            "incrementCmp"->{val a=three();val b=three();val ra=rate();val rb=rate();comparison(kind,"甲：基期 $a，增长 $ra%\n乙：基期 $b，增长 $rb%\n谁的增长量大？",a.toLong()*ra,b.toLong()*rb,"增长量=基期×增长率；分别比较 "+a.toLong()*ra+"/100 与 "+b.toLong()*rb+"/100。")}
            "baseDiff","baseCmp","mixedGrowth","ratioLess","ratioGreater","annualAvg","percentCalc","table"->DataDrill.problem(kind,level,r)
            in SequenceDrills.types.map{it.id}->SequenceDrills.problem(kind,level,r)
            else->error("未知训练题型")
        }
    }
    fun validInput(p:JSONObject,s:String):Boolean=if(p.text("mode")=="compare")s in listOf("L","R","E") else if(p.text("mode")=="choice")s in listOf("A","B","C","D") else Regex("-?\\d{1,12}(\\.\\d{0,8})?").matches(s)
    fun correct(p:JSONObject,entered:String):Boolean {
        if(!validInput(p,entered))return false
        if(p.text("mode") in listOf("compare","choice"))return p.text("answer")==entered
        val value=entered.toBigDecimalOrNull()?:return false;val key=p.text("answer").toBigDecimalOrNull()?:return false
        return if(p.optBoolean("estimate"))value.subtract(key).abs()<=key.abs().multiply(BigDecimal("0.03")) else value.compareTo(key)==0
    }
    fun answerLabel(p:JSONObject):String=if(p.text("mode")=="compare")when(p.text("answer")){"L"->"左/甲更大";"R"->"右/乙更大";else->"相等"}
        else if(p.text("mode")=="choice")p.text("answer")+" · "+p.optJSONObject("options")?.text(p.text("answer")).orEmpty()
        else display(if(p.optBoolean("estimate"))round(p.text("answer").toBigDecimal(),2)else p.text("answer").toBigDecimal())+p.text("unit")
    fun newRun(kinds:List<String>,difficulty:Int,mode:String,limit:Int,keyboard:String,direction:String,now:Long=System.currentTimeMillis(),replay:List<JSONObject> = emptyList(),presentation:String="formula"):JSONObject{
        val clean=kinds.distinct().filter{type(it)!=null}
        require(clean.isNotEmpty()&&clean.map(::domainOf).distinct().size==1&&difficulty in 1..3&&mode in listOf("count","time")&&limit in 1..300)
        return json("id" to "speed_"+UUID.randomUUID(),"kinds" to JSONArray(clean),"difficulty" to difficulty,"mode" to mode,"limit" to limit,
            "keyboard" to keyboard.takeIf{it in listOf("forward","reverse","shuffle")}.orEmpty().ifBlank{"forward"},"direction" to if(direction=="units")"units" else "normal",
            "domain" to domainOf(clean.first()),"presentation" to presentation.takeIf{it in listOf("formula","material","choice")}.orEmpty().ifBlank{"formula"},"seed" to Random.nextLong(),"createdAt" to now,"updatedAt" to now,"status" to "active","elapsedMs" to 0L,"questionStartMs" to 0L,
            "input" to "","feedback" to false,"results" to JSONArray(),"replay" to replay.array())
    }
    fun next(run:JSONObject):JSONObject{
        val i=run.items("results").size
        val saved=run.items("replay").getOrNull(i)
        if(saved!=null)return saved.copyJson()
        val r=Random(run.optLong("seed") xor (i.toLong()*-7046029254386353131L))
        val ks=run.strings("kinds").filter{type(it)!=null}
        require(ks.isNotEmpty())
        val kind=if(ks.size==1)ks[0]else ks[i%ks.size]
        val problem=if(kind=="table")DataDrill.tableProblem(run.optInt("difficulty",2),Random(run.optLong("seed") xor (i/5L)*-7046029254386353131L),i) else problem(kind,run.optInt("difficulty",2),r)
        return DataDrill.present(problem,run.text("presentation").ifBlank{"formula"},r).put("id",run.text("id")+"_"+i)
    }
    fun exhausted(run:JSONObject):Boolean{
        val num=run.items("results").size
        return if(run.text("mode")=="count")num>=run.optInt("limit") else run.optLong("elapsedMs")>=run.optInt("limit")*1000L||num>=300
    }
    fun record(run:JSONObject,entered:String,skip:Boolean,elapsed:Long):JSONObject {
        require(run.text("status")=="active"&&!run.optBoolean("feedback"))
        val p=next(run);require(skip||validInput(p,entered))
        val result=json("problem" to p,"entered" to if(skip)"" else entered,"correct" to (!skip&&correct(p,entered)),"skipped" to skip,
            "timeMs" to (elapsed-run.optLong("questionStartMs")).coerceAtLeast(0))
        val out=run.copyJson();out.getJSONArray("results").put(result)
        return out.put("elapsedMs",elapsed.coerceAtLeast(0)).put("feedback",true).put("input","").put("updatedAt",System.currentTimeMillis())
    }
    fun advance(run:JSONObject,elapsed:Long)=run.copyJson().put("elapsedMs",elapsed).put("questionStartMs",elapsed).put("feedback",false).put("input","").put("updatedAt",System.currentTimeMillis())
    fun finish(run:JSONObject,elapsed:Long,now:Long=System.currentTimeMillis())=run.copyJson().put("status","complete").put("elapsedMs",elapsed.coerceAtLeast(0)).put("completedAt",now).put("updatedAt",now).put("feedback",false)
    fun entered(raw:String,units:Boolean,p:JSONObject)=if(units&&p.text("mode")=="number"&&!p.optBoolean("estimate")&&p.optInt("scale")==0)(if(raw.startsWith("-"))"-"+raw.removePrefix("-").reversed() else raw.reversed()) else raw
    fun unitInputAllowed(p:JSONObject)=p.text("mode")=="number"&&!p.optBoolean("estimate")&&p.optInt("scale")==0
    fun keypad(order:String,seed:Long):List<String> {
        val values=(1..9).map(Int::toString)
        return when(order){"reverse"->values.reversed();"shuffle"->values.shuffled(Random(seed));else->values}
    }
    fun label(run:JSONObject)=if(run.strings("kinds").size==1)type(run.strings("kinds").first())?.title?:"速算" else if(domain(run)=="sequence")"组合数列" else "组合速算"
    fun accurate(row:JSONObject)=row.optBoolean("correct")&&!row.optBoolean("skipped")
    fun percent(run:JSONObject)=run.items("results").let{rows->if(rows.isEmpty())0 else (100.0*rows.count(::accurate)/rows.size).roundToInt()}
    fun correctMedian(run:JSONObject):Double?=run.items("results").filter(::accurate).map{it.optLong("timeMs")}.filter{it>0}.sorted().let{if(it.isEmpty())null else it[it.size/2]/1000.0}
    fun recommended(history:List<JSONObject>,difficulty:Int,domain:String="speed"):List<String>{
        // Exclude rapid same-question replays and separate difficulty levels.
        val rows=history.filter{it.text("status")=="complete"&&SpeedEngine.domain(it)==domain&&it.optInt("difficulty")==difficulty&&it.items("replay").isEmpty()}.take(20).flatMap{it.items("results")}
        val groups=rows.groupBy{it.optJSONObject("problem")?.text("type").orEmpty()}
        val weak=groups.filter{(k,v)->type(k)!=null&&v.size>=5}.entries.sortedBy{(_,v)->v.count(::accurate).toDouble()/v.size}.filter{(_,v)->v.count(::accurate)*100/v.size<85}.map{it.key}
        val baseline=if(domain=="sequence")SequenceDrills.types.map{it.id}else defaultMix
        return (weak.take(3)+baseline.filter{it !in weak}.take(8)).distinct().take(8)
    }
}
