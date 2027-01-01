package com.spentflow.tracker.ui.screens.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.spentflow.tracker.ui.adaptive.AdaptiveNavigationMode
import com.spentflow.tracker.ui.adaptive.LocalAdaptiveLayoutInfo
import com.spentflow.tracker.ui.components.DonutCategoryChart
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.components.ReceiptScannerModal
import com.spentflow.tracker.ui.components.ReportCard
import com.spentflow.tracker.ui.theme.AppIcons
import com.spentflow.tracker.ui.theme.EmeraldPrimary
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.OcrScanResult

/**
 * Main overview screen displaying total spending metrics, quick actions (SmartScan receipt
 * capture, manual expense entry, and new report creation), a category breakdown chart, active
 * expense reports, and a recent expenses feed.
 *
 * Adapts between a two-column layout on wider displays (`gridColumns >= 2`) and a single-column
 * scrolling layout on compact screens, and hosts the [ReceiptScannerModal] overlay when triggered.
 *
 * @param viewModel The [DashboardViewModel] supplying dashboard state via
 * [DashboardViewModel.uiState].
 * @param onNavigateToAddExpense Callback to open the add/edit expense flow, taking an optional
 * existing expense ID and an optional prefilled report ID.
 * @param onNavigateToExpenseList Callback to navigate to the full expenses list screen.
 * @param onNavigateToReportList Callback to navigate to the full expense reports list screen.
 * @param onNavigateToReportDetail Callback invoked with a report ID when an active report card is
 * tapped.
 * @param onNavigateToCreateReport Callback to open the new expense report creation flow.
 * @param onReceiptScannedAutoFill Callback invoked with the [OcrScanResult] after a receipt scan
 * completes.
 * @param onNavigateToSettings Optional callback invoked when the settings icon is tapped; when
 * `null`, the settings button is omitted.
 */

@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    onNavigateToAddExpense: (Long?, Long?) -> Unit,
    onNavigateToExpenseList: () -> Unit,
    onNavigateToReportList: () -> Unit,
    onNavigateToReportDetail: (Long) -> Unit,
    onNavigateToCreateReport: () -> Unit,
    onReceiptScannedAutoFill: (OcrScanResult) -> Unit,
    onNavigateToSettings: (() -> Unit)? = null
) {
    val adaptiveInfo = LocalAdaptiveLayoutInfo.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var showScannerModal by rememberSaveable { mutableStateOf(false) }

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
    fun GreetingHeader() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SpentFlow Overview",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Track expenses, scan receipts & submit reports",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (adaptiveInfo.navigationMode != AdaptiveNavigationMode.NAVIGATION_RAIL) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(EmeraldPrimary)
                            .clickable { showScannerModal = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = AppIcons.AutoAwesome,
                            contentDescription = "SmartScan",
                            tint = Color.Black
                        )
                    }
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
    }

    @Composable
    fun SummaryStatsSection() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SummaryStatCard(
                title = "Total Spent",
                amount = CurrencyUtils.formatAmount(uiState.totalSpent, uiState.currencyCode),
                subtitle = "All recorded expenses",
                color = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f)
            )

            SummaryStatCard(
                title = "Reports Total",
                amount = CurrencyUtils.formatAmount(uiState.totalReportSpent, uiState.currencyCode),
                subtitle = "Saved in reports",
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
        }
    }

    @Composable
    fun QuickActionsSection() {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickActionButton(
                icon = AppIcons.AutoAwesome,
                label = "SmartScan",
                bgColor = EmeraldPrimary,
                contentColor = Color.Black,
                onClick = { showScannerModal = true },
                modifier = Modifier.weight(1f)
            )

            QuickActionButton(
                icon = Icons.Default.Add,
                label = "Add Expense",
                bgColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { onNavigateToAddExpense(null, null) },
                modifier = Modifier.weight(1f)
            )

            QuickActionButton(
                icon = AppIcons.Description,
                label = "New Report",
                bgColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = { onNavigateToCreateReport() },
                modifier = Modifier.weight(1f)
            )
        }
    }

    @Composable
    fun CategoryBreakdownCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Category Breakdown",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                DonutCategoryChart(
                    categorySpends = uiState.categorySpends,
                    currencyCode = uiState.currencyCode
                )
            }
        }
    }

    @Composable
    fun EmptyActiveReportsCard() {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = AppIcons.ReceiptLong,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "No active reports",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
                Text(
                    text = "Group your expenses into a report for easy submission.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (adaptiveInfo.useSideBySideColumns) {
        // Two-column split dashboard optimized for unfolded landscape (Expanded) & Book posture
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))
            GreetingHeader()
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Left Column: Metrics, Quick Actions & Category Breakdown
                LazyColumn(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item(key = "summary_cards") { SummaryStatsSection() }
                    item(key = "quick_actions") { QuickActionsSection() }
                    item(key = "category_chart") { CategoryBreakdownCard() }
                    item(key = "left_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
                }

                // Right Column: Active Expense Reports & Recent Expenses feed
                LazyColumn(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item(key = "reports_header") {
                        SectionHeaderRow(
                            title = "Expense Reports",
                            onViewAll = onNavigateToReportList
                        )
                    }

                    if (uiState.activeReports.isEmpty()) {
                        item(key = "empty_reports") { EmptyActiveReportsCard() }
                    } else {
                        items(items = uiState.activeReports, key = { "rep_${it.id}" }) { report ->
                            ReportCard(
                                report = report,
                                tripsById = uiState.tripsById,
                                onClick = { onNavigateToReportDetail(report.id) }
                            )
                        }
                    }

                    item(key = "expenses_header") {
                        Spacer(modifier = Modifier.height(4.dp))
                        SectionHeaderRow(
                            title = "Recent Expenses",
                            onViewAll = onNavigateToExpenseList
                        )
                    }

                    items(items = uiState.recentExpenses, key = { "exp_${it.id}" }) { expense ->
                        ExpenseCard(
                            expense = expense,
                            onClick = { onNavigateToAddExpense(expense.id, null) },
                            homeCurrency = uiState.currencyCode,
                            trip = expense.tripId?.let { uiState.tripsById[it] }
                        )
                    }

                    item(key = "right_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    } else if (adaptiveInfo.gridColumns >= 2) {
        // Unfolded portrait layout (Medium width, ~736x975dp): full-width top bands + 2-column feeds
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item(key = "portrait_top_spacer") { Spacer(modifier = Modifier.height(8.dp)) }
            item(key = "portrait_header") { GreetingHeader() }
            item(key = "portrait_summary") { SummaryStatsSection() }
            item(key = "portrait_quick_actions") { QuickActionsSection() }
            item(key = "portrait_category_chart") { CategoryBreakdownCard() }

            item(key = "portrait_reports_header") {
                SectionHeaderRow(
                    title = "Expense Reports",
                    onViewAll = onNavigateToReportList
                )
            }

            if (uiState.activeReports.isEmpty()) {
                item(key = "portrait_empty_reports") { EmptyActiveReportsCard() }
            } else {
                items(
                    items = uiState.activeReports.chunked(2),
                    key = { pair -> "rep_row_${pair.first().id}" }
                ) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { report ->
                            ReportCard(
                                report = report,
                                tripsById = uiState.tripsById,
                                onClick = { onNavigateToReportDetail(report.id) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            item(key = "portrait_expenses_header") {
                Spacer(modifier = Modifier.height(4.dp))
                SectionHeaderRow(
                    title = "Recent Expenses",
                    onViewAll = onNavigateToExpenseList
                )
            }

            items(
                items = uiState.recentExpenses,
                key = { "portrait_exp_${it.id}" }
            ) { expense ->
                ExpenseCard(
                    expense = expense,
                    onClick = { onNavigateToAddExpense(expense.id, null) },
                    homeCurrency = uiState.currencyCode,
                    trip = expense.tripId?.let { uiState.tripsById[it] },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item(key = "portrait_bottom_spacer") { Spacer(modifier = Modifier.height(24.dp)) }
        }
    } else {
        // Compact single-column layout (e.g. 5.5" 16:10 cover screen)
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }
            item { GreetingHeader() }
            item { SummaryStatsSection() }
            item { QuickActionsSection() }
            item { CategoryBreakdownCard() }

            item {
                SectionHeaderRow(
                    title = "Expense Reports",
                    onViewAll = onNavigateToReportList
                )
            }

            if (uiState.activeReports.isEmpty()) {
                item { EmptyActiveReportsCard() }
            } else {
                items(items = uiState.activeReports, key = { it.id }) { report ->
                    ReportCard(
                        report = report,
                        tripsById = uiState.tripsById,
                        onClick = { onNavigateToReportDetail(report.id) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(8.dp))
                SectionHeaderRow(
                    title = "Recent Expenses",
                    onViewAll = onNavigateToExpenseList
                )
            }

            items(items = uiState.recentExpenses, key = { it.id }) { expense ->
                ExpenseCard(
                    expense = expense,
                    onClick = { onNavigateToAddExpense(expense.id, null) },
                    homeCurrency = uiState.currencyCode,
                    trip = expense.tripId?.let { uiState.tripsById[it] }
                )
            }

            item { Spacer(modifier = Modifier.height(24.dp)) }
        }
    }
}

/**
 * Displays a dashboard section title paired with a clickable `"View all"` action and trailing
 * chevron icon.
 *
 * @param title Heading text for the section.
 * @param onViewAll Callback invoked when the user taps `"View all"`.
 */
@Composable
private fun SectionHeaderRow(
    title: String,
    onViewAll: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
        )
        Row(
            modifier = Modifier.clickable { onViewAll() },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "View all",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = AppIcons.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/**
 * Styled summary card displaying a metric title, prominent formatted monetary value, and
 * descriptive subtitle.
 *
 * @param title Short label describing the metric.
 * @param amount Pre-formatted monetary amount string.
 * @param subtitle Secondary caption providing context for the metric.
 * @param color Background container color for the card.
 * @param contentColor Foreground text color applied inside the card.
 * @param modifier Optional [Modifier] applied to the card.
 */
@Composable
private fun SummaryStatCard(
    title: String,
    amount: String,
    subtitle: String,
    color: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = color)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = amount,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact clickable action card displaying a leading icon and single-line label for dashboard
 * quick actions.
 *
 * @param icon Vector icon rendered before the label.
 * @param label Short action label, also used as the icon's content description.
 * @param bgColor Background container color of the button card.
 * @param contentColor Tint and text color applied to the icon and label.
 * @param onClick Callback invoked when the button is tapped.
 * @param modifier Optional [Modifier] applied to the card.
 */
@Composable
private fun QuickActionButton(
    icon: ImageVector,
    label: String,
    bgColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = bgColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
