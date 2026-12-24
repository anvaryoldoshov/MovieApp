package com.example.movieapp.repository;

import com.example.movieapp.entities.WalletTransaction;
import com.example.movieapp.enums.WalletTransactionType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WalletTransactionRepo extends JpaRepository<WalletTransaction, Long> {
    Page<WalletTransaction> findByUser_IdOrderByIdDesc(Long userId, Pageable pageable);

    boolean existsByPayment_IdAndType(Long paymentId, WalletTransactionType type);

    void deleteByUser_Id(Long userId);
}
