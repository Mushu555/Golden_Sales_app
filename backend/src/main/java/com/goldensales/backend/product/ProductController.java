package com.goldensales.backend.product;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
public class ProductController {
    private final ProductService productService;

    @GetMapping
    public Page<ProductResponse> search(@RequestParam(required = false) String search,
                                        @PageableDefault(size = 20, sort = "name") Pageable pageable) {
        return productService.search(search, pageable);
    }

    /** Called only by the sales service (role SERVICE) when a sale is created. */
    @PostMapping("/stock/deduct")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deductStock(@Valid @RequestBody StockAdjustmentRequest request) {
        productService.deductStock(request);
    }

    /** Called only by the sales service (role SERVICE) when a sale is cancelled. */
    @PostMapping("/stock/restore")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void restoreStock(@Valid @RequestBody StockAdjustmentRequest request) {
        productService.restoreStock(request);
    }

    @GetMapping("/{id}")
    public ProductResponse getById(@PathVariable Long id) {
        return productService.getById(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ProductResponse create(@Valid @RequestBody ProductRequest request) {
        return productService.create(request);
    }

    @PutMapping("/{id}")
    public ProductResponse update(@PathVariable Long id, @Valid @RequestBody ProductRequest request) {
        return productService.update(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivate(@PathVariable Long id) {
        productService.deactivate(id);
    }
}
