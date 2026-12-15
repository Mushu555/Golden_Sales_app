package com.goldensales.app.ui.products

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.PageDto
import com.goldensales.app.data.ProductApi
import com.goldensales.app.data.ProductDto
import com.goldensales.app.data.ProductRequest
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.UiState
import com.goldensales.app.ui.components.toUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

const val LIST_PAGE_SIZE = 100

@HiltViewModel
class ProductsViewModel @Inject constructor(private val api: ProductApi) : ViewModel() {

    var state by mutableStateOf<UiState<PageDto<ProductDto>>>(UiState.Loading)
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

    /** [onDone] receives null on success or an error message. */
    fun save(id: Long?, request: ProductRequest, onDone: (String?) -> Unit) {
        saving = true
        viewModelScope.launch {
            val result = apiCall { if (id == null) api.create(request) else api.update(id, request) }
            saving = false
            result.onSuccess { load() }
            onDone(result.exceptionOrNull()?.message)
        }
    }

    fun deactivate(id: Long, onDone: (String?) -> Unit) {
        saving = true
        viewModelScope.launch {
            val result = apiCall { api.deactivate(id) }
            saving = false
            result.onSuccess { load() }
            onDone(result.exceptionOrNull()?.message)
        }
    }
}
