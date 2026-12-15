package com.goldensales.app.ui.customers

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.CustomerApi
import com.goldensales.app.data.CustomerDto
import com.goldensales.app.data.CustomerRequest
import com.goldensales.app.data.PageDto
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.toUiState
import com.goldensales.app.ui.products.LIST_PAGE_SIZE
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@HiltViewModel
class CustomersViewModel @Inject constructor(private val api: CustomerApi) : ViewModel() {

    var state by mutableStateOf<UiState<PageDto<CustomerDto>>>(UiState.Loading)
        private set
    var saving by mutableStateOf(false)
        private set

    private var query = ""
    private var loadJob: Job? = null

    init {
        load()
    }

    fun search(newQuery: String) {
        if (newQuery == query && state !is UiState.Error) return
        query = newQuery
        load()
    }

    fun load() {
        loadJob?.cancel()
        if (state !is UiState.Data) state = UiState.Loading
        loadJob = viewModelScope.launch {
            state = apiCall { api.search(query.trim().ifBlank { null }, size = LIST_PAGE_SIZE) }.toUiState()
        }
    }

    fun create(request: CustomerRequest, onDone: (CustomerDto?, String?) -> Unit) {
        saving = true
        viewModelScope.launch {
            val result = apiCall { api.create(request) }
            saving = false
            result.onSuccess { load() }
            onDone(result.getOrNull(), result.exceptionOrNull()?.message)
        }
    }
}
