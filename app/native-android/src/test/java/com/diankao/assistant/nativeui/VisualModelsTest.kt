package com.diankao.assistant.nativeui
import org.junit.Test
import org.junit.Assert.*

internal class VisualModelsTest{
    @Test fun enumeratesExactlyElevenValidCubeNets(){
        assertEquals(35,CubeNets.enumerateHexominoes().size)
        val nets=CubeNets.all
        assertEquals(11,nets.size)
        assertEquals(11,nets.map{CubeNets.canonical(it.labels.keys)}.distinct().size)
        for(net in nets){
            assertTrue(CubeNets.valid(net))
            assertEquals(3,net.opposites().size)
            assertEquals(6,net.opposites().flatMap{listOf(it.first,it.second)}.distinct().size)
            for(progress in listOf(0.0,.25,.5,.75,1.0)){
                val faces=net.frames(progress)
                assertEquals(6,faces.size)
                assertTrue(faces.all{kotlin.math.abs(it.u.dot(it.u)-1)<1e-9&&kotlin.math.abs(it.v.dot(it.v)-1)<1e-9&&kotlin.math.abs(it.u.dot(it.v))<1e-9})
            }
        }
        assertEquals(setOf("A" to "F","B" to "D","C" to "E"),nets.first().opposites().toSet())
    }
    @Test fun boundedRoundingDoesNotMisclassifyNearestOption(){
        val e=EstimateMath.roundRatio(487.0,163.0,10.0)
        assertTrue(e.precise in e.lower..e.upper)
        assertNull(e.safeNearest(listOf(2.98,3.01)))
        val tight=EstimateMath.roundRatio(487.0,163.0,1.0)
        assertEquals(0,tight.safeNearest(listOf(2.98,3.01)))
        for(n in 100..900 step 19)for(d in 60..400 step 17)for(step in listOf(1.0,5.0,10.0,50.0)){
            val r=EstimateMath.roundRatio(n.toDouble(),d.toDouble(),step)
            assertTrue(r.precise in r.lower..r.upper)
            val opts=listOf(r.precise-.2,r.precise,r.precise+.2)
            val safe=r.safeNearest(opts)
            if(safe!=null)assertEquals(1,safe)
        }
    }
}
