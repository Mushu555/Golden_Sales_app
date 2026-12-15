package com.goldensales.sales.payment;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
public class RefundController {

    private final RefundService refundService;

    public RefundController(RefundService refundService) {
        this.refundService = refundService;
    }

    @PostMapping("/payments/{paymentId}/refunds")
    @ResponseStatus(HttpStatus.CREATED)
    public RefundResponse recordRefund(
            @PathVariable Long paymentId,
            @Valid @RequestBody RecordRefundRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return refundService.recordRefund(paymentId, request, jwt);
    }

    @GetMapping("/payments/{paymentId}/refunds")
    public List<RefundResponse> getRefunds(@PathVariable Long paymentId, @AuthenticationPrincipal Jwt jwt) {
        return refundService.getRefundsByPayment(paymentId, jwt);
    }

    @GetMapping("/customers/{customerId}/refunds")
    public List<RefundResponse> getCustomerRefunds(
            @PathVariable Long customerId, @AuthenticationPrincipal Jwt jwt) {
        return refundService.getCustomerRefunds(customerId, jwt);
    }
}
