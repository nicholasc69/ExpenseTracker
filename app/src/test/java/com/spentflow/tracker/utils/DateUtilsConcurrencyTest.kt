package com.spentflow.tracker.utils

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Concurrency tests verifying thread safety of [DateUtils] formatting helpers under parallel access.
 */
class DateUtilsConcurrencyTest {

    /** Verifies concurrent formatting calls across multiple threads produce deterministic results. */
    @Test
    fun testConcurrentDateFormattingIsThreadSafe() {
        val timestamp = 1_763_616_000_000L
        val expectedFull = DateUtils.formatDate(timestamp)
        val expectedShort = DateUtils.formatDateShort(timestamp)
        val expectedYm = DateUtils.formatYearMonthKey(timestamp)

        val pool = Executors.newFixedThreadPool(8)
        try {
            val tasks = (1..8).map {
                Callable {
                    repeat(500) {
                        assertEquals(expectedFull, DateUtils.formatDate(timestamp))
                        assertEquals(expectedShort, DateUtils.formatDateShort(timestamp))
                        assertEquals(expectedYm, DateUtils.formatYearMonthKey(timestamp))
                    }
                    true
                }
            }
            val results = pool.invokeAll(tasks)
            results.forEach { assertTrue(it.get()) }
        } finally {
            pool.shutdownNow()
        }
    }
}
