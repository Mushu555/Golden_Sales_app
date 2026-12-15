package com.goldensales.sales.sale;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;

/**
 * @param discountAmount optional flat discount in rupees; cannot exceed the subtotal
 * @param payment        optional amount paid at the counter; the rest becomes the
 *                       customer's outstanding balance (credit)
 */
public record CreateSaleRequest(
        @NotNull @Positive Long customerId,
        @NotEmpty @Size(max = 100) List<@Valid @NotNull SaleItemRequest> items,
        @DecimalMin("0.00") BigDecimal discountAmount,
        @Valid InitialPayment payment
) {
    public CreateSaleRequest(Long customerId, List<SaleItemRequest> items) {
        this(customerId, items, null, null);
    }

    public record SaleItemRequest(
            @NotNull @Positive Long productId,
            @NotNull @Positive @Max(1_000_000) Integer quantity
    ) {}

    public record InitialPayment(
            @NotNull @DecimalMin("0.01") BigDecimal amount,
            @NotBlank String paymentMethod,
            @Size(max = 100) String reference
    ) {}
}
