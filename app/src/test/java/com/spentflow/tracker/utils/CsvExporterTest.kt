package com.spentflow.tracker.utils

import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportStatus
import org.junit.Assert.assertTrue
import org.junit.Test

class CsvExporterTest {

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

        // Ensure formula trigger prefixes are sanitized with a leading single quote
        assertTrue("Report title should be sanitized", csvContent.contains("'=CMD|' /C calc'!A0"))
        assertTrue("Submitter should be sanitized", csvContent.contains("'+15551234"))
        assertTrue("Merchant should be sanitized", csvContent.contains("'@MaliciousMerchant"))
        assertTrue("Notes should be sanitized", csvContent.contains("'=SUM(1+1)"))
    }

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
}
