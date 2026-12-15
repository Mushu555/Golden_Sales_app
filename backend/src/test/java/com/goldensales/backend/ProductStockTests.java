package com.goldensales.backend;

import com.goldensales.backend.product.Product;
import com.goldensales.backend.product.ProductRepository;
import com.goldensales.backend.product.ProductService;
import com.goldensales.backend.product.StockAdjustmentRequest;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.*;

class ProductStockTests {

    @Test
    void deductsCombinedQuantityForRepeatedProduct() {
        ProductRepository repository = mock(ProductRepository.class);
        Product rice = product(1L, "Rice", 10);
        when(repository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(rice));

        new ProductService(repository).deductStock(request(line(1L, 3), line(1L, 4)));

        assertEquals(3, rice.getStockQuantity());
        verify(repository).saveAll(any());
    }

    @Test
    void deductsNothingWhenAnyProductIsShort() {
        ProductRepository repository = mock(ProductRepository.class);
        Product rice = product(1L, "Rice", 10);
        Product oil = product(2L, "Oil", 1);
        when(repository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(rice, oil));

        var exception = assertThrows(ResponseStatusException.class,
                () -> new ProductService(repository).deductStock(request(line(1L, 2), line(2L, 5))));

        assertEquals(409, exception.getStatusCode().value());
        assertEquals(10, rice.getStockQuantity());
        assertEquals(1, oil.getStockQuantity());
        verify(repository, never()).saveAll(any());
    }

    @Test
    void restoreWorksForDeactivatedProducts() {
        ProductRepository repository = mock(ProductRepository.class);
        Product rice = product(1L, "Rice", 0);
        rice.setActive(false);
        when(repository.findAllByIdForUpdate(anyCollection())).thenReturn(List.of(rice));

        new ProductService(repository).restoreStock(request(line(1L, 6)));

        assertEquals(6, rice.getStockQuantity());
    }

    private static Product product(Long id, String name, int stock) {
        Product product = new Product();
        product.setId(id);
        product.setName(name);
        product.setPrice(new BigDecimal("10.00"));
        product.setStockQuantity(stock);
        return product;
    }

    private static StockAdjustmentRequest.Line line(Long id, int quantity) {
        return new StockAdjustmentRequest.Line(id, quantity);
    }

    private static StockAdjustmentRequest request(StockAdjustmentRequest.Line... lines) {
        return new StockAdjustmentRequest(List.of(lines));
    }
}
