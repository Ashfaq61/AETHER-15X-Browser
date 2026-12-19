package com.aether.browser15x

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.content.*
import android.view.View
import android.view.ViewGroup
import android.webkit.*
import android.widget.*
import android.app.AlertDialog
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.net.*
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledFuture

abstract class BaseTabActivity : Activity() {
    private var browser: WebView? = null
    private var tabNo = 1
    private lateinit var status: TextView
    private lateinit var address: EditText
    private lateinit var webContainer: FrameLayout
    private val worker = Executors.newSingleThreadScheduledExecutor()
    @Volatile private var activeProxy: ProxyEndpoint? = null
    @Volatile private var expectedExitIp: String? = null
    @Volatile private var browsingUnlocked = false
    private var watchdog: ScheduledFuture<*>? = null
    private var proxyCheckSeconds = 25L
    private var scrollStepPx = 400
    private val autoHandler = Handler(Looper.getMainLooper())
    private var autoScrollTask: Runnable? = null
    private var autoRefreshTask: Runnable? = null

    private data class ProxyEndpoint(val host: String, val port: Int, val exitIp: String, val country: String)

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { findAndSetProxy() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tabNo = intent.getIntExtra("tab_no", 1)
        WebView.setDataDirectorySuffix("aether_tab_" + tabNo)
        ContextCompat.registerReceiver(this, refreshReceiver, IntentFilter("com.aether.browser15x.REFRESH_ALL"), ContextCompat.RECEIVER_NOT_EXPORTED)

        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(8,8,8,8) }
        status = TextView(this).apply { text = "Tab " + tabNo + " • Proxy lock: waiting"; textSize = 13f }
        root.addView(status)
        address = EditText(this).apply { hint = "Enter website address"; setSingleLine(true); setText("https://example.com") }
        root.addView(address)
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        controls.addView(Button(this).apply {
            text = "GO"
            setOnClickListener {
                if (!browsingUnlocked || browser == null) {
                    status.text = "Tab " + tabNo + " • BLOCKED: proxy not verified"
                } else {
                    var url = address.text.toString().trim()
                    if (!url.startsWith("http://") && !url.startsWith("https://")) url = "https://" + url
                    browser?.loadUrl(url)
                }
            }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        controls.addView(Button(this).apply {
            text = "REFRESH ALL"
            setOnClickListener { sendBroadcast(Intent("com.aether.browser15x.REFRESH_ALL").setPackage(packageName)) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        controls.addView(Button(this).apply {
            text = "SETTINGS"
            setOnClickListener { showSettings() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(controls)
        val scrollControls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        scrollControls.addView(Button(this).apply {
            text = "SCROLL UP"
            setOnClickListener { browser?.scrollBy(0, -scrollStepPx) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        scrollControls.addView(Button(this).apply {
            text = "SCROLL DOWN"
            setOnClickListener { browser?.scrollBy(0, scrollStepPx) }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        root.addView(scrollControls)
        webContainer = FrameLayout(this)
        root.addView(webContainer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) {
            status.text = "Tab " + tabNo + " • BLOCKED: proxy override unsupported"
        } else {
            findAndSetProxy()
        }
    }

    private fun showSettings() {
        val prefs = getSharedPreferences("browser_settings", MODE_PRIVATE)
        val intervalInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(prefs.getLong("proxy_check_seconds", proxyCheckSeconds).toString())
            hint = "10–120 seconds"
        }
        val scrollInput = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("scroll_step_px", scrollStepPx).toString())
            hint = "50–2000 pixels"
        }
        val autoScrollEnabled = CheckBox(this).apply {
            text = "Enable automatic scrolling"
            isChecked = prefs.getBoolean("auto_scroll_enabled", false)
        }
        val autoScrollInterval = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("auto_scroll_interval_seconds", 30).toString())
            hint = "5–3600 seconds"
        }
        val autoRefreshEnabled = CheckBox(this).apply {
            text = "Enable automatic page refresh"
            isChecked = prefs.getBoolean("auto_refresh_enabled", false)
        }
        val autoRefreshInterval = EditText(this).apply {
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
            setText(prefs.getInt("auto_refresh_interval_minutes", 5).toString())
            hint = "1–1440 minutes"
        }
        val tabCount = Spinner(this).apply {
            adapter = ArrayAdapter(this@BaseTabActivity, android.R.layout.simple_spinner_dropdown_item, (1..15).map { "$it tabs" })
            setSelection((prefs.getInt("tab_count", 1) - 1).coerceIn(0, 14))
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 12, 32, 0)
            addView(TextView(this@BaseTabActivity).apply { text = "Proxy recheck interval (10–120 seconds)" })
            addView(intervalInput)
            addView(TextView(this@BaseTabActivity).apply { text = "Manual scroll step (50–2000 pixels)" })
            addView(scrollInput)
            addView(autoScrollEnabled)
            addView(TextView(this@BaseTabActivity).apply { text = "Auto-scroll interval (seconds)" })
            addView(autoScrollInterval)
            addView(autoRefreshEnabled)
            addView(TextView(this@BaseTabActivity).apply { text = "Auto-refresh interval (minutes)" })
            addView(autoRefreshInterval)
            addView(TextView(this@BaseTabActivity).apply { text = "Tabs to open from this screen" })
            addView(tabCount)
        }
        AlertDialog.Builder(this)
            .setTitle("AETHER Browser Settings")
            .setView(panel)
            .setPositiveButton("SAVE") { _, _ ->
                val interval = intervalInput.text.toString().toLongOrNull()
                val step = scrollInput.text.toString().toIntOrNull()
                val scrollEvery = autoScrollInterval.text.toString().toIntOrNull()
                val refreshEvery = autoRefreshInterval.text.toString().toIntOrNull()
                if (interval == null || interval !in 10..120 || step == null || step !in 50..2000 ||
                    scrollEvery == null || scrollEvery !in 5..3600 ||
                    refreshEvery == null || refreshEvery !in 1..1440) {
                    Toast.makeText(this, "Check proxy, scroll and refresh intervals", Toast.LENGTH_LONG).show()
                } else {
                    proxyCheckSeconds = interval
                    scrollStepPx = step
                    prefs.edit().putLong("proxy_check_seconds", interval)
                        .putInt("scroll_step_px", step)
                        .putBoolean("auto_scroll_enabled", autoScrollEnabled.isChecked)
                        .putInt("auto_scroll_interval_seconds", scrollEvery)
                        .putBoolean("auto_refresh_enabled", autoRefreshEnabled.isChecked)
                        .putInt("auto_refresh_interval_minutes", refreshEvery)
                        .putInt("tab_count", tabCount.selectedItemPosition + 1).apply()
                    configureAutoActions()
                    Toast.makeText(this, "Settings saved", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("CANCEL", null)
            .setNeutralButton("OPEN TABS") { _, _ ->
                val count = tabCount.selectedItemPosition + 1
                for (i in 1..count) {
                    val cls = Class.forName("com.aether.browser15x.TabActivity$i")
                    startActivity(Intent(this, cls).putExtra("tab_no", i))
                }
            }
            .show()
    }

    private fun findAndSetProxy() {
        browsingUnlocked = false
        val prefs = getSharedPreferences("browser_settings", MODE_PRIVATE)
        proxyCheckSeconds = prefs.getLong("proxy_check_seconds", 25L).coerceIn(10L, 120L)
        scrollStepPx = prefs.getInt("scroll_step_px", 400).coerceIn(50, 2000)
        watchdog?.cancel(true)
        runOnUiThread {
            browser?.stopLoading()
            browser?.loadUrl("about:blank")
            browser?.visibility = View.GONE
            status.text = "Tab " + tabNo + " • Locked; verifying European proxy…"
        }
        worker.execute {
            try {
                val sources = listOf(
                    "https://cdn.jsdelivr.net/gh/proxifly/free-proxy-list@main/proxies/protocols/http/data.txt",
                    "https://cdn.jsdelivr.net/gh/proxifly/free-proxy-list@main/proxies/protocols/https/data.txt"
                )
                val regex = Regex("^(?:https?://)?([0-9.]+):(\\d+)$")
                val pool = sources.flatMap { source ->
                    try {
                        URL(source).openConnection().apply {
                            connectTimeout = 7000
                            readTimeout = 7000
                        }.getInputStream().bufferedReader().useLines { lines ->
                            lines.mapNotNull { line ->
                                val match = regex.matchEntire(line.trim())
                                val host = match?.groupValues?.get(1)
                                val port = match?.groupValues?.get(2)?.toIntOrNull()
                                if (host != null && port != null && port in 1..65535) Pair(host, port) else null
                            }.toList()
                        }
                    } catch (_: Exception) { emptyList() }
                }.distinct().shuffled()

                val european = setOf("AT","BE","BG","HR","CY","CZ","DK","EE","FI","FR","DE","GR","HU","IE","IT","LV","LT","LU","MT","NL","PL","PT","RO","SK","SI","ES","SE","IS","NO","CH","GB","AL","AD","BA","BY","FO","GI","XK","LI","MC","MD","ME","MK","RU","SM","RS","TR","UA","VA")
                var selected: ProxyEndpoint? = null
                for ((host, port) in pool.take(120)) {
                    try {
                        val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(host, port))
                        val conn = URL("https://ipwho.is/?fields=success,ip,country,country_code")
                            .openConnection(proxy) as HttpURLConnection
                        conn.connectTimeout = 3500
                        conn.readTimeout = 3500
                        val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                        conn.disconnect()
                        val ip = json.optString("ip")
                        val code = json.optString("country_code")
                        val country = json.optString("country")
                        if (json.optBoolean("success") && ip.isNotBlank() && code in european) {
                            selected = ProxyEndpoint(host, port, ip, country)
                            break
                        }
                    } catch (_: Exception) { }
                }

                if (selected == null) {
                    runOnUiThread { lockBrowser("No verified European proxy; browsing remains blocked") }
                    return@execute
                }

                val endpoint = selected
                val config = ProxyConfig.Builder().addProxyRule(endpoint.host + ":" + endpoint.port).build()
                ProxyController.getInstance().setProxyOverride(config, mainExecutor) {
                    activeProxy = endpoint
                    expectedExitIp = endpoint.exitIp
                    runOnUiThread {
                        createBrowserIfNeeded()
                        browsingUnlocked = true
                        browser?.visibility = View.VISIBLE
                        status.text = "Tab " + tabNo + " • CONNECTED • " + endpoint.country + " • " + endpoint.exitIp
                        browser?.loadUrl("https://ipwho.is/")
                        startProxyWatchdog()
                        configureAutoActions()
                    }
                }
            } catch (_: Exception) {
                runOnUiThread { lockBrowser("Proxy check failed; direct browsing is disabled") }
            }
        }
    }

    private fun createBrowserIfNeeded() {
        if (browser != null) return
        browser = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (browsingUnlocked) status.text = "Tab " + tabNo + " • " + (activeProxy?.country ?: "") + " • " + (url ?: "")
                }
                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                    browsingUnlocked = false
                    lockBrowser("WebView process stopped; reconnect proxy")
                    return true
                }
            }
        }
        webContainer.addView(browser, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
        ))
    }

    private fun configureAutoActions() {
        autoScrollTask?.let { autoHandler.removeCallbacks(it) }
        autoRefreshTask?.let { autoHandler.removeCallbacks(it) }
        autoScrollTask = null
        autoRefreshTask = null
        val prefs = getSharedPreferences("browser_settings", MODE_PRIVATE)
        if (prefs.getBoolean("auto_scroll_enabled", false)) {
            val delay = prefs.getInt("auto_scroll_interval_seconds", 30).coerceIn(5, 3600) * 1000L
            val task = object : Runnable {
                override fun run() {
                    if (browsingUnlocked && browser?.visibility == View.VISIBLE) browser?.scrollBy(0, scrollStepPx)
                    autoHandler.postDelayed(this, delay)
                }
            }
            autoScrollTask = task
            autoHandler.postDelayed(task, delay)
        }
        if (prefs.getBoolean("auto_refresh_enabled", false)) {
            val delay = prefs.getInt("auto_refresh_interval_minutes", 5).coerceIn(1, 1440) * 60_000L
            val task = object : Runnable {
                override fun run() {
                    val current = browser?.url
                    if (browsingUnlocked && browser?.visibility == View.VISIBLE &&
                        !current.isNullOrBlank() && current != "about:blank") browser?.reload()
                    autoHandler.postDelayed(this, delay)
                }
            }
            autoRefreshTask = task
            autoHandler.postDelayed(task, delay)
        }
    }

    private fun startProxyWatchdog() {
        watchdog?.cancel(true)
        watchdog = worker.scheduleAtFixedRate({
            val endpoint = activeProxy ?: return@scheduleAtFixedRate
            try {
                val proxy = Proxy(Proxy.Type.HTTP, InetSocketAddress(endpoint.host, endpoint.port))
                val conn = URL("https://ipwho.is/?fields=success,ip,country_code").openConnection(proxy) as HttpURLConnection
                conn.connectTimeout = 4000
                conn.readTimeout = 4000
                val json = JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                conn.disconnect()
                if (!json.optBoolean("success") ||
                    json.optString("ip") != expectedExitIp ||
                    json.optString("country_code") !in setOf("AT","BE","BG","HR","CY","CZ","DK","EE","FI","FR","DE","GR","HU","IE","IT","LV","LT","LU","MT","NL","PL","PT","RO","SK","SI","ES","SE","IS","NO","CH","GB","AL","AD","BA","BY","FO","GI","XK","LI","MC","MD","ME","MK","RU","SM","RS","TR","UA","VA")) {
                    runOnUiThread { lockBrowser("Proxy route changed; browsing paused") }
                }
            } catch (_: Exception) {
                runOnUiThread { lockBrowser("Proxy disconnected; browsing paused, no direct fallback") }
            }
        }, proxyCheckSeconds, proxyCheckSeconds, TimeUnit.SECONDS)
    }

    private fun lockBrowser(message: String) {
        browsingUnlocked = false
        browser?.stopLoading()
        browser?.loadUrl("about:blank")
        browser?.visibility = View.GONE
        status.text = "Tab " + tabNo + " • BLOCKED • " + message
    }

    override fun onDestroy() {
        try { unregisterReceiver(refreshReceiver) } catch (_: Exception) {}
        browsingUnlocked = false
        watchdog?.cancel(true)
        autoScrollTask?.let { autoHandler.removeCallbacks(it) }
        autoRefreshTask?.let { autoHandler.removeCallbacks(it) }
        browser?.stopLoading()
        browser?.destroy()
        worker.shutdownNow()
        super.onDestroy()
    }
}

class TabActivity1 : BaseTabActivity()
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
