package com.aether.browser15x

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.ByteArrayInputStream

/**
 * Embedded WireGuard userspace tunnel controller.
 * Configuration text is held in memory only; private keys are not persisted by this class.
 */
class WireGuardController(context: Context) {
    private val backend = GoBackend(context.applicationContext)
    private val tunnel = object : Tunnel {
        override fun getName(): String = "AETHER15X"
        override fun onStateChange(newState: Tunnel.State) = Unit
    }

    @Synchronized
    fun connect(configText: String): Tunnel.State {
        require(configText.isNotBlank()) { "WireGuard configuration is empty" }
        val config = Config.parse(ByteArrayInputStream(configText.toByteArray(Charsets.UTF_8)))
        return backend.setState(tunnel, Tunnel.State.UP, config)
    }

    @Synchronized
    fun disconnect(): Tunnel.State = backend.setState(tunnel, Tunnel.State.DOWN, null)

    fun state(): Tunnel.State = backend.getState(tunnel)
}
