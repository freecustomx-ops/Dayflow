package app.dayflow

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Store {
    fun prefs(c: android.content.Context) = c.getSharedPreferences("dayflow", 0)
    fun today(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
}

class MainActivity : Activity() {
    private lateinit var web: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = 0xFF121417.toInt()
        window.navigationBarColor = 0xFF0F1114.toInt()
        web = WebView(this)
        web.setBackgroundColor(0xFF121417.toInt())
        setContentView(web)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true          // localStorage keeps your data
            mediaPlaybackRequiresUserGesture = false
            allowFileAccess = true
        }
        web.webChromeClient = WebChromeClient()
        web.addJavascriptInterface(Bridge(), "Native")
        web.loadUrl("file:///android_asset/index.html")

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
    }

    override fun onResume() {
        super.onResume()
        // pick up water added from the home-screen widget
        if (::web.isInitialized) web.evaluateJavascript("window.__resume&&window.__resume()", null)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (web.canGoBack()) web.goBack() else super.onBackPressed()
    }

    inner class Bridge {
        /** Called by the web app on every save: widget data + upcoming alarm/reminder events. */
        @JavascriptInterface
        fun sync(json: String) {
            Store.prefs(this@MainActivity).edit().putString("data", json).apply()
            AlarmScheduler.schedule(this@MainActivity, json)
            DayflowWidget.refresh(this@MainActivity)
        }

        /** Millilitres tapped on the widget since the app last looked. */
        @JavascriptInterface
        fun takeWaterDelta(): Int {
            val p = Store.prefs(this@MainActivity)
            val d = if (p.getString("deltaDate", "") == Store.today()) p.getInt("delta", 0) else 0
            p.edit().putInt("delta", 0).apply()
            return d
        }
    }
}
