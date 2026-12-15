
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
import java.util.List;

@Service
public class RefundService {

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final SaleRepository saleRepository;

    public RefundService(
            RefundRepository refundRepository,
            PaymentRepository paymentRepository,
            SaleRepository saleRepository) {
        this.refundRepository = refundRepository;
        this.paymentRepository = paymentRepository;
        this.saleRepository = saleRepository;
    }

    @Transactional
    public RefundResponse recordRefund(
            Long paymentId,
            RecordRefundRequest request,
            Jwt jwt) {

        JwtClaims.requireAdmin(jwt, "Only admins can record refunds");

        Payment payment = paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Payment not found"));

        Sale sale = saleRepository.findById(payment.getSaleId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Sale not found"));

        if (!Sale.COMPLETED.equals(sale.getStatus())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Refunds can only be recorded against completed sales");
        }

        BigDecimal amount = PaymentService.toMoney(request.amount(), "Refund amount");

        BigDecimal alreadyRefunded =
                refundRepository.getTotalRefundedForPayment(paymentId);

        BigDecimal refundable =
                payment.getAmount().subtract(alreadyRefunded);

        if (refundable.signum() <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "This payment has already been fully refunded");
        }

        if (amount.compareTo(refundable) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Refund exceeds the refundable balance of " + refundable);
        }

        Long refundedBy = JwtClaims.userId(jwt);

        Refund refund = new Refund(
                payment.getId(),
                payment.getSaleId(),
                payment.getCustomerId(),
                amount,
                PaymentService.blankToNull(request.reference()),
                refundedBy);

        return RefundResponse.from(refundRepository.save(refund));
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> getCustomerRefunds(Long customerId, Jwt jwt) {
        JwtClaims.requireAdmin(jwt, "Only admins can view refunds");

        return refundRepository.findByCustomerIdOrderByCreatedAtDesc(customerId).stream()
                .map(RefundResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<RefundResponse> getRefundsByPayment(Long paymentId, Jwt jwt) {
        JwtClaims.requireAdmin(jwt, "Only admins can view refunds");

        if (!paymentRepository.existsById(paymentId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found");
        }

        return refundRepository.findByPaymentIdOrderByCreatedAtDesc(paymentId).stream()
                .map(RefundResponse::from)
                .toList();
    }
}
