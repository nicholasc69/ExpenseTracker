package com.spentflow.tracker.ui.screens.reports

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.model.Report
import com.spentflow.tracker.data.model.ReportLayoutSettings
import com.spentflow.tracker.data.model.ReportSettingsStore
import com.spentflow.tracker.data.model.Trip
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.data.repository.TripRepository
import com.spentflow.tracker.utils.CsvExporter
import com.spentflow.tracker.utils.ExchangeRateApi
import com.spentflow.tracker.utils.PdfExporter
import com.spentflow.tracker.utils.runSuspendCatching
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

/**
 * Available sort orders for displaying expense reports in [ReportListScreen].
 *
 * @property label Human-readable text shown on the sort filter chip.
 */
enum class ReportSortMode(val label: String) {
    /** Sorts reports by creation timestamp from newest to oldest. */
    NEWEST("Newest First"),
    /** Sorts reports by total converted amount from highest to lowest. */
    HIGHEST_AMOUNT("Highest Total"),
    /** Sorts reports by number of attached expenses from most to fewest. */
    MOST_EXPENSES("Most Expenses")
}

/**
 * Immutable UI state snapshot for the expense report list and detail screens.
 *
 * @property reports Unfiltered list of all persisted expense reports.
 * @property filteredReports Reports sorted according to [sortMode] for display.
 * @property sortMode Currently active sort order applied to [filteredReports].
 * @property isCompactLayout Whether report cards are rendered in compact mode instead of detailed mode.
 * @property reportLayoutSettings Persisted PDF and report export layout configuration.
 * @property tripsById Map of trip IDs to [Trip] instances used to honor custom trip exchange rates.
 * @property rateSyncTimestamp Latest exchange rate sync epoch timestamp for reactive recomputation.
 * @property isLoading `true` while initial report data is being loaded from the repository.
 */
data class ReportListUiState(
    val reports: List<Report> = emptyList(),
    val filteredReports: List<Report> = emptyList(),
    val sortMode: ReportSortMode = ReportSortMode.NEWEST,
    val isCompactLayout: Boolean = false,
    val reportLayoutSettings: ReportLayoutSettings = ReportLayoutSettings(),
    val tripsById: Map<Long, Trip> = emptyMap(),
    val rateSyncTimestamp: Long = 0L,
    val isLoading: Boolean = false
)

/**
 * ViewModel managing expense report listing, sorting, layout settings, CRUD operations, and
 * PDF/CSV export workflows.
 *
 * @param appContext Context from which the application context is retained for settings storage and file exports.
 * @param reportRepository Repository providing reactive report streams and persistence operations.
 * @param tripRepository Repository providing trips used for custom trip exchange-rate conversions.
 */
class ReportViewModel(
    appContext: Context,
    private val reportRepository: ReportRepository,
    tripRepository: TripRepository
) : ViewModel() {

    private val context = appContext.applicationContext
    private val sortModeState = MutableStateFlow(ReportSortMode.NEWEST)
    private val isCompactLayoutState = MutableStateFlow(false)

    private val _isExporting = MutableStateFlow(false)

    /** Emits `true` while a CSV or PDF export operation is currently running. */
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    /**
     * Reactive UI state combining persisted reports, trips, active [ReportSortMode], card density toggle,
     * [ReportLayoutSettings], and exchange rate sync updates so converted totals refresh automatically.
     */
    val uiState: StateFlow<ReportListUiState> = combine(
        combine(
            reportRepository.allReports,
            tripRepository.allTrips
        ) { reports, trips -> reports to trips.associateBy { it.id } },
        sortModeState,
        isCompactLayoutState,
        ReportSettingsStore.settingsFlow,
        ExchangeRateApi.rateSyncSignal
    ) { (reports, tripsById), sortMode, isCompact, layoutSettings, rateSyncTimestamp ->
        val sorted = when (sortMode) {
            ReportSortMode.NEWEST -> reports.sortedByDescending { it.createdAt }
            ReportSortMode.HIGHEST_AMOUNT -> reports
                .map { it to it.totalAmount(tripsById) }
                .sortedByDescending { it.second }
                .map { it.first }
            ReportSortMode.MOST_EXPENSES -> reports.sortedByDescending { it.expenseCount }
        }
        ReportListUiState(
            reports = reports,
            filteredReports = sorted,
            sortMode = sortMode,
            isCompactLayout = isCompact,
            reportLayoutSettings = layoutSettings,
            tripsById = tripsById,
            rateSyncTimestamp = rateSyncTimestamp,
            isLoading = false
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = ReportListUiState(isLoading = true)
        )

    /**
     * Updates the sort order applied to the reports list.
     *
     * @param sortMode Desired [ReportSortMode] to apply.
     */
    fun setSortMode(sortMode: ReportSortMode) {
        sortModeState.value = sortMode
    }

    /** Toggles between compact and detailed report card presentation in the report list. */
    fun toggleCompactLayout() {
        isCompactLayoutState.value = !isCompactLayoutState.value
    }

    /**
     * Persists updated PDF and report layout preferences asynchronously on [Dispatchers.IO].
     *
     * @param updated New [ReportLayoutSettings] configuration to save.
     */
    fun updateReportLayoutSettings(updated: ReportLayoutSettings) {
        viewModelScope.launch(Dispatchers.IO) {
            ReportSettingsStore.save(context, updated)
        }
    }

    /**
     * Creates a new expense report and attaches any specified initial expenses.
     *
     * @param title Display title for the report.
     * @param description Optional summary or purpose notes for the report.
     * @param currency ISO 4217 currency code used to summarize report totals.
     * @param initialExpenseIds IDs of existing expenses to associate with the new report.
     * @param tripId Optional business trip ID linking this report to a trip.
     * @param onCreated Callback invoked with the new report's ID, or `null` if creation failed.
     */
    fun createReport(
        title: String,
        description: String,
        currency: String,
        initialExpenseIds: List<Long>,
        tripId: Long? = null,
        onCreated: (Long?) -> Unit
    ) {
        viewModelScope.launch {
            val id = runSuspendCatching {
                reportRepository.createReport(
                    title = title,
                    description = description,
                    currency = currency,
                    initialExpenseIds = initialExpenseIds,
                    tripId = tripId
                )
            }.getOrNull()
            onCreated(id)
        }
    }

    /**
     * Deletes the report identified by [reportId].
     *
     * @param reportId Identifier of the report to delete.
     */
    fun deleteReport(reportId: Long) {
        viewModelScope.launch {
            reportRepository.deleteReport(reportId)
        }
    }

    /**
     * Exports [report] and its attached expenses to a CSV file.
     *
     * Ignores the request if another export is already in progress ([isExporting] is `true`).
     *
     * @param report Report to export.
     * @param onResult Callback invoked with the generated CSV [File], or `null` if export failed.
     */
    fun exportReportToCsv(report: Report, onResult: (File?) -> Unit) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = CsvExporter.exportReportCsv(
                    context = context,
                    report = report,
                    expenses = report.expenses,
                    tripsById = uiState.value.tripsById
                )
                onResult(file)
            } finally {
                _isExporting.value = false
            }
        }
    }

    /**
     * Generates a formatted PDF document for [report] and its attached expenses.
     *
     * Ignores the request if another export is already in progress ([isExporting] is `true`).
     *
     * @param report Report to render into PDF.
     * @param layoutOverride Optional layout settings overriding the persisted defaults for this export.
     * @param onResult Callback invoked with the generated PDF [File], or `null` if generation failed.
     */
    fun exportReportToPdf(
        report: Report,
        layoutOverride: ReportLayoutSettings? = null,
        onResult: (File?) -> Unit
    ) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val file = PdfExporter.generatePdfReport(
                    context = context,
                    report = report,
                    expenses = report.expenses,
                    layoutOverride = layoutOverride,
                    tripsById = uiState.value.tripsById
                )
                onResult(file)
            } finally {
                _isExporting.value = false
            }
        }
    }
}
