package com.oncampusdeals.marketplace.media;

import java.time.Clock;
import java.time.Duration;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Every hour: remove uploads that were allowed more than an hour ago but never confirmed. */
@Component
public class PendingMediaCleaner {

    private static final Logger log = LoggerFactory.getLogger(PendingMediaCleaner.class);
    private static final Duration MAX_AGE = Duration.ofHours(1);

    private final MediaService media;
    private final Clock clock;

    public PendingMediaCleaner(MediaService media, Clock clock) {
        this.media = media;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${media.cleanup.interval:PT1H}", initialDelayString = "${media.cleanup.initial-delay:PT5M}")
    public void purge() {
        int removed = media.purgePending(clock.instant().minus(MAX_AGE));
        if (removed > 0) {
            log.info("Removed {} abandoned uploads", removed);
        }
    }
}
