package com.diankao.assistant.nativeui

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import kotlin.math.*
import java.util.Locale

private val jade=Color(0xFF3D9179)
private val amber=Color(0xFFE1A04E)
private val blue=Color(0xFF6B8FC8)
private val purple=Color(0xFFAA82C8)
private fun fmt(x:Double):String=if(x.isFinite())String.format(Locale.ROOT,"%.2f",x).trimEnd('0').trimEnd('.') else "无法追及"
private data class V(val x:Double,val y:Double,val z:Double) {
    operator fun plus(v:V)=V(x+v.x,y+v.y,z+v.z)
    operator fun times(s:Double)=V(x*s,y*s,z*s)
}
private data class Face(val label:String,val center:V,val u:V,val v:V,val color:Color){
    fun vertices()=listOf(center+u*(-.5)+v*(-.5),center+u*.5+v*(-.5),center+u*.5+v*.5,center+u*(-.5)+v*.5)
}
private fun rotate(v:V,yaw:Double,pitch:Double):V{
    val a=V(v.x*cos(yaw)+v.z*sin(yaw),v.y,-v.x*sin(yaw)+v.z*cos(yaw))
    return V(a.x,a.y*cos(pitch)-a.z*sin(pitch),a.y*sin(pitch)+a.z*cos(pitch))
}
private fun DrawScope.faces(f:List<Face>,yaw:Double,pitch:Double,scale:Float,center:V,labelColor:Color,labels:Boolean=true){
    fun r(v:V)=rotate(v+center*(-1.0),yaw,pitch)
    fun xy(v:V)=Offset(size.width/2+r(v).x.toFloat()*scale,size.height/2+r(v).y.toFloat()*scale)
    f.sortedBy{r(it.center).z}.forEach{face->
        val points=face.vertices().map(::xy)
        val path=Path().apply{moveTo(points[0].x,points[0].y);points.drop(1).forEach{lineTo(it.x,it.y)};close()}
        drawPath(path,face.color)
        drawPath(path,Color(0xFFDCECE7),style=Stroke(width=2.dp.toPx()))
        val p=xy(face.center)
        if(labels)drawContext.canvas.nativeCanvas.drawText(face.label,p.x,p.y+6.dp.toPx(),android.graphics.Paint(3).apply{
            color=labelColor.toArgb();textSize=18.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER;isFakeBoldText=true
        })
    }
}
@Composable private fun CubePlayground(){
    var fold by rememberSaveable{mutableFloatStateOf(0f)}
    var yaw by rememberSaveable{mutableFloatStateOf(0f)}
    var pitch by rememberSaveable{mutableFloatStateOf(0f)}
    var index by rememberSaveable{mutableIntStateOf(0)}
    val net=CubeNets.all[index.coerceIn(0,CubeNets.all.lastIndex)]
    val pairs=remember(net){net.opposites()}
    val colors=listOf(jade,amber,blue)
    val bg=MaterialTheme.colorScheme.surfaceVariant
    fun pick(new:Int){index=new;fold=0f;yaw=0f;pitch=0f}
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
            Text("可拖动旋转 · 铰链折叠",fontSize=12.sp,color=MaterialTheme.colorScheme.secondary)
            TextButton(onClick={fold=0f;yaw=0f;pitch=0f}){Text("复位")}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=Alignment.CenterVertically){
            OutlinedButton(onClick={pick((index+CubeNets.all.size-1)%CubeNets.all.size)}){Text("上一种")}
            Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                Text("形态 "+(index+1)+" / "+CubeNets.all.size,fontSize=16.sp,fontWeight=FontWeight.Bold)
                Text(if(index==0)"经典十字形" else "有效展开图",fontSize=11.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick={pick((index+1)%CubeNets.all.size)}){Text("下一种")}
        }
        Canvas(Modifier.fillMaxWidth().height(248.dp).background(bg,RoundedCornerShape(18.dp)).pointerInput(Unit){
            detectDragGestures{change,drag->change.consume();yaw+=drag.x*.012f;pitch=(pitch+drag.y*.012f).coerceIn(-1.45f,1.45f)}
        }){
            fun cv(v:Vec3)=V(v.x,v.y,v.z)
            val f=net.frames(fold.toDouble()).map{face->
                val i=pairs.indexOfFirst{face.label==it.first||face.label==it.second}.coerceAtLeast(0)
                Face(face.label,cv(face.center),cv(face.u),cv(face.v),colors[i])
            }
            val all=f.flatMap{it.vertices()}
            // Fit every net variant in the available viewport; preserve orientation and fold geometry.
            val center=V((all.minOf{it.x}+all.maxOf{it.x})/2,(all.minOf{it.y}+all.maxOf{it.y})/2,(all.minOf{it.z}+all.maxOf{it.z})/2)
            val projected=all.map{rotate(it+center*(-1.0),yaw.toDouble(),pitch.toDouble())}
            val extentX=projected.maxOf{abs(it.x)}.coerceAtLeast(.5)
            val extentY=projected.maxOf{abs(it.y)}.coerceAtLeast(.5)
            val scale=min(size.width/(2.35*extentX),size.height/(2.35*extentY)).toFloat()
            faces(f,yaw.toDouble(),pitch.toDouble(),scale,center,Color.White)
        }
        Text("折叠进度 "+(fold*100).toInt()+"%",fontWeight=FontWeight.SemiBold)
        Slider(value=fold,onValueChange={fold=it;if(it>.1f&&abs(yaw)<.01f&&abs(pitch)<.01f){yaw=.45f;pitch=.35f}},valueRange=0f..1f)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            Pill("展开",fold==0f,{fold=0f;yaw=0f;pitch=0f},Modifier.weight(1f))
            Pill("折起",fold==1f,{fold=1f;yaw=.55f;pitch=.45f},Modifier.weight(1f))
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pairs.forEachIndexed{i,p->Box(Modifier.weight(1f).background(colors[i].copy(alpha=.18f),RoundedCornerShape(10.dp)).padding(9.dp),contentAlignment=Alignment.Center){Text(p.first+" ↔ "+p.second,fontWeight=FontWeight.Bold)}}
        }
        Text("11 种不计旋转和镜像的有效六面体展开图。先观察形态，再预测相对面与相邻面，最后折叠验证；课程小测以第1种形态为准。",fontSize=13.sp,lineHeight=20.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
private fun cubeFaces(o:V,color:Color):List<Face>{
    val x=V(1.0,0.0,0.0);val y=V(0.0,1.0,0.0);val z=V(0.0,0.0,1.0)
    return listOf(Face("",o+z*.5,x,y,color),Face("",o+z*(-.5),x,y,color),
        Face("",o+x*.5,z,y,color),Face("",o+x*(-.5),z,y,color),
        Face("",o+y*.5,x,z,color),Face("",o+y*(-.5),x,z,color))
}
@Composable private fun VoxelPlayground(){
    var yaw by rememberSaveable{mutableFloatStateOf(.65f)}
    var pitch by rememberSaveable{mutableFloatStateOf(-.48f)}
    var axis by rememberSaveable{mutableStateOf("自由")}
    val bg=MaterialTheme.colorScheme.surfaceVariant
    val blocks=listOf(V(0.0,0.0,0.0),V(1.0,0.0,0.0),V(0.0,-1.0,0.0),V(0.0,0.0,1.0))
    Column(verticalArrangement=Arrangement.spacedBy(12.dp)){
        Canvas(Modifier.fillMaxWidth().height(220.dp).background(bg,RoundedCornerShape(18.dp)).pointerInput(Unit){
            detectDragGestures{change,drag->change.consume();axis="自由";yaw+=drag.x*.012f;pitch=(pitch+drag.y*.012f).coerceIn(-1.57f,1.57f)}
        }){
            val f=blocks.flatMapIndexed{i,v->cubeFaces(v,listOf(jade,blue,amber,purple)[i])}
            faces(f,yaw.toDouble(),pitch.toDouble(),min(size.width/4f,size.height/3.4f),V(.4,-.4,.4),Color.White,false)
        }
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            listOf("自由","正视","侧视","俯视").forEach{n->Pill(n,axis==n,{
                axis=n;when(n){"自由"->{yaw=.65f;pitch=-.48f};"正视"->{yaw=0f;pitch=0f};"侧视"->{yaw=(PI/2).toFloat();pitch=0f};else->{yaw=0f;pitch=(PI/2).toFloat()}}
            },Modifier.weight(1f))}
        }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            val projections=listOf("正视" to blocks.map{it.x.toInt() to (-it.y).toInt()}.toSet(),
                "侧视" to blocks.map{it.z.toInt() to (-it.y).toInt()}.toSet(),
                "俯视" to blocks.map{it.x.toInt() to it.z.toInt()}.toSet())
            for((name,grid) in projections)Column(Modifier.weight(1f),horizontalAlignment=Alignment.CenterHorizontally){
                Canvas(Modifier.size(76.dp)){
                    val cell=size.width/3
                    for(i in 0..2)for(j in 0..2){val p=Offset(i*cell,(2-j)*cell);drawRect(if((i to j) in grid)jade else bg,p,Size(cell-2,cell-2))}
                }
                Text(name+" "+grid.size+"格",fontSize=12.sp)
            }
        }
        Text("拖动旋转，或一键切换观察方向。右下的方块被不同视线遮挡，重叠的投影只计一次。",fontSize=13.sp,lineHeight=20.sp)
    }
}
@Composable private fun Bars(values:List<Pair<String,Double>>,suffix:String=""){
    val maxV=values.maxOfOrNull{abs(it.second)}?.coerceAtLeast(1.0)?:1.0
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        values.forEachIndexed{i,(n,v)->
            Column(verticalArrangement=Arrangement.spacedBy(4.dp)){
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(n,fontSize=13.sp);Text(fmt(v)+suffix,fontSize=14.sp,fontWeight=FontWeight.Bold)}
                Box(Modifier.fillMaxWidth().height(15.dp).background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(6.dp))){
                    Box(Modifier.fillMaxWidth((abs(v)/maxV).toFloat().coerceIn(.006f,1f)).fillMaxHeight().background(listOf(jade,amber,blue,purple)[i%4],RoundedCornerShape(6.dp)))
                }
            }
        }
    }
}
@Composable private fun Knob(name:String,value:Float,range:ClosedFloatingPointRange<Float>,suffix:String="",on:(Float)->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){Text(name,fontSize=13.sp);Text(value.toInt().toString()+suffix,fontWeight=FontWeight.Bold)}
    Slider(value=value,onValueChange={on(it.roundToInt().toFloat())},valueRange=range,modifier=Modifier.fillMaxWidth())
}
@Composable private fun FormulaReadout(s:String,explain:String){
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(13.dp)).padding(14.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
        Text(s,fontSize=19.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
        Text(explain,fontSize=13.sp,lineHeight=20.sp)
    }
}
@Composable private fun EstimatePlayground(){
    var numerator by rememberSaveable{mutableFloatStateOf(487f)}
    var denominator by rememberSaveable{mutableFloatStateOf(163f)}
    var precision by rememberSaveable{mutableIntStateOf(10)}
    var spacing by rememberSaveable{mutableFloatStateOf(.4f)}
    var reveal by rememberSaveable{mutableStateOf(false)}
    val result=EstimateMath.roundRatio(numerator.toDouble(),denominator.toDouble(),precision.toDouble())
    val center=(result.precise*10).roundToInt()/10.0
    val options=listOf(center-spacing,center,center+spacing)
    val safe=result.safeNearest(options)
    val bg=MaterialTheme.colorScheme.surfaceVariant
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        Knob("分子",numerator,100f..900f){numerator=it;reveal=false}
        Knob("分母",denominator,60f..400f){denominator=it;reveal=false}
        Row(horizontalArrangement=Arrangement.spacedBy(5.dp)){
            listOf(1 to "整数",5 to "近5",10 to "整十",50 to "近50").forEach{(v,label)->
                Pill(label,precision==v,{precision=v;reveal=false},Modifier.weight(1f))
            }
        }
        Text("示例选项间距 "+fmt(spacing.toDouble()),fontSize=13.sp,fontWeight=FontWeight.SemiBold)
        Slider(spacing,{spacing=(it*100).roundToInt()/100f;reveal=false},valueRange=.03f..1f)
        Text("近似算式 "+fmt(result.roundedN)+" ÷ "+fmt(result.roundedD)+" ≈ "+fmt(result.approximate),fontSize=18.sp,fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
        val textColor=MaterialTheme.colorScheme.onSurface.toArgb()
        Canvas(Modifier.fillMaxWidth().height(125.dp).background(bg,RoundedCornerShape(14.dp))){
            val low=min(result.lower,options.first())-.08
            val high=max(result.upper,options.last())+.08
            fun x(v:Double)=16.dp.toPx()+((v-low)/(high-low)).toFloat()*(size.width-32.dp.toPx())
            val y=size.height*.51f
            drawLine(Color(0xFF9BAAA4),Offset(16.dp.toPx(),y),Offset(size.width-16.dp.toPx(),y),strokeWidth=2.dp.toPx())
            drawLine(jade.copy(alpha=.38f),Offset(x(result.lower),y),Offset(x(result.upper),y),strokeWidth=22.dp.toPx(),cap=StrokeCap.Round)
            val paint=android.graphics.Paint(3).apply{color=textColor;textSize=11.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER}
            options.forEachIndexed{i,v->drawCircle(if(i==safe)jade else amber,5.dp.toPx(),Offset(x(v),y));drawContext.canvas.nativeCanvas.drawText(fmt(v),x(v),y+22.dp.toPx(),paint)}
            drawLine(blue,Offset(x(result.approximate),y-22.dp.toPx()),Offset(x(result.approximate),y+8.dp.toPx()),3.dp.toPx())
            if(reveal)drawCircle(purple,6.dp.toPx(),Offset(x(result.precise),y-13.dp.toPx()))
        }
        Text("青色区间：舍入可能范围 "+fmt(result.lower)+" ～ "+fmt(result.upper)+"；蓝线：估算值。候选项围绕真实比值设置，仅为教学演示。",fontSize=12.sp,lineHeight=19.sp)
        FormulaReadout(if(safe!=null)"误差界支持唯一最近选项 "+fmt(options[safe]) else "区间跨选项边界，需要精算","安全条件：整个可能区间都落在同一选项的相邻中点之间。")
        InkButton(if(reveal)"隐藏精确值" else "显示精确值验证",Modifier.fillMaxWidth()){reveal=!reveal}
        if(reveal)Text("精算值（四位小数） "+String.format(Locale.ROOT,"%.4f",result.precise)+" · 本次实际绝对误差 "+String.format(Locale.ROOT,"%.4f",result.error),fontSize=14.sp,fontWeight=FontWeight.Medium)
    }
}
@Composable private fun NumbersVisual(kind:String){
    var a by rememberSaveable(kind){mutableFloatStateOf(when(kind){"growth"->20f;"share"->30f;"weighted"->2f;"mix"->100f;"ratio"->37f;"work"->6f;"travel"->10f;"profit"->50f;"parts"->3f;"scale"->2f;"sequence"->3f;else->20f})}
    var b by rememberSaveable(kind){mutableFloatStateOf(when(kind){"growth"->100f;"share"->120f;"weighted"->3f;"mix"->300f;"ratio"->89f;"work"->3f;"travel"->20f;"profit"->80f;"parts"->5f;"sequence"->10f;else->15f})}
    var mode by rememberSaveable{mutableStateOf(true)}
    var demoFraction by rememberSaveable(kind){mutableFloatStateOf(.5f)}
    when(kind){
        "growth"->{
            val base=b.toDouble();val now=VisualMath.current(base,a.toDouble())
            Bars(listOf("基期（100%）" to base,"现期" to now,"变化量（绝对值）" to abs(now-base)))
            Knob("基期量",b,20f..300f){b=it};Knob("增长率",a,-50f..80f,"%"){a=it}
            FormulaReadout(fmt(base)+" × (1 + "+fmt(a.toDouble())+"%) = "+fmt(now),"反推公式："+fmt(now)+" ÷ (1 + "+fmt(a.toDouble())+"%) = "+fmt(base)+"；增量："+fmt(now-base))
        }
        "share"->{
            val part=a.coerceAtMost(b);val pct=VisualMath.share(part.toDouble(),b.toDouble())
            Canvas(Modifier.fillMaxWidth().height(148.dp)){
                val cols=10;val rows=10;val cell=min(size.width/cols,size.height/rows);val x=(size.width-cols*cell)/2
                for(i in 0..99){drawRoundRect(if(i<pct.roundToInt())jade else Color(0xFFB6C6C1).copy(alpha=.55f),Offset(x+(i%cols)*cell,(i/cols)*cell),Size(cell-3,cell-3),CornerRadius(3f))}
            }
            Knob("部分量",a,1f..100f){a=it};Knob("整体量",b,100f..240f){b=it}
            FormulaReadout(fmt(part.toDouble())+" ÷ "+fmt(b.toDouble())+" = "+fmt(pct)+"%","100格按比例着色（四舍五入至整格）；比重是部分/整体，而非增长率。")
        }
        "weighted"->{
            val avg=VisualMath.weighted(60.0,80.0,a.toInt(),b.toInt())
            Bars(listOf("甲组总量" to a*60.0,"乙组总量" to b*80.0,"合并均值" to avg))
            Knob("甲组人数（均值60）",a,1f..10f){a=it};Knob("乙组人数（均值80）",b,1f..10f){b=it}
            FormulaReadout("加权平均 = "+fmt(avg),"先按人数还原总量，再除以总人数；哪组权重大，结果就更靠近该组。")
        }
        "mix"->{
            val avg=VisualMath.weighted(10.0,30.0,a.toInt(),b.toInt())
            Bars(listOf("甲基期" to a.toDouble(),"乙基期" to b.toDouble()))
            Knob("甲基期（增长10%）",a,20f..400f){a=it};Knob("乙基期（增长30%）",b,20f..400f){b=it}
            FormulaReadout("整体增速 "+fmt(avg)+"%","基期加权，必在10%与30%之间。")
        }
        "ratio"->{
            Bars(listOf("A/B × 100" to 100*a.toDouble()/b,"43/100 × 100" to 43.0))
            Knob("A",a,1f..100f){a=it};Knob("B",b,40f..150f){b=it}
            FormulaReadout(fmt(a*100.0)+(if(a*100>43*b)" > " else if(a*100<43*b)" < " else " = ")+fmt(43*b.toDouble()),"分母为正，交叉相乘比较 A/B 和 43/100。")
        }
        "parts"->{
            val n=a.toInt()+b.toInt()
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
                repeat(n){i->Box(Modifier.weight(1f).height(32.dp).background(if(i<a.toInt())jade else amber,RoundedCornerShape(3.dp)))}
            }
            Text("甲（绿） "+a.toInt()+"份  /  乙（橙） "+b.toInt()+"份")
            Knob("甲份数",a,1f..10f){a=it};Knob("乙份数",b,1f..10f){b=it}
            FormulaReadout("甲占 "+fmt(a*100.0/n)+"%","整体有 "+n+" 份，先求一份再还原数量。")
        }
        "work"->{
            val time=VisualMath.work(a.toDouble(),b.toDouble())
            val t=time*demoFraction
            val pa=(t/a).coerceIn(0.0,1.0)
            val pb=(t/b).coerceIn(0.0,1.0)
            Text("实时协作 · 已完成 "+fmt((pa+pb)*100)+"%",fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary)
            Canvas(Modifier.fillMaxWidth().height(72.dp)){
                val y=size.height*.35f;val h=24.dp.toPx()
                drawRoundRect(Color(0xFFB6C6C1).copy(alpha=.5f),Offset(0f,y),Size(size.width,h),CornerRadius(6.dp.toPx()))
                if(pa>0)drawRect(jade,Offset(0f,y),Size(size.width*pa.toFloat(),h))
                if(pb>0)drawRect(amber,Offset(size.width*pa.toFloat(),y),Size(size.width*pb.toFloat(),h))
            }
            Text("甲 "+fmt(pa*100)+"%（绿） · 乙 "+fmt(pb*100)+"%（橙） · 剩余 "+fmt((1-pa-pb).coerceAtLeast(0.0)*100)+"%",fontSize=12.sp)
            Text("合作进行到 "+fmt(t)+" 小时",fontSize=13.sp,fontWeight=FontWeight.SemiBold)
            Slider(demoFraction,{demoFraction=it},valueRange=0f..1f)
            Knob("甲独做时间",a,1f..12f,"h"){a=it};Knob("乙独做时间",b,1f..12f,"h"){b=it}
            FormulaReadout("1 ÷ (1/"+a.toInt()+" + 1/"+b.toInt()+") = "+fmt(time)+"h","工作量设为1；绿橙两段的每小时增长速度不同，但相加正好是合作效率。")
        }
        "travel"->{
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Pill("相向",mode,{mode=true},Modifier.weight(1f));Pill("同向追及",!mode,{mode=false},Modifier.weight(1f))}
            val time=VisualMath.travel(60.0,a.toDouble(),b.toDouble(),mode)
            val horizon=if(time.isFinite())time else 2.0
            val t=horizon*demoFraction
            val left=a*t
            val right=60+(if(mode)-1 else 1)*b*t
            val maxPos=if(mode)60.0 else max(60+b*horizon,a*horizon)
            val gap=abs(right-left)
            val textColor=MaterialTheme.colorScheme.onSurface.toArgb()
            Canvas(Modifier.fillMaxWidth().height(134.dp).background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(13.dp))){
                val margin=22.dp.toPx();val width=size.width-2*margin
                fun x(v:Double)=margin+(v/maxPos).toFloat()*width
                val y=size.height*.49f
                drawLine(Color(0xFF9CAFA9),Offset(margin,y),Offset(size.width-margin,y),4.dp.toPx())
                drawLine(jade.copy(alpha=.5f),Offset(x(0.0),y-8.dp.toPx()),Offset(x(left),y-8.dp.toPx()),4.dp.toPx())
                drawLine(amber.copy(alpha=.5f),Offset(x(60.0),y+8.dp.toPx()),Offset(x(right),y+8.dp.toPx()),4.dp.toPx())
                drawCircle(jade,9.dp.toPx(),Offset(x(left),y-8.dp.toPx()))
                drawCircle(amber,9.dp.toPx(),Offset(x(right),y+8.dp.toPx()))
                val paint=android.graphics.Paint(3).apply{color=textColor;textSize=12.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER}
                drawContext.canvas.nativeCanvas.drawText("甲 "+fmt(left),x(left),y-23.dp.toPx(),paint)
                drawContext.canvas.nativeCanvas.drawText("乙 "+fmt(right),x(right),y+34.dp.toPx(),paint)
            }
            Text("已过 "+fmt(t)+"h · 相距 "+fmt(gap)+"km（起始距离60km）",fontSize=14.sp,fontWeight=FontWeight.Medium)
            Slider(demoFraction,{demoFraction=it},valueRange=0f..1f)
            Knob("甲速度",a,5f..40f,"km/h"){a=it};Knob("乙速度",b,5f..40f,"km/h"){b=it}
            FormulaReadout(if(time.isFinite())"时间 = "+fmt(time)+"h" else "不能追及","每小时距离"+(if(mode)"缩短两人速度之和" else "变化为后车速度减前车速度")+(if(!time.isFinite())"；此处演示前两小时。" else "。"))
        }
        "profit"->{
            val listPrice=100+a.toDouble();val price=listPrice*b/100
            Bars(listOf("成本" to 100.0,"标价" to listPrice,"成交价" to price))
            Knob("加价",a,0f..100f,"%"){a=it};Knob("折后百分比",b,50f..100f,"%"){b=it}
            FormulaReadout("利润率 "+fmt(price-100)+"%","成本100；售价＝标价×折后百分比。负数表示亏损。")
        }
        "scale"->{
            Canvas(Modifier.fillMaxWidth().height(140.dp)){val unit=min(size.width/9,size.height/5);drawRect(jade,Offset(unit, size.height-unit*2),Size(unit,unit));drawRect(amber,Offset(unit*3,size.height-unit*(a+1)),Size(unit*a,unit*a))}
            Knob("相似倍数",a,1f..4f,"×"){a=it}
            FormulaReadout("长度 ×"+a.toInt()+" · 面积 ×"+(a*a).toInt()+" · 体积 ×"+(a*a*a).toInt(),"二维是边长相乘两次，三维相乘三次。")
        }
        "sequence"->{
            Bars((1..min(5,b.toInt())).map{"第 "+it+" 项" to (it*a.toDouble())})
            Knob("公差（首项同公差）",a,1f..10f){a=it};Knob("项数",b,2f..20f){b=it}
            FormulaReadout("总和 "+fmt(b*(a+b*a)/2.0),"首项 "+a.toInt()+"，末项 "+(b*a).toInt()+"；头尾配对，项数×平均值。")
        }
    }
}
@Composable private fun RotationVisual(){
    var angle by rememberSaveable{mutableFloatStateOf(0f)}
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)){
        Canvas(Modifier.fillMaxWidth().height(180.dp).background(MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(16.dp))){
            val c=Offset(size.width/2,size.height/2);val len=min(size.width,size.height)*.31f
            drawCircle(jade.copy(alpha=.11f),len*1.4f,c)
            rotate(angle,c){
                drawLine(jade,Offset(c.x,c.y+len*.6f),Offset(c.x,c.y-len*.65f),strokeWidth=9.dp.toPx(),cap=StrokeCap.Round)
                val p=Path().apply{moveTo(c.x,c.y-len);lineTo(c.x-len*.38f,c.y-len*.45f);lineTo(c.x+len*.38f,c.y-len*.45f);close()}
                drawPath(p,jade)
                drawCircle(amber,7.dp.toPx(),Offset(c.x+len*.35f,c.y+len*.35f))
            }
        }
        Text("顺时针 "+angle.toInt()+"°（橙点用于追踪相对位置）")
        Slider(angle,{angle=it.roundToInt().toFloat()},valueRange=0f..360f)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){Pill("旋转90°",false,{angle=(angle+90)%360},Modifier.weight(1f));Pill("复位",false,{angle=0f},Modifier.weight(1f))}
    }
}
@Composable private fun ProbabilityVisual(){
    var excluded by rememberSaveable{mutableStateOf(false)}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        for(row in listOf(listOf("正 正","正 反"),listOf("反 正","反 反")))Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
            row.forEach{t->Box(Modifier.weight(1f).height(64.dp).background(if(excluded&&t=="反 反")MaterialTheme.colorScheme.surfaceVariant else jade.copy(alpha=.25f),RoundedCornerShape(13.dp)),contentAlignment=Alignment.Center){Text(t,fontWeight=FontWeight.Bold,fontSize=18.sp)}}
        }
        InkButton(if(excluded)"显示全部样本" else "剔除两个都是反面的情形",Modifier.fillMaxWidth()){excluded=!excluded}
        FormulaReadout(if(excluded)"3 / 4 = 75%" else "4 种等可能情形","补集法：至少一次正面 = 1 − 没有正面。")
    }
}
@Composable private fun SetVisual(){
    var overlap by rememberSaveable{mutableStateOf(true)}
    Canvas(Modifier.fillMaxWidth().height(170.dp)){
        val r=min(size.width,size.height)*.36f;val dx=r*.53f
        drawCircle(jade.copy(alpha=.55f),r,Offset(center.x-dx,center.y))
        drawCircle(amber.copy(alpha=.58f),r,Offset(center.x+dx,center.y))
        val p=android.graphics.Paint(3).apply{color=Color(0xFF193E35).toArgb();textSize=20.dp.toPx();textAlign=android.graphics.Paint.Align.CENTER;isFakeBoldText=true}
        drawContext.canvas.nativeCanvas.drawText("15",center.x-dx-r*.25f,center.y+8,p)
        drawContext.canvas.nativeCanvas.drawText(if(overlap)"5" else "5+5",center.x,center.y+8,p)
        drawContext.canvas.nativeCanvas.drawText("10",center.x+dx+r*.25f,center.y+8,p)
    }
    InkButton(if(overlap)"展示重复计数" else "消除重复计数",Modifier.fillMaxWidth()){overlap=!overlap}
    FormulaReadout(if(overlap)"20 + 15 − 5 = 30" else "20 + 15 = 35（重计5）","左独有15，右独有10，共有5。")
}
@Composable internal fun LessonVisual(lesson:VisualLesson){
    CardGroup{
        Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            SectionLabel("理解实验室")
            Text(lesson.anchor,fontSize=19.sp,fontWeight=FontWeight.Bold)
            when(lesson.visual){
                "estimate"->EstimatePlayground()
                "cube"->CubePlayground()
                "voxel"->VoxelPlayground()
                "rotation"->RotationVisual()
                "prob"->ProbabilityVisual()
                "sets"->SetVisual()
                "count"->{
                    var joined by rememberSaveable{mutableStateOf(false)}
                    Canvas(Modifier.fillMaxWidth().height(155.dp)){
                        val r=min(size.height,size.width)*.32f
                        val d=if(joined)r*.65f else r*1.2f
                        drawCircle(jade.copy(alpha=.30f),r,Offset(center.x-d,center.y))
                        drawCircle(amber.copy(alpha=.30f),r,Offset(center.x+d,center.y))
                        drawCircle(jade,r,Offset(center.x-d,center.y),style=Stroke(3.dp.toPx()))
                        drawCircle(amber,r,Offset(center.x+d,center.y),style=Stroke(3.dp.toPx()))
                    }
                    InkButton(if(joined)"分开两个圆" else "让两个圆相交",Modifier.fillMaxWidth()){joined=!joined}
                    FormulaReadout(if(joined)"3 个封闭区域" else "2 个封闭区域","交叠改变区域数量，外部无界不计。")
                }
                "flow","logic","reading"->{
                    var step by rememberSaveable{mutableIntStateOf(0)}
                    lesson.steps.forEachIndexed{i,s->
                        Row(Modifier.fillMaxWidth().background(if(i==step)jade.copy(alpha=.16f)else MaterialTheme.colorScheme.surfaceVariant,RoundedCornerShape(12.dp)).clickable{step=i}.padding(12.dp),verticalAlignment=Alignment.CenterVertically){
                            Text((i+1).toString(),fontWeight=FontWeight.Bold,color=MaterialTheme.colorScheme.secondary,modifier=Modifier.padding(end=12.dp))
                            Text(s,fontSize=15.sp,modifier=Modifier.weight(1f))
                        }
                        if(i<lesson.steps.lastIndex)Text("↓",Modifier.align(Alignment.CenterHorizontally),color=MaterialTheme.colorScheme.secondary)
                    }
                    InkButton(if(step<lesson.steps.lastIndex)"下一步" else "重新走一遍",Modifier.fillMaxWidth()){step=(step+1)%lesson.steps.size}
                }
                else->NumbersVisual(lesson.visual)
            }
        }
    }
}
