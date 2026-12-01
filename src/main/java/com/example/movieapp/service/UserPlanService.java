package com.example.movieapp.service;

import com.example.movieapp.entities.SubscriptionPlan;
import com.example.movieapp.entities.User;
import com.example.movieapp.entities.UserPlanSubscription;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.UserPlanSubscriptionRepo;
import com.example.movieapp.repository.UserRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/** Foydalanuvchining tarif obunalari: kirish huquqi, uzaytirish va admin tomonidan boshqarish. */
@Slf4j
@Service
@RequiredArgsConstructor
public class UserPlanService {

    private final UserPlanSubscriptionRepo repo;
    private final UserRepo userRepo;
    private final SeriesRepo seriesRepo;

    public List<UserPlanSubscription> activeSubscriptions(Long userId) {
        return repo.findActive(userId, LocalDate.now());
    }

    public boolean hasPlanAccess(Long userId, Long seriesId) {
        return activeSubscriptions(userId).stream().anyMatch(s -> s.getPlan().covers(seriesId));
    }

    /** Faol tariflar orqali ochiq bo'lgan seriallar. */
    public Set<Long> coveredSeriesIds(Long userId) {
        List<UserPlanSubscription> active = activeSubscriptions(userId);
        Set<Long> ids = new HashSet<>();
        if (active.isEmpty()) return ids;
        if (active.stream().anyMatch(s -> s.getPlan().isAllSeries())) {
            seriesRepo.findAll().forEach(s -> ids.add(s.getId()));
            return ids;
        }
        active.forEach(s -> s.getPlan().getSeries().forEach(x -> ids.add(x.getId())));
        return ids;
    }

    /**
     * To'lovdan so'ng: muddati tugamagan bo'lsa yangi kunlar qolgan kunlar ustiga qo'shiladi.
     * Muddatsiz (endDate = null) obuna qisqartirilmaydi.
     */
    @Transactional
    public UserPlanSubscription extend(User user, SubscriptionPlan plan, int days) {
        LocalDate today = LocalDate.now();
        UserPlanSubscription sub = repo.findByUser_IdAndPlan_Id(user.getId(), plan.getId())
                .orElseGet(() -> UserPlanSubscription.builder().user(user).plan(plan).build());
        boolean existing = sub.getId() != null;
        if (existing && sub.getEndDate() == null) {
            log.info("Tarif obunasi muddatsiz, uzaytirish shart emas: user={}, plan={}", user.getId(), plan.getId());
            return sub;
        }
        boolean running = existing && !today.isAfter(sub.getEndDate());
        if (!running) {
            sub.setStartDate(today);
        }
        sub.setEndDate((running ? sub.getEndDate() : today).plusDays(days));
        sub.setReminderSent(false);
        UserPlanSubscription saved = repo.save(sub);
        refreshSummary(user);
        log.info("Tarif obunasi uzaytirildi: user={}, plan={}, tugash={}", user.getId(), plan.getId(), saved.getEndDate());
        return saved;
    }

    /**
     * Admin: planId -> kunlar (bugundan boshlab); qiymat null bo'lsa mavjud obuna o'zgarishsiz qoladi.
     * Ro'yxatda bo'lmagan (yoki kunlari 0) tarif obunalari o'chiriladi.
     * Qaytaradi: yangi ochilgan yoki muddati o'zgargan obunalar (bildirishnoma uchun).
     */
    @Transactional
    public List<UserPlanSubscription> setByAdmin(User user, Map<Long, Integer> planDays, Map<Long, SubscriptionPlan> plans) {
        LocalDate today = LocalDate.now();
        List<UserPlanSubscription> existing = repo.findByUser_Id(user.getId());
        List<UserPlanSubscription> changed = new java.util.ArrayList<>();

        for (UserPlanSubscription sub : existing) {
            Long planId = sub.getPlan().getId();
            Integer days = planDays.get(planId);
            if (!planDays.containsKey(planId) || (days != null && days <= 0)) {
                repo.delete(sub);
            }
        }
        for (Map.Entry<Long, Integer> e : planDays.entrySet()) {
            if (e.getValue() == null || e.getValue() <= 0) continue;
            SubscriptionPlan plan = plans.get(e.getKey());
            if (plan == null) continue;
            LocalDate end = today.plusDays(e.getValue());
            UserPlanSubscription sub = existing.stream()
                    .filter(s -> s.getPlan().getId().equals(plan.getId()))
                    .findFirst()
                    .orElseGet(() -> UserPlanSubscription.builder().user(user).plan(plan).startDate(today).build());
            if (Objects.equals(sub.getEndDate(), end)) continue;
            sub.setEndDate(end);
            sub.setReminderSent(false);
            changed.add(repo.save(sub));
        }
        repo.flush();
        refreshSummary(user);
        return changed;
    }

    /**
     * users.subscription / subscription_end_date — admin ro'yxati va eski ilova versiyalari uchun
     * umumiy holat: biror tarif faol bo'lsa true, tugash sanasi eng kechi.
     */
    @Transactional
    public void refreshSummary(User user) {
        LocalDate today = LocalDate.now();
        List<UserPlanSubscription> active = repo.findActive(user.getId(), today);
        if (active.isEmpty()) {
            user.setSubscription(false);
            user.setSubscriptionStartDate(null);
            user.setSubscriptionEndDate(null);
        } else {
            user.setSubscription(true);
            user.setSubscriptionStartDate(active.stream().map(UserPlanSubscription::getStartDate)
                    .filter(Objects::nonNull).min(Comparator.naturalOrder()).orElse(today));
            user.setSubscriptionEndDate(active.stream().anyMatch(s -> s.getEndDate() == null) ? null
                    : active.stream().map(UserPlanSubscription::getEndDate).max(Comparator.naturalOrder()).orElse(null));
        }
        userRepo.save(user);
    }
}
