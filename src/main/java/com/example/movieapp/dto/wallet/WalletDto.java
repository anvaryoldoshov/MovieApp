package com.example.movieapp.dto.wallet;

import java.util.List;

public record WalletDto(long balanceInSom, List<WalletTransactionDto> recent) {
}
