package com.example.movieapp.service;

import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.SubscriptionPlan;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class SubscriptionPlanCoverageTest {

    private static Series series(long id) {
        Series s = new Series();
        s.setId(id);
        return s;
    }

    @Test
    void planCoversOnlyItsOwnSeries() {
        SubscriptionPlan plan = SubscriptionPlan.builder().id(1L).name("A")
                .series(new HashSet<>(Set.of(series(1), series(2)))).build();
        assertThat(plan.covers(1L)).isTrue();
        assertThat(plan.covers(2L)).isTrue();
        assertThat(plan.covers(3L)).isFalse();
    }

    @Test
    void allSeriesPlanCoversEverything() {
        SubscriptionPlan plan = SubscriptionPlan.builder().id(2L).name("Hammasi").allSeries(true).build();
        assertThat(plan.covers(999L)).isTrue();
    }
}
