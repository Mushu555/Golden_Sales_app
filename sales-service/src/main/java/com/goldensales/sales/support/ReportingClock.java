package com.goldensales.sales.support;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * Turns calendar dates from the API into instants, in the business's time zone
 * (REPORT_TIME_ZONE, for example Asia/Kolkata), so "today" means the shop's today.
 */
@Component
public class ReportingClock {

    /** Used when a report has no lower bound. */
    public static final Instant MIN = Instant.parse("2000-01-01T00:00:00Z");
    /** Used when a report has no upper bound. */
    public static final Instant MAX = Instant.parse("9999-12-31T00:00:00Z");

    private final ZoneId zone;

    public ReportingClock(@Value("${sales.reporting.time-zone:UTC}") String zone) {
        this.zone = ZoneId.of(zone);
    }

    public ZoneId zone() {
        return zone;
    }

    public Instant startOf(LocalDate date) {
        return date.atStartOfDay(zone).toInstant();
    }

    /** Exclusive end: the start of the following day. */
    public Instant endOf(LocalDate date) {
        return date.plusDays(1).atStartOfDay(zone).toInstant();
    }

    public Instant startOrMin(LocalDate date) {
        return date == null ? MIN : startOf(date);
    }

    public Instant endOrMax(LocalDate date) {
        return date == null ? MAX : endOf(date);
    }
}
