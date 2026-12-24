package com.example.movieapp.wallet;

import com.example.movieapp.dto.payment.CreatePaymentOrderRequest;
import com.example.movieapp.dto.payment.CreatePaymentOrderResponse;
import com.example.movieapp.dto.wallet.WalletTopupResponse;
import com.example.movieapp.entities.Payment;
import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.User;
import com.example.movieapp.enums.PaymentProvider;
import com.example.movieapp.enums.PaymentStatus;
import com.example.movieapp.enums.WalletTransactionType;
import com.example.movieapp.exception.WalletException;
import com.example.movieapp.repository.PaymentRepository;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.repository.WalletTransactionRepo;
import com.example.movieapp.service.AccountMergeService;
import com.example.movieapp.service.MovieAccessService;
import com.example.movieapp.service.PaymentService;
import com.example.movieapp.service.WalletService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:wallet;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;NON_KEYWORDS=VALUE,USER,YEAR,MONTH,DAY",
        "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "DB_USERNAME=sa", "DB_PASSWORD=", "MAIL_USERNAME=test@example.com", "MAIL_PASSWORD=x",
        "BUNNY_LIBRARY_ID=1", "PIXY_API_KEY=", "BUNNY_API_KEY=x",
        "pixy.api-key=",
        "firebase.credentials.path=/nonexistent.json",
        "logging.level.java=INFO",
        "spring.task.scheduling.enabled=false"
})
class WalletIntegrationTest {

    @Autowired PaymentService paymentService;
    @Autowired WalletService walletService;
    @Autowired MovieAccessService access;
    @Autowired AccountMergeService mergeService;
    @Autowired PaymentRepository paymentRepo;
    @Autowired WalletTransactionRepo txRepo;
    @Autowired SeriesRepo seriesRepo;
    @Autowired UserRepo userRepo;

    private User user(String name) {
        return userRepo.save(User.builder().username(name).email(name + "@w.uz").build());
    }

    private Series series(String title, long monthly) {
        Series s = new Series();
        s.setTitle(title);
        s.setStatus("PUBLISHED");
        s.setSubscriptionBased(false);
        s.setMonthlyPrice(monthly);
        return seriesRepo.save(s);
    }

    private CreatePaymentOrderRequest buy(Series s, String payWith) {
        CreatePaymentOrderRequest r = new CreatePaymentOrderRequest();
        r.setSeriesId(s.getId());
        r.setDurationMonths(1);
        r.setPayWith(payWith);
        return r;
    }

    @Test
    void topupCreditsOnceThenBalancePaysWithoutCommission() {
        User u = user("wallet1");
        Series s = series("Balans serial", 30_000L);

        WalletTopupResponse topup = paymentService.createTopup(u.getId(), 50_000L);
        assertThat(topup.getCommissionInSom()).isEqualTo(2_000L);
        assertThat(topup.getTotalInSom()).isEqualTo(52_000L);
        assertThat(walletService.balanceOf(u.getId())).isZero();

        assertThat(paymentService.confirmPaid(topup.getOrderId())).isTrue();
        assertThat(paymentService.confirmPaid(topup.getOrderId())).isFalse();
        assertThat(walletService.balanceOf(u.getId())).isEqualTo(50_000L);

        CreatePaymentOrderResponse paid = paymentService.createOrder(buy(s, "BALANCE"), u.getId());
        assertThat(paid.getPaidFromBalance()).isTrue();
        assertThat(paid.getCommissionInSom()).isZero();
        assertThat(paid.getAmountInSom()).isEqualTo(30_000L);
        assertThat(paid.getBalanceInSom()).isEqualTo(20_000L);
        assertThat(walletService.balanceOf(u.getId())).isEqualTo(20_000L);
        assertThat(access.canUserWatchMovie(u.getId(), s.getId())).isTrue();

        Payment p = paymentRepo.findById(paid.getOrderId()).orElseThrow();
        assertThat(p.getStatus()).isEqualTo(PaymentStatus.PAID);
        assertThat(p.getProvider()).isEqualTo(PaymentProvider.WALLET);
        assertThat(p.getAmount()).isEqualTo(3_000_000L);

        var history = walletService.history(u.getId(), 0, 20).content();
        assertThat(history).extracting(t -> t.type())
                .containsExactly(WalletTransactionType.PURCHASE, WalletTransactionType.TOPUP);
        assertThat(history.get(0).title()).isEqualTo("Balans serial");
        assertThat(history.get(0).amountInSom()).isEqualTo(-30_000L);
    }

    @Test
    void insufficientBalanceLeavesNoPaymentAndNoAccess() {
        User u = user("wallet2");
        Series s = series("Qimmat serial", 30_000L);
        walletService.adjust(u.getId(), 10_000L, "bonus", "admin@w.uz");
        long paymentsBefore = paymentRepo.count();

        assertThatThrownBy(() -> paymentService.createOrder(buy(s, "BALANCE"), u.getId()))
                .isInstanceOf(WalletException.class);

        assertThat(walletService.balanceOf(u.getId())).isEqualTo(10_000L);
        assertThat(paymentRepo.count()).isEqualTo(paymentsBefore);
        assertThat(access.canUserWatchMovie(u.getId(), s.getId())).isFalse();
        assertThatThrownBy(() -> walletService.adjust(u.getId(), -20_000L, null, "admin@w.uz"))
                .isInstanceOf(WalletException.class);
    }

    @Test
    void topupAmountIsValidated() {
        User u = user("wallet3");
        assertThatThrownBy(() -> paymentService.createTopup(u.getId(), 500L)).isInstanceOf(WalletException.class);
        assertThatThrownBy(() -> paymentService.createTopup(u.getId(), 20_000_000L)).isInstanceOf(WalletException.class);
    }

    @Test
    void mergeMovesBalanceToTarget() {
        User source = user("wallet4");
        User target = user("wallet5");
        walletService.adjust(source.getId(), 15_000L, null, "admin@w.uz");
        walletService.adjust(target.getId(), 5_000L, null, "admin@w.uz");

        mergeService.merge(source.getId(), target.getId());

        assertThat(walletService.balanceOf(target.getId())).isEqualTo(20_000L);
        assertThat(userRepo.findById(source.getId())).isEmpty();
        assertThat(walletService.history(target.getId(), 0, 10).content().get(0).type())
                .isEqualTo(WalletTransactionType.TRANSFER_IN);
    }
}
