package com.spentflow.tracker.ui.screens.expenses

import android.Manifest
import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.ui.adaptive.AdaptiveFormContainer
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.CurrencyDropdown
import com.spentflow.tracker.ui.components.ReceiptScannerModal
import com.spentflow.tracker.ui.components.ReceiptViewerDialog
import com.spentflow.tracker.ui.components.ReportSelector
import com.spentflow.tracker.ui.components.TripSelector
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.trips.TripViewModel
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.utils.CameraCaptureHelper
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils
import com.spentflow.tracker.utils.ReceiptImageStorage
import com.spentflow.tracker.utils.SafeTakePictureContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Form screen for creating a new expense or editing an existing one.
 *
 * Supports SmartScan OCR auto-fill (consuming staged results from
 * [ExpenseViewModel.pendingOcrResult] or launching [ReceiptScannerModal] inline), multi-photo
 * receipt capture via camera or gallery with full-screen viewing ([ReceiptViewerDialog]), positive
 * amount validation, a missing-receipt policy warning for expenses over `$150.00`, date picking,
 * currency/trip/report selectors, category and payment method chips, reimbursable/business
 * switches, and deletion with confirmation. Can operate standalone or embedded in a two-pane
 * detail view via [isEmbedded].
 *
 * @param expenseId ID of an existing expense to edit, or `null` (or `<= 0`) to create a new
 * expense.
 * @param prefilledReportId Optional report ID preselected when creating a new expense from a
 * report context.
 * @param prefilledTripId Optional trip ID preselected when creating a new expense from a trip
 * context; when available, the form currency defaults to that trip's currency.
 * @param viewModel The [ExpenseViewModel] used to load, save, and delete expenses as well as
 * consume staged OCR results.
 * @param tripViewModel Optional [TripViewModel] supplying available business trips for the trip
 * selector.
 * @param reportViewModel Optional [ReportViewModel] supplying available reports for the report
 * selector.
 * @param onNavigateBack Callback invoked when navigating back, clearing an embedded selection, or
 * completing a save/delete operation.
 * @param isEmbedded `true` when hosted as an embedded detail pane in a two-pane layout; adjusts
 * the top-bar navigation affordance, form max width, and resets the form after saving.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddEditExpenseScreen(
    expenseId: Long?,
    prefilledReportId: Long?,
    prefilledTripId: Long? = null,
    viewModel: ExpenseViewModel,
    tripViewModel: TripViewModel? = null,
    reportViewModel: ReportViewModel? = null,
    onNavigateBack: () -> Unit,
    isEmbedded: Boolean = false
) {
    val context = LocalContext.current
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val scope = rememberCoroutineScope()

    var formResetNonce by rememberSaveable { mutableIntStateOf(0) }
    var hasLoadedInitial by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(false) }
    var merchant by rememberSaveable(expenseId, formResetNonce) { mutableStateOf("") }
    var amountText by rememberSaveable(expenseId, formResetNonce) { mutableStateOf("") }
    var currencyCode by rememberSaveable(expenseId, formResetNonce) { mutableStateOf("") }
    var categoryName by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(ExpenseCategory.FOOD_DINING.name) }
    var dateTimestamp by rememberSaveable(expenseId, formResetNonce) { mutableLongStateOf(System.currentTimeMillis()) }
    var notes by rememberSaveable(expenseId, formResetNonce) { mutableStateOf("") }
    var selectedReportId by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(prefilledReportId) }
    var selectedTripId by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(prefilledTripId) }
    var isReimbursable by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(true) }
    var isBusiness by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(true) }
    var paymentMethodName by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(PaymentMethod.PERSONAL_CASH.name) }
    var receiptUris by rememberSaveable(expenseId, formResetNonce) { mutableStateOf<List<String>>(emptyList()) }
    var sessionSavedUriStrings by rememberSaveable(expenseId, formResetNonce) { mutableStateOf<List<String>>(emptyList()) }
    var ocrConfidence by rememberSaveable(expenseId, formResetNonce) { mutableStateOf<Float?>(null) }

    val expenseListState by viewModel.uiState.collectAsStateWithLifecycle()
    val effectiveCurrency = currencyCode.ifBlank { expenseListState.homeCurrency }

    val category = ExpenseCategory.fromString(categoryName)
    val paymentMethod = PaymentMethod.fromString(paymentMethodName)

    var showScannerModal by rememberSaveable { mutableStateOf(false) }
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var viewerInitialIndex by rememberSaveable { mutableStateOf<Int?>(null) }
    var tempCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var didApplyTripCurrency by rememberSaveable(expenseId, formResetNonce) { mutableStateOf(false) }

    fun cleanupSessionReceiptsAndBack() {
        val toDelete = sessionSavedUriStrings
        sessionSavedUriStrings = emptyList()
        if (toDelete.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                ReceiptImageStorage.deleteReceiptFiles(context, toDelete)
            }
        }
        onNavigateBack()
    }

    BackHandler(enabled = !isEmbedded && sessionSavedUriStrings.isNotEmpty()) {
        cleanupSessionReceiptsAndBack()
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = SafeTakePictureContract()
    ) { success ->
        val capturedUri = tempCameraUriString?.toUri()
        tempCameraUriString = null
        if (capturedUri != null) {
            scope.launch {
                val hasData = success && CameraCaptureHelper.hasNonEmptyContent(context, capturedUri)
                if (hasData) {
                    val savedUri = withContext(Dispatchers.IO) {
                        ReceiptImageStorage.saveReceiptImageLocally(context, capturedUri)
                    }
                    if (savedUri != null) {
                        sessionSavedUriStrings = (sessionSavedUriStrings + savedUri).distinct()
                        receiptUris = (receiptUris + savedUri).distinct()
                    } else {
                        Toast.makeText(context, "Unable to save captured photo", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    CameraCaptureHelper.deleteTempCaptureIfEmpty(context, capturedUri)
                    if (success) {
                        Toast.makeText(context, "Camera photo was empty. Please try again.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    fun launchCameraCapture() {
        scope.launch {
            val uri = CameraCaptureHelper.createTempReceiptUri(context)
            if (uri == null) {
                Toast.makeText(context, "Unable to prepare camera photo file", Toast.LENGTH_SHORT).show()
                return@launch
            }
            tempCameraUriString = uri.toString()
            try {
                cameraLauncher.launch(uri)
            } catch (_: ActivityNotFoundException) {
                tempCameraUriString = null
                Toast.makeText(context, "No camera app found on this device", Toast.LENGTH_SHORT).show()
            } catch (_: SecurityException) {
                tempCameraUriString = null
                Toast.makeText(context, "Camera permission denied", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                tempCameraUriString = null
                Toast.makeText(context, "Unable to open camera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(context, "Camera permission is required to capture receipt photos", Toast.LENGTH_SHORT).show()
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val savedUris = withContext(Dispatchers.IO) {
                    ReceiptImageStorage.saveReceiptImagesLocally(context, uris)
                }
                if (savedUris.isNotEmpty()) {
                    sessionSavedUriStrings = (sessionSavedUriStrings + savedUris).distinct()
                    receiptUris = (receiptUris + savedUris).distinct()
                } else {
                    Toast.makeText(context, "Unable to import selected image(s)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchDirectCamera() {
        if (CameraCaptureHelper.hasCameraPermission(context)) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val tripsUiState = tripViewModel?.uiState?.collectAsStateWithLifecycle()
    val reportsUiState = reportViewModel?.uiState?.collectAsStateWithLifecycle()
    val pendingOcrState by viewModel.pendingOcrResult.collectAsStateWithLifecycle()

    LaunchedEffect(expenseId, formResetNonce, pendingOcrState) {
        if (expenseId == null && pendingOcrState != null) {
            val pendingOcr = viewModel.consumePendingOcrResult()
            if (pendingOcr != null) {
                merchant = pendingOcr.merchantName
                amountText = if (pendingOcr.amount > 0.0) pendingOcr.amount.toString() else ""
                currencyCode = pendingOcr.currency
                categoryName = pendingOcr.category.name
                paymentMethodName = pendingOcr.paymentMethod.name
                pendingOcr.extractedDateMillis?.let { dateTimestamp = it }
                ocrConfidence = pendingOcr.confidenceScore
                sessionSavedUriStrings = (sessionSavedUriStrings + pendingOcr.receiptUris).distinct()
                receiptUris = pendingOcr.receiptUris
                didApplyTripCurrency = true
                hasLoadedInitial = true
                return@LaunchedEffect
            }
        }
        if (hasLoadedInitial) return@LaunchedEffect
        if (expenseId != null && expenseId > 0) {
            val existing = viewModel.getExpenseById(expenseId)
            if (existing != null) {
                merchant = existing.merchant
                amountText = existing.amount.toString()
                currencyCode = existing.currency
                categoryName = existing.category.name
                dateTimestamp = existing.date
                notes = existing.notes
                selectedReportId = existing.reportId
                selectedTripId = existing.tripId
                isReimbursable = existing.isReimbursable
                isBusiness = existing.isBusiness
                paymentMethodName = existing.paymentMethod.name
                receiptUris = existing.receiptUris
                ocrConfidence = existing.receiptOcrConfidence
            }
            hasLoadedInitial = true
        } else {
            hasLoadedInitial = true
        }
    }

    LaunchedEffect(expenseListState.homeCurrency, expenseId, formResetNonce) {
        if (expenseId == null && currencyCode.isBlank()) {
            currencyCode = expenseListState.homeCurrency
        }
    }

    LaunchedEffect(selectedTripId) {
        if (expenseId == null && selectedTripId != null && !didApplyTripCurrency) {
            val prefilledTrip = tripsUiState?.value?.trips?.find { it.id == selectedTripId }
            if (prefilledTrip != null) {
                currencyCode = prefilledTrip.currency
                didApplyTripCurrency = true
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = dateTimestamp)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { dateTimestamp = it }
                        showDatePicker = false
                    }
                ) {
                    Text("OK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showDeleteConfirm && expenseId != null && expenseId > 0) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Expense") },
            text = { Text("Are you sure you want to permanently delete this expense and its attached receipt photos?") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteExpenseById(expenseId)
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

    if (showScannerModal) {
        ReceiptScannerModal(
            onDismiss = { showScannerModal = false },
            onReceiptScanned = { result ->
                showScannerModal = false
                if (result.merchantName.isNotBlank()) merchant = result.merchantName
                if (result.amount > 0.0) amountText = result.amount.toString()
                currencyCode = result.currency
                categoryName = result.category.name
                paymentMethodName = result.paymentMethod.name
                result.extractedDateMillis?.let { dateTimestamp = it }
                ocrConfidence = result.confidenceScore
                sessionSavedUriStrings = (sessionSavedUriStrings + result.receiptUris).distinct()
                receiptUris = (receiptUris + result.receiptUris).distinct()
            }
        )
    }

    if (viewerInitialIndex != null && receiptUris.isNotEmpty()) {
        ReceiptViewerDialog(
            receiptUris = receiptUris,
            initialIndex = viewerInitialIndex!!.coerceIn(0, receiptUris.lastIndex),
            merchantName = merchant.ifBlank { "Receipt Photos" },
            onDismiss = { viewerInitialIndex = null }
        )
    }

    val parsedAmount = amountText.trim().toDoubleOrNull()
    val isAmountValid = parsedAmount != null && parsedAmount.isFinite() && parsedAmount > 0.0 && parsedAmount < 100_000_000.0
    val amountError = amountText.isNotBlank() && !isAmountValid
    val validAmountValue = if (isAmountValid) parsedAmount else 0.0
    val showPolicyWarning = isAmountValid &&
        receiptUris.isEmpty() &&
        CurrencyUtils.exceedsReceiptPolicyThreshold(validAmountValue, effectiveCurrency, context)

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = {
                    Text(
                        text = if (expenseId != null && expenseId > 0) "Edit Expense" else "New Expense",
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    if (!isEmbedded) {
                        IconButton(onClick = { cleanupSessionReceiptsAndBack() }) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    } else if (expenseId != null && expenseId > 0) {
                        IconButton(onClick = { cleanupSessionReceiptsAndBack() }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Clear Selection")
                        }
                    }
                },
                actions = {
                    if (expenseId != null && expenseId > 0) {
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = CoralWarning)
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        AdaptiveFormContainer(
            modifier = Modifier.padding(paddingValues),
            maxWidth = if (isEmbedded) 960.dp else 720.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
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
                        imageVector = AppIcons.AutoAwesome,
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
                            text = "Auto-extract merchant, total, date & category (supports front & back)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Receipt Photos Section
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (receiptUris.isEmpty()) "Receipt Photos" else "Receipt Photos (${receiptUris.size})",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (receiptUris.isEmpty()) {
                                    "Attach front & back or multiple receipt pages"
                                } else {
                                    "Tap a photo to view full screen"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { launchDirectCamera() },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.AddAPhoto,
                                    contentDescription = "Take Photo",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (receiptUris.size == 1) "Add Back" else "Camera",
                                    fontSize = 12.sp
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    try {
                                        galleryLauncher.launch("image/*")
                                    } catch (_: ActivityNotFoundException) {
                                        Toast.makeText(context, "No gallery app found on this device", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(
                                    imageVector = AppIcons.PhotoLibrary,
                                    contentDescription = "Choose from Gallery",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(text = "Gallery", fontSize = 12.sp)
                            }
                        }
                    }

                    if (receiptUris.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            itemsIndexed(
                                items = receiptUris,
                                key = { _, uri -> uri }
                            ) { index, uri ->
                                Box(
                                    modifier = Modifier
                                        .size(width = 96.dp, height = 120.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .border(
                                            width = 1.dp,
                                            color = MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .clickable { viewerInitialIndex = index }
                                ) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "Receipt Photo ${index + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(6.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(Color.Black.copy(alpha = 0.75f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        val pageLabel = when {
                                            receiptUris.size == 2 && index == 0 -> "Front"
                                            receiptUris.size == 2 && index == 1 -> "Back"
                                            else -> "#${index + 1}"
                                        }
                                        Text(
                                            text = pageLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 10.sp
                                            )
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(CoralWarning)
                                            .clickable {
                                                receiptUris = receiptUris - uri
                                                if (uri in sessionSavedUriStrings) {
                                                    sessionSavedUriStrings = sessionSavedUriStrings - uri
                                                    scope.launch(Dispatchers.IO) {
                                                        ReceiptImageStorage.deleteReceiptFiles(context, listOf(uri))
                                                    }
                                                }
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remove Photo",
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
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
                verticalAlignment = Alignment.Top
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Amount *") },
                    placeholder = { Text("0.00") },
                    isError = amountError,
                    supportingText = if (amountError) {
                        { Text("Enter a valid positive amount") }
                    } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )

                Spacer(modifier = Modifier.width(12.dp))

                Box(modifier = Modifier.padding(top = 8.dp)) {
                    CurrencyDropdown(
                        selectedCurrencyCode = effectiveCurrency,
                        onCurrencySelected = { currencyCode = it.code }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Expense Date Picker Row
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(
                    imageVector = AppIcons.CalendarToday,
                    contentDescription = "Select Date",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = "Expense Date: ${DateUtils.formatDate(dateTimestamp)}")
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
                            text = "Policy Warning: Receipts are mandatory for expenses over \$150.00 USD.",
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
                        onClick = { categoryName = cat.name },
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
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PaymentMethod.entries.forEach { method ->
                    FilterChip(
                        selected = paymentMethod == method,
                        onClick = { paymentMethodName = method.name },
                        label = { Text(method.label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Reimbursable & Business Toggles (side-by-side on wide standalone forms, stacked on compact/embedded)
            @Composable
            fun ToggleItem(
                title: String,
                subtitle: String,
                checked: Boolean,
                onCheckedChange: (Boolean) -> Unit,
                modifier: Modifier = Modifier
            ) {
                Row(
                    modifier = modifier,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = checked, onCheckedChange = onCheckedChange)
                }
            }

            if (!isEmbedded && adaptiveInfo.gridColumns >= 2) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToggleItem(
                        title = "Reimbursable Expense",
                        subtitle = "Claim money back from company",
                        checked = isReimbursable,
                        onCheckedChange = { isReimbursable = it },
                        modifier = Modifier.weight(1f)
                    )
                    ToggleItem(
                        title = "Business Expense",
                        subtitle = "Tag as corporate business spending",
                        checked = isBusiness,
                        onCheckedChange = { isBusiness = it },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                ToggleItem(
                    title = "Reimbursable Expense",
                    subtitle = "Claim money back from company",
                    checked = isReimbursable,
                    onCheckedChange = { isReimbursable = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(16.dp))
                ToggleItem(
                    title = "Business Expense",
                    subtitle = "Tag as corporate business spending",
                    checked = isBusiness,
                    onCheckedChange = { isBusiness = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }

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

            // Save Button (with double-submit guard)
            Button(
                onClick = {
                    val trimmedMerchant = merchant.trim()
                    if (!isSaving && trimmedMerchant.isNotEmpty() && isAmountValid) {
                        isSaving = true
                        viewModel.saveExpense(
                            id = expenseId ?: 0L,
                            merchant = trimmedMerchant,
                            amount = validAmountValue,
                            currency = effectiveCurrency,
                            category = category,
                            date = dateTimestamp,
                            notes = notes.trim(),
                            reportId = selectedReportId,
                            tripId = selectedTripId,
                            isReimbursable = isReimbursable,
                            isBusiness = isBusiness,
                            paymentMethod = paymentMethod,
                            receiptUris = receiptUris,
                            ocrConfidence = ocrConfidence,
                            onComplete = { savedId ->
                                isSaving = false
                                if (savedId != null) {
                                    sessionSavedUriStrings = emptyList()
                                    if (isEmbedded) {
                                        Toast.makeText(context, "Expense saved", Toast.LENGTH_SHORT).show()
                                        formResetNonce++
                                    }
                                    onNavigateBack()
                                } else {
                                    Toast.makeText(context, "Unable to save expense", Toast.LENGTH_SHORT).show()
                                }
                            }
                        )
                    }
                },
                enabled = !isSaving && merchant.isNotBlank() && isAmountValid,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = if (expenseId != null && expenseId > 0) "Save Changes" else "Save Expense",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}
