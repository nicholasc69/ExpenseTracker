package com.spentflow.tracker.ui.screens.reports

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PdfColorTheme
import com.spentflow.tracker.data.model.PdfGroupingMode
import com.spentflow.tracker.data.model.PdfOrientation
import com.spentflow.tracker.data.model.PdfPaperSize
import com.spentflow.tracker.data.model.ReceiptAppendixLayout
import com.spentflow.tracker.ui.adaptive.AdaptiveFormContainer
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.components.PdfPreviewModal
import com.spentflow.tracker.ui.components.ReceiptViewerDialog
import com.spentflow.tracker.ui.components.StatusBadge
import com.spentflow.tracker.ui.theme.AmberPending
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.ElectricBlue
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.ui.theme.PurpleBadge
import com.spentflow.tracker.utils.CurrencyUtils
import java.io.File

/**
 * Display modes for organizing and filtering expenses within [ReportDetailScreen].
 *
 * @property label Human-readable text shown on the corresponding filter chip.
 */
private enum class InAppExpenseViewMode(val label: String) {
    /** Lists all report expenses in reverse chronological order. */
    CHRONOLOGICAL("All (Date)"),
    /** Groups report expenses by [ExpenseCategory] with per-category subtotals. */
    BY_CATEGORY("By Category"),
    /** Lists only expenses marked as reimbursable in reverse chronological order. */
    REIMBURSABLE_ONLY("Reimbursable Only")
}

/**
 * Displays the full details of a single expense report, including financial totals, a category
 * breakdown chart, filterable expense items, an attached receipts gallery, and export controls.
 *
 * Supports customizing PDF layout preferences via a modal bottom sheet, previewing and sharing
 * generated PDF reports, exporting CSV files via [FileProvider], viewing multi-photo receipts
 * in a full-screen dialog, and deleting the report without removing its underlying expenses.
 *
 * @param reportId Identifier of the report to display.
 * @param viewModel ViewModel supplying report state, layout preferences, and export/delete actions.
 * @param onNavigateBack Invoked when navigating back or after deleting the report.
 * @param onNavigateToAddExpenseToReport Invoked with [reportId] when adding a new expense to this report.
 * @param onNavigateToEditExpense Invoked with an expense ID when the user selects an expense card to edit.
 * @param isEmbedded When `true`, hides the top bar back button for embedded two-pane presentation.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportDetailScreen(
    reportId: Long,
    viewModel: ReportViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAddExpenseToReport: (Long) -> Unit,
    onNavigateToEditExpense: (Long) -> Unit,
    isEmbedded: Boolean = false
) {
    val context = LocalContext.current
    val reportsState by viewModel.uiState.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val report = remember(reportsState.reports, reportId) {
        reportsState.reports.find { it.id == reportId }
    }
    val layoutSettings = reportsState.reportLayoutSettings

    if (report == null) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets(0),
                    title = { Text("Expense Report") },
                    navigationIcon = {
                        if (!isEmbedded) {
                            IconButton(onClick = onNavigateBack) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    }
                )
            }
        ) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                if (reportsState.isLoading) {
                    CircularProgressIndicator()
                } else {
                    Text("Report not found")
                }
            }
        }
        return
    }

    var pdfToPreviewPath by rememberSaveable { mutableStateOf<String?>(null) }
    val pdfToPreview = remember(pdfToPreviewPath) { pdfToPreviewPath?.let { File(it) }?.takeIf { it.exists() } }
    var viewerReceiptUris by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var viewerMerchantName by rememberSaveable { mutableStateOf("") }
    var showExportLayoutSheet by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var expenseViewModeName by rememberSaveable { mutableStateOf(InAppExpenseViewMode.CHRONOLOGICAL.name) }
    val expenseViewMode = InAppExpenseViewMode.entries.find { it.name == expenseViewModeName }
        ?: InAppExpenseViewMode.CHRONOLOGICAL

    val shareFileHelper = { file: File, mimeType: String, chooserTitle: String ->
        try {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No app available to share this file", Toast.LENGTH_LONG).show()
        } catch (_: Exception) {
            Toast.makeText(context, "Unable to share exported file", Toast.LENGTH_LONG).show()
        }
    }

    /** Exports the current report to CSV and opens the system share sheet on success. */
    fun triggerCsvExport() {
        viewModel.exportReportToCsv(report) { csvFile ->
            if (csvFile != null) {
                shareFileHelper(csvFile, "text/csv", "Share Expense Report CSV")
            } else {
                Toast.makeText(context, "Failed to export CSV report", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Generates a PDF using the active layout settings and opens the in-app preview modal. */
    fun triggerPdfPreview() {
        viewModel.exportReportToPdf(report, layoutSettings) { pdfFile ->
            if (pdfFile != null) {
                pdfToPreviewPath = pdfFile.absolutePath
            } else {
                Toast.makeText(context, "Failed to generate PDF report", Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Expense Report") },
            text = { Text("Delete \"${report.title}\"? Attached expenses will remain saved as unassigned expenses.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteReport(reportId)
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralWarning)
                ) {
                    Text("Delete", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (viewerReceiptUris.isNotEmpty()) {
        ReceiptViewerDialog(
            receiptUris = viewerReceiptUris,
            merchantName = viewerMerchantName.ifBlank { "Receipt Image" },
            onDismiss = {
                viewerReceiptUris = emptyList()
                viewerMerchantName = ""
            }
        )
    }

    pdfToPreview?.let { file ->
        PdfPreviewModal(
            pdfFile = file,
            onDismiss = { pdfToPreviewPath = null },
            onShare = {
                shareFileHelper(file, "application/pdf", "Share Expense Report PDF")
            }
        )
    }

    if (showExportLayoutSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExportLayoutSheet = false }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Export & Report Layout Options",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )

                Text(
                    text = "Paper Size & Orientation",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfPaperSize.entries.forEach { size ->
                        FilterChip(
                            selected = layoutSettings.paperSize == size,
                            onClick = { viewModel.updateReportLayoutSettings(layoutSettings.copy(paperSize = size)) },
                            label = { Text(size.label) }
                        )
                    }
                    PdfOrientation.entries.forEach { orient ->
                        FilterChip(
                            selected = layoutSettings.orientation == orient,
                            onClick = { viewModel.updateReportLayoutSettings(layoutSettings.copy(orientation = orient)) },
                            label = { Text(orient.label) }
                        )
                    }
                }

                Text(
                    text = "Expense Table Grouping",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfGroupingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = layoutSettings.groupingMode == mode,
                            onClick = { viewModel.updateReportLayoutSettings(layoutSettings.copy(groupingMode = mode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Text(
                    text = "Receipt Appendix Layout",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReceiptAppendixLayout.entries.forEach { recMode ->
                        FilterChip(
                            selected = layoutSettings.receiptLayout == recMode,
                            onClick = { viewModel.updateReportLayoutSettings(layoutSettings.copy(receiptLayout = recMode)) },
                            label = { Text(recMode.label) }
                        )
                    }
                }

                Text(
                    text = "PDF Color Theme",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PdfColorTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = layoutSettings.colorTheme == theme,
                            onClick = { viewModel.updateReportLayoutSettings(layoutSettings.copy(colorTheme = theme)) },
                            label = { Text(theme.label) }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Include Signature & Approval Block",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Switch(
                        checked = layoutSettings.includeSignatureBlock,
                        onCheckedChange = {
                            viewModel.updateReportLayoutSettings(layoutSettings.copy(includeSignatureBlock = it))
                        }
                    )
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            showExportLayoutSheet = false
                            triggerCsvExport()
                        },
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = AppIcons.TableView, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV")
                    }

                    Button(
                        onClick = {
                            showExportLayoutSheet = false
                            triggerPdfPreview()
                        },
                        enabled = !isExporting,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = AppIcons.PictureAsPdf, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview PDF", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    val tripsById = reportsState.tripsById
    val rateSyncTimestamp = reportsState.rateSyncTimestamp
    val reportTotal = remember(report, tripsById, rateSyncTimestamp) {
        report.totalAmount(tripsById)
    }
    val reportReimbursable = remember(report, tripsById, rateSyncTimestamp) {
        report.reimbursableAmount(tripsById)
    }
    val categoryTotals = remember(report, tripsById, rateSyncTimestamp) {
        report.expenses
            .groupBy { it.category }
            .mapValues { (_, list) ->
                CurrencyUtils.roundMoney(
                    list.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, tripsById, report.currency) }
                )
            }
            .entries
            .sortedByDescending { it.value }
    }
    val sortedExpenses = remember(report) {
        report.expenses.sortedByDescending { it.date }
    }
    val reimbursableExpenses = remember(sortedExpenses) {
        sortedExpenses.filter { it.isReimbursable }
    }
    val groupedByCategory = remember(sortedExpenses, report.currency, tripsById, rateSyncTimestamp) {
        sortedExpenses.groupBy { it.category }.map { (category, list) ->
            val subtotal = CurrencyUtils.roundMoney(
                list.sumOf { CurrencyUtils.convertExpenseToHomeCurrency(it, tripsById, report.currency) }
            )
            Triple(category, list, subtotal)
        }
    }
    val expensesWithReceipts = remember(sortedExpenses) {
        sortedExpenses.filter { it.receiptUris.isNotEmpty() }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text(report.title, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    if (!isEmbedded) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showExportLayoutSheet = true }, enabled = !isExporting) {
                        Icon(imageVector = AppIcons.Tune, contentDescription = "Customize Export Layout", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { triggerCsvExport() }, enabled = !isExporting) {
                        Icon(imageVector = AppIcons.TableView, contentDescription = "Export CSV", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { triggerPdfPreview() }, enabled = !isExporting) {
                        Icon(imageVector = AppIcons.PictureAsPdf, contentDescription = "Preview & Share PDF", tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(onClick = { showDeleteConfirm = true }, enabled = !isExporting) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Report", tint = CoralWarning)
                    }
                }
            )
        }
    ) { paddingValues ->
        AdaptiveFormContainer(
            modifier = Modifier.padding(paddingValues),
            maxWidth = if (isEmbedded) 960.dp else 760.dp
        ) {
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                if (isExporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                item(key = "top_spacer") { Spacer(modifier = Modifier.height(8.dp)) }

                // Summary Header Card
                item(key = "summary_header") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                StatusBadge(status = report.status)
                                val effectiveSubmitter = report.submitterName
                                    .takeIf { it.isNotBlank() && it != "John Doe" }
                                    ?: layoutSettings.submitterName.takeIf { it.isNotBlank() }
                                if (effectiveSubmitter != null) {
                                    Text(
                                        text = "Submitted by $effectiveSubmitter",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = report.title,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                            )

                            if (report.description.isNotBlank()) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = report.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Total Report Cost", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = CurrencyUtils.formatAmount(reportTotal, report.currency),
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Reimbursable Sum", style = MaterialTheme.typography.labelMedium)
                                    Text(
                                        text = CurrencyUtils.formatAmount(reportReimbursable, report.currency),
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    )
                                }
                            }

                            if (report.expenses.isNotEmpty() && reportTotal > 0.0) {
                                Spacer(modifier = Modifier.height(16.dp))

                                Text(
                                    text = "Category Breakdown",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                ) {
                                    categoryTotals.forEach { (category, amount) ->
                                        val weight = (amount / reportTotal).toFloat().coerceAtLeast(0.02f)
                                        Box(
                                            modifier = Modifier
                                                .weight(weight)
                                                .fillMaxHeight()
                                                .background(categoryColor(category))
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    categoryTotals.take(4).forEach { (category, amount) ->
                                        val pct = ((amount / reportTotal) * 100).toInt()
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .background(categoryColor(category), CircleShape)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "${category.displayName} ($pct%)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Included Expenses List Section + Grouping Filter Chips
                item(key = "expenses_section_header") {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Included Expenses (${report.expenseCount})",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            )

                            TextButton(onClick = { onNavigateToAddExpenseToReport(reportId) }) {
                                Icon(imageVector = Icons.Default.Add, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Expense")
                            }
                        }

                        if (report.expenses.isNotEmpty()) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(
                                    items = InAppExpenseViewMode.entries,
                                    key = { it.name }
                                ) { mode ->
                                    FilterChip(
                                        selected = expenseViewMode == mode,
                                        onClick = { expenseViewModeName = mode.name },
                                        label = { Text(mode.label) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (report.expenses.isEmpty()) {
                    item(key = "empty_expenses") {
                        Text(
                            text = "No expenses added to this report yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    when (expenseViewMode) {
                        InAppExpenseViewMode.CHRONOLOGICAL -> {
                            items(items = sortedExpenses, key = { it.id }) { expense ->
                                ExpenseCard(
                                    expense = expense,
                                    onClick = { onNavigateToEditExpense(expense.id) },
                                    homeCurrency = report.currency,
                                    trip = expense.tripId?.let { tripsById[it] }
                                )
                            }
                        }
                        InAppExpenseViewMode.REIMBURSABLE_ONLY -> {
                            if (reimbursableExpenses.isEmpty()) {
                                item(key = "no_reimbursable") {
                                    Text(
                                        text = "No reimbursable expenses in this report.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                items(items = reimbursableExpenses, key = { it.id }) { expense ->
                                    ExpenseCard(
                                        expense = expense,
                                        onClick = { onNavigateToEditExpense(expense.id) },
                                        homeCurrency = report.currency,
                                        trip = expense.tripId?.let { tripsById[it] }
                                    )
                                }
                            }
                        }
                        InAppExpenseViewMode.BY_CATEGORY -> {
                            groupedByCategory.forEach { (category, catExpenses, subtotal) ->
                                item(key = "cat_header_${category.name}") {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(
                                                MaterialTheme.colorScheme.surfaceVariant,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${category.displayName} (${catExpenses.size})",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = CurrencyUtils.formatAmount(subtotal, report.currency),
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        )
                                    }
                                }
                                items(items = catExpenses, key = { it.id }) { expense ->
                                    ExpenseCard(
                                        expense = expense,
                                        onClick = { onNavigateToEditExpense(expense.id) },
                                        homeCurrency = report.currency,
                                        trip = expense.tripId?.let { tripsById[it] }
                                    )
                                }
                            }
                        }
                    }
                }

                // Attached Receipts Gallery Section
                if (expensesWithReceipts.isNotEmpty()) {
                    item(key = "receipts_header") {
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Attached Receipts (${expensesWithReceipts.size})",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    item(key = "receipts_gallery") {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(items = expensesWithReceipts, key = { it.id }) { exp ->
                                Card(
                                    modifier = Modifier
                                        .size(width = 130.dp, height = 170.dp)
                                        .clickable {
                                            viewerReceiptUris = exp.receiptUris
                                            viewerMerchantName = exp.merchant
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        AsyncImage(
                                            model = exp.receiptUris.first(),
                                            contentDescription = "Receipt Image",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (exp.receiptUris.size > 1) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                                    .background(
                                                        color = Color.Black.copy(alpha = 0.75f),
                                                        shape = RoundedCornerShape(8.dp)
                                                    )
                                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                                            ) {
                                                Text(
                                                    text = "${exp.receiptUris.size} photos",
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        color = EmeraldPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 10.sp
                                                    )
                                                )
                                            }
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .align(Alignment.BottomCenter)
                                                .background(Color.Black.copy(alpha = 0.7f))
                                                .padding(6.dp)
                                        ) {
                                            Column {
                                                Text(
                                                    text = exp.merchant,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, color = Color.White),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = CurrencyUtils.formatAmount(exp.amount, exp.currency),
                                                    style = MaterialTheme.typography.labelSmall.copy(color = EmeraldPrimary, fontWeight = FontWeight.Bold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(30.dp)) }
                }
            }
        }
    }
}

/**
 * Returns the accent [Color] used to represent [category] in the category breakdown bar and legend.
 *
 * @param category Expense category to map to a chart color.
 * @return Distinct color corresponding to [category].
 */
private fun categoryColor(category: ExpenseCategory): Color {
    return when (category) {
        ExpenseCategory.FOOD_DINING -> EmeraldPrimary
        ExpenseCategory.TRAVEL -> ElectricBlue
        ExpenseCategory.LODGING -> PurpleBadge
        ExpenseCategory.OFFICE_SUPPLIES -> AmberPending
        ExpenseCategory.UTILITIES -> CoralWarning
        ExpenseCategory.SOFTWARE_SERVICES -> Color(0xFF06B6D4)
        ExpenseCategory.ENTERTAINMENT -> Color(0xFFEC4899)
        ExpenseCategory.MILEAGE -> Color(0xFF10B981)
        ExpenseCategory.OTHER -> Color(0xFF64748B)
    }
}
