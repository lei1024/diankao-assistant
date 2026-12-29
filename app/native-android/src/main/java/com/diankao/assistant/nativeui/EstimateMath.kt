package com.diankao.assistant.nativeui

import kotlin.math.abs
import kotlin.math.roundToInt
internal data class EstimateResult(val precise:Double,val approximate:Double,val lower:Double,val upper:Double,val roundedN:Double,val roundedD:Double){
    val error:Double get()=abs(approximate-precise)
    fun safeNearest(options:List<Double>):Int?{
        if(options.size<2||!lower.isFinite()||!upper.isFinite())return null
        val sorted=options.withIndex().sortedBy{it.value}
        val at=sorted.indexOfFirst{v->v.value==options.minBy{abs(it-approximate)}}
        if(at<0)return null
        val left=if(at==0)Double.NEGATIVE_INFINITY else (sorted[at-1].value+sorted[at].value)/2
        val right=if(at==sorted.lastIndex)Double.POSITIVE_INFINITY else (sorted[at].value+sorted[at+1].value)/2
        return if(lower>left&&upper<right)sorted[at].index else null
    }
}
internal object EstimateMath{
    fun roundRatio(n:Double,d:Double,step:Double):EstimateResult{
        require(n>=0&&d>0&&step>0)
        val rn=(n/step).roundToInt()*step;val rd=(d/step).roundToInt()*step
        if(step==1.0&&rn==n&&rd==d)return EstimateResult(n/d,n/d,n/d,n/d,n,d)
        val lowN=(rn-step/2).coerceAtLeast(0.0);val highN=rn+step/2
        val lowD=rd-step/2;val highD=rd+step/2
        return EstimateResult(n/d,if(rd>0)rn/rd else Double.POSITIVE_INFINITY,lowN/highD,
            if(lowD>0)highN/lowD else Double.POSITIVE_INFINITY,rn,rd)
    }
}
