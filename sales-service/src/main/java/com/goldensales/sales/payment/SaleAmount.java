package com.goldensales.sales.payment;

import java.math.BigDecimal;

/** A per-sale total, used to load paid amounts for a page of sales in one query. */
public interface SaleAmount {
    Long getSaleId();
    BigDecimal getTotal();
}
