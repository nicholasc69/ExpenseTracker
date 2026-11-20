package com.spentflow.tracker.utils

import android.content.Context
import android.util.Log
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.util.Locale

object CsvExporter {

    private const val TAG = "CsvExporter"

    fun generateCsvContent(report: Report, expenses: List<Expense>): String {
        val sb = StringBuilder()
        val safeReportCurrency = escapeCsv(report.currency)
        sb.append("Report Title,Report Status,Submitter,Report Date\n")
        sb.append(
            "\"${escapeCsv(report.title)}\"," +
                "\"${escapeCsv(report.status.label)}\"," +
                "\"${escapeCsv(report.submitterName)}\"," +
                "\"${escapeCsv(DateUtils.formatDate(report.createdAt))}\"\n\n"
        )

        sb.append(
            "Expense ID,Date,Merchant,Category,Original Amount,Currency," +
                "\"${escapeCsv("Converted Amount (${report.currency})")}\"," +
                "Reimbursable,Business,Payment Method,Notes,Receipt Attached\n"
        )

        for (expense in expenses) {
            val convertedAmount = CurrencyUtils.roundMoney(
                CurrencyUtils.convertCurrency(expense.amount, expense.currency, report.currency)
            )
            sb.append("${expense.id},")
            sb.append("\"${escapeCsv(DateUtils.formatDate(expense.date))}\",")
            sb.append("\"${escapeCsv(expense.merchant)}\",")
            sb.append("\"${escapeCsv(expense.category.displayName)}\",")
            sb.append("${String.format(Locale.US, "%.2f", expense.amount)},")
            sb.append("\"${escapeCsv(expense.currency)}\",")
            sb.append("${String.format(Locale.US, "%.2f", convertedAmount)},")
            sb.append("${if (expense.isReimbursable) "Yes" else "No"},")
            sb.append("${if (expense.isBusiness) "Yes" else "No"},")
            sb.append("\"${escapeCsv(expense.paymentMethod.label)}\",")
            sb.append("\"${escapeCsv(expense.notes)}\",")
            sb.append("${if (expense.receiptUris.isNotEmpty()) "Yes" else "No"}\n")
        }

        val total = report.totalAmount
        val reimbursable = report.reimbursableAmount
        sb.append("\nTOTAL SPENT,${String.format(Locale.US, "%.2f", total)},\"$safeReportCurrency\"\n")
        sb.append("REIMBURSABLE TOTAL,${String.format(Locale.US, "%.2f", reimbursable)},\"$safeReportCurrency\"\n")

        return sb.toString()
    }

    suspend fun exportReportCsv(context: Context, report: Report, expenses: List<Expense>): File? =
        withContext(Dispatchers.IO) {
            try {
                ReceiptImageStorage.cleanupStaleExports(context)
                val csvContent = generateCsvContent(report, expenses)
                val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
                val fileName = "Expense_Report_${report.id}_${System.currentTimeMillis()}.csv"
                val file = File(exportsDir, fileName)

                FileOutputStream(file).use { fos ->
                    OutputStreamWriter(fos, Charsets.UTF_8).use { writer ->
                        writer.write(csvContent)
                        writer.flush()
                    }
                }
                file
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) {
                    Log.w(TAG, "Failed to export report CSV: ${e.javaClass.simpleName}")
                }
                null
            }
        }

    internal fun escapeCsv(value: String): String {
        // Normalize embedded line breaks so cells stay single-line and cannot forge new rows
        val normalized = value.replace("\r\n", " ").replace('\r', ' ').replace('\n', ' ')
        val firstNonWhitespace = normalized.trimStart { it == ' ' || it == '\t' }
        val startsWithFormulaTrigger = firstNonWhitespace.isNotEmpty() && (
            firstNonWhitespace[0] == '=' ||
                firstNonWhitespace[0] == '+' ||
                firstNonWhitespace[0] == '-' ||
                firstNonWhitespace[0] == '@'
            )
        val hasLeadingTabOrControl = normalized.isNotEmpty() && (normalized[0] == '\t' || normalized[0].code < 0x20)
        val sanitized = if (startsWithFormulaTrigger || hasLeadingTabOrControl) {
            "'$normalized"
        } else {
            normalized
        }
        return sanitized.replace("\"", "\"\"")
    }
}
