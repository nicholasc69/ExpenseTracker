package com.spentflow.tracker.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spentflow.tracker.data.repository.ExpenseRepository
import com.spentflow.tracker.data.repository.ReportRepository
import com.spentflow.tracker.ui.screens.dashboard.DashboardViewModel
import kotlinx.coroutines.launch

import android.content.Context
import com.spentflow.tracker.utils.ExchangeRateApi

class SettingsViewModel(
    private val expenseRepository: ExpenseRepository,
    private val reportRepository: ReportRepository,
    private val dashboardViewModel: DashboardViewModel
) : ViewModel() {

    val homeCurrency = expenseRepository.homeCurrencyFlow

    fun setHomeCurrency(currencyCode: String) {
        expenseRepository.homeCurrency = currencyCode
    }

    fun refreshExchangeRates(context: Context, onComplete: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val success = ExchangeRateApi.fetchAndCacheLatestRates(context)
            onComplete(success)
        }
    }

    fun resetAndSeedData() {
        dashboardViewModel.seedSampleDataIfEmpty(force = true)
    }

    fun clearAllData() {
        viewModelScope.launch {
            expenseRepository.clearAllData()
            reportRepository.clearAllData()
        }
    }
}
