package com.diankao.assistant.nativeui

import org.junit.Assert.*
import org.junit.Test

class SprintEngineTest{
    private val plan=SprintEngine.create("yn",25,true,100,"s1")
    private fun row(step:String,status:String,n:Int=0,id:String="a")=json("id" to id,"sprintId" to "s1","sprintStep" to step,"subject" to "xingce","status" to status,
        "scoreSummary" to json("answeredCount" to n,"correctCount" to n),"elapsedSeconds" to 60)
    @Test fun timeBudgetLeavesReviewTime(){
        for(m in SprintEngine.durations){assertTrue(SprintEngine.phases(m,true).sumOf{it.minutes}<m)}
        assertEquals("due",SprintEngine.readPhases(plan).first().kind)
        assertEquals("diagnostic",SprintEngine.phases(15,false).first().kind)
    }
    @Test fun draftDoesNotCompleteAndCanResume(){
        val p=SprintEngine.progress(plan,listOf(row("warmup","draft"),row("warmup","submitted",0,"empty")))
        assertEquals(0,p.done);assertEquals("a",p.next?.draft?.text("id"));assertFalse(p.finished)
    }
    @Test fun eachStepCountedOnceAndOnlyLinkedAttempts(){
        val rows=listOf(row("warmup","submitted",4),row("warmup","submitted",4,"dup"),
            row("focus","submitted",10,"b"),row("focus","submitted",10,"else").put("sprintId","other"))
        val p=SprintEngine.progress(plan,rows);assertTrue(p.finished);assertEquals(2,p.done);assertEquals(14,p.answered)
        assertEquals("complete",SprintEngine.finish(plan,rows,200).text("status"))
    }
    @Test fun incompletePlanCannotFinish(){
        try{SprintEngine.finish(plan,listOf(row("warmup","submitted",4)));fail("must reject unfinished sprint")}
        catch(_:IllegalArgumentException){}
        val hint=ThinkingHints.forQuestion(json("sectionName" to "资料分析","stem" to "增长率是多少？","answer" to "秘密测试答案"))
        assertTrue(hint.second.contains("基期"));assertFalse(hint.second.contains("秘密测试答案"))
    }
}
