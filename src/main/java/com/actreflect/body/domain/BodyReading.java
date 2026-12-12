package com.actreflect.body.domain;

import java.time.LocalDate;

public record BodyReading(
        String id,
        MetricKind kind,
        long valueMilli,
        LocalDate measuredOn,
        String note) {
}
