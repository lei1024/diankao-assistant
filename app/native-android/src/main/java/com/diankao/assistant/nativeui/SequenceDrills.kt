package com.diankao.assistant.nativeui

import org.json.JSONObject
import kotlin.random.Random
internal object SequenceDrills{
    val types=listOf(
        SpeedType("seqBase","基础数列","数字推理","等差或等比"),
        SpeedType("seqDiff","多级数列","数字推理","逐级做差"),
        SpeedType("seqPower","幂次数列","数字推理","平方、立方与常数"),
        SpeedType("seqRec","递推数列","数字推理","前项关系"),
        SpeedType("seqProduct","因数分解","数字推理","相邻因数乘积"),
        SpeedType("seqFrac","分数数列","数字推理","分子、分母分别观察"),
        SpeedType("seqSplit","机械划分","数字推理","数位分组"),
        SpeedType("seqInter","多重数列","数字推理","奇偶项独立"),
        SpeedType("seqGrid","图形数列","数字推理","数字阵列横纵关系"),
        SpeedType("seqCycle","周期数列","数字推理","循环增量")
    )
    fun problem(kind:String,level:Int,r:Random):JSONObject{
        val a=r.nextInt(2,if(level==1)8 else 15);val d=r.nextInt(2,if(level==1)5 else 10);val b=r.nextInt(2,12)
        fun seq(values:List<Long>,why:String)=SpeedEngine.integer(kind,values.dropLast(1).joinToString("，")+"， ?",values.last(),"预期规律："+why)
        return when(kind){
            "seqBase"->if(r.nextBoolean())seq(List(6){a.toLong()+it*d},"相邻项公差 $d。")
                else{var v=a.toLong();val factor=if(level==1)2 else r.nextInt(2,4);seq(List(6){val n=v;v*=factor;n},"每项为前一项的 $factor 倍。")}
            "seqDiff"->seq(List(6){a.toLong()+it*d+it.toLong()*(it-1)/2*b},"一阶差依次增加 $b，二阶差恒定。")
            "seqPower"->{val cubic=level==3&&r.nextBoolean();val off=r.nextInt(1,5);seq(List(6){i->val n=(a+i).toLong();(if(cubic)n*n*n else n*n)+off},"连续整数的"+(if(cubic)"立方" else "平方")+"再加 $off。")}
            "seqRec"->{val out=mutableListOf(a.toLong(),b.toLong());repeat(4){out.add(out.last()+out[out.lastIndex-1])};seq(out,"后项等于前两项之和。")}
            "seqProduct"->seq(List(6){i->(a+i).toLong()*(a+i+d)},"每项为相差 $d 的两个连续递增因数之积。")
            "seqFrac"->{val den=b+3;val values=(0..4).map{(a+it).toString()+"/"+(den+it*d)};SpeedEngine.integer(kind,values.joinToString("，")+"， ?/"+(den+5*d)+"\n填下一项的分子",(a+5).toLong(),"分子每次加1，分母每次加 $d；按展示的未约分形式填写。")}
            "seqSplit"->{val startH=r.nextInt(10,40);val startL=r.nextInt(10,35);val dh=r.nextInt(1,6);val dl=r.nextInt(1,6);seq(List(6){(startH+it*dh)*100L+startL+it*dl},"按前两位和后两位分组，分别以公差 $dh 和 $dl 递增。")}
            "seqInter"->{val v=List(7){i->if(i%2==0)a.toLong()+i/2*d else 30L+b+i/2*(d+2)};seq(v,"奇数项公差 $d，偶数项公差 "+(d+2)+"，两组交替。")}
            "seqGrid"->{val rows=List(3){r.nextInt(2,15) to r.nextInt(2,15)};val k=if(level==1)1 else 2;val values=rows.map{(x,y)->x.toLong()*k+y}
                SpeedEngine.integer(kind,"数字阵列：\n"+rows.take(2).mapIndexed{i,p->p.first.toString()+"   "+p.second+"   "+values[i]}.joinToString("\n")+"\n"+rows.last().first+"   "+rows.last().second+"   ?",values.last(),"每行第三数=第一数×$k+第二数。")}
            "seqCycle"->{val cycle=listOf(d,b,d+2);var v=a.toLong();seq(List(8){i->val n=v;v+=cycle[i%cycle.size];n},"相邻差按 "+cycle.joinToString("、")+" 循环。")}
            else->error("unknown sequence type")
        }
    }
}
