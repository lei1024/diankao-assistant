package com.diankao.assistant.nativeui
import org.junit.Assert.*
import org.junit.Test
import org.json.JSONObject

class CoachEngineTest {
    private val now=1_800_000_000_000L
    private val day=86_400_000L
    private val bank=listOf(json("id" to "sec6","name" to "资料分析","totalQuestions" to 100),
        json("id" to "sec5","name" to "判断推理","totalQuestions" to 100))
    private fun q(id:String,ok:Boolean,disputed:Boolean=false,section:String="资料分析")=json(
        "uid" to id,"sectionName" to section,"correctAnswer" to "A","userAnswer" to if(ok)"A" else "B",
        "isAnswered" to true,"isCorrect" to ok,"isDisputed" to disputed,"timeSec" to 85)
    private fun attempt(id:String,whenMs:Long,rows:List<JSONObject>)=json("status" to "submitted","subject" to "xingce","paperId" to id,
        "submittedAt" to whenMs,"scoreSummary" to json("questionResults" to rows.array()))
    @Test fun noHistoryStartsWithDiagnostic(){
        val p=CoachEngine.plan(emptyList(),emptyList(),bank,"yn",now,20)
        assertEquals("sec6",p.recommended?.id);assertEquals(null,p.recommended?.percent);assertEquals(0,p.todayCount)
    }
    @Test fun distinctRecentEvidenceExcludesUnansweredDisputesAndOtherRegions(){
        val old=attempt("yn-2024-xingce-general",now-day,listOf(q("one",false)))
        val fresh=attempt("yn-2024-xingce-general",now,listOf(q("one",true),q("two",false,true),q("three",false).put("isAnswered",false),q("helped",true).put("isAssisted",true)))
        val other=attempt("gk-2024-xingce-general",now,listOf(q("four",false)))
        val p=CoachEngine.plan(listOf(old,fresh,other),emptyList(),bank,"yn",now,20)
        assertEquals(1,p.modules.first().attempted);assertEquals(100,p.modules.first().percent)
        assertEquals(3,p.todayCount);assertEquals(2,p.streak)
    }
    @Test fun weakModuleAfterBaseline(){
        val rows=(1..8).map{q("a$it",true)}+(1..8).map{q("b$it",it<=3,section="判断推理")}
        val p=CoachEngine.plan(listOf(attempt("yn-2024-xingce-general",now,rows)),emptyList(),bank,"yn",now)
        assertEquals("sec5",p.recommended?.id);assertEquals(38,p.recommended?.percent)
        assertEquals(10,p.nextCount)
    }
    @Test fun spacedReviewsRespectDueDatesAndMasteredState(){
        val future=json("paperId" to "yn-2025-xingce-general","lastWrongAt" to now)
        val due=json("paperId" to "yn-2024-xingce-general","lastWrongAt" to now-2*day)
        val mastered=due.copyJson().put("mastered",true)
        val corrected=due.copyJson().put("lastCorrectAt",now-day).put("correctStreak",1)
        val national=due.copyJson().put("paperId","gk-2024-xingce-general")
        assertEquals(listOf(due),CoachEngine.dueRecords(listOf(future,due,mastered,corrected,national),"yn",now))
        assertEquals(now+2*day,CoachEngine.dueAt(corrected))
    }
}
