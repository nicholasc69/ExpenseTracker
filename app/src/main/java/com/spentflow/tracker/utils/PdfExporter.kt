package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.PdfGroupingMode
import com.spentflow.tracker.data.model.PdfOrientation
import com.spentflow.tracker.data.model.ReceiptAppendixLayout
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

object PdfExporter {

    private data class ReceiptAttachmentItem(
        val expense: Expense,
        val uri: String,
        val photoIndex: Int,
        val totalPhotos: Int
    )

    private sealed class TablePrintRow {
        data class GroupHeader(val title: String, val itemCount: Int) : TablePrintRow()
        data class ExpenseItem(val expense: Expense, val isAltRow: Boolean) : TablePrintRow()
        data class GroupSubtotal(val label: String, val subtotal: Double, val currency: String) : TablePrintRow()
    }

    fun generatePdfReport(
        context: Context,
        report: Report,
        expenses: List<Expense>,
        layoutOverride: ReportLayoutSettings? = null
    ): File? {
        val settings = layoutOverride ?: ReportSettingsStore.load(context)
        val pageWidth = settings.pageWidth
        val pageHeight = settings.pageHeight

        val pdfDocument = PdfDocument()

        try {
            val tableRows = buildTableRows(expenses, report.currency, settings.groupingMode)
            var pageNum = 1
            var rowIndex = 0
            val footerReserve = 50f
            val signatureReserve = if (settings.includeSignatureBlock) 85f else 0f

            // Render summary + paginated expense table pages
            do {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = pdfDocument.startPage(pageInfo)
                val canvas = page.canvas

                var yPos = if (pageNum == 1) {
                    drawFirstPageHeaderAndSummary(canvas, report, settings, pageWidth)
                } else {
                    drawContinuationHeader(canvas, report, settings, pageWidth, pageNum)
                }

                if (tableRows.isNotEmpty() && rowIndex < tableRows.size) {
                    yPos = drawTableHeader(canvas, yPos, pageWidth, settings)

                    while (rowIndex < tableRows.size) {
                        val row = tableRows[rowIndex]
                        val rowHeight = when (row) {
                            is TablePrintRow.GroupHeader -> 22f
                            is TablePrintRow.ExpenseItem -> 22f
                            is TablePrintRow.GroupSubtotal -> 24f
                        }

                        if (yPos + rowHeight > pageHeight - footerReserve) {
                            break
                        }

                        drawTableRow(canvas, row, yPos, pageWidth, report.currency, settings)
                        yPos += rowHeight
                        rowIndex++
                    }
                } else if (tableRows.isEmpty() && pageNum == 1) {
                    val paint = Paint().apply {
                        isAntiAlias = true
                        color = Color.parseColor("#64748B")
                        textSize = 10f
                    }
                    canvas.drawText("No expenses attached to this report.", 30f, yPos + 20f, paint)
                    yPos += 40f
                }

                // If all rows are printed and signature block is enabled, draw it if it fits (or on next page)
                val allRowsDone = rowIndex >= tableRows.size
                var signatureDrawn = !settings.includeSignatureBlock
                if (allRowsDone && settings.includeSignatureBlock) {
                    if (yPos + signatureReserve <= pageHeight - footerReserve) {
                        drawSignatureBlock(canvas, yPos + 20f, pageWidth, report, settings)
                        signatureDrawn = true
                    }
                }

                drawPageFooter(canvas, pageWidth, pageHeight, pageNum, settings)
                pdfDocument.finishPage(page)
                pageNum++

                // If signature didn't fit on the last expense page, add a dedicated signature block page
                if (allRowsDone && !signatureDrawn) {
                    val sigPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    val sigPage = pdfDocument.startPage(sigPageInfo)
                    val sigY = drawContinuationHeader(sigPage.canvas, report, settings, pageWidth, pageNum)
                    drawSignatureBlock(sigPage.canvas, sigY + 10f, pageWidth, report, settings)
                    drawPageFooter(sigPage.canvas, pageWidth, pageHeight, pageNum, settings)
                    pdfDocument.finishPage(sigPage)
                    pageNum++
                }
            } while (rowIndex < tableRows.size)

            // Appendix Pages: Scanned Receipt Attachments
            if (settings.receiptLayout != ReceiptAppendixLayout.NONE) {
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
                    val chunkSize = settings.receiptLayout.itemsPerPage.coerceAtLeast(1)
                    receiptAttachments.chunked(chunkSize).forEach { receiptChunk ->
                        val receiptPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                        val receiptPage = pdfDocument.startPage(receiptPageInfo)
                        drawReceiptAppendixPage(
                            context = context,
                            canvas = receiptPage.canvas,
                            receipts = receiptChunk,
                            pageNum = pageNum,
                            pageWidth = pageWidth,
                            pageHeight = pageHeight,
                            settings = settings
                        )
                        pdfDocument.finishPage(receiptPage)
                        pageNum++
                    }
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

    private fun buildTableRows(
        expenses: List<Expense>,
        reportCurrency: String,
        groupingMode: PdfGroupingMode
    ): List<TablePrintRow> {
        if (expenses.isEmpty()) return emptyList()
        val rows = mutableListOf<TablePrintRow>()

        when (groupingMode) {
            PdfGroupingMode.CHRONOLOGICAL -> {
                expenses.sortedByDescending { it.date }.forEachIndexed { index, expense ->
                    rows.add(TablePrintRow.ExpenseItem(expense, isAltRow = index % 2 == 1))
                }
            }
            PdfGroupingMode.CATEGORY -> {
                val grouped = expenses.groupBy { it.category }
                grouped.forEach { (category, groupExpenses) ->
                    rows.add(TablePrintRow.GroupHeader(category.displayName, groupExpenses.size))
                    groupExpenses.sortedByDescending { it.date }.forEachIndexed { idx, exp ->
                        rows.add(TablePrintRow.ExpenseItem(exp, isAltRow = idx % 2 == 1))
                    }
                    val subtotal = groupExpenses.sumOf {
                        CurrencyUtils.convertCurrency(it.amount, it.currency, reportCurrency)
                    }
                    rows.add(TablePrintRow.GroupSubtotal("${category.displayName} Subtotal", subtotal, reportCurrency))
                }
            }
            PdfGroupingMode.PAYMENT_METHOD -> {
                val grouped = expenses.groupBy { it.paymentMethod }
                grouped.forEach { (method, groupExpenses) ->
                    rows.add(TablePrintRow.GroupHeader(method.label, groupExpenses.size))
                    groupExpenses.sortedByDescending { it.date }.forEachIndexed { idx, exp ->
                        rows.add(TablePrintRow.ExpenseItem(exp, isAltRow = idx % 2 == 1))
                    }
                    val subtotal = groupExpenses.sumOf {
                        CurrencyUtils.convertCurrency(it.amount, it.currency, reportCurrency)
                    }
                    rows.add(TablePrintRow.GroupSubtotal("${method.label} Subtotal", subtotal, reportCurrency))
                }
            }
        }
        return rows
    }

    private fun drawFirstPageHeaderAndSummary(
        canvas: Canvas,
        report: Report,
        settings: ReportLayoutSettings,
        pageWidth: Int
    ): Float {
        val paint = Paint().apply { isAntiAlias = true }
        val theme = settings.colorTheme

        // Header Background Banner
        paint.color = Color.parseColor(theme.primaryBannerHex)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 90f, paint)

        // Brand & Company Title
        paint.color = Color.WHITE
        paint.textSize = 20f
        paint.isFakeBoldText = true
        val companyHeader = settings.companyName.ifBlank { "SPENTFLOW" }.uppercase()
        canvas.drawText(truncateString(companyHeader, 28), 30f, 42f, paint)

        paint.textSize = 10.5f
        paint.isFakeBoldText = false
        canvas.drawText("Corporate Expense & Travel Management", 30f, 62f, paint)

        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText("EXPENSE REPORT", pageWidth - 170f, 42f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Report ID: #${report.id}", pageWidth - 170f, 62f, paint)

        // Report Metadata Card
        paint.color = Color.parseColor("#F1F5F9")
        canvas.drawRoundRect(30f, 105f, (pageWidth - 30).toFloat(), 175f, 12f, 12f, paint)

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(truncateString(report.title, 60), 45f, 130f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#475569")
        val descText = if (report.description.isNotBlank()) report.description else "No description provided"
        canvas.drawText(truncateString(descText, 90), 45f, 148f, paint)

        val effectiveSubmitter = report.submitterName.takeIf { it.isNotBlank() && it != "John Doe" }
            ?: settings.submitterName.ifBlank { report.submitterName }
        canvas.drawText(
            "Submitted by: $effectiveSubmitter  |  Date: ${DateUtils.formatDate(report.createdAt)}  |  Status: ${report.status.label}",
            45f,
            164f,
            paint
        )

        // Totals Summary Box
        paint.color = Color.parseColor(theme.summaryBgHex)
        canvas.drawRoundRect(30f, 190f, (pageWidth - 30).toFloat(), 250f, 12f, 12f, paint)

        paint.color = Color.parseColor(theme.summaryTextHex)
        paint.textSize = 10f
        paint.isFakeBoldText = true
        val col2X = pageWidth * 0.38f
        val col3X = pageWidth * 0.70f
        canvas.drawText("TOTAL SPENT", 45f, 210f, paint)
        canvas.drawText("REIMBURSABLE AMOUNT", col2X, 210f, paint)
        canvas.drawText("ITEMS / RECEIPTS", col3X, 210f, paint)

        paint.textSize = 16f
        canvas.drawText(CurrencyUtils.formatAmount(report.totalAmount, report.currency), 45f, 235f, paint)
        canvas.drawText(CurrencyUtils.formatAmount(report.reimbursableAmount, report.currency), col2X, 235f, paint)
        canvas.drawText("${report.expenseCount} / ${report.receiptCount}", col3X, 235f, paint)

        // Section Label
        val yPos = 278f
        paint.color = Color.parseColor("#1E293B")
        paint.textSize = 12f
        paint.isFakeBoldText = true
        canvas.drawText("Itemized Expenses (${settings.groupingMode.label})", 30f, yPos, paint)

        return yPos + 12f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        report: Report,
        settings: ReportLayoutSettings,
        pageWidth: Int,
        pageNum: Int
    ): Float {
        val paint = Paint().apply { isAntiAlias = true }
        paint.color = Color.parseColor(settings.colorTheme.primaryBannerHex)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 50f, paint)

        paint.color = Color.WHITE
        paint.textSize = 13f
        paint.isFakeBoldText = true
        canvas.drawText("${truncateString(report.title, 45)} — Continued", 30f, 31f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Report #${report.id}  |  Page $pageNum", pageWidth - 150f, 31f, paint)

        return 70f
    }

    private fun drawTableHeader(
        canvas: Canvas,
        startY: Float,
        pageWidth: Int,
        settings: ReportLayoutSettings
    ): Float {
        val paint = Paint().apply { isAntiAlias = true }
        val isLandscape = settings.orientation == PdfOrientation.LANDSCAPE

        paint.color = Color.parseColor("#E2E8F0")
        canvas.drawRect(30f, startY, (pageWidth - 30).toFloat(), startY + 24f, paint)

        paint.color = Color.parseColor("#334155")
        paint.textSize = 9f
        paint.isFakeBoldText = true

        val cols = getColumnPositions(pageWidth, isLandscape)
        canvas.drawText("DATE", cols[0], startY + 16f, paint)
        canvas.drawText("MERCHANT", cols[1], startY + 16f, paint)
        canvas.drawText("CATEGORY", cols[2], startY + 16f, paint)
        canvas.drawText("PAYMENT", cols[3], startY + 16f, paint)
        if (isLandscape) {
            canvas.drawText("NOTES", cols[4], startY + 16f, paint)
            canvas.drawText("AMOUNT", cols[5], startY + 16f, paint)
            canvas.drawText("CONVERTED", cols[6], startY + 16f, paint)
        } else {
            canvas.drawText("AMOUNT", cols[4], startY + 16f, paint)
            canvas.drawText("CONVERTED", cols[5], startY + 16f, paint)
        }

        return startY + 24f
    }

    private fun getColumnPositions(pageWidth: Int, isLandscape: Boolean): FloatArray {
        return if (isLandscape) {
            floatArrayOf(
                38f,
                105f,
                265f,
                390f,
                495f,
                pageWidth - 175f,
                pageWidth - 95f
            )
        } else {
            floatArrayOf(
                38f,
                100f,
                240f,
                340f,
                pageWidth - 165f,
                pageWidth - 95f
            )
        }
    }

    private fun drawTableRow(
        canvas: Canvas,
        row: TablePrintRow,
        yPos: Float,
        pageWidth: Int,
        reportCurrency: String,
        settings: ReportLayoutSettings
    ) {
        val paint = Paint().apply { isAntiAlias = true }
        val isLandscape = settings.orientation == PdfOrientation.LANDSCAPE
        val cols = getColumnPositions(pageWidth, isLandscape)

        when (row) {
            is TablePrintRow.GroupHeader -> {
                paint.color = Color.parseColor(settings.colorTheme.groupHeaderBgHex)
                canvas.drawRect(30f, yPos, (pageWidth - 30).toFloat(), yPos + 22f, paint)

                paint.color = Color.parseColor(settings.colorTheme.summaryTextHex)
                paint.textSize = 9.5f
                paint.isFakeBoldText = true
                canvas.drawText("${row.title} (${row.itemCount} item${if (row.itemCount != 1) "s" else ""})", 38f, yPos + 15f, paint)
            }
            is TablePrintRow.ExpenseItem -> {
                val expense = row.expense
                if (row.isAltRow) {
                    paint.color = Color.parseColor("#F8FAFC")
                    canvas.drawRect(30f, yPos, (pageWidth - 30).toFloat(), yPos + 22f, paint)
                }

                paint.color = Color.parseColor("#0F172A")
                paint.textSize = 8.5f
                paint.isFakeBoldText = false

                val dateStr = DateUtils.formatDateShort(expense.date)
                val merchantStr = truncateString(expense.merchant, if (isLandscape) 30 else 22)
                val categoryStr = truncateString(expense.category.displayName, if (isLandscape) 22 else 16)
                val paymentStr = truncateString(expense.paymentMethod.label, if (isLandscape) 18 else 14)
                val originalAmountStr = "${CurrencyData.getCurrency(expense.currency).symbol}${String.format(java.util.Locale.US, "%.2f", expense.amount)}"
                val convertedAmount = CurrencyUtils.convertCurrency(expense.amount, expense.currency, reportCurrency)
                val convertedStr = CurrencyUtils.formatAmount(convertedAmount, reportCurrency)

                canvas.drawText(dateStr, cols[0], yPos + 15f, paint)
                canvas.drawText(merchantStr, cols[1], yPos + 15f, paint)
                canvas.drawText(categoryStr, cols[2], yPos + 15f, paint)
                canvas.drawText(paymentStr, cols[3], yPos + 15f, paint)

                if (isLandscape) {
                    val notesStr = truncateString(expense.notes.ifBlank { "—" }, 28)
                    canvas.drawText(notesStr, cols[4], yPos + 15f, paint)
                    canvas.drawText(originalAmountStr, cols[5], yPos + 15f, paint)
                    canvas.drawText(convertedStr, cols[6], yPos + 15f, paint)
                } else {
                    canvas.drawText(originalAmountStr, cols[4], yPos + 15f, paint)
                    canvas.drawText(convertedStr, cols[5], yPos + 15f, paint)
                }

                paint.color = Color.parseColor("#F1F5F9")
                canvas.drawLine(30f, yPos + 22f, (pageWidth - 30).toFloat(), yPos + 22f, paint)
            }
            is TablePrintRow.GroupSubtotal -> {
                paint.color = Color.parseColor("#F8FAFC")
                canvas.drawRect(30f, yPos, (pageWidth - 30).toFloat(), yPos + 24f, paint)

                paint.color = Color.parseColor("#334155")
                paint.textSize = 9f
                paint.isFakeBoldText = true
                canvas.drawText(row.label, cols[1], yPos + 16f, paint)

                val subtotalStr = CurrencyUtils.formatAmount(row.subtotal, row.currency)
                val convertedCol = if (isLandscape) cols[6] else cols[5]
                canvas.drawText(subtotalStr, convertedCol, yPos + 16f, paint)

                paint.color = Color.parseColor("#CBD5E1")
                canvas.drawLine(30f, yPos + 24f, (pageWidth - 30).toFloat(), yPos + 24f, paint)
            }
        }
    }

    private fun drawSignatureBlock(
        canvas: Canvas,
        startY: Float,
        pageWidth: Int,
        report: Report,
        settings: ReportLayoutSettings
    ) {
        val paint = Paint().apply { isAntiAlias = true }
        val boxWidth = (pageWidth - 80f) / 2f

        paint.color = Color.parseColor("#F8FAFC")
        canvas.drawRoundRect(30f, startY, (pageWidth - 30).toFloat(), startY + 65f, 8f, 8f, paint)

        paint.color = Color.parseColor("#94A3B8")
        paint.strokeWidth = 1f
        val lineY = startY + 42f
        // Submitter signature line
        canvas.drawLine(45f, lineY, 30f + boxWidth, lineY, paint)
        // Approver signature line
        val rightStart = 50f + boxWidth
        canvas.drawLine(rightStart, lineY, (pageWidth - 45).toFloat(), lineY, paint)

        paint.color = Color.parseColor("#475569")
        paint.textSize = 8.5f
        paint.isFakeBoldText = true
        val effectiveSubmitter = report.submitterName.takeIf { it.isNotBlank() && it != "John Doe" }
            ?: settings.submitterName.ifBlank { report.submitterName }
        canvas.drawText("Employee Signature ($effectiveSubmitter) & Date", 45f, startY + 56f, paint)
        canvas.drawText("Manager / Approver Signature & Date", rightStart, startY + 56f, paint)
    }

    private fun drawPageFooter(
        canvas: Canvas,
        pageWidth: Int,
        pageHeight: Int,
        pageNum: Int,
        settings: ReportLayoutSettings
    ) {
        val paint = Paint().apply {
            isAntiAlias = true
            color = Color.parseColor("#94A3B8")
            textSize = 8f
        }
        val companyFooter = settings.companyName.ifBlank { "SpentFlow App" }
        canvas.drawText("Generated by $companyFooter  |  ${settings.paperSize.name} ${settings.orientation.label}  |  Page $pageNum", 30f, pageHeight - 25f, paint)
    }

    private fun drawReceiptAppendixPage(
        context: Context,
        canvas: Canvas,
        receipts: List<ReceiptAttachmentItem>,
        pageNum: Int,
        pageWidth: Int,
        pageHeight: Int,
        settings: ReportLayoutSettings
    ) {
        val paint = Paint().apply { isAntiAlias = true }

        // Header
        paint.color = Color.parseColor(settings.colorTheme.primaryBannerHex)
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 50f, paint)

        paint.color = Color.WHITE
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText("ATTACHED RECEIPTS APPENDIX (${settings.receiptLayout.label})", 30f, 32f, paint)

        val contentTop = 68f
        val contentBottom = pageHeight - 45f
        val availableHeight = contentBottom - contentTop
        val availableWidth = pageWidth - 60f

        when (settings.receiptLayout) {
            ReceiptAppendixLayout.ONE_FULL_PAGE -> {
                val item = receipts.firstOrNull()
                if (item != null) {
                    drawSingleReceiptSlot(
                        context = context,
                        canvas = canvas,
                        item = item,
                        slotRect = RectF(30f, contentTop, 30f + availableWidth, contentBottom),
                        paint = paint
                    )
                }
            }
            ReceiptAppendixLayout.TWO_PER_PAGE -> {
                val slotHeight = (availableHeight - 20f) / 2f
                receipts.take(2).forEachIndexed { idx, item ->
                    val top = contentTop + idx * (slotHeight + 20f)
                    drawSingleReceiptSlot(
                        context = context,
                        canvas = canvas,
                        item = item,
                        slotRect = RectF(30f, top, 30f + availableWidth, top + slotHeight),
                        paint = paint
                    )
                }
            }
            ReceiptAppendixLayout.FOUR_GRID -> {
                val slotWidth = (availableWidth - 20f) / 2f
                val slotHeight = (availableHeight - 20f) / 2f
                receipts.take(4).forEachIndexed { idx, item ->
                    val col = idx % 2
                    val row = idx / 2
                    val left = 30f + col * (slotWidth + 20f)
                    val top = contentTop + row * (slotHeight + 20f)
                    drawSingleReceiptSlot(
                        context = context,
                        canvas = canvas,
                        item = item,
                        slotRect = RectF(left, top, left + slotWidth, top + slotHeight),
                        paint = paint
                    )
                }
            }
            ReceiptAppendixLayout.NONE -> Unit
        }

        drawPageFooter(canvas, pageWidth, pageHeight, pageNum, settings)
    }

    private fun drawSingleReceiptSlot(
        context: Context,
        canvas: Canvas,
        item: ReceiptAttachmentItem,
        slotRect: RectF,
        paint: Paint
    ) {
        val expense = item.expense

        // Card border/background
        paint.color = Color.parseColor("#F8FAFC")
        canvas.drawRoundRect(slotRect, 10f, 10f, paint)

        paint.color = Color.parseColor("#0F172A")
        paint.textSize = 10.5f
        paint.isFakeBoldText = true
        val photoSuffix = if (item.totalPhotos > 1) " (Photo ${item.photoIndex}/${item.totalPhotos})" else ""
        val headerTitle = truncateString("${expense.merchant} — ${CurrencyUtils.formatAmount(expense.amount, expense.currency)}$photoSuffix", 44)
        canvas.drawText(headerTitle, slotRect.left + 12f, slotRect.top + 18f, paint)

        paint.textSize = 8.5f
        paint.isFakeBoldText = false
        paint.color = Color.parseColor("#64748B")
        canvas.drawText(
            "Date: ${DateUtils.formatDateShort(expense.date)} | ${expense.category.displayName}",
            slotRect.left + 12f,
            slotRect.top + 32f,
            paint
        )

        val imageBox = RectF(
            slotRect.left + 12f,
            slotRect.top + 40f,
            slotRect.right - 12f,
            slotRect.bottom - 10f
        )

        val bitmap = loadBitmapFromUri(context, item.uri)
        if (bitmap != null) {
            val destRect = computeFitCenterRect(bitmap.width, bitmap.height, imageBox)
            canvas.drawBitmap(bitmap, null, destRect, paint)
            bitmap.recycle()
        } else {
            paint.color = Color.parseColor("#E2E8F0")
            canvas.drawRoundRect(imageBox, 6f, 6f, paint)
            paint.color = Color.parseColor("#64748B")
            canvas.drawText("Receipt image attachment available", imageBox.left + 14f, imageBox.centerY(), paint)
        }
    }

    private fun computeFitCenterRect(srcWidth: Int, srcHeight: Int, bounds: RectF): Rect {
        if (srcWidth <= 0 || srcHeight <= 0) {
            return Rect(bounds.left.toInt(), bounds.top.toInt(), bounds.right.toInt(), bounds.bottom.toInt())
        }
        val scale = min(bounds.width() / srcWidth.toFloat(), bounds.height() / srcHeight.toFloat())
        val scaledW = srcWidth * scale
        val scaledH = srcHeight * scale
        val left = bounds.left + (bounds.width() - scaledW) / 2f
        val top = bounds.top + (bounds.height() - scaledH) / 2f
        return Rect(left.toInt(), top.toInt(), (left + scaledW).toInt(), (top + scaledH).toInt())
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
