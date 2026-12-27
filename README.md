![](Resource/SDBridgeKotlin.png)
![language](https://img.shields.io/badge/Language-Kotlin-green)
![language](https://img.shields.io/badge/support-Javascript/Async/Await-green)
![language](https://img.shields.io/badge/support-Jitpack-green)
![language](https://img.shields.io/badge/support-bilibili_video-green)


[SDBridgeJava](https://github.com/SDBridge/SDBridgeJava) is [here](https://github.com/SDBridge/SDBridgeJava).

If your h5 partner confused about how to deal with iOS and Android.
[This Demo maybe help](https://github.com/SDBridge/TypeScriptDemo).

最常见的问题.
WebViewJavascriptBridge is not defined 的处理方案.

是js或者ts在使用的时候，WebViewJavascriptBridge对象还没有挂载到window上 ，让js或者ts自己挂载!!!

[具体的js或者ts如何做可以看这个视频](https://www.bilibili.com/video/BV1534y1E7P6?spm_id_from=333.337.search-card.all.click).

[视频接入教程和常见问题都在这里（遇到问题一定要看哦😯 ）](https://search.bilibili.com/all?vt=53806197&keyword=SDBridgeKotlin&from_source=webtop_search&spm_id_from=333.788).

[YouTube video is here](https://www.youtube.com/channel/UCejg0KqpAvoEem4v5y1QbpA/videos).

## JitPack.io

I strongly recommend https://jitpack.io
```groovy
repositories {
    ...
    maven { url 'https://jitpack.io' }
}
dependencies {
    implementation 'com.github.SDBridge:SDBridgeKotlin:1.0.5'
}
```

## Usage

Keep a strong reference to the bridge, create it **before** loading the page, and inject the bridge script in `onPageStarted`.

```kotlin
class MainActivity : AppCompatActivity() {
    private var webView: WebView? = null
    private var bridge: WebViewJavascriptBridge? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        setupBridge()
        loadDemoPage()
    }

    private fun setupBridge() {
        val webView = findViewById<WebView>(R.id.webView)
        this.webView = webView

        val hookConsole = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val bridge = WebViewJavascriptBridge(webView, isHookConsole = hookConsole)
        this.bridge = bridge

        // Native receives JS console.log / info / warn / error.
        // `level` is "log", "info", "warn" or "error".
        bridge.consolePipe = ConsolePipe { level, message ->
            println("[$level] $message")
        }

        // JS calls this handler through bridge.callHandler(...)
        bridge.register("DeviceLoadJavascriptSuccess") { _, callback ->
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

    private fun loadDemoPage() {
        webView?.loadUrl("file:///android_asset/Demo.html")
    }

    override fun onDestroy() {
        bridge?.reset()
        super.onDestroy()
    }
}
```

### Native calls JavaScript

`call(handlerName, data, callback)` works for both sync and async JS handlers. The callback is invoked when JS calls `responseCallback`.

```kotlin
val data = hashMapOf<String, Any>("AndroidKey" to "AndroidValue")

bridge?.call("GetToken", data) { responseData ->
    println(responseData)
}

bridge?.call("AsyncCall", data) { responseData ->
    println(responseData)
}
```

### JavaScript

Call `injectJavascript()` after the page starts. Then use `window.WebViewJavascriptBridge`.

```javascript
const bridge = window.WebViewJavascriptBridge;

bridge.callHandler("DeviceLoadJavascriptSuccess", { key: "JSValue" }, function (response) {
    if (response.result === "Android") {
        console.log("Javascript was loaded by Android.");
    }
});

bridge.registerHandler("GetToken", function (data, responseCallback) {
    console.log(data);
    responseCallback({ token: "I am javascript's token" });
});

bridge.registerHandler("AsyncCall", function (data, responseCallback) {
    console.log(data);
    (async () => {
        const result = await Promise.resolve("Javascript async/await callback Ok");
        responseCallback({ token: result });
    })();
});
```

### Notes

- `isHookConsole` defaults to `true`. Set it to `false` if you do not need JS logs on native.
- Create the bridge before `loadUrl`, otherwise `JavascriptInterface` will miss the current page.
- Call `injectJavascript()` in `WebViewClient.onPageStarted`. Android does not inject the script automatically.
- If JS reports `WebViewJavascriptBridge is not defined`, wait until the bridge object is mounted, or inject again after `onPageStarted`.
- For local HTML with extra JS files, you may need to allow file URL access on `WebView`.
- Call `bridge.reset()` when you need to clear pending callbacks, for example before loading a new page that should start clean.

# History version update ?
[v1.0.1](https://github.com/SDBridge/SDBridgeKotlin)

1.Kotlin can get console.log [Multi parameter](https://github.com/SDBridge/SDBridgeKotlin/blob/main/SDBridgeKotlin/src/main/assets/hookConsole.js#L33).

[v1.0.2](https://github.com/SDBridge/SDBridgeKotlin)

1.Optimized coding.

[v1.0.3](https://github.com/SDBridge/SDBridgeKotlin)

1.Optimized coding.

[v1.0.5](https://github.com/SDBridge/SDBridgeKotlin)

1. Fix JitPack publishing.
2. Update Gradle and Kotlin for current Android builds.

## License

SDBridgeSwift is released under the MIT license. [See LICENSE](https://github.com/SDBridge/SDBridgeKotlin/blob/main/LICENSE) for details.
