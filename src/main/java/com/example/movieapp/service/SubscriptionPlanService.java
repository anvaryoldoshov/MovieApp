package com.example.movieapp.service;

import com.example.movieapp.dto.SubscriptionPlanDto;
import com.example.movieapp.dto.SubscriptionPlanView;
import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.SubscriptionPlan;
import com.example.movieapp.exception.SubscriptionPlanInUseException;
import com.example.movieapp.exception.SubscriptionPlanNotFoundException;
import com.example.movieapp.repository.PaymentRepository;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.SubscriptionPlanRepo;
import com.example.movieapp.repository.UserPlanSubscriptionRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class SubscriptionPlanService {

    private static final int COVER_COUNT = 4;

    private static final Comparator<SubscriptionPlan> PLAN_ORDER = Comparator
            .comparing((SubscriptionPlan p) -> p.getSortOrder() == null ? Integer.MAX_VALUE : p.getSortOrder())
            .thenComparing(SubscriptionPlan::getId);

    private static final Comparator<Series> SERIES_ORDER = Comparator
            .comparing((Series s) -> s.getSortOrder() == null ? Integer.MAX_VALUE : s.getSortOrder())
            .thenComparing(Series::getId);

    private final SubscriptionPlanRepo subscriptionPlanRepo;
    private final SeriesRepo seriesRepo;
    private final UserPlanSubscriptionRepo userPlanSubscriptionRepo;
    private final PaymentRepository paymentRepository;

    /** Ilovada sotuvda turgan tariflar. */
    @Transactional(readOnly = true)
    public List<SubscriptionPlan> findAllActive() {
        return subscriptionPlanRepo.findByActiveTrue().stream().sorted(PLAN_ORDER).toList();
    }

    @Transactional(readOnly = true)
    public List<SubscriptionPlanView> activeViews() {
        List<Series> allSeries = visibleSeries();
        return findAllActive().stream().map(p -> toView(p, allSeries, false)).toList();
    }

    /** Admin uchun: faol va nofaol barcha tariflar, obunachilar soni bilan. */
    @Transactional(readOnly = true)
    public List<SubscriptionPlanView> adminViews() {
        List<Series> allSeries = seriesRepo.findAllByOrderBySortOrderAscIdAsc();
        return subscriptionPlanRepo.findAll().stream().sorted(PLAN_ORDER)
                .map(p -> toView(p, allSeries, true)).toList();
    }

    public SubscriptionPlan findById(Long id) {
        return subscriptionPlanRepo.findById(id)
                .orElseThrow(SubscriptionPlanNotFoundException::new);
    }

    @Transactional(readOnly = true)
    public SubscriptionPlanView view(Long id) {
        return toView(findById(id), visibleSeries(), false);
    }

    /** Tarifga kiradigan, ilovada ko'rinadigan seriallar. */
    @Transactional(readOnly = true)
    public List<Series> planSeries(Long planId) {
        return seriesOf(findById(planId), visibleSeries());
    }

    /** Berilgan serial kiradigan sotuvdagi tariflar. */
    @Transactional(readOnly = true)
    public List<SubscriptionPlanView> activePlansCovering(Long seriesId) {
        List<Series> allSeries = visibleSeries();
        return findAllActive().stream()
                .filter(p -> p.covers(seriesId))
                .map(p -> toView(p, allSeries, false))
                .toList();
    }

    @Transactional
    public SubscriptionPlanView create(SubscriptionPlanDto dto) {
        SubscriptionPlan plan = new SubscriptionPlan();
        apply(plan, dto);
        SubscriptionPlan saved = subscriptionPlanRepo.save(plan);
        syncSubscriptionBasedFlags();
        return toView(saved, seriesRepo.findAllByOrderBySortOrderAscIdAsc(), true);
    }

    @Transactional
    public SubscriptionPlanView update(Long id, SubscriptionPlanDto dto) {
        SubscriptionPlan plan = findById(id);
        apply(plan, dto);
        SubscriptionPlan saved = subscriptionPlanRepo.save(plan);
        syncSubscriptionBasedFlags();
        return toView(saved, seriesRepo.findAllByOrderBySortOrderAscIdAsc(), true);
    }

    @Transactional
    public void delete(Long id) {
        SubscriptionPlan plan = findById(id);
        if (userPlanSubscriptionRepo.existsByPlan_Id(id) || paymentRepository.existsBySubscriptionPlan_Id(id)) {
            throw new SubscriptionPlanInUseException();
        }
        subscriptionPlanRepo.delete(plan);
        syncSubscriptionBasedFlags();
    }

    /** Serial o'chirilishidan oldin uni barcha tariflar tarkibidan chiqaradi. */
    @Transactional
    public void removeSeriesFromPlans(Long seriesId) {
        for (SubscriptionPlan plan : subscriptionPlanRepo.findAll()) {
            if (plan.getSeries().removeIf(s -> s.getId().equals(seriesId))) {
                subscriptionPlanRepo.save(plan);
            }
        }
    }

    /**
     * Series.subscriptionBased endi admin tomonidan qo'yilmaydi: serial biror faol tarifga kirsa true.
     * Eski ilova versiyalari shu belgiga qarab tarifni taklif qiladi.
     */
    @Transactional
    public void syncSubscriptionBasedFlags() {
        List<SubscriptionPlan> active = subscriptionPlanRepo.findByActiveTrue();
        List<Series> all = seriesRepo.findAll();
        List<Series> changed = all.stream().filter(s -> {
            boolean inPlan = active.stream().anyMatch(p -> p.covers(s.getId()));
            if (Objects.equals(s.getSubscriptionBased(), inPlan)) return false;
            s.setSubscriptionBased(inPlan);
            return true;
        }).toList();
        if (!changed.isEmpty()) {
            seriesRepo.saveAll(changed);
            log.info("subscriptionBased belgisi {} ta serialda yangilandi", changed.size());
        }
    }

    private void apply(SubscriptionPlan plan, SubscriptionPlanDto dto) {
        plan.setName(dto.getName());
        plan.setDescription(dto.getDescription());
        plan.setMonthlyPrice(dto.getMonthlyPrice());
        plan.setQuarterlyPrice(dto.getQuarterlyPrice());
        plan.setActive(dto.isActive());
        plan.setAllSeries(dto.isAllSeries());
        plan.setSortOrder(dto.getSortOrder());
        if (dto.getSeriesIds() != null) {
            plan.setSeries(new HashSet<>(seriesRepo.findAllById(dto.getSeriesIds())));
        }
    }

    private List<Series> visibleSeries() {
        return seriesRepo.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(s -> SeriesService.VISIBLE_STATUSES.contains(s.getStatus()))
                .toList();
    }

    private List<Series> seriesOf(SubscriptionPlan plan, List<Series> pool) {
        if (plan.isAllSeries()) return pool;
        return plan.getSeries().stream()
                .filter(s -> pool.stream().anyMatch(x -> x.getId().equals(s.getId())))
                .sorted(SERIES_ORDER)
                .toList();
    }

    private SubscriptionPlanView toView(SubscriptionPlan plan, List<Series> pool, boolean admin) {
        List<Series> series = seriesOf(plan, pool);
        return SubscriptionPlanView.builder()
                .id(plan.getId())
                .name(plan.getName())
                .description(plan.getDescription())
                .monthlyPrice(plan.getMonthlyPrice())
                .quarterlyPrice(plan.getQuarterlyPrice())
                .active(plan.isActive())
                .allSeries(plan.isAllSeries())
                .sortOrder(plan.getSortOrder())
                .seriesCount(series.size())
                .seriesIds(admin
                        ? plan.getSeries().stream().map(Series::getId).sorted().toList()
                        : series.stream().map(Series::getId).toList())
                .covers(series.stream().map(Series::getImagePath).filter(Objects::nonNull)
                        .limit(COVER_COUNT).toList())
                .activeSubscribers(admin ? userPlanSubscriptionRepo.countActiveByPlanId(plan.getId()) : null)
                .build();
    }
}
