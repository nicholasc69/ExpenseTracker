package com.spentflow.tracker.utils

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import java.io.File
import java.io.FileWriter

object CsvExporter {

    fun generateCsvContent(report: Report, expenses: List<Expense>): String {
        val sb = StringBuilder()
        sb.append("Report Title,Report Status,Submitter,Report Date\n")
        sb.append("\"${escapeCsv(report.title)}\",\"${report.status.label}\",\"${escapeCsv(report.submitterName)}\",\"${DateUtils.formatDate(report.createdAt)}\"\n\n")

        sb.append("Expense ID,Date,Merchant,Category,Original Amount,Currency,Converted Amount (${report.currency}),Reimbursable,Business,Payment Method,Notes,Receipt Attached\n")

        for (expense in expenses) {
            val convertedAmount = CurrencyUtils.convertCurrency(expense.amount, expense.currency, report.currency)
            sb.append("${expense.id},")
            sb.append("\"${DateUtils.formatDate(expense.date)}\",")
            sb.append("\"${escapeCsv(expense.merchant)}\",")
            sb.append("\"${escapeCsv(expense.category.displayName)}\",")
            sb.append("${expense.amount},")
            sb.append("\"${expense.currency}\",")
            sb.append("${String.format(java.util.Locale.US, "%.2f", convertedAmount)},")
            sb.append("${if (expense.isReimbursable) "Yes" else "No"},")
            sb.append("${if (expense.isBusiness) "Yes" else "No"},")
            sb.append("\"${escapeCsv(expense.paymentMethod.label)}\",")
            sb.append("\"${escapeCsv(expense.notes)}\",")
            sb.append("${if (!expense.receiptUri.isNullOrEmpty()) "Yes" else "No"}\n")
        }

        val total = report.totalAmount
        val reimbursable = report.reimbursableAmount
        sb.append("\nTOTAL SPENT,${String.format(java.util.Locale.US, "%.2f", total)},${report.currency}\n")
        sb.append("REIMBURSABLE TOTAL,${String.format(java.util.Locale.US, "%.2f", reimbursable)},${report.currency}\n")

        return sb.toString()
    }

    fun exportAndShareReportCsv(context: Context, report: Report, expenses: List<Expense>): File? {
        return try {
            val csvContent = generateCsvContent(report, expenses)
            val fileName = "Expense_Report_${report.id}_${System.currentTimeMillis()}.csv"
            val file = File(context.cacheDir, fileName)
            
            val writer = FileWriter(file)
            writer.write(csvContent)
            writer.flush()
            writer.close()

            file
        } catch (e: Exception) {
            android.util.Log.e("CsvExporter", "Failed to export report CSV: ${e.localizedMessage}")
            null
        }
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.startsWith("=") || escaped.startsWith("+") ||
            escaped.startsWith("-") || escaped.startsWith("@") ||
            escaped.startsWith("\t") || escaped.startsWith("\r")
        ) {
            "'$escaped"
        } else {
            escaped
        }
    }
}
