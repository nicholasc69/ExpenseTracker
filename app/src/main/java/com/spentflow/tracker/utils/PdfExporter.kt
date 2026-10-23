package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.Report
import java.io.File
import java.io.FileOutputStream

object PdfExporter {

    // Standard A4 dimensions in PostScript points (72 dpi)
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    private data class ReceiptAttachmentItem(
        val expense: Expense,
        val uri: String,
        val photoIndex: Int,
        val totalPhotos: Int
    )

    fun generatePdfReport(context: Context, report: Report, expenses: List<Expense>): File? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create()

        try {
            // Page 1: Main Report Header, Summary & Expenses Table
            val page1 = pdfDocument.startPage(pageInfo)
            val canvas = page1.canvas
            drawPage1Content(context, canvas, report, expenses)
            pdfDocument.finishPage(page1)

            // Appendix Pages: Scanned Receipt Attachments (supports multiple photos per expense)
            val receiptAttachments = expenses.flatMap { expense ->
                val uris = expense.receiptUris.filter { it.isNotBlank() }
                uris.mapIndexed { index, uri ->
                    ReceiptAttachmentItem(
                        expense = expense,
                        uri = uri,
                        photoIndex = index + 1,
                        totalPhotos = uris.size
                    )
                }
            }
            if (receiptAttachments.isNotEmpty()) {
                var pageNum = 2
                receiptAttachments.chunked(2).forEach { receiptPair ->
                    val receiptPageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNum).create()
                    val receiptPage = pdfDocument.startPage(receiptPageInfo)
                    drawReceiptAppendixPage(context, receiptPage.canvas, receiptPair, pageNum)
                    pdfDocument.finishPage(receiptPage)
                    pageNum++
                }
            }

            val fileName = "Expense_Report_${report.id}_${System.currentTimeMillis()}.pdf"
            val file = File(context.cacheDir, fileName)
            val outputStream = FileOutputStream(file)
            pdfDocument.writeTo(outputStream)
            outputStream.flush()
            outputStream.close()
            pdfDocument.close()

            return file
        } catch (e: Exception) {
            android.util.Log.e("PdfExporter", "Failed to generate PDF report: ${e.localizedMessage}")
            pdfDocument.close()
            return null
        }
    }

    private fun drawPage1Content(context: Context, canvas: Canvas, report: Report, expenses: List<Expense>) {
        val paint = Paint().apply { isAntiAlias = true }

        // Header Background Banner
        paint.color = Color.parseColor("#064E3B") // Dark Emerald
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 90f, paint)

        // Header Title
        paint.color = Color.WHITE
        paint.textSize = 22f
        paint.isFakeBoldText = true
        canvas.drawText("SPENTFLOW", 30f, 42f, paint)

        paint.textSize = 11f
        paint.isFakeBoldText = false
        canvas.drawText("Smart Expense Management", 30f, 62f, paint)

        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText("EXPENSE REPORT", PAGE_WIDTH - 170f, 42f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Report ID: #${report.id}", PAGE_WIDTH - 170f, 62f, paint)

        // Report Metadata Card
        paint.color = Color.parseColor("#F1F5F9")
        canvas.drawRoundRect(30f, 105f, (PAGE_WIDTH - 30).toFloat(), 175f, 12f, 12f, paint)

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(report.title, 45f, 130f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#475569")
        val descText = if (report.description.isNotBlank()) report.description else "No description provided"
        canvas.drawText(descText, 45f, 148f, paint)

        canvas.drawText("Submitted by: ${report.submitterName}  |  Date: ${DateUtils.formatDate(report.createdAt)}  |  Status: ${report.status.label}", 45f, 164f, paint)

        // Totals Summary Box
        paint.color = Color.parseColor("#ECFDF5") // Emerald Light
        canvas.drawRoundRect(30f, 190f, (PAGE_WIDTH - 30).toFloat(), 250f, 12f, 12f, paint)

        paint.color = Color.parseColor("#065F46")
        paint.textSize = 10f
        paint.isFakeBoldText = true
        canvas.drawText("TOTAL SPENT", 45f, 210f, paint)
        canvas.drawText("REIMBURSABLE AMOUNT", 220f, 210f, paint)
        canvas.drawText("ITEMS / RECEIPTS", 410f, 210f, paint)

        paint.textSize = 16f
        canvas.drawText(CurrencyUtils.formatAmount(report.totalAmount, report.currency), 45f, 235f, paint)
        canvas.drawText(CurrencyUtils.formatAmount(report.reimbursableAmount, report.currency), 220f, 235f, paint)
        canvas.drawText("${report.expenseCount} / ${report.receiptCount}", 410f, 235f, paint)

        // Itemized Expenses Table Header
        var yPos = 280f
        paint.color = Color.parseColor("#1E293B")
        paint.textSize = 12f
        paint.isFakeBoldText = true
        canvas.drawText("Itemized Expenses", 30f, yPos, paint)

        yPos += 15f
        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRect(30f, yPos, (PAGE_WIDTH - 30).toFloat(), yPos + 24f, paint)

        paint.color = Color.parseColor("#334155")
        paint.textSize = 9f
        paint.isFakeBoldText = true
        canvas.drawText("DATE", 38f, yPos + 16f, paint)
        canvas.drawText("MERCHANT", 100f, yPos + 16f, paint)
        canvas.drawText("CATEGORY", 240f, yPos + 16f, paint)
        canvas.drawText("PAYMENT", 340f, yPos + 16f, paint)
        canvas.drawText("AMOUNT", 430f, yPos + 16f, paint)
        canvas.drawText("CONVERTED", 500f, yPos + 16f, paint)

        yPos += 24f

        // Table Rows
        paint.isFakeBoldText = false
        var isAltRow = false
        for (expense in expenses) {
            if (yPos > PAGE_HEIGHT - 60f) break // Cap table to page height

            if (isAltRow) {
                paint.color = Color.parseColor("#F8FAFC")
                canvas.drawRect(30f, yPos, (PAGE_WIDTH - 30).toFloat(), yPos + 22f, paint)
            }

            paint.color = Color.parseColor("#0F172A")
            paint.textSize = 8.5f

            val dateStr = DateUtils.formatDateShort(expense.date)
            val merchantStr = truncateString(expense.merchant, 22)
            val categoryStr = truncateString(expense.category.displayName, 16)
            val paymentStr = truncateString(expense.paymentMethod.label, 14)
            val originalAmountStr = "${CurrencyData.getCurrency(expense.currency).symbol}${String.format(java.util.Locale.US, "%.2f", expense.amount)}"
            val convertedAmount = CurrencyUtils.convertCurrency(expense.amount, expense.currency, report.currency)
            val convertedStr = CurrencyUtils.formatAmount(convertedAmount, report.currency)

            canvas.drawText(dateStr, 38f, yPos + 15f, paint)
            canvas.drawText(merchantStr, 100f, yPos + 15f, paint)
            canvas.drawText(categoryStr, 240f, yPos + 15f, paint)
            canvas.drawText(paymentStr, 340f, yPos + 15f, paint)
            canvas.drawText(originalAmountStr, 430f, yPos + 15f, paint)
            canvas.drawText(convertedStr, 500f, yPos + 15f, paint)

            // Draw line divider
            paint.color = Color.parseColor("#F1F5F9")
            canvas.drawLine(30f, yPos + 22f, (PAGE_WIDTH - 30).toFloat(), yPos + 22f, paint)

            yPos += 22f
            isAltRow = !isAltRow
        }

        // Footer
        paint.color = Color.parseColor("#94A3B8")
        paint.textSize = 8f
        canvas.drawText("Generated by SpentFlow App  |  Page 1", 30f, PAGE_HEIGHT - 30f, paint)
    }

    private fun drawReceiptAppendixPage(context: Context, canvas: Canvas, receipts: List<ReceiptAttachmentItem>, pageNum: Int) {
        val paint = Paint().apply { isAntiAlias = true }

        // Header
        paint.color = Color.parseColor("#064E3B")
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 50f, paint)

        paint.color = Color.WHITE
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText("ATTACHED RECEIPTS APPENDIX", 30f, 32f, paint)

        var yPos = 70f
        receipts.forEach { item ->
            if (yPos > PAGE_HEIGHT - 300f) return@forEach
            val expense = item.expense

            paint.color = Color.parseColor("#0F172A")
            paint.textSize = 11f
            paint.isFakeBoldText = true
            val photoSuffix = if (item.totalPhotos > 1) " (Photo ${item.photoIndex} of ${item.totalPhotos})" else ""
            canvas.drawText("${expense.merchant} — ${CurrencyUtils.formatAmount(expense.amount, expense.currency)}$photoSuffix", 30f, yPos, paint)

            paint.textSize = 9f
            paint.isFakeBoldText = false
            paint.color = Color.parseColor("#64748B")
            canvas.drawText("Date: ${DateUtils.formatDate(expense.date)} | Category: ${expense.category.displayName}", 30f, yPos + 14f, paint)

            yPos += 24f

            // Render Receipt Bitmap
            val bitmap = loadBitmapFromUri(context, item.uri)
            if (bitmap != null) {
                val destRect = Rect(30, yPos.toInt(), 320, (yPos + 320).toInt())
                canvas.drawBitmap(bitmap, null, destRect, paint)
                bitmap.recycle()
                yPos += 340f
            } else {
                paint.color = Color.parseColor("#F1F5F9")
                canvas.drawRoundRect(30f, yPos, 320f, yPos + 100f, 8f, 8f, paint)
                paint.color = Color.parseColor("#94A3B8")
                canvas.drawText("Receipt image attachment available", 45f, yPos + 55f, paint)
                yPos += 120f
            }
        }

        // Footer
        paint.color = Color.parseColor("#94A3B8")
        paint.textSize = 8f
        canvas.drawText("Generated by SpentFlow App  |  Page $pageNum", 30f, PAGE_HEIGHT - 30f, paint)
    }

    private fun loadBitmapFromUri(context: Context, uriString: String?): Bitmap? {
        if (uriString.isNullOrBlank()) return null
        return try {
            val uri = Uri.parse(uriString)
            val inputStream = context.contentResolver.openInputStream(uri)
            BitmapFactory.decodeStream(inputStream)
        } catch (e: Exception) {
            null
        }
    }

    private fun truncateString(str: String, maxLength: Int): String {
        return if (str.length > maxLength) str.substring(0, maxLength - 2) + ".." else str
    }
}
