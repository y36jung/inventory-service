package com.example.erp.common;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

public final class Timestamps {

    private Timestamps() {
    }

    /** PostgreSQL stores microseconds, so drop anything finer. Otherwise responses wouldn't match saved values. */
    public static Instant now() {
        return Instant.now().truncatedTo(ChronoUnit.MICROS);
    }
}
