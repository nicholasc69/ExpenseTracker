package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportStatus
import com.spentflow.tracker.data.model.Trip
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests for [CsvExporter] covering CSV formula-injection neutralization and multi-receipt reporting.
 */
class CsvExporterTest {

    /** Verifies leading formula characters (`=`, `+`, `-`, `@`) in exported fields are neutralized. */
    @Test
    fun testCsvFormulaInjectionSanitization() {
        val maliciousExpense = Expense(
            id = 1L,
            amount = 50.0,
            currency = "USD",
            merchant = "@MaliciousMerchant",
            category = ExpenseCategory.FOOD_DINING,
            paymentMethod = PaymentMethod.PERSONAL_CARD,
            date = System.currentTimeMillis(),
            notes = "=SUM(1+1)"
        )

        val maliciousReport = Report(
            id = 101L,
            title = "=CMD|' /C calc'!A0",
            description = "Malicious description",
            currency = "USD",
            status = ReportStatus.SAVED,
            submitterName = "+15551234",
            createdAt = System.currentTimeMillis(),
            expenses = listOf(maliciousExpense)
        )

        val csvContent = CsvExporter.generateCsvContent(maliciousReport, listOf(maliciousExpense))

        assertTrue("Report title should be sanitized", csvContent.contains("'=CMD|' /C calc'!A0"))
        assertTrue("Submitter should be sanitized", csvContent.contains("'+15551234"))
        assertTrue("Merchant should be sanitized", csvContent.contains("'@MaliciousMerchant"))
        assertTrue("Notes should be sanitized", csvContent.contains("'=SUM(1+1)"))
    }

    /** Verifies whitespace-prefixed, multiline, and currency-field formula bypass vectors are escaped. */
    @Test
    fun testCsvFormulaInjectionBypassVectorsAreNeutralized() {
        val bypassExpense = Expense(
            id = 3L,
            amount = 10.0,
            currency = "=HYPERLINK(\"http://evil\")",
            merchant = "  =1+1",
            category = ExpenseCategory.OTHER,
            paymentMethod = PaymentMethod.PERSONAL_CASH,
            date = System.currentTimeMillis(),
            notes = "line1\n=CMD|' /C calc'!A0"
        )
        val report = Report(
            id = 103L,
            title = "\t-2+3",
            currency = "+EUR",
            expenses = listOf(bypassExpense)
        )

        val csvContent = CsvExporter.generateCsvContent(report, listOf(bypassExpense))

        assertTrue("Leading-space formula must be prefixed", csvContent.contains("\"'  =1+1\""))
        assertTrue("Leading-tab formula must be prefixed", csvContent.contains("\"'\t-2+3\""))
        assertTrue("Malicious currency must be escaped", csvContent.contains("\"'=HYPERLINK(\"\"http://evil\"\")\""))
        assertTrue("Report currency must be escaped", csvContent.contains("\"'+EUR\""))
        assertFalse("Embedded newline must not forge raw formula row", csvContent.contains("\n=CMD"))
    }

    /** Verifies expenses with multiple receipt photos are marked as having receipts attached in CSV output. */
    @Test
    fun testCsvExportWithMultipleReceiptPhotos() {
        val multiPhotoExpense = Expense(
            id = 2L,
            amount = 180.0,
            currency = "USD",
            merchant = "Hilton Garden Inn",
            category = ExpenseCategory.LODGING,
            paymentMethod = PaymentMethod.CORPORATE_CARD,
            date = System.currentTimeMillis(),
            receiptUris = listOf("file:///receipt_front.jpg", "file:///receipt_back.jpg")
        )

        val report = Report(
            id = 102L,
            title = "Trip Report",
            currency = "USD",
            expenses = listOf(multiPhotoExpense)
        )

        val csvContent = CsvExporter.generateCsvContent(report, listOf(multiPhotoExpense))
        assertTrue("CSV should mark Receipt Attached as Yes when multiple photos exist", csvContent.contains(",Yes\n"))
        assertTrue("Report receiptCount should count expense with multiple photos", report.receiptCount == 1)
    }

    /** Verifies CSV export applies linked trip custom exchange rates when converting expenses into report currency. */
    @Test
    fun testCsvExportHonorsTripCustomExchangeRate() {
        val trip = Trip(
            id = 9L,
            destination = "Berlin, Germany",
            startDate = 1_000L,
            endDate = 2_000L,
            currency = "EUR",
            customExchangeRate = 1.20,
            customExchangeRateHomeCurrency = "USD"
        )
        val expense = Expense(
            id = 5L,
            merchant = "Hotel Adlon",
            amount = 200.0,
            currency = "EUR",
            tripId = 9L,
            isReimbursable = true
        )
        val report = Report(
            id = 105L,
            title = "Berlin Report",
            currency = "USD",
            tripId = 9L,
            expenses = listOf(expense)
        )

        val csv = CsvExporter.generateCsvContent(report, listOf(expense), mapOf(trip.id to trip))
        assertTrue("Converted amount should use 1.20 custom rate (240.00)", csv.contains(",200.00,\"EUR\",240.00,"))
        assertTrue("Total spent should reflect custom rate (240.00)", csv.contains("TOTAL SPENT,240.00,\"USD\""))
    }
}
