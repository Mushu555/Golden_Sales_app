package com.goldensales.backend.product;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProductService {
    private final ProductRepository productRepository;

    public Page<ProductResponse> search(String query, Pageable pageable) {
        Page<Product> products = (query == null || query.isBlank())
                ? productRepository.findByActiveTrue(pageable)
                : productRepository.findByActiveTrueAndNameContainingIgnoreCase(query.trim(), pageable);
        return products.map(ProductResponse::from);
    }

    public ProductResponse getById(Long id) {
        return ProductResponse.from(findActive(id));
    }

    @Transactional
    public ProductResponse create(ProductRequest request) {
        Product product = new Product();
        apply(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public ProductResponse update(Long id, ProductRequest request) {
        Product product = findActive(id);
        apply(product, request);
        return ProductResponse.from(productRepository.save(product));
    }

    @Transactional
    public void deactivate(Long id) {
        Product product = findActive(id);
        product.setActive(false);
        productRepository.save(product);
    }

    /**
     * Takes stock for every line or for none. Called by the sales service when a sale
     * is created. Lines for the same product are added together.
     */
    @Transactional
    public void deductStock(StockAdjustmentRequest request) {
        Map<Long, Integer> quantities = totalsByProduct(request);
        Map<Long, Product> products = lockProducts(quantities);

        for (var entry : quantities.entrySet()) {
            Product product = products.get(entry.getKey());
            if (!product.isActive()) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Product " + product.getName() + " is no longer available");
            }
            if (product.getStockQuantity() < entry.getValue()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Insufficient stock for " + product.getName() + ": "
                                + product.getStockQuantity() + " available, " + entry.getValue() + " requested");
            }
        }

        quantities.forEach((id, quantity) -> {
            Product product = products.get(id);
            product.setStockQuantity(product.getStockQuantity() - quantity);
        });
        productRepository.saveAll(products.values());
    }

    /** Puts stock back for a cancelled sale. Works for deactivated products too. */
    @Transactional
    public void restoreStock(StockAdjustmentRequest request) {
        Map<Long, Integer> quantities = totalsByProduct(request);
        Map<Long, Product> products = lockProducts(quantities);

        quantities.forEach((id, quantity) -> {
            Product product = products.get(id);
            product.setStockQuantity(Math.addExact(product.getStockQuantity(), quantity));
        });
        productRepository.saveAll(products.values());
    }

    private static Map<Long, Integer> totalsByProduct(StockAdjustmentRequest request) {
        // TreeMap keeps a stable id order.
        return request.items().stream().collect(Collectors.toMap(
                StockAdjustmentRequest.Line::productId,
                StockAdjustmentRequest.Line::quantity,
                Math::addExact,
                TreeMap::new));
    }

    private Map<Long, Product> lockProducts(Map<Long, Integer> quantities) {
        List<Product> locked = productRepository.findAllByIdForUpdate(quantities.keySet());
        Map<Long, Product> byId = locked.stream().collect(Collectors.toMap(Product::getId, Function.identity()));

        for (Long id : quantities.keySet()) {
            if (!byId.containsKey(id)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Product " + id + " not found");
            }
        }
        return byId;
    }

    private Product findActive(Long id) {
        return productRepository.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Product not found"));
    }

    private void apply(Product product, ProductRequest request) {
        product.setName(request.name().trim());
        product.setDescription(request.description() == null ? null : request.description().trim());
        product.setPrice(request.price());
        product.setStockQuantity(request.stockQuantity());
    }
}
