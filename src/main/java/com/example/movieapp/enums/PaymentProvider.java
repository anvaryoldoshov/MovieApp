package com.example.movieapp.enums;

public enum PaymentProvider {
    PIXY,
    /** Admin paneldan qo'lda kiritilgan to'lov (masalan, kartaga o'tkazma). */
    MANUAL,
    /** Ilova balansidan to'langan xarid. */
    WALLET
}
