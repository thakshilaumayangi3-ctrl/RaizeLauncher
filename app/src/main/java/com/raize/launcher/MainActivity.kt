package com.raize.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebView
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.Locale

/** ===== ඔයාගේ head unit එකේ radio app එකේ package name එක මෙතන දාන්න ===== */
const val RADIO_PACKAGE = ""   // e.g. "com.syu.radio"  (හිස් නම් app drawer එක open වෙනවා)

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var web: WebView
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var pendingSpeech: String? = null

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        web = WebView(this)
        setContentView(web)
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
        }
        web.setLayerType(View.LAYER_TYPE_HARDWARE, null)
        web.addJavascriptInterface(Bridge(), "Android")
        web.loadUrl("file:///android_asset/index.html")
        tts = TextToSpeech(this, this)
        hideBars()
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) startGps()
        else requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION), 1)
    }

    override fun onRequestPermissionsResult(rc: Int, p: Array<out String>, r: IntArray) {
        if (r.isNotEmpty() && r[0] == PackageManager.PERMISSION_GRANTED) startGps()
    }

    @SuppressLint("MissingPermission")
    private fun startGps() {
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, object : LocationListener {
            override fun onLocationChanged(l: Location) {
                val kmh = Math.round(l.speed * 3.6f)
                val dirs = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
                val d = dirs[(((l.bearing + 22.5f) % 360f) / 45f).toInt()]
                runOnUiThread { web.evaluateJavascript("setSpeed($kmh,'$d')", null) }
            }
            @Deprecated("") override fun onStatusChanged(p: String?, s: Int, e: Bundle?) {}
            override fun onProviderEnabled(p: String) {}
            override fun onProviderDisabled(p: String) {}
        })
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US; ttsReady = true
            pendingSpeech?.let { tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "w") }
        }
    }

    private fun hideBars() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION)
    }
    override fun onResume() { super.onResume(); hideBars() }
    override fun onBackPressed() { /* launcher: back එකෙන් exit වෙන්නේ නෑ */ }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }

    inner class Bridge {
        @JavascriptInterface fun speak(text: String) {
            if (ttsReady) tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "w") else pendingSpeech = text
        }

        @JavascriptInterface fun apps(): String {
            val pm = packageManager
            val q = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val arr = JSONArray()
            pm.queryIntentActivities(q, 0).sortedBy { it.loadLabel(pm).toString().lowercase() }.forEach { ri ->
                if (ri.activityInfo.packageName == packageName) return@forEach
                val d = ri.loadIcon(pm)
                val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
                d.setBounds(0, 0, 96, 96); d.draw(Canvas(bmp))
                val bo = ByteArrayOutputStream(); bmp.compress(Bitmap.CompressFormat.PNG, 100, bo)
                arr.put(JSONObject().put("n", ri.loadLabel(pm).toString())
                    .put("p", ri.activityInfo.packageName)
                    .put("i", Base64.encodeToString(bo.toByteArray(), Base64.NO_WRAP)))
            }
            return arr.toString()
        }

        @JavascriptInterface fun launch(pkg: String) {
            packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it) }
        }

        @JavascriptInterface fun open(name: String) {
            try {
                val i = when (name) {
                    "Navigation" -> packageManager.getLaunchIntentForPackage("com.google.android.apps.maps")
                        ?: Intent(Intent.ACTION_VIEW, android.net.Uri.parse("geo:0,0?q="))
                    "Music" -> Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MUSIC)
                    "Video" -> packageManager.getLaunchIntentForPackage("com.google.android.youtube")
                        ?: Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY)
                    "Phone" -> Intent(Intent.ACTION_DIAL)
                    "Radio" -> if (RADIO_PACKAGE.isNotEmpty()) packageManager.getLaunchIntentForPackage(RADIO_PACKAGE) else null
                    "Connectivity" -> Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
                    "Settings" -> Intent(Settings.ACTION_SETTINGS)
                    else -> null
                }
                i?.let { it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(it) }
            } catch (e: Exception) { /* app නැත්නම් ignore */ }
        }

        @JavascriptInterface fun media(action: String) {
            val code = when (action) {
                "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
                "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
                else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
            }
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, code))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, code))
        }
    }
}
