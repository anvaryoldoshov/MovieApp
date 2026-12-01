package com.example.movieapp.configurer;

import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.SubscriptionPlan;
import com.example.movieapp.entities.User;
import com.example.movieapp.entities.UserPlanSubscription;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.SubscriptionPlanRepo;
import com.example.movieapp.repository.UserPlanSubscriptionRepo;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.service.SubscriptionPlanService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Bir nechta tarifga o'tish: eski tizimda bitta umumiy obuna subscriptionBased=true seriallarni
 * ochardi va users.subscription'da saqlanardi. Birinchi ishga tushishda mavjud tariflarga aynan shu
 * seriallar biriktiriladi va faol obunachilar UserPlanSubscription'ga ko'chiriladi — hech kimning
 * kirish huquqi o'zgarmaydi.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PlanMigrationRunner implements ApplicationRunner {

    private final SubscriptionPlanRepo planRepo;
    private final SeriesRepo seriesRepo;
    private final UserRepo userRepo;
    private final UserPlanSubscriptionRepo subscriptionRepo;
    private final SubscriptionPlanService subscriptionPlanService;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        List<SubscriptionPlan> plans = planRepo.findAll();
        boolean fresh = subscriptionRepo.count() == 0
                && plans.stream().noneMatch(p -> p.isAllSeries() || !p.getSeries().isEmpty());
        if (fresh) {
            migrate(plans);
        }
        subscriptionPlanService.syncSubscriptionBasedFlags();
    }

    private void migrate(List<SubscriptionPlan> plans) {
        Set<Series> legacySeries = new HashSet<>(seriesRepo.findAllBySubscriptionBasedTrue());
        for (SubscriptionPlan plan : plans) {
            plan.setSeries(new HashSet<>(legacySeries));
        }
        planRepo.saveAll(plans);

        LocalDate today = LocalDate.now();
        List<User> subscribers = userRepo.findBySubscriptionTrue().stream()
                .filter(u -> u.getSubscriptionEndDate() == null || !today.isAfter(u.getSubscriptionEndDate()))
                .toList();
        if (!subscribers.isEmpty()) {
            SubscriptionPlan target = plans.stream()
                    .sorted(Comparator.comparing(SubscriptionPlan::getId))
                    .filter(p -> p.isActive() && p.getMonthlyPrice() != null)
                    .findFirst()
                    .or(() -> plans.stream().min(Comparator.comparing(SubscriptionPlan::getId)))
                    .orElseGet(() -> planRepo.save(SubscriptionPlan.builder()
                            .name("Premium obuna")
                            .active(false)
                            .series(new HashSet<>(legacySeries))
                            .build()));
            for (User user : subscribers) {
                subscriptionRepo.save(UserPlanSubscription.builder()
                        .user(user)
                        .plan(target)
                        .startDate(user.getSubscriptionStartDate() != null ? user.getSubscriptionStartDate() : today)
                        .endDate(user.getSubscriptionEndDate())
                        .build());
            }
            log.info("Tarif migratsiyasi: {} ta faol obunachi '{}' (id={}) tarifiga ko'chirildi",
                    subscribers.size(), target.getName(), target.getId());
        }
        log.info("Tarif migratsiyasi: {} ta tarifga {} ta umumiy obuna seriali biriktirildi",
                plans.size(), legacySeries.size());
    }
}
