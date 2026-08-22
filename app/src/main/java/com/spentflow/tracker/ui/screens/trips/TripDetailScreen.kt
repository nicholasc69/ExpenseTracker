package com.spentflow.tracker.ui.screens.trips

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.theme.CoralWarning
import com.spentflow.tracker.ui.theme.EmeraldDark
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    tripId: Long,
    viewModel: TripViewModel,
    onNavigateBack: () -> Unit,
    onNavigateToAddExpenseToTrip: (Long) -> Unit,
    onNavigateToEditExpense: (Long) -> Unit,
    onNavigateToReportDetail: (Long) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val trip = uiState.trips.find { it.id == tripId }

    if (trip == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Trip not found")
        }
        return
    }

    var showEditRateDialog by remember { mutableStateOf(false) }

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
        topBar = {
            TopAppBar(
                title = { Text(trip.destination, fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        viewModel.deleteTrip(tripId)
                        onNavigateBack()
                    }) {
                        Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete Trip", tint = CoralWarning)
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header Banner
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.FlightTakeoff, contentDescription = null, tint = EmeraldPrimary)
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
                                Text(
                                    text = "Fixed Rate: 1 ${trip.currency} = ${trip.customExchangeRate} ${uiState.homeCurrency}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                    color = EmeraldDark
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
                                    text = CurrencyUtils.formatAmount(
                                        trip.totalSpentInHomeCurrency(uiState.homeCurrency),
                                        uiState.homeCurrency
                                    ),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold, color = EmeraldDark)
                                )
                            }
                        }
                    }
                }
            }

            // Generate Trip Expense Report Action
            item {
                Button(
                    onClick = {
                        viewModel.createReportFromTrip(trip) { reportId ->
                            onNavigateToReportDetail(reportId)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Description, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Generate Trip Expense Report", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }

            // Included Receipts Section Header
            item {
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

            // Expense List
            if (trip.expenses.isEmpty()) {
                item {
                    Text(
                        text = "No receipts attached to this trip yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(trip.expenses) { expense ->
                    ExpenseCard(
                        expense = expense,
                        onClick = { onNavigateToEditExpense(expense.id) },
                        homeCurrency = uiState.homeCurrency
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(30.dp)) }
        }
    }
}
