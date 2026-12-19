package com.aether.browser15x

import android.app.Activity
import android.os.Bundle
import android.content.*
import android.view.ViewGroup
import android.webkit.*
import android.widget.*
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import java.net.URL
import java.net.HttpURLConnection
import java.util.concurrent.Executors

abstract class BaseTabActivity : Activity() {
 private var browser: WebView? = null
 private var tabNo = 1
 private lateinit var status: TextView
 private val worker = Executors.newSingleThreadExecutor()
 private val refreshReceiver = object : BroadcastReceiver() {
  override fun onReceive(context: Context?, intent: Intent?) { findAndSetProxy() }
 }

 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  tabNo = intent.getIntExtra("tab_no", 1)
  val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(8,8,8,8) }
  status = TextView(this).apply { text = "Tab " + tabNo + " • Checking proxy support…"; textSize = 13f }
  root.addView(status)
  val address = EditText(this).apply { hint = "Enter website address"; setSingleLine(true); setText("https://example.com") }
  root.addView(address)
  val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
  controls.addView(Button(this).apply { text = "GO"; setOnClickListener {
   var url = address.text.toString().trim()
   if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://" + url
   browser?.loadUrl(url)
  } }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
  controls.addView(Button(this).apply { text = "REFRESH ALL IPs"; setOnClickListener {
   sendBroadcast(Intent("com.aether.browser15x.REFRESH_ALL").setPackage(packageName))
  } }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
  root.addView(controls)
  browser = WebView(this).apply {
   settings.javaScriptEnabled = true
   settings.domStorageEnabled = true
   webViewClient = object : WebViewClient() {
    override fun onPageFinished(view: WebView?, url: String?) {
     status.text = "Tab " + tabNo + " • " + (url ?: "")
    }
   }
  }
  root.addView(browser, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
  setContentView(root)
  if (WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) findAndSetProxy()
  else status.text = "Tab " + tabNo + " • Proxy override unsupported on this WebView"
  browser?.loadUrl("https://example.com")
 }

 override fun onStart() {
  super.onStart()
  registerReceiver(refreshReceiver, IntentFilter("com.aether.browser15x.REFRESH_ALL"), RECEIVER_NOT_EXPORTED)
 }

 override fun onStop() {
  try { unregisterReceiver(refreshReceiver) } catch (_: Exception) {}
  super.onStop()
 }

 private fun findAndSetProxy() {
  if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
  runOnUiThread { status.text = "Tab " + tabNo + " • Finding European proxy…" }
  worker.execute {
   try {
    val sources = listOf(
     "https://raw.githubusercontent.com/Proxifly/free-proxy-list/main/proxies/protocols/http/data.txt",
     "https://raw.githubusercontent.com/Proxifly/free-proxy-list/main/proxies/protocols/https/data.txt"
    )
    val regex = Regex("^(?:https?://)?([0-9.]+):(\\d+)$")
    val pool = sources.flatMap { source ->
     try {
      URL(source).readText().lineSequence().mapNotNull { line ->
       val match = regex.matchEntire(line.trim())
       val ip = match?.groupValues?.get(1)
       val port = match?.groupValues?.get(2)?.toIntOrNull()
       if (ip != null && port != null && port in 1..65535) Pair(ip,port) else null
      }.toList()
     } catch (_: Exception) { emptyList() }
    }.distinct().shuffled()

    val european = setOf("AT","BE","BG","HR","CY","CZ","DK","EE","FI","FR","DE","GR","HU","IE","IT","LV","LT","LU","MT","NL","PL","PT","RO","SK","SI","ES","SE","IS","NO","CH","GB","AL","AD","BA","BY","FO","GI","XK","LI","MC","MD","ME","MK","RU","SM","RS","TR","UA","VA")
    var chosen: Pair<String,Int>? = null
    var country = ""
    for (candidate in pool.take(70)) {
     try {
      val conn = URL("https://ipwho.is/" + candidate.first + "?fields=success,country,country_code").openConnection() as HttpURLConnection
      conn.connectTimeout = 2500
      conn.readTimeout = 2500
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      conn.disconnect()
      val code = Regex("\\"country_code\\"\\\\s*:\\\\s*\\"([A-Z]{2})\\"").find(body)?.groupValues?.get(1)
      val name = Regex("\"country\"\\s*:\\s*\"([^\"]+)\"").find(body)?.groupValues?.get(1) ?: ""
      if (body.contains("\\"success\\":true") && code != null && code in european) {
       chosen = candidate
       country = name
       break
      }
     } catch (_: Exception) {}
    }
    if (chosen == null) {
     runOnUiThread { status.text = "Tab " + tabNo + " • No European proxy found; tap Refresh All" }
     return@execute
    }
    val endpoint = chosen
    val region = country
    val config = ProxyConfig.Builder().addProxyRule(endpoint.first + ":" + endpoint.second).build()
    ProxyController.getInstance().setProxyOverride(config, mainExecutor) {
     runOnUiThread {
      status.text = "Tab " + tabNo + " • Candidate: " + endpoint.first + " • " + region
      browser?.reload()
     }
    }
   } catch (_: Exception) {
    runOnUiThread { status.text = "Tab " + tabNo + " • Proxy source unavailable" }
   }
  }
 }

 override fun onDestroy() {
  browser?.destroy()
  worker.shutdownNow()
  super.onDestroy()
 }
}

class TabActivity : BaseTabActivity()
class TabActivity2 : BaseTabActivity()
class TabActivity3 : BaseTabActivity()
class TabActivity4 : BaseTabActivity()
class TabActivity5 : BaseTabActivity()
class TabActivity6 : BaseTabActivity()
class TabActivity7 : BaseTabActivity()
class TabActivity8 : BaseTabActivity()
class TabActivity9 : BaseTabActivity()
class TabActivity10 : BaseTabActivity()
class TabActivity11 : BaseTabActivity()
class TabActivity12 : BaseTabActivity()
class TabActivity13 : BaseTabActivity()
class TabActivity14 : BaseTabActivity()
class TabActivity15 : BaseTabActivity()
