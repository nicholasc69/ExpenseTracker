package com.spentflow.tracker.ui.screens.trips

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.model.TripStatus
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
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
        expenseRepository.homeCurrencyFlow
    ) { trips, statusFilter, homeCurr ->
        val filtered = if (statusFilter == null) {
            trips
        } else {
            trips.filter { it.status == statusFilter }
        }

        TripListUiState(
            trips = trips,
            filteredTrips = filtered,
            selectedStatusFilter = statusFilter,
            homeCurrency = homeCurr
        )
    }.stateIn(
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
        onCreated: (Long) -> Unit = {}
    ) {
        viewModelScope.launch {
            val tripId = tripRepository.createTrip(destination, purpose, startDate, endDate, currency, status, customExchangeRate)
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
            tripRepository.updateTrip(trip.copy(customExchangeRate = customRate))
        }
    }

    fun createReportFromTrip(trip: Trip, onReportCreated: (Long) -> Unit) {
        viewModelScope.launch {
            val expenseIds = trip.expenses.map { it.id }
            val reportTitle = "${trip.destination} Trip Expense Report"
            val reportDesc = "Expenses incurred during trip for ${trip.purpose}"
            val reportId = reportRepository.createReport(
                title = reportTitle,
                description = reportDesc,
                currency = trip.currency,
                initialExpenseIds = expenseIds
            )
            onReportCreated(reportId)
        }
    }
}
