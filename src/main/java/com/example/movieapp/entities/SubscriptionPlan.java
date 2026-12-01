package com.example.movieapp.entities;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.*;

import java.util.HashSet;
import java.util.Set;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "subscription_plans")
public class SubscriptionPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name; // masalan: "Premium Obuna"

    @Column(columnDefinition = "TEXT")
    private String description;

    private Long monthlyPrice;   // 1 oylik narx (so'mda), null = mavjud emas
    private Long quarterlyPrice; // 3 oylik narx (so'mda), null = mavjud emas

    @Column(nullable = false)
    @Builder.Default
    private boolean active = true;

    /** true — tarifga hamma serial kiradi (keyin qo'shilganlari ham), series ro'yxati e'tiborga olinmaydi. */
    @Column(nullable = false, columnDefinition = "boolean default false")
    @Builder.Default
    private boolean allSeries = false;

    private Integer sortOrder; // ilovada tariflar tartibi (kichik = birinchi)

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "subscription_plan_series",
            joinColumns = @JoinColumn(name = "plan_id"),
            inverseJoinColumns = @JoinColumn(name = "series_id")
    )
    @JsonIgnore
    @ToString.Exclude
    @EqualsAndHashCode.Exclude
    @Builder.Default
    private Set<Series> series = new HashSet<>();

    public boolean covers(Long seriesId) {
        return allSeries || series.stream().anyMatch(s -> s.getId().equals(seriesId));
    }
}
