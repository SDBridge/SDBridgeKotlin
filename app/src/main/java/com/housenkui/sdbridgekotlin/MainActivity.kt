package com.housenkui.sdbridgekotlin

import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private var webView: WebView? = null
    private var bridge: WebViewJavascriptBridge? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setupBridge()
        setupButtons()
        loadDemoPage()
    }

    private fun setupBridge() {
        val webView = findViewById<WebView>(R.id.webView)
        this.webView = webView

        val hookConsole = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val bridge = WebViewJavascriptBridge(webView, isHookConsole = hookConsole)
        this.bridge = bridge

        bridge.consolePipe = ConsolePipe { level, message ->
            Log.d(TAG, "[$level] $message")
        }

        bridge.register("DeviceLoadJavascriptSuccess") { data, callback ->
            Log.d(TAG, "JS called DeviceLoadJavascriptSuccess: $data")
            val result = HashMap<String, Any>()
            result["result"] = "Android"
            callback.call(result)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                bridge.injectJavascript()
            }
        }
    }

    private fun setupButtons() {
        findViewById<Button>(R.id.buttonSync).setOnClickListener {
            val data = hashMapOf<String, Any>("AndroidKey00" to "AndroidValue00")
            bridge?.call("GetToken", data) { responseData ->
                Log.d(TAG, "GetToken response: $responseData")
            }
        }
        findViewById<Button>(R.id.buttonAsync).setOnClickListener {
            val data = hashMapOf<String, Any>("AndroidKey01" to "AndroidValue01")
            bridge?.call("AsyncCall", data) { responseData ->
                Log.d(TAG, "AsyncCall response: $responseData")
            }
        }
    }

    private fun loadDemoPage() {
        webView?.loadUrl("file:///android_asset/Demo.html")
    }

    override fun onDestroy() {
        bridge?.reset()
        webView?.apply {
            stopLoading()
            webViewClient = WebViewClient()
            destroy()
        }
        bridge = null
        webView = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "SDBridgeKotlin"
    }
}
