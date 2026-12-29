package com.diankao.assistant.nativeui

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.roundToInt

internal data class NetCell(val x:Int,val y:Int){
    operator fun plus(o:NetCell)=NetCell(x+o.x,y+o.y)
}
internal data class Vec3(val x:Double,val y:Double,val z:Double){
    operator fun plus(v:Vec3)=Vec3(x+v.x,y+v.y,z+v.z)
    operator fun times(k:Double)=Vec3(x*k,y*k,z*k)
    fun cross(v:Vec3)=Vec3(y*v.z-z*v.y,z*v.x-x*v.z,x*v.y-y*v.x)
    fun dot(v:Vec3)=x*v.x+y*v.y+z*v.z
    fun normalKey()=listOf(x.roundToInt(),y.roundToInt(),z.roundToInt())
}
internal data class NetFrame(val label:String,val center:Vec3,val u:Vec3,val v:Vec3){
    val normal:Vec3 get()=u.cross(v)
}
internal data class CubeNet(val labels:Map<NetCell,String>,val root:NetCell){
    fun frames(progress:Double):List<NetFrame>{
        val angle=progress.coerceIn(0.0,1.0)*PI/2;val c=cos(angle);val s=sin(angle)
        val start=NetFrame(labels.getValue(root),Vec3(0.0,0.0,0.0),Vec3(1.0,0.0,0.0),Vec3(0.0,1.0,0.0))
        val known=linkedMapOf(root to start)
        val queue=ArrayDeque<NetCell>();queue.add(root)
        while(queue.isNotEmpty()){
            val pos=queue.removeFirst();val parent=known.getValue(pos);val n=parent.normal
            for(d in CubeNets.directions){
                val child=pos+d;val label=labels[child]?:continue
                if(child in known)continue
                val u=if(d.x!=0)parent.u*c+n*(-s*d.x) else parent.u
                val v=if(d.y!=0)parent.v*c+n*(-s*d.y) else parent.v
                val center=parent.center+parent.u*(d.x*.5)+parent.v*(d.y*.5)+u*(d.x*.5)+v*(d.y*.5)
                known[child]=NetFrame(label,center,u,v);queue.add(child)
            }
        }
        return known.values.toList()
    }
    fun opposites():List<Pair<String,String>> {
        val full=frames(1.0).sortedBy{it.label}
        return full.flatMapIndexed{i,a->full.drop(i+1).filter{b->a.normal.dot(b.normal)<-.999}.map{b->a.label to b.label}}
    }
}
internal object CubeNets {
    internal val directions=listOf(NetCell(0,-1),NetCell(1,0),NetCell(0,1),NetCell(-1,0))
    private fun normalize(shape:Set<NetCell>):Set<NetCell>{
        val x=shape.minOf{it.x};val y=shape.minOf{it.y}
        return shape.map{NetCell(it.x-x,it.y-y)}.toSet()
    }
    private fun key(shape:Set<NetCell>)=normalize(shape).sortedWith(compareBy<NetCell>{it.y}.thenBy{it.x}).joinToString(";"){it.x.toString()+","+it.y}
    internal fun canonical(shape:Set<NetCell>):String {
        val keys=mutableListOf<String>()
        for(reflect in listOf(false,true)){
            var s=shape.map{NetCell(if(reflect)-it.x else it.x,it.y)}.toSet()
            repeat(4){keys.add(key(s));s=s.map{NetCell(-it.y,it.x)}.toSet()}
        }
        return keys.min()
    }
    private fun shapeFromKey(k:String)=k.split(";").map{val (x,y)=it.split(",").map(String::toInt);NetCell(x,y)}.toSet()
    internal fun enumerateHexominoes():List<Set<NetCell>>{
        var shapes=listOf(setOf(NetCell(0,0)))
        repeat(5){
            val next=linkedSetOf<String>()
            for(s in shapes)for(p in s)for(d in directions)if(p+d !in s)next.add(canonical(s+ (p+d)))
            shapes=next.sorted().map(::shapeFromKey)
        }
        return shapes
    }
    private fun make(shape:Set<NetCell>):CubeNet{
        val root=shape.sortedWith(compareByDescending<NetCell>{p->directions.count{p+it in shape}}.thenBy{it.y}.thenBy{it.x}).first()
        val labels=linkedMapOf(root to "A")
        val q=ArrayDeque<NetCell>();q.add(root)
        while(q.isNotEmpty()){
            val p=q.removeFirst()
            for(d in directions){val child=p+d;if(child in shape&&child !in labels){labels[child]=('A'+labels.size).toString();q.add(child)}}
        }
        return CubeNet(labels,root)
    }
    fun valid(net:CubeNet):Boolean{
        if(net.labels.size!=6)return false
        // Only edge-connected trees can be folded without a contradictory hinge cycle.
        val edges=net.labels.keys.sumOf{p->directions.count{p+it in net.labels}}/2
        if(edges!=5)return false
        val faces=net.frames(1.0)
        if(faces.size!=6||faces.map{it.normal.normalKey()}.toSet().size!=6)return false
        // All face centers fit one cube around the same central point.
        val cubeCenter=faces.first().center+faces.first().normal*(-.5)
        return faces.all{f->
            val c=f.center+f.normal*(-.5);val delta=c+cubeCenter*(-1.0);delta.dot(delta)<1e-9
        }
    }
    private val default=CubeNet(linkedMapOf(NetCell(0,0) to "A",NetCell(0,-1) to "B",
        NetCell(1,0) to "C",NetCell(0,1) to "D",NetCell(-1,0) to "E",NetCell(2,0) to "F"),NetCell(0,0))
    val all:List<CubeNet> by lazy{
        val candidates=enumerateHexominoes().map(::make).filter(::valid)
        listOf(default)+candidates.filter{canonical(it.labels.keys)!=canonical(default.labels.keys)}
    }
}
