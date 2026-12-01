package com.example.movieapp.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/** Serialni ochish variantlari: serialning o'z narxi va shu serial kiradigan faol tariflar. */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SeriesPurchaseOptionsDto {
    private Long seriesId;
    private String title;
    private String imagePath;
    private Long monthlyPrice;
    private Long quarterlyPrice;
    private boolean hasAccess;
    private List<SubscriptionPlanView> plans;
}
