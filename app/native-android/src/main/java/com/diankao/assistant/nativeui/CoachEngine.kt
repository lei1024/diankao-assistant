package com.diankao.assistant.nativeui

import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

internal data class CoachModule(val id:String,val name:String,val bankSize:Int,val attempted:Int,
    val correct:Int,val medianSeconds:Int?,val due:Int,val weakestType:String?,val priority:Int) {
    val percent:Int? get()=if(attempted==0)null else (100.0*correct/attempted).roundToInt()
    val status:String get()=when {
        attempted<8 -> "待摸底"
        (percent?:0)<60 -> "优先突破"
        (percent?:0)<80 -> "继续巩固"
        else -> "保持手感"
    }
}
internal data class CoachDay(val label:String,val count:Int,val today:Boolean)
internal data class CoachPlan(val modules:List<CoachModule>,val recommended:CoachModule?,val due:Int,
    val todayCount:Int,val dailyGoal:Int,val days:List<CoachDay>,val streak:Int,val reason:String,val topError:String?) {
    val remaining:Int get()=(dailyGoal-todayCount).coerceAtLeast(0)
    val nextCount:Int get()=when{remaining<=10->10;remaining<=20->20;else->30}
}

internal object CoachEngine {
    private const val DAY=86_400_000L
    private val priorityOrder=listOf("资料分析","判断推理","言语理解","数量关系","常识判断","政治理论")
    private val targets=mapOf("资料分析" to 100,"判断推理" to 75,"言语理解" to 60,"数量关系" to 110,"常识判断" to 45,"政治理论" to 50)
    val reasons=listOf("读题失误","知识盲区","方法不会","计算失误","时间不足","蒙对/猜错")
    fun scopeForId(id:String):String?=when{
        id.startsWith("yn-")->"yn"
        id.startsWith("gk-")->"national"
        else->null
    }
    private fun scopeForAttempt(a:JSONObject):String?=scopeForId(a.text("paperId"))
        ?:a.optJSONObject("topicConfig")?.text("sourceScope")?.takeIf{it=="yn"||it=="national"}
    fun dueAt(row:JSONObject):Long {
        val wrong=row.optLong("lastWrongAt").takeIf{it>0}?:row.optLong("firstWrongAt")
        val correct=row.optLong("lastCorrectAt")
        val streak=row.optInt("correctStreak").coerceAtLeast(0)
        return if(correct>wrong&&streak>0)correct+DAY*when(streak){1->3;2->7;3->14;else->30}
            else if(wrong>0)wrong+DAY else 0L
    }
    fun dueRecords(wrong:List<JSONObject>,region:String,now:Long):List<JSONObject> =
        wrong.filter{!it.optBoolean("mastered")&&scopeForId(it.text("paperId"))==region&&
            !it.optJSONObject("questionSnapshot").let{q->q?.optBoolean("disputed")==true}&&dueAt(it)<=now}
            .sortedWith(compareBy<JSONObject>{dueAt(it)}.thenByDescending{it.optInt("wrongCount")})

    fun plan(attempts:List<JSONObject>,wrong:List<JSONObject>,bank:List<JSONObject>,region:String,
        now:Long=System.currentTimeMillis(),goal:Int=20):CoachPlan {
        val all=attempts.filter{it.text("status")=="submitted"&&it.text("subject")=="xingce"}
        val scoped=all.filter{a->scopeForAttempt(a)==region||
            a.optJSONObject("scoreSummary")?.items("questionResults").orEmpty().any{scopeForId(it.text("sourcePaperId"))==region}}
        val rows=linkedMapOf<String,JSONObject>()
        for(a in scoped.sortedByDescending{it.optLong("submittedAt",stamp(it))}){
            val time=a.optLong("submittedAt",stamp(a))
            if(time<=0||time<now-90*DAY)continue
            for(q in a.optJSONObject("scoreSummary")?.items("questionResults").orEmpty()){
                val qScope=scopeForId(q.text("sourcePaperId"))?:scopeForAttempt(a)
                if(qScope!=region||!q.optBoolean("isAnswered")||q.optBoolean("isDisputed")||q.optBoolean("isAssisted")||
                    answer(q.text("correctAnswer")).isBlank()||answer(q.text("userAnswer")).isBlank())continue
                val uid=q.text("uid").ifBlank{a.text("paperId")+"::"+q.text("qid")}
                if(uid.isNotBlank())rows.putIfAbsent(uid,q)
            }
        }
        val due=dueRecords(wrong,region,now)
        fun matches(q:JSONObject,id:String,name:String):Boolean =
            if(q.text("sectionName").isNotBlank())q.text("sectionName")==name else q.text("sectionId")==id
        val modules=bank.filter{it.optInt("totalQuestions")>0}.map{m->
            val id=m.text("id");val name=m.text("name")
            val data=rows.values.filter{matches(it,id,name)}
            val correct=data.count{it.optBoolean("isCorrect")}
            val speed=data.map{it.optInt("timeSec")}.filter{it in 1..600}.sorted()
            val median=speed.takeIf{it.size>=3}?.get(speed.size/2)
            val validTypes=m.items("subTypes").map{it.text("name")}.toSet()
            val weak=data.groupBy{it.text("subType")}.filter{(k,v)->k in validTypes&&v.size>=4}
                .minByOrNull{(_,v)->v.count{it.optBoolean("isCorrect")}.toDouble()/v.size}
                ?.takeIf{(_,v)->v.count{it.optBoolean("isCorrect")}.toDouble()/v.size<.65}?.key
            val dueCount=due.count{matches(it,id,name)}
            val base=priorityOrder.indexOf(name).let{if(it<0)6 else it}
            val pct=if(data.isEmpty())0 else correct*100/data.size
            // Establish a minimum sample before drawing conclusions, then prioritize accuracy and timing.
            val priority=if(data.size<8)200-base*5-data.size else
                (100-pct)+if(median!=null&&median>(targets[name]?:75)&&pct>=70)20 else 0
            CoachModule(id,name,m.optInt("totalQuestions"),data.size,correct,median,dueCount,weak,priority)
        }
        val recommended=modules.maxWithOrNull(compareBy<CoachModule>{it.priority}.thenBy{it.due}.thenBy{-priorityOrder.indexOf(it.name)})
        val reason=when{
            recommended==null->"选择考试范围后生成训练建议。"
            recommended.attempted<8->"${recommended.name}有效样本 ${recommended.attempted} 题，先摸底，不急着判断薄弱项。"
            recommended.weakestType!=null->"${recommended.name}「${recommended.weakestType}」近期失分较多，针对性训练。"
            (recommended.percent?:0)<80->"${recommended.name}近90天 ${recommended.attempted} 道有效题，正确率 ${recommended.percent}%，优先巩固。"
            else->"${recommended.name}正确率已达 ${recommended.percent}%，保持手感，逐步提高速度。"
        }
        val fmt=SimpleDateFormat("yyyy-MM-dd",Locale.ROOT)
        val weekday=SimpleDateFormat("E",Locale.SIMPLIFIED_CHINESE)
        val byDay=mutableMapOf<String,Int>()
        for(a in scoped){
            val t=a.optLong("submittedAt",stamp(a))
            if(t<=0||t>now+60_000)continue
            val questions=a.optJSONObject("scoreSummary")?.items("questionResults").orEmpty()
            val answered=if(questions.isNotEmpty())questions.count{q->q.optBoolean("isAnswered")&&(scopeForId(q.text("sourcePaperId"))?:scopeForAttempt(a))==region}
                else if(scopeForAttempt(a)==region)a.optInt("answeredCount",a.optJSONObject("answers")?.length()?:0) else 0
            val day=fmt.format(Date(t));byDay[day]=(byDay[day]?:0)+answered
        }
        val cal=Calendar.getInstance().apply{timeInMillis=now}
        val today=fmt.format(cal.time)
        val days=(6 downTo 0).map{offset->
            val d=(cal.clone() as Calendar).apply{add(Calendar.DAY_OF_YEAR,-offset)}.time
            CoachDay(if(offset==0)"今" else weekday.format(d).removePrefix("星期").removePrefix("周"),byDay[fmt.format(d)]?:0,offset==0)
        }
        val cursor=(cal.clone() as Calendar)
        if((byDay[today]?:0)==0)cursor.add(Calendar.DAY_OF_YEAR,-1)
        var streak=0
        while(streak<365&&(byDay[fmt.format(cursor.time)]?:0)>0){streak++;cursor.add(Calendar.DAY_OF_YEAR,-1)}
        val topError=wrong.filter{!it.optBoolean("mastered")&&scopeForId(it.text("paperId"))==region}
            .map{it.text("lastWrongReason")}.filter{it in reasons}.groupingBy{it}.eachCount()
            .maxByOrNull{it.value}?.key
        return CoachPlan(modules,recommended,due.size,byDay[today]?:0,goal.coerceIn(10,50),days,streak,reason,topError)
    }
}
