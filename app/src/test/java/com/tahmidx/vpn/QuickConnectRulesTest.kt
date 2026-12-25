package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.QuickConnectRules
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Quick Settings may only connect silently when consent and selection are ready. */
class QuickConnectRulesTest {
    @Test
    fun `a returning user with consent and automatic selection connects silently`() {
        assertTrue(
            QuickConnectRules.canConnectSilently(
                consentGranted = true,
                selectionReady = true,
            ),
        )
    }

    @Test
    fun `missing vpn consent opens the app`() {
        assertFalse(
            QuickConnectRules.canConnectSilently(
                consentGranted = false,
                selectionReady = true,
            ),
        )
    }

    @Test
    fun `manual mode without a selected server opens the app`() {
        assertFalse(
            QuickConnectRules.canConnectSilently(
                consentGranted = true,
                selectionReady = false,
            ),
        )
    }
}
