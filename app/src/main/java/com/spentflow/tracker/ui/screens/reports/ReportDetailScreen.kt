package com.spentflow.tracker.ui.screens.reports

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import com.spentflow.tracker.ui.components.PdfPreviewModal
import com.spentflow.tracker.ui.components.ReceiptViewerDialog
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.PdfExporter
import java.io.File
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.spentflow.tracker.data.model.ReportStatus
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.components.StatusBadge
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.EmeraldDark
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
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

    if (report == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Report not found")
        }
        return
    }

    var pdfToPreview by remember { mutableStateOf<File?>(null) }
    var activeReceiptsForViewer by remember { mutableStateOf<Pair<List<String>, String>?>(null) }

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
                try {
                    val uri = FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        pdfToPreview!!
                    )
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Expense Report PDF"))
                } catch (e: Exception) {
                    Toast.makeText(context, "PDF saved: ${pdfToPreview?.name}", Toast.LENGTH_LONG).show()
                }
            }
        )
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
                        onClick = {
                            val pdfFile = PdfExporter.generatePdfReport(context, report, report.expenses)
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
                            Text(
                                text = "Submitted by ${report.submitterName}",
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

                    }
                }
            }

            // Included Expenses List Section
            item {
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
                items(report.expenses) { expense ->
                    ExpenseCard(
                        expense = expense,
                        onClick = { onNavigateToEditExpense(expense.id) },
                        homeCurrency = report.currency
                    )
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
