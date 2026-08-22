package com.spentflow.tracker.ui.screens.expenses

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.ui.components.CurrencyDropdown
import com.spentflow.tracker.ui.components.ReceiptScannerModal
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.DateUtils
import com.spentflow.tracker.utils.OcrScanResult

import com.spentflow.tracker.ui.components.ReportSelector
import com.spentflow.tracker.ui.components.TripSelector
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.trips.TripViewModel
import androidx.compose.runtime.collectAsState

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseScreen(
    expenseId: Long?,
    prefilledReportId: Long?,
    prefilledTripId: Long? = null,
    prefilledOcrResult: OcrScanResult?,
    viewModel: ExpenseViewModel,
    tripViewModel: TripViewModel? = null,
    reportViewModel: ReportViewModel? = null,
    onNavigateBack: () -> Unit
) {
    var merchant by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var currencyCode by remember { mutableStateOf("USD") }
    var category by remember { mutableStateOf(ExpenseCategory.FOOD_DINING) }
    var dateTimestamp by remember { mutableStateOf(System.currentTimeMillis()) }
    var notes by remember { mutableStateOf("") }
    var selectedReportId by remember { mutableStateOf<Long?>(prefilledReportId) }
    var selectedTripId by remember { mutableStateOf<Long?>(prefilledTripId) }
    var isReimbursable by remember { mutableStateOf(true) }
    var isBusiness by remember { mutableStateOf(true) }
    var paymentMethod by remember { mutableStateOf(PaymentMethod.PERSONAL_CASH) }
    var receiptUri by remember { mutableStateOf<String?>(null) }
    var ocrConfidence by remember { mutableStateOf<Float?>(null) }

    var showScannerModal by remember { mutableStateOf(false) }

    val tripsUiState = tripViewModel?.uiState?.collectAsState()
    val reportsUiState = reportViewModel?.uiState?.collectAsState()

    LaunchedEffect(expenseId) {
        if (expenseId != null && expenseId > 0) {
            val existing = viewModel.getExpenseById(expenseId)
            if (existing != null) {
                merchant = existing.merchant
                amountText = existing.amount.toString()
                currencyCode = existing.currency
                category = existing.category
                dateTimestamp = existing.date
                notes = existing.notes
                selectedReportId = existing.reportId
                selectedTripId = existing.tripId
                isReimbursable = existing.isReimbursable
                isBusiness = existing.isBusiness
                paymentMethod = existing.paymentMethod
                receiptUri = existing.receiptUri
                ocrConfidence = existing.receiptOcrConfidence
            }
        } else if (prefilledOcrResult != null) {
            merchant = prefilledOcrResult.merchantName
            amountText = prefilledOcrResult.amount.toString()
            currencyCode = prefilledOcrResult.currency
            category = prefilledOcrResult.category
            paymentMethod = prefilledOcrResult.paymentMethod
            ocrConfidence = prefilledOcrResult.confidenceScore
            receiptUri = prefilledOcrResult.receiptUri
        }
    }

    LaunchedEffect(selectedTripId, tripsUiState?.value?.trips) {
        if (expenseId == null && selectedTripId != null && prefilledOcrResult == null) {
            val prefilledTrip = tripsUiState?.value?.trips?.find { it.id == selectedTripId }
            if (prefilledTrip != null) {
                currencyCode = prefilledTrip.currency
            }
        }
    }

    if (showScannerModal) {
        ReceiptScannerModal(
            onDismiss = { showScannerModal = false },
            onReceiptScanned = { result ->
                showScannerModal = false
                merchant = result.merchantName
                amountText = result.amount.toString()
                currencyCode = result.currency
                category = result.category
                paymentMethod = result.paymentMethod
                ocrConfidence = result.confidenceScore
                receiptUri = result.receiptUri
            }
        )
    }

    val amountDouble = amountText.toDoubleOrNull() ?: 0.0
    val showPolicyWarning = amountDouble > 150.0 && receiptUri.isNullOrBlank()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (expenseId != null && expenseId > 0) "Edit Expense" else "New Expense",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (expenseId != null && expenseId > 0) {
                        IconButton(
                            onClick = {
                                viewModel.deleteExpenseById(expenseId)
                                onNavigateBack()
                            }
                        ) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = CoralWarning)
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 20.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            // SmartScan Banner Trigger
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showScannerModal = true },
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "SmartScan Receipt",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Auto-extract merchant, total, date & category with AI",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Merchant Field
            OutlinedTextField(
                value = merchant,
                onValueChange = { merchant = it },
                label = { Text("Merchant Name *") },
                placeholder = { Text("e.g. Starbucks, Marriott, Uber") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                singleLine = true
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Amount & Currency Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount *") },
                    placeholder = { Text("0.00") },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.width(12.dp))

                CurrencyDropdown(
                    selectedCurrencyCode = currencyCode,
                    onCurrencySelected = { currencyCode = it.code }
                )
            }

            // Policy Warning Alert Banner
            if (showPolicyWarning) {
                Spacer(modifier = Modifier.height(12.dp))
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = CoralWarning.copy(alpha = 0.15f)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = CoralWarning)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Policy Warning: Receipts are mandatory for expenses over \$150.00.",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                            color = CoralWarning
                        )
                    }
                }
            }

            // Business Trip Selector
            if (tripsUiState != null && tripsUiState.value.trips.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                TripSelector(
                    trips = tripsUiState.value.trips,
                    selectedTripId = selectedTripId,
                    onTripSelected = { tripId ->
                        selectedTripId = tripId
                        if (tripId != null) {
                            val trip = tripsUiState.value.trips.find { it.id == tripId }
                            if (trip != null) {
                                currencyCode = trip.currency
                            }
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Category Selection
            Text(
                text = "Expense Category",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExpenseCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.displayName) },
                        leadingIcon = if (category == cat) {
                            { Icon(imageVector = Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        } else null
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Payment Method Selection
            Text(
                text = "Payment Method",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethod = method },
                        label = { Text(method.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Reimbursable & Business Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Reimbursable Expense",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Claim money back from company",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isReimbursable, onCheckedChange = { isReimbursable = it })
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Business Expense",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Tag as corporate business spending",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isBusiness, onCheckedChange = { isBusiness = it })
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Report Selector
            if (reportsUiState != null && reportsUiState.value.reports.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                ReportSelector(
                    reports = reportsUiState.value.reports,
                    selectedReportId = selectedReportId,
                    onReportSelected = { selectedReportId = it }
                )
            }

            // Notes / Description
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes & Reason") },
                placeholder = { Text("Add purpose or memo for this expense...") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                maxLines = 4
            )

            Spacer(modifier = Modifier.height(28.dp))

            // Save Button
            Button(
                onClick = {
                    if (merchant.isNotBlank() && amountDouble > 0) {
                        viewModel.saveExpense(
                            id = expenseId ?: 0L,
                            merchant = merchant,
                            amount = amountDouble,
                            currency = currencyCode,
                            category = category,
                            date = dateTimestamp,
                            notes = notes,
                            reportId = selectedReportId,
                            tripId = selectedTripId,
                            isReimbursable = isReimbursable,
                            isBusiness = isBusiness,
                            paymentMethod = paymentMethod,
                            receiptUri = receiptUri,
                            ocrConfidence = ocrConfidence,
                            onComplete = { onNavigateBack() }
                        )
                    }
                },
                enabled = merchant.isNotBlank() && amountDouble > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(
                    text = if (expenseId != null && expenseId > 0) "Save Changes" else "Save Expense",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }
}
