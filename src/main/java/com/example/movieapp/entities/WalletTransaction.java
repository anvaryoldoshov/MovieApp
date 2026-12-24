package com.example.movieapp.entities;

import com.example.movieapp.enums.WalletTransactionType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/** Balansdagi bitta harakat: to'ldirish (+), xarid (-), admin tuzatishi (+/-). amount va balanceAfter so'mda. */
@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "wallet_transactions",
        uniqueConstraints = @UniqueConstraint(columnNames = {"payment_id", "type"}),
        indexes = @Index(columnList = "user_id, id"))
public class WalletTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private WalletTransactionType type;

    @Column(nullable = false)
    private Long amount;

    @Column(nullable = false)
    private Long balanceAfter;

    @ManyToOne
    @JoinColumn(name = "payment_id")
    private Payment payment;

    private String note;

    private String createdBy;

    @CreationTimestamp
    private LocalDateTime createdAt;
}
