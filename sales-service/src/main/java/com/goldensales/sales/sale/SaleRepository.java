package com.goldensales.sales.sale;

import com.goldensales.sales.report.DailySalesProjection;
import com.goldensales.sales.report.SalesAuditResponse;
import com.goldensales.sales.report.SalesSummaryProjection;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface SaleRepository extends JpaRepository<Sale, Long>, JpaSpecificationExecutor<Sale> {

    Optional<Sale> findBySaleNumber(String saleNumber);

    Page<Sale> findByCustomerId(Long customerId, Pageable pageable);

    Page<Sale> findByCreatedBy(Long createdBy, Pageable pageable);

    Page<Sale> findByCustomerIdAndCreatedBy(Long customerId, Long createdBy, Pageable pageable);

    Optional<Sale> findByIdAndCreatedBy(Long id, Long createdBy);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM Sale s WHERE s.id = :id")
    Optional<Sale> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COALESCE(SUM(s.totalAmount), 0)
            FROM Sale s
            WHERE s.customerId = :customerId
              AND s.status = 'COMPLETED'
            """)
    BigDecimal getCompletedSalesTotalForCustomer(@Param("customerId") Long customerId);

    // The date bounds are never null (the service substitutes wide defaults), because
    // PostgreSQL cannot infer the type of a null parameter in a native query.
    @Query(value = """
            SELECT
                COUNT(*) AS "totalSales",
                COALESCE(SUM(total_amount), 0) AS "totalRevenue",
                COALESCE(SUM(discount_amount), 0) AS "totalDiscounts",
                COALESCE(SUM(tax_amount), 0) AS "totalTax"
            FROM sales
            WHERE status = 'COMPLETED'
              AND created_at >= :fromDate
              AND created_at < :toDate
              AND (:isAdmin = TRUE OR created_by = :userId)
            """, nativeQuery = true)
    SalesSummaryProjection getSalesSummary(
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("isAdmin") boolean isAdmin,
            @Param("userId") Long userId);

    @Query(value = """
            SELECT
                TO_CHAR(created_at AT TIME ZONE :zone, 'YYYY-MM-DD') AS "day",
                COUNT(*) AS "totalSales",
                COALESCE(SUM(total_amount), 0) AS "revenue"
            FROM sales
            WHERE status = 'COMPLETED'
              AND created_at >= :fromDate
              AND created_at < :toDate
              AND (:isAdmin = TRUE OR created_by = :userId)
            GROUP BY 1
            ORDER BY 1
            """, nativeQuery = true)
    List<DailySalesProjection> getDailySales(
            @Param("fromDate") Instant fromDate,
            @Param("toDate") Instant toDate,
            @Param("zone") String zone,
            @Param("isAdmin") boolean isAdmin,
            @Param("userId") Long userId);

    @Query(value = """
            SELECT new com.goldensales.sales.report.SalesAuditResponse(
                s.id, s.saleNumber, s.customerId, s.totalAmount, s.status, s.createdBy, s.createdAt)
            FROM Sale s
            """,
            countQuery = "SELECT COUNT(s) FROM Sale s")
    Page<SalesAuditResponse> findSalesAudit(Pageable pageable);
}
