package com.spentflow.tracker.ui.screens.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.model.TripStatus
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.ExchangeRateApi
import com.spentflow.tracker.utils.runSuspendCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Immutable UI state snapshot for the business trips list and detail screens.
 *
 * @property trips Unfiltered list of all persisted business trips.
 * @property filteredTrips Trips filtered by [selectedStatusFilter] for display.
 * @property selectedStatusFilter Active [TripStatus] filter, or `null` when showing all trips.
 * @property homeCurrency User's ISO 4217 home currency code used for converted trip totals.
 * @property rateSyncTimestamp Latest exchange rate sync epoch timestamp for reactive recomputation.
 * @property isLoading `true` while initial trip data is being loaded from the repository.
 */
data class TripListUiState(
    val trips: List<Trip> = emptyList(),
    val filteredTrips: List<Trip> = emptyList(),
    val selectedStatusFilter: TripStatus? = null,
    val homeCurrency: String = "USD",
    val rateSyncTimestamp: Long = 0L,
    val isLoading: Boolean = false
)

/**
 * ViewModel managing business trip listing, status filtering, creation, deletion, custom exchange
 * rate overrides, and generating expense reports from trip receipts.
 *
 * @param tripRepository Repository providing reactive trip streams and trip persistence operations.
 * @param expenseRepository Repository supplying the current home currency preference.
 * @param reportRepository Repository used when generating an expense report from a trip.
 */
class TripViewModel(
    private val tripRepository: TripRepository,
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository
) : ViewModel() {

    private val statusFilterState = MutableStateFlow<TripStatus?>(null)

    /**
     * Reactive UI state combining persisted trips, active [TripStatus] filter, home currency, and
     * exchange rate sync updates so converted trip totals recalculate automatically.
     */
    val uiState: StateFlow<TripListUiState> = combine(
        tripRepository.allTrips,
        statusFilterState,
        expenseRepository.homeCurrencyFlow,
        ExchangeRateApi.rateSyncSignal
    ) { trips, statusFilter, homeCurr, rateSyncTimestamp ->
        val filtered = if (statusFilter == null) {
            trips
        } else {
            trips.filter { it.status == statusFilter }
        }

        TripListUiState(
            trips = trips,
            filteredTrips = filtered,
            selectedStatusFilter = statusFilter,
            homeCurrency = homeCurr,
            rateSyncTimestamp = rateSyncTimestamp,
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TripListUiState(isLoading = true)
        )

    /**
     * Updates the active [TripStatus] filter applied to [TripListUiState.filteredTrips].
     *
     * @param status Status to filter by, or `null` to display all trips.
     */
    fun onStatusFilterChanged(status: TripStatus?) {
        statusFilterState.value = status
    }

    /**
     * Creates and persists a new business trip.
     *
     * When [customExchangeRate] is provided, snapshots the current home currency alongside the rate
     * so conversions remain anchored to that target currency.
     *
     * @param destination City or country name for the trip.
     * @param purpose Optional business purpose or description for the trip.
     * @param startDate Trip start timestamp in epoch milliseconds.
     * @param endDate Trip end timestamp in epoch milliseconds.
     * @param currency ISO 4217 currency code for the trip's local expenses.
     * @param status Initial [TripStatus] of the trip.
     * @param customExchangeRate Optional fixed conversion rate to the user's home currency.
     * @param onCreated Callback invoked with the newly created trip ID, or `null` if creation failed.
     */
    fun createTrip(
        destination: String,
        purpose: String,
        startDate: Long,
        endDate: Long,
        currency: String = "USD",
        status: TripStatus = TripStatus.ACTIVE,
        customExchangeRate: Double? = null,
        onCreated: (Long?) -> Unit = {}
    ) {
        viewModelScope.launch {
            val tripId = runSuspendCatching {
                tripRepository.createTrip(
                    destination = destination,
                    purpose = purpose,
                    startDate = startDate,
                    endDate = endDate,
                    currency = currency,
                    status = status,
                    customExchangeRate = customExchangeRate,
                    customExchangeRateHomeCurrency = if (customExchangeRate != null) expenseRepository.homeCurrency else null
                )
            }.getOrNull()
            onCreated(tripId)
        }
    }

    /**
     * Deletes the business trip identified by [tripId].
     *
     * @param tripId Identifier of the trip to remove.
     */
    fun deleteTrip(tripId: Long) {
        viewModelScope.launch {
            tripRepository.deleteTrip(tripId)
        }
    }

    /**
     * Updates or clears the custom exchange rate for [trip].
     *
     * Non-positive or non-finite values are sanitized to `null`, resetting the trip to live market
     * exchange rates and clearing the stored anchor home currency.
     *
     * @param trip Existing trip to update.
     * @param customRate New positive conversion rate to the current home currency, or `null` to reset.
     */
    fun updateTripExchangeRate(trip: Trip, customRate: Double?) {
        viewModelScope.launch {
            val validRate = customRate?.takeIf { it.isFinite() && it > 0.0 }
            val result = runSuspendCatching {
                tripRepository.updateTrip(
                    trip.copy(
                        customExchangeRate = validRate,
                        customExchangeRateHomeCurrency = if (validRate != null) expenseRepository.homeCurrency else null
                    )
                )
            }
            if (result.isFailure) {
                // Validation/persistence failure is safely ignored while CancellationException still propagates
            }
        }
    }

    /**
     * Creates a new expense report linked to [trip] and pre-populated with all of its attached expenses.
     *
     * @param trip Source business trip providing title metadata, currency, and expense IDs.
     * @param onReportCreated Callback invoked with the created report ID, or `null` if creation failed.
     */
    fun createReportFromTrip(trip: Trip, onReportCreated: (Long?) -> Unit) {
        viewModelScope.launch {
            val reportId = runSuspendCatching {
                val expenseIds = trip.expenses.map { it.id }
                val reportTitle = "${trip.destination} Trip Expense Report"
                val reportDesc = if (trip.purpose.isNotBlank()) {
                    "Expenses incurred during trip for ${trip.purpose}"
                } else {
                    "Expenses incurred during trip to ${trip.destination}"
                }
                reportRepository.createReport(
                    title = reportTitle,
                    description = reportDesc,
                    currency = trip.currency,
                    initialExpenseIds = expenseIds,
                    tripId = trip.id
                )
            }.getOrNull()
            onReportCreated(reportId)
        }
    }
}
