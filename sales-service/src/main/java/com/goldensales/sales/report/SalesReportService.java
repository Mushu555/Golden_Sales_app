package com.goldensales.sales.report;

import com.goldensales.sales.sale.SaleRepository;
import com.goldensales.sales.support.JwtClaims;
import com.goldensales.sales.support.ReportingClock;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class SalesReportService {

    private final SaleRepository saleRepository;
    private final ReportingClock clock;

    public SalesReportService(SaleRepository saleRepository, ReportingClock clock) {
        this.saleRepository = saleRepository;
        this.clock = clock;
    }

    /** Admins see every sale; other users see only the sales they created. */
    @Transactional(readOnly = true)
    public SalesSummaryResponse getSummary(LocalDate from, LocalDate to, Jwt jwt) {
        validateDates(from, to);

        SalesSummaryProjection result = saleRepository.getSalesSummary(
                clock.startOrMin(from),
                clock.endOrMax(to),
                JwtClaims.isAdmin(jwt),
                JwtClaims.userId(jwt));

        return new SalesSummaryResponse(
                result.getTotalSales() == null ? 0 : result.getTotalSales(),
                result.getTotalRevenue(),
                result.getTotalDiscounts(),
                result.getTotalTax());
    }

    @Transactional(readOnly = true)
    public List<DailySalesResponse> getDailySales(LocalDate from, LocalDate to, Jwt jwt) {
        validateDates(from, to);

        return saleRepository.getDailySales(
                        clock.startOrMin(from),
                        clock.endOrMax(to),
                        clock.zone().getId(),
                        JwtClaims.isAdmin(jwt),
                        JwtClaims.userId(jwt))
                .stream()
                .map(row -> new DailySalesResponse(
                        LocalDate.parse(row.getDay()),
                        row.getTotalSales() == null ? 0 : row.getTotalSales(),
                        row.getRevenue()))
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<SalesAuditResponse> getAudit(Pageable pageable) {
        return saleRepository.findSalesAudit(pageable);
    }

    private static void validateDates(LocalDate from, LocalDate to) {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' date cannot be after 'to' date");
        }
    }
}
