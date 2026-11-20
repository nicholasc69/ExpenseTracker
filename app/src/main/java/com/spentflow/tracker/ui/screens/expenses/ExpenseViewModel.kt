package com.spentflow.tracker.ui.screens.expenses

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.utils.OcrScanResult
import com.spentflow.tracker.utils.ReceiptImageStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class ExpenseListUiState(
    val expenses: List<Expense> = emptyList(),
    val filteredExpenses: List<Expense> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val onlyReimbursable: Boolean = false,
    val homeCurrency: String = "USD",
    val isLoading: Boolean = false
)

@OptIn(FlowPreview::class)
class ExpenseViewModel(
    appContext: Context,
    private val expenseRepository: ExpenseRepository
) : ViewModel() {

    private val context = appContext.applicationContext
    private val searchQueryState = MutableStateFlow("")
    private val debouncedSearchQuery = searchQueryState.debounce(150L)
    private val categoryFilterState = MutableStateFlow<ExpenseCategory?>(null)
    private val reimbursableFilterState = MutableStateFlow(false)

    // Survives configuration changes and avoids mutating Compose state during composition
    private val _pendingOcrResult = MutableStateFlow<OcrScanResult?>(null)
    val pendingOcrResult: StateFlow<OcrScanResult?> = _pendingOcrResult.asStateFlow()

    val searchQuery: StateFlow<String> = searchQueryState.asStateFlow()

    val uiState: StateFlow<ExpenseListUiState> = combine(
        expenseRepository.allExpenses,
        debouncedSearchQuery,
        categoryFilterState,
        reimbursableFilterState,
        expenseRepository.homeCurrencyFlow
    ) { expenses, query, category, reimbursableOnly, homeCurr ->
        val trimmedQuery = query.trim()
        val filtered = expenses.filter { expense ->
            val matchesQuery = trimmedQuery.isEmpty() ||
                expense.merchant.contains(trimmedQuery, ignoreCase = true) ||
                expense.notes.contains(trimmedQuery, ignoreCase = true)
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
            homeCurrency = homeCurr,
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ExpenseListUiState(isLoading = true)
        )

    fun setPendingOcrResult(result: OcrScanResult?) {
        _pendingOcrResult.value = result
    }

    fun consumePendingOcrResult(): OcrScanResult? {
        val current = _pendingOcrResult.value
        _pendingOcrResult.value = null
        return current
    }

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
        onComplete: (Long?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val savedId = runCatching {
                val persistedUris = withContext(Dispatchers.IO) {
                    receiptUris
                        .filter { it.isNotBlank() }
                        .distinct()
                        .mapNotNull { raw ->
                            ReceiptImageStorage.saveReceiptImageLocally(context, raw.toUri())
                        }
                }
                val isFlagged = amount > 150.0 && persistedUris.isEmpty()
                val flagReason = if (isFlagged) "Receipt required for expenses over \$150.00" else ""

                val expense = Expense(
                    id = id,
                    merchant = merchant.trim(),
                    amount = amount,
                    currency = currency.trim().uppercase(),
                    category = category,
                    date = date,
                    notes = notes.trim(),
                    reportId = reportId,
                    tripId = tripId,
                    isReimbursable = isReimbursable,
                    isBusiness = isBusiness,
                    paymentMethod = paymentMethod,
                    receiptUris = persistedUris,
                    receiptOcrConfidence = ocrConfidence,
                    isFlagged = isFlagged,
                    flagReason = flagReason
                )

                if (id == 0L) {
                    expenseRepository.insertExpense(expense)
                } else {
                    expenseRepository.updateExpense(expense)
                    id
                }
            }.getOrNull()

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
