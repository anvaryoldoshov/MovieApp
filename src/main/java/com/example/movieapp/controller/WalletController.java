package com.example.movieapp.controller;

import com.example.movieapp.dto.PageResponse;
import com.example.movieapp.dto.wallet.WalletAdjustRequest;
import com.example.movieapp.dto.wallet.WalletDto;
import com.example.movieapp.dto.wallet.WalletTopupRequest;
import com.example.movieapp.dto.wallet.WalletTopupResponse;
import com.example.movieapp.dto.wallet.WalletTransactionDto;
import com.example.movieapp.entities.User;
import com.example.movieapp.exception.ErrorCode;
import com.example.movieapp.exception.UserNotFoundException;
import com.example.movieapp.exception.WalletException;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.service.PaymentService;
import com.example.movieapp.service.UserNotificationService;
import com.example.movieapp.service.WalletService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
@Tag(name = "Wallet", description = "Ilova balansi")
public class WalletController {

    private final WalletService walletService;
    private final PaymentService paymentService;
    private final UserRepo userRepo;
    private final UserNotificationService userNotificationService;

    @GetMapping("/account/wallet")
    @Operation(summary = "Balans va oxirgi harakatlar", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletDto> myWallet(Authentication authentication) {
        return ResponseEntity.ok(walletService.summary(me(authentication).getId()));
    }

    @GetMapping("/account/wallet/transactions")
    @Operation(summary = "Balans harakatlari tarixi", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PageResponse<WalletTransactionDto>> myTransactions(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        return ResponseEntity.ok(walletService.history(me(authentication).getId(), page, size));
    }

    @PostMapping("/api/wallet/topup")
    @Operation(summary = "Balansni to'ldirish (Pixy to'lov havolasi qaytadi)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletTopupResponse> topup(@RequestBody WalletTopupRequest request, Authentication authentication) {
        return ResponseEntity.ok(paymentService.createTopup(me(authentication).getId(), request.getAmountInSom()));
    }

    @GetMapping("/admin/users/{userId}/wallet")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin: foydalanuvchi balansi va tarixi", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<PageResponse<WalletTransactionDto>> userWallet(
            @PathVariable Long userId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        userRepo.findById(userId).orElseThrow(UserNotFoundException::new);
        return ResponseEntity.ok(walletService.history(userId, page, size));
    }

    @GetMapping("/admin/users/{userId}/wallet/balance")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin: foydalanuvchi balansi", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletDto> userBalance(@PathVariable Long userId) {
        userRepo.findById(userId).orElseThrow(UserNotFoundException::new);
        return ResponseEntity.ok(walletService.summary(userId));
    }

    @PostMapping("/admin/users/{userId}/wallet/adjust")
    @PreAuthorize("hasRole('ADMIN')")
    @Operation(summary = "Admin: balansga qo'shish (+) yoki ayirish (-)", security = @SecurityRequirement(name = "bearerAuth"))
    public ResponseEntity<WalletDto> adjust(@PathVariable Long userId, @RequestBody WalletAdjustRequest request,
                                            Authentication authentication) {
        if (request.getAmountInSom() == null || Math.abs(request.getAmountInSom()) > WalletService.MAX_TOPUP_SOM) {
            throw new WalletException(ErrorCode.WALLET_INVALID_AMOUNT);
        }
        if (request.getNote() == null || request.getNote().isBlank()) {
            throw new WalletException(ErrorCode.WALLET_NOTE_REQUIRED);
        }
        User user = userRepo.findById(userId).orElseThrow(UserNotFoundException::new);
        long amount = request.getAmountInSom();
        var tx = walletService.adjust(userId, amount, request.getNote(), authentication.getName());
        userNotificationService.notifyUser(
                user,
                "WALLET_ADJUSTMENT",
                amount > 0 ? "Balansingiz to'ldirildi" : "Balansingiz o'zgardi",
                String.format(amount > 0 ? "Balansingizga %,d so'm qo'shildi. Joriy balans: %,d so'm"
                                : "Balansingizdan %,d so'm ayirildi. Joriy balans: %,d so'm",
                        Math.abs(amount), tx.getBalanceAfter()).replace(',', ' '),
                null
        );
        return ResponseEntity.ok(walletService.summary(userId));
    }

    private User me(Authentication authentication) {
        return userRepo.findByEmail(authentication.getName()).orElseThrow(UserNotFoundException::new);
    }
}
