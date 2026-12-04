package com.oncampusdeals.marketplace.media;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.oncampusdeals.marketplace.common.ApiException;

class MediaPolicyTest {

    private static final long MB = 1024 * 1024;

    private final ImagePolicy image = new ImagePolicy();
    private final VideoPolicy video = new VideoPolicy();

    @Test
    void imagesUpTo5MbInCommonFormatsAreAllowed() {
        assertThatCode(() -> image.validate("image/jpeg", 5 * MB)).doesNotThrowAnyException();
        assertThatCode(() -> image.validate("image/png", 1)).doesNotThrowAnyException();
        assertThatCode(() -> image.validate("image/webp", 100)).doesNotThrowAnyException();
        assertThat(image.maxPerListing()).isEqualTo(5);
    }

    @Test
    void imageTooBigOrOfAnotherTypeIsRefused() {
        assertInvalid(() -> image.validate("image/jpeg", 5 * MB + 1));
        assertInvalid(() -> image.validate("image/gif", 1000));
        assertInvalid(() -> image.validate("video/mp4", 1000));
        assertInvalid(() -> image.validate("application/pdf", 1000));
    }

    @Test
    void videosUpTo50MbAreAllowedOnePerListing() {
        assertThatCode(() -> video.validate("video/mp4", 50 * MB)).doesNotThrowAnyException();
        assertThatCode(() -> video.validate("video/webm", 10 * MB)).doesNotThrowAnyException();
        assertThat(video.maxPerListing()).isEqualTo(1);
    }

    @Test
    void videoTooBigOrOfAnotherTypeIsRefused() {
        assertInvalid(() -> video.validate("video/mp4", 50 * MB + 1));
        assertInvalid(() -> video.validate("video/quicktime", 1000));
        assertInvalid(() -> video.validate("image/png", 1000));
    }

    @Test
    void emptyFilesAreRefused() {
        assertInvalid(() -> image.validate("image/png", 0));
        assertInvalid(() -> video.validate("video/mp4", -5));
    }

    @Test
    void registryFindsThePolicyForEachType() {
        MediaPolicyRegistry registry = new MediaPolicyRegistry(List.of(image, video));

        assertThat(registry.get(MediaType.IMAGE)).isSameAs(image);
        assertThat(registry.get(MediaType.VIDEO)).isSameAs(video);
    }

    private static void assertInvalid(Runnable action) {
        assertThatThrownBy(action::run)
                .isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getCode()).isEqualTo("INVALID_MEDIA"));
    }
}
