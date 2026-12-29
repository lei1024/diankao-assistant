package com.diankao.assistant.nativeui

import org.json.JSONArray
import org.json.JSONObject
import java.text.Normalizer
import java.util.UUID
import kotlin.math.*

internal fun json(vararg fields:Pair<String,Any?>)=JSONObject().apply{fields.forEach{(k,v)->put(k,v?:JSONObject.NULL)}}
internal fun JSONObject.items(key:String)=optJSONArray(key).objects()
internal fun JSONArray?.objects():List<JSONObject> = if(this==null) emptyList() else (0 until length()).mapNotNull{optJSONObject(it)}
internal fun JSONObject.text(key:String)=if(isNull(key))"" else optString(key)
internal fun JSONObject.strings(key:String)=optJSONArray(key)?.let{a->(0 until a.length()).map{a.optString(it)}}?:emptyList()
internal fun JSONObject.copyJson()=JSONObject(toString())
internal fun Iterable<JSONObject>.array()=JSONArray(toList())
internal fun answer(value:String):String {
    val a=Normalizer.normalize(value,Normalizer.Form.NFKC).trim().uppercase()
    return if(a in listOf("A","B","C","D"))a else Regex("""^([ABCD])(?:\b|[\s.、）)])""").find(a)?.groupValues?.get(1).orEmpty()
}
internal fun uid(q:JSONObject,paper:JSONObject):String = q.text("uid").ifBlank{
    q.text("sourcePaperId").ifBlank{paper.text("sourcePaperId").ifBlank{paper.text("id")}}+"__q"+q.text("sourceQid").ifBlank{q.text("id")}
}
internal fun uncertain(a:JSONObject,id:String):Boolean {
    val raw=a.opt("uncertain")?:a.opt("flagged")
    val self=a.optJSONObject("confidence")?.text(id).orEmpty()
    return self in listOf("unsure","guess")||a.optJSONObject("hintUsed")?.optBoolean(id)==true||
        when(raw){is JSONObject->raw.optBoolean(id);is JSONArray->(0 until raw.length()).any{raw.optString(it)==id};else->false}
}
internal fun merge(old:JSONObject,changes:JSONObject):JSONObject=old.copyJson().apply{
    changes.keys().forEach{k->
        val v=changes.opt(k)
        if(v is JSONObject && optJSONObject(k)!=null)put(k,merge(getJSONObject(k),v)) else put(k,v?:JSONObject.NULL)
    }
}
internal fun stamp(r:JSONObject)=listOf("updatedAt","lastWrongAt","lastCorrectAt","masteredAt","createdAt","submittedAt","startedAt").maxOf{r.optLong(it,0)}
internal fun materialFor(paper:JSONObject,q:JSONObject):JSONObject? {
    val m=paper.items("materials")
    return m.firstOrNull{q.text("materialId").isNotBlank()&&it.text("id")==q.text("materialId")} ?:
        m.firstOrNull{it.has("start")&&it.has("end")&&q.optInt("id",-1) in it.optInt("start")..it.optInt("end")}
}
internal object NativeScore {
    private fun round1(d:Double)=floor(d*10+0.5)/10
    private data class Section(val id:String,val name:String,val start:Int,val end:Int,val weight:Double,val rec:Int,
        var total:Int=0,var answered:Int=0,var gradable:Int=0,var correct:Int=0,var wrong:Int=0,var time:Int=0,var timed:Int=0)
    fun analyze(paper:JSONObject,a:JSONObject):JSONObject {
        val qs=paper.items("questions");require(qs.isNotEmpty()){"试卷没有题目"}
        val max=paper.optDouble("totalScore",100.0).takeIf{it.isFinite()&&it>0}?:100.0
        val sections=paper.items("sections").map{s->Section(s.text("id"),s.text("name").ifBlank{s.text("title").ifBlank{s.text("id")}},
            s.optInt("start",Int.MIN_VALUE),s.optInt("end",Int.MAX_VALUE),
            s.optDouble("weight",max/qs.size).takeIf{it.isFinite()&&it>0}?:max/qs.size,s.optInt("recommendedMinutes"))}
            .ifEmpty{listOf(Section("sec_all","整卷综合",Int.MIN_VALUE,Int.MAX_VALUE,max/qs.size,paper.optInt("durationMinutes")))}
        val selections=a.optJSONObject("answers")?:JSONObject();val times=a.optJSONObject("questionTimes")?:JSONObject()
        var correct=0;var answered=0;var wrong=0;var gradable=0;var raw=0.0;var rawMax=0.0;var min=0.0;var optimistic=0.0;var disputes=0;var affected=0
        val results=ArrayList<JSONObject>();val answeredUids=linkedSetOf<String>();val correctUids=linkedSetOf<String>();val wrongUids=linkedSetOf<String>()
        for(q in qs){
            val id=q.text("id");val sec=sections.firstOrNull{it.id==q.text("sectionId")}?:sections.firstOrNull{q.optInt("id",-1) in it.start..it.end}?:sections.first()
            val user=answer(selections.text(id));val key=answer(q.text("answer"));val ok=key.isNotEmpty()&&user==key
            val w=key.isNotEmpty()&&user.isNotEmpty()&&!ok;val u=uncertain(a,id);val t=times.optInt(id).coerceAtLeast(0);val weight=sec.weight;val qUid=uid(q,paper)
            sec.total++;rawMax+=weight
            if(t>0){sec.time+=t;sec.timed++}
            if(user.isNotEmpty()){answered++;sec.answered++;answeredUids.add(qUid)}
            if(key.isNotEmpty()){gradable++;sec.gradable++}
            if(ok){correct++;sec.correct++;raw+=weight;correctUids.add(qUid)}
            if(w){wrong++;sec.wrong++;wrongUids.add(qUid)}
            if(q.optBoolean("disputed")&&key.isNotEmpty()){
                disputes++
                if(user.isNotEmpty()&&(user==key||q.strings("altAnswers").map(::answer).contains(user))){optimistic+=weight;affected++}
            }else if(ok){min+=weight;optimistic+=weight}
            results+=json("qid" to q.opt("id"),"uid" to qUid,"sectionId" to sec.id,"sectionName" to sec.name,
                "subType" to q.text("subType"),"confidence" to a.optJSONObject("confidence")?.text(id).orEmpty(),"isAssisted" to (a.optJSONObject("hintUsed")?.optBoolean(id)==true),"userAnswer" to user,"correctAnswer" to key,"isAnswered" to user.isNotEmpty(),"isCorrect" to ok,"isWrong" to w,
                "isUncertain" to u,"isDisputed" to q.optBoolean("disputed"),"timeSec" to t,
                "stemPreview" to q.text("stem").replace(Regex("<[^>]+>"),"").take(60),"sourcePaperId" to q.text("sourcePaperId"),
                "sourceShortTitle" to q.text("sourceShortTitle"),"sourceQid" to q.opt("sourceQid"),"year" to q.opt("year"),"weight" to weight)
        }
        val scale=if(rawMax>0&&abs(rawMax-max)>1.5)max/rawMax else 1.0
        fun cap(v:Double)=round1(v*scale).coerceIn(0.0,max)
        val ss=sections.map{s->json("id" to s.id,"name" to s.name,"total" to s.total,"answered" to s.answered,
            "unanswered" to (s.total-s.answered),"correct" to s.correct,"wrong" to s.wrong,
            "accuracy" to if(s.gradable>0)round1(s.correct*100.0/s.gradable) else 0.0,"weight" to s.weight,
            "score" to round1(s.correct*s.weight),"maxScore" to round1(s.total*s.weight),"totalTimeSec" to s.time,
            "avgTimeSec" to if(s.timed>0)round1(s.time.toDouble()/s.timed) else 0.0,"recommendedMinutes" to s.rec,
            "isOvertime" to (s.rec>0&&s.time>s.rec*60))}
        val timed=sections.sumOf{it.timed};val sum=sections.sumOf{it.time}; val totalTime=if(sum>0)sum else a.optInt("elapsedSeconds")
        val avg=if(timed>0)round1(sum.toDouble()/timed) else if(answered>0)round1(totalTime.toDouble()/answered) else 0.0
        val independent=results.filter{it.optBoolean("isAnswered")&&!it.optBoolean("isDisputed")&&
            !it.optBoolean("isAssisted")&&it.text("correctAnswer").isNotBlank()}
        val tagged=independent.filter{it.text("confidence") in listOf("sure","unsure","guess")}
        val calibration=json("tagged" to tagged.size,"sureWrong" to tagged.count{it.text("confidence")=="sure"&&it.optBoolean("isWrong")},
            "guessCorrect" to tagged.count{it.text("confidence")=="guess"&&it.optBoolean("isCorrect")},
            "unsureCorrect" to tagged.count{it.text("confidence")=="unsure"&&it.optBoolean("isCorrect")},
            "assisted" to results.count{it.optBoolean("isAnswered")&&it.optBoolean("isAssisted")})
        return json("mode" to paper.text("mode").ifBlank{"full"},"calibration" to calibration,"totalQuestions" to qs.size,"answeredCount" to answered,
            "unansweredCount" to (qs.size-answered),"gradableCount" to gradable,"correctCount" to correct,"wrongCount" to wrong,
            "accuracy" to if(gradable>0)round1(correct*100.0/gradable) else 0.0,"weightedScore" to cap(raw),"equalScore" to round1(correct*max/qs.size),
            "scoreRange" to json("minScore" to cap(min),"maxScore" to cap(optimistic),"hasDisputedRange" to (cap(min)!=cap(optimistic)),
                "disputedCount" to disputes,"disputedAffectedCount" to affected),"totalTimeSec" to totalTime,"avgTimePerQuestionSec" to avg,
            "sections" to ss.array(),"questionResults" to results.array(),"slowWrongTop" to results.filter{it.optBoolean("isWrong")&&it.optInt("timeSec")>=avg*1.5&&it.optInt("timeSec")>0}.sortedByDescending{it.optInt("timeSec")}.take(5).array(),
            "answeredUids" to JSONArray(answeredUids.toList()),"correctUids" to JSONArray(correctUids.toList()),"wrongUids" to JSONArray(wrongUids.toList()))
    }
}
internal data class TopicFilter(val count:Int=20,val order:String="shuffle",val years:String="all",val subType:String="all",val unseen:Boolean=true)
internal object PaperFactory {
    private fun group(qs:List<JSONObject>):List<List<JSONObject>>{
        val map=linkedMapOf<String,MutableList<JSONObject>>()
        qs.forEachIndexed{i,q->val k=q.text("materialId").ifBlank{"single_$i"};map.getOrPut(k){mutableListOf()}.add(q)}
        return map.values.map{it.sortedBy{q->q.optInt("sourceQid",q.optInt("id"))}}
    }
    fun topic(bank:JSONObject,region:String,filter:TopicFilter,seen:Set<String>,preferred:Set<String> = emptySet()):JSONObject {
        val all=bank.items("questions")
        val cutoff=when(filter.years){"5"->2022;"3"->2024;else->2008}
        val matched=all.filter{it.optInt("year",2026)>=cutoff&&(filter.subType=="all"||it.text("subType")==filter.subType)}
        require(matched.isNotEmpty()){"当前筛选暂无可用题目"}
        // Preserve every matched material group as one unit; never cut a group to hit a count.
        var groups=group(matched)
        groups=when(filter.order){"newest"->groups.sortedByDescending{it.first().optInt("year")};"sequential"->groups;else->groups.shuffled()}
        if(filter.unseen)groups=groups.sortedBy{g->when(g.count{it.text("uid") in seen}){0->0;g.size->2;else->1}}
        if(preferred.isNotEmpty())groups=groups.sortedByDescending{g->g.count{it.text("uid") in preferred}}
        val chosen=ArrayList<JSONObject>()
        for(g in groups){ if(chosen.size>=filter.count)break;chosen.addAll(g) }
        val materials=bank.optJSONObject("materials")?:JSONObject()
        val name=bank.text("name").ifBlank{"专项"};val sec=bank.text("id").ifBlank{"sec_topic"}
        return make(chosen,materials,region,sec,name,"topic",filter)
    }
    fun wrong(items:List<JSONObject>,count:Int=30):JSONObject {
        require(items.isNotEmpty()){"暂无待巩固错题"}
        val mats=JSONObject()
        val qs=items.mapNotNull{record->record.optJSONObject("questionSnapshot")?.copyJson()?.apply{
            put("sourcePaperId",record.text("paperId"));put("sourcePaperTitle",record.text("paperTitle"));put("sourceQid",record.opt("qid"))
            put("uid",record.text("uid"));put("sectionId",record.text("sectionId"));put("sectionName",record.text("sectionName"))
            val m=optJSONObject("material")
            if(m!=null){val mid=record.text("paperId")+"_"+m.text("id");put("materialId",mid);mats.put(mid,m.copyJson().put("id",mid))}
        }}
        val chosen=ArrayList<JSONObject>();for(g in group(qs).shuffled()){if(chosen.size>=count)break;chosen.addAll(g)}
        return make(chosen,mats,"","sec_wrong","错题巩固","wrongbook",TopicFilter(count))
    }
    private fun make(qs:List<JSONObject>,mats:JSONObject,region:String,sec:String,name:String,mode:String,f:TopicFilter):JSONObject {
        require(qs.isNotEmpty())
        val out=ArrayList<JSONObject>();val materialList=linkedMapOf<String,JSONObject>()
        qs.forEachIndexed{i,q->
            val copy=q.copyJson();val old=q.text("id");val n=i+1
            copy.put("sourceQid",q.text("sourceQid").ifBlank{old});copy.put("id",n)
            val mid=copy.text("materialId")
            if(mid.isNotBlank()){
                val raw=mats.optJSONObject(mid)
                if(raw!=null){val m=materialList.getOrPut(mid){raw.copyJson().put("id",mid).put("start",n)};m.put("end",n)}
            }
            if(copy.text("sectionId").isBlank())copy.put("sectionId",sec)
            out.add(copy)
        }
        val sections=out.groupBy{it.text("sectionId")}.map{(k,v)->json("id" to k,"name" to v.first().text("sectionName").ifBlank{name},"start" to v.first().optInt("id"),"end" to v.last().optInt("id"),"count" to v.size,"weight" to 100.0/out.size,"recommendedMinutes" to max(2,v.size))}
        return json("id" to "${mode}_${UUID.randomUUID()}","title" to "$name（${out.size}题）","shortTitle" to name,
            "province" to when(region){"yn"->"云南";"national"->"国考";else->"错题"},"subject" to "xingce","isVirtual" to true,
            "mode" to mode,"orderMode" to f.order,"topicConfig" to json("sectionId" to sec,"sectionName" to name,"sourceScope" to region,"subType" to f.subType,"yearRange" to f.years,"requestedCount" to f.count),
            "totalScore" to 100,"durationMinutes" to max(3,out.size),"sections" to sections.array(),"materials" to materialList.values.array(),"questions" to out.array(),"sourceNote" to "个人学习用整理题库；参考答案与估分非官方。")
    }
}
