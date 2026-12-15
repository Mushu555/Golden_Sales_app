package com.goldensales.app.data

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface AuthApi {
    @POST("api/auth/login")
    suspend fun login(@Body request: LoginRequest): AuthResponse

    @POST("api/auth/register")
    suspend fun register(@Body request: RegisterRequest): UserDto

    @GET("api/auth/me")
    suspend fun me(): UserDto

    @GET("api/auth/users")
    suspend fun users(
        @Query("search") search: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
    ): PageDto<AdminUserDto>

    @PATCH("api/auth/users/{id}")
    suspend fun updateUser(@Path("id") id: Long, @Body request: UpdateUserRequest): AdminUserDto
}

interface ProductApi {
    @GET("api/products")
    suspend fun search(
        @Query("search") search: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("sort") sort: String = "name",
    ): PageDto<ProductDto>

    @GET("api/products/{id}")
    suspend fun get(@Path("id") id: Long): ProductDto

    @POST("api/products")
    suspend fun create(@Body request: ProductRequest): ProductDto

    @PUT("api/products/{id}")
    suspend fun update(@Path("id") id: Long, @Body request: ProductRequest): ProductDto

    @DELETE("api/products/{id}")
    suspend fun deactivate(@Path("id") id: Long)
}

interface CustomerApi {
    @GET("api/customers")
    suspend fun search(
        @Query("search") search: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 50,
        @Query("sort") sort: String = "name",
    ): PageDto<CustomerDto>

    @GET("api/customers/{id}")
    suspend fun get(@Path("id") id: Long): CustomerDto

    @POST("api/customers")
    suspend fun create(@Body request: CustomerRequest): CustomerDto

    @PUT("api/customers/{id}")
    suspend fun update(@Path("id") id: Long, @Body request: CustomerRequest): CustomerDto

    @DELETE("api/customers/{id}")
    suspend fun deactivate(@Path("id") id: Long)
}

interface SalesApi {
    @GET("api/sales")
    suspend fun sales(
        @Query("status") status: String? = null,
        @Query("customerId") customerId: Long? = null,
        @Query("from") from: String? = null,
        @Query("to") to: String? = null,
        @Query("page") page: Int = 0,
        @Query("size") size: Int = 30,
        @Query("sort") sort: String = "createdAt,desc",
    ): PageDto<SaleDto>

    @GET("api/sales/{id}")
    suspend fun sale(@Path("id") id: Long): SaleDto

    @POST("api/sales")
    suspend fun create(@Body request: CreateSaleRequest): SaleDto

    @PATCH("api/sales/{id}/cancel")
    suspend fun cancel(@Path("id") id: Long): SaleDto

    @GET("api/sales/{id}/payments")
    suspend fun salePayments(@Path("id") saleId: Long): List<PaymentDto>

    @POST("api/sales/{id}/payments")
    suspend fun recordPayment(@Path("id") saleId: Long, @Body request: RecordPaymentRequest): PaymentDto

    @POST("api/payments/{id}/refunds")
    suspend fun recordRefund(@Path("id") paymentId: Long, @Body request: RecordRefundRequest): RefundDto

    @GET("api/payments/{id}/refunds")
    suspend fun paymentRefunds(@Path("id") paymentId: Long): List<RefundDto>

    @GET("api/customers/{id}/debt")
    suspend fun customerDebt(@Path("id") customerId: Long): CustomerDebtDto

    @GET("api/customers/debts")
    suspend fun debts(): List<CustomerDebtDto>

    @GET("api/sales/reports/summary")
    suspend fun summary(@Query("from") from: String? = null, @Query("to") to: String? = null): SalesSummaryDto

    @GET("api/sales/reports/daily")
    suspend fun daily(@Query("from") from: String? = null, @Query("to") to: String? = null): List<DailySalesDto>
}
