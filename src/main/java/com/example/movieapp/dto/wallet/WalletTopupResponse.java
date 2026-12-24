package com.example.movieapp.dto.wallet;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class WalletTopupResponse {
    private Long orderId;
    private Long amountInSom;     // balansga tushadigan summa
    private Long commissionInSom; // 4% to'lov tizimi komissiyasi
    private Long totalInSom;      // to'lanadigan jami summa
    private String payUrl;
}
