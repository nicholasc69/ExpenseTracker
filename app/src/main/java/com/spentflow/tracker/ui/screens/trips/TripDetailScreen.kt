package com.spentflow.tracker.ui.screens.trips

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spentflow.tracker.ui.adaptive.AdaptiveFormContainer
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils

/**
 * Displays the details of a single business trip, including destination metadata, travel dates,
 * home-currency total cost, custom exchange rate configuration, trip report generation, and
 * attached trip receipts.
 *
 * Provides confirmation dialogs for deleting the trip (while retaining associated expenses as
 * general expenses) and editing or resetting the custom exchange rate via
 * [EditTripExchangeRateDialog]. Shows a loading spinner or "Trip not found" fallback if the trip
 * cannot be resolved from [viewModel].
 *
 * @param tripId Identifier of the trip to display.
 * @param viewModel ViewModel supplying trip state and delete, rate update, and report creation actions.
 * @param onNavigateBack Invoked when navigating back or after deleting the trip.
 * @param onNavigateToAddExpenseToTrip Invoked with [tripId] when adding a new receipt to this trip.
 * @param onNavigateToEditExpense Invoked with an expense ID when tapping an attached receipt card.
 * @param onNavigateToReportDetail Invoked with the generated report ID after creating a trip report.
 * @param isEmbedded When `true`, omits the top bar back button for embedded two-pane layouts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    tripId: Long,
    viewModel: TripViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAddExpenseToTrip: (Long) -> Unit,
    onNavigateToEditExpense: (Long) -> Unit,
    onNavigateToReportDetail: (Long) -> Unit,
    isEmbedded: Boolean = false
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val trip = remember(uiState.trips, tripId) { uiState.trips.find { it.id == tripId } }

    if (trip == null) {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            topBar = {
                TopAppBar(
                    windowInsets = WindowInsets(0),
                    title = { Text("Trip Details") },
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
                if (uiState.isLoading) {
                    CircularProgressIndicator()
                } else {
                    Text("Trip not found")
                }
            }
        }
        return
    }

    var showEditRateDialog by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm by rememberSaveable { mutableStateOf(false) }
    var isGeneratingReport by remember { mutableStateOf(false) }
    val totalInHome = remember(trip, uiState.homeCurrency, uiState.rateSyncTimestamp) {
        trip.totalSpentInHomeCurrency(uiState.homeCurrency)
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Trip") },
            text = { Text("Delete \"${trip.destination}\"? Associated expenses will remain saved as general expenses.") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        viewModel.deleteTrip(tripId)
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

    if (showEditRateDialog) {
        EditTripExchangeRateDialog(
            currentRate = trip.customExchangeRate,
            tripCurrency = trip.currency,
            homeCurrency = uiState.homeCurrency,
            onDismiss = { showEditRateDialog = false },
            onSaveRate = { rate ->
                viewModel.updateTripExchangeRate(trip, rate)
                showEditRateDialog = false
            }
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text(trip.destination, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (!isEmbedded) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { showDeleteConfirm = true }) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Trip", tint = CoralWarning)
                    }
                }
            )
        }
    ) { padding ->
        AdaptiveFormContainer(
            modifier = Modifier.padding(padding),
            maxWidth = if (isEmbedded) 960.dp else 760.dp
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            item(key = "trip_header") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = AppIcons.FlightTakeoff, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = trip.destination,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        if (trip.purpose.isNotBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = trip.purpose,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (trip.customExchangeRate != null) {
                                val targetHome = trip.customExchangeRateHomeCurrency ?: uiState.homeCurrency
                                Text(
                                    text = "Fixed Rate: 1 ${trip.currency} = ${trip.customExchangeRate} $targetHome",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            } else {
                                Text(
                                    text = "Rate: Live Market Rates",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            TextButton(onClick = { showEditRateDialog = true }) {
                                Text(if (trip.customExchangeRate != null) "Edit Rate" else "Set Custom Rate")
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Dates", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = "${DateUtils.formatDateShort(trip.startDate)} - ${DateUtils.formatDateShort(trip.endDate)}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text("Total Trip Cost", style = MaterialTheme.typography.labelMedium)
                                Text(
                                    text = CurrencyUtils.formatAmount(totalInHome, uiState.homeCurrency),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                )
                            }
                        }
                    }
                }
            }

            item(key = "generate_report") {
                Button(
                    onClick = {
                        if (!isGeneratingReport) {
                            isGeneratingReport = true
                            viewModel.createReportFromTrip(trip) { reportId ->
                                isGeneratingReport = false
                                if (reportId != null) {
                                    onNavigateToReportDetail(reportId)
                                } else {
                                    Toast.makeText(context, "Unable to generate trip report", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    enabled = !isGeneratingReport,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    if (isGeneratingReport) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.Black, strokeWidth = 2.dp)
                    } else {
                        Icon(imageVector = AppIcons.Description, contentDescription = null, tint = Color.Black)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Generate Trip Expense Report", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                }
            }

            item(key = "receipts_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Trip Receipts (${trip.expenseCount})",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )

                    TextButton(onClick = { onNavigateToAddExpenseToTrip(tripId) }) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Receipt")
                    }
                }
            }

            if (trip.expenses.isEmpty()) {
                item(key = "empty_trip_expenses") {
                    Text(
                        text = "No receipts attached to this trip yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(items = trip.expenses, key = { it.id }) { expense ->
                    ExpenseCard(
                        expense = expense,
                        onClick = { onNavigateToEditExpense(expense.id) },
                        homeCurrency = uiState.homeCurrency,
                        trip = trip
                    )
                }
            }

            item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(30.dp)) }
            }
        }
    }
}
