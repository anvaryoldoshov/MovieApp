package com.example.movieapp.repository;

import com.example.movieapp.entities.User;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface UserRepo extends JpaRepository<User,Long> {
    Optional<User> findByEmail(String email);

    Optional<User> findByTelegramChatId(Long telegramChatId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

    boolean existsByUserId(Long userId);

    // Admin push'ni har bir foydalanuvchining inbox'iga yozish uchun (butun User obyektlarini yuklamasdan).
    @Query("SELECT u.id FROM User u")
    List<Long> findAllIds();

    @Query("SELECT u.id FROM User u WHERE u.subscription = true " +
            "AND (u.subscriptionEndDate IS NULL OR u.subscriptionEndDate >= CURRENT_DATE)")
    List<Long> findActiveSubscriberIds();

    List<User> findBySubscriptionTrue();

    @Query("SELECT u FROM User u WHERE u.id = :num OR u.userId = :num OR u.telegramChatId = :num " +
            "OR LOWER(u.username) LIKE :like OR LOWER(u.email) LIKE :like OR LOWER(u.telegramUsername) LIKE :tgLike")
    Page<User> search(@Param("num") Long num, @Param("like") String like, @Param("tgLike") String tgLike, Pageable pageable);

    @Query("SELECT u.id FROM User u WHERE u.subscription = true OR u.subscriptionEndDate IS NOT NULL")
    List<Long> findEverSubscribedIds();

}
