package com.diankao.assistant.nativeui

import com.getcapacitor.Plugin
import com.getcapacitor.PluginCall
import com.getcapacitor.PluginMethod
import com.getcapacitor.annotation.CapacitorPlugin
import com.diankao.assistant.MainActivity

@CapacitorPlugin(name = "NativeStudy")
class NativeStudyPlugin : Plugin() {
    @PluginMethod
    fun ready(call: PluginCall) {
        (activity as? MainActivity)?.runOnUiThread { (activity as? MainActivity)?.studyBridge?.markReady() }
        call.resolve()
    }
    @PluginMethod
    fun complete(call: PluginCall) {
        val id = call.getString("id") ?: return call.reject("Missing request ID")
        val value = call.getString("value")
        val error = call.getString("error")
        (activity as? MainActivity)?.runOnUiThread {
            (activity as? MainActivity)?.studyBridge?.complete(id, value, error)
        }
        call.resolve()
    }
}
