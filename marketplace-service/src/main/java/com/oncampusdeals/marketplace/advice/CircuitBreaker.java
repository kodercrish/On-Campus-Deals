package com.oncampusdeals.marketplace.advice;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

/**
 * After a few failures in a row, stop calling for a while, so a down service costs
 * nothing instead of a timeout on every listing. One call is let through after the pause.
 */
public class CircuitBreaker {

    private final int maxFailures;
    private final Duration pause;
    private final Clock clock;

    private int failures;
    private Instant openUntil = Instant.MIN;

    public CircuitBreaker(int maxFailures, Duration pause, Clock clock) {
        this.maxFailures = maxFailures;
        this.pause = pause;
        this.clock = clock;
    }

    public synchronized boolean allowsCalls() {
        return !clock.instant().isBefore(openUntil);
    }

    public synchronized void succeeded() {
        failures = 0;
        openUntil = Instant.MIN;
    }

    public synchronized void failed() {
        failures++;
        if (failures >= maxFailures) {
            openUntil = clock.instant().plus(pause);
            failures = maxFailures - 1;   // after the pause, one more failure closes it again at once
        }
    }
}
