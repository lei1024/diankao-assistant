package com.diankao.assistant.nativeui
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject

internal class MasteryEngineTest {
    private val now=1770000000000L
    private fun key(i:Int)="yn-test__q"+i
    private fun row(i:Int,correct:Boolean=true,assisted:Boolean=false,sec:Int=50,unsure:Boolean=false,disputed:Boolean=false)=
        json("uid" to key(i),"qid" to i,"correctAnswer" to "A","userAnswer" to (if(correct)"A" else "B"),"isAnswered" to true,"isCorrect" to correct,"isAssisted" to assisted,"isDisputed" to disputed,"timeSec" to sec,"isUncertain" to unsure)
    private fun attempt(t:Long,rows:List<JSONObject>,trace:JSONObject=JSONObject(),reasons:JSONObject=JSONObject(),status:String="submitted")=
        json("id" to "a$t","subject" to "xingce","status" to status,"submittedAt" to t,"scoreSummary" to json("questionResults" to rows.array()),"stepTrace" to trace,"wrongReasons" to reasons)
    private val idx=mapOf("base" to (1..12).map(::key).toSet(),"increase" to (11..12).map(::key).toSet())
    @Test fun usesDistinctLatestIndependentAnswersAndSeparatesAssistance(){
        val old=attempt(now-2*MasteryEngine.DAY,listOf(row(1,false),row(2,true),row(3,true),row(4,true)))
        val trace=StepTrace.record(JSONObject(),SolveStep.METHOD,"help")
        val current=attempt(now,listOf(row(1,true),row(2,false,true),row(5,true,disputed=true),row(6,true),row(7,true),row(8,true)),
            json("6" to trace))
        val draft=attempt(now+1000,listOf(row(9,true)),status="draft")
        val stale=attempt(now-91*MasteryEngine.DAY,listOf(row(10,true)))
        val p=MasteryEngine.plan(idx,listOf(old,current,draft,stale),emptyList(),"yn",now)
        val n=p.nodes.first{it.lesson.id=="base"}
        assertEquals(6,n.independent);assertEquals(6,n.correct);assertEquals(2,n.assisted)
        assertEquals(1,n.stuck[SolveStep.METHOD]);assertEquals(1,n.reportedTraces)
        assertEquals("继续验证",n.status)
        assertEquals(0,p.nodes.first{it.lesson.id=="increase"}.independent)
    }
    @Test fun needsEvidenceAndTimingBeforeFluent(){
        val empty=MasteryEngine.plan(idx,emptyList(),emptyList(),"yn",now).nodes.first{it.lesson.id=="base"}
        assertEquals("待摸底",empty.status);assertNull(empty.percent);assertNull(empty.medianSec)
        fun node(rows:List<JSONObject>)=MasteryEngine.plan(idx,listOf(attempt(now,rows)),emptyList(),"yn",now).nodes.first{it.lesson.id=="base"}
        assertEquals("优先突破",node((1..5).map{row(it,correct=it<=2)}).status)
        assertEquals("正确但偏慢",node((1..8).map{row(it,sec=150)}).status)
        assertEquals("相对熟练",node((1..8).map{row(it,sec=45)}).status)
        assertEquals("信心待巩固",node((1..8).map{row(it,unsure=it<4)}).status)
        assertEquals("继续验证",node((1..8).map{row(it,sec=0)}).status)
    }
    @Test fun immediatePostHintRepeatIsProgressNotDiagnosticEvidence(){
        val aided=attempt(now-60_000,listOf(row(1,true,assisted=true)))
        val repeated=attempt(now,listOf(row(1,true),row(2,true)))
        val node=MasteryEngine.plan(idx,listOf(aided,repeated),emptyList(),"yn",now).nodes.first{it.lesson.id=="base"}
        assertEquals(1,node.independent);assertEquals(1,node.recovered);assertEquals(2,node.relatedAnswered)
        assertEquals("待摸底",node.status)
        val later=attempt(now+2*MasteryEngine.DAY,listOf(row(1,true)))
        val recalled=MasteryEngine.plan(idx,listOf(aided,repeated,later),emptyList(),"yn",now+2*MasteryEngine.DAY).nodes.first{it.lesson.id=="base"}
        assertEquals(2,recalled.independent);assertEquals(1,recalled.recovered)
    }
    @Test fun broadRelatedQuestionsNeverCertifyNarrowTechnique(){
        val rows=(1..8).map{row(it,true)}
        val broad=mapOf("count" to (1..8).map(::key).toSet())
        val node=MasteryEngine.plan(broad,listOf(attempt(now,rows)),emptyList(),"yn",now,diagnosticIndex=emptyMap()).nodes.first{it.lesson.id=="count"}
        assertEquals(0,node.independent);assertEquals(8,node.relatedAnswered);assertEquals("关联学习",node.status)
        val actual=json("subType" to "图形推理","stem" to "选择符合规律的图形","answer" to "A")
        assertTrue(LessonCatalog.find("count")!!.matches(actual))
        assertFalse(MasteryEngine.diagnosticMatch(LessonCatalog.find("count")!!,actual))
    }
    @Test fun dueFirstAndPreferredQuestionGroup(){
        val due=json("uid" to key(2),"paperId" to "yn-test","lastWrongAt" to (now-2*MasteryEngine.DAY))
        val p=MasteryEngine.plan(idx,emptyList(),listOf(due),"yn",now)
        assertEquals("base",p.recommended.first().lesson.id);assertEquals(setOf(key(2)),p.recommended.first().dueWrongUids)
        val bank=json("id" to "sec6","name" to "资料分析","questions" to (1..5).map{json("id" to it,"uid" to key(it),"sectionId" to "sec6","year" to 2025,"answer" to "A","sourcePaperId" to "yn-test")}.array())
        val paper=PaperFactory.topic(bank,"yn",TopicFilter(1,"sequential","all","all",true),setOf(key(2)),setOf(key(2)))
        assertEquals(key(2),paper.items("questions").first().text("uid"))
    }
    @Test fun realBankDiagnosticSubsetNeverExceedsRelated(){
        for(region in listOf("yn","national")){
            val root=java.io.File("../public/study-data/banks/$region")
            if(!root.isDirectory)continue
            val rows=LessonCatalog.modules.keys.associateWith{module->JSONObject(java.io.File(root,"$module.json").readText()).items("questions")}
            val index=MasteryEngine.buildIndex(LessonCatalog.all,rows)
            for(l in LessonCatalog.all){
                assertTrue(l.id,index.related.getValue(l.id).containsAll(index.diagnostic.getValue(l.id)))
                println(region+" "+l.id+" related="+index.related.getValue(l.id).size+" diagnostic="+index.diagnostic.getValue(l.id).size)
            }
            assertTrue(index.diagnostic.getValue("base").size>=5)
            assertTrue(index.diagnostic.getValue("cube").size>=5)
            assertTrue(index.diagnostic.getValue("estimate").isEmpty())
        }
    }
    @Test fun assistanceIsStickyAndNoAnswerLeak(){
        val initial=JSONObject()
        val t=StepTrace.record(initial,SolveStep.METHOD,"help")
        assertTrue(StepTrace.helped(t));assertEquals(2,StepTrace.cursor(t))
        val resumed=StepTrace.record(t,SolveStep.METHOD,"done")
        assertTrue(StepTrace.helped(resumed));assertTrue(SolveStep.METHOD in StepTrace.stuck(resumed));assertEquals(3,StepTrace.cursor(resumed))
        val q=json("sectionName" to "资料分析","subType" to "比重","answer" to "D","analysis" to "SECRET_ANSWER_NUMBER","options" to json("D" to "SECRET_ANSWER_NUMBER"))
        SolveStep.entries.forEach{assertFalse(StepTrace.guide(q,it).contains("SECRET_ANSWER_NUMBER"))}
        val skipped=StepTrace.record(initial,SolveStep.TYPE,"skip")
        assertFalse(StepTrace.helped(skipped))
        assertEquals(1,StepTrace.cursor(skipped))
    }
}
