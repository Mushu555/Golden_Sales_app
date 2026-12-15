@file:UseSerializers(BigDecimalSerializer::class)

package com.goldensales.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.UseSerializers
import java.math.BigDecimal

// ---------- Paging ----------

/**
 * Works with both of Spring Data's page formats: the classic one (totalElements at
 * the top level) and the newer one (a nested "page" object).
 */
@Serializable
data class PageDto<T>(
    val content: List<T> = emptyList(),
    val totalElements: Long? = null,
    val totalPages: Int? = null,
    val number: Int? = null,
    val last: Boolean? = null,
    val page: PageMeta? = null,
) {
    val isLast: Boolean
        get() = last ?: page?.let { it.number + 1 >= it.totalPages } ?: true
    val pageNumber: Int get() = number ?: page?.number ?: 0
}

@Serializable
data class PageMeta(val size: Int = 0, val number: Int = 0, val totalElements: Long = 0, val totalPages: Int = 0)

// ---------- Auth ----------

@Serializable
data class LoginRequest(val email: String, val password: String)

@Serializable
data class RegisterRequest(val name: String, val email: String, val password: String)

@Serializable
data class UserDto(val id: Long, val name: String, val email: String, val role: String) {
    val isAdmin: Boolean get() = role == "ADMIN"
}

@Serializable
data class AuthResponse(val accessToken: String, val tokenType: String, val expiresIn: Long, val user: UserDto)

@Serializable
data class AdminUserDto(
    val id: Long,
    val name: String,
    val email: String,
    val role: String,
    val active: Boolean,
    val createdAt: String? = null,
)

@Serializable
data class UpdateUserRequest(val role: String? = null, val active: Boolean? = null)

// ---------- Products ----------

@Serializable
data class ProductDto(
    val id: Long,
    val name: String,
    val description: String? = null,
    val price: BigDecimal,
    val stockQuantity: Int,
    val active: Boolean = true,
)

@Serializable
data class ProductRequest(
    val name: String,
    val description: String?,
    val price: BigDecimal,
    val stockQuantity: Int,
)

// ---------- Customers ----------

@Serializable
data class CustomerDto(
    val id: Long,
    val name: String,
    val phone: String,
    val address: String? = null,
    val active: Boolean = true,
)

@Serializable
data class CustomerRequest(val name: String, val phone: String, val address: String?)

// ---------- Sales ----------

@Serializable
data class SaleItemDto(
    val id: Long? = null,
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val unitPrice: BigDecimal,
    val lineTotal: BigDecimal,
)

@Serializable
data class SaleDto(
    val id: Long,
    val saleNumber: String,
    val customerId: Long,
    val subtotal: BigDecimal,
    val discountAmount: BigDecimal,
    val taxAmount: BigDecimal,
    val totalAmount: BigDecimal,
    val paidAmount: BigDecimal = BigDecimal.ZERO,
    val outstandingAmount: BigDecimal = BigDecimal.ZERO,
    val status: String,
    val createdBy: Long,
    val createdAt: String? = null,
    val items: List<SaleItemDto> = emptyList(),
) {
    val isCancelled: Boolean get() = status == "CANCELLED"
}

@Serializable
data class CreateSaleRequest(
    val customerId: Long,
    val items: List<SaleLine>,
    val discountAmount: BigDecimal? = null,
    /** Amount paid at the counter; the rest is the customer's credit. */
    val payment: InitialPayment? = null,
)

@Serializable
data class InitialPayment(val amount: BigDecimal, val paymentMethod: String, val reference: String? = null)

@Serializable
data class SaleLine(val productId: Long, val quantity: Int)

@Serializable
data class PaymentDto(
    val id: Long,
    val saleId: Long,
    val customerId: Long,
    val amount: BigDecimal,
    val paymentMethod: String,
    val reference: String? = null,
    val receivedBy: Long,
    val createdAt: String? = null,
)

@Serializable
data class RecordPaymentRequest(val amount: BigDecimal, val paymentMethod: String, val reference: String?)

@Serializable
data class RefundDto(
    val id: Long,
    val paymentId: Long,
    val saleId: Long,
    val customerId: Long,
    val amount: BigDecimal,
    val reference: String? = null,
    val refundedBy: Long,
    val createdAt: String? = null,
)

@Serializable
data class RecordRefundRequest(val amount: BigDecimal, val reference: String?)

@Serializable
data class CustomerDebtDto(
    val customerId: Long,
    val totalCompletedSales: BigDecimal,
    val totalPaid: BigDecimal,
    val outstandingDebt: BigDecimal,
)

@Serializable
data class SalesSummaryDto(
    val totalSales: Long,
    val totalRevenue: BigDecimal,
    val totalDiscounts: BigDecimal,
    val totalTax: BigDecimal,
)

@Serializable
data class DailySalesDto(val date: String, val totalSales: Long, val revenue: BigDecimal)

val PAYMENT_METHODS = listOf("CASH", "UPI", "CARD", "BANK_TRANSFER", "OTHER")
