package com.spentflow.tracker.ui.screens.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.model.TripStatus
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.ExchangeRateApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TripListUiState(
    val trips: List<Trip> = emptyList(),
    val filteredTrips: List<Trip> = emptyList(),
    val selectedStatusFilter: TripStatus? = null,
    val homeCurrency: String = "USD",
    val isLoading: Boolean = false
)

class TripViewModel(
    private val tripRepository: TripRepository,
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository
) : ViewModel() {

    private val statusFilterState = MutableStateFlow<TripStatus?>(null)

    val uiState: StateFlow<TripListUiState> = combine(
        tripRepository.allTrips,
        statusFilterState,
        expenseRepository.homeCurrencyFlow,
        ExchangeRateApi.rateSyncSignal
    ) { trips, statusFilter, homeCurr, _ ->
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
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TripListUiState(isLoading = true)
        )

    fun onStatusFilterChanged(status: TripStatus?) {
        statusFilterState.value = status
    }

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
            val tripId = runCatching {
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

    fun deleteTrip(tripId: Long) {
        viewModelScope.launch {
            tripRepository.deleteTrip(tripId)
        }
    }

    fun updateTripExchangeRate(trip: Trip, customRate: Double?) {
        viewModelScope.launch {
            val validRate = customRate?.takeIf { it.isFinite() && it > 0.0 }
            runCatching {
                tripRepository.updateTrip(
                    trip.copy(
                        customExchangeRate = validRate,
                        customExchangeRateHomeCurrency = if (validRate != null) expenseRepository.homeCurrency else null
                    )
                )
            }
        }
    }

    fun createReportFromTrip(trip: Trip, onReportCreated: (Long?) -> Unit) {
        viewModelScope.launch {
            val reportId = runCatching {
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
