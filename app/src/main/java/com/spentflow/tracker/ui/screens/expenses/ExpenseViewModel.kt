package com.spentflow.tracker.ui.screens.expenses

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Expense
import com.spentflow.tracker.data.model.ExpenseCategory
import com.spentflow.tracker.data.model.PaymentMethod
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.utils.CurrencyUtils
import com.spentflow.tracker.utils.OcrScanResult
import com.spentflow.tracker.utils.ReceiptImageStorage
import com.spentflow.tracker.utils.runSuspendCatching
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

/**
 * Immutable UI state for [ExpenseListScreen], holding all recorded expenses, the currently
 * filtered subset, active filter criteria, and display metadata.
 *
 * @property expenses Complete unfiltered list of recorded expenses.
 * @property filteredExpenses Subset of [expenses] matching [searchQuery], [selectedCategory], and
 * [onlyReimbursable].
 * @property searchQuery Debounced search query currently applied to [filteredExpenses].
 * @property selectedCategory Active category filter, or `null` when showing all categories.
 * @property onlyReimbursable `true` when filtered to reimbursable expenses only.
 * @property homeCurrency User's active home ISO currency code.
 * @property isLoading `true` while the initial expense snapshot has not yet been emitted.
 */
data class ExpenseListUiState(
    val expenses: List<Expense> = emptyList(),
    val filteredExpenses: List<Expense> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val onlyReimbursable: Boolean = false,
    val homeCurrency: String = "USD",
    val isLoading: Boolean = false
)

/**
 * ViewModel managing the expense list, debounced search and category/reimbursable filtering,
 * transient OCR scan result hand-off, and expense CRUD persistence (including local receipt image
 * storage and missing-receipt policy flagging).
 *
 * @param appContext Context from which the application context is retained for saving receipt
 * images locally.
 * @param expenseRepository Repository backing expense queries, mutations, and home currency
 * preferences.
 */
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

    /**
     * Transient [StateFlow] holding an unconsumed [OcrScanResult] staged for prefilling a new
     * expense form across navigation or configuration changes.
     */
    val pendingOcrResult: StateFlow<OcrScanResult?> = _pendingOcrResult.asStateFlow()

    /**
     * Immediate, non-debounced search query [StateFlow] used for responsive text-field updates in
     * the UI while list filtering runs on a 150ms-debounced stream.
     */
    val searchQuery: StateFlow<String> = searchQueryState.asStateFlow()

    /**
     * Reactive [StateFlow] of [ExpenseListUiState] combining all expenses, the debounced search
     * query, category and reimbursable filters, and the home currency on [Dispatchers.Default].
     *
     * Starts in a loading state (`isLoading = true`) and remains active while subscribed with a
     * 5-second stop timeout.
     */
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

    /**
     * Stages an [OcrScanResult] to prefill the next new-expense form, or clears it when `null`.
     *
     * @param result The OCR scan result to store, or `null` to clear any pending result.
     */
    fun setPendingOcrResult(result: OcrScanResult?) {
        _pendingOcrResult.value = result
    }

    /**
     * Returns the currently staged [OcrScanResult] and clears it so it is only applied once.
     *
     * @return The previously staged [OcrScanResult], or `null` if none was pending.
     */
    fun consumePendingOcrResult(): OcrScanResult? {
        val current = _pendingOcrResult.value
        _pendingOcrResult.value = null
        return current
    }

    /**
     * Updates the search query used to match expense merchant names and notes (case-insensitively).
     *
     * @param query New search text entered by the user.
     */
    fun onSearchQueryChanged(query: String) {
        searchQueryState.value = query
    }

    /**
     * Updates the active category filter applied to [uiState].
     *
     * @param category Category to filter by, or `null` to include all categories.
     */
    fun onCategoryFilterChanged(category: ExpenseCategory?) {
        categoryFilterState.value = category
    }

    /**
     * Enables or disables filtering [uiState] to reimbursable expenses only.
     *
     * @param enabled `true` to display only reimbursable expenses; `false` to include all expenses.
     */
    fun onReimbursableFilterToggled(enabled: Boolean) {
        reimbursableFilterState.value = enabled
    }

    /**
     * Fetches a single [Expense] by its unique identifier.
     *
     * @param id Primary key of the expense to look up.
     * @return The matching [Expense], or `null` if no matching record exists.
     */
    suspend fun getExpenseById(id: Long): Expense? {
        return expenseRepository.getExpenseById(id)
    }

    /**
     * Persists a new expense (when [id] is `0`) or updates an existing expense asynchronously.
     *
     * Copies any attached receipt URIs into local app storage on [Dispatchers.IO], trims and
     * normalizes text/currency fields, and flags expenses over `$150.00` without persisted receipt
     * photos as a policy violation.
     *
     * @param id Existing expense ID to update, or `0` to insert a new expense.
     * @param merchant Merchant or vendor name (trimmed before saving).
     * @param amount Expense amount in [currency].
     * @param currency ISO currency code (trimmed and uppercased before saving).
     * @param category Selected [ExpenseCategory].
     * @param date Expense date in epoch milliseconds.
     * @param notes Optional memo or purpose (trimmed before saving).
     * @param reportId Optional ID of the expense report to associate with this expense.
     * @param tripId Optional ID of the business trip to associate with this expense.
     * @param isReimbursable Whether this expense is eligible for reimbursement.
     * @param isBusiness Whether this expense is categorized as corporate business spending.
     * @param paymentMethod Selected [PaymentMethod].
     * @param receiptUris Receipt image URI strings to persist locally (blank/duplicate entries are
     * ignored).
     * @param ocrConfidence Optional OCR confidence score when populated from SmartScan.
     * @param onComplete Callback invoked with the saved expense ID on success, or `null` if saving
     * failed.
     */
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
            val savedId = runSuspendCatching {
                val persistedUris = withContext(Dispatchers.IO) {
                    receiptUris
                        .filter { it.isNotBlank() }
                        .distinct()
                        .mapNotNull { raw ->
                            ReceiptImageStorage.saveReceiptImageLocally(context, raw.toUri())
                        }
                }
                val normalizedCurrency = currency.trim().uppercase()
                val isFlagged = CurrencyUtils.exceedsReceiptPolicyThreshold(amount, normalizedCurrency, context) &&
                    persistedUris.isEmpty()
                val flagReason = if (isFlagged) "Receipt required for expenses over \$150.00 USD" else ""

                val expense = Expense(
                    id = id,
                    merchant = merchant.trim(),
                    amount = amount,
                    currency = normalizedCurrency,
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

    /**
     * Asynchronously deletes the expense with the given [id].
     *
     * @param id Primary key of the expense to remove.
     */
    fun deleteExpenseById(id: Long) {
        viewModelScope.launch {
            expenseRepository.deleteExpenseById(id)
        }
    }

    /**
     * Asynchronously deletes the specified [expense] record.
     *
     * @param expense The [Expense] instance to remove.
     */
    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            expenseRepository.deleteExpense(expense)
        }
    }
}
