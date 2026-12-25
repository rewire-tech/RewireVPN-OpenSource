package com.tahmidx.vpn.vpn

/**
 * Serialized command gate for [TahmidxVpnService].
 *
 * Android delivers start commands on the main thread while engine events arrive
 * on the native worker thread. This machine makes the allowed transitions
 * explicit so repeated taps, a connect racing a teardown, or a late engine
 * event cannot start a second session or tear one down twice.
 *
 * Kept free of Android types so it is unit testable.
 */
internal enum class ServicePhase {
    Idle,
    Connecting,
    Connected,
    Disconnecting,
}

internal class ServicePhaseMachine {
    @Volatile
    var phase: ServicePhase = ServicePhase.Idle
        private set

    /** Returns true when a new connect may start. */
    @Synchronized
    fun requestConnect(): Boolean {
        if (phase != ServicePhase.Idle) return false
        phase = ServicePhase.Connecting
        return true
    }

    /** Returns true when the current session should be torn down. */
    @Synchronized
    fun requestDisconnect(): Boolean {
        if (phase != ServicePhase.Connecting && phase != ServicePhase.Connected) return false
        phase = ServicePhase.Disconnecting
        return true
    }

    /** Engine reported a real tunnel; only meaningful while connecting. */
    @Synchronized
    fun onConnected() {
        if (phase == ServicePhase.Connecting) phase = ServicePhase.Connected
    }

    /** Session ended, failed or was abandoned; the service is reusable. */
    @Synchronized
    fun onFinished() {
        phase = ServicePhase.Idle
    }
}
