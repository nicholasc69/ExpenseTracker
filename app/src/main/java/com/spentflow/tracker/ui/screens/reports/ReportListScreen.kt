package com.spentflow.tracker.ui.screens.reports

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spentflow.tracker.ui.adaptive.HingeAwareTwoPaneLayout
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.ReportCard
import com.spentflow.tracker.ui.theme.AppIcons

/**
 * Displays the list of expense reports with sorting controls, compact/detailed card layout toggling,
 * and an adaptive two-pane layout on larger or foldable displays.
 *
 * In single-pane mode, tapping a report invokes [onNavigateToReportDetail]. In two-pane mode
 * (`useTwoPaneListDetail`), the screen renders a [HingeAwareTwoPaneLayout] with an embedded
 * [ReportDetailScreen] for the currently selected report (falling back to the first visible report).
 *
 * @param viewModel ViewModel providing report list state, sort mode, and compact layout toggling.
 * @param onNavigateToReportDetail Invoked with the selected report ID to open its detail view.
 * @param onNavigateToCreateReport Invoked when the user taps the create-report floating action button.
 * @param selectedReportId Currently selected report ID for highlighting and two-pane detail display.
 * @param onSelectReport Invoked when the selected report changes or is cleared in two-pane mode.
 * @param onNavigateToAddExpenseToReport Invoked with a report ID from the embedded detail pane to add an expense.
 * @param onNavigateToEditExpense Invoked with an expense ID from the embedded detail pane to edit an expense.
 * @param onNavigateToSettings Optional callback to navigate to settings; hides the settings button when `null`.
 */
@Composable
fun ReportListScreen(
    viewModel: ReportViewModel,
    onNavigateToReportDetail: (Long) -> Unit,
    onNavigateToCreateReport: () -> Unit,
    selectedReportId: Long? = null,
    onSelectReport: (Long?) -> Unit = {},
    onNavigateToAddExpenseToReport: (Long) -> Unit = {},
    onNavigateToEditExpense: (Long) -> Unit = {},
    onNavigateToSettings: (() -> Unit)? = null
) {
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val effectiveSelectedReportId = remember(selectedReportId, uiState.reports, uiState.filteredReports) {
        selectedReportId?.takeIf { id -> uiState.reports.any { it.id == id } }
            ?: uiState.filteredReports.firstOrNull()?.id
    }

    /** Renders the primary report list scaffold, header actions, sort chips, and report cards. */
    @Composable
    fun ReportListPane() {
        Scaffold(
            contentWindowInsets = WindowInsets(0),
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onNavigateToCreateReport,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Create Report")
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
                        text = "Expense Reports",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        modifier = Modifier.weight(1f)
                    )

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { viewModel.toggleCompactLayout() }) {
                            Icon(
                                imageVector = if (uiState.isCompactLayout) AppIcons.ViewAgenda else AppIcons.ViewHeadline,
                                contentDescription = if (uiState.isCompactLayout) "Switch to Detailed Cards" else "Switch to Compact Cards",
                                tint = MaterialTheme.colorScheme.primary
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
                }

                Spacer(modifier = Modifier.height(8.dp))

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(items = ReportSortMode.entries, key = { it.name }) { mode ->
                        FilterChip(
                            selected = uiState.sortMode == mode,
                            onClick = { viewModel.setSortMode(mode) },
                            label = { Text(mode.label) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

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
                    uiState.filteredReports.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = AppIcons.Description,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No reports found",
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
                                gridItems(items = uiState.filteredReports, key = { it.id }) { report ->
                                    ReportCard(
                                        report = report,
                                        isCompact = uiState.isCompactLayout,
                                        isSelected = false,
                                        tripsById = uiState.tripsById,
                                        onClick = {
                                            onSelectReport(report.id)
                                            onNavigateToReportDetail(report.id)
                                        }
                                    )
                                }
                                item(key = "bottom_spacer", span = { GridItemSpan(maxLineSpan) }) {
                                    Spacer(modifier = Modifier.height(80.dp))
                                }
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(items = uiState.filteredReports, key = { it.id }) { report ->
                                    ReportCard(
                                        report = report,
                                        isCompact = uiState.isCompactLayout,
                                        isSelected = adaptiveInfo.useTwoPaneListDetail && report.id == effectiveSelectedReportId,
                                        tripsById = uiState.tripsById,
                                        onClick = {
                                            onSelectReport(report.id)
                                            onNavigateToReportDetail(report.id)
                                        }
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
            listPane = { ReportListPane() },
            detailPane = {
                if (effectiveSelectedReportId != null) {
                    ReportDetailScreen(
                        reportId = effectiveSelectedReportId,
                        viewModel = viewModel,
                        onNavigateBack = { onSelectReport(null) },
                        onNavigateToAddExpenseToReport = onNavigateToAddExpenseToReport,
                        onNavigateToEditExpense = onNavigateToEditExpense,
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
                                imageVector = AppIcons.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Select or create an expense report",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Report summaries, PDF/CSV exports & receipt galleries appear here.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        )
    } else {
        ReportListPane()
    }
}
