package com.goldensales.sales.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

public interface RefundRepository extends JpaRepository<Refund, Long> {

    List<Refund> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    List<Refund> findByPaymentIdOrderByCreatedAtDesc(Long paymentId);

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0)
            FROM Refund r
            WHERE r.paymentId = :paymentId
            """)
    BigDecimal getTotalRefundedForPayment(@Param("paymentId") Long paymentId);

    /** Only refunds on completed sales, to match how payments are counted for debt. */
    @Query("""
            SELECT COALESCE(SUM(r.amount), 0)
            FROM Refund r
            JOIN Sale s ON s.id = r.saleId
            WHERE r.customerId = :customerId
              AND s.status = 'COMPLETED'
            """)
    BigDecimal getTotalRefundedForCustomer(@Param("customerId") Long customerId);

    @Query("""
            SELECT r.saleId AS saleId, SUM(r.amount) AS total
            FROM Refund r
            WHERE r.saleId IN :saleIds
            GROUP BY r.saleId
            """)
    List<SaleAmount> sumBySaleIds(@Param("saleIds") Collection<Long> saleIds);

    @Query("""
            SELECT COALESCE(SUM(r.amount), 0)
            FROM Refund r
            WHERE r.saleId = :saleId
            """)
    BigDecimal getTotalRefundedForSale(@Param("saleId") Long saleId);
}
