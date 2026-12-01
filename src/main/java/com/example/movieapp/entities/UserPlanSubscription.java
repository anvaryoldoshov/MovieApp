package com.example.movieapp.entities;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Foydalanuvchining bitta tarifga obunasi. Bir foydalanuvchida bir nechta tarif bo'lishi mumkin. */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "user_plan_subscriptions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "plan_id"}))
public class UserPlanSubscription {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(optional = false)
    @JoinColumn(name = "plan_id", nullable = false)
    private SubscriptionPlan plan;

    private LocalDate startDate;

    private LocalDate endDate;

    private boolean reminderSent;

    @CreationTimestamp
    private LocalDateTime createdAt;

    public boolean isActiveOn(LocalDate day) {
        return endDate == null || !day.isAfter(endDate);
    }
}
