package com.goldensales.app.ui.customers

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.CustomerDebtDto
import com.goldensales.app.data.CustomerDto
import com.goldensales.app.data.CustomerRequest
import com.goldensales.app.data.SaleDto
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

data class CustomerDetail(
    val customer: CustomerDto,
    val sales: List<SaleDto>,
    /** Only loaded for admins. */
    val debt: CustomerDebtDto?,
)

@HiltViewModel
class CustomerDetailViewModel @Inject constructor(
    private val container: AppContainer,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val customerId: Long = checkNotNull(savedStateHandle.get<Long>("id"))
    private val isAdmin: Boolean = container.isAdmin

    var state by mutableStateOf<UiState<CustomerDetail>>(UiState.Loading)
        private set
    var saving by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun load() {
        if (state !is UiState.Data) state = UiState.Loading
        viewModelScope.launch {
            val customer = async { apiCall { container.customerApi.get(customerId) } }
            val sales = async { apiCall { container.salesApi.sales(customerId = customerId, size = 50) } }
            val debt = if (isAdmin) async { apiCall { container.salesApi.customerDebt(customerId) } } else null

            val customerResult = customer.await()
            state = customerResult.fold(
                onSuccess = { found ->
                    UiState.Data(
                        CustomerDetail(
                            customer = found,
                            sales = sales.await().getOrNull()?.content ?: emptyList(),
                            debt = debt?.await()?.getOrNull(),
                        ),
                    )
                },
                onFailure = { UiState.Error(it.message ?: "Could not load the customer") },
            )
        }
    }

    fun update(request: CustomerRequest, onDone: (String?) -> Unit) {
        saving = true
        viewModelScope.launch {
            val result = apiCall { container.customerApi.update(customerId, request) }
            saving = false
            result.onSuccess { load() }
            onDone(result.exceptionOrNull()?.message)
        }
    }

    fun deactivate(onDone: (String?) -> Unit) {
        saving = true
        viewModelScope.launch {
            val result = apiCall { container.customerApi.deactivate(customerId) }
            saving = false
            onDone(result.exceptionOrNull()?.message)
        }
    }
}
