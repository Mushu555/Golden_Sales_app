package com.goldensales.sales.sale;

import com.goldensales.sales.client.CustomerClient;
import com.goldensales.sales.client.ProductClient;
import com.goldensales.sales.payment.PaymentService;
import com.goldensales.sales.support.JwtClaims;
import com.goldensales.sales.support.ReportingClock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class SaleService {

    private static final Logger log = LoggerFactory.getLogger(SaleService.class);

    private final SaleRepository saleRepository;
    private final ProductClient productClient;
    private final CustomerClient customerClient;
    private final PaymentService paymentService;
    private final ReportingClock reportingClock;

    public SaleService(
            SaleRepository saleRepository,
            ProductClient productClient,
            CustomerClient customerClient,
            PaymentService paymentService,
            ReportingClock reportingClock) {
        this.saleRepository = saleRepository;
        this.productClient = productClient;
        this.customerClient = customerClient;
        this.paymentService = paymentService;
        this.reportingClock = reportingClock;
    }

    /**
     * Prices come from the product service, never from the client. Stock is taken from
     * the product service before the sale is saved and put back if saving fails.
     */
    @Transactional
    public SaleResponse createSale(CreateSaleRequest request, Jwt jwt) {
        Long userId = JwtClaims.userId(jwt);

        customerClient.getCustomer(request.customerId());

        Sale sale = new Sale(generateSaleNumber(), request.customerId(), userId);

        for (CreateSaleRequest.SaleItemRequest itemRequest : request.items()) {
            ProductClient.ProductDetails product = productClient.getProduct(itemRequest.productId());

            BigDecimal unitPrice;
            try {
                unitPrice = product.price().setScale(2, RoundingMode.UNNECESSARY);
            } catch (ArithmeticException exception) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "Product " + product.name() + " has a price with more than two decimal places");
            }

            BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(itemRequest.quantity()));
            sale.addItem(new SaleItem(product.id(), product.name(), itemRequest.quantity(), unitPrice, lineTotal));
        }

        BigDecimal subtotal = sale.getItems().stream()
                .map(SaleItem::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal discount = request.discountAmount() == null
                ? BigDecimal.ZERO
                : money(request.discountAmount(), "Discount");
        if (discount.compareTo(subtotal) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Discount cannot be more than the subtotal of " + subtotal);
        }
        sale.applyTotals(subtotal, discount, BigDecimal.ZERO);

        // Check the up-front payment before touching stock, so a bad amount fails fast.
        CreateSaleRequest.InitialPayment payment = request.payment();
        if (payment != null && money(payment.amount(), "Payment amount").compareTo(sale.getTotalAmount()) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Amount paid cannot be more than the total of " + sale.getTotalAmount());
        }

        List<ProductClient.StockLine> stockLines = stockLines(sale);
        productClient.deductStock(stockLines);

        try {
            Sale saved = saleRepository.saveAndFlush(sale);
            if (payment != null) {
                paymentService.record(saved, payment.amount(), payment.paymentMethod(), payment.reference(), userId);
            }
            return toResponse(saved);
        } catch (RuntimeException exception) {
            restoreStockQuietly(sale.getSaleNumber(), stockLines);
            throw exception;
        }
    }

    @Transactional(readOnly = true)
    public SaleResponse getSale(Long id, Jwt jwt) {
        Sale sale = JwtClaims.isAdmin(jwt)
                ? saleRepository.findById(id).orElseThrow(SaleService::saleNotFound)
                : saleRepository.findByIdAndCreatedBy(id, JwtClaims.userId(jwt))
                        .orElseThrow(SaleService::saleNotFound);
        return toResponse(sale);
    }

    @Transactional(readOnly = true)
    public Page<SaleResponse> getSales(
            Pageable pageable, Jwt jwt, LocalDate from, LocalDate to, String status, Long customerId) {

        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' date cannot be after 'to' date");
        }
        if (status != null && !Sale.COMPLETED.equals(status) && !Sale.CANCELLED.equals(status)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Status must be COMPLETED or CANCELLED");
        }

        Specification<Sale> spec = (root, query, cb) -> cb.conjunction();

        if (from != null) {
            var start = reportingClock.startOf(from);
            spec = spec.and((root, query, cb) -> cb.greaterThanOrEqualTo(root.get("createdAt"), start));
        }
        if (to != null) {
            var endExclusive = reportingClock.endOf(to);
            spec = spec.and((root, query, cb) -> cb.lessThan(root.get("createdAt"), endExclusive));
        }
        if (status != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (customerId != null) {
            spec = spec.and((root, query, cb) -> cb.equal(root.get("customerId"), customerId));
        }
        if (!JwtClaims.isAdmin(jwt)) {
            Long userId = JwtClaims.userId(jwt);
            spec = spec.and((root, query, cb) -> cb.equal(root.get("createdBy"), userId));
        }

        return toResponses(saleRepository.findAll(spec, pageable));
    }

    @Transactional(readOnly = true)
    public Page<SaleResponse> getSalesByCustomer(Long customerId, Pageable pageable, Jwt jwt) {
        Page<Sale> sales = JwtClaims.isAdmin(jwt)
                ? saleRepository.findByCustomerId(customerId, pageable)
                : saleRepository.findByCustomerIdAndCreatedBy(customerId, JwtClaims.userId(jwt), pageable);
        return toResponses(sales);
    }

    /**
     * A sale can be cancelled once nothing is owed back to the customer: either no
     * payments were taken or every payment has been refunded in full.
     */
    @Transactional
    public SaleResponse cancelSale(Long id) {
        Sale sale = saleRepository.findByIdForUpdate(id).orElseThrow(SaleService::saleNotFound);

        if (Sale.CANCELLED.equals(sale.getStatus())) {
            return toResponse(sale);
        }

        BigDecimal netPaid = paymentService.netPaidForSale(id);

        if (netPaid.signum() > 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This sale still has " + netPaid + " in payments. Refund them before cancelling it.");
        }

        sale.cancel();
        Sale saved = saleRepository.saveAndFlush(sale);

        // If this call fails, the exception rolls back the cancellation, so the sale
        // and the stock stay consistent.
        productClient.restoreStock(stockLines(saved));

        return toResponse(saved);
    }

    private SaleResponse toResponse(Sale sale) {
        return SaleResponse.from(sale, paymentService.netPaidForSale(sale.getId()));
    }

    /** One query for payments and one for refunds, however many sales are on the page. */
    private Page<SaleResponse> toResponses(Page<Sale> sales) {
        Map<Long, BigDecimal> paid = paymentService.netPaidForSales(
                sales.getContent().stream().map(Sale::getId).toList());
        return sales.map(sale -> SaleResponse.from(sale, paid.get(sale.getId())));
    }

    private static BigDecimal money(BigDecimal value, String label) {
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, label + " must have at most two decimal places");
        }
    }

    private static List<ProductClient.StockLine> stockLines(Sale sale) {
        return sale.getItems().stream()
                .map(item -> new ProductClient.StockLine(item.getProductId(), item.getQuantity()))
                .toList();
    }

    private void restoreStockQuietly(String saleNumber, List<ProductClient.StockLine> lines) {
        try {
            productClient.restoreStock(lines);
        } catch (RuntimeException restoreFailure) {
            // Needs manual correction: stock was taken for a sale that was not saved.
            log.error("Sale {} failed to save and its stock could not be restored: {}",
                    saleNumber, lines, restoreFailure);
        }
    }

    private static ResponseStatusException saleNotFound() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found");
    }

    private static String generateSaleNumber() {
        return "SALE-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
    }
}
