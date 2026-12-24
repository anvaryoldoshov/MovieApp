package com.example.movieapp.dto.wallet;

import lombok.Data;

@Data
public class WalletAdjustRequest {
    private Long amountInSom; // musbat: qo'shish, manfiy: ayirish
    private String note;
}
