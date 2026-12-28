package com.diankao.assistant.nativeui

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URL
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.util.UUID

internal object NativeImport {
    fun parse(raw:String,title:String="自定义行测练习"):JSONObject{
        val cleaned=raw.trim().removePrefix("\uFEFF")
        require(cleaned.isNotBlank()){"文件为空"}
        if(cleaned.startsWith("{")){
            val p=JSONObject(cleaned)
            require(!p.has("data")){"这是备份文件，请使用备份导入"}
            return p
        }
        val blocks=Regex("""(?m)^\s*(?:#{1,6}\s*)?(?:第\s*)?(\d+)\s*[.、．题：:]\s*""").findAll(cleaned).toList()
        require(blocks.isNotEmpty()){"未识别题号，请使用 1. 题干、A. ... B. ... C. ... D. ...、答案：A 格式或 JSON"}
        val questions=blocks.mapIndexedNotNull{i,m->
            val text=cleaned.substring(m.range.last+1,blocks.getOrNull(i+1)?.range?.first?:cleaned.length).trim()
            val opts=Regex("""(?m)^\s*(?:[-*]\s*)?([ABCDＡＢＣＤ])[.、．:：)）]\s*(.*)$""").findAll(text).toList()
            if(opts.size!=4)return@mapIndexedNotNull null
            val answerMatch=Regex("""(?mi)^\s*(?:\*\*)?(?:参考)?答案\s*[:：]\s*([ABCDＡＢＣＤ])""").find(text)
            val options=JSONObject()
            opts.forEachIndexed{j,o->
                val end=opts.getOrNull(j+1)?.range?.first?:answerMatch?.range?.first?:text.length
                val suffix=if(end>o.range.last+1)text.substring(o.range.last+1,end).trim() else ""
                options.put(answer(o.groupValues[1]),o.groupValues[2]+if(suffix.isNotBlank())"\n"+suffix else "")
            }
            if(options.length()!=4)return@mapIndexedNotNull null
            json("id" to (i+1),"stem" to text.substring(0,opts.first().range.first).trim(),"options" to options,
                "answer" to (answerMatch?.groupValues?.get(1)?.let(::answer)?:""),"analysis" to "","sectionId" to "sec_all")
        }
        require(questions.isNotEmpty()){"没有完整的四选一题目"}
        return json("id" to "custom_${UUID.randomUUID()}","title" to title,"subject" to "xingce","province" to "自定义","totalScore" to 100,
            "durationMinutes" to questions.size,"questions" to questions.array(),"sections" to listOf(json("id" to "sec_all","name" to "自定义练习","start" to 1,"end" to questions.last().optInt("id"),"weight" to (100.0/questions.size))).array(),
            "sourceNote" to "用户自导文本；未识别到答案的题目不作判定。解析结果请核对。")
    }
}
internal object ByokNative {
    private fun allowedBase(raw:String):String {
        val u=URL(raw.trim().trimEnd('/'))
        require(u.userInfo==null && u.query==null && u.ref==null){"接口地址不能包含账号、查询参数或片段"}
        require(u.protocol=="https"){"为保护作答内容和 API Key，请使用 HTTPS 接口"}
        return raw.trim().trimEnd('/')
    }
    private suspend fun complete(config:JSONObject,system:String,prompt:String,maxTokens:Int):String=withContext(Dispatchers.IO){
        val base=allowedBase(config.text("proxyUrl").ifBlank{config.text("baseUrl")})
        val model=config.text("model").trim();require(model.isNotBlank()){"请先填写模型名称"}
        val gemini=config.text("protocol")=="gemini";val key=config.text("apiKey").trim()
        val url=URL(if(gemini)"$base/models/${URLEncoder.encode(model,"UTF-8")}:generateContent" else if(base.endsWith("/chat/completions"))base else "$base/chat/completions")
        val body=if(gemini)json("contents" to JSONArray(listOf(json("role" to "user","parts" to JSONArray(listOf(json("text" to prompt)))))),
            "systemInstruction" to json("parts" to JSONArray(listOf(json("text" to system)))),"generationConfig" to json("temperature" to .2,"maxOutputTokens" to maxTokens)) else
            json("model" to model,"messages" to JSONArray(listOf(json("role" to "system","content" to system),json("role" to "user","content" to prompt))),"temperature" to .2,"stream" to false,"max_tokens" to maxTokens)
        val c=(url.openConnection() as HttpURLConnection)
        try{
            c.requestMethod="POST";c.connectTimeout=15_000;c.readTimeout=120_000;c.instanceFollowRedirects=false;c.doOutput=true
            c.setRequestProperty("Content-Type","application/json")
            if(key.isNotBlank())c.setRequestProperty(if(gemini)"x-goog-api-key" else "Authorization",if(gemini)key else "Bearer $key")
            c.outputStream.use{it.write(body.toString().toByteArray(Charsets.UTF_8))}
            val code=c.responseCode;if(code !in 200..299)error("模型服务返回 HTTP $code，请核对地址、模型和凭据")
            val text=c.inputStream.bufferedReader().use{it.readText()}
            val obj=JSONObject(text)
            val res=if(gemini)obj.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.items("parts")?.joinToString("\n"){it.text("text")}
                else obj.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.text("content")
            require(!res.isNullOrBlank()){"模型未返回可用文本"};res
        }finally{c.disconnect()}
    }
    suspend fun test(config:JSONObject)=complete(config,"你是连接测试助手。","仅回答 OK，不需要调用工具。",64)
    suspend fun explainObjective(config:JSONObject,q:JSONObject,materials:List<JSONObject>,selected:String,reason:String):String{
        require(answer(selected).isNotBlank()){"先作答再进行 AI 辅导"}
        val options=q.optJSONObject("options")?:JSONObject()
        val textOptions=options.keys().asSequence().sorted().joinToString("\n"){k->"$k. "+options.text(k)}
        val material=materials.joinToString("\n"){m->m.text("title")+"\n"+m.text("html").replace(Regex("<[^>]+>")," ")+"\n"+m.strings("paragraphs").joinToString("\n")}.take(18000)
        val prompt="题目：${q.text("stem")}\n选项：\n$textOptions\n我的选择：$selected\n自记错因：$reason\n整理版参考答案：${q.text("answer")}\n争议标记：${q.optBoolean("disputed")}\n参考解析：${q.text("analysis").take(8000)}\n材料文本：$material"
        return complete(config,"你是一位行测学习教练，仅根据提供的文本与整理版参考答案辅导，不能编造图表或官方解析。图像未提供时，明确哪些信息不足；遇争议/缺答案明确说明。用简体中文给出：①我的选择与正确思路的差异；②最短可复用解法（必要计算写清）；③下一次避免同类错误的三十秒检查；④一道全新、简短的同类思考提示，不复述原题，不猜测学生未明确的错因。不要透露其他原题答案。",prompt,1600)
    }
    suspend fun grade(config:JSONObject,task:JSONObject,materials:List<JSONObject>,essay:String):JSONObject {
        require(essay.isNotBlank()){"请先写作答"}
        require(!task.optBoolean("scoreUnverified")&&task.optDouble("score",0.0)>0){"此题分值未核实，不提供 AI 估分"}
        val max=task.optDouble("score")
        val all=materials.joinToString("\n\n"){m->m.text("title")+"\n"+m.strings("paragraphs").joinToString("\n")+"\n"+m.text("html").replace(Regex("<[^>]+>"),"")}
        val prompt="题目：${task.text("prompt")}\n要求：${task.strings("requirements").joinToString("；")}\n参考分值：$max\n给定资料：$all\n参考答案（非官方）：${task.text("referenceAnswer")}\n我的作答：$essay"
        val raw=complete(config,"你是申论练习辅导员。根据材料和题意提供非官方练习反馈。不得编造官方采分点。只返回 JSON 对象，含 totalScore（0至题目参考分值）、strengths（字符串数组）、improvements（字符串数组）、rewrittenSample（字符串）。",prompt,config.optInt("maxTokens",4096).coerceIn(512,16384))
        val first=raw.indexOf('{');val last=raw.lastIndexOf('}')
        val result=if(first>=0&&last>first)runCatching{JSONObject(raw.substring(first,last+1))}.getOrNull() else null
        return if(result!=null)result.apply{
            val score=optDouble("totalScore",Double.NaN);put("totalScore",if(score.isFinite())score.coerceIn(0.0,max) else JSONObject.NULL)
            put("maxScore",max);put("rawText",raw);put("parseFallback",false)
        }else json("totalScore" to JSONObject.NULL,"maxScore" to max,"rawText" to raw,"parseFallback" to true)
    }
}
