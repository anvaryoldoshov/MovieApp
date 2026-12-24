package com.example.movieapp.entities;

import com.example.movieapp.enums.PaymentProvider;
import com.example.movieapp.enums.PaymentStatus;
import com.example.movieapp.enums.PaymentType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne
    @JoinColumn(name = "series_id")
    private Series series;

    // Obuna to'lovlari uchun: qaysi tarif sotib olinganligini saqlaydi (individual serial uchun null)
    @ManyToOne
    @JoinColumn(name = "subscription_plan_id")
    private SubscriptionPlan subscriptionPlan;

    @Column(nullable = false)
    private Long amount; // tiyin (1 so'm = 100 tiyin)

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentProvider provider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PaymentType paymentType;

    private Integer subscriptionDays;

    // Promokod bilan to'lov bo'lsa: qaysi promokod va qancha chegirma (so'mda, komissiyasiz narxdan)
    @ManyToOne
    @JoinColumn(name = "promo_code_id")
    private PromoCode promoCode;

    private Long discountAmount;

    /** Balansni to'ldirish to'lovida balansga tushadigan summa (so'mda, komissiyasiz). */
    private Long walletAmount;

    /** Qo'lda (MANUAL) to'lovni kiritgan admin email'i. */
    private String createdBy;

    // Pixy fields
    private String pixyHash;
    private String pixyOrderId;

    @CreationTimestamp
    private LocalDateTime createdAt;

    @UpdateTimestamp
    private LocalDateTime updatedAt;
}
