package com.goldensales.backend.product;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public record StockAdjustmentRequest(
        @NotEmpty @Size(max = 200) List<@Valid @NotNull Line> items
) {
    public record Line(
            @NotNull @Positive Long productId,
            @NotNull @Positive @Max(1_000_000) Integer quantity
    ) {}
}
