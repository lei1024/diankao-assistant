package com.diankao.assistant.nativeui

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigDecimal
import java.math.RoundingMode
import kotlin.random.Random

/** Generated study data only; no actual locality, enterprise or official statistics are asserted. */
internal object DataDrill {
    private fun bd(x:Long)=BigDecimal.valueOf(x)
    private fun ratio(a:Long,b:Long)=bd(a).divide(bd(b),12,RoundingMode.HALF_UP)
    private fun table(headers:List<String>,rows:List<List<String>>)=json("headers" to JSONArray(headers),"rows" to JSONArray(rows.map{JSONArray(it)}))
    private fun data(p:JSONObject,f:String,query:String,material:JSONObject)=p.put("formula",f).put("query",query).put("material",material)
    fun problem(kind:String,level:Int,r:Random):JSONObject{
        fun n()=r.nextInt(100,if(level==1)450 else if(level==2)800 else 1000)*10L
        fun g()=r.nextInt(5,if(level==1)16 else if(level==2)36 else 61).toLong()
        val a=n();val b=n();val x=g();val y=g()
        return when(kind){
            "baseDiff"->{
                val f="$a ÷ (1+$x%) − $b ÷ (1+$y%)"
                data(SpeedEngine.numeric(kind,"甲现期 $a，增速 $x%\n乙现期 $b，增速 $y%\n甲基期比乙多多少？",ratio(a*100,100+x).subtract(ratio(b*100,100+y)),scale=1,explanation="分别还原基期量后求甲减乙；负数表示甲更少。"),
                    f,"甲、乙基期量之差（甲减乙）为多少？",table(listOf("指标","现期","同比"),listOf(listOf("甲","$a","$x%"),listOf("乙","$b","$y%"))))
            }
            "baseCmp"->data(SpeedEngine.comparison(kind,"甲现期 $a，增长 $x%\n乙现期 $b，增长 $y%\n谁的基期量更大？",a*(100+y),b*(100+x),"比较甲/(1+甲增速)与乙/(1+乙增速)；正分母交叉乘。"),
                "$a/(1+$x%)  ?  $b/(1+$y%)","比较甲乙基期量",table(listOf("指标","现期","同比"),listOf(listOf("甲","$a","$x%"),listOf("乙","$b","$y%"))))
            "mixedGrowth"->data(SpeedEngine.numeric(kind,"甲基期量 $a，增速 $x%\n乙基期量 $b，增速 $y%\n整体增长率 = ?%",ratio(a*x+b*y,a+b),"%",1,explanation="按基期量加权平均：两部分增长量之和÷两部分基期量之和。"),
                "($a × $x% + $b × $y%) ÷ ($a+$b)","甲乙合计增长率是多少？",table(listOf("指标","基期量","增长率"),listOf(listOf("甲","$a","$x%"),listOf("乙","$b","$y%"))))
            "ratioLess"->{val d=maxOf(a,b)+1;val z=minOf(a,b);data(SpeedEngine.numeric(kind,"$z/$d = ?%",ratio(z*100,d),"%",1,explanation="分子小于分母，结果小于100%；先估数量级再算。"),"$z ÷ $d × 100%","部分占整体百分之多少？",table(listOf("指标","数值"),listOf(listOf("部分","$z"),listOf("整体","$d"))))}
            "ratioGreater"->{val z=maxOf(a,b)+1;val d=minOf(a,b);data(SpeedEngine.numeric(kind,"$z/$d = ? 倍",ratio(z,d),"倍",2,explanation="分子大于分母，先估整数倍数再处理小数。"),"$z ÷ $d","甲是乙的多少倍？",table(listOf("指标","数值"),listOf(listOf("甲","$z"),listOf("乙","$d"))))}
            "annualAvg"->{val years=r.nextInt(3,8);data(SpeedEngine.numeric(kind,"$years 年合计 $a\n年平均量 = ?",ratio(a,years.toLong()),scale=1,explanation="年平均量=累计总量÷所覆盖的年数，包含起止年份。"),"$a ÷ $years","该期间的年平均量是多少？",table(listOf("时段","累计数值"),listOf(listOf("连续 $years 年","$a"))))}
            "percentCalc"->{val d=listOf(3,4,5,6,7,8,9,11,12,15,16,20).random(r);val percent=ratio(100,d.toLong()).setScale(1,RoundingMode.HALF_UP)
                val result=bd(a).multiply(percent).divide(bd(100),10,RoundingMode.HALF_UP)
                data(SpeedEngine.numeric(kind,"$a × "+percent.toPlainString()+"% ≈ ?",result,scale=2,estimate=true,explanation="该百分比接近 1/$d，可用除以 $d 快速估算；明确相对误差≤3%。"),
                    "$a × "+percent.toPlainString()+"%","按所给比重估计对应的部分量",table(listOf("指标","数值"),listOf(listOf("整体","$a"),listOf("比重",percent.toPlainString()+"%"))))
            }
            "table"->tableProblem(level,r,0)
            else->error("unknown data type")
        }
    }
    fun tableProblem(level:Int,r:Random,number:Int):JSONObject{
        val base=(1..3).map{r.nextInt(40,if(level==1)100 else if(level==2)180 else 300)*10L}
        val gain=(1..3).map{r.nextInt(1,if(level==1)13 else 40)*5L}
        val curr=base.zip(gain){a,b->a+b}
        val material=table(listOf("项目","上期","本期"),listOf("甲","乙","丙").mapIndexed{i,s->listOf(s,base[i].toString(),curr[i].toString())}+listOf(listOf("合计",base.sum().toString(),curr.sum().toString())))
        val i=number%5
        val p=when(i){
            0->SpeedEngine.numeric("table","甲项目本期增长率是多少？",ratio(gain[0]*100,base[0]),"%",1,explanation="甲增长率=甲增长量/甲上期量×100%。")
            1->SpeedEngine.numeric("table","乙项目本期占合计的比重是多少？",ratio(curr[1]*100,curr.sum()),"%",1,explanation="乙占比=乙本期量/本期合计量×100%。")
            2->SpeedEngine.numeric("table","合计增长量是多少？",bd(gain.sum()),explanation="本期合计减上期合计，也可将三个增长量相加。")
            3->SpeedEngine.numeric("table","丙项目上期占上期合计的比重？",ratio(base[2]*100,base.sum()),"%",1,explanation="分子分母均取同一上期口径。")
            else->SpeedEngine.numeric("table","甲乙两项目合计增长率是多少？",ratio((gain[0]+gain[1])*100,base[0]+base[1]),"%",1,explanation="先合并增长量和上期量再相除，不直接平均各自增长率。")
        }
        return p.put("material",material).put("query",p.text("prompt")).put("tableGroup",true)
    }
    private fun existingMaterial(p:JSONObject):JSONObject{
        val lines=p.text("prompt").split("\n")
        val values=lines.dropLast(1)
        return table(listOf("已知条件","数值或说明"),values.mapIndexed{i,v->
            val m=Regex("^([^\\d−-]+?)(-?\\d.*)$").matchEntire(v)
            if(m==null)listOf("条件 "+(i+1),v) else listOf(m.groupValues[1].trim(),m.groupValues[2].trim())
        }.ifEmpty{listOf(listOf("条件",p.text("prompt")))})
    }
    private fun existingFormula(p:JSONObject):String{
        val q=p.text("prompt");val ns=Regex("-?\\d+").findAll(q).map{it.value}.toList()
        if(ns.size<2)return q
        return when(p.text("type")){
            "base"->ns[0]+" ÷ (1 "+(if(q.contains("下降"))"−" else "+")+" "+ns[1]+"%)"
            "change"->ns[0]+" × "+ns[1]+"% ÷ (1+"+ns[1]+"%)"
            "growth"->"("+ns[1]+" − "+ns[0]+") ÷ "+ns[0]+" × 100%"
            "share"->ns[0]+" ÷ "+ns[1]+" × 100%"
            "pastShare"->if(ns.size>=4)ns[0]+"/"+ns[2]+" × (1+"+ns[3]+"%)/(1+"+ns[1]+"%) × 100%" else q
            "average"->ns[0]+" ÷ "+ns[1]
            "avgGrowth"->"(1+"+ns[0]+"%)/(1+"+ns[1]+"%) − 1"
            "twoGrowth"->"(1+"+ns[0]+"%) × (1+"+ns[1]+"%) − 1"
            "annual"->if(ns.size>=3)"("+ns[2]+"/"+ns[0]+")^(1/"+ns[1]+") − 1" else q
            "incrementCmp"->if(ns.size>=4)ns[0]+" × "+ns[1]+"%  ?  "+ns[2]+" × "+ns[3]+"%" else q
            else->q
        }
    }
    fun present(p:JSONObject,style:String,r:Random):JSONObject{
        val copy=p.copyJson()
        val data=SpeedEngine.type(p.text("type"))?.group=="资料专项"
        if(!data)return copy
        val current=if(style=="formula"&&!copy.optBoolean("tableGroup")){
            copy.remove("material");copy.put("prompt",p.text("formula").ifBlank{existingFormula(p)})
        }else{
            copy.put("material",p.optJSONObject("material")?:existingMaterial(p))
            copy.put("prompt",p.text("query").ifBlank{p.text("prompt").substringAfterLast('\n')})
            copy
        }
        if(style!="choice"||p.text("mode")!="number")return current
        val key=p.text("answer").toBigDecimal()
        val scale=if(p.optBoolean("estimate"))2 else p.optInt("scale")
        val correct=key.setScale(scale,RoundingMode.HALF_UP)
        val step=key.abs().multiply(BigDecimal("0.08")).max(BigDecimal.ONE.movePointLeft(scale).multiply(BigDecimal("3"))).setScale(scale,RoundingMode.HALF_UP)
        val values=listOf(correct,correct-step,correct+step,correct+step.multiply(BigDecimal("2"))).shuffled(r)
        val letters=listOf("A","B","C","D")
        val options=JSONObject();values.forEachIndexed{i,v->options.put(letters[i],v.stripTrailingZeros().toPlainString()+p.text("unit"))}
        return current.put("mode","choice").put("answer",letters[values.indexOf(correct)]).put("numericAnswer",p.text("answer"))
            .put("options",options).put("estimate",false).put("instruction","选出最接近的答案")
    }
}
