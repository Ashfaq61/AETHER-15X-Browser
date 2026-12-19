package com.aether.browser15x

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var vpnStatus: TextView
    private var wireGuardConfig: String? = null
    private var wireGuard: WireGuardController? = null

    companion object {
        private const val REQUEST_CONFIG = 7401
        private const val REQUEST_VPN_PERMISSION = 7402
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        wireGuard = WireGuardController(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 20)
        }
        root.addView(TextView(this).apply {
            text = "AETHER 15X Browser"
            textSize = 25f
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 18)
        })
        root.addView(TextView(this).apply {
            text = "Choose how many independent browser tabs to launch (1–15)."
        })
        val count = Spinner(this)
        count.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, (1..15).map { "$it tabs" })
        root.addView(count)
        root.addView(Button(this).apply {
            text = "OPEN TABS"
            setOnClickListener {
                val n = count.selectedItemPosition + 1
                for (i in 1..n) {
                    val c = Class.forName("com.aether.browser15x.TabActivity$i")
                    startActivity(Intent(this@MainActivity, c).putExtra("tab_no", i))
                }
            }
        })

        root.addView(TextView(this).apply {
            text = "BUILT-IN VPN"
            textSize = 19f
            setPadding(0, 24, 0, 8)
        })
        root.addView(TextView(this).apply {
            text = "WireGuard VPN — import your own .conf file. The configuration stays in app memory and is not uploaded."
            textSize = 13f
        })
        root.addView(Button(this).apply {
            text = "IMPORT WIREGUARD .CONF"
            setOnClickListener {
                val pick = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(pick, REQUEST_CONFIG)
            }
        })
        root.addView(Button(this).apply {
            text = "CONNECT WIREGUARD"
            setOnClickListener { requestVpnPermissionOrConnect() }
        })
        root.addView(Button(this).apply {
            text = "DISCONNECT VPN"
            setOnClickListener { disconnectWireGuard() }
        })
        vpnStatus = TextView(this).apply {
            text = "WireGuard: configuration not imported"
            textSize = 13f
            setPadding(0, 8, 0, 8)
        }
        root.addView(vpnStatus)

        root.addView(TextView(this).apply {
            text = "VPN Gate (OpenVPN): free volunteer relays are available, but the embedded OpenVPN engine is not included in this build yet. WireGuard .conf files cannot connect to OpenVPN relays."
            textSize = 12f
            setPadding(0, 12, 0, 0)
        })
        root.addView(Button(this).apply {
            text = "VIEW VPN GATE SERVERS"
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.vpngate.net/en/")))
            }
        })
        root.addView(TextView(this).apply {
            text = "Safety: free public VPN relays may be monitored, unstable, or unsafe. Do not use them for banking, passwords, email, or private accounts. A VPN server/configuration is required; this app does not provide a VPN server."
            setPadding(0, 18, 0, 0)
            textSize = 12f
        })
        setContentView(ScrollView(this).apply { addView(root) })
    }

    private fun requestVpnPermissionOrConnect() {
        if (wireGuardConfig.isNullOrBlank()) {
            vpnStatus.text = "Import a valid WireGuard .conf file first."
            return
        }
        val permissionIntent = VpnService.prepare(this)
        if (permissionIntent != null) {
            startActivityForResult(permissionIntent, REQUEST_VPN_PERMISSION)
        } else {
            connectWireGuard()
        }
    }

    private fun connectWireGuard() {
        val config = wireGuardConfig ?: return
        vpnStatus.text = "WireGuard: connecting…"
        worker.execute {
            try {
                val state = wireGuard?.connect(config)
                runOnUiThread { vpnStatus.text = "WireGuard: $state" }
            } catch (e: Exception) {
                runOnUiThread {
                    vpnStatus.text = "WireGuard connection failed: ${e.message ?: "check config and server"}"
                }
            }
        }
    }

    private fun disconnectWireGuard() {
        vpnStatus.text = "WireGuard: disconnecting…"
        worker.execute {
            try {
                val state = wireGuard?.disconnect()
                runOnUiThread { vpnStatus.text = "WireGuard: $state" }
            } catch (e: Exception) {
                runOnUiThread { vpnStatus.text = "Disconnect failed: ${e.message ?: "unknown error"}" }
            }
        }
    }

    @Deprecated("Deprecated in Android API; retained for compatibility with this lightweight Activity")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_CONFIG && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                val text = contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                if (text.isNullOrBlank()) {
                    vpnStatus.text = "Selected config is empty."
                } else {
                    wireGuardConfig = text
                    vpnStatus.text = "WireGuard config imported in memory. Ready to connect."
                }
            } catch (e: Exception) {
                vpnStatus.text = "Could not read config: ${e.message ?: "file error"}"
            }
        } else if (requestCode == REQUEST_VPN_PERMISSION) {
            if (resultCode == RESULT_OK) connectWireGuard()
            else vpnStatus.text = "VPN permission was not granted."
        }
    }

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
