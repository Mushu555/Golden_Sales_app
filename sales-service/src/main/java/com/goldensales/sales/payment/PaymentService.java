package com.goldensales.sales.payment;

import com.goldensales.sales.sale.Sale;
import com.goldensales.sales.sale.SaleRepository;
import com.goldensales.sales.support.JwtClaims;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Set;

@Service
public class PaymentService {

    private static final Set<String> PAYMENT_METHODS = Set.of("CASH", "CARD", "UPI", "BANK_TRANSFER", "OTHER");

    private final PaymentRepository paymentRepository;
    private final SaleRepository saleRepository;
    private final RefundRepository refundRepository;

    public PaymentService(
            PaymentRepository paymentRepository,
            SaleRepository saleRepository,
            RefundRepository refundRepository) {
        this.paymentRepository = paymentRepository;
        this.saleRepository = saleRepository;
        this.refundRepository = refundRepository;
    }

    /**
     * Owners can take payments on any sale; salespeople only on sales they made.
     */
    @Transactional
    public PaymentResponse recordPayment(Long saleId, RecordPaymentRequest request, Jwt jwt) {
        Long userId = JwtClaims.userId(jwt);

        // Locking the sale serialises concurrent payments, so they cannot overpay it.
        Sale sale = saleRepository.findByIdForUpdate(saleId)
                .filter(found -> JwtClaims.isAdmin(jwt) || found.getCreatedBy().equals(userId))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found"));

        return PaymentResponse.from(
                record(sale, request.amount(), request.paymentMethod(), request.reference(), userId));
    }

    /**
     * Validates and saves a payment against a sale the caller has already loaded
     * (and locked). Also used for the amount paid when a sale is created.
     */
    @Transactional
    public Payment record(Sale sale, BigDecimal requestedAmount, String paymentMethod, String reference, Long userId) {
        if (!Sale.COMPLETED.equals(sale.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Payments cannot be recorded against a cancelled sale");
        }

        BigDecimal amount = toMoney(requestedAmount, "Payment amount");

        String method = paymentMethod.trim().toUpperCase(Locale.ROOT);
        if (!PAYMENT_METHODS.contains(method)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Payment method must be CASH, CARD, UPI, BANK_TRANSFER, or OTHER");
        }

        BigDecimal outstanding = sale.getTotalAmount().subtract(netPaidForSale(sale.getId()));

        if (outstanding.signum() <= 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This sale has no outstanding balance");
        }
        if (amount.compareTo(outstanding) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Payment exceeds the outstanding balance of " + outstanding);
        }

        return paymentRepository.save(new Payment(
                sale.getId(), sale.getCustomerId(), amount, method, blankToNull(reference), userId));
    }

    /** Payments minus refunds for one sale. Zero for a sale that has no id yet. */
    @Transactional(readOnly = true)
    public BigDecimal netPaidForSale(Long saleId) {
        if (saleId == null) {
            return BigDecimal.ZERO;
        }
        return paymentRepository.getTotalPaidForSale(saleId)
                .subtract(refundRepository.getTotalRefundedForSale(saleId));
    }

    /** Payments minus refunds for many sales at once (sale id to amount). */
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> netPaidForSales(Collection<Long> saleIds) {
        if (saleIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, BigDecimal> totals = new HashMap<>();
        paymentRepository.sumBySaleIds(saleIds)
                .forEach(row -> totals.merge(row.getSaleId(), row.getTotal(), BigDecimal::add));
        refundRepository.sumBySaleIds(saleIds)
                .forEach(row -> totals.merge(row.getSaleId(), row.getTotal().negate(), BigDecimal::add));
        return totals;
    }

    @Transactional(readOnly = true)
    public List<PaymentResponse> getCustomerPayments(Long customerId, Jwt jwt) {
        JwtClaims.requireAdmin(jwt, "Only admins can view customer payments");

        return paymentRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    /** Owners see payments on any sale; salespeople only on sales they made. */
    @Transactional(readOnly = true)
    public List<PaymentResponse> getSalePayments(Long saleId, Jwt jwt) {
        boolean visible = JwtClaims.isAdmin(jwt)
                ? saleRepository.existsById(saleId)
                : saleRepository.findByIdAndCreatedBy(saleId, JwtClaims.userId(jwt)).isPresent();

        if (!visible) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Sale not found");
        }

        return paymentRepository.findBySaleIdOrderByCreatedAtDesc(saleId).stream()
                .map(PaymentResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public CustomerDebtResponse getCustomerDebt(Long customerId, Jwt jwt) {
        JwtClaims.requireAdmin(jwt, "Only admins can view customer debt");

        BigDecimal totalSales = saleRepository.getCompletedSalesTotalForCustomer(customerId);
        BigDecimal netPaid = paymentRepository.getTotalPaidForCustomer(customerId)
                .subtract(refundRepository.getTotalRefundedForCustomer(customerId));

        return new CustomerDebtResponse(customerId, totalSales, netPaid, totalSales.subtract(netPaid));
    }

    @Transactional(readOnly = true)
    public List<CustomerDebtResponse> getCustomersWithOutstandingDebt(Jwt jwt) {
        JwtClaims.requireAdmin(jwt, "Only admins can view customer debt");

        return paymentRepository.findCustomersWithOutstandingDebt().stream()
                .map(row -> new CustomerDebtResponse(
                        row.getCustomerId(),
                        row.getTotalSales(),
                        row.getTotalPaid(),
                        row.getOutstandingDebt()))
                .toList();
    }

    static BigDecimal toMoney(BigDecimal value, String label) {
        try {
            return value.setScale(2, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, label + " must have at most two decimal places");
        }
    }

    static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
