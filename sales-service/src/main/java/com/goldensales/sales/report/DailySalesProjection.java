package com.goldensales.sales.report;

import java.math.BigDecimal;

public interface DailySalesProjection {
    /** ISO date (yyyy-MM-dd) in the reporting time zone. */
    String getDay();
    Long getTotalSales();
    BigDecimal getRevenue();
}
