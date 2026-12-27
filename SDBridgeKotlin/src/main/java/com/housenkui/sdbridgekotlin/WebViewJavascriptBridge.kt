package com.housenkui.sdbridgekotlin

import android.annotation.SuppressLint
import android.os.Looper
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.lang.ref.WeakReference

class WebViewJavascriptBridge(
    webView: WebView,
    private val isHookConsole: Boolean = true
) {
    private val webViewRef = WeakReference(webView)
    private val mainHandler = android.os.Handler(Looper.getMainLooper())
    var consolePipe: ConsolePipe? = null
    private val responseCallbacks = HashMap<String, Callback>()
    private val messageHandlers = HashMap<String, Handler>()
    private var uniqueId = 0

    init {
        setupBridge()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupBridge() {
        val webView = webViewRef.get() ?: return
        webView.settings.javaScriptEnabled = true
        webView.addJavascriptInterface(this, NORMAL_PIPE)
        if (isHookConsole) {
            webView.addJavascriptInterface(this, CONSOLE_PIPE)
        }
    }

    @JavascriptInterface
    fun postMessage(data: String?) {
        runOnMain { flush(data) }
    }

    @JavascriptInterface
    fun receiveConsole(data: String?) {
        if (!isHookConsole || data == null) {
            return
        }
        val payload = parseConsolePayload(data)
        runOnMain {
            consolePipe?.post(payload.first, payload.second)
        }
    }

    fun injectJavascript() {
        runOnMain {
            val webView = webViewRef.get() ?: return@runOnMain
            val bridgeScript = readAsset(webView, "bridge.js") ?: return@runOnMain
            webView.evaluateJavascript(bridgeScript, null)
            if (isHookConsole) {
                val hookScript = readAsset(webView, "hookConsole.js") ?: return@runOnMain
                webView.evaluateJavascript(hookScript, null)
            }
        }
    }

    fun register(handlerName: String, handler: Handler) {
        runOnMain {
            messageHandlers[handlerName] = handler
        }
    }

    fun remove(handlerName: String) {
        runOnMain {
            messageHandlers.remove(handlerName)
        }
    }

    fun reset() {
        runOnMain {
            responseCallbacks.clear()
            uniqueId = 0
        }
    }

    fun call(
        handlerName: String,
        data: HashMap<String, Any>? = null,
        callback: Callback? = null
    ) {
        runOnMain {
            val message = HashMap<String, Any?>()
            message["handlerName"] = handlerName
            if (data != null) {
                message["data"] = data
            }
            if (callback != null) {
                uniqueId += 1
                val callbackId = "native_cb_$uniqueId"
                responseCallbacks[callbackId] = callback
                message["callbackId"] = callbackId
            }
            dispatch(message)
        }
    }

    private fun flush(messageString: String?) {
        if (messageString == null) {
            return
        }
        val message = try {
            jsonObjectToMap(JSONObject(messageString))
        } catch (_: Exception) {
            return
        }
        val responseId = message["responseId"] as? String
        if (responseId != null) {
            val callback = responseCallbacks.remove(responseId) ?: return
            callback.call(mapFromAny(message["responseData"]))
            return
        }

        val callbackId = message["callbackId"] as? String
        val callback = if (callbackId != null) {
            Callback { responseData ->
                val response = HashMap<String, Any?>()
                response["responseId"] = callbackId
                response["responseData"] = responseData
                dispatch(response)
            }
        } else {
            Callback { }
        }

        val handlerName = message["handlerName"] as? String
        if (handlerName == null) {
            callback.call(null)
            return
        }
        val handler = messageHandlers[handlerName]
        if (handler == null) {
            callback.call(null)
            return
        }
        handler.handler(mapFromAny(message["data"]), callback)
    }

    private fun dispatch(message: HashMap<String, Any?>) {
        val webView = webViewRef.get()
        if (webView == null) {
            failPendingCallback(message["callbackId"] as? String)
            return
        }
        val json = try {
            mapToJsonObject(message).toString()
        } catch (_: Exception) {
            failPendingCallback(message["callbackId"] as? String)
            return
        }
        val command = "WebViewJavascriptBridge.handleMessageFromNative(${javaScriptStringLiteral(json)});"
        webView.evaluateJavascript(command, null)
    }

    private fun failPendingCallback(callbackId: String?) {
        if (callbackId == null) {
            return
        }
        val callback = responseCallbacks.remove(callbackId) ?: return
        callback.call(null)
    }

    private fun parseConsolePayload(data: String): Pair<String, String> {
        return try {
            val json = JSONObject(data)
            val level = json.optString("level", "log").ifEmpty { "log" }
            val message = json.optString("message", data)
            Pair(level, message)
        } catch (_: Exception) {
            Pair("log", data)
        }
    }

    private fun jsonObjectToMap(jsonObject: JSONObject): HashMap<String, Any> {
        val map = HashMap<String, Any>()
        val keys = jsonObject.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = unwrapJsonValue(jsonObject.get(key)) ?: continue
            map[key] = value
        }
        return map
    }

    private fun jsonArrayToList(jsonArray: JSONArray): ArrayList<Any> {
        val list = ArrayList<Any>()
        for (index in 0 until jsonArray.length()) {
            val value = unwrapJsonValue(jsonArray.get(index)) ?: continue
            list.add(value)
        }
        return list
    }

    private fun unwrapJsonValue(value: Any?): Any? {
        return when (value) {
            null, JSONObject.NULL -> null
            is JSONObject -> jsonObjectToMap(value)
            is JSONArray -> jsonArrayToList(value)
            else -> value
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun mapFromAny(value: Any?): HashMap<String, Any>? {
        return value as? HashMap<String, Any>
    }

    private fun mapToJsonObject(map: Map<*, *>): JSONObject {
        val jsonObject = JSONObject()
        for ((key, value) in map) {
            if (key != null) {
                jsonObject.put(key.toString(), wrapJsonValue(value))
            }
        }
        return jsonObject
    }

    private fun wrapJsonValue(value: Any?): Any {
        return when (value) {
            null -> JSONObject.NULL
            is Map<*, *> -> mapToJsonObject(value)
            is Collection<*> -> {
                val jsonArray = JSONArray()
                for (item in value) {
                    jsonArray.put(wrapJsonValue(item))
                }
                jsonArray
            }
            is Array<*> -> {
                val jsonArray = JSONArray()
                for (item in value) {
                    jsonArray.put(wrapJsonValue(item))
                }
                jsonArray
            }
            is Boolean, is Number, is String -> value
            else -> value.toString()
        }
    }

    private fun javaScriptStringLiteral(string: String): String {
        return JSONObject.quote(string)
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
    }

    private fun readAsset(webView: WebView, fileName: String): String? {
        return try {
            webView.context.assets.open(fileName).bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    companion object {
        private const val NORMAL_PIPE = "normalPipe"
        private const val CONSOLE_PIPE = "consolePipe"
    }
}
