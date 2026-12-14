package com.oncampusdeals.marketplace.advice;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;

class CircuitBreakerTest {

    private final TestClock clock = new TestClock();
    private final CircuitBreaker breaker = new CircuitBreaker(3, Duration.ofSeconds(30), clock);

    @Test
    void staysOpenForCallsUntilEnoughFailuresInARow() {
        breaker.failed();
        breaker.failed();

        assertThat(breaker.allowsCalls()).isTrue();
    }

    @Test
    void stopsCallsAfterTheLimitAndResumesAfterThePause() {
        breaker.failed();
        breaker.failed();
        breaker.failed();
        assertThat(breaker.allowsCalls()).isFalse();

        clock.advance(Duration.ofSeconds(29));
        assertThat(breaker.allowsCalls()).isFalse();
        clock.advance(Duration.ofSeconds(1));
        assertThat(breaker.allowsCalls()).isTrue();
    }

    @Test
    void aSuccessStartsTheCountAgain() {
        breaker.failed();
        breaker.failed();
        breaker.succeeded();
        breaker.failed();
        breaker.failed();

        assertThat(breaker.allowsCalls()).isTrue();
    }

    @Test
    void oneFailureAfterThePauseClosesItAgainAtOnce() {
        breaker.failed();
        breaker.failed();
        breaker.failed();
        clock.advance(Duration.ofSeconds(30));

        breaker.failed();

        assertThat(breaker.allowsCalls()).isFalse();
    }

    private static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-01-01T10:00:00Z");

        void advance(Duration by) {
            now = now.plus(by);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
