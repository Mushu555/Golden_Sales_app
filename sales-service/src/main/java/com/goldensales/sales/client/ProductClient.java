package com.goldensales.sales.client;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.math.BigDecimal;
import java.util.List;

@Component
public class ProductClient {

    private final RestClient restClient;
    private final ServiceTokenProvider serviceTokens;

    public ProductClient(
            @Qualifier("productRestClient") RestClient restClient,
            ServiceTokenProvider serviceTokens) {
        this.restClient = restClient;
        this.serviceTokens = serviceTokens;
    }

    public ProductDetails getProduct(Long productId) {
        ProductDetails product;
        try {
            product = restClient.get()
                    .uri("/api/products/{id}", productId)
                    .retrieve()
                    .body(ProductDetails.class);
        } catch (HttpClientErrorException.NotFound exception) {
            throw new InvalidReferenceException(
                    HttpStatus.UNPROCESSABLE_ENTITY.value(),
                    "Product " + productId + " does not exist or is inactive");
        } catch (RestClientException exception) {
            throw new DownstreamServiceException("Unable to retrieve product details", exception);
        }

        if (product == null || product.id() == null || product.price() == null || product.name() == null) {
            throw new DownstreamServiceException("Product service returned incomplete product data");
        }
        if (!Boolean.TRUE.equals(product.active())) {
            throw new InvalidReferenceException(
                    HttpStatus.UNPROCESSABLE_ENTITY.value(),
                    "Product " + product.name() + " is not available for sale");
        }
        if (product.price().signum() < 0) {
            throw new DownstreamServiceException("Product service returned an invalid price");
        }
        return product;
    }

    /** Atomically takes stock for all lines, or none. 409 if any product is short. */
    public void deductStock(List<StockLine> lines) {
        adjustStock("/api/products/stock/deduct", lines);
    }

    /** Puts stock back, for a cancelled sale or a sale that failed to save. */
    public void restoreStock(List<StockLine> lines) {
        adjustStock("/api/products/stock/restore", lines);
    }

    private void adjustStock(String path, List<StockLine> lines) {
        try {
            restClient.post()
                    .uri(path)
                    // Replaces the caller's token (set by the interceptor) with a service token.
                    .headers(headers -> headers.setBearerAuth(serviceTokens.token()))
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(new StockAdjustment(lines))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpClientErrorException exception) {
            if (exception.getStatusCode().value() == 409 || exception.getStatusCode().value() == 404) {
                throw new InvalidReferenceException(
                        HttpStatus.CONFLICT.value(), problemDetail(exception, "Insufficient stock"));
            }
            throw new DownstreamServiceException("Product service rejected the stock update", exception);
        } catch (RestClientException exception) {
            throw new DownstreamServiceException("Unable to update product stock", exception);
        }
    }

    private static String problemDetail(HttpClientErrorException exception, String fallback) {
        try {
            var problem = exception.getResponseBodyAs(org.springframework.http.ProblemDetail.class);
            if (problem != null && problem.getDetail() != null) {
                return problem.getDetail();
            }
        } catch (RuntimeException ignored) {
            // Fall through to the generic message.
        }
        return fallback;
    }

    public record ProductDetails(Long id, String name, BigDecimal price, Integer stockQuantity, Boolean active) {
    }

    public record StockLine(Long productId, Integer quantity) {
    }

    public record StockAdjustment(List<StockLine> items) {
    }
}
