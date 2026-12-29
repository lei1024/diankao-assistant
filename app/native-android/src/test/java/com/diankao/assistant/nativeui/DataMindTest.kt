package com.diankao.assistant.nativeui
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import kotlin.random.Random

internal class DataMindTest{
    @Test fun dataDisplayModesAndSharedTable(){
        for(kind in SpeedEngine.speedTypes.filter{it.group=="资料专项"})for(i in 0..30){
            val source=SpeedEngine.problem(kind.id,2,Random(i))
            val chart=DataDrill.present(source,"material",Random(i))
            assertNotNull(chart.optJSONObject("material"));assertTrue(chart.text("prompt").isNotBlank())
            val choice=DataDrill.present(source,"choice",Random(i))
            if(source.text("mode")=="number"){
                assertEquals("choice",choice.text("mode"))
                val opts=choice.optJSONObject("options")!!
                assertEquals(4,opts.keys().asSequence().map{opts.text(it)}.distinct().count())
                assertEquals(source.text("answer"),choice.text("numericAnswer"))
                assertEquals(1,listOf("A","B","C","D").count{SpeedEngine.correct(choice,it)})
            }else assertEquals("compare",choice.text("mode"))
        }
        var run=SpeedEngine.newRun(listOf("table"),2,"count",10,"forward","normal",presentation="choice")
        val first=SpeedEngine.next(run).optJSONObject("material")!!.toString()
        for(i in 0..4){
            val q=SpeedEngine.next(run);assertEquals(first,q.optJSONObject("material")!!.toString())
            run=SpeedEngine.advance(SpeedEngine.record(run,q.text("answer"),false,(i+1)*1000L),(i+1)*1000L)
        }
        assertNotEquals(first,SpeedEngine.next(run).optJSONObject("material")!!.toString())
    }
    @Test fun independentSequenceDomain(){
        val run=SpeedEngine.newRun(listOf("seqBase","seqDiff"),1,"count",5,"forward","normal")
        assertEquals("sequence",SpeedEngine.domain(run))
        assertTrue(SequenceDrills.types.any{it.id==SpeedEngine.next(run).text("type")})
        for(t in SequenceDrills.types)assertTrue(SpeedEngine.correct(SpeedEngine.problem(t.id,2,Random(0)),SpeedEngine.problem(t.id,2,Random(0)).text("answer")))
    }
    @Test fun sudokuHasUniqueAnswerAndNoConflictingClues(){
        for(level in 1..3)repeat(5){i->
            val block=if(level==1)2 else 3;val p=MindEngine.sudoku(block,Random(i),level)
            val n=block*block
            assertTrue(p.clues.count{it==0}>0)
            assertEquals(1,MindEngine.solutionCount(p.clues.toIntArray(),block))
            for(k in p.clues.indices)if(p.clues[k]!=0)assertEquals(p.solution[k],p.clues[k])
            for(j in 0 until n){
                assertEquals((1..n).toSet(),p.solution.subList(j*n,(j+1)*n).toSet())
                assertEquals((1..n).toSet(),(0 until n).map{p.solution[it*n+j]}.toSet())
            }
        }
    }
    @Test fun exactTwentyFourAndBullsAndCows(){
        assertEquals(1 to 2,MindEngine.bulls("1234","1325"))
        assertEquals(0 to 3,MindEngine.bulls("1122","2213"))
        assertEquals(4 to 0,MindEngine.bulls("1234","1234"))
        for(i in 0..30){
            val ns=MindEngine.numbers24(Random(i));assertEquals(4,ns.size)
            assertNotNull(MindEngine.find24(ns.map{MindEngine.Term(MindEngine.Rational.of(it.toLong()),it.toString())}))
        }
        assertEquals("24",MindEngine.Rational.of(8).apply(MindEngine.Rational.of(1,3),"÷").toString())
        assertNull(MindEngine.Rational.of(8).apply(MindEngine.Rational.of(0),"÷"))
    }
    @Test fun onlyOneRotationChoiceCannotBeMirror(){
        repeat(100){i->
            val t=MindEngine.rotationTrial(Random(i))
            assertEquals(4,t.options.distinct().size)
            val equivalents=(0..3).map{MindEngine.rotate(t.target,it)}.toSet()
            assertEquals(1,t.options.count{it in equivalents})
            assertTrue(t.options[t.correct] in equivalents)
        }
    }
}
