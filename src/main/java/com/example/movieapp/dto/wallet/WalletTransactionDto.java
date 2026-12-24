package com.example.movieapp.dto.wallet;

import com.example.movieapp.enums.WalletTransactionType;

import java.time.LocalDateTime;

public record WalletTransactionDto(Long id, WalletTransactionType type, long amountInSom, long balanceAfterInSom,
                                   String title, String note, LocalDateTime createdAt) {
}
