package com.spentflow.tracker.ui.screens.reports

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.spentflow.tracker.ui.adaptive.AdaptiveFormContainer
import com.spentflow.tracker.ui.components.CurrencyDropdown
import com.spentflow.tracker.ui.components.ExpenseCard
import com.spentflow.tracker.ui.screens.expenses.ExpenseViewModel

/**
 * Screen for creating a new expense report and optionally attaching unassigned expenses.
 *
 * Defaults the report currency to the user's configured home currency from [expenseViewModel]
 * until the user selects a different currency. Disables repeated submissions while a creation
 * request is in flight and displays a toast if creation fails.
 *
 * @param reportViewModel ViewModel used to persist the newly created report.
 * @param expenseViewModel ViewModel supplying the home currency and unassigned expenses list.
 * @param onNavigateBack Invoked when the user taps the top bar back navigation button.
 * @param onReportCreated Invoked with the newly created report ID after creation succeeds.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateReportScreen(
    reportViewModel: ReportViewModel,
    expenseViewModel: ExpenseViewModel,
    onNavigateBack: () -> Unit,
    onReportCreated: (Long) -> Unit
) {
    val context = LocalContext.current
    val expensesState by expenseViewModel.uiState.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var currencyCode by rememberSaveable { mutableStateOf("") }
    var selectedExpenseIds by rememberSaveable { mutableStateOf<List<Long>>(emptyList()) }
    var isSubmitting by remember { mutableStateOf(false) }

    LaunchedEffect(expensesState.homeCurrency) {
        if (currencyCode.isBlank()) {
            currencyCode = expensesState.homeCurrency
        }
    }

    val effectiveCurrency = currencyCode.ifBlank { expensesState.homeCurrency }
    val unassignedExpenses = remember(expensesState.expenses) {
        expensesState.expenses.filter { it.reportId == null }
    }
    val selectedIdSet = remember(selectedExpenseIds) { selectedExpenseIds.toSet() }

    /** Toggles whether the expense with the given [id] is attached to the new report. */
    fun toggleExpense(id: Long) {
        selectedExpenseIds = if (id in selectedIdSet) {
            selectedExpenseIds - id
        } else {
            selectedExpenseIds + id
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0),
                title = { Text("Create Expense Report", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        AdaptiveFormContainer(
            modifier = Modifier.padding(paddingValues),
            maxWidth = 840.dp
        ) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            item(key = "spacer_top") { Spacer(modifier = Modifier.height(8.dp)) }

            item(key = "field_title") {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Report Title *") },
                    placeholder = { Text("e.g. San Francisco Tech Summit 2026") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    singleLine = true
                )
            }

            item(key = "field_description") {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description & Purpose") },
                    placeholder = { Text("Add trip summary or project code...") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    maxLines = 3
                )
            }

            item(key = "field_currency") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Report Currency",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    CurrencyDropdown(
                        selectedCurrencyCode = effectiveCurrency,
                        onCurrencySelected = { currencyCode = it.code }
                    )
                }
            }

            item(key = "unassigned_header") {
                Text(
                    text = "Attach Unassigned Expenses (${unassignedExpenses.size})",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            }

            if (unassignedExpenses.isEmpty()) {
                item(key = "unassigned_empty") {
                    Text(
                        text = "No unassigned expenses available. You can add expenses to this report later.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(items = unassignedExpenses, key = { it.id }) { expense ->
                    val isSelected = expense.id in selectedIdSet
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { toggleExpense(expense.id) },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = { toggleExpense(expense.id) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            ExpenseCard(
                                expense = expense,
                                onClick = { toggleExpense(expense.id) },
                                homeCurrency = expensesState.homeCurrency
                            )
                        }
                    }
                }
            }

            item(key = "submit_button") {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (!isSubmitting && title.isNotBlank()) {
                            isSubmitting = true
                            reportViewModel.createReport(
                                title = title.trim(),
                                description = description.trim(),
                                currency = effectiveCurrency,
                                initialExpenseIds = selectedExpenseIds,
                                onCreated = { id ->
                                    isSubmitting = false
                                    if (id != null) {
                                        onReportCreated(id)
                                    } else {
                                        Toast.makeText(context, "Unable to create report", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        }
                    },
                    enabled = !isSubmitting && title.isNotBlank(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text(
                            text = "Create Report",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(30.dp))
            }
            }
        }
    }
}
