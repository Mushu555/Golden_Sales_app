package com.goldensales.sales;

import com.goldensales.sales.client.CustomerClient;
import com.goldensales.sales.client.InvalidReferenceException;
import com.goldensales.sales.client.ProductClient;
import com.goldensales.sales.payment.PaymentService;
import com.goldensales.sales.sale.*;
import com.goldensales.sales.support.ReportingClock;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

class SaleServiceTests {

    private SaleRepository saleRepository;
    private ProductClient productClient;
    private CustomerClient customerClient;
    private PaymentService paymentService;
    private SaleService service;

    private final Jwt admin = Jwt.withTokenValue("token")
            .header("alg", "HS256")
            .claim("userId", 7L)
            .claim("role", "ADMIN")
            .build();

    @BeforeEach
    void setUp() {
        saleRepository = mock(SaleRepository.class);
        productClient = mock(ProductClient.class);
        customerClient = mock(CustomerClient.class);
        paymentService = mock(PaymentService.class);
        service = new SaleService(saleRepository, productClient, customerClient,
                paymentService, new ReportingClock("UTC"));
        when(paymentService.netPaidForSale(any())).thenReturn(BigDecimal.ZERO);

        when(saleRepository.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void createSaleUsesServerPricesAndDeductsStock() {
        when(productClient.getProduct(1L)).thenReturn(
                new ProductClient.ProductDetails(1L, "Rice 5kg", new BigDecimal("42.50"), 10, true));
        when(productClient.getProduct(2L)).thenReturn(
                new ProductClient.ProductDetails(2L, "Oil 1L", new BigDecimal("120"), 10, true));

        SaleResponse sale = service.createSale(new CreateSaleRequest(3L, List.of(
                new CreateSaleRequest.SaleItemRequest(1L, 2),
                new CreateSaleRequest.SaleItemRequest(2L, 1))), admin);

        assertEquals(new BigDecimal("205.00"), sale.subtotal());
        assertEquals(new BigDecimal("205.00"), sale.totalAmount());
        assertEquals("COMPLETED", sale.status());
        assertEquals(7L, sale.createdBy());
        verify(customerClient).getCustomer(3L);
        verify(productClient).deductStock(List.of(
                new ProductClient.StockLine(1L, 2),
                new ProductClient.StockLine(2L, 1)));
    }

    @Test
    void discountAndUpFrontPaymentLeaveTheRestOutstanding() {
        when(productClient.getProduct(1L)).thenReturn(
                new ProductClient.ProductDetails(1L, "Rice", new BigDecimal("100.00"), 10, true));
        when(paymentService.netPaidForSale(any())).thenReturn(new BigDecimal("50.00"));

        SaleResponse sale = service.createSale(new CreateSaleRequest(
                3L,
                List.of(new CreateSaleRequest.SaleItemRequest(1L, 2)),
                new BigDecimal("20"),
                new CreateSaleRequest.InitialPayment(new BigDecimal("50"), "upi", null)), admin);

        assertEquals(new BigDecimal("200.00"), sale.subtotal());
        assertEquals(new BigDecimal("20.00"), sale.discountAmount());
        assertEquals(new BigDecimal("180.00"), sale.totalAmount());
        assertEquals(new BigDecimal("50.00"), sale.paidAmount());
        assertEquals(new BigDecimal("130.00"), sale.outstandingAmount());
        verify(paymentService).record(any(Sale.class), eq(new BigDecimal("50")), eq("upi"), isNull(), eq(7L));
    }

    @Test
    void discountAboveSubtotalIsRejectedBeforeStockIsTaken() {
        when(productClient.getProduct(1L)).thenReturn(
                new ProductClient.ProductDetails(1L, "Rice", new BigDecimal("10.00"), 10, true));

        var exception = assertThrows(ResponseStatusException.class, () -> service.createSale(new CreateSaleRequest(
                3L, List.of(new CreateSaleRequest.SaleItemRequest(1L, 1)), new BigDecimal("11.00"), null), admin));

        assertEquals(400, exception.getStatusCode().value());
        verify(productClient, never()).deductStock(anyList());
    }

    @Test
    void stockIsRestoredWhenTheUpFrontPaymentFails() {
        when(productClient.getProduct(1L)).thenReturn(
                new ProductClient.ProductDetails(1L, "Rice", new BigDecimal("10.00"), 10, true));
        when(paymentService.record(any(), any(), any(), any(), any()))
                .thenThrow(new ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "bad method"));

        assertThrows(ResponseStatusException.class, () -> service.createSale(new CreateSaleRequest(
                3L, List.of(new CreateSaleRequest.SaleItemRequest(1L, 1)), null,
                new CreateSaleRequest.InitialPayment(new BigDecimal("5"), "BITCOIN", null)), admin));

        verify(productClient).restoreStock(List.of(new ProductClient.StockLine(1L, 1)));
    }

    @Test
    void stockIsRestoredWhenTheSaleFailsToSave() {
        when(productClient.getProduct(1L)).thenReturn(
                new ProductClient.ProductDetails(1L, "Rice", new BigDecimal("10.00"), 10, true));
        when(saleRepository.saveAndFlush(any())).thenThrow(new RuntimeException("db down"));

        assertThrows(RuntimeException.class, () -> service.createSale(
                new CreateSaleRequest(3L, List.of(new CreateSaleRequest.SaleItemRequest(1L, 4))), admin));

        verify(productClient).restoreStock(List.of(new ProductClient.StockLine(1L, 4)));
    }

    @Test
    void insufficientStockStopsTheSale() {
        when(productClient.getProduct(1L)).thenReturn(
                new ProductClient.ProductDetails(1L, "Rice", new BigDecimal("10.00"), 1, true));
        doThrow(new InvalidReferenceException(409, "Insufficient stock for Rice"))
                .when(productClient).deductStock(anyList());

        assertThrows(InvalidReferenceException.class, () -> service.createSale(
                new CreateSaleRequest(3L, List.of(new CreateSaleRequest.SaleItemRequest(1L, 4))), admin));

        verify(saleRepository, never()).saveAndFlush(any());
    }

    @Test
    void cancelIsBlockedWhileMoneyIsStillHeld() {
        Sale sale = completedSale();
        when(saleRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(sale));
        when(paymentService.netPaidForSale(5L)).thenReturn(new BigDecimal("30.00"));

        var exception = assertThrows(ResponseStatusException.class, () -> service.cancelSale(5L));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals("COMPLETED", sale.getStatus());
        verify(productClient, never()).restoreStock(anyList());
    }

    @Test
    void fullyRefundedSaleCanBeCancelledAndStockComesBack() {
        Sale sale = completedSale();
        when(saleRepository.findByIdForUpdate(5L)).thenReturn(Optional.of(sale));
        when(paymentService.netPaidForSale(5L)).thenReturn(BigDecimal.ZERO);

        SaleResponse result = service.cancelSale(5L);

        assertEquals("CANCELLED", result.status());
        verify(productClient).restoreStock(List.of(new ProductClient.StockLine(1L, 5)));
    }

    @Test
    void nonAdminCannotSeeSomeoneElsesSale() {
        Jwt user = Jwt.withTokenValue("token").header("alg", "HS256")
                .claim("userId", 9L).claim("role", "USER").build();
        when(saleRepository.findByIdAndCreatedBy(5L, 9L)).thenReturn(Optional.empty());

        var exception = assertThrows(ResponseStatusException.class, () -> service.getSale(5L, user));
        assertEquals(404, exception.getStatusCode().value());
        verify(saleRepository, never()).findById(any());
    }

    private static Sale completedSale() {
        Sale sale = new Sale("SALE-TEST", 3L, 7L);
        sale.addItem(new SaleItem(1L, "Rice", 5, new BigDecimal("10.00"), new BigDecimal("50.00")));
        sale.applyTotals(new BigDecimal("50.00"), BigDecimal.ZERO, BigDecimal.ZERO);
        return sale;
    }
}
