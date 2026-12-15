package com.goldensales.sales;

import com.goldensales.sales.payment.*;
import com.goldensales.sales.sale.Sale;
import com.goldensales.sales.sale.SaleItem;
import com.goldensales.sales.sale.SaleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class PaymentServiceTests {

    private PaymentRepository paymentRepository;
    private SaleRepository saleRepository;
    private RefundRepository refundRepository;
    private PaymentService service;

    @BeforeEach
    void setUp() {
        paymentRepository = mock(PaymentRepository.class);
        saleRepository = mock(SaleRepository.class);
        refundRepository = mock(RefundRepository.class);
        service = new PaymentService(paymentRepository, saleRepository, refundRepository);
        when(paymentRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(paymentRepository.getTotalPaidForSale(any())).thenReturn(new BigDecimal("40.00"));
        when(refundRepository.getTotalRefundedForSale(any())).thenReturn(new BigDecimal("10.00"));
    }

    @Test
    void salespersonCanTakePaymentOnTheirOwnSale() {
        when(saleRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(saleBy(9L)));

        PaymentResponse payment = service.recordPayment(
                5L, new RecordPaymentRequest(new BigDecimal("70"), "cash", " "), jwt(9L, "USER"));

        assertEquals(new BigDecimal("70.00"), payment.amount());
        assertEquals("CASH", payment.paymentMethod());
        assertNull(payment.reference());
    }

    @Test
    void salespersonCannotTakePaymentOnSomeoneElsesSale() {
        when(saleRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(saleBy(7L)));

        var exception = assertThrows(ResponseStatusException.class, () -> service.recordPayment(
                5L, new RecordPaymentRequest(new BigDecimal("10"), "CASH", null), jwt(9L, "USER")));

        assertEquals(404, exception.getStatusCode().value());
        verify(paymentRepository, never()).save(any());
    }

    @Test
    void paymentCannotExceedWhatIsStillOwed() {
        // total 100, paid 40, refunded 10 -> 70 outstanding
        when(saleRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(saleBy(7L)));

        var exception = assertThrows(ResponseStatusException.class, () -> service.recordPayment(
                5L, new RecordPaymentRequest(new BigDecimal("70.01"), "CASH", null), jwt(7L, "ADMIN")));

        assertEquals(400, exception.getStatusCode().value());
    }

    @Test
    void netPaidForSalesCombinesPaymentsAndRefunds() {
        when(paymentRepository.sumBySaleIds(List.of(1L, 2L))).thenReturn(List.of(
                amount(1L, "100.00"), amount(2L, "30.00")));
        when(refundRepository.sumBySaleIds(List.of(1L, 2L))).thenReturn(List.of(amount(1L, "25.00")));

        Map<Long, BigDecimal> result = service.netPaidForSales(List.of(1L, 2L));

        assertEquals(new BigDecimal("75.00"), result.get(1L));
        assertEquals(new BigDecimal("30.00"), result.get(2L));
    }

    private static Sale saleBy(Long createdBy) {
        Sale sale = new Sale("SALE-T", 3L, createdBy);
        sale.addItem(new SaleItem(1L, "Rice", 10, new BigDecimal("10.00"), new BigDecimal("100.00")));
        sale.applyTotals(new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO);
        org.springframework.test.util.ReflectionTestUtils.setField(sale, "id", 5L);
        return sale;
    }

    private static Jwt jwt(Long userId, String role) {
        return Jwt.withTokenValue("t").header("alg", "HS256").claim("userId", userId).claim("role", role).build();
    }

    private static SaleAmount amount(Long saleId, String total) {
        return new SaleAmount() {
            public Long getSaleId() { return saleId; }
            public BigDecimal getTotal() { return new BigDecimal(total); }
        };
    }
}
