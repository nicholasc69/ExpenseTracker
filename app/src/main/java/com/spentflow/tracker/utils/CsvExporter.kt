package com.spentflow.tracker.utils

import android.content.Context
import android.util.Log
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.Trip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.util.Locale

/**
 * Generates and writes CSV expense report exports with spreadsheet formula-injection protection.
 *
 * Exported files are written as UTF-8 into `cacheDir/exports/` and cleaned up automatically when
 * stale via [ReceiptImageStorage.cleanupStaleExports].
 */
object CsvExporter {

    private const val TAG = "CsvExporter"

    /**
     * Builds the full CSV text for [report] and its associated [expenses].
     *
     * The document contains three sections:
     * 1. Report metadata header (`Report Title`, `Report Status`, `Submitter`, `Report Date`).
     * 2. Itemized expense table with original amounts and amounts converted to [Report.currency]
     *    via [CurrencyUtils.convertCurrency] and rounded via [CurrencyUtils.roundMoney].
     * 3. Summary footer rows (`TOTAL SPENT` and `REIMBURSABLE TOTAL`).
     *
     * All text fields are sanitized through [escapeCsv] to prevent row forging and spreadsheet
     * formula injection.
     *
     * @param report Expense report providing metadata, target currency, and precomputed totals.
     * @param expenses Ordered list of expenses to include as CSV rows.
     * @return Complete CSV payload string using `\n` line endings.
     */
    fun generateCsvContent(
        report: Report,
        expenses: List<Expense>,
        tripsById: Map<Long, Trip> = emptyMap()
    ): String {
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
                CurrencyUtils.convertExpenseToHomeCurrency(expense, tripsById, report.currency)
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

        val total = report.totalAmount(tripsById)
        val reimbursable = report.reimbursableAmount(tripsById)
        sb.append("\nTOTAL SPENT,${String.format(Locale.US, "%.2f", total)},\"$safeReportCurrency\"\n")
        sb.append("REIMBURSABLE TOTAL,${String.format(Locale.US, "%.2f", reimbursable)},\"$safeReportCurrency\"\n")

        return sb.toString()
    }

    /**
     * Exports [report] and [expenses] to a UTF-8 CSV file inside `cacheDir/exports/` on [Dispatchers.IO].
     *
     * Cleans up expired export files prior to writing so temporary exports do not accumulate
     * indefinitely in the app cache.
     *
     * @param context Context used to resolve `cacheDir` and purge stale exports.
     * @param report Report to export.
     * @param expenses Expenses attached to [report].
     * @param tripsById Optional map of trip IDs to [Trip] instances to honor custom trip exchange rates.
     * @return The created CSV [File] (`Expense_Report_<id>_<timestamp>.csv`), or `null` if writing fails.
     */
    suspend fun exportReportCsv(
        context: Context,
        report: Report,
        expenses: List<Expense>,
        tripsById: Map<Long, Trip> = emptyMap()
    ): File? =
        withContext(Dispatchers.IO) {
            try {
                ReceiptImageStorage.cleanupStaleExports(context)
                val csvContent = generateCsvContent(report, expenses, tripsById)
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

    /**
     * Escapes and sanitizes a single CSV cell value to be safely embedded inside double quotes.
     *
     * Protections applied in order:
     * 1. Collapses `\r\n`, `\r`, and `\n` into spaces so untrusted text stays single-line and cannot forge CSV rows.
     * 2. Prefixes a leading single quote (`'`) whenever the first non-space/non-tab character is a
     *    spreadsheet formula trigger (`=`, `+`, `-`, `@`) or when the cell starts with a tab or
     *    ASCII control character (`< 0x20`), neutralizing CSV/DDE formula injection in Excel and Sheets.
     * 3. Doubles embedded double-quote characters (`"` -> `""`) per RFC 4180.
     *
     * @param value Raw cell text.
     * @return Sanitized text ready to be wrapped in enclosing double quotes.
     */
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
