package com.spentflow.tracker.ui.screens.settings

import android.content.ActivityNotFoundException
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SmartButton
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spentflow.tracker.BuildConfig
import com.spentflow.tracker.data.model.PdfColorTheme
import com.spentflow.tracker.data.model.PdfGroupingMode
import com.spentflow.tracker.data.model.PdfOrientation
import com.spentflow.tracker.data.model.PdfPaperSize
import com.spentflow.tracker.data.model.ReceiptAppendixLayout
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.CurrencyDropdown
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.AppIconVariant
import com.spentflow.tracker.utils.BackupCrypto
import com.spentflow.tracker.utils.DateUtils
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Settings and policy screen for configuring application preferences, PDF report layout defaults,
 * live exchange rate synchronization, launcher icon variants, encrypted database backups, and
 * full data erasure.
 *
 * Adapts between a single scrolling column and a two-column split layout when
 * `adaptiveInfo.gridColumns >= 2`. Backup encryption and decryption passphrases are kept strictly
 * in volatile [remember] state so sensitive inputs are never persisted into saved instance state.
 *
 * @param viewModel ViewModel managing settings state, backup workflows, and one-shot toast messages.
 * @param onNavigateBack Optional back navigation callback; displays a back arrow when non-`null`.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    onNavigateBack: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val scope = rememberCoroutineScope()

    val currentHomeCurrency by viewModel.homeCurrency.collectAsStateWithLifecycle()
    val reportLayout by viewModel.reportLayoutSettings.collectAsStateWithLifecycle()
    val currentAppIcon by viewModel.currentAppIcon.collectAsStateWithLifecycle()
    val lastRateUpdate by viewModel.lastRateUpdateTimestamp.collectAsStateWithLifecycle()
    val isSyncingRates by viewModel.isSyncingRates.collectAsStateWithLifecycle()
    val isBackupProcessing by viewModel.isBackupProcessing.collectAsStateWithLifecycle()

    var showClearAllConfirm by rememberSaveable { mutableStateOf(false) }

    // Backup export / restore dialog state.
    // Passphrases intentionally remain in volatile `remember` so secrets never enter savedInstanceState Bundles.
    var pendingExportUriString by rememberSaveable { mutableStateOf<String?>(null) }
    val exportPassphraseState = remember { TextFieldState() }
    val confirmExportPassphraseState = remember { TextFieldState() }
    var showExportPassphrase by remember { mutableStateOf(false) }

    var pendingRestoreUriString by rememberSaveable { mutableStateOf<String?>(null) }
    var restoreIsEncrypted by rememberSaveable { mutableStateOf(false) }
    val restorePassphraseState = remember { TextFieldState() }
    var showRestorePassphrase by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            exportPassphraseState.clearText()
            confirmExportPassphraseState.clearText()
            showExportPassphrase = false
            pendingExportUriString = uri.toString()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encrypted = viewModel.isBackupEncrypted(uri)
                restoreIsEncrypted = encrypted
                restorePassphraseState.clearText()
                showRestorePassphrase = false
                pendingRestoreUriString = uri.toString()
            }
        }
    }

    // Export Backup Passphrase Dialog (mandatory AES-256-GCM encryption)
    pendingExportUriString?.let { uriStr ->
        val rawPassphrase = exportPassphraseState.text.toString()
        val rawConfirm = confirmExportPassphraseState.text.toString()
        val isLengthValid = rawPassphrase.length >= BackupCrypto.MIN_PASSPHRASE_LENGTH
        val isMatchValid = rawConfirm.isNotEmpty() && rawPassphrase == rawConfirm
        val showLengthError = rawPassphrase.isNotEmpty() && !isLengthValid
        val showMismatchError = rawConfirm.isNotEmpty() && rawPassphrase != rawConfirm

        AlertDialog(
            onDismissRequest = {
                pendingExportUriString = null
                exportPassphraseState.clearText()
                confirmExportPassphraseState.clearText()
            },
            title = { Text("Export Encrypted Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "All backups are encrypted with AES-256-GCM. Enter a passphrase of at least ${BackupCrypto.MIN_PASSPHRASE_LENGTH} characters to protect this export.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    OutlinedSecureTextField(
                        state = exportPassphraseState,
                        label = { Text("Encryption Passphrase *") },
                        isError = showLengthError,
                        supportingText = if (showLengthError) {
                            { Text("Minimum ${BackupCrypto.MIN_PASSPHRASE_LENGTH} characters required") }
                        } else null,
                        textObfuscationMode = if (showExportPassphrase) {
                            TextObfuscationMode.Visible
                        } else {
                            TextObfuscationMode.Hidden
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        trailingIcon = {
                            IconButton(onClick = { showExportPassphrase = !showExportPassphrase }) {
                                Icon(
                                    imageVector = if (showExportPassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showExportPassphrase) "Hide passphrase" else "Show passphrase"
                                )
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedSecureTextField(
                        state = confirmExportPassphraseState,
                        label = { Text("Confirm Passphrase *") },
                        isError = showMismatchError,
                        supportingText = if (showMismatchError) {
                            { Text("Passphrases do not match") }
                        } else null,
                        textObfuscationMode = if (showExportPassphrase) {
                            TextObfuscationMode.Visible
                        } else {
                            TextObfuscationMode.Hidden
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val exportSecret = exportPassphraseState.text.toString()
                        pendingExportUriString = null
                        exportPassphraseState.clearText()
                        confirmExportPassphraseState.clearText()
                        viewModel.exportBackup(uriStr.toUri(), exportSecret)
                    },
                    enabled = isLengthValid && isMatchValid,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text(
                        text = "Export Encrypted",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingExportUriString = null
                        exportPassphraseState.clearText()
                        confirmExportPassphraseState.clearText()
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Restore Backup Confirmation (+ Passphrase if encrypted) Dialog
    pendingRestoreUriString?.let { uriStr ->
        AlertDialog(
            onDismissRequest = {
                pendingRestoreUriString = null
                restorePassphraseState.clearText()
            },
            title = { Text("Restore Database Backup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Restoring will replace all current database records with data from the selected backup file. Are you sure you want to proceed?"
                    )
                    if (restoreIsEncrypted) {
                        OutlinedSecureTextField(
                            state = restorePassphraseState,
                            label = { Text("Decryption Passphrase *") },
                            textObfuscationMode = if (showRestorePassphrase) {
                                TextObfuscationMode.Visible
                            } else {
                                TextObfuscationMode.Hidden
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Password,
                                autoCorrectEnabled = false
                            ),
                            trailingIcon = {
                                IconButton(onClick = { showRestorePassphrase = !showRestorePassphrase }) {
                                    Icon(
                                        imageVector = if (showRestorePassphrase) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (showRestorePassphrase) "Hide passphrase" else "Show passphrase"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val restoreSecret = restorePassphraseState.text.toString().takeIf { it.isNotEmpty() }
                        pendingRestoreUriString = null
                        restorePassphraseState.clearText()
                        viewModel.restoreBackup(uriStr.toUri(), restoreSecret)
                    },
                    enabled = !restoreIsEncrypted || restorePassphraseState.text.isNotEmpty(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Restore Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        pendingRestoreUriString = null
                        restorePassphraseState.clearText()
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Destructive Clear All Database Confirmation Dialog
    if (showClearAllConfirm) {
        AlertDialog(
            onDismissRequest = { showClearAllConfirm = false },
            title = { Text("Clear All Database Records?") },
            text = {
                Text(
                    "This will permanently delete ALL expenses, reports, business trips, and saved receipt photos. This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearAllConfirm = false
                        viewModel.clearAllData()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = CoralWarning)
                ) {
                    Text("Delete Everything", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearAllConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    /** Renders the top settings title bar with an optional back button. */
    @Composable
    fun SettingsHeader() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onNavigateBack != null) {
                IconButton(onClick = onNavigateBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back"
                    )
                }
                Spacer(modifier = Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Settings & Policy",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "App preferences, report layout customization & data backup",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    /** Renders the card for selecting the user's default home currency. */
    @Composable
    fun HomeCurrencyCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(imageVector = Icons.Default.Paid, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Default Home Currency",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Reports & totals auto-convert to this currency",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    CurrencyDropdown(
                        selectedCurrencyCode = currentHomeCurrency,
                        onCurrencySelected = { viewModel.setHomeCurrency(it.code) }
                    )
                }
            }
        }
    }

    /** Renders the live exchange rate status and manual API sync trigger card. */
    @Composable
    fun ExchangeRatesCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(imageVector = Icons.Default.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Live Exchange Rates (API)",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (lastRateUpdate > 0L) "Last synced: ${DateUtils.formatDate(lastRateUpdate)}" else "Using default market rates",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = { viewModel.refreshExchangeRates() },
                        enabled = !isSyncingRates,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) {
                        if (isSyncingRates) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.Black, strokeWidth = 2.dp)
                        } else {
                            Text("Sync Rates", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    /** Renders the selectable launcher icon variant preview grid card. */
    @Composable
    fun AppLauncherIconCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.SmartButton,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "App Launcher Icon",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Choose your preferred home screen icon variant",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AppIconVariant.entries.forEach { variant ->
                        val isSelected = currentAppIcon == variant
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    if (!isSelected) {
                                        viewModel.setAppIcon(variant)
                                    }
                                }
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = variant.backgroundRes),
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                    Image(
                                        painter = painterResource(id = variant.foregroundRes),
                                        contentDescription = variant.label,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Text(
                                    text = variant.label,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1
                                )

                                Spacer(modifier = Modifier.height(2.dp))

                                if (isSelected) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Active",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(3.dp))
                                        Text(
                                            text = "Active",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                } else {
                                    Text(
                                        text = "Tap to apply",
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
    }

    /**
     * Renders the PDF and report layout preferences card, including debounced submitter/company
     * text fields, paper size, orientation, grouping, receipt appendix, color theme, and signature toggle.
     */
    @Composable
    fun ReportLayoutCard() {
        var submitterNameInput by rememberSaveable(reportLayout.submitterName) {
            mutableStateOf(reportLayout.submitterName)
        }
        var companyNameInput by rememberSaveable(reportLayout.companyName) {
            mutableStateOf(reportLayout.companyName)
        }

        LaunchedEffect(submitterNameInput, companyNameInput) {
            if (submitterNameInput != reportLayout.submitterName || companyNameInput != reportLayout.companyName) {
                delay(400L)
                viewModel.updateReportLayoutSettings(
                    reportLayout.copy(
                        submitterName = submitterNameInput,
                        companyName = companyNameInput
                    )
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Reporting & PDF Layout",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Customize submitter profile, page layout, grouping & receipt appendix",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                OutlinedTextField(
                    value = submitterNameInput,
                    onValueChange = { submitterNameInput = it },
                    label = { Text("Default Submitter Name") },
                    placeholder = { Text("Your full name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = companyNameInput,
                    onValueChange = { companyNameInput = it },
                    label = { Text("Company / Department Header") },
                    placeholder = { Text("e.g. Acme Corp") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider()
                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "PDF Paper Size & Orientation",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PdfPaperSize.entries.forEach { size ->
                        FilterChip(
                            selected = reportLayout.paperSize == size,
                            onClick = { viewModel.updateReportLayoutSettings(reportLayout.copy(paperSize = size)) },
                            label = { Text(size.label) }
                        )
                    }
                    PdfOrientation.entries.forEach { orientation ->
                        FilterChip(
                            selected = reportLayout.orientation == orientation,
                            onClick = { viewModel.updateReportLayoutSettings(reportLayout.copy(orientation = orientation)) },
                            label = { Text(orientation.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Expense Table Grouping & Subtotals",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PdfGroupingMode.entries.forEach { mode ->
                        FilterChip(
                            selected = reportLayout.groupingMode == mode,
                            onClick = { viewModel.updateReportLayoutSettings(reportLayout.copy(groupingMode = mode)) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Receipt Appendix Layout",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ReceiptAppendixLayout.entries.forEach { layoutMode ->
                        FilterChip(
                            selected = reportLayout.receiptLayout == layoutMode,
                            onClick = { viewModel.updateReportLayoutSettings(reportLayout.copy(receiptLayout = layoutMode)) },
                            label = { Text(layoutMode.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "PDF Color Theme",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    PdfColorTheme.entries.forEach { theme ->
                        FilterChip(
                            selected = reportLayout.colorTheme == theme,
                            onClick = { viewModel.updateReportLayoutSettings(reportLayout.copy(colorTheme = theme)) },
                            label = { Text(theme.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Include Signature & Approval Block",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Adds Employee & Manager signature lines at the bottom of PDF reports",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = reportLayout.includeSignatureBlock,
                        onCheckedChange = {
                            viewModel.updateReportLayoutSettings(reportLayout.copy(includeSignatureBlock = it))
                        }
                    )
                }
            }
        }
    }

    /** Renders export and restore controls for standard JSON or AES-256-GCM encrypted backups. */
    @Composable
    fun BackupCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Cloud & Data Backup",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Export & restore database (mandatory AES-256-GCM encryption)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        try {
                            val fileName = "spentflow_backup_${System.currentTimeMillis()}.json"
                            exportLauncher.launch(fileName)
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No document provider available", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBackupProcessing,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.CloudUpload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Export Encrypted Backup")
                }

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        try {
                            importLauncher.launch(arrayOf("application/json", "*/*"))
                        } catch (_: ActivityNotFoundException) {
                            Toast.makeText(context, "No document picker available", Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBackupProcessing,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(imageVector = Icons.Default.CloudDownload, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Restore Data from Backup File")
                }
            }
        }
    }

    /** Renders the destructive database wipe action card that triggers a confirmation dialog. */
    @Composable
    fun DatabaseManagementCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Database Management",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Spacer(modifier = Modifier.height(12.dp))

                OutlinedButton(
                    onClick = { showClearAllConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralWarning)
                ) {
                    Icon(imageVector = Icons.Default.DeleteSweep, contentDescription = null, tint = CoralWarning)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Clear All Database Records")
                }
            }
        }
    }

    /** Renders application version, Android OS level, and technology stack metadata. */
    @Composable
    fun AboutCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "SpentFlow",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Version ${BuildConfig.VERSION_NAME} • Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\nBuilt with Jetpack Compose, Room DB & Kotlin",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (adaptiveInfo.gridColumns >= 2) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            SettingsHeader()
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "home_currency") { HomeCurrencyCard() }
                    item(key = "exchange_rates") { ExchangeRatesCard() }
                    item(key = "launcher_icon") { AppLauncherIconCard() }
                    item(key = "backup_card") { BackupCard() }
                    item(key = "db_management") { DatabaseManagementCard() }
                    item(key = "about") { AboutCard() }
                    item(key = "left_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "report_layout") { ReportLayoutCard() }
                    item(key = "right_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "top_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
            item(key = "header") { SettingsHeader() }
            item(key = "home_currency") { HomeCurrencyCard() }
            item(key = "exchange_rates") { ExchangeRatesCard() }
            item(key = "launcher_icon") { AppLauncherIconCard() }
            item(key = "report_layout") { ReportLayoutCard() }
            item(key = "backup_card") { BackupCard() }
            item(key = "db_management") { DatabaseManagementCard() }
            item(key = "about") { AboutCard() }
            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}
