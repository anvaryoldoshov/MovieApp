package com.example.movieapp.entities;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UserNotification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    private String type;

    private String title;

    @Column(length = 1000)
    private String body;

    private String imageUrl;

    // Bildirishnoma bosilganda ochiladigan serial (yangi serial/qism xabarlari uchun, ixtiyoriy).
    private Long seriesId;

    // Bildirishnoma bosilganda ochiladigan havola (ixtiyoriy): tarixiykinolar.uz/s/.. ilova ichida,
    // boshqa havolalar (Telegram kanal, sayt) brauzerda ochiladi. seriesId'dan ustun turadi.
    @Column(length = 500)
    private String link;

    @Builder.Default
    private boolean read = false;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
