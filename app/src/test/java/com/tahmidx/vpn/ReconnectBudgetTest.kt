package com.tahmidx.vpn

import com.tahmidx.vpn.vpn.ReconnectBudget
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReconnectBudgetTest {
    private var now = 0L

    private fun budget(maxAttempts: Int = 3, maxDurationMillis: Long = 1_000L) =
        ReconnectBudget(
            maxAttempts = maxAttempts,
            maxDurationMillis = maxDurationMillis,
            clock = { now },
        )

    @Test
    fun `allows attempts up to the configured limit`() {
        val budget = budget(maxAttempts = 3)

        assertTrue(budget.onReconnectAttempt())
        assertTrue(budget.onReconnectAttempt())
        assertTrue(budget.onReconnectAttempt())
        assertFalse(budget.onReconnectAttempt())
        assertEquals(4, budget.attemptCount)
    }

    @Test
    fun `stops when the time window is exhausted even with attempts left`() {
        val budget = budget(maxAttempts = 100, maxDurationMillis = 1_000L)
        now = 0
        assertTrue(budget.onReconnectAttempt())
        now = 1_500
        assertFalse(budget.onReconnectAttempt())
    }

    @Test
    fun `reset restores both counters`() {
        val budget = budget(maxAttempts = 1, maxDurationMillis = 1_000L)
        assertTrue(budget.onReconnectAttempt())
        assertFalse(budget.onReconnectAttempt())

        budget.reset()
        now = 5_000

        assertTrue(budget.onReconnectAttempt())
        assertEquals(1, budget.attemptCount)
    }

    @Test
    fun `window starts at the first attempt, not at construction`() {
        val budget = budget(maxAttempts = 2, maxDurationMillis = 1_000L)
        now = 10_000
        // No attempt happened yet, so time passing must not consume the window.
        now = 20_000
        assertTrue(budget.onReconnectAttempt())
        now = 20_500
        assertTrue(budget.onReconnectAttempt())
    }

    @Test
    fun `fast repeated failures are not cut short by the attempt ceiling`() {
        val budget = budget(maxAttempts = 100, maxDurationMillis = 120_000L)
        var allowed = true
        repeat(50) {
            allowed = budget.onReconnectAttempt()
            now += 2_000
        }
        assertTrue(allowed)
        assertEquals(50, budget.attemptCount)
    }
}
