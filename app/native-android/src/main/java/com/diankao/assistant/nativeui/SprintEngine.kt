package com.diankao.assistant.nativeui

import org.json.JSONObject
import java.util.UUID

internal data class SprintPhase(val key:String,val label:String,val kind:String,val count:Int,val minutes:Int)
internal data class SprintPhaseStatus(val phase:SprintPhase,val submitted:JSONObject?,val draft:JSONObject?){
    val done:Boolean get()=submitted!=null
}
internal data class SprintProgress(val phases:List<SprintPhaseStatus>,val answered:Int,val correct:Int,val seconds:Int,
    val sureWrong:Int,val guessCorrect:Int,val unsureCorrect:Int,val assisted:Int){
    val next:SprintPhaseStatus? get()=phases.firstOrNull{!it.done}
    val done:Int get()=phases.count{it.done}
    val finished:Boolean get()=phases.isNotEmpty()&&next==null
}
internal object SprintEngine {
    val durations=listOf(15,25,45)
    fun phases(minutes:Int,hasDue:Boolean):List<SprintPhase>{
        require(minutes in durations)
        val a=when(minutes){15->Triple(4,5,6);25->Triple(6,8,10);else->Triple(8,12,18)}
        val middle=when(minutes){15->8;25->14;else->28}
        return listOf(SprintPhase("warmup",if(hasDue)"到期错题热身" else "快速摸底",if(hasDue)"due" else "diagnostic",a.first,a.second),
            SprintPhase("focus","自适应专项","focus",a.third,middle))
    }
    fun create(region:String,minutes:Int,hasDue:Boolean,now:Long=System.currentTimeMillis(),id:String="sprint_"+UUID.randomUUID()):JSONObject {
        require(region=="yn"||region=="national")
        return json("id" to id,"region" to region,"minutes" to minutes,"status" to "active","createdAt" to now,"updatedAt" to now,
            "phases" to phases(minutes,hasDue).map{json("key" to it.key,"label" to it.label,"kind" to it.kind,"count" to it.count,"minutes" to it.minutes)}.array())
    }
    fun readPhases(plan:JSONObject):List<SprintPhase> = plan.items("phases").mapNotNull{p->
        val key=p.text("key");val kind=p.text("kind")
        if(key !in listOf("warmup","focus")||kind !in listOf("due","diagnostic","focus"))null
        else SprintPhase(key,p.text("label"),kind,p.optInt("count").coerceIn(1,30),p.optInt("minutes").coerceIn(1,45))
    }.distinctBy{it.key}
    fun progress(plan:JSONObject,attempts:List<JSONObject>):SprintProgress{
        val id=plan.text("id")
        val own=attempts.filter{it.text("sprintId")==id&&it.text("subject")=="xingce"}
        val statuses=readPhases(plan).map{phase->
            val rows=own.filter{it.text("sprintStep")==phase.key}.sortedByDescending{stamp(it)}
            val passed=rows.firstOrNull{it.text("status")=="submitted"&&(it.optJSONObject("scoreSummary")?.optInt("answeredCount")?:0)>0}
            val draft=if(passed==null)rows.firstOrNull{it.text("status")=="draft"} else null
            SprintPhaseStatus(phase,passed,draft)
        }
        val finished=statuses.mapNotNull{it.submitted}
        fun cal(key:String)=finished.sumOf{it.optJSONObject("scoreSummary")?.optJSONObject("calibration")?.optInt(key)?:0}
        return SprintProgress(statuses,finished.sumOf{it.optJSONObject("scoreSummary")?.optInt("answeredCount")?:0},
            finished.sumOf{it.optJSONObject("scoreSummary")?.optInt("correctCount")?:0},finished.sumOf{it.optInt("elapsedSeconds")},
            cal("sureWrong"),cal("guessCorrect"),cal("unsureCorrect"),cal("assisted"))
    }
    fun finish(plan:JSONObject,attempts:List<JSONObject>,now:Long=System.currentTimeMillis()):JSONObject{
        require(plan.text("status")=="active"){"冲刺已结束"}
        val p=progress(plan,attempts);require(p.finished){"请先完成至少一道有效作答的每个阶段"}
        return plan.copyJson().put("status","complete").put("completedAt",now).put("updatedAt",now)
            .put("answered",p.answered).put("correct",p.correct).put("elapsedSeconds",p.seconds)
            .put("calibration",json("sureWrong" to p.sureWrong,"guessCorrect" to p.guessCorrect,"unsureCorrect" to p.unsureCorrect,"assisted" to p.assisted))
    }
}

/** Offline method cues deliberately contain no solution, reference answer, or question-specific numbers. */
internal object ThinkingHints {
    data class Cue(val first:String,val second:String)
    fun forQuestion(q:JSONObject):Cue{
        val module=q.text("sectionName")
        val kind=q.text("subType")
        val stem=q.text("stem")
        return when(module){
            "资料分析"->when{
                kind.contains("基期")||kind.contains("上年")->Cue("先确认所问的是基期还是现期。定位同一指标的现期数和同比增量或增速。","有增长量时，基期＝现期－增长量；有增长率时，基期＝现期÷（1＋增长率）。下降时注意符号。")
                kind.contains("倍数")||stem.contains("几倍")->Cue("明确问 A 是 B 的几倍，先按顺序写出分子和分母。","倍数＝A÷B；若问比 B 多几倍，再减一。注意别把倍数和增长率混为一谈。")
                kind.contains("增长")||stem.contains("增长率")||stem.contains("增长幅度")->Cue("先圈出时间、指标与问法：问增长率，还是增长量？","增长率＝（现期－基期）÷基期。先统一单位，再判断是否需要近似计算。")
                kind.contains("比重")||stem.contains("占比")||stem.contains("比重")->Cue("先找部分与整体，核对两者年份是否一致。","比重＝部分÷整体。比较变化时先判断部分与整体的增长速度关系。")
                kind.contains("平均")||stem.contains("平均")->Cue("先明确分子总量、分母数量及所问单位。","用总量÷份数，先做数量级估算，排除不可能的选项。")
                else->Cue("先读题干再找材料。标记所需年份、单位和指标，不要从头通读所有数据。","把关系写成算式，先估算数量级或利用选项差距，再决定精确计算。")
            }
            "判断推理"->when{
                kind.contains("图形")->Cue("先比较图形元素、数量与位置，再看相邻变化。","依次检查对称、旋转、叠加和封闭区域。不要仅凭某个局部相似作答。")
                kind.contains("定义")->Cue("拆成主体、对象、条件和结果，圈出必要条件。","逐项核对是否同时满足必要条件，任何一个不满足即可排除。")
                else->Cue("先找题干要求的逻辑关系：加强、削弱、推出或类比。","明确前提与结论之间缺失的联系，不要把相关性当作因果。")
            }
            "言语理解"->Cue("先看问题要求找主旨、词义还是细节。圈出转折、因果或总结句。","把段落压缩成一句话，比较选项是否偷换主体、扩大范围或遗漏重点。")
            "数量关系"->when{
                kind.contains("行程")||stem.contains("相遇")||stem.contains("追及")->Cue("画出运动方向和起点，区分相遇与追及。","路程＝速度×时间；相向用速度和，同向追及用速度差。注意同时或先后出发。")
                kind.contains("工程")||stem.contains("完成工程")->Cue("区分总工作量、各自效率、共同工作时间。","可将总量设为最小公倍数，效率＝工作量÷时间，合作时效率相加。")
                kind.contains("概率")||stem.contains("概率")->Cue("明确随机试验的样本空间、事件是否独立，以及是否需要分类。","等可能事件用有利数÷总数；遇到“至少一个”可先算相反事件。")
                kind.contains("利润")||stem.contains("利润率")->Cue("圈出成本价、售价与利润率对应的分母。","利润＝售价－成本；利润率通常以成本为基准，折扣通常以标价为基准，别混淆。")
                else->Cue("把已知量和未知量分别列出来，优先寻找比例、差值和守恒关系。","先判断代入选项、特值或方程哪个省时，计算完成后核对单位和取值范围。")
            }
            else->Cue("看清题目问正确项还是错误项，圈出时间、主体和绝对化表述。","先排除能明确判断的选项，不凭熟悉程度将未核实的选项判为正确。")
        }
    }
}
