package com.goldensales.app.ui.sales

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.PaymentDto
import com.goldensales.app.data.RecordPaymentRequest
import com.goldensales.app.data.RecordRefundRequest
import com.goldensales.app.data.RefundDto
import com.goldensales.app.data.SaleDto
import com.goldensales.app.data.apiCall
import com.goldensales.app.ui.components.UiState
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class PaymentWithRefunds(val payment: PaymentDto, val refunds: List<RefundDto>) {
    val refunded: BigDecimal get() = refunds.fold(BigDecimal.ZERO) { acc, r -> acc + r.amount }
    val refundable: BigDecimal get() = payment.amount - refunded
}

data class SaleDetail(
    val sale: SaleDto,
    val customerName: String?,
    /** Null if the payments could not be loaded. Refund details are only loaded for owners. */
    val payments: List<PaymentWithRefunds>?,
) {
    /** Payments minus refunds, as calculated by the server. */
    val netPaid: BigDecimal get() = sale.paidAmount
    val outstanding: BigDecimal get() = sale.outstandingAmount
}

@HiltViewModel
class SaleDetailViewModel @Inject constructor(
    private val container: AppContainer,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    private val saleId: Long = checkNotNull(savedStateHandle.get<Long>("id"))
    private val isAdmin: Boolean = container.isAdmin

    var state by mutableStateOf<UiState<SaleDetail>>(UiState.Loading)
        private set
    var working by mutableStateOf(false)
        private set

    init {
        load()
    }

    fun load() {
        if (state !is UiState.Data) state = UiState.Loading
        viewModelScope.launch {
            val saleResult = apiCall { container.salesApi.sale(saleId) }
            val sale = saleResult.getOrElse {
                state = UiState.Error(it.message ?: "Could not load the sale")
                return@launch
            }

            val customerName = async { apiCall { container.customerApi.get(sale.customerId) }.getOrNull()?.name }
            val payments = loadPayments()

            state = UiState.Data(SaleDetail(sale, customerName.await(), payments))
        }
    }

    private suspend fun loadPayments(): List<PaymentWithRefunds>? {
        val payments = apiCall { container.salesApi.salePayments(saleId) }.getOrNull() ?: return null
        return kotlinx.coroutines.coroutineScope {
            payments.map { payment ->
                async {
                    // Refund history is owner-only on the server.
                    val refunds = if (isAdmin) {
                        apiCall { container.salesApi.paymentRefunds(payment.id) }.getOrNull() ?: emptyList()
                    } else {
                        emptyList()
                    }
                    PaymentWithRefunds(payment, refunds)
                }
            }.awaitAll()
        }
    }

    fun recordPayment(amount: BigDecimal, method: String, reference: String?, onDone: (String?) -> Unit) =
        perform(onDone) { container.salesApi.recordPayment(saleId, RecordPaymentRequest(amount, method, reference)) }

    fun refund(paymentId: Long, amount: BigDecimal, reference: String?, onDone: (String?) -> Unit) =
        perform(onDone) { container.salesApi.recordRefund(paymentId, RecordRefundRequest(amount, reference)) }

    fun cancel(onDone: (String?) -> Unit) = perform(onDone) { container.salesApi.cancel(saleId) }

    private fun perform(onDone: (String?) -> Unit, call: suspend () -> Any) {
        if (working) return
        working = true
        viewModelScope.launch {
            val result = apiCall { call() }
            working = false
            result.onSuccess { load() }
            onDone(result.exceptionOrNull()?.message)
        }
    }
}
