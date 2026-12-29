package com.diankao.assistant.nativeui

import org.json.JSONObject
import kotlin.math.roundToInt

internal enum class SolveStep(val label:String,val selfCheck:String){
    TYPE("识别题型","我知道题目要我找什么。"),
    FACTS("提取条件","我找到了必要的信息与限制。"),
    METHOD("选择方法","我能说出为什么用这种方法。"),
    EXECUTE("推演计算","我能把方法执行到结果。"),
    VERIFY("校验答案","我能用另一角度检验结果。")
}
internal object StepTrace {
    private val valid=setOf("done","help","skip")
    fun cursor(trace:JSONObject)=trace.optInt("cursor",0).coerceIn(0,SolveStep.entries.size)
    fun state(trace:JSONObject,step:SolveStep)=trace.optJSONObject("steps")?.text(step.name).orEmpty()
    fun helped(trace:JSONObject?)=trace?.optBoolean("everHelped")==true||SolveStep.entries.any{trace!=null&&state(trace,it)=="help"}
    fun stuck(trace:JSONObject?):Set<SolveStep> = SolveStep.entries.filter{trace!=null&&(state(trace,it)=="help"||it.name in trace.strings("stuck"))}.toSet()
    fun record(trace:JSONObject,step:SolveStep,value:String):JSONObject{
        require(value in valid)
        val next=trace.copyJson()
        val steps=next.optJSONObject("steps")?:JSONObject().also{next.put("steps",it)}
        // A later self-check cannot erase evidence that assistance was used.
        val stuck=stuck(trace).toMutableSet()
        if(value=="help")stuck.add(step)
        steps.put(step.name,value)
        next.put("stuck",org.json.JSONArray(stuck.map{it.name}))
        next.put("everHelped",helped(trace)||value=="help")
        next.put("cursor",if(value=="help")step.ordinal else (step.ordinal+1).coerceAtMost(SolveStep.entries.size))
        return next
    }
    fun move(trace:JSONObject,step:SolveStep)=trace.copyJson().put("cursor",step.ordinal)
    fun guide(q:JSONObject,step:SolveStep):String{
        val cue=ThinkingHints.forQuestion(q)
        val module=q.text("sectionName")
        // The cues don't read options, analysis or answer. They're scaffolding, not generated solutions.
        return when(step){
            SolveStep.TYPE->cue.first
            SolveStep.FACTS->when(module){
                "资料分析"->"把时间、对象、指标、单位拆成四格。先在材料中定位同一口径的数据，再决定需要几个数。"
                "数量关系"->"区分已知与未知，画出数量关系，注意相同基准、起止条件及单位。"
                "判断推理"->"标记可观察的特征、明确条件和问法。若是空间图，先固定一个面或观察方向。"
                "言语理解"->"圈出主语、指代、关联关系和限制语；先判断文段结构，而非单看选项措辞。"
                else->"锁定主体、时间范围、概念及设问中的否定词，不补充题目没有提供的事实。"
            }
            SolveStep.METHOD->cue.second
            SolveStep.EXECUTE->when(module){
                "资料分析","数量关系"->"先写关系式或线段图，再代入同单位数据；估算前检查选项间距，必要时精算。"
                "判断推理"->"沿同一规则验证整组图形或所有前提；逐项排除不符合必要条件的选项。"
                "言语理解"->"将自己的概括与每个选项逐一对照，检查主语、范围、语义方向是否一致。"
                else->"用已知规则逐项核对，区分确认事实与依靠熟悉感的猜测。"
            }
            SolveStep.VERIFY->when(module){
                "资料分析","数量关系"->"复核量级、单位、符号、分母和题目所问；能反代时用答案回代关系式。"
                "判断推理"->"确认规则兼容全部条件，不只解释部分图；若有多个候选，重新检查方向与限制。"
                else->"重读设问，检查是否偷换主体、夸大范围、遗漏必要条件或把反向判断当正向判断。"
            }
        }
    }
}
internal data class MasteryNode(
    val lesson:VisualLesson,val bankSize:Int,val diagnosticBankSize:Int,val independent:Int,val correct:Int,val unsure:Int,
    val assisted:Int,val relatedAnswered:Int,val recovered:Int,val medianSec:Int?,val lastIndependent:Long,val dueWrongUids:Set<String>,
    val stuck:Map<SolveStep,Int>,val reportedTraces:Int,val selfReasons:Map<String,Int>,val reviewAt:Long
){
    val percent:Int? get()=if(independent>0)(correct*100.0/independent).roundToInt() else null
    val speedTarget:Int get()=MasteryEngine.speedTarget(lesson.module)
    val status:String get()=when{
        bankSize==0->"暂无题源"
        diagnosticBankSize==0->"关联学习"
        diagnosticBankSize<5->"题源不足"
        independent<5->"待摸底"
        (percent?:0)<60->"优先突破"
        (percent?:0)<80->"继续巩固"
        unsure*4>=independent->"信心待巩固"
        medianSec!=null&&medianSec>speedTarget->"正确但偏慢"
        independent>=8&&medianSec!=null->"相对熟练"
        else->"继续验证"
    }
    val bottleneck:SolveStep? get()=stuck.entries.maxByOrNull{it.value}?.key
    fun due(now:Long)=dueWrongUids.isNotEmpty()||(reviewAt>0&&reviewAt<=now)
    val action:String get()=when(status){
        "待摸底"->"先独立做 5 道，建立证据"
        "优先突破"->"图解复习后逐步练习"
        "信心待巩固"->"先写理由，再独立验证"
        "正确但偏慢"->"熟练方法后练限时提速"
        "相对熟练"->"间隔复习，保持手感"
        "暂无题源"->"阅读原创图解"
        "关联学习"->"做关联题，不做精确掌握判断"
        "题源不足"->"题源少于5道，以学习和复习为主"
        else->"独立答题，巩固方法"
    }
}
internal data class MasteryPlan(val nodes:List<MasteryNode>,val recommended:List<MasteryNode>,val now:Long){
    val eligible:Int get()=nodes.count{it.diagnosticBankSize>=5}
    val covered:Int get()=nodes.count{it.independent>=5}
    val fluent:Int get()=nodes.count{it.status=="相对熟练"}
    val due:Int get()=nodes.count{it.due(now)}
}
internal data class MasteryIndex(val related:Map<String,Set<String>>,val diagnostic:Map<String,Set<String>>)
internal object MasteryEngine {
    const val DAY=86_400_000L
    fun speedTarget(module:String)=when(module){"sec6"->100;"sec5"->75;"sec4"->110;"sec3"->60;"sec1"->50;else->45}
    /** Same canonical ID as NativeScore; no guessed matches on preview snippets. */
    fun bankUid(q:JSONObject):String {
        val source=q.text("sourcePaperId");val qid=q.text("sourceQid").ifBlank{q.text("id")}
        return q.text("uid").ifBlank{if(source.isNotBlank()&&qid.isNotBlank())source+"__q"+qid else ""}
    }
    /** Broad associations remain useful for learning but cannot certify a narrow technique. */
    fun diagnosticMatch(l:VisualLesson,q:JSONObject):Boolean {
        if(!l.matches(q))return false
        val type=q.text("subType")
        val stem=q.text("stem").replace(Regex("<[^>]+>"),"")
        fun has(r:String)=Regex(r).containsMatchIn(stem)
        return when(l.id){
            "estimate","count","planar"->false // method applies across several types, not a verified required operation
            "mixed"->has("混合|合计增长|合并增长|总体增长|整体增长")
            "cube"->has("折叠|展开图|纸盒|折成|六面体")
            "views"->has("三视图|俯视|正视|侧视|投影")&&!has("折叠|展开")
            "logic"->type in setOf("必要条件","集合推理","大前提","推理形式")||has("充分条件|必要条件|只有.*才|如果.*那么")
            "definition"->type=="定义判断"||has("根据上述定义|根据以上定义|根据这一定义")
            "analogy"->type in setOf("类比推理","方式目的","主客体","原因结果","语法关系")
            "geometry"->type=="几何结论类-相似图形"||has("相似|等比|边长.*倍")
            "sequence"->type in setOf("数列问题","构造数列")||has("等差|数列")
            "reading"->type=="中心理解题"||has("主旨|意在|主要说明|中心意思|主要内容")
            "sentence"->has("排序|顺序|排列|填入.*衔接|最连贯")
            "philosophy"->has("矛盾|普遍性|特殊性|具体问题具体分析|共性|个性")
            "read-data"->type=="直接找数"
            "prob"->type in setOf("给情况求概率","给概率求概率","概率问题-其他")||has("概率|随机|等可能")
            "ratio-num"->type=="和差倍比问题"||has("倍|比例|比为|相差")
            "motion"->type in setOf("相遇追及","周期相遇问题")||has("相遇|追及|追上|相向")
            "politics"->type in setOf("重要文件","重要会议讲话")||has("规划|会议|文件|报告")
            else->true
        }
    }
    fun index(lessons:List<VisualLesson>,rows:Map<String,List<JSONObject>>):Map<String,Set<String>> =
        lessons.associate{l->l.id to rows[l.module].orEmpty().filter(l::matches).map(::bankUid).filter(String::isNotBlank).toSet()}
    fun buildIndex(lessons:List<VisualLesson>,rows:Map<String,List<JSONObject>>)=MasteryIndex(index(lessons,rows),
        lessons.associate{l->l.id to rows[l.module].orEmpty().filter{diagnosticMatch(l,it)}.map(::bankUid).filter(String::isNotBlank).toSet()})
    private data class Evidence(val result:JSONObject,val attempt:JSONObject,val time:Long){
        val aided:Boolean get()=result.optBoolean("isAssisted")||StepTrace.helped(attempt.optJSONObject("stepTrace")?.optJSONObject(result.text("qid")))
    }
    fun plan(index:Map<String,Set<String>>,attempts:List<JSONObject>,wrong:List<JSONObject>,region:String,now:Long=System.currentTimeMillis(),diagnosticIndex:Map<String,Set<String>> = index):MasteryPlan{
        val usable=index.values.flatten().toSet()
        val latest=linkedMapOf<String,Evidence>()
        val independent=linkedMapOf<String,Evidence>()
        val exposures=mutableMapOf<String,Long>()
        val hinted=mutableSetOf<String>()
        val recovered=mutableSetOf<String>()
        // Ascending time allows immediate repeat exposure to be separated from genuine recall.
        // A correct unaided re-attempt within 24 hours after an answer was revealed is exercise progress,
        // not an additional independent diagnostic observation.
        for(a in attempts.filter{it.text("status")=="submitted"&&it.text("subject")=="xingce"}.sortedBy{it.optLong("submittedAt",stamp(it))}){
            val time=a.optLong("submittedAt",stamp(a))
            if(time<=0||time<now-91*DAY||time>now+60_000)continue
            for(q in a.optJSONObject("scoreSummary")?.items("questionResults").orEmpty()){
                val uid=q.text("uid")
                if(uid !in usable||!q.optBoolean("isAnswered")||q.optBoolean("isDisputed")||answer(q.text("correctAnswer")).isBlank()||answer(q.text("userAnswer")).isBlank())continue
                val evidence=Evidence(q,a,time)
                val recentExposure=exposures[uid]?.let{time-it<DAY}==true
                exposures[uid]=time
                if(evidence.aided)hinted.add(uid)
                else if(q.optBoolean("isCorrect")&&uid in hinted)recovered.add(uid)
                if(time<now-90*DAY)continue
                latest[uid]=evidence
                if(!evidence.aided&&!recentExposure)independent[uid]=evidence
            }
        }
        val due=CoachEngine.dueRecords(wrong,region,now).map{it.text("uid")}.filter{it.isNotBlank()}.toSet()
        val nodes=LessonCatalog.all.map{l->
            val keys=index[l.id].orEmpty()
            val evidenceKeys=diagnosticIndex[l.id].orEmpty().intersect(keys)
            val indep=evidenceKeys.mapNotNull(independent::get)
            val recent=keys.mapNotNull(latest::get)
            val time=indep.maxOfOrNull{it.time}?:0
            val correct=indep.count{it.result.optBoolean("isCorrect")}
            val unsure=indep.count{it.result.optBoolean("isUncertain")||it.result.text("confidence") in listOf("guess","unsure")}
            val timing=indep.map{it.result.optInt("timeSec")}.filter{it in 1..600}.sorted()
            val median=if(timing.size>=3)timing[timing.size/2] else null
            val assisted=recent.count{it.result.optBoolean("isAssisted")||StepTrace.helped(it.attempt.optJSONObject("stepTrace")?.optJSONObject(it.result.text("qid")))}
            val traces=recent.mapNotNull{e->e.attempt.optJSONObject("stepTrace")?.optJSONObject(e.result.text("qid"))}
                .filter{it.optJSONObject("steps")?.length()?.let{n->n>0}==true}
            val stages=traces.flatMap{StepTrace.stuck(it)}.groupingBy{it}.eachCount()
            val reasons=recent.mapNotNull{e->e.attempt.optJSONObject("wrongReasons")?.text(e.result.text("qid"))}
                .filter{it in CoachEngine.reasons}.groupingBy{it}.eachCount()
            val pct=if(indep.isEmpty())0 else correct*100/indep.size
            val interval=when{indep.size<5||pct<60->1; pct<80||unsure*4>=indep.size->3;indep.size<8||median==null||median>speedTarget(l.module)->7;else->14}
            MasteryNode(l,keys.size,evidenceKeys.size,indep.size,correct,unsure,assisted,recent.size,keys.count{it in recovered},median,time,keys.intersect(due),stages,traces.size,reasons,if(time>0)time+interval*DAY else 0)
        }
        val ready=nodes.filter{it.bankSize>0}
        // Keep each recommended lesson distinct. Due questions first, then evidence of a gap,
        // then a diagnostic lesson. Do not claim an untested point is weak.
        val picks=linkedSetOf<MasteryNode>()
        ready.filter{it.due(now)}.sortedWith(compareByDescending<MasteryNode>{it.dueWrongUids.size}.thenBy{it.reviewAt}).firstOrNull()?.let{picks.add(it)}
        ready.filter{it.independent>=5&&it.status!="相对熟练"&&it !in picks}
            .sortedWith(compareBy<MasteryNode>{it.percent?:100}.thenByDescending{it.stuck.values.sum()}).firstOrNull()?.let{picks.add(it)}
        ready.filter{it.diagnosticBankSize>=5&&it.independent<5&&it !in picks}.sortedWith(compareByDescending<MasteryNode>{it.independent}.thenByDescending{it.bankSize}).firstOrNull()?.let{picks.add(it)}
        ready.filter{it !in picks}.sortedBy{it.reviewAt.takeIf{n->n>0}?:Long.MAX_VALUE}.take(3-picks.size).forEach{picks.add(it)}
        return MasteryPlan(nodes,picks.toList(),now)
    }
}
