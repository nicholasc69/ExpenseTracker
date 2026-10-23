package com.spentflow.tracker.ui.screens.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.utils.OcrScanResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ExpenseListUiState(
    val expenses: List<Expense> = emptyList(),
    val filteredExpenses: List<Expense> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val onlyReimbursable: Boolean = false,
    val homeCurrency: String = "USD",
    val isLoading: Boolean = false
)

class ExpenseViewModel(
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository
) : ViewModel() {

    private val searchQueryState = MutableStateFlow("")
    private val categoryFilterState = MutableStateFlow<ExpenseCategory?>(null)
    private val reimbursableFilterState = MutableStateFlow(false)

    val uiState: StateFlow<ExpenseListUiState> = combine(
        expenseRepository.allExpenses,
        searchQueryState,
        categoryFilterState,
        reimbursableFilterState,
        expenseRepository.homeCurrencyFlow
    ) { expenses, query, category, reimbursableOnly, homeCurr ->
        val filtered = expenses.filter { expense ->
            val matchesQuery = query.isBlank() ||
                    expense.merchant.contains(query, ignoreCase = true) ||
                    expense.notes.contains(query, ignoreCase = true)
            val matchesCategory = category == null || expense.category == category
            val matchesReimbursable = !reimbursableOnly || expense.isReimbursable

            matchesQuery && matchesCategory && matchesReimbursable
        }

        ExpenseListUiState(
            expenses = expenses,
            filteredExpenses = filtered,
            searchQuery = query,
            selectedCategory = category,
            onlyReimbursable = reimbursableOnly,
            homeCurrency = homeCurr
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ExpenseListUiState(isLoading = true)
    )

    fun onSearchQueryChanged(query: String) {
        searchQueryState.value = query
    }

    fun onCategoryFilterChanged(category: ExpenseCategory?) {
        categoryFilterState.value = category
    }

    fun onReimbursableFilterToggled(enabled: Boolean) {
        reimbursableFilterState.value = enabled
    }

    suspend fun getExpenseById(id: Long): Expense? {
        return expenseRepository.getExpenseById(id)
    }

    fun saveExpense(
        id: Long = 0,
        merchant: String,
        amount: Double,
        currency: String,
        category: ExpenseCategory,
        date: Long,
        notes: String,
        reportId: Long?,
        tripId: Long? = null,
        isReimbursable: Boolean,
        isBusiness: Boolean,
        paymentMethod: PaymentMethod,
        receiptUris: List<String> = emptyList(),
        ocrConfidence: Float? = null,
        onComplete: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val cleanedUris = receiptUris.filter { it.isNotBlank() }
            val isFlagged = amount > 150.0 && cleanedUris.isEmpty()
            val flagReason = if (isFlagged) "Receipt required for expenses over \$150.00" else ""

            val expense = Expense(
                id = id,
                merchant = merchant,
                amount = amount,
                currency = currency,
                category = category,
                date = date,
                notes = notes,
                reportId = reportId,
                tripId = tripId,
                isReimbursable = isReimbursable,
                isBusiness = isBusiness,
                paymentMethod = paymentMethod,
                receiptUris = cleanedUris,
                receiptOcrConfidence = ocrConfidence,
                isFlagged = isFlagged,
                flagReason = flagReason
            )

            val savedId = if (id == 0L) {
                expenseRepository.insertExpense(expense)
            } else {
                expenseRepository.updateExpense(expense)
                id
            }

            onComplete(savedId)
        }
    }

    fun deleteExpenseById(id: Long) {
        viewModelScope.launch {
            expenseRepository.deleteExpenseById(id)
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.deleteExpense(expense)
        }
    }
}
