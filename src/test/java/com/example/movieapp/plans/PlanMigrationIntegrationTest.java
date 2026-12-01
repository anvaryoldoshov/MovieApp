package com.example.movieapp.plans;

import com.example.movieapp.configurer.PlanMigrationRunner;
import com.example.movieapp.dto.MySubscriptionDto;
import com.example.movieapp.dto.SeriesDto;
import com.example.movieapp.dto.SubscriptionPlanDto;
import com.example.movieapp.entities.MovieAccess;
import com.example.movieapp.entities.Payment;
import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.SubscriptionPlan;
import com.example.movieapp.entities.User;
import com.example.movieapp.entities.UserPlanSubscription;
import com.example.movieapp.enums.NotificationAudience;
import com.example.movieapp.enums.PaymentProvider;
import com.example.movieapp.enums.PaymentStatus;
import com.example.movieapp.enums.PaymentType;
import com.example.movieapp.exception.SubscriptionPlanInUseException;
import com.example.movieapp.repository.MovieAccessRepository;
import com.example.movieapp.repository.PaymentRepository;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.SubscriptionPlanRepo;
import com.example.movieapp.repository.UserPlanSubscriptionRepo;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.service.HomeService;
import com.example.movieapp.service.MovieAccessService;
import com.example.movieapp.service.NotificationAudienceService;
import com.example.movieapp.service.PaymentService;
import com.example.movieapp.service.SubscriptionPlanService;
import com.example.movieapp.service.UserPlanService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Eski (bitta umumiy obuna) holatdan bir nechta tarifga o'tishni H2 (PostgreSQL rejimi) bazada tekshiradi:
 * migratsiya hech kimning kirishini o'zgartirmasligi, qayta ishga tushganda takrorlanmasligi va yangi oqimlar.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:plans;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=VALUE,USER,YEAR,MONTH,DAY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "DB_USERNAME=sa", "DB_PASSWORD=", "MAIL_USERNAME=test@example.com", "MAIL_PASSWORD=x",
        "BUNNY_LIBRARY_ID=1", "PIXY_API_KEY=x", "BUNNY_API_KEY=x",
        "firebase.credentials.path=/nonexistent.json",
        "logging.level.java=INFO",
        "spring.task.scheduling.enabled=false"
})
class PlanMigrationIntegrationTest {

    @Autowired SeriesRepo seriesRepo;
    @Autowired SubscriptionPlanRepo planRepo;
    @Autowired UserRepo userRepo;
    @Autowired MovieAccessRepository movieAccessRepo;
    @Autowired UserPlanSubscriptionRepo subRepo;
    @Autowired PaymentRepository paymentRepo;
    @Autowired PlanMigrationRunner runner;
    @Autowired MovieAccessService access;
    @Autowired UserPlanService userPlanService;
    @Autowired SubscriptionPlanService planService;
    @Autowired PaymentService paymentService;
    @Autowired HomeService homeService;
    @Autowired NotificationAudienceService audience;
    @Autowired org.springframework.transaction.support.TransactionTemplate tx;

    private final LocalDate today = LocalDate.now();

    private Series series(String title, String status, boolean subscriptionBased, Long monthly) {
        Series s = new Series();
        s.setTitle(title);
        s.setStatus(status);
        s.setSubscriptionBased(subscriptionBased);
        s.setMonthlyPrice(monthly);
        return seriesRepo.save(s);
    }

    private User user(String name, Boolean sub, LocalDate end) {
        return userRepo.save(User.builder().username(name).email(name + "@t.uz")
                .subscription(sub).subscriptionStartDate(Boolean.TRUE.equals(sub) ? today.minusDays(20) : null)
                .subscriptionEndDate(end).build());
    }

    private boolean can(User u, Series s) {
        return access.canUserWatchMovie(u.getId(), s.getId());
    }

    private User fresh(User u) {
        return userRepo.findById(u.getId()).orElseThrow();
    }

    @Test
    void legacyDataMigratesWithoutLosingAccessAndNewFlowsWork() throws Exception {
        Series s1 = series("Obuna serial 1", "PUBLISHED", true, null);
        Series s2 = series("Obuna serial 2", "PUBLISHED", true, 20000L);
        Series s3 = series("Alohida serial", "PUBLISHED", false, 10000L);
        Series s4 = series("Yashirin serial", "DRAFT", false, null);
        SubscriptionPlan legacy = planRepo.save(SubscriptionPlan.builder().name("Premium obuna")
                .monthlyPrice(50000L).quarterlyPrice(130000L).active(true).build());

        User a = user("a", true, today.plusDays(10));
        User b = user("b", true, null);
        User c = user("c", true, today.minusDays(1));
        User d = user("d", null, null);
        User e = user("e", false, null);
        MovieAccess da = new MovieAccess();
        da.setUser(d);
        da.setMovie(s3);
        da.setPaid(true);
        da.setAccessEndDate(today.plusDays(20));
        movieAccessRepo.save(da);

        // 1. Deploy: migratsiya
        runner.run(null);

        SubscriptionPlan migrated = planRepo.findById(legacy.getId()).orElseThrow();
        assertThat(migrated.getSeries()).extracting(Series::getId).containsExactlyInAnyOrder(s1.getId(), s2.getId());
        assertThat(migrated.isAllSeries()).isFalse();

        assertThat(subRepo.findByUser_IdAndPlan_Id(a.getId(), legacy.getId())).get()
                .extracting(UserPlanSubscription::getEndDate).isEqualTo(today.plusDays(10));
        assertThat(subRepo.findByUser_IdAndPlan_Id(b.getId(), legacy.getId())).get()
                .extracting(UserPlanSubscription::getEndDate).isNull();
        assertThat(subRepo.findByUser_IdAndPlan_Id(c.getId(), legacy.getId())).isEmpty();

        // 2. Hech kimning kirishi o'zgarmadi
        assertThat(can(a, s1)).isTrue();
        assertThat(can(a, s2)).isTrue();
        assertThat(can(a, s3)).isFalse();
        assertThat(can(b, s1)).isTrue();
        assertThat(can(c, s1)).isFalse();
        assertThat(can(d, s3)).isTrue();
        assertThat(can(d, s1)).isFalse();
        assertThat(can(e, s1)).isFalse();
        assertThat(seriesRepo.findById(s1.getId()).orElseThrow().getSubscriptionBased()).isTrue();
        assertThat(seriesRepo.findById(s3.getId()).orElseThrow().getSubscriptionBased()).isFalse();

        // 3. Server qayta ishga tushsa migratsiya takrorlanmaydi
        long subsBefore = subRepo.count();
        runner.run(null);
        runner.run(null);
        assertThat(subRepo.count()).isEqualTo(subsBefore);
        assertThat(planRepo.findById(legacy.getId()).orElseThrow().getSeries()).hasSize(2);

        // 4. Profil (eski ilova ham o'qiydigan maydonlar)
        MySubscriptionDto my = access.getMySubscription(a.getId());
        assertThat(my.isActive()).isTrue();
        assertThat(my.getEndDate()).isEqualTo(today.plusDays(10));
        assertThat(my.getPlans()).hasSize(1);

        // 5. Uzaytirish: qolgan kunlar ustiga; muddatsiz obuna qisqarmaydi; tugagani bugundan
        userPlanService.extend(fresh(a), migrated, 30);
        assertThat(subRepo.findByUser_IdAndPlan_Id(a.getId(), legacy.getId()).orElseThrow().getEndDate())
                .isEqualTo(today.plusDays(40));
        userPlanService.extend(fresh(b), migrated, 30);
        assertThat(subRepo.findByUser_IdAndPlan_Id(b.getId(), legacy.getId()).orElseThrow().getEndDate()).isNull();
        userPlanService.extend(fresh(c), migrated, 30);
        assertThat(subRepo.findByUser_IdAndPlan_Id(c.getId(), legacy.getId()).orElseThrow().getEndDate())
                .isEqualTo(today.plusDays(30));
        assertThat(can(c, s1)).isTrue();

        // 6. Yangi tarif faqat o'z seriallarini ochadi
        SubscriptionPlanDto qDto = new SubscriptionPlanDto();
        qDto.setName("Alohida to'plam");
        qDto.setMonthlyPrice(15000L);
        qDto.setActive(true);
        qDto.setSeriesIds(List.of(s3.getId()));
        Long qId = planService.create(qDto).getId();
        SubscriptionPlan q = planRepo.findById(qId).orElseThrow();
        assertThat(seriesRepo.findById(s3.getId()).orElseThrow().getSubscriptionBased()).isTrue();
        assertThat(planService.activePlansCovering(s3.getId())).extracting("id").containsExactly(qId);
        assertThat(planService.activePlansCovering(s1.getId())).extracting("id").containsExactly(legacy.getId());

        userPlanService.extend(fresh(e), q, 30);
        assertThat(can(e, s3)).isTrue();
        assertThat(can(e, s1)).isFalse();

        // 7. Admin bitta tarifni bekor qiladi, boshqasining sanasi o'zgarmaydi
        userPlanService.extend(fresh(a), q, 30);
        Map<Long, Integer> keepLegacyOnly = new HashMap<>();
        keepLegacyOnly.put(legacy.getId(), null);
        access.updateUserAccessWithSubscription(a.getId(), new HashMap<>(), keepLegacyOnly, null, null, Map.of(), "admin");
        assertThat(subRepo.findByUser_IdAndPlan_Id(a.getId(), qId)).isEmpty();
        assertThat(subRepo.findByUser_IdAndPlan_Id(a.getId(), legacy.getId()).orElseThrow().getEndDate())
                .isEqualTo(today.plusDays(40));

        // 8. Admin oddiy saqlashi (plan maydonisiz) tariflarga tegmaydi
        access.updateUserAccessWithSubscription(d.getId(), Map.of(s3.getId(), 0), null, null, null, Map.of(), "admin");
        assertThat(can(d, s3)).isTrue();
        access.updateUserAccessWithSubscription(c.getId(), new HashMap<>(), null, null, null, Map.of(), "admin");
        assertThat(can(c, s1)).isTrue();

        // 9. Sotib olingan tarifni o'chirib bo'lmaydi, bo'shini bo'ladi
        assertThatThrownBy(() -> planService.delete(legacy.getId())).isInstanceOf(SubscriptionPlanInUseException.class);
        SubscriptionPlanDto emptyDto = new SubscriptionPlanDto();
        emptyDto.setName("Bo'sh");
        emptyDto.setMonthlyPrice(1000L);
        Long emptyId = planService.create(emptyDto).getId();
        planService.delete(emptyId);
        assertThat(planRepo.findById(emptyId)).isEmpty();

        // 10. Sotuvdan olingan tarifning obunachilari kirishni yo'qotmaydi
        SubscriptionPlanDto offDto = new SubscriptionPlanDto();
        offDto.setName(migrated.getName());
        offDto.setMonthlyPrice(50000L);
        offDto.setActive(false);
        offDto.setSeriesIds(List.of(s1.getId(), s2.getId()));
        planService.update(legacy.getId(), offDto);
        assertThat(can(a, s1)).isTrue();
        assertThat(planService.activeViews()).extracting("id").doesNotContain(legacy.getId());
        offDto.setActive(true);
        planService.update(legacy.getId(), offDto);

        // 11. "Hamma serial" tarifi yashirin serialni bosh sahifada ko'rsatmaydi
        SubscriptionPlan all = planRepo.save(SubscriptionPlan.builder().name("Hammasi").monthlyPrice(90000L)
                .allSeries(true).active(true).build());
        User f = user("f", false, null);
        userPlanService.extend(f, all, 30);
        assertThat(can(f, s1)).isTrue();
        assertThat(can(f, s3)).isTrue();
        List<SeriesDto> home = tx.execute(st -> homeService.getHomeData(f.getId()).getSeries());
        assertThat(home).extracting(SeriesDto::getId).doesNotContain(s4.getId());
        assertThat(home).filteredOn(x -> x.getId().equals(s3.getId())).allMatch(SeriesDto::isHasAccess);
        List<SeriesDto> homeE = tx.execute(st -> homeService.getHomeData(e.getId()).getSeries());
        assertThat(homeE).filteredOn(x -> x.getId().equals(s1.getId())).noneMatch(SeriesDto::isHasAccess);

        // 12. Deploy'dan oldin boshlangan, tarifi yozilmagan obuna to'lovi ham kirish beradi
        User g = user("g", false, null);
        Payment oldPayment = paymentRepo.save(Payment.builder().user(g).amount(5000000L)
                .status(PaymentStatus.PENDING).provider(PaymentProvider.PIXY)
                .paymentType(PaymentType.SUBSCRIPTION).subscriptionDays(30).build());
        paymentService.activateAccess(oldPayment);
        assertThat(paymentRepo.findById(oldPayment.getId()).orElseThrow().getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(can(g, s1)).isTrue();

        // 13. Bildirishnoma auditoriyasi tarif obunachilarini topadi
        Set<Long> s1Active = audience.resolveUserIds(List.of(s1.getId()), NotificationAudience.ACTIVE);
        assertThat(s1Active).contains(a.getId(), b.getId(), c.getId(), f.getId(), g.getId())
                .doesNotContain(e.getId(), d.getId());

        // 14. Eski admin "obunani bekor qilish" so'rovi barcha tariflarni olib tashlaydi
        access.updateUserAccessWithSubscription(a.getId(), new HashMap<>(), null, false, null, Map.of(), "admin");
        assertThat(can(a, s1)).isFalse();
        assertThat(fresh(a).getSubscription()).isFalse();
    }
}
