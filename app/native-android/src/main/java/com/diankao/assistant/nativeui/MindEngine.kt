package com.diankao.assistant.nativeui

import kotlin.random.Random
import kotlin.math.abs
import org.json.JSONObject
import java.util.UUID

internal data class MindType(val id:String,val title:String,val group:String,val description:String)
internal object MindEngine{
    val types=listOf(
        MindType("schulte","舒尔特方格","找数能力","按从小到大点击数字"),
        MindType("rolling","滚动舒尔特","找数能力","每次命中后重新排列剩余数字"),
        MindType("odd","文字找茬","找数能力","相似字符中的唯一不同项"),
        MindType("sudoku","数独","推理能力","4×4 或 9×9 唯一解逻辑格"),
        MindType("guess","猜数字","推理能力","根据正确数位与数字相符数量找答案"),
        MindType("24","24点","推理能力","四个数通过四则运算得到24"),
        MindType("memory","瞬间记忆","工作记忆","看完数字序列再复述"),
        MindType("flash","闪电心算","工作记忆","逐个呈现数字，累计心算"),
        MindType("stroop","斯特鲁普","注意力","忽略文字含义，选择墨色"),
        MindType("rotation","图形旋转","注意力","选择旋转后相同的图形，排除镜像")
    )
    fun type(id:String)=types.firstOrNull{it.id==id}
    fun sudoku(block:Int,r:Random,level:Int):SudokuPuzzle{
        require(block in listOf(2,3));val n=block*block
        val rows=(0 until block).shuffled(r).flatMap{g->(0 until block).shuffled(r).map{g*block+it}}
        val cols=(0 until block).shuffled(r).flatMap{g->(0 until block).shuffled(r).map{g*block+it}}
        val symbols=(1..n).shuffled(r)
        val solution=IntArray(n*n){i->symbols[(rows[i/n]*block+rows[i/n]/block+cols[i%n])%n]}
        val puzzle=solution.copyOf()
        val removals=if(block==2)6 else if(level==2)37 else 46
        var removed=0
        for(i in puzzle.indices.shuffled(r)){
            if(removed>=removals)break
            val keep=puzzle[i];puzzle[i]=0
            if(solutionCount(puzzle,block,2)==1)removed++ else puzzle[i]=keep
        }
        return SudokuPuzzle(block,puzzle.toList(),solution.toList())
    }
    fun solutionCount(input:IntArray,block:Int,cap:Int=2):Int{
        val n=block*block;val board=input.copyOf();require(board.size==n*n)
        val all=(1 shl n)-1
        val row=IntArray(n);val col=IntArray(n);val box=IntArray(n)
        fun b(i:Int)=(i/n/block)*block+(i%n/block)
        for(i in board.indices)if(board[i]!=0){
            val v=board[i];if(v !in 1..n)return 0
            val bit=1 shl (v-1);val r=i/n;val c=i%n;val j=b(i)
            if((row[r] or col[c] or box[j]) and bit!=0)return 0
            row[r]=row[r] or bit;col[c]=col[c] or bit;box[j]=box[j] or bit
        }
        fun search():Int{
            var target=-1;var choices=0;var min=n+1
            for(i in board.indices)if(board[i]==0){
                val mask=all and (row[i/n] or col[i%n] or box[b(i)]).inv()
                val count=Integer.bitCount(mask);if(count==0)return 0
                if(count<min){target=i;choices=mask;min=count;if(count==1)break}
            }
            if(target<0)return 1
            val r=target/n;val c=target%n;val j=b(target);var total=0;var mask=choices
            while(mask!=0&&total<cap){
                val bit=mask and -mask;mask=mask xor bit
                board[target]=Integer.numberOfTrailingZeros(bit)+1;row[r]=row[r] or bit;col[c]=col[c] or bit;box[j]=box[j] or bit
                total+=search()
                row[r]=row[r] xor bit;col[c]=col[c] xor bit;box[j]=box[j] xor bit;board[target]=0
            }
            return total.coerceAtMost(cap)
        }
        return search()
    }
    fun bulls(secret:String,guess:String):Pair<Int,Int>{
        require(secret.length==guess.length&&secret.all(Char::isDigit)&&guess.all(Char::isDigit))
        val exact=secret.indices.count{secret[it]==guess[it]}
        val common=('0'..'9').sumOf{c->minOf(secret.count{it==c},guess.count{it==c})}
        return exact to common-exact
    }
    fun numbers24(r:Random):List<Int>{
        repeat(60){val ns=List(4){r.nextInt(1,10)};if(find24(ns.map{Term(Rational.of(it.toLong()),it.toString())})!=null)return ns}
        return listOf(3,3,8,8)
    }
    data class Term(val value:Rational,val expression:String)
    data class Rational private constructor(val n:Long,val d:Long){
        companion object{
            fun of(n:Long,d:Long=1):Rational{require(d!=0L);var a=abs(n);var b=abs(d);while(b!=0L){val t=a%b;a=b;b=t};val g=a.coerceAtLeast(1);return Rational(n/g*(if(d<0)-1 else 1),abs(d)/g)}
        }
        fun apply(o:Rational,op:String):Rational?=when(op){
            "+"->of(n*o.d+o.n*d,d*o.d)
            "−"->of(n*o.d-o.n*d,d*o.d)
            "×"->of(n*o.n,d*o.d)
            "÷"->if(o.n==0L)null else of(n*o.d,d*o.n)
            else->null
        }
        override fun toString()=if(d==1L)n.toString() else "$n/$d"
    }
    fun find24(terms:List<Term>):String?{
        if(terms.size==1)return terms.first().expression.takeIf{terms.first().value==Rational.of(24)}
        for(i in terms.indices)for(j in terms.indices)if(i!=j)for(op in listOf("+","−","×","÷")){
            val a=terms[i];val b=terms[j];val v=a.value.apply(b.value,op)?:continue
            val next=terms.filterIndexed{k,_->k!=i&&k!=j}+Term(v,"("+a.expression+" "+op+" "+b.expression+")")
            find24(next)?.let{return it}
        }
        return null
    }
    private fun norm(s:Set<NetCell>):Set<NetCell>{
        val x=s.minOf{it.x};val y=s.minOf{it.y};return s.map{NetCell(it.x-x,it.y-y)}.toSet()
    }
    fun rotate(s:Set<NetCell>,turns:Int):Set<NetCell>{
        var out=s;repeat(turns%4){out=out.map{NetCell(-it.y,it.x)}.toSet()};return norm(out)
    }
    fun mirror(s:Set<NetCell>)=norm(s.map{NetCell(-it.x,it.y)}.toSet())
    fun rotationTrial(r:Random):RotationTrial{
        val shapes=listOf(setOf(NetCell(0,0),NetCell(0,1),NetCell(0,2),NetCell(0,3),NetCell(1,3)),
            setOf(NetCell(0,0),NetCell(0,1),NetCell(0,2),NetCell(1,2),NetCell(2,2),NetCell(2,3)),
            setOf(NetCell(0,0),NetCell(1,0),NetCell(1,1),NetCell(1,2),NetCell(2,2),NetCell(2,3)))
        val shape=shapes.filter{s->(0..3).none{rotate(s,it)==mirror(s)}}.random(r)
        val base=rotate(shape,r.nextInt(4));val correct=rotate(base,r.nextInt(1,4))
        val wrong=(0..3).map{rotate(mirror(base),it)}.distinct().shuffled(r).take(3)
        require(wrong.size==3)
        val options=(wrong+listOf(correct)).shuffled(r)
        return RotationTrial(base,options,options.indexOf(correct))
    }
    fun result(kind:String,level:Int,correct:Int,attempts:Int,ms:Long,outcome:String)=json(
        "id" to "mind_"+UUID.randomUUID(),"kind" to kind,"difficulty" to level,"correct" to correct,
        "attempts" to attempts,"elapsedMs" to ms,"outcome" to outcome,"updatedAt" to System.currentTimeMillis())
}
internal data class SudokuPuzzle(val block:Int,val clues:List<Int>,val solution:List<Int>)
internal data class RotationTrial(val target:Set<NetCell>,val options:List<Set<NetCell>>,val correct:Int)
