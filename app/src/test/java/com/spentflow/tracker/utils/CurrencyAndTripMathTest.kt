package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.model.TripStatus
import kotlinx.coroutines.CancellationException
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [CurrencyUtils], [ExchangeRateApi], and [Trip] currency conversion and status calculations.
 */
class CurrencyAndTripMathTest {

    /** Clears in-memory test exchange rates after each test case. */
    @After
    fun tearDown() {
        ExchangeRateApi.clearMemoryRatesForTest()
    }

    /** Verifies a trip's custom home-currency rate is not misapplied to expenses in a third currency. */
    @Test
    fun testTripTotalSpentDoesNotMisapplyCustomExchangeRateToOtherCurrencies() {
        val trip = Trip(
            id = 1L,
            destination = "Paris, France",
            startDate = 1_000L,
            endDate = 2_000L,
            currency = "EUR",
            customExchangeRate = 1.10, // 1 EUR = 1.10 USD
            customExchangeRateHomeCurrency = "USD",
            expenses = listOf(
                Expense(id = 1L, merchant = "Sushi", amount = 15240.0, currency = "JPY"), // ~100 USD -> ~92 EUR
                Expense(id = 2L, merchant = "Hotel", amount = 100.0, currency = "EUR")
            )
        )

        // Previously 15240 JPY * 1.10 = 16764 EUR (corrupted!). Now ~92 + 100 = ~192 EUR.
        assertTrue("Trip total in EUR should be ~192, was ${trip.totalSpent}", trip.totalSpent in 185.0..200.0)
        // Home currency USD: ~192 EUR * 1.10 = ~211.20 USD
        val homeTotal = trip.totalSpentInHomeCurrency("USD")
        assertTrue("Home total in USD should be ~211.20, was $homeTotal", homeTotal in 205.0..220.0)
    }

    /** Verifies a stored custom exchange rate is ignored when the requested home currency differs from its recorded target. */
    @Test
    fun testTripCustomExchangeRateIgnoredWhenHomeCurrencyChanges() {
        val trip = Trip(
            id = 2L,
            destination = "Paris, France",
            startDate = 1_000L,
            endDate = 2_000L,
            currency = "EUR",
            customExchangeRate = 1.10, // entered when home was USD
            customExchangeRateHomeCurrency = "USD",
            expenses = listOf(
                Expense(id = 1L, merchant = "Bistro", amount = 100.0, currency = "EUR")
            )
        )

        // When user switches home currency to JPY, 100 EUR should NOT be 110 JPY!
        val totalInJpy = trip.totalSpentInHomeCurrency("JPY")
        assertTrue("100 EUR in JPY should be > 10,000 JPY, was $totalInJpy", totalInJpy > 10_000.0)
    }

    /** Verifies every currency referenced by [CityAutocomplete] has a valid fallback entry in [CurrencyData]. */
    @Test
    fun testAllCityAutocompleteCurrenciesExistInCurrencyData() {
        val requiredCodes = listOf("HKD", "AED", "SEK", "NOK", "DKK", "KRW", "CNY", "BRL", "MXN", "NZD")
        requiredCodes.forEach { code ->
            assertNotNull("Missing fallback rate for $code", CurrencyData.findCurrency(code))
        }

        // 10,000 KRW should convert to roughly $7 USD, NOT $10,000 USD
        val usd = CurrencyUtils.convertCurrency(10_000.0, "KRW", "USD")
        assertTrue("10,000 KRW should be < $20 USD, was $usd", usd in 5.0..15.0)
    }

    /** Verifies live in-memory exchange rates override static fallback rates even without an Android context. */
    @Test
    fun testLiveInMemoryRatesTakePrecedenceWithoutContext() {
        ExchangeRateApi.setMemoryRatesForTest(mapOf("USD" to 1.0, "EUR" to 0.50))
        val converted = CurrencyUtils.convertCurrency(100.0, "USD", "EUR")
        assertEquals(50.0, converted, 0.001)
    }

    /** Verifies non-finite monetary inputs safely resolve to `0.0` and [Trip.isCurrentlyActive] enforces status and date bounds. */
    @Test
    fun testNonFiniteAmountsAndTripActiveStatus() {
        assertEquals(0.0, CurrencyUtils.convertCurrency(Double.NaN, "USD", "EUR"), 0.0)
        assertEquals(0.0, CurrencyUtils.convertCurrency(Double.POSITIVE_INFINITY, "USD", "EUR"), 0.0)

        val now = System.currentTimeMillis()
        val completedWithinRange = Trip(
            destination = "London",
            startDate = now - 10_000L,
            endDate = now + 10_000L,
            status = TripStatus.COMPLETED
        )
        val expiredActive = Trip(
            destination = "Tokyo",
            startDate = now - 20_000L,
            endDate = now - 10_000L,
            status = TripStatus.ACTIVE
        )
        assertFalse(completedWithinRange.isCurrentlyActive)
        assertFalse(expiredActive.isCurrentlyActive)
    }

    /** Verifies receipt policy threshold compares USD-equivalent value rather than raw nominal currency units. */
    @Test
    fun testReceiptPolicyThresholdUsesUsdEquivalentAcrossCurrencies() {
        ExchangeRateApi.setMemoryRatesForTest(mapOf("USD" to 1.0, "JPY" to 150.0, "ZAR" to 20.0, "EUR" to 0.90))

        // ¥500 JPY (~$3.33 USD) and R 200 ZAR ($10 USD) must NOT trigger the $150 USD policy warning
        assertFalse(CurrencyUtils.exceedsReceiptPolicyThreshold(500.0, "JPY"))
        assertFalse(CurrencyUtils.exceedsReceiptPolicyThreshold(200.0, "ZAR"))
        assertFalse(CurrencyUtils.exceedsReceiptPolicyThreshold(150.0, "USD"))
        assertFalse(CurrencyUtils.exceedsReceiptPolicyThreshold(Double.NaN, "USD"))
        assertFalse(CurrencyUtils.exceedsReceiptPolicyThreshold(-500.0, "USD"))

        // $150.01 USD, €140 EUR (~$155.56 USD), and R 3,100 ZAR ($155 USD) MUST trigger the warning
        assertTrue(CurrencyUtils.exceedsReceiptPolicyThreshold(150.01, "USD"))
        assertTrue(CurrencyUtils.exceedsReceiptPolicyThreshold(140.0, "EUR"))
        assertTrue(CurrencyUtils.exceedsReceiptPolicyThreshold(3100.0, "ZAR"))
    }

    /** Verifies [Report.totalAmount] and [Report.reimbursableAmount] honor linked trip custom exchange rates. */
    @Test
    fun testReportTotalsHonorLinkedTripCustomExchangeRate() {
        val trip = Trip(
            id = 7L,
            destination = "Paris, France",
            startDate = 1_000L,
            endDate = 2_000L,
            currency = "EUR",
            customExchangeRate = 1.25, // 1 EUR = 1.25 USD
            customExchangeRateHomeCurrency = "USD"
        )
        val expenses = listOf(
            Expense(id = 1L, merchant = "Hotel", amount = 100.0, currency = "EUR", tripId = 7L, isReimbursable = true),
            Expense(id = 2L, merchant = "Snack", amount = 20.0, currency = "EUR", tripId = 7L, isReimbursable = false)
        )
        val report = Report(id = 1L, title = "Paris Trip", currency = "USD", tripId = 7L, expenses = expenses)
        val tripsById = mapOf(trip.id to trip)

        assertEquals(150.0, report.totalAmount(tripsById), 0.001)
        assertEquals(125.0, report.reimbursableAmount(tripsById), 0.001)
    }

    /** Verifies [runSuspendCatching] wraps normal exceptions while always rethrowing [CancellationException]. */
    @Test
    fun testRunSuspendCatchingRethrowsCancellationException() {
        assertEquals(42, runSuspendCatching { 42 }.getOrNull())
        assertTrue(runSuspendCatching { error("boom") }.isFailure)

        var cancellationPropagated = false
        try {
            runSuspendCatching { throw CancellationException("cancelled") }
        } catch (_: CancellationException) {
            cancellationPropagated = true
        }
        assertTrue("CancellationException must not be swallowed", cancellationPropagated)
    }
}
