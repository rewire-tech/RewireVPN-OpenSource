package com.tahmidx.vpn.vpn

/**
 * Bounded reconnect policy for the native engine.
 *
 * The OpenVPN core retries forever (`resolv-retry infinite`) and reports every
 * attempt as a `RECONNECTING` event. Retry pacing varies widely: a failed
 * socket creation cycles in ~2 s while a handshake timeout takes ~40 s. The
 * budget therefore bounds the **time window** (default 120 s) and keeps a high
 * attempt ceiling only as a runaway guard, so a transient outage is not cut
 * short and a dead network still ends in an actionable error.
 *
 * A successful `CONNECTED` resets the budget, so an established session that
 * later drops gets a fresh window.
 *
 * Kept free of Android types so it is unit testable.
 */
internal class ReconnectBudget(
    private val maxDurationMillis: Long = DEFAULT_MAX_DURATION_MS,
    private val maxAttempts: Int = DEFAULT_MAX_ATTEMPTS,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private var attempts = 0
    private var startedAt: Long? = null

    val attemptCount: Int
        get() = attempts

    fun reset() {
        attempts = 0
        startedAt = null
    }

    /**
     * Records a core reconnect attempt and returns true while another attempt
     * is still allowed by the time window and attempt ceiling.
     */
    fun onReconnectAttempt(): Boolean {
        val start = startedAt ?: clock().also { startedAt = it }
        attempts++
        if (attempts > maxAttempts) return false
        return clock() - start < maxDurationMillis
    }

    companion object {
        const val DEFAULT_MAX_DURATION_MS = 120_000L
        const val DEFAULT_MAX_ATTEMPTS = 100
    }
}
