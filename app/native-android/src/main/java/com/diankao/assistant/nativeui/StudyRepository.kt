package com.diankao.assistant.nativeui

import android.content.Context
import android.webkit.WebView
import androidx.annotation.MainThread
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal fun json(vararg fields: Pair<String, Any?>) = JSONObject().apply {
    fields.forEach { (key,value) -> put(key, value ?: JSONObject.NULL) }
}
internal fun JSONObject.items(key: String): List<JSONObject> = optJSONArray(key).objects()
internal fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else
    (0 until length()).mapNotNull { optJSONObject(it) }
internal fun JSONObject.text(key: String) = if (isNull(key)) "" else optString(key)
internal fun JSONObject.strings(key: String): List<String> =
    optJSONArray(key)?.let { a -> (0 until a.length()).map { a.optString(it) } } ?: emptyList()

/** Small typed boundary: UI never calls WebView directly. Existing storage/score engine
 * stays authoritative while the Android UI, navigation, lifecycle and asset reads are native. */
class StudyBridge(private val web: () -> WebView?) {
    private val ready = CompletableDeferred<Unit>()
    private val inflight = mutableMapOf<String, CompletableDeferred<JSONObject>>()
    @MainThread fun markReady() { ready.complete(Unit) }
    @MainThread fun complete(id: String, value: String?, error: String?) {
        val waiter = inflight.remove(id) ?: return
        if (error != null) waiter.completeExceptionally(IllegalStateException(error))
        else runCatching { JSONObject(value ?: "{}") }.fold({waiter.complete(it)}, {waiter.completeExceptionally(it)})
    }
    suspend fun request(command: String, input: JSONObject = JSONObject()): JSONObject =
        withContext(Dispatchers.Main.immediate) {
            withTimeout(30000) {
                ready.await()
                val id = UUID.randomUUID().toString()
                val waiter = CompletableDeferred<JSONObject>()
                inflight[id] = waiter
                try {
                    val view = web() ?: error("本地存储尚未启动")
                    view.evaluateJavascript("window.DianKaoNative.request(" +
                        JSONObject.quote(id) + "," + JSONObject.quote(command) + "," +
                        JSONObject.quote(input.toString()) + ")", null)
                    waiter.await()
                } finally { inflight.remove(id) }
            }
        }
}
internal class StudyRepository(private val context: Context, private val bridge: StudyBridge) {
    suspend fun asset(file: String): JSONObject = withContext(Dispatchers.IO) {
        require(file.startsWith("study-data/") && !file.contains(".."))
        context.assets.open("public/" + file).bufferedReader().use { JSONObject(it.readText()) }
    }
    suspend fun catalog() = asset("study-data/papers/index.json").items("papers")
    suspend fun modules(scope: String) = asset("study-data/banks/$scope/index.json").items("modules")
    suspend fun state() = bridge.request("state")
    suspend fun draft(id: String) = bridge.request("draft", json("paperId" to id))
    suspend fun attempt(id: String) = bridge.request("attempt", json("id" to id))
    suspend fun paper(meta: JSONObject): JSONObject {
        val file = meta.text("file")
        val result = if (file.isNotEmpty()) asset(file) else {
            val cached = snapshot(meta.text("id"))
            withContext(Dispatchers.IO) { if (cached.isFile) JSONObject(cached.readText()) else null }
                ?: bridge.request("custom", json("id" to meta.text("id")))
        }
        require(result.has("id")) { "试卷不存在，请在兼容版继续该专项" }
        if (file.isNotEmpty()) result.put("_nativeFile", file)
        return result
    }
    private fun snapshot(id: String): File {
        require(id.matches(Regex("[A-Za-z0-9_-]+"))) { "无效试卷 ID" }
        return File(File(context.filesDir,"native-sessions"), "$id.json")
    }
    suspend fun topic(scope: String, mod: JSONObject, count: Int): JSONObject {
        val p = bridge.request("topic", json("scope" to scope,"file" to mod.text("file"),
            "sectionId" to mod.text("id"), "name" to mod.text("name"),"count" to count))
        cache(p); return p
    }
    suspend fun wrong(): JSONObject {
        val p = bridge.request("wrong")
        require(p.has("id")) { "暂无错题" }
        cache(p); return p
    }
    private suspend fun cache(p: JSONObject) = withContext(Dispatchers.IO) {
        val target = snapshot(p.text("id")); target.parentFile?.mkdirs()
        val temp = File(target.parentFile, target.name + ".tmp"); temp.writeText(p.toString())
        check(temp.renameTo(target)) { "练习暂存失败" }
    }
    suspend fun save(attempt: JSONObject) = bridge.request("save", json("attempt" to attempt))
    suspend fun submit(paper: JSONObject, attempt: JSONObject): JSONObject {
        val file = paper.text("_nativeFile")
        return bridge.request("submit", json("attempt" to attempt, "file" to file,
            "paper" to if (file.isEmpty()) paper else null))
    }
    suspend fun legacy(tab: String, paperId: String = "") = bridge.request("legacy", json("tab" to tab,"paperId" to paperId))
}
