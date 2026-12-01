package com.example.movieapp.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Tarif haqida ilova va admin uchun javob: narxlar, tarkibidagi seriallar soni va muqovalar. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionPlanView {
    private Long id;
    private String name;
    private String description;
    private Long monthlyPrice;
    private Long quarterlyPrice;
    private boolean active;
    private boolean allSeries;
    private Integer sortOrder;
    private int seriesCount;
    private List<Long> seriesIds;
    private List<String> covers;
    private Long activeSubscribers; // faqat admin uchun
}
