package com.example.movieapp.controller;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotificationLinkTest {

    private static Map<String, String> data(String link) {
        Map<String, String> m = new HashMap<>();
        m.put("link", link);
        return m;
    }

    @Test
    void noLinkKeepsDataUntouched() {
        assertThat(AdminNotificationController.normalizeLink(null)).isNull();
        Map<String, String> d = Map.of("seriesId", "5");
        assertThat(AdminNotificationController.normalizeLink(d)).isSameAs(d);
    }

    @Test
    void blankLinkIsRemoved() {
        assertThat(AdminNotificationController.normalizeLink(data("  "))).doesNotContainKey("link");
    }

    @Test
    void seriesDeepLinkAlsoSetsSeriesIdForOldApps() {
        Map<String, String> r = AdminNotificationController.normalizeLink(data(" tarixiykinolar.uz/s/45 "));
        assertThat(r).containsEntry("link", "https://tarixiykinolar.uz/s/45").containsEntry("seriesId", "45");
    }

    @Test
    void explicitSeriesIdIsNotOverridden() {
        Map<String, String> d = data("https://tarixiykinolar.uz/s/45");
        d.put("seriesId", "7");
        assertThat(AdminNotificationController.normalizeLink(d)).containsEntry("seriesId", "7");
    }

    @Test
    void externalLinkKept() {
        Map<String, String> r = AdminNotificationController.normalizeLink(data("https://t.me/tarixiy_kinolar"));
        assertThat(r).containsEntry("link", "https://t.me/tarixiy_kinolar").doesNotContainKey("seriesId");
        assertThat(AdminNotificationController.normalizeLink(data("https://tarixiykinolar.uz/p/2")))
                .doesNotContainKey("seriesId");
    }

    @Test
    void badLinksRejected() {
        assertThatThrownBy(() -> AdminNotificationController.normalizeLink(data("javascript:alert(1)")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AdminNotificationController.normalizeLink(data("https://a b.uz")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AdminNotificationController.normalizeLink(data("https://x.uz/" + "a".repeat(600))))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
