package com.diankao.assistant.nativeui

import android.content.Context
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.ByteArrayInputStream

/**
 * One-shot data reader, never attached to a view hierarchy. The old WebView's
 * origin is the only supported way to read Chromium IndexedDB safely. No old
 * HTML, React or Capacitor assets are present in the native APK. It is destroyed
 * immediately and never instantiated on ordinary launches / new installs.
 * Local-only, network and file access disabled, no browsing or model calls.
 */
internal object LegacyMigration {
    private class Receiver(private val result:CompletableDeferred<String>){
        @JavascriptInterface fun completed(value:String){result.complete(value)}
        @JavascriptInterface fun failed(message:String){result.completeExceptionally(IllegalStateException(message.take(250)))}
    }
    suspend fun read(context:Context):JSONObject=withContext(Dispatchers.Main.immediate){
        val value=CompletableDeferred<String>()
        val web=WebView(context)
        try {
            web.settings.apply {javaScriptEnabled=true;domStorageEnabled=true;allowFileAccess=false;allowContentAccess=false;blockNetworkLoads=true}
            web.webViewClient=object:WebViewClient(){
                override fun shouldOverrideUrlLoading(v:WebView?,r:WebResourceRequest?)=true
                override fun shouldInterceptRequest(v:WebView?,r:WebResourceRequest?)=WebResourceResponse("text/plain","UTF-8",ByteArrayInputStream(byteArrayOf()))
            }
            web.addJavascriptInterface(Receiver(value),"DianKaoMigration")
            web.loadDataWithBaseURL("https://localhost/",HTML,"text/html","UTF-8",null)
            JSONObject(withTimeout(20_000){value.await()})
        }finally{web.removeJavascriptInterface("DianKaoMigration");web.stopLoading();web.destroy()}
    }
    private const val HTML="""<!doctype html><meta charset="utf-8"><script>
    (async()=>{try{
      const db=await new Promise((resolve,reject)=>{
        const r=indexedDB.open('diankao_exam_platform_db',1);
        r.onupgradeneeded=()=>{for(const n of ['customPapers','attempts','wrongBook','settings'])if(!r.result.objectStoreNames.contains(n))r.result.createObjectStore(n,{keyPath:'_key'});};
        r.onsuccess=()=>resolve(r.result);r.onerror=()=>reject(r.error);
      });
      const rows=n=>new Promise((res,rej)=>{
        if(!db.objectStoreNames.contains(n)){res([]);return;}
        const r=db.transaction(n,'readonly').objectStore(n).getAll();
        r.onsuccess=()=>res((r.result||[]).map(x=>x.value));r.onerror=()=>rej(r.error);
      });
      const [customPapers,attempts,wrongBook,settings]=await Promise.all(['customPapers','attempts','wrongBook','settings'].map(rows));
      db.close();
      DianKaoMigration.completed(JSON.stringify({schemaVersion:'1.0',data:{customPapers,attempts,wrongBook,settings:settings[0]||{}}}));
    }catch(e){DianKaoMigration.failed(String(e.message||e));}})();
    </script>"""
}
