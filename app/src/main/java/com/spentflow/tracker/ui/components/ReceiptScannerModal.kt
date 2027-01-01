package com.spentflow.tracker.ui.components

import android.Manifest
import android.content.ActivityNotFoundException
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import coil.compose.AsyncImage
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.ui.adaptive.FoldablePosture
import com.spentflow.tracker.ui.adaptive.HingeAwareTwoPaneLayout
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.adaptive.TabletopSplitLayout
import com.spentflow.tracker.ui.theme.AmberPending
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CameraCaptureHelper
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils
import com.spentflow.tracker.utils.GeminiReceiptScanner
import com.spentflow.tracker.utils.OcrScanResult
import com.spentflow.tracker.utils.ReceiptImageStorage
import com.spentflow.tracker.utils.SafeTakePictureContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Maximum number of raw OCR characters retained in saved instance state to stay within Android Bundle limits. */
private const val MAX_SAVED_OCR_TEXT_CHARS = 8_192

/**
 * Bundle-safe [Saver] for [OcrScanResult] so scanning a receipt on the Z Fold 8 cover screen
 * and unfolding to review preserves extracted merchant, total, date, and receipt URIs without
 * exceeding Android savedInstanceState IPC size limits.
 */
internal val OcrScanResultSaver: Saver<OcrScanResult?, Any> = Saver(
    save = { value ->
        if (value == null) {
            ArrayList<Any?>()
        } else {
            arrayListOf<Any?>(
                value.merchantName,
                value.amount,
                value.currency,
                value.category.name,
                value.paymentMethod.name,
                value.confidenceScore,
                value.rawExtractedText.take(MAX_SAVED_OCR_TEXT_CHARS),
                ArrayList(value.receiptUris),
                value.isSuccess,
                value.errorMessage,
                value.extractedDateMillis,
                value.engineUsed
            )
        }
    },
    restore = { raw ->
        val list = raw as? List<*>
        if (list == null || list.size < 12) {
            null
        } else {
            runCatching {
                @Suppress("UNCHECKED_CAST")
                val uris = (list[7] as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
                OcrScanResult(
                    merchantName = list[0] as? String ?: "",
                    amount = (list[1] as? Number)?.toDouble() ?: 0.0,
                    currency = list[2] as? String ?: "USD",
                    category = ExpenseCategory.fromString(list[3] as? String ?: ExpenseCategory.OTHER.name),
                    paymentMethod = PaymentMethod.fromString(list[4] as? String ?: PaymentMethod.PERSONAL_CASH.name),
                    confidenceScore = (list[5] as? Number)?.toFloat() ?: 0f,
                    rawExtractedText = list[6] as? String ?: "",
                    receiptUris = uris,
                    isSuccess = list[8] as? Boolean ?: true,
                    errorMessage = list[9] as? String,
                    extractedDateMillis = (list[10] as? Number)?.toLong(),
                    engineUsed = list[11] as? String ?: ""
                )
            }.getOrNull()
        }
    }
)

/**
 * Full-screen smart receipt scanning modal supporting multi-photo capture (camera or gallery),
 * on-device ML Kit OCR, and optional cloud-assisted extraction via a user-supplied Gemini API key.
 *
 * Manages local receipt image persistence via [ReceiptImageStorage] and automatically deletes
 * uncommitted session photos when cleared or dismissed. Preserves scanned results across
 * fold/unfold configuration changes via [OcrScanResultSaver] while keeping any entered Gemini
 * API key strictly in volatile memory. Adapts layout across [FoldablePosture.Tabletop]
 * ([TabletopSplitLayout]), unfolded/book displays ([HingeAwareTwoPaneLayout]), and compact screens.
 *
 * @param onDismiss Callback invoked after cleaning up uncommitted session files when the modal closes.
 * @param onReceiptScanned Callback invoked with the confirmed [OcrScanResult] when the user chooses
 *   to auto-fill or attach the scanned photo(s) to an expense.
 */
@Composable
fun ReceiptScannerModal(
    onDismiss: () -> Unit,
    onReceiptScanned: (OcrScanResult) -> Unit
) {
    val context = LocalContext.current
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val scope = rememberCoroutineScope()

    var selectedImageUriStrings by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    var sessionSavedUriStrings by rememberSaveable { mutableStateOf<List<String>>(emptyList()) }
    val selectedImageUris = remember(selectedImageUriStrings) { selectedImageUriStrings.map { it.toUri() } }
    var selectedPreviewIndex by rememberSaveable { mutableIntStateOf(0) }
    var tempCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }

    var isScanning by remember { mutableStateOf(false) }
    var scanResult by rememberSaveable(stateSaver = OcrScanResultSaver) { mutableStateOf<OcrScanResult?>(null) }
    var showDetectedText by rememberSaveable { mutableStateOf(false) }
    // Keep API key strictly in volatile memory (never persist secrets in savedInstanceState Bundles)
    val apiKeyState = remember { TextFieldState() }
    var showApiKeyInput by rememberSaveable { mutableStateOf(false) }
    var showApiKeyPlaintext by remember { mutableStateOf(false) }

    fun dismissAndCleanup() {
        val toDelete = sessionSavedUriStrings
        sessionSavedUriStrings = emptyList()
        if (toDelete.isNotEmpty()) {
            scope.launch(Dispatchers.IO) {
                ReceiptImageStorage.deleteReceiptFiles(context, toDelete)
            }
        }
        onDismiss()
    }

    fun startScanning(uris: List<Uri>) {
        if (uris.isEmpty() || isScanning) return
        isScanning = true
        scanResult = null
        showDetectedText = false

        scope.launch {
            val result = GeminiReceiptScanner.scanReceiptWithGemini(
                context = context,
                imageUris = uris,
                apiKey = apiKeyState.text.toString()
            )
            scanResult = result
            isScanning = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = SafeTakePictureContract()
    ) { success ->
        val capturedUriString = tempCameraUriString
        tempCameraUriString = null
        if (capturedUriString != null) {
            val capturedUri = capturedUriString.toUri()
            scope.launch {
                val hasImageData = success && CameraCaptureHelper.hasNonEmptyContent(context, capturedUri)
                if (hasImageData) {
                    val savedLocalUri = withContext(Dispatchers.IO) {
                        ReceiptImageStorage.saveReceiptImageLocally(context, capturedUri)
                    }
                    val effectiveUri = savedLocalUri ?: capturedUriString
                    if (savedLocalUri != null) {
                        sessionSavedUriStrings = (sessionSavedUriStrings + savedLocalUri).distinct()
                    }
                    val updated = (selectedImageUriStrings + effectiveUri).distinct()
                    selectedImageUriStrings = updated
                    selectedPreviewIndex = updated.lastIndex
                    scanResult = null
                    showDetectedText = false
                } else {
                    CameraCaptureHelper.deleteTempCaptureIfEmpty(context, capturedUri)
                    if (success) {
                        Toast.makeText(
                            context,
                            "Camera photo was empty. Please try taking the photo again.",
                            Toast.LENGTH_SHORT
                        ).show()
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
                val persisted = withContext(Dispatchers.IO) {
                    ReceiptImageStorage.saveReceiptImagesLocally(context, uris)
                }
                if (persisted.isNotEmpty()) {
                    sessionSavedUriStrings = (sessionSavedUriStrings + persisted).distinct()
                    val updated = (selectedImageUriStrings + persisted).distinct()
                    selectedImageUriStrings = updated
                    selectedPreviewIndex = updated.lastIndex.coerceAtLeast(0)
                    scanResult = null
                    showDetectedText = false
                } else {
                    Toast.makeText(context, "Unable to import selected receipt image(s)", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchGallery() {
        try {
            galleryLauncher.launch("image/*")
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No gallery app found on this device", Toast.LENGTH_SHORT).show()
        }
    }

    fun launchCamera() {
        if (CameraCaptureHelper.hasCameraPermission(context)) {
            launchCameraCapture()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val activePreviewUri = selectedImageUris.getOrNull(
        selectedPreviewIndex.coerceIn(0, (selectedImageUris.size - 1).coerceAtLeast(0))
    )

    val tabletopPosture = adaptiveInfo.posture as? FoldablePosture.Tabletop
    val isDualPaneScanner = tabletopPosture == null &&
        (adaptiveInfo.isBook || adaptiveInfo.isExpandedWidth || adaptiveInfo.isPhoneLandscape)
    val separateResultPane = tabletopPosture != null || isDualPaneScanner

    @Composable
    fun ModalHeader() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = AppIcons.AutoAwesome,
                    contentDescription = null,
                    tint = EmeraldPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "SpentFlow SmartScan",
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
            }
            IconButton(onClick = { dismissAndCleanup() }) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Close",
                    tint = Color.White
                )
            }
        }
    }

    @Composable
    fun ApiKeyFieldSection() {
        if (showApiKeyInput) {
            OutlinedSecureTextField(
                state = apiKeyState,
                label = { Text("Gemini API Key (Optional)", color = Color.LightGray) },
                placeholder = { Text("Leave blank to use on-device ML Kit OCR", color = Color.Gray) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                textObfuscationMode = if (showApiKeyPlaintext) {
                    TextObfuscationMode.Visible
                } else {
                    TextObfuscationMode.Hidden
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false
                ),
                trailingIcon = {
                    IconButton(onClick = { showApiKeyPlaintext = !showApiKeyPlaintext }) {
                        Icon(
                            imageVector = if (showApiKeyPlaintext) AppIcons.VisibilityOff else AppIcons.Visibility,
                            contentDescription = if (showApiKeyPlaintext) "Hide API Key" else "Show API Key",
                            tint = Color.LightGray
                        )
                    }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = EmeraldPrimary,
                    unfocusedBorderColor = Color.Gray
                )
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    @Composable
    fun ExtractedResultContent(result: OcrScanResult) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = if (result.isSuccess) Icons.Default.CheckCircle else Icons.Default.Warning,
                contentDescription = null,
                tint = if (result.isSuccess) EmeraldPrimary else AmberPending,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = if (result.isSuccess) "Receipt Details Extracted" else "Manual Review Needed",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            )
            if (result.isSuccess) {
                val engineSuffix = if (result.engineUsed.isNotBlank()) " • ${result.engineUsed}" else ""
                Text(
                    text = "Confidence: ${(result.confidenceScore * 100).toInt()}% • ${result.receiptUris.size} photo(s)$engineSuffix",
                    style = MaterialTheme.typography.labelMedium,
                    color = EmeraldPrimary,
                    textAlign = TextAlign.Center
                )
            }
            if (!result.errorMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = result.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AmberPending,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "MERCHANT: ${result.merchantName.ifBlank { "Not detected" }}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold, color = Color.White)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (result.amount > 0.0) {
                            "AMOUNT: ${CurrencyUtils.formatAmount(result.amount, result.currency)} (${result.currency})"
                        } else {
                            "AMOUNT: Not detected"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = EmeraldPrimary)
                    )
                    if (result.extractedDateMillis != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "DATE: ${DateUtils.formatDate(result.extractedDateMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.LightGray
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "CATEGORY: ${result.category.displayName}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "PAYMENT: ${result.paymentMethod.label}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray
                    )
                    if (result.rawExtractedText.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (showDetectedText) "Hide detected text" else "View detected text",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = EmeraldPrimary,
                                fontWeight = FontWeight.SemiBold
                            ),
                            modifier = Modifier.clickable { showDetectedText = !showDetectedText }
                        )
                        if (showDetectedText) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = result.rawExtractedText,
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                color = Color.LightGray
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun ViewfinderFrame(modifier: Modifier = Modifier, showInlineCaptureButtons: Boolean) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .border(2.dp, EmeraldPrimary.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                .background(Color.Black.copy(alpha = 0.5f))
                .clip(RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (activePreviewUri != null) {
                AsyncImage(
                    model = activePreviewUri,
                    contentDescription = "Receipt Image",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit
                )

                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    val sideLabel = when {
                        selectedImageUris.size == 2 && selectedPreviewIndex == 0 -> "Front (1/2)"
                        selectedImageUris.size == 2 && selectedPreviewIndex == 1 -> "Back (2/2)"
                        else -> "Photo ${selectedPreviewIndex + 1} of ${selectedImageUris.size}"
                    }
                    Text(
                        text = sideLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }

            if (selectedImageUris.isEmpty() && !isScanning && scanResult == null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier.padding(16.dp)
                ) {
                    Icon(
                        imageVector = AppIcons.DocumentScanner,
                        contentDescription = null,
                        tint = EmeraldPrimary,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Scan receipt with On-Device / Gemini OCR",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Take multiple photos (e.g. front & back) for a single receipt entry",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.LightGray,
                        textAlign = TextAlign.Center
                    )

                    if (showInlineCaptureButtons) {
                        Spacer(modifier = Modifier.height(24.dp))
                        CapturePrimaryButtonsRow(onCamera = ::launchCamera, onGallery = ::launchGallery)
                    }
                }
            } else if (isScanning) {
                ScanningOverlay(
                    photoCount = selectedImageUris.size,
                    usingGemini = apiKeyState.text.isNotBlank()
                )
            } else if (scanResult != null && !separateResultPane) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.7f))
                        .verticalScroll(rememberScrollState()),
                    contentAlignment = Alignment.Center
                ) {
                    ExtractedResultContent(scanResult!!)
                }
            }
        }
    }

    @Composable
    fun ThumbnailStripSection() {
        if (selectedImageUris.isNotEmpty() && !isScanning) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Receipt Photos (${selectedImageUris.size})",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { launchCamera() },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.AddAPhoto,
                            contentDescription = "Add Camera Photo",
                            tint = EmeraldPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (selectedImageUris.size == 1) "Add Back / Page" else "Camera",
                            color = Color.White,
                            fontSize = 12.sp
                        )
                    }
                    OutlinedButton(
                        onClick = { launchGallery() },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = AppIcons.PhotoLibrary,
                            contentDescription = "Add Gallery Photo",
                            tint = Color.LightGray,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "Gallery", color = Color.White, fontSize = 12.sp)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(
                    items = selectedImageUris,
                    key = { _, uri -> uri.toString() }
                ) { index, uri ->
                    val isSelected = index == selectedPreviewIndex
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) EmeraldPrimary else Color.Gray,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { selectedPreviewIndex = index }
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Receipt Thumbnail ${index + 1}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(topEnd = 6.dp))
                                .padding(horizontal = 4.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = Color.White,
                                    fontSize = 10.sp
                                )
                            )
                        }

                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(3.dp)
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(CoralWarning)
                                .clickable {
                                    val removed = uri.toString()
                                    val updated = selectedImageUriStrings - removed
                                    selectedImageUriStrings = updated
                                    selectedPreviewIndex = selectedPreviewIndex.coerceAtMost(
                                        (updated.size - 1).coerceAtLeast(0)
                                    )
                                    scanResult = null
                                    if (removed in sessionSavedUriStrings) {
                                        sessionSavedUriStrings = sessionSavedUriStrings - removed
                                        scope.launch(Dispatchers.IO) {
                                            ReceiptImageStorage.deleteReceiptFiles(context, listOf(removed))
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Remove Photo",
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    @Composable
    fun ActionsFooterRow() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { showApiKeyInput = !showApiKeyInput }) {
                    Icon(imageVector = AppIcons.Key, contentDescription = null, tint = Color.LightGray, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(text = if (showApiKeyInput) "Hide Key" else "API Key", color = Color.LightGray, fontSize = 12.sp)
                }

                if (selectedImageUris.isNotEmpty() && !isScanning) {
                    TextButton(onClick = {
                        val toDelete = sessionSavedUriStrings
                        sessionSavedUriStrings = emptyList()
                        selectedImageUriStrings = emptyList()
                        selectedPreviewIndex = 0
                        scanResult = null
                        showDetectedText = false
                        if (toDelete.isNotEmpty()) {
                            scope.launch(Dispatchers.IO) {
                                ReceiptImageStorage.deleteReceiptFiles(context, toDelete)
                            }
                        }
                    }) {
                        Text(text = "Clear All", color = Color.LightGray, fontSize = 12.sp)
                    }
                }
            }

            if (scanResult != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { startScanning(selectedImageUris) },
                        enabled = selectedImageUris.isNotEmpty()
                    ) {
                        Text(text = "Re-scan", color = Color.White, fontSize = 12.sp)
                    }
                    Button(
                        onClick = {
                            scanResult?.let { result ->
                                sessionSavedUriStrings = emptyList()
                                onReceiptScanned(result)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) {
                        Text(
                            text = if (scanResult!!.isSuccess) "Auto-Fill" else "Use Photo",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else if (selectedImageUris.isNotEmpty() && !isScanning) {
                Button(
                    onClick = { startScanning(selectedImageUris) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(
                        imageVector = AppIcons.AutoAwesome,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val label = if (selectedImageUris.size == 1) {
                        "Scan Receipt"
                    } else {
                        "Scan ${selectedImageUris.size} Photos"
                    }
                    Text(text = label, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    @Composable
    fun ControlDeckPane() {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                ApiKeyFieldSection()

                if (selectedImageUris.isEmpty() && !isScanning && scanResult == null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Capture or choose receipt photos below",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    CapturePrimaryButtonsRow(onCamera = ::launchCamera, onGallery = ::launchGallery)
                }

                if (scanResult != null) {
                    ExtractedResultContent(scanResult!!)
                }

                if (selectedImageUris.isNotEmpty() && !isScanning) {
                    Spacer(modifier = Modifier.height(8.dp))
                    ThumbnailStripSection()
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            ActionsFooterRow()
        }
    }

    Dialog(
        onDismissRequest = { dismissAndCleanup() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val constrainPortraitWidth = !separateResultPane && adaptiveInfo.gridColumns >= 2
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
                .imePadding()
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .then(if (constrainPortraitWidth) Modifier.widthIn(max = 620.dp) else Modifier)
                    .fillMaxSize(),
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF0F172A)
            ) {
            when {
                tabletopPosture != null -> {
                    // Galaxy Z Fold 8 Flex / Tabletop Mode: Preview above hinge, controls on flat bottom half
                    TabletopSplitLayout(
                        posture = tabletopPosture,
                        modifier = Modifier.padding(16.dp),
                        topMediaPane = {
                            Column(modifier = Modifier.fillMaxSize()) {
                                ModalHeader()
                                Spacer(modifier = Modifier.height(8.dp))
                                ViewfinderFrame(
                                    modifier = Modifier.weight(1f),
                                    showInlineCaptureButtons = false
                                )
                            }
                        },
                        bottomControlsPane = {
                            Box(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                                ControlDeckPane()
                            }
                        }
                    )
                }
                isDualPaneScanner -> {
                    // Unfolded landscape / Book posture: Viewfinder on left pane, OCR results & controls on right pane
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        ModalHeader()
                        Spacer(modifier = Modifier.height(12.dp))
                        HingeAwareTwoPaneLayout(
                            modifier = Modifier.weight(1f),
                            defaultListWeight = 0.48f,
                            listPane = {
                                Box(modifier = Modifier.fillMaxSize().padding(end = 12.dp)) {
                                    ViewfinderFrame(
                                        modifier = Modifier.fillMaxSize(),
                                        showInlineCaptureButtons = false
                                    )
                                }
                            },
                            detailPane = {
                                Box(modifier = Modifier.fillMaxSize().padding(start = 12.dp)) {
                                    ControlDeckPane()
                                }
                            }
                        )
                    }
                }
                else -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        ModalHeader()
                        Spacer(modifier = Modifier.height(12.dp))
                        ApiKeyFieldSection()
                        ViewfinderFrame(
                            modifier = Modifier.weight(1f),
                            showInlineCaptureButtons = true
                        )
                        if (selectedImageUris.isNotEmpty() && !isScanning) {
                            Spacer(modifier = Modifier.height(12.dp))
                            ThumbnailStripSection()
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        ActionsFooterRow()
                    }
                }
            }
            }
        }
    }
}

/**
 * Side-by-side primary Camera and Gallery action buttons displayed when no receipt photos
 * have been captured yet.
 *
 * @param onCamera Callback invoked to check camera permission and launch photo capture.
 * @param onGallery Callback invoked to launch the multi-image gallery picker.
 */
@Composable
private fun CapturePrimaryButtonsRow(
    onCamera: () -> Unit,
    onGallery: () -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onCamera,
            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
        ) {
            Icon(imageVector = AppIcons.PhotoCamera, contentDescription = null, tint = Color.Black)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Camera", color = Color.Black, fontWeight = FontWeight.Bold)
        }

        Button(
            onClick = onGallery,
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1E293B))
        ) {
            Icon(imageVector = AppIcons.PhotoLibrary, contentDescription = null, tint = Color.White)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Gallery", color = Color.White)
        }
    }
}

/**
 * Semi-transparent loading overlay drawn over the receipt viewfinder while OCR extraction runs,
 * featuring an infinitely oscillating emerald scan line and an engine-specific status label.
 *
 * @param photoCount Number of receipt photos currently being analyzed.
 * @param usingGemini `true` if a Gemini API key is provided for cloud extraction, `false` for on-device OCR.
 */
@Composable
private fun ScanningOverlay(
    photoCount: Int,
    usingGemini: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "scan_line")
    val scanLineOffset = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 220f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_line_offset"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f)),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(color = EmeraldPrimary, strokeWidth = 3.dp)
            Spacer(modifier = Modifier.height(16.dp))
            val engine = if (usingGemini) "Gemini AI" else "on-device OCR"
            Text(
                text = if (photoCount > 1) {
                    "Analyzing $photoCount receipt photos with $engine..."
                } else {
                    "Analyzing receipt with $engine..."
                },
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .offset { IntOffset(0, (scanLineOffset.value.dp - 110.dp).roundToPx()) }
                .background(EmeraldPrimary)
        )
    }
}
