package com.spentflow.tracker.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.util.Log
import androidx.core.graphics.toColorInt
import androidx.core.net.toUri
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.model.CurrencyData
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.PdfColorTheme
import com.spentflow.tracker.data.model.PdfGroupingMode
import com.spentflow.tracker.data.model.PdfOrientation
import com.spentflow.tracker.data.model.ReceiptAppendixLayout
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.min

object PdfExporter {

    private const val TAG = "PdfExporter"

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

    private class ResolvedColors(theme: PdfColorTheme) {
        val primaryBanner: Int = theme.primaryBannerHex.toColorInt()
        val summaryBg: Int = theme.summaryBgHex.toColorInt()
        val summaryText: Int = theme.summaryTextHex.toColorInt()
        val groupHeaderBg: Int = theme.groupHeaderBgHex.toColorInt()
        val slate50: Int = "#F8FAFC".toColorInt()
        val slate100: Int = "#F1F5F9".toColorInt()
        val slate200: Int = "#E2E8F0".toColorInt()
        val slate300: Int = "#CBD5E1".toColorInt()
        val slate400: Int = "#94A3B8".toColorInt()
        val slate500: Int = "#64748B".toColorInt()
        val slate600: Int = "#475569".toColorInt()
        val slate700: Int = "#334155".toColorInt()
        val slate800: Int = "#1E293B".toColorInt()
        val slate900: Int = "#0F172A".toColorInt()
    }

    suspend fun generatePdfReport(
        context: Context,
        report: Report,
        expenses: List<Expense>,
        layoutOverride: ReportLayoutSettings? = null
    ): File? = withContext(Dispatchers.IO) {
        ReceiptImageStorage.cleanupStaleExports(context)

        val settings = layoutOverride ?: ReportSettingsStore.load(context)
        val colors = ResolvedColors(settings.colorTheme)
        val paint = Paint().apply { isAntiAlias = true }
        val pageWidth = settings.pageWidth
        val pageHeight = settings.pageHeight

        val pdfDocument = PdfDocument()
        var outputFile: File? = null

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
                    drawFirstPageHeaderAndSummary(canvas, paint, colors, report, settings, pageWidth)
                } else {
                    drawContinuationHeader(canvas, paint, colors, report, pageWidth, pageNum)
                }

                if (tableRows.isNotEmpty() && rowIndex < tableRows.size) {
                    yPos = drawTableHeader(canvas, paint, colors, yPos, pageWidth, settings)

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

                        drawTableRow(canvas, paint, colors, row, yPos, pageWidth, report.currency, settings)
                        yPos += rowHeight
                        rowIndex++
                    }
                } else if (tableRows.isEmpty() && pageNum == 1) {
                    paint.color = colors.slate500
                    paint.textSize = 10f
                    paint.isFakeBoldText = false
                    paint.textAlign = Paint.Align.LEFT
                    canvas.drawText("No expenses attached to this report.", 30f, yPos + 20f, paint)
                    yPos += 40f
                }

                val allRowsDone = rowIndex >= tableRows.size
                var signatureDrawn = !settings.includeSignatureBlock
                if (allRowsDone && settings.includeSignatureBlock) {
                    if (yPos + signatureReserve <= pageHeight - footerReserve) {
                        drawSignatureBlock(canvas, paint, colors, yPos + 20f, pageWidth, report, settings)
                        signatureDrawn = true
                    }
                }

                drawPageFooter(canvas, paint, colors, pageWidth, pageHeight, pageNum, settings)
                pdfDocument.finishPage(page)
                pageNum++

                if (allRowsDone && !signatureDrawn) {
                    val sigPageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    val sigPage = pdfDocument.startPage(sigPageInfo)
                    val sigY = drawContinuationHeader(sigPage.canvas, paint, colors, report, pageWidth, pageNum)
                    drawSignatureBlock(sigPage.canvas, paint, colors, sigY + 10f, pageWidth, report, settings)
                    drawPageFooter(sigPage.canvas, paint, colors, pageWidth, pageHeight, pageNum, settings)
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
                        val pageBitmaps = mutableListOf<Bitmap>()
                        try {
                            drawReceiptAppendixPage(
                                context = context,
                                canvas = receiptPage.canvas,
                                paint = paint,
                                colors = colors,
                                receipts = receiptChunk,
                                pageNum = pageNum,
                                pageWidth = pageWidth,
                                pageHeight = pageHeight,
                                settings = settings,
                                pageBitmaps = pageBitmaps
                            )
                            // Flush page content BEFORE recycling bitmaps referenced by the PDF canvas
                            pdfDocument.finishPage(receiptPage)
                        } finally {
                            pageBitmaps.forEach { bmp ->
                                if (!bmp.isRecycled) bmp.recycle()
                            }
                        }
                        pageNum++
                    }
                }
            }

            val exportsDir = File(context.cacheDir, "exports").apply { mkdirs() }
            val fileName = "Expense_Report_${report.id}_${System.currentTimeMillis()}.pdf"
            val file = File(exportsDir, fileName)
            outputFile = file

            FileOutputStream(file).use { outputStream ->
                pdfDocument.writeTo(outputStream)
                outputStream.flush()
            }

            file
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) {
                Log.w(TAG, "Failed to generate PDF report: ${e.javaClass.simpleName}")
            }
            outputFile?.delete()
            null
        } catch (_: OutOfMemoryError) {
            outputFile?.delete()
            null
        } finally {
            pdfDocument.close()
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
                    val subtotal = CurrencyUtils.roundMoney(
                        groupExpenses.sumOf {
                            CurrencyUtils.convertCurrency(it.amount, it.currency, reportCurrency)
                        }
                    )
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
                    val subtotal = CurrencyUtils.roundMoney(
                        groupExpenses.sumOf {
                            CurrencyUtils.convertCurrency(it.amount, it.currency, reportCurrency)
                        }
                    )
                    rows.add(TablePrintRow.GroupSubtotal("${method.label} Subtotal", subtotal, reportCurrency))
                }
            }
        }
        return rows
    }

    private fun resolveSubmitter(report: Report, settings: ReportLayoutSettings): String {
        return report.submitterName.trim().takeIf { it.isNotEmpty() && it != "John Doe" }
            ?: settings.submitterName.trim().takeIf { it.isNotEmpty() }
            ?: "Unassigned"
    }

    private fun drawFirstPageHeaderAndSummary(
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        report: Report,
        settings: ReportLayoutSettings,
        pageWidth: Int
    ): Float {
        paint.textAlign = Paint.Align.LEFT

        // Header Background Banner
        paint.color = colors.primaryBanner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 90f, paint)

        // Brand & Company Title
        paint.color = Color.WHITE
        paint.textSize = 20f
        paint.isFakeBoldText = true
        val companyHeader = settings.companyName.ifBlank { "SPENTFLOW" }.uppercase()
        canvas.drawText(ellipsize(companyHeader, paint, pageWidth - 220f), 30f, 42f, paint)

        paint.textSize = 10.5f
        paint.isFakeBoldText = false
        canvas.drawText("Corporate Expense & Travel Management", 30f, 62f, paint)

        paint.textAlign = Paint.Align.RIGHT
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText("EXPENSE REPORT", pageWidth - 30f, 42f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        canvas.drawText("Report ID: #${report.id}", pageWidth - 30f, 62f, paint)
        paint.textAlign = Paint.Align.LEFT

        // Report Metadata Card
        paint.color = colors.slate100
        canvas.drawRoundRect(30f, 105f, (pageWidth - 30).toFloat(), 175f, 12f, 12f, paint)

        val cardTextMaxW = (pageWidth - 90).toFloat()
        paint.color = colors.slate900
        paint.textSize = 14f
        paint.isFakeBoldText = true
        canvas.drawText(ellipsize(report.title, paint, cardTextMaxW), 45f, 130f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        paint.color = colors.slate600
        val descText = if (report.description.isNotBlank()) report.description else "No description provided"
        canvas.drawText(ellipsize(descText, paint, cardTextMaxW), 45f, 148f, paint)

        val effectiveSubmitter = resolveSubmitter(report, settings)
        val metaLine = "Submitted by: $effectiveSubmitter  |  Date: ${DateUtils.formatDate(report.createdAt)}  |  Status: ${report.status.label}"
        canvas.drawText(ellipsize(metaLine, paint, cardTextMaxW), 45f, 164f, paint)

        // Totals Summary Box
        paint.color = colors.summaryBg
        canvas.drawRoundRect(30f, 190f, (pageWidth - 30).toFloat(), 250f, 12f, 12f, paint)

        paint.color = colors.summaryText
        paint.textSize = 10f
        paint.isFakeBoldText = true
        val col2X = pageWidth * 0.38f
        val col3X = pageWidth * 0.70f
        canvas.drawText("TOTAL SPENT", 45f, 210f, paint)
        canvas.drawText("REIMBURSABLE AMOUNT", col2X, 210f, paint)
        canvas.drawText("ITEMS / RECEIPTS", col3X, 210f, paint)

        paint.textSize = 15f
        canvas.drawText(
            ellipsize(CurrencyUtils.formatAmount(report.totalAmount, report.currency), paint, col2X - 55f),
            45f,
            235f,
            paint
        )
        canvas.drawText(
            ellipsize(CurrencyUtils.formatAmount(report.reimbursableAmount, report.currency), paint, col3X - col2X - 10f),
            col2X,
            235f,
            paint
        )
        canvas.drawText("${report.expenseCount} / ${report.receiptCount}", col3X, 235f, paint)

        // Section Label
        val yPos = 278f
        paint.color = colors.slate800
        paint.textSize = 12f
        paint.isFakeBoldText = true
        canvas.drawText("Itemized Expenses (${settings.groupingMode.label})", 30f, yPos, paint)

        return yPos + 12f
    }

    private fun drawContinuationHeader(
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        report: Report,
        pageWidth: Int,
        pageNum: Int
    ): Float {
        paint.color = colors.primaryBanner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 50f, paint)

        paint.color = Color.WHITE
        paint.textSize = 13f
        paint.isFakeBoldText = true
        paint.textAlign = Paint.Align.LEFT
        canvas.drawText(ellipsize("${report.title} — Continued", paint, pageWidth - 200f), 30f, 31f, paint)

        paint.textSize = 10f
        paint.isFakeBoldText = false
        paint.textAlign = Paint.Align.RIGHT
        canvas.drawText("Report #${report.id}  |  Page $pageNum", pageWidth - 30f, 31f, paint)
        paint.textAlign = Paint.Align.LEFT

        return 70f
    }

    private fun drawTableHeader(
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        startY: Float,
        pageWidth: Int,
        settings: ReportLayoutSettings
    ): Float {
        val isLandscape = settings.orientation == PdfOrientation.LANDSCAPE

        paint.color = colors.slate200
        canvas.drawRect(30f, startY, (pageWidth - 30).toFloat(), startY + 24f, paint)

        paint.color = colors.slate700
        paint.textSize = 9f
        paint.isFakeBoldText = true
        paint.textAlign = Paint.Align.LEFT

        val cols = getColumnPositions(pageWidth, isLandscape)
        canvas.drawText("DATE", cols[0], startY + 16f, paint)
        canvas.drawText("MERCHANT", cols[1], startY + 16f, paint)
        canvas.drawText("CATEGORY", cols[2], startY + 16f, paint)
        canvas.drawText("PAYMENT", cols[3], startY + 16f, paint)
        if (isLandscape) {
            canvas.drawText("NOTES", cols[4], startY + 16f, paint)
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("AMOUNT", cols[5], startY + 16f, paint)
            canvas.drawText("CONVERTED", cols[6], startY + 16f, paint)
        } else {
            paint.textAlign = Paint.Align.RIGHT
            canvas.drawText("AMOUNT", cols[4], startY + 16f, paint)
            canvas.drawText("CONVERTED", cols[5], startY + 16f, paint)
        }
        paint.textAlign = Paint.Align.LEFT

        return startY + 24f
    }

    private fun getColumnPositions(pageWidth: Int, isLandscape: Boolean): FloatArray {
        return if (isLandscape) {
            // Left edges for text cols 0..4, Right edges for numeric cols 5..6
            floatArrayOf(
                38f,
                105f,
                265f,
                390f,
                495f,
                pageWidth - 115f,
                pageWidth - 38f
            )
        } else {
            // Left edges for text cols 0..3, Right edges for numeric cols 4..5
            floatArrayOf(
                38f,
                98f,
                232f,
                326f,
                pageWidth - 112f,
                pageWidth - 38f
            )
        }
    }

    private fun drawTableRow(
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        row: TablePrintRow,
        yPos: Float,
        pageWidth: Int,
        reportCurrency: String,
        settings: ReportLayoutSettings
    ) {
        val isLandscape = settings.orientation == PdfOrientation.LANDSCAPE
        val cols = getColumnPositions(pageWidth, isLandscape)
        paint.textAlign = Paint.Align.LEFT

        when (row) {
            is TablePrintRow.GroupHeader -> {
                paint.color = colors.groupHeaderBg
                canvas.drawRect(30f, yPos, (pageWidth - 30).toFloat(), yPos + 22f, paint)

                paint.color = colors.summaryText
                paint.textSize = 9.5f
                paint.isFakeBoldText = true
                val headerText = "${row.title} (${row.itemCount} item${if (row.itemCount != 1) "s" else ""})"
                canvas.drawText(ellipsize(headerText, paint, pageWidth - 80f), 38f, yPos + 15f, paint)
            }
            is TablePrintRow.ExpenseItem -> {
                val expense = row.expense
                if (row.isAltRow) {
                    paint.color = colors.slate50
                    canvas.drawRect(30f, yPos, (pageWidth - 30).toFloat(), yPos + 22f, paint)
                }

                paint.color = colors.slate900
                paint.textSize = 8.5f
                paint.isFakeBoldText = false

                val dateStr = DateUtils.formatDateShort(expense.date)
                val originalAmountStr =
                    "${CurrencyData.getCurrency(expense.currency).symbol}${String.format(Locale.US, "%.2f", expense.amount)}"
                val convertedAmount = CurrencyUtils.roundMoney(
                    CurrencyUtils.convertCurrency(expense.amount, expense.currency, reportCurrency)
                )
                val convertedStr = CurrencyUtils.formatAmount(convertedAmount, reportCurrency)

                canvas.drawText(ellipsize(dateStr, paint, cols[1] - cols[0] - 6f), cols[0], yPos + 15f, paint)
                canvas.drawText(ellipsize(expense.merchant, paint, cols[2] - cols[1] - 6f), cols[1], yPos + 15f, paint)
                canvas.drawText(ellipsize(expense.category.displayName, paint, cols[3] - cols[2] - 6f), cols[2], yPos + 15f, paint)

                if (isLandscape) {
                    canvas.drawText(ellipsize(expense.paymentMethod.label, paint, cols[4] - cols[3] - 6f), cols[3], yPos + 15f, paint)
                    val notesStr = expense.notes.ifBlank { "—" }
                    val notesMaxW = (cols[5] - 80f - cols[4]).coerceAtLeast(40f)
                    canvas.drawText(ellipsize(notesStr, paint, notesMaxW), cols[4], yPos + 15f, paint)

                    paint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(ellipsize(originalAmountStr, paint, 76f), cols[5], yPos + 15f, paint)
                    canvas.drawText(ellipsize(convertedStr, paint, 72f), cols[6], yPos + 15f, paint)
                } else {
                    val paymentMaxW = (cols[4] - 78f - cols[3]).coerceAtLeast(40f)
                    canvas.drawText(ellipsize(expense.paymentMethod.label, paint, paymentMaxW), cols[3], yPos + 15f, paint)

                    paint.textAlign = Paint.Align.RIGHT
                    canvas.drawText(ellipsize(originalAmountStr, paint, 72f), cols[4], yPos + 15f, paint)
                    canvas.drawText(ellipsize(convertedStr, paint, 70f), cols[5], yPos + 15f, paint)
                }
                paint.textAlign = Paint.Align.LEFT

                paint.color = colors.slate100
                canvas.drawLine(30f, yPos + 22f, (pageWidth - 30).toFloat(), yPos + 22f, paint)
            }
            is TablePrintRow.GroupSubtotal -> {
                paint.color = colors.slate50
                canvas.drawRect(30f, yPos, (pageWidth - 30).toFloat(), yPos + 24f, paint)

                paint.color = colors.slate700
                paint.textSize = 9f
                paint.isFakeBoldText = true
                canvas.drawText(ellipsize(row.label, paint, pageWidth - 220f), cols[1], yPos + 16f, paint)

                val subtotalStr = CurrencyUtils.formatAmount(row.subtotal, row.currency)
                val convertedCol = if (isLandscape) cols[6] else cols[5]
                paint.textAlign = Paint.Align.RIGHT
                canvas.drawText(ellipsize(subtotalStr, paint, 110f), convertedCol, yPos + 16f, paint)
                paint.textAlign = Paint.Align.LEFT

                paint.color = colors.slate300
                canvas.drawLine(30f, yPos + 24f, (pageWidth - 30).toFloat(), yPos + 24f, paint)
            }
        }
    }

    private fun drawSignatureBlock(
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        startY: Float,
        pageWidth: Int,
        report: Report,
        settings: ReportLayoutSettings
    ) {
        val boxWidth = (pageWidth - 80f) / 2f
        paint.textAlign = Paint.Align.LEFT

        paint.color = colors.slate50
        canvas.drawRoundRect(30f, startY, (pageWidth - 30).toFloat(), startY + 65f, 8f, 8f, paint)

        paint.color = colors.slate400
        paint.strokeWidth = 1f
        val lineY = startY + 42f
        canvas.drawLine(45f, lineY, 30f + boxWidth, lineY, paint)
        val rightStart = 50f + boxWidth
        canvas.drawLine(rightStart, lineY, (pageWidth - 45).toFloat(), lineY, paint)

        paint.color = colors.slate600
        paint.textSize = 8.5f
        paint.isFakeBoldText = true
        val effectiveSubmitter = resolveSubmitter(report, settings)
        val leftLabel = "Employee Signature ($effectiveSubmitter) & Date"
        canvas.drawText(ellipsize(leftLabel, paint, boxWidth - 20f), 45f, startY + 56f, paint)
        canvas.drawText(
            ellipsize("Manager / Approver Signature & Date", paint, boxWidth - 20f),
            rightStart,
            startY + 56f,
            paint
        )
    }

    private fun drawPageFooter(
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        pageWidth: Int,
        pageHeight: Int,
        pageNum: Int,
        settings: ReportLayoutSettings
    ) {
        paint.color = colors.slate400
        paint.textSize = 8f
        paint.isFakeBoldText = false
        paint.textAlign = Paint.Align.LEFT
        val companyFooter = settings.companyName.ifBlank { "SpentFlow App" }
        val footerText = "Generated by $companyFooter  |  ${settings.paperSize.name} ${settings.orientation.label}  |  Page $pageNum"
        canvas.drawText(ellipsize(footerText, paint, (pageWidth - 60).toFloat()), 30f, pageHeight - 25f, paint)
    }

    private fun drawReceiptAppendixPage(
        context: Context,
        canvas: Canvas,
        paint: Paint,
        colors: ResolvedColors,
        receipts: List<ReceiptAttachmentItem>,
        pageNum: Int,
        pageWidth: Int,
        pageHeight: Int,
        settings: ReportLayoutSettings,
        pageBitmaps: MutableList<Bitmap>
    ) {
        paint.textAlign = Paint.Align.LEFT
        paint.color = colors.primaryBanner
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 50f, paint)

        paint.color = Color.WHITE
        paint.textSize = 14f
        paint.isFakeBoldText = true
        val header = "ATTACHED RECEIPTS APPENDIX (${settings.receiptLayout.label})"
        canvas.drawText(ellipsize(header, paint, (pageWidth - 60).toFloat()), 30f, 32f, paint)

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
                        paint = paint,
                        colors = colors,
                        pageBitmaps = pageBitmaps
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
                        paint = paint,
                        colors = colors,
                        pageBitmaps = pageBitmaps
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
                        paint = paint,
                        colors = colors,
                        pageBitmaps = pageBitmaps
                    )
                }
            }
            ReceiptAppendixLayout.NONE -> Unit
        }

        drawPageFooter(canvas, paint, colors, pageWidth, pageHeight, pageNum, settings)
    }

    private fun drawSingleReceiptSlot(
        context: Context,
        canvas: Canvas,
        item: ReceiptAttachmentItem,
        slotRect: RectF,
        paint: Paint,
        colors: ResolvedColors,
        pageBitmaps: MutableList<Bitmap>
    ) {
        val expense = item.expense
        val textMaxW = (slotRect.width() - 24f).coerceAtLeast(40f)
        paint.textAlign = Paint.Align.LEFT

        paint.color = colors.slate50
        canvas.drawRoundRect(slotRect, 10f, 10f, paint)

        paint.color = colors.slate900
        paint.textSize = 10.5f
        paint.isFakeBoldText = true
        val photoSuffix = if (item.totalPhotos > 1) " (Photo ${item.photoIndex}/${item.totalPhotos})" else ""
        val headerTitle = "${expense.merchant} — ${CurrencyUtils.formatAmount(expense.amount, expense.currency)}$photoSuffix"
        canvas.drawText(ellipsize(headerTitle, paint, textMaxW), slotRect.left + 12f, slotRect.top + 18f, paint)

        paint.textSize = 8.5f
        paint.isFakeBoldText = false
        paint.color = colors.slate500
        val subHeader = "Date: ${DateUtils.formatDateShort(expense.date)} | ${expense.category.displayName}"
        canvas.drawText(ellipsize(subHeader, paint, textMaxW), slotRect.left + 12f, slotRect.top + 32f, paint)

        val imageBox = RectF(
            slotRect.left + 12f,
            slotRect.top + 40f,
            slotRect.right - 12f,
            slotRect.bottom - 10f
        )

        val targetMaxDim = (maxOf(imageBox.width(), imageBox.height()) * 2.5f).toInt().coerceIn(400, 1600)
        val bitmap = CameraCaptureHelper.decodeSampledBitmap(context, item.uri.toUri(), maxDimension = targetMaxDim)
        if (bitmap != null) {
            pageBitmaps.add(bitmap)
            val destRect = computeFitCenterRect(bitmap.width, bitmap.height, imageBox)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(bitmap, null, destRect, bitmapPaint)
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 0.75f
                color = colors.slate300
            }
            canvas.drawRect(destRect, borderPaint)
        } else {
            paint.color = colors.slate200
            canvas.drawRoundRect(imageBox, 6f, 6f, paint)
            paint.color = colors.slate500
            canvas.drawText(
                ellipsize("Receipt image attachment unavailable", paint, imageBox.width() - 28f),
                imageBox.left + 14f,
                imageBox.centerY(),
                paint
            )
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

    private fun ellipsize(raw: String, paint: Paint, maxWidthPx: Float): String {
        val singleLine = raw.replace('\r', ' ').replace('\n', ' ').trim()
        if (singleLine.isEmpty() || maxWidthPx <= 0f) return ""
        if (paint.measureText(singleLine) <= maxWidthPx) return singleLine
        val ellipsis = "…"
        val ellipsisWidth = paint.measureText(ellipsis)
        val available = (maxWidthPx - ellipsisWidth).coerceAtLeast(0f)
        val count = paint.breakText(singleLine, true, available, null)
        return if (count <= 0) "" else singleLine.substring(0, count).trimEnd() + ellipsis
    }
}
