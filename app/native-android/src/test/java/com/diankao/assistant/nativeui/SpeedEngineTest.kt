package com.diankao.assistant.nativeui

import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import kotlin.random.Random
import java.math.BigDecimal
import java.math.RoundingMode

internal class SpeedEngineTest{
    @Test fun everyGeneratorProducesValidOriginalProblemAcrossDifficulties(){
        assertEquals(40,SpeedEngine.speedTypes.size);assertEquals(10,SequenceDrills.types.size);assertEquals(50,SpeedEngine.types.size)
        for(kind in SpeedEngine.types)for(difficulty in 1..3)for(i in 0..99){
            val p=SpeedEngine.problem(kind.id,difficulty,Random(i+difficulty*1000))
            assertEquals(kind.id,p.text("type"));assertTrue(p.text("prompt").isNotBlank());assertTrue(p.text("explanation").isNotBlank())
            assertTrue(kind.id+" invalid key "+p.text("answer"),SpeedEngine.validInput(p,p.text("answer")))
            assertTrue(kind.id,SpeedEngine.correct(p,p.text("answer")))
            if(p.text("mode")=="number")assertFalse(SpeedEngine.correct(p,"bad"))
            else assertEquals(1,listOf("L","R","E").count{SpeedEngine.correct(p,it)})
            if(kind.id=="pastShare")assertTrue(p.text("answer").toDouble() in 0.0..100.0)
        }
    }
    @Test fun arithmeticAnswersIndependentlyCalculated(){
        val r=Random(23)
        for(kind in listOf("mul21","mul31","mul22","mul11","mul15","mulEst","div31","div32","div53","div34","factor","fracCmp","growth","share","average","avgGrowth","twoGrowth","annual","incrementCmp","fracCalc","pastShare","base","change")){
            repeat(40){
                val p=SpeedEngine.problem(kind,3,r);val q=p.text("prompt")
                val ns=Regex("-?\\d+").findAll(q).map{it.value.toLong()}.toList()
                val value=when(kind){
                    "mul21","mul31","mul22","mul11","mul15","mulEst"->(ns[0]*ns[1]).toDouble()
                    "div31","div32","div53"->ns[0].toDouble()/ns[1]
                    "div34"->100.0*ns[0]/ns[1]
                    "factor"->if(q.contains("×"))(ns[0]*ns[1]).toDouble() else ns[0].toDouble()/ns[1]
                    "growth"->100.0*(ns[1]-ns[0])/ns[0]
                    "share"->100.0*ns[0]/ns[1]
                    "average"->ns[0].toDouble()/ns[1]
                    "avgGrowth"->100.0*(ns[0]-ns[1])/(100+ns[1])
                    "twoGrowth"->((1+ns[0]/100.0)*(1+ns[1]/100.0)-1)*100
                    "annual"->(Math.pow(ns[2].toDouble()/ns[0],1.0/ns[1])-1)*100
                    "pastShare"->100.0*ns[0]/ns[2]*(100+ns[3])/(100+ns[1])
                    "base"->ns[0]*100.0/(100+if(q.contains("下降"))-ns[1] else ns[1])
                    "change"->ns[0].toDouble()*ns[1]/(100+ns[1])
                    "fracCalc"->100*(ns[0].toDouble()/ns[1]+(if(q.contains("−"))-1 else 1)*ns[2].toDouble()/ns[3])
                    "fracCmp","incrementCmp"->{
                        val left=if(kind=="fracCmp")ns[0]*ns[3] else ns[0]*ns[1]
                        val right=if(kind=="fracCmp")ns[2]*ns[1] else ns[2]*ns[3]
                        assertEquals(kind,if(left>right)"L" else if(left<right)"R" else "E",p.text("answer"))
                        null
                    }
                    else->null
                }
                if(value!=null){
                    val actual=p.text("answer").toDouble()
                    val tolerance=if(p.optBoolean("estimate"))1e-5 else if(p.optInt("scale")==0)1e-6 else .0500001
                    assertEquals(kind+" "+q,value,actual,tolerance)
                }
            }
        }
    }
    @Test fun exactAndEstimateGradingBoundaries(){
        val p=json("mode" to "number","answer" to "200.0","scale" to 1,"estimate" to false)
        assertTrue(SpeedEngine.correct(p,"200"));assertFalse(SpeedEngine.correct(p,"200.1"))
        p.put("estimate",true);assertTrue(SpeedEngine.correct(p,"206"));assertTrue(SpeedEngine.correct(p,"194"));assertFalse(SpeedEngine.correct(p,"206.001"))
        assertFalse(SpeedEngine.validInput(p,"-"));assertFalse(SpeedEngine.validInput(p,"2.3.4"))
    }
    @Test fun stableQuestionResumeAndResults(){
        val run=SpeedEngine.newRun(listOf("add2","base"),2,"count",2,"shuffle","normal",now=100)
        assertEquals(SpeedEngine.next(run).toString(),SpeedEngine.next(JSONObject(run.toString())).toString())
        val first=SpeedEngine.next(run)
        val after=SpeedEngine.record(run,first.text("answer"),false,3000)
        assertEquals(1,after.items("results").size);assertTrue(after.optBoolean("feedback"))
        assertEquals(3000L,after.items("results").first().optLong("timeMs"));assertFalse(SpeedEngine.exhausted(after))
        val step=SpeedEngine.advance(after,3300)
        assertEquals("base",SpeedEngine.next(step).text("type"))
        val second=SpeedEngine.record(step,"",true,5000)
        assertTrue(SpeedEngine.exhausted(second));assertEquals(50,SpeedEngine.percent(second))
        assertEquals("complete",SpeedEngine.finish(second,5000).text("status"))
    }
    @Test fun replayAndKeypadAreDeterministic(){
        val p=SpeedEngine.problem("div31",2,Random(5))
        val r=SpeedEngine.newRun(listOf("div31"),2,"count",1,"reverse","units",replay=listOf(p))
        assertEquals(p.toString(),SpeedEngine.next(r).toString())
        assertEquals("123",SpeedEngine.entered("321",true,p))
        assertEquals("-123",SpeedEngine.entered("-321",true,p))
        assertEquals((9 downTo 1).map(Int::toString),SpeedEngine.keypad("reverse",0))
        assertEquals(9,SpeedEngine.keypad("shuffle",2).distinct().size)
        assertEquals(SpeedEngine.keypad("shuffle",3),SpeedEngine.keypad("shuffle",3))
        val timed=SpeedEngine.newRun(listOf("add2"),1,"time",30,"forward","normal").put("elapsedMs",30000)
        assertTrue(SpeedEngine.exhausted(timed))
    }
}
