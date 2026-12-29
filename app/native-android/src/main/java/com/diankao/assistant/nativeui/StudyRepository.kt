package com.diankao.assistant.nativeui

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.AtomicFile
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

/** The only authoritative runtime store: SQLite, one transaction for submission and wrong-book updates. */
internal class StudyDatabase(context:Context):SQLiteOpenHelper(context,"diankao_native.db",null,1){
    override fun onCreate(db:SQLiteDatabase){db.execSQL("CREATE TABLE records(bucket TEXT NOT NULL, id TEXT NOT NULL, payload TEXT NOT NULL, stamp INTEGER NOT NULL, PRIMARY KEY(bucket,id))");db.execSQL("CREATE INDEX record_sort ON records(bucket,stamp DESC)")}
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int)=Unit
    fun get(bucket:String,id:String):JSONObject?=readableDatabase.query("records",arrayOf("payload"),"bucket=? AND id=?",arrayOf(bucket,id),null,null,null).use{if(it.moveToFirst())JSONObject(it.getString(0)) else null}
    fun all(bucket:String):List<JSONObject> = readableDatabase.query("records",arrayOf("payload"),"bucket=?",arrayOf(bucket),null,null,"stamp DESC").use{c->buildList{while(c.moveToNext())add(JSONObject(c.getString(0)))}}
    fun put(bucket:String,id:String,record:JSONObject){
        val v=ContentValues().apply{put("bucket",bucket);put("id",id);put("payload",record.toString());put("stamp",stamp(record))}
        check(writableDatabase.insertWithOnConflict("records",null,v,SQLiteDatabase.CONFLICT_REPLACE)!=-1L){"保存失败"}
    }
    fun delete(bucket:String,id:String){writableDatabase.delete("records","bucket=? AND id=?",arrayOf(bucket,id))}
    fun <T> transaction(block:()->T):T {val db=writableDatabase;db.beginTransaction();try{val r=block();db.setTransactionSuccessful();return r}finally{db.endTransaction()}}
}
internal class StudyRepository(private val context:Context){
    private val db=StudyDatabase(context)
    private val prefs=context.getSharedPreferences("native_migration",Context.MODE_PRIVATE)
    suspend fun asset(file:String):JSONObject=withContext(Dispatchers.IO){
        require(file.startsWith("study-data/")&&!file.contains("..")){"无效题库路径"}
        context.assets.open("public/"+file).bufferedReader().use{JSONObject(it.readText())}
    }
    suspend fun catalog()=asset("study-data/papers/index.json").items("papers")
    suspend fun modules(scope:String)=asset("study-data/banks/$scope/index.json").items("modules")
    suspend fun state()=withContext(Dispatchers.IO){
        json("attempts" to db.all("attempts").map{a->a.copyJson().apply{
            val score=optJSONObject("scoreSummary");put("answeredCount",score?.optInt("answeredCount")?: (optJSONObject("answers")?.length()?:optJSONObject("shenlunAnswers")?.length()?:0))
        }}.array(),"custom" to db.all("customPapers").map{p->json("id" to p.text("id"),"title" to p.text("title"),"shortTitle" to p.text("shortTitle"),"subject" to p.text("subject"),"province" to p.text("province"),"year" to p.opt("year"),"questionCount" to p.items(if(p.text("subject")=="shenlun")"tasks" else "questions").size)}.array(),
        "wrong" to db.all("wrongBook").array(),"sprints" to db.all("sprints").let{rows->(rows.filter{it.text("status")=="active"}+rows.filter{it.text("status")!="active"}.take(30)).array()},"dailyGoal" to (db.get("settings","app_settings")?.optJSONObject("ui")?.optInt("dailyGoal",20)?:20),"backend" to "sqlite")
    }
    suspend fun draft(id:String)=withContext(Dispatchers.IO){db.all("attempts").firstOrNull{it.text("paperId")==id&&it.text("status")=="draft"}?:JSONObject()}
    suspend fun attempt(id:String)=withContext(Dispatchers.IO){db.get("attempts",id)?:JSONObject()}
    suspend fun sketch(attemptId:String,qid:String):JSONArray?=withContext(Dispatchers.IO){
        db.get("sketches","$attemptId::$qid")?.optJSONArray("strokes")
    }
    suspend fun saveSketch(attemptId:String,qid:String,strokes:JSONArray)=withContext(Dispatchers.IO){
        require(attemptId.isNotBlank()&&qid.isNotBlank())
        val id="$attemptId::$qid"
        db.put("sketches",id,json("id" to id,"attemptId" to attemptId,"qid" to qid,"strokes" to strokes,"updatedAt" to System.currentTimeMillis()))
    }
    private fun cacheFile(id:String):File {
        require(id.matches(Regex("[A-Za-z0-9_-]+"))){"无效试卷 ID"};return File(File(context.filesDir,"native-sessions"),"$id.json")
    }
    suspend fun paper(meta:JSONObject):JSONObject{
        val file=meta.text("file")
        if(file.isNotEmpty())return asset(file)
        return withContext(Dispatchers.IO){
            val id=meta.text("id");val cached=runCatching{cacheFile(id)}.getOrNull()
            val p=db.get("customPapers",id)?:db.get("sessions",id)?:cached?.takeIf{it.isFile}?.let{JSONObject(it.readText())}
            p?:error("此历史练习缺少原始试卷快照；记录仍在，可查看备份")
        }
    }
    private suspend fun cache(p:JSONObject)=withContext(Dispatchers.IO){db.put("sessions",p.text("id"),p)}
    suspend fun topic(scope:String,mod:JSONObject,count:Int,filter:TopicFilter=TopicFilter(count)):JSONObject{
        val bank=asset(mod.text("file"));val seen=withContext(Dispatchers.IO){db.all("attempts").flatMap{it.strings("answeredUids")}.toSet()}
        val p=PaperFactory.topic(bank,scope,filter,seen);cache(p);return p
    }
    private val masteryIndexMutex=Mutex()
    private val masteryIndexes=mutableMapOf<String,MasteryIndex>()
    suspend fun masteryIndex(region:String):MasteryIndex {
        require(region in setOf("yn","national"))
        return masteryIndexMutex.withLock {
            masteryIndexes[region]?:withContext(Dispatchers.IO){
                val rows=LessonCatalog.modules.keys.associateWith{module->asset("study-data/banks/$region/$module.json").items("questions")}
                MasteryEngine.buildIndex(LessonCatalog.all,rows).also{masteryIndexes[region]=it}
            }
        }
    }
    suspend fun mastery(region:String,attempts:List<JSONObject>,wrong:List<JSONObject>):MasteryPlan {
        val index=masteryIndex(region)
        return withContext(Dispatchers.Default){MasteryEngine.plan(index.related,attempts,wrong,region,diagnosticIndex=index.diagnostic)}
    }
    suspend fun lessonCounts(region:String):Map<String,Int> {
        return masteryIndex(region).related.mapValues{it.value.size}
    }
    suspend fun lessonPaper(region:String,lesson:VisualLesson,preferred:Set<String> = emptySet(),precise:Boolean=false):JSONObject {
        require(region in setOf("yn","national"))
        val bank=asset("study-data/banks/$region/"+lesson.module+".json")
        val all=bank.items("questions").filter(lesson::matches)
        val diagnostic=all.filter{MasteryEngine.diagnosticMatch(lesson,it)}
        val matched=if(precise&&diagnostic.isNotEmpty())all.filter{MasteryEngine.diagnosticMatch(lesson,it)||it.text("uid") in preferred} else all
        require(matched.isNotEmpty()){"暂无匹配该考点的真题"}
        val seen=withContext(Dispatchers.IO){db.all("attempts").flatMap{it.strings("answeredUids")}.toSet()}
        val p=PaperFactory.topic(bank.copyJson().put("questions",matched.array()),region,TopicFilter(5,"newest","all","all",true),seen,preferred)
        p.put("title",lesson.title+"（考点关联练习）").put("shortTitle",lesson.title)
        p.optJSONObject("topicConfig")?.put("lessonId",lesson.id)
        cache(p);return p
    }
    suspend fun wrong(section:String="all",count:Int=30):JSONObject{
        val records=withContext(Dispatchers.IO){db.all("wrongBook").filter{!it.optBoolean("mastered")&&(section=="all"||it.text("sectionId")==section)}}
        val p=PaperFactory.wrong(records,count);cache(p);return p
    }
    suspend fun dueReview(region:String,count:Int=10):JSONObject {
        val records=withContext(Dispatchers.IO){CoachEngine.dueRecords(db.all("wrongBook"),region,System.currentTimeMillis()).take(count.coerceIn(1,30))}
        require(records.isNotEmpty()){"当前没有到期错题"}
        val p=PaperFactory.wrong(records,count);cache(p);return p
    }
    suspend fun tagWrongReason(paper:JSONObject,q:JSONObject,attemptId:String,reason:String)=withContext(Dispatchers.IO){
        require(reason in CoachEngine.reasons||reason.isEmpty())
        db.transaction{
            val a=db.get("attempts",attemptId)?:error("作答记录不存在")
            val qid=q.text("id");val selected=answer(a.optJSONObject("answers")?.text(qid).orEmpty())
            val key=answer(q.text("answer"))
            require(a.text("status")=="submitted"&&key.isNotBlank()&&selected.isNotBlank()&&key!=selected){"仅可记录已交卷错题的错因"}
            db.put("attempts",attemptId,merge(a,json("wrongReasons" to json(qid to reason),"updatedAt" to System.currentTimeMillis())))
            val source=q.text("sourcePaperId").ifBlank{paper.text("id")}
            val original=q.text("sourceQid").ifBlank{qid}
            val wid="$source::$original"
            db.get("wrongBook",wid)?.let{row->db.put("wrongBook",wid,row.put("lastWrongReason",reason).put("updatedAt",System.currentTimeMillis()))}
        }
    }
    suspend fun startSprint(region:String,minutes:Int):JSONObject=withContext(Dispatchers.IO){
        db.transaction{
            val existing=db.all("sprints").firstOrNull{it.text("region")==region&&it.text("status")=="active"}
            existing?:SprintEngine.create(region,minutes,CoachEngine.dueRecords(db.all("wrongBook"),region,System.currentTimeMillis()).isNotEmpty())
                .also{db.put("sprints",it.text("id"),it)}
        }
    }
    suspend fun finishSprint(id:String)=withContext(Dispatchers.IO){
        db.transaction {
            val p=db.get("sprints",id)?:error("找不到冲刺")
            val finished=SprintEngine.finish(p,db.all("attempts"))
            db.put("sprints",id,finished);finished
        }
    }
    suspend fun endSprint(id:String)=withContext(Dispatchers.IO){
        db.transaction{
            val p=db.get("sprints",id)?:error("找不到冲刺")
            if(p.text("status")=="active")db.put("sprints",id,p.put("status","ended").put("updatedAt",System.currentTimeMillis()))
        }
    }
    suspend fun markWrong(id:String,mastered:Boolean)=withContext(Dispatchers.IO){
        db.get("wrongBook",id)?.let{db.put("wrongBook",id,it.put("mastered",mastered).put("masteredAt",if(mastered)System.currentTimeMillis() else JSONObject.NULL))}
    }
    suspend fun save(attempt:JSONObject)=withContext(Dispatchers.IO){
        val id=attempt.text("id");require(id.isNotBlank())
        db.transaction {
            val before=db.get("attempts",id)?:JSONObject()
            if(before.text("status")=="submitted"&&attempt.text("status")!="submitted"){
                // Grade or annotation updates on a completed paper must not revert its status.
                val update=attempt.copyJson().apply{remove("status")}
                db.put("attempts",id,merge(before,update).put("updatedAt",System.currentTimeMillis()))
            }else db.put("attempts",id,merge(before,attempt).put("updatedAt",System.currentTimeMillis()))
        }
    }
    suspend fun submit(paper:JSONObject,attempt:JSONObject):JSONObject=withContext(Dispatchers.IO){
        db.transaction {
            val id=attempt.text("id");require(id.isNotBlank())
            val existing=db.get("attempts",id)
            if(existing?.text("status")=="submitted")return@transaction json("attempt" to existing,"report" to existing.optJSONObject("scoreSummary"))
            val a=merge(existing?:JSONObject(),attempt).put("status","submitted").put("submittedAt",System.currentTimeMillis()).put("updatedAt",System.currentTimeMillis())
            val report=if(paper.text("subject")=="xingce")NativeScore.analyze(paper,a) else null
            if(report!=null){
                a.put("scoreSummary",report);a.put("totalScore",report.optDouble("weightedScore"))
                listOf("answeredUids","correctUids","wrongUids").forEach{a.put(it,report.optJSONArray(it))}
                for(q in paper.items("questions"))syncWrong(paper,q,a)
            }
            db.put("attempts",id,a);json("report" to report,"attempt" to a)
        }
    }
    private fun syncWrong(p:JSONObject,q:JSONObject,a:JSONObject){
        val qid=q.text("id");val source=q.text("sourcePaperId").ifBlank{p.text("id")};val original=q.text("sourceQid").ifBlank{qid};val id="$source::$original"
        val selected=answer(a.optJSONObject("answers")?.text(qid).orEmpty());val key=answer(q.text("answer"));val wrong=key.isNotBlank()&&selected.isNotBlank()&&selected!=key;val flag=uncertain(a,qid)
        val old=db.get("wrongBook",id)
        val now=System.currentTimeMillis()
        if(!wrong&&!flag){if(old!=null&&key.isNotBlank()&&selected==key)db.put("wrongBook",id,old.put("lastCorrectAt",now).put("correctStreak",old.optInt("correctStreak")+1));return}
        val snap=q.copyJson().put("id",original).put("material",materialFor(p,q)?:JSONObject.NULL)
        val rec=merge(old?:JSONObject(),json("id" to id,"uid" to uid(q,p),"paperId" to source,"paperTitle" to q.text("sourcePaperTitle").ifBlank{p.text("title")},
            "sourceShortTitle" to q.text("sourceShortTitle").ifBlank{p.text("shortTitle")},"subject" to "xingce","qid" to original,"year" to q.opt("year"),
            "sectionId" to q.text("sectionId"),"sectionName" to q.text("sectionName"),"subType" to q.text("subType"),"questionSnapshot" to snap,
            "wrongCount" to ((old?.optInt("wrongCount")?:0)+if(wrong)1 else 0),"uncertainCount" to ((old?.optInt("uncertainCount")?:0)+if(flag)1 else 0),
            "lastWrongAnswer" to if(wrong)selected else old?.text("lastWrongAnswer").orEmpty(),"correctAnswer" to key,"isUncertain" to flag,
            "lastWrongReason" to (if(wrong&&a.optJSONObject("wrongReasons")?.has(qid)==true)a.optJSONObject("wrongReasons")?.text(qid).orEmpty() else old?.text("lastWrongReason").orEmpty()),
            "mastered" to (!wrong&&(old?.optBoolean("mastered")?:false)),"correctStreak" to if(wrong)0 else (old?.optInt("correctStreak")?:0),
            "firstWrongAt" to (old?.optLong("firstWrongAt")?:now),"lastWrongAt" to now))
        db.put("wrongBook",id,rec)
    }
    suspend fun settings()=withContext(Dispatchers.IO){
        merge(json("byok" to json("providerId" to "deepseek","protocol" to "openai","apiKey" to "","model" to "deepseek-chat","baseUrl" to "https://api.deepseek.com/v1","proxyUrl" to "","maxTokens" to 16384),
            "ui" to json("fontSize" to "md","showTimer" to true,"targetCity" to "红河","targetScore200" to 140,"scoreScale" to 200)),db.get("settings","app_settings")?:JSONObject())
    }
    suspend fun saveSettings(partial:JSONObject)=withContext(Dispatchers.IO){
        db.transaction{val s=merge(db.get("settings","app_settings")?:JSONObject(),partial);db.put("settings","app_settings",s.put("updatedAt",System.currentTimeMillis()))}
    }
    suspend fun saveCustom(p:JSONObject)=withContext(Dispatchers.IO){
        require(p.text("title").isNotBlank()&&p.text("subject") in listOf("xingce","shenlun"))
        val items=p.items(if(p.text("subject")=="xingce")"questions" else "tasks")
        require(items.isNotEmpty()&&items.size<=10000){"试卷没有题目或题量过大"}
        require(items.all{it.text("id").isNotBlank()}&&items.map{it.text("id")}.toSet().size==items.size){"题号缺失或重复"}
        if(p.text("subject")=="xingce")require(items.all{q->q.text("stem").isNotBlank()&&q.optJSONObject("options")?.let{o->listOf("A","B","C","D").all{o.has(it)}}==true}){"行测题干或 A/B/C/D 选项不完整"}
        else require(items.all{it.text("prompt").isNotBlank()}){"申论题干缺失"}
        val copy=p.copyJson().put("id",p.text("id").ifBlank{"custom_${UUID.randomUUID()}"}).put("updatedAt",System.currentTimeMillis())
        db.put("customPapers",copy.text("id"),copy);copy
    }
    suspend fun deleteCustom(id:String)=withContext(Dispatchers.IO){db.delete("customPapers",id)}
    suspend fun mindRuns():List<JSONObject> = withContext(Dispatchers.IO){db.all("mindRuns").take(160)}
    suspend fun saveMindRun(row:JSONObject)=withContext(Dispatchers.IO){
        require(row.text("id").startsWith("mind_")&&MindEngine.type(row.text("kind"))!=null)
        db.put("mindRuns",row.text("id"),row)
    }
    suspend fun speedRuns():List<JSONObject> = withContext(Dispatchers.IO){
        val all=db.all("speedRuns");all.filter{it.text("status")=="active"}+all.filter{it.text("status")=="complete"}.take(160)
    }
    private fun validSpeedRun(run:JSONObject)=run.text("id").matches(Regex("speed_[A-Za-z0-9_-]+"))&&
        run.text("status") in setOf("active","complete")&&run.text("mode") in setOf("count","time")&&
        run.optInt("difficulty") in 1..3&&run.optInt("limit") in 1..300&&run.strings("kinds").isNotEmpty()&&
        run.strings("kinds").all{SpeedEngine.type(it)!=null}&&run.items("results").size<=300&&run.items("replay").size<=300
    suspend fun saveSpeedRun(run:JSONObject)=withContext(Dispatchers.IO){
        require(validSpeedRun(run)){"无效速算训练记录"}
        db.transaction{
            val before=db.get("speedRuns",run.text("id"))
            if(before!=null&&(before.text("status")=="complete"&&run.text("status")!="complete"||
                before.items("results").size>run.items("results").size||stamp(before)>stamp(run)))return@transaction
            db.put("speedRuns",run.text("id"),run)
        }
    }
    suspend fun backup(includeKey:Boolean=false)=withContext(Dispatchers.IO){
        val s=db.get("settings","app_settings")?.copyJson()?:JSONObject()
        val hasKey=s.optJSONObject("byok")?.text("apiKey")?.isNotBlank()==true
        if(!includeKey)s.optJSONObject("byok")?.put("apiKey","")
        s.remove("sync")
        json("schemaVersion" to "1.0","app" to "diankao-exam-platform","apiKeyRedacted" to (!includeKey&&hasKey),
            "data" to json("customPapers" to db.all("customPapers").array(),"attempts" to db.all("attempts").array(),"wrongBook" to db.all("wrongBook").array(),"settings" to s,"sessions" to db.all("sessions").array(),"sketches" to db.all("sketches").array(),"sprints" to db.all("sprints").array(),"speedRuns" to db.all("speedRuns").array(),"mindRuns" to db.all("mindRuns").array()))
    }
    suspend fun importBackup(payload:JSONObject)=withContext(Dispatchers.IO){
        val data=payload.optJSONObject("data")?:error("备份格式无效：缺少 data 节点")
        var count=0
        db.transaction {
            for(bucket in listOf("customPapers","attempts","wrongBook","sessions","sketches","sprints","speedRuns","mindRuns")){
                for(row in data.items(bucket)){
                    val id=row.text("id");if(id.isBlank()||(bucket=="speedRuns"&&!validSpeedRun(row)))continue
                    val previous=db.get(bucket,id);if(previous!=null&&stamp(previous)>stamp(row))continue
                    db.put(bucket,id,row);count++
                }
            }
            data.optJSONObject("settings")?.let{s->
                val prev=db.get("settings","app_settings")?:JSONObject()
                if(payload.optBoolean("apiKeyRedacted")||s.optJSONObject("byok")?.text("apiKey").isNullOrBlank())s.optJSONObject("byok")?.remove("apiKey")
                db.put("settings","app_settings",merge(prev,s))
            }
        }
        count
    }
    fun migrationNeeded():Boolean = !prefs.getBoolean("complete",false) && File(context.applicationInfo.dataDir,"app_webview").exists()
    fun migrationDone(){prefs.edit().putBoolean("complete",true).apply()}
    suspend fun migrateSnapshots()=withContext(Dispatchers.IO){
        File(context.filesDir,"native-sessions").listFiles()?.filter{it.extension=="json"}?.forEach{f->
            runCatching{val p=JSONObject(f.readText());if(p.text("id").isNotBlank()&&db.get("sessions",p.text("id"))==null)db.put("sessions",p.text("id"),p)}
        }
    }
}
