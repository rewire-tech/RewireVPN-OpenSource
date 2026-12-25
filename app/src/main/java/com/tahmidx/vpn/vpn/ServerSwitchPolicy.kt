package com.tahmidx.vpn.vpn

/** The next safe action for an in-progress server switch. */
internal enum class ServerSwitchAction {
    Wait,
    Clear,
    Disconnect,
    Connect,
}

/**
 * Pure decision table for automatic switching. The caller remains responsible
 * for serializing the actual engine commands through [ServicePhaseMachine].
 */
internal object ServerSwitchPolicy {
    fun decide(
        targetServerId: Long?,
        selectedServerId: Long?,
        profileReady: Boolean,
        activeServerId: Long?,
        busy: Boolean,
        disconnecting: Boolean,
    ): ServerSwitchAction {
        if (targetServerId == null) return ServerSwitchAction.Wait
        if (selectedServerId != targetServerId) return ServerSwitchAction.Wait
        if (!profileReady) return ServerSwitchAction.Wait
        if (disconnecting) return ServerSwitchAction.Wait
        if (busy) {
            return if (activeServerId == targetServerId) {
                ServerSwitchAction.Clear
            } else {
                ServerSwitchAction.Disconnect
            }
        }
        return ServerSwitchAction.Connect
    }
}
