package com.goldensales.app.ui.dashboard

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.DailySalesDto
import com.goldensales.app.data.SalesSummaryDto
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.math.BigDecimal
import java.time.LocalDate

data class Dashboard(
    val today: SalesSummaryDto,
    val thisMonth: SalesSummaryDto,
    val lastSevenDays: List<DailySalesDto>,
    /** Admin only. */
    val totalOutstanding: BigDecimal?,
    val customersOwing: Int?,
)

@HiltViewModel
class DashboardViewModel @Inject constructor(private val container: AppContainer) : ViewModel() {

    private val isAdmin: Boolean get() = container.isAdmin

    var state by mutableStateOf<UiState<Dashboard>>(UiState.Loading)
        private set

    init {
        load()
    }

    fun load() {
        if (state !is UiState.Data) state = UiState.Loading
        viewModelScope.launch {
            // Dates use the phone's calendar; the server applies REPORT_TIME_ZONE.
            val today = LocalDate.now()
            val todayCall = async { apiCall { container.salesApi.summary(today.toString(), today.toString()) } }
            val monthCall = async {
                apiCall { container.salesApi.summary(today.withDayOfMonth(1).toString(), today.toString()) }
            }
            val dailyCall = async {
                apiCall { container.salesApi.daily(today.minusDays(6).toString(), today.toString()) }
            }
            val debtsCall = if (isAdmin) async { apiCall { container.salesApi.debts() } } else null

            val todayResult = todayCall.await()
            val monthResult = monthCall.await()
            val debts = debtsCall?.await()?.getOrNull()

            state = if (todayResult.isSuccess && monthResult.isSuccess) {
                UiState.Data(
                    Dashboard(
                        today = todayResult.getOrThrow(),
                        thisMonth = monthResult.getOrThrow(),
                        lastSevenDays = dailyCall.await().getOrNull() ?: emptyList(),
                        totalOutstanding = debts?.fold(BigDecimal.ZERO) { acc, d -> acc + d.outstandingDebt },
                        customersOwing = debts?.size,
                    ),
                )
            } else {
                UiState.Error(
                    (todayResult.exceptionOrNull() ?: monthResult.exceptionOrNull())?.message
                        ?: "Could not load the dashboard",
                )
            }
        }
    }
}
