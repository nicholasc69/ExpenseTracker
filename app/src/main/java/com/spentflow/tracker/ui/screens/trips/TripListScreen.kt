package com.spentflow.tracker.ui.screens.trips

import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spentflow.tracker.data.model.TripStatus
import com.spentflow.tracker.ui.adaptive.HingeAwareTwoPaneLayout
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.TripCard
import com.spentflow.tracker.ui.theme.AppIcons

/**
 * Displays the list of business trips with [TripStatus] filter chips, trip creation via
 * [CreateTripDialog], and an adaptive two-pane list-detail layout on larger or foldable displays.
 *
 * In two-pane mode (`useTwoPaneListDetail`), renders a [HingeAwareTwoPaneLayout] with an embedded
 * [TripDetailScreen] for the active selection (falling back to the first visible trip). Creating a
 * trip immediately selects it and invokes [onNavigateToTripDetail].
 *
 * @param viewModel ViewModel supplying trip list state, status filtering, and trip creation actions.
 * @param onNavigateToTripDetail Invoked with a trip ID when selecting or creating a trip.
 * @param selectedTripId Currently selected trip ID for list highlighting and two-pane detail display.
 * @param onSelectTrip Invoked when the selected trip changes or is cleared in two-pane mode.
 * @param onNavigateToAddExpenseToTrip Invoked with a trip ID from the embedded detail pane to add a receipt.
 * @param onNavigateToEditExpense Invoked with an expense ID from the embedded detail pane to edit a receipt.
 * @param onNavigateToReportDetail Invoked with a generated report ID from the embedded detail pane.
 * @param onNavigateToSettings Optional callback to open settings; hides the settings button when `null`.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TripListScreen(
    viewModel: TripViewModel,
    onNavigateToTripDetail: (Long) -> Unit,
    selectedTripId: Long? = null,
    onSelectTrip: (Long?) -> Unit = {},
    onNavigateToAddExpenseToTrip: (Long) -> Unit = {},
    onNavigateToEditExpense: (Long) -> Unit = {},
    onNavigateToReportDetail: (Long) -> Unit = {},
    onNavigateToSettings: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showCreateDialog by rememberSaveable { mutableStateOf(false) }

    val effectiveSelectedTripId = remember(selectedTripId, uiState.trips, uiState.filteredTrips) {
        selectedTripId?.takeIf { id -> uiState.trips.any { it.id == id } }
            ?: uiState.filteredTrips.firstOrNull()?.id
    }

    if (showCreateDialog) {
        CreateTripDialog(
            homeCurrency = uiState.homeCurrency,
            onDismiss = { showCreateDialog = false },
            onCreateTrip = { dest, purp, start, end, curr, customRate ->
                viewModel.createTrip(dest, purp, start, end, curr, TripStatus.ACTIVE, customRate) { tripId ->
                    showCreateDialog = false
                    if (tripId != null) {
                        onSelectTrip(tripId)
                        onNavigateToTripDetail(tripId)
                    } else {
                        Toast.makeText(context, "Unable to create trip", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    /** Renders the primary trip list scaffold, status filter chips, and trip cards. */
    @Composable
    fun TripListPane() {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { showCreateDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Create Trip"
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Business Trips",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Manage travel expenses & generate trip reports",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (onNavigateToSettings != null) {
                        IconButton(onClick = onNavigateToSettings) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = uiState.selectedStatusFilter == null,
                        onClick = { viewModel.onStatusFilterChanged(null) },
                        label = { Text("All Trips") }
                    )

                    TripStatus.entries.forEach { status ->
                        FilterChip(
                            selected = uiState.selectedStatusFilter == status,
                            onClick = { viewModel.onStatusFilterChanged(status) },
                            label = { Text(status.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (uiState.isLoading) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (uiState.filteredTrips.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = AppIcons.FlightTakeoff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(16.dp)
                            )
                            Text(
                                text = "No business trips found",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (!adaptiveInfo.useTwoPaneListDetail && adaptiveInfo.gridColumns >= 2) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 300.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        gridItems(items = uiState.filteredTrips, key = { it.id }) { trip ->
                            TripCard(
                                trip = trip,
                                onClick = {
                                    onSelectTrip(trip.id)
                                    onNavigateToTripDetail(trip.id)
                                },
                                homeCurrency = uiState.homeCurrency,
                                isSelected = false
                            )
                        }
                        item(key = "bottom_spacer", span = { GridItemSpan(maxLineSpan) }) {
                            Spacer(modifier = Modifier.height(80.dp))
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(items = uiState.filteredTrips, key = { it.id }) { trip ->
                            TripCard(
                                trip = trip,
                                onClick = {
                                    onSelectTrip(trip.id)
                                    onNavigateToTripDetail(trip.id)
                                },
                                homeCurrency = uiState.homeCurrency,
                                isSelected = adaptiveInfo.useTwoPaneListDetail && trip.id == effectiveSelectedTripId
                            )
                        }
                        item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }

    if (adaptiveInfo.useTwoPaneListDetail) {
        HingeAwareTwoPaneLayout(
            listPane = { TripListPane() },
            detailPane = {
                if (effectiveSelectedTripId != null) {
                    TripDetailScreen(
                        tripId = effectiveSelectedTripId,
                        viewModel = viewModel,
                        onNavigateBack = { onSelectTrip(null) },
                        onNavigateToAddExpenseToTrip = onNavigateToAddExpenseToTrip,
                        onNavigateToEditExpense = onNavigateToEditExpense,
                        onNavigateToReportDetail = onNavigateToReportDetail,
                        isEmbedded = true
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = AppIcons.FlightTakeoff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Select or create a business trip",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Trip details, custom exchange rates & attached receipts appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        )
    } else {
        TripListPane()
    }
}
