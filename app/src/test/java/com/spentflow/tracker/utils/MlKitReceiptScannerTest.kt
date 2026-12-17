package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

/**
 * Unit tests for [MlKitReceiptScanner] layout reconstruction, amount/currency/date extraction,
 * merchant detection, and category/payment-method heuristics across international receipt formats.
 */
class MlKitReceiptScannerTest {

    /** Verifies [MlKitReceiptScanner.reconstructVisualLines] pairs left-hand labels with separated right-hand price columns. */
    @Test
    fun reconstructVisualLines_pairsSeparatedLeftAndRightColumns() {
        // Simulates ML Kit returning left labels in block 1 and right prices in block 2
        val positioned = listOf(
            MlKitReceiptScanner.PositionedLine("WOOLWORTHS FOOD", left = 100, top = 40, right = 600, bottom = 90),
            MlKitReceiptScanner.PositionedLine("FLAT WHITE", left = 40, top = 200, right = 300, bottom = 240),
            MlKitReceiptScanner.PositionedLine("SUBTOTAL", left = 40, top = 300, right = 260, bottom = 340),
            MlKitReceiptScanner.PositionedLine("VAT 15%", left = 40, top = 360, right = 220, bottom = 400),
            MlKitReceiptScanner.PositionedLine("TOTAL", left = 40, top = 420, right = 200, bottom = 465),
            // Separate right-hand column emitted later by ML Kit
            MlKitReceiptScanner.PositionedLine("R 42.00", left = 720, top = 202, right = 900, bottom = 242),
            MlKitReceiptScanner.PositionedLine("R 77.00", left = 720, top = 302, right = 900, bottom = 342),
            MlKitReceiptScanner.PositionedLine("R 10.04", left = 720, top = 361, right = 900, bottom = 401),
            MlKitReceiptScanner.PositionedLine("R 77.00", left = 720, top = 423, right = 900, bottom = 466)
        )

        val rows = MlKitReceiptScanner.reconstructVisualLines(positioned)
        assertTrue(rows.any { it.contains("TOTAL") && it.contains("R 77.00") })

        val parsed = MlKitReceiptScanner.parseReceiptText(rows, defaultCurrency = "USD")
        assertEquals("WOOLWORTHS FOOD", parsed.merchantName)
        assertEquals(77.00, parsed.amount, 0.001)
        assertEquals("ZAR", parsed.currency)
        assertEquals(ExpenseCategory.FOOD_DINING, parsed.category)
    }

    /** Verifies parsing of South African receipts with space thousand separators, VAT lines, and tendered cash. */
    @Test
    fun parseReceiptText_southAfricanReceiptWithSpaceThousandsAndInclVat() {
        val lines = listOf(
            "*** TAX INVOICE ***",
            "VAT NO: 4123456789",
            "ENGEN 1-STOP MIDRAND",
            "TEL: 011 555 1234",
            "DATE: 20/11/2026",
            "UNLEADED 95  52.00L",
            "SUBTOTAL  R 1 086.91",
            "VAT 15%   R 163.04",
            "TOTAL (INCL. VAT): R 1 249.95",
            "TENDERED  R 1 500.00",
            "CHANGE    R 250.05"
        )

        val parsed = MlKitReceiptScanner.parseReceiptText(lines, defaultCurrency = "USD")
        assertEquals("ENGEN 1-STOP MIDRAND", parsed.merchantName)
        assertEquals(1249.95, parsed.amount, 0.001)
        assertEquals("ZAR", parsed.currency)
        assertEquals(ExpenseCategory.TRAVEL, parsed.category)
        assertNotNull(parsed.extractedDateMillis)
        val localDate = Instant.ofEpochMilli(parsed.extractedDateMillis!!).atZone(ZoneId.systemDefault()).toLocalDate()
        assertEquals(2026, localDate.year)
        assertEquals(11, localDate.monthValue)
        assertEquals(20, localDate.dayOfMonth)
    }

    /** Verifies US receipt parsing selects the final total rather than subtotal or cash tendered and avoids false currency matches. */
    @Test
    fun parseReceiptText_usReceiptIgnoresSubtotalAndTenderedCash() {
        val lines = listOf(
            "STARBUCKS COFFEE #1482",
            "123 MARKET STREET",
            "AVOCADO TOAST          $8.50",
            "LATTE GRANDE           $5.75",
            "SUBTOTAL              $14.25",
            "SALES TAX              $1.21",
            "TOTAL:                $15.46",
            "CASH TENDERED         $20.00",
            "CHANGE DUE             $4.54",
            "2026-11-18"
        )

        val parsed = MlKitReceiptScanner.parseReceiptText(lines, defaultCurrency = "ZAR")
        assertEquals("STARBUCKS COFFEE 1482", parsed.merchantName)
        assertEquals(15.46, parsed.amount, 0.001)
        // Must detect USD (not CAD from "AVOCADO"!)
        assertEquals("USD", parsed.currency)
        assertEquals(ExpenseCategory.FOOD_DINING, parsed.category)
        assertEquals(PaymentMethod.PERSONAL_CASH, parsed.paymentMethod)
    }

    /** Verifies European receipts using dot thousand separators and comma decimal separators parse accurately. */
    @Test
    fun parseReceiptText_europeanDotThousandsAndCommaDecimals() {
        val lines = listOf(
            "HOTEL EUROPA BERLIN",
            "RECHNUNG / INVOICE",
            "3 NIGHTS DELUXE",
            "AMOUNT DUE: 1.249,99 €",
            "14 Nov 2026"
        )

        val parsed = MlKitReceiptScanner.parseReceiptText(lines, defaultCurrency = "USD")
        assertEquals("HOTEL EUROPA BERLIN", parsed.merchantName)
        assertEquals(1249.99, parsed.amount, 0.001)
        assertEquals("EUR", parsed.currency)
        assertEquals(ExpenseCategory.LODGING, parsed.category)
        assertNotNull(parsed.extractedDateMillis)
    }

    /** Verifies total extraction when the `"TOTAL"` label and monetary amount appear on consecutive lines. */
    @Test
    fun parseReceiptText_splitLineTotalAndAmount() {
        val lines = listOf(
            "CHECKERS HYPER",
            "GROCERIES",
            "TOTAL",
            "R 189.50",
            "VISA CONTACTLESS"
        )

        val parsed = MlKitReceiptScanner.parseReceiptText(lines, defaultCurrency = "USD")
        assertEquals("CHECKERS HYPER", parsed.merchantName)
        assertEquals(189.50, parsed.amount, 0.001)
        assertEquals("ZAR", parsed.currency)
        assertEquals(PaymentMethod.PERSONAL_CARD, parsed.paymentMethod)
    }

    /** Verifies [MlKitReceiptScanner.detectCurrency] honors word boundaries and falls back to the provided default currency. */
    @Test
    fun detectCurrency_respectsWordBoundariesAndDefaultCurrency() {
        assertEquals("ZAR", MlKitReceiptScanner.detectCurrency("AVOCADO TOAST  45.00\nTOTAL  45.00", defaultCurrency = "ZAR"))
        assertEquals("BRL", MlKitReceiptScanner.detectCurrency("PADARIA\nTOTAL R$ 32,50", defaultCurrency = "USD"))
        assertEquals("GBP", MlKitReceiptScanner.detectCurrency("PRET A MANGER\nTOTAL £12.40", defaultCurrency = "USD"))
        assertEquals("ZAR", MlKitReceiptScanner.detectCurrency("NANDO'S\nTOTAL R149.90", defaultCurrency = "USD"))
    }

    /** Verifies merchant extraction skips invoice headers, phone numbers, and store addresses while keeping shop names. */
    @Test
    fun extractMerchant_preservesHotelAndShopNamesWhileSkippingHeaders() {
        val lines = listOf(
            "TAX INVOICE",
            "TEL: 011 123 4567",
            "SHOP 14 SANDTON MALL",
            "THE COFFEE SHOP",
            "CAPPUCCINO  R 38.00",
            "TOTAL       R 38.00"
        )

        val parsed = MlKitReceiptScanner.parseReceiptText(lines, defaultCurrency = "USD")
        assertEquals("THE COFFEE SHOP", parsed.merchantName)
        assertEquals(38.00, parsed.amount, 0.001)
        assertEquals("ZAR", parsed.currency)
    }
}
