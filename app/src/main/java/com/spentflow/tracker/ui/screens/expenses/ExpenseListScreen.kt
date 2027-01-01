package com.spentflow.tracker.ui.screens.expenses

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.ui.adaptive.AdaptiveNavigationMode
import com.spentflow.tracker.ui.adaptive.HingeAwareTwoPaneLayout
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.components.ReceiptScannerModal
import com.spentflow.tracker.ui.screens.reports.ReportViewModel
import com.spentflow.tracker.ui.screens.trips.TripViewModel
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.OcrScanResult

/**
 * Displays the searchable, category-filterable list of recorded expenses along with floating
 * action buttons for SmartScan receipt capture and manual expense creation.
 *
 * On wide or foldable displays where [LocalAdaptiveLayoutInfo] enables two-pane list-detail mode
 * (`useTwoPaneListDetail`), renders a [HingeAwareTwoPaneLayout] pairing the expense list with an
 * embedded [AddEditExpenseScreen] detail pane; on compact displays, renders only the list pane.
 *
 * @param viewModel The [ExpenseViewModel] providing expense list state and search/category filter
 * actions.
 * @param onNavigateToAddExpense Callback to open the add/edit expense screen, receiving an
 * optional expense ID and an optional prefilled report ID.
 * @param onReceiptScannedAutoFill Callback invoked with an [OcrScanResult] when a receipt scan
 * completes from the modal.
 * @param selectedExpenseId ID of the currently selected expense in two-pane mode, or `null` when
 * creating a new expense.
 * @param onSelectExpense Callback invoked when the active expense selection changes or is cleared
 * (`null`).
 * @param tripViewModel Optional [TripViewModel] forwarded to the embedded [AddEditExpenseScreen]
 * for business trip selection.
 * @param reportViewModel Optional [ReportViewModel] forwarded to the embedded
 * [AddEditExpenseScreen] for report assignment.
 * @param onNavigateToSettings Optional callback invoked when the settings icon is tapped; when
 * `null`, the settings button is omitted.
 */
@Composable
fun ExpenseListScreen(
    viewModel: ExpenseViewModel,
    onNavigateToAddExpense: (Long?, Long?) -> Unit,
    onReceiptScannedAutoFill: (OcrScanResult) -> Unit,
    selectedExpenseId: Long? = null,
    onSelectExpense: (Long?) -> Unit = {},
    tripViewModel: TripViewModel? = null,
    reportViewModel: ReportViewModel? = null,
    onNavigateToSettings: (() -> Unit)? = null
) {
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val tripsUiState = tripViewModel?.uiState?.collectAsStateWithLifecycle()
    val tripsById = remember(tripsUiState?.value?.trips) {
        tripsUiState?.value?.trips?.associateBy { it.id }.orEmpty()
    }
    var showScannerModal by rememberSaveable { mutableStateOf(false) }

    val effectiveSelectedExpenseId = remember(selectedExpenseId, uiState.expenses) {
        selectedExpenseId?.takeIf { id -> uiState.expenses.any { it.id == id } }
    }

    if (showScannerModal) {
        ReceiptScannerModal(
            onDismiss = { showScannerModal = false },
            onReceiptScanned = { result ->
                showScannerModal = false
                onReceiptScannedAutoFill(result)
            }
        )
    }

    @Composable
    fun ExpenseListPane() {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            floatingActionButton = {
                Column(horizontalAlignment = Alignment.End) {
                    if (adaptiveInfo.navigationMode != AdaptiveNavigationMode.NAVIGATION_RAIL) {
                        FloatingActionButton(
                            onClick = { showScannerModal = true },
                            containerColor = EmeraldPrimary,
                            contentColor = Color.Black,
                            modifier = Modifier.padding(bottom = 8.dp)
                        ) {
                            Icon(imageVector = AppIcons.AutoAwesome, contentDescription = "Scan Receipt")
                        }
                    }

                    FloatingActionButton(
                        onClick = {
                            onSelectExpense(null)
                            onNavigateToAddExpense(null, null)
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Expense")
                    }
                }
            }
        ) { paddingValues ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "All Expenses",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )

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

                // Search Bar (immediate local echo, debounced filtering in ViewModel)
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.onSearchQueryChanged(it) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(text = "Search merchant, notes...") },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    singleLine = true
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Category & Reimbursable Filter Bar
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item(key = "reimbursable_only") {
                        FilterChip(
                            selected = uiState.onlyReimbursable,
                            onClick = { viewModel.onReimbursableFilterToggled(!uiState.onlyReimbursable) },
                            label = { Text(text = "Reimbursable") }
                        )
                    }

                    item(key = "all_categories") {
                        FilterChip(
                            selected = uiState.selectedCategory == null,
                            onClick = { viewModel.onCategoryFilterChanged(null) },
                            label = { Text(text = "All Categories") }
                        )
                    }

                    items(items = ExpenseCategory.entries, key = { it.name }) { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = {
                                viewModel.onCategoryFilterChanged(
                                    if (uiState.selectedCategory == category) null else category
                                )
                            },
                            label = { Text(text = category.displayName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Expenses List
                when {
                    uiState.isLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                    uiState.filteredExpenses.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = AppIcons.Receipt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No expenses found",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    else -> {
                        if (!adaptiveInfo.useTwoPaneListDetail && adaptiveInfo.gridColumns >= 2) {
                            LazyVerticalGrid(
                                columns = GridCells.Adaptive(minSize = 300.dp),
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                gridItems(items = uiState.filteredExpenses, key = { it.id }) { expense ->
                                    ExpenseCard(
                                        expense = expense,
                                        onClick = {
                                            onSelectExpense(expense.id)
                                            onNavigateToAddExpense(expense.id, null)
                                        },
                                        homeCurrency = uiState.homeCurrency,
                                        trip = expense.tripId?.let { tripsById[it] },
                                        isSelected = false
                                    )
                                }
                                item(key = "bottom_spacer", span = { GridItemSpan(maxLineSpan) }) {
                                    Spacer(modifier = Modifier.height(80.dp))
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(items = uiState.filteredExpenses, key = { it.id }) { expense ->
                                    ExpenseCard(
                                        expense = expense,
                                        onClick = {
                                            onSelectExpense(expense.id)
                                            onNavigateToAddExpense(expense.id, null)
                                        },
                                        homeCurrency = uiState.homeCurrency,
                                        trip = expense.tripId?.let { tripsById[it] },
                                        isSelected = adaptiveInfo.useTwoPaneListDetail && expense.id == effectiveSelectedExpenseId
                                    )
                                }
                                item(key = "bottom_spacer") { Spacer(modifier = Modifier.height(80.dp)) }
                            }
                        }
                    }
                }
            }
        }
    }

    if (adaptiveInfo.useTwoPaneListDetail) {
        HingeAwareTwoPaneLayout(
            listPane = { ExpenseListPane() },
            detailPane = {
                AddEditExpenseScreen(
                    expenseId = effectiveSelectedExpenseId,
                    prefilledReportId = null,
                    prefilledTripId = null,
                    viewModel = viewModel,
                    tripViewModel = tripViewModel,
                    reportViewModel = reportViewModel,
                    onNavigateBack = { onSelectExpense(null) },
                    isEmbedded = true
                )
            }
        )
    } else {
        ExpenseListPane()
    }
}
