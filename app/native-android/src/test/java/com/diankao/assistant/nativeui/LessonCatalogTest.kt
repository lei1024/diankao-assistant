package com.diankao.assistant.nativeui
import org.junit.Test
import org.junit.Assert.*
import org.json.JSONObject
import java.io.File
internal class LessonCatalogTest {
    @Test fun allLessonsHaveValidAssessments(){
        assertTrue(LessonCatalog.all.size>=26)
        assertEquals(LessonCatalog.all.size,LessonCatalog.all.map{it.id}.distinct().size)
        assertEquals(LessonCatalog.modules.keys,LessonCatalog.all.map{it.module}.toSet())
        LessonCatalog.all.forEach{l->assertEquals(l.id,4,l.choices.size);assertTrue(l.id,l.correct in l.choices.indices);assertEquals(3,l.steps.size);assertTrue(l.types.isNotEmpty())}
    }
    @Test fun actualBanksMatchWithoutDisputedOrUnrelated(){
        for(region in listOf("yn","national")){
            var verified=0
            for((module,lessons) in LessonCatalog.all.groupBy{it.module}){
                val f=File("../public/study-data/banks/$region/$module.json")
                if(!f.isFile)continue
                val rows=JSONObject(f.readText()).items("questions")
                lessons.forEach{l->
                    val matched=rows.filter(l::matches)
                    assertTrue("No matches $region "+l.id,matched.isNotEmpty())
                    assertTrue(matched.all{it.text("subType") in l.types && !it.optBoolean("disputed") && answer(it.text("answer")).isNotBlank()})
                    println(region+" "+l.id+" "+matched.size);verified++
                }
            }
            if(File("../public/study-data").isDirectory)assertEquals(LessonCatalog.all.size,verified)
        }
    }
    @Test fun cubeMatchingDoesNotClaimAllGraphics(){
        val flat=json("subType" to "图形推理","stem" to "找规律","answer" to "B")
        val cube=json("subType" to "图形推理","stem" to "折叠成六面体","answer" to "A")
        assertFalse(LessonCatalog.find("cube")!!.matches(flat))
        assertTrue(LessonCatalog.find("cube")!!.matches(cube))
        assertFalse(LessonCatalog.find("planar")!!.matches(cube))
        assertFalse(LessonCatalog.find("cube")!!.matches(cube.put("disputed",true)))
    }
    @Test fun modelsAreNumericallyCorrect(){
        assertEquals(120.0,VisualMath.current(100.0,20.0),.00001)
        assertEquals(80.0,VisualMath.current(100.0,-20.0),.00001)
        assertEquals(25.0,VisualMath.share(30.0,120.0),.00001)
        assertEquals(72.0,VisualMath.weighted(60.0,80.0,2,3),.00001)
        assertEquals(2.0,VisualMath.work(6.0,3.0),.00001)
        assertEquals(2.0,VisualMath.travel(60.0,10.0,20.0,true),.00001)
        assertTrue(VisualMath.travel(60.0,10.0,20.0,false).isInfinite())
    }
    @Test fun affairsPayloadsAndSourceValidation(){
        for(file in listOf("feed.json","editorial.json")){
            val j=JSONObject(File("src/main/assets/current-affairs/$file").readText())
            assertEquals(j,AffairsStore.validate(j));assertTrue(j.items("cards").isNotEmpty())
        }
        assertTrue(AffairsStore.validLink("https://www.gov.cn/test"))
        assertFalse(AffairsStore.validLink("https://www.gov.cn.evil.test/"))
        assertFalse(AffairsStore.validLink("http://www.gov.cn/test"))
        assertFalse(AffairsStore.validLink("https://user@www.gov.cn/test"))
    }
}
