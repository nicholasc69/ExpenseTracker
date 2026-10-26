package com.spentflow.tracker.ui.screens.reports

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
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.TableView
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import coil.compose.AsyncImage
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PdfColorTheme
import com.spentflow.tracker.data.model.PdfGroupingMode
import com.spentflow.tracker.data.model.PdfOrientation
import com.spentflow.tracker.data.model.PdfPaperSize
import com.spentflow.tracker.data.model.ReceiptAppendixLayout
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.components.PdfPreviewModal
import com.spentflow.tracker.ui.components.ReceiptViewerDialog
import com.spentflow.tracker.ui.components.StatusBadge
import com.spentflow.tracker.ui.theme.AmberPending
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.ElectricBlue
import com.spentflow.tracker.ui.theme.EmeraldDark
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.ui.theme.PurpleBadge
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.PdfExporter
import java.io.File

private enum class InAppExpenseViewMode(val label: String) {
    CHRONOLOGICAL("All (Date)"),
    BY_CATEGORY("By Category"),
    REIMBURSABLE_ONLY("Reimbursable Only")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ReportDetailScreen(
    reportId: Long,
    viewModel: ReportViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAddExpenseToReport: (Long) -> Unit,
    onNavigateToEditExpense: (Long) -> Unit
) {
    val context = LocalContext.current
    val reportsState by viewModel.uiState.collectAsState()
    val report = reportsState.reports.find { it.id == reportId }
    val layoutSettings = reportsState.reportLayoutSettings

    if (report == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Report not found")
        }
        return
    }

    var pdfToPreview by remember { mutableStateOf<File?>(null) }
    var activeReceiptsForViewer by remember { mutableStateOf<Pair<List<String>, String>?>(null) }
    var showExportLayoutSheet by remember { mutableStateOf(false) }
    var expenseViewMode by remember { mutableStateOf(InAppExpenseViewMode.CHRONOLOGICAL) }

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
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        } catch (e: Exception) {
            Toast.makeText(context, "Saved: ${file.name}", Toast.LENGTH_LONG).show()
        }
    }

    if (activeReceiptsForViewer != null) {
        ReceiptViewerDialog(
            receiptUris = activeReceiptsForViewer!!.first,
            merchantName = activeReceiptsForViewer!!.second,
            onDismiss = { activeReceiptsForViewer = null }
        )
    }

    if (pdfToPreview != null) {
        PdfPreviewModal(
            pdfFile = pdfToPreview!!,
            onDismiss = { pdfToPreview = null },
            onShare = {
                shareFileHelper(pdfToPreview!!, "application/pdf", "Share Expense Report PDF")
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
                            onClick = { viewModel.updateReportLayoutSettings(context, layoutSettings.copy(paperSize = size)) },
                            label = { Text(size.label) }
                        )
                    }
                    PdfOrientation.entries.forEach { orient ->
                        FilterChip(
                            selected = layoutSettings.orientation == orient,
                            onClick = { viewModel.updateReportLayoutSettings(context, layoutSettings.copy(orientation = orient)) },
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
                            onClick = { viewModel.updateReportLayoutSettings(context, layoutSettings.copy(groupingMode = mode)) },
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
                            onClick = { viewModel.updateReportLayoutSettings(context, layoutSettings.copy(receiptLayout = recMode)) },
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
                            onClick = { viewModel.updateReportLayoutSettings(context, layoutSettings.copy(colorTheme = theme)) },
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
                            viewModel.updateReportLayoutSettings(context, layoutSettings.copy(includeSignatureBlock = it))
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
                            val csvFile = viewModel.exportReportToCsv(context, report)
                            if (csvFile != null) {
                                shareFileHelper(csvFile, "text/csv", "Share Expense Report CSV")
                            } else {
                                Toast.makeText(context, "Failed to export CSV report", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.TableView, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export CSV")
                    }

                    Button(
                        onClick = {
                            showExportLayoutSheet = false
                            val pdfFile = PdfExporter.generatePdfReport(context, report, report.expenses, layoutSettings)
                            if (pdfFile != null) {
                                pdfToPreview = pdfFile
                            } else {
                                Toast.makeText(context, "Failed to generate PDF report", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Preview PDF", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(report.title, fontWeight = FontWeight.Bold, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showExportLayoutSheet = true }
                    ) {
                        Icon(imageVector = Icons.Default.Tune, contentDescription = "Customize Export Layout", tint = MaterialTheme.colorScheme.primary)
                    }

                    IconButton(
                        onClick = {
                            val csvFile = viewModel.exportReportToCsv(context, report)
                            if (csvFile != null) {
                                shareFileHelper(csvFile, "text/csv", "Share Expense Report CSV")
                            } else {
                                Toast.makeText(context, "Failed to export CSV report", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.TableView, contentDescription = "Export CSV", tint = MaterialTheme.colorScheme.primary)
                    }

                    IconButton(
                        onClick = {
                            val pdfFile = PdfExporter.generatePdfReport(context, report, report.expenses, layoutSettings)
                            if (pdfFile != null) {
                                pdfToPreview = pdfFile
                            } else {
                                Toast.makeText(context, "Failed to generate PDF report", Toast.LENGTH_SHORT).show()
                            }
                        }
                    ) {
                        Icon(imageVector = Icons.Default.PictureAsPdf, contentDescription = "Preview & Share PDF", tint = MaterialTheme.colorScheme.primary)
                    }

                    IconButton(
                        onClick = {
                            viewModel.deleteReport(reportId)
                            onNavigateBack()
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Report", tint = CoralWarning)
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Summary Header Card
            item {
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
                            val effectiveSubmitter = report.submitterName.takeIf { it.isNotBlank() && it != "John Doe" }
                                ?: layoutSettings.submitterName.ifBlank { report.submitterName }
                            Text(
                                text = "Submitted by $effectiveSubmitter",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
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
                                    text = CurrencyUtils.formatAmount(report.totalAmount, report.currency),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text("Reimbursable Sum", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = CurrencyUtils.formatAmount(report.reimbursableAmount, report.currency),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldDark
                                    )
                                )
                            }
                        }

                        // Category Breakdown Mini-Bar
                        if (report.expenses.isNotEmpty() && report.totalAmount > 0) {
                            Spacer(modifier = Modifier.height(16.dp))
                            val categoryTotals = report.expenses
                                .groupBy { it.category }
                                .mapValues { (_, list) ->
                                    list.sumOf { CurrencyUtils.convertCurrency(it.amount, it.currency, report.currency) }
                                }
                                .entries
                                .sortedByDescending { it.value }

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
                                    val weight = (amount / report.totalAmount).toFloat().coerceAtLeast(0.02f)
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
                                    val pct = ((amount / report.totalAmount) * 100).toInt()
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
            item {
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
                            items(InAppExpenseViewMode.entries) { mode ->
                                FilterChip(
                                    selected = expenseViewMode == mode,
                                    onClick = { expenseViewMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            if (report.expenses.isEmpty()) {
                item {
                    Text(
                        text = "No expenses added to this report yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                when (expenseViewMode) {
                    InAppExpenseViewMode.CHRONOLOGICAL -> {
                        items(report.expenses.sortedByDescending { it.date }) { expense ->
                            ExpenseCard(
                                expense = expense,
                                onClick = { onNavigateToEditExpense(expense.id) },
                                homeCurrency = report.currency
                            )
                        }
                    }
                    InAppExpenseViewMode.REIMBURSABLE_ONLY -> {
                        val reimbursableList = report.expenses.filter { it.isReimbursable }.sortedByDescending { it.date }
                        if (reimbursableList.isEmpty()) {
                            item {
                                Text(
                                    text = "No reimbursable expenses in this report.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            items(reimbursableList) { expense ->
                                ExpenseCard(
                                    expense = expense,
                                    onClick = { onNavigateToEditExpense(expense.id) },
                                    homeCurrency = report.currency
                                )
                            }
                        }
                    }
                    InAppExpenseViewMode.BY_CATEGORY -> {
                        val grouped = report.expenses.groupBy { it.category }
                        grouped.forEach { (category, catExpenses) ->
                            val subtotal = catExpenses.sumOf {
                                CurrencyUtils.convertCurrency(it.amount, it.currency, report.currency)
                            }
                            item {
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
                                            color = EmeraldDark
                                        )
                                    )
                                }
                            }
                            items(catExpenses.sortedByDescending { it.date }) { expense ->
                                ExpenseCard(
                                    expense = expense,
                                    onClick = { onNavigateToEditExpense(expense.id) },
                                    homeCurrency = report.currency
                                )
                            }
                        }
                    }
                }
            }

            // Attached Receipts Gallery Section
            val expensesWithReceipts = report.expenses.filter { it.receiptUris.isNotEmpty() }
            if (expensesWithReceipts.isNotEmpty()) {
                item {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Attached Receipts (${expensesWithReceipts.size})",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                }

                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(expensesWithReceipts) { exp ->
                            Card(
                                modifier = Modifier
                                    .size(width = 130.dp, height = 170.dp)
                                    .clickable { activeReceiptsForViewer = Pair(exp.receiptUris, exp.merchant) },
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

            item { Spacer(modifier = Modifier.height(30.dp)) }
        }
    }
}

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
