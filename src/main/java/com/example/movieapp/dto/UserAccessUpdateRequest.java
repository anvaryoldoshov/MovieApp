package com.example.movieapp.dto;

import lombok.Data;

import java.util.Map;

@Data
public class UserAccessUpdateRequest {
    private Map<Long, Integer> seriesAccessMap;

    /** Tarif obunalari: planId -> kunlar (bugundan). Berilsa, ro'yxatda yo'q tarif obunalari o'chiriladi. */
    private Map<Long, Integer> planAccessMap;

    private Boolean subscription;
    private Integer subscriptionDays;
    /** Admin "to'lov qildi" deb belgilagan seriallar: seriesId -> summa (so'mda); summa bo'sh bo'lsa serial narxi olinadi. */
    private Map<Long, Long> manualPayments;
}