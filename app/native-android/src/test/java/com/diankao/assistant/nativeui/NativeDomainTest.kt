package com.diankao.assistant.nativeui
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class NativeDomainTest {
    private fun q(id:Int,key:String,sec:String="s",mid:String="")=json("id" to id,"answer" to key,"sectionId" to sec,"sourceQid" to id,"sourcePaperId" to "p","uid" to "p__q$id","materialId" to mid,"stem" to "Test $id","options" to json("A" to "a","B" to "b","C" to "c","D" to "d"),"year" to 2026)
    @Test fun weightedScoreAndDispute(){
        val q1=q(1,"A");val q2=q(2,"B","t").put("disputed",true).put("altAnswers",JSONArray(listOf("C")))
        val paper=json("id" to "p","totalScore" to 100,"questions" to listOf(q1,q2).array(),"sections" to listOf(json("id" to "s","start" to 1,"end" to 1,"weight" to 40),json("id" to "t","start" to 2,"end" to 2,"weight" to 60)).array())
        val r=NativeScore.analyze(paper,json("answers" to json("1" to "Ａ","2" to "C"),"uncertain" to json("2" to true)))
        assertEquals(40.0,r.optDouble("weightedScore"),0.01);assertEquals(1,r.optInt("correctCount"));assertEquals(1,r.optInt("wrongCount"))
        assertEquals(100.0,r.getJSONObject("scoreRange").optDouble("maxScore"),0.01)
        assertEquals(40.0,r.getJSONObject("scoreRange").optDouble("minScore"),0.01)
    }
    @Test fun confidenceAndHelpDoNotChangeExamScore(){
        val paper=json("id" to "p","totalScore" to 100,"questions" to listOf(q(1,"A"),q(2,"B"),q(3,"A")).array())
        val a=json("answers" to json("1" to "A","2" to "C","3" to "A"),"confidence" to json("1" to "guess","2" to "sure","3" to "sure"),"hintUsed" to json("3" to true))
        val r=NativeScore.analyze(paper,a)
        assertEquals(2,r.optInt("correctCount"));assertTrue(uncertain(a,"1"));assertTrue(uncertain(a,"3"));assertFalse(uncertain(a,"2"))
        val c=r.getJSONObject("calibration");assertEquals(2,c.optInt("tagged"));assertEquals(1,c.optInt("guessCorrect"));assertEquals(1,c.optInt("sureWrong"));assertEquals(1,c.optInt("assisted"))
    }
    @Test fun materialGroupsAreNotCut(){
        val bank=json("id" to "s","name" to "资料","questions" to listOf(q(1,"A",mid="m"),q(2,"B",mid="m"),q(3,"C",mid="m"),q(4,"D")).array(),
            "materials" to json("m" to json("id" to "m","html" to "Data")))
        val p=PaperFactory.topic(bank,"yn",TopicFilter(2,"sequential"),emptySet())
        assertEquals(3,p.items("questions").size);assertEquals(1,p.items("materials").size);assertEquals(3,p.items("materials")[0].optInt("end"))
    }
    @Test fun nativeTextImportDoesNotInventAnswers(){
        val p=NativeImport.parse("1. 题目\nA. 一\nB. 二\nC. 三\nD. 四\n答案：B\n2. 未知\nA. 一\nB. 二\nC. 三\nD. 四")
        assertEquals(2,p.items("questions").size)
        assertEquals("B",p.items("questions")[0].text("answer"));assertEquals("",p.items("questions")[1].text("answer"))
    }
    @Test fun exactScoreParityWithPreviousEngine(){
        val f=File("build/parity.json")
        if(!f.isFile)return
        val rows=JSONArray(f.readText()).objects()
        assertTrue(rows.size>=50)
        rows.forEach{row->
            val p=JSONObject(File("../public/"+row.text("file")).readText())
            val r=NativeScore.analyze(p,row.getJSONObject("attempt"));val expected=row.getJSONObject("expected")
            for(k in listOf("weightedScore","equalScore","correctCount","wrongCount","answeredCount","unansweredCount"))assertEquals(row.text("file")+" "+k,expected.optDouble(k),r.optDouble(k),0.001)
            for(k in listOf("minScore","maxScore"))assertEquals(row.text("file")+" "+k,expected.getJSONObject("scoreRange").optDouble(k),r.getJSONObject("scoreRange").optDouble(k),0.001)
        }
    }
}
