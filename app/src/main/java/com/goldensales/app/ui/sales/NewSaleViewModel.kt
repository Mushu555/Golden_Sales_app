package com.goldensales.app.ui.sales

import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import androidx.lifecycle.SavedStateHandle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.goldensales.app.data.AppContainer
import com.goldensales.app.data.CreateSaleRequest
import com.goldensales.app.data.CustomerDto
import com.goldensales.app.data.InitialPayment
import com.goldensales.app.data.PAYMENT_METHODS
import com.goldensales.app.data.ProductDto
import com.goldensales.app.data.SaleLine
import com.goldensales.app.data.apiCall
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.math.BigDecimal

data class CartLine(val product: ProductDto, val quantity: Int) {
    val lineTotal: BigDecimal get() = product.price * BigDecimal(quantity)
}

@HiltViewModel
class NewSaleViewModel @Inject constructor(
    private val container: AppContainer,
    savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** Set when the sale is started from a customer's page (route argument, -1 if absent). */
    private val preselectedCustomerId: Long? = savedStateHandle.get<Long>("customerId")?.takeIf { it > 0 }

    var customer by mutableStateOf<CustomerDto?>(null)
        private set
    var customerResults by mutableStateOf<List<CustomerDto>>(emptyList())
        private set
    var productResults by mutableStateOf<List<ProductDto>>(emptyList())
        private set
    val cart = mutableStateListOf<CartLine>()

    var submitting by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    /** Discount and amount paid now, as typed. Blank means zero. */
    var discountText by mutableStateOf("")
    var paidText by mutableStateOf("")
    var paymentMethod by mutableStateOf(PAYMENT_METHODS.first())

    val subtotal: BigDecimal get() = cart.fold(BigDecimal.ZERO) { acc, line -> acc + line.lineTotal }

    /** Null when the text is not a valid amount for this sale. */
    val discount: BigDecimal? get() = parseMoney(discountText)?.takeIf { it <= subtotal }
    val total: BigDecimal get() = subtotal - (discount ?: BigDecimal.ZERO)
    val paid: BigDecimal? get() = parseMoney(paidText)?.takeIf { it <= total }
    val outstanding: BigDecimal get() = total - (paid ?: BigDecimal.ZERO)

    val canSubmit: Boolean
        get() = customer != null && cart.isNotEmpty() && discount != null && paid != null && !submitting

    fun payInFull() {
        paidText = total.toPlainString()
    }

    private var customerJob: Job? = null
    private var productJob: Job? = null

    init {
        if (preselectedCustomerId != null) {
            viewModelScope.launch {
                apiCall { container.customerApi.get(preselectedCustomerId) }
                    .onSuccess { customer = it }
                    .onFailure { error = it.message }
            }
        }
        searchCustomers("")
        searchProducts("")
    }

    fun searchCustomers(query: String) {
        customerJob?.cancel()
        customerJob = viewModelScope.launch {
            apiCall { container.customerApi.search(query.trim().ifBlank { null }, size = 20) }
                .onSuccess { customerResults = it.content }
                .onFailure { error = it.message }
        }
    }

    fun searchProducts(query: String) {
        productJob?.cancel()
        productJob = viewModelScope.launch {
            apiCall { container.productApi.search(query.trim().ifBlank { null }, size = 30) }
                .onSuccess { productResults = it.content }
                .onFailure { error = it.message }
        }
    }

    fun selectCustomer(value: CustomerDto?) {
        customer = value
        error = null
    }

    fun quantityOf(productId: Long): Int = cart.firstOrNull { it.product.id == productId }?.quantity ?: 0

    /** Adds [delta] (may be negative). Stops at zero and at the known stock level. */
    fun changeQuantity(product: ProductDto, delta: Int) {
        error = null
        val index = cart.indexOfFirst { it.product.id == product.id }
        val current = if (index >= 0) cart[index].quantity else 0
        val next = (current + delta).coerceIn(0, maxOf(product.stockQuantity, 0))
        when {
            next == 0 && index >= 0 -> cart.removeAt(index)
            next > 0 && index >= 0 -> cart[index] = cart[index].copy(quantity = next)
            next > 0 -> cart.add(CartLine(product, next))
        }
    }

    fun submit(onCreated: (Long) -> Unit) {
        val selected = customer ?: return
        if (!canSubmit) return
        val discountAmount = discount ?: return
        val paidAmount = paid ?: return
        submitting = true
        error = null
        viewModelScope.launch {
            val request = CreateSaleRequest(
                customerId = selected.id,
                items = cart.map { SaleLine(it.product.id, it.quantity) },
                discountAmount = discountAmount.takeIf { it.signum() > 0 },
                payment = paidAmount.takeIf { it.signum() > 0 }?.let { InitialPayment(it, paymentMethod) },
            )
            apiCall { container.salesApi.create(request) }
                .onSuccess { onCreated(it.id) }
                .onFailure { error = it.message }
            submitting = false
        }
    }
}

/** Blank is zero; otherwise a non-negative amount with at most two decimals. */
private fun parseMoney(text: String): BigDecimal? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return BigDecimal.ZERO
    val value = trimmed.toBigDecimalOrNull() ?: return null
    return value.takeIf { it.signum() >= 0 && it.scale() <= 2 }
}
