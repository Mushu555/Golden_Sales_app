package com.goldensales.sales.sale;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * @param paidAmount        payments minus refunds
 * @param outstandingAmount what the customer still owes on this sale (zero once cancelled)
 */
public record SaleResponse(
        Long id,
        String saleNumber,
        Long customerId,
        BigDecimal subtotal,
        BigDecimal discountAmount,
        BigDecimal taxAmount,
        BigDecimal totalAmount,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        String status,
        Long createdBy,
        Instant createdAt,
        List<SaleItemResponse> items
) {
    public static SaleResponse from(Sale sale, BigDecimal netPaid) {
        BigDecimal paid = netPaid == null ? BigDecimal.ZERO : netPaid;
        BigDecimal outstanding = Sale.CANCELLED.equals(sale.getStatus())
                ? BigDecimal.ZERO
                : sale.getTotalAmount().subtract(paid).max(BigDecimal.ZERO);

        return new SaleResponse(
                sale.getId(),
                sale.getSaleNumber(),
                sale.getCustomerId(),
                sale.getSubtotal(),
                sale.getDiscountAmount(),
                sale.getTaxAmount(),
                sale.getTotalAmount(),
                paid,
                outstanding,
                sale.getStatus(),
                sale.getCreatedBy(),
                sale.getCreatedAt(),
                sale.getItems().stream().map(SaleItemResponse::from).toList()
        );
    }
}
