package com.goldensales.app.ui.sales

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.SaleDto
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.UiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class SalesList(val sales: List<SaleDto>, val customerNames: Map<Long, String>, val hasMore: Boolean)

@HiltViewModel
class SalesViewModel @Inject constructor(private val container: AppContainer) : ViewModel() {

    var state by mutableStateOf<UiState<SalesList>>(UiState.Loading)
        private set
    /** null = all, otherwise COMPLETED or CANCELLED. */
    var statusFilter by mutableStateOf<String?>(null)
        private set

    private var loadJob: Job? = null

    init {
        load()
    }

    fun setFilter(status: String?) {
        if (status == statusFilter) return
        statusFilter = status
        state = UiState.Loading
        load()
    }

    fun load() {
        loadJob?.cancel()
        if (state !is UiState.Data) state = UiState.Loading
        loadJob = viewModelScope.launch {
            val salesCall = async { apiCall { container.salesApi.sales(status = statusFilter, size = 50) } }
            // Sales only store customer ids; fetch names to show in the list.
            val namesCall = async { apiCall { container.customerApi.search(size = 500) } }

            val salesResult = salesCall.await()
            val names = namesCall.await().getOrNull()?.content?.associate { it.id to it.name } ?: emptyMap()

            state = salesResult.fold(
                onSuccess = { page -> UiState.Data(SalesList(page.content, names, !page.isLast)) },
                onFailure = { UiState.Error(it.message ?: "Could not load sales") },
            )
        }
    }
}
