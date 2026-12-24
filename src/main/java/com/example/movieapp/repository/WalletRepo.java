package com.example.movieapp.repository;

import com.example.movieapp.entities.Wallet;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface WalletRepo extends JpaRepository<Wallet, Long> {
    Optional<Wallet> findByUser_Id(Long userId);

    List<Wallet> findByUser_IdIn(Collection<Long> userIds);

    void deleteByUser_Id(Long userId);
}
