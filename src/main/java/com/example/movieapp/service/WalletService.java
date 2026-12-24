package com.example.movieapp.service;

import com.example.movieapp.dto.PageResponse;
import com.example.movieapp.dto.wallet.WalletDto;
import com.example.movieapp.dto.wallet.WalletTransactionDto;
import com.example.movieapp.entities.Payment;
import com.example.movieapp.entities.User;
import com.example.movieapp.entities.Wallet;
import com.example.movieapp.entities.WalletTransaction;
import com.example.movieapp.enums.WalletTransactionType;
import com.example.movieapp.exception.ErrorCode;
import com.example.movieapp.exception.UserNotFoundException;
import com.example.movieapp.exception.WalletException;
import com.example.movieapp.repository.WalletRepo;
import com.example.movieapp.repository.WalletTransactionRepo;
import com.example.movieapp.repository.UserRepo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Ilova ichidagi balans. Har bir o'zgarish foydalanuvchi qatorini qulflab (SELECT ... FOR UPDATE) bajariladi,
 * shuning uchun bir vaqtdagi ikki xarid balansni manfiyga tushirmaydi va har biri ledger'ga yoziladi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WalletService {

    public static final long MIN_TOPUP_SOM = 1_000;
    public static final long MAX_TOPUP_SOM = 10_000_000;

    private final WalletRepo walletRepo;
    private final WalletTransactionRepo transactionRepo;
    private final UserRepo userRepo;

    @Transactional(readOnly = true)
    public long balanceOf(Long userId) {
        return walletRepo.findByUser_Id(userId).map(Wallet::getBalance).orElse(0L);
    }

    @Transactional(readOnly = true)
    public java.util.Map<Long, Long> balancesOf(java.util.Collection<Long> userIds) {
        if (userIds.isEmpty()) return java.util.Map.of();
        return walletRepo.findByUser_IdIn(userIds).stream()
                .collect(java.util.stream.Collectors.toMap(w -> w.getUser().getId(), Wallet::getBalance));
    }

    @Transactional(readOnly = true)
    public WalletDto summary(Long userId) {
        return new WalletDto(balanceOf(userId), history(userId, 0, 5).content());
    }

    @Transactional(readOnly = true)
    public PageResponse<WalletTransactionDto> history(Long userId, int page, int size) {
        int safeSize = Math.min(Math.max(size, 1), 100);
        Page<WalletTransaction> result = transactionRepo.findByUser_IdOrderByIdDesc(userId,
                PageRequest.of(Math.max(page, 0), safeSize));
        return new PageResponse<>(result.getContent().stream().map(WalletService::toDto).toList(),
                result.getNumber(), result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    public static void validateTopupAmount(Long amountSom) {
        if (amountSom == null || amountSom < MIN_TOPUP_SOM || amountSom > MAX_TOPUP_SOM) {
            throw new WalletException(ErrorCode.WALLET_INVALID_AMOUNT);
        }
    }

    /** To'ldirish to'lovi tasdiqlanganda chaqiriladi. Bir to'lov ikki marta balansga tushmaydi. */
    @Transactional
    public WalletTransaction creditTopup(Payment payment, long amountSom) {
        if (transactionRepo.existsByPayment_IdAndType(payment.getId(), WalletTransactionType.TOPUP)) {
            log.warn("To'ldirish allaqachon balansga yozilgan: paymentId={}", payment.getId());
            return null;
        }
        return apply(payment.getUser().getId(), amountSom, WalletTransactionType.TOPUP, payment, null, null);
    }

    /** Balansdan xarid uchun pul yechadi; yetmasa WALLET_INSUFFICIENT_BALANCE. */
    @Transactional
    public WalletTransaction debitPurchase(Payment payment, long amountSom) {
        return apply(payment.getUser().getId(), -amountSom, WalletTransactionType.PURCHASE, payment, null, null);
    }

    @Transactional
    public WalletTransaction adjust(Long userId, long amountSom, String note, String adminEmail) {
        if (amountSom == 0) {
            throw new WalletException(ErrorCode.WALLET_INVALID_AMOUNT);
        }
        return apply(userId, amountSom, WalletTransactionType.ADJUSTMENT, null,
                note != null && !note.isBlank() ? note.trim() : null, adminEmail);
    }

    /** Akkauntlar birlashtirilganda manba balansini maqsadga o'tkazadi va manba hamyonini o'chiradi. */
    @Transactional
    public void transferAll(Long sourceUserId, Long targetUserId) {
        userRepo.findByIdForUpdate(sourceUserId).orElseThrow(UserNotFoundException::new);
        long amount = balanceOf(sourceUserId);
        transactionRepo.deleteByUser_Id(sourceUserId);
        walletRepo.deleteByUser_Id(sourceUserId);
        walletRepo.flush();
        if (amount > 0) {
            apply(targetUserId, amount, WalletTransactionType.TRANSFER_IN, null,
                    "Birlashtirilgan hisobdan o'tkazildi", null);
        }
    }

    @Transactional
    public void deleteForUser(Long userId) {
        transactionRepo.deleteByUser_Id(userId);
        walletRepo.deleteByUser_Id(userId);
    }

    private WalletTransaction apply(Long userId, long delta, WalletTransactionType type, Payment payment,
                                    String note, String createdBy) {
        User user = userRepo.findByIdForUpdate(userId).orElseThrow(UserNotFoundException::new);
        Wallet wallet = walletRepo.findByUser_Id(userId)
                .orElseGet(() -> Wallet.builder().user(user).balance(0L).build());
        long newBalance = wallet.getBalance() + delta;
        if (newBalance < 0) {
            throw new WalletException(ErrorCode.WALLET_INSUFFICIENT_BALANCE);
        }
        wallet.setBalance(newBalance);
        walletRepo.save(wallet);
        WalletTransaction tx = transactionRepo.save(WalletTransaction.builder()
                .user(user)
                .type(type)
                .amount(delta)
                .balanceAfter(newBalance)
                .payment(payment)
                .note(note)
                .createdBy(createdBy)
                .build());
        log.info("Balans o'zgardi: userId={}, {} {} so'm, yangi balans={}{}", userId, type, delta, newBalance,
                payment != null ? ", paymentId=" + payment.getId() : "");
        return tx;
    }

    private static WalletTransactionDto toDto(WalletTransaction t) {
        return new WalletTransactionDto(t.getId(), t.getType(), t.getAmount(), t.getBalanceAfter(),
                title(t), t.getNote(), t.getCreatedAt());
    }

    private static String title(WalletTransaction t) {
        Payment p = t.getPayment();
        return switch (t.getType()) {
            case TOPUP -> "Balans to'ldirildi";
            case PURCHASE -> {
                if (p != null && p.getSubscriptionPlan() != null) yield p.getSubscriptionPlan().getName() + " tarifi";
                if (p != null && p.getSeries() != null) yield p.getSeries().getTitle();
                yield "Xarid";
            }
            case ADJUSTMENT -> t.getAmount() >= 0 ? "Balansga qo'shildi" : "Balansdan ayirildi";
            case TRANSFER_IN -> "Boshqa hisobdan o'tkazildi";
        };
    }
}
