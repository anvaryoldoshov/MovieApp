package com.example.movieapp.repository;

import java.util.List;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;
import com.example.movieapp.entities.Payment;
import com.example.movieapp.enums.PaymentProvider;
import com.example.movieapp.enums.PaymentStatus;
import com.example.movieapp.enums.PaymentType;
import java.util.Collection;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    Optional<Payment> findByPixyHash(String pixyHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    @Query("SELECT DISTINCT p.user.id FROM Payment p WHERE p.status = :status " +
            "AND p.series.id IN :seriesIds AND p.user IS NOT NULL")
    List<Long> findUserIdsBySeriesIdsAndStatus(@Param("seriesIds") Collection<Long> seriesIds,
                                               @Param("status") PaymentStatus status);

    @Query("SELECT DISTINCT p.user.id FROM Payment p WHERE p.status = :status " +
            "AND p.paymentType = :type AND p.user IS NOT NULL")
    List<Long> findUserIdsByTypeAndStatus(@Param("type") PaymentType type,
                                          @Param("status") PaymentStatus status);

    @Query("SELECT DISTINCT p.user.id FROM Payment p WHERE p.status = :status " +
            "AND p.subscriptionPlan.id IN :planIds AND p.user IS NOT NULL")
    List<Long> findUserIdsByPlanIdsAndStatus(@Param("planIds") Collection<Long> planIds,
                                             @Param("status") PaymentStatus status);

    boolean existsBySubscriptionPlan_Id(Long planId);

    @Modifying
    @Transactional
    @Query("UPDATE Payment p SET p.series = null WHERE p.series.id = :seriesId")
    void detachSeries(@Param("seriesId") Long seriesId);

    void deleteByUserId(Long userId);

    boolean existsByUser_IdAndPromoCode_IdAndStatus(Long userId, Long promoCodeId, PaymentStatus status);

    boolean existsByUser_IdAndSeries_IdAndStatus(Long userId, Long seriesId, PaymentStatus status);

    long countByPromoCode_IdAndStatus(Long promoCodeId, PaymentStatus status);

    long countByPromoCode_Id(Long promoCodeId);

    List<Payment> findByPromoCode_IdOrderByCreatedAtDesc(Long promoCodeId);

    /** Har bir promokod bo'yicha: to'langan soni, to'lagan odamlar, jami chegirma, jami tushum (tiyin), qo'llab ko'rgan odamlar */
    @Query("SELECT p.promoCode.id, " +
            "SUM(CASE WHEN p.status = com.example.movieapp.enums.PaymentStatus.PAID THEN 1 ELSE 0 END), " +
            "COUNT(DISTINCT CASE WHEN p.status = com.example.movieapp.enums.PaymentStatus.PAID THEN p.user.id END), " +
            "COALESCE(SUM(CASE WHEN p.status = com.example.movieapp.enums.PaymentStatus.PAID THEN p.discountAmount ELSE 0 END), 0), " +
            "COALESCE(SUM(CASE WHEN p.status = com.example.movieapp.enums.PaymentStatus.PAID THEN p.amount ELSE 0 END), 0), " +
            "COUNT(DISTINCT p.user.id) " +
            "FROM Payment p WHERE p.promoCode IS NOT NULL GROUP BY p.promoCode.id")
    List<Object[]> promoCodeStats();

    List<Payment> findByUser_IdAndSeries_IdAndProviderAndStatus(Long userId, Long seriesId,
                                                                 PaymentProvider provider, PaymentStatus status);

    @Query(value = "SELECT to_char(created_at, 'YYYY-MM') AS month, COUNT(*), COUNT(DISTINCT user_id), " +
            "COALESCE(SUM(CASE WHEN provider IN ('MANUAL', 'WALLET') THEN amount / 100 ELSE ROUND(amount / 104.0) END), 0), " +
            "COALESCE(SUM(amount / 100), 0), " +
            "COUNT(*) FILTER (WHERE provider = 'MANUAL'), " +
            "COALESCE(SUM(amount / 100) FILTER (WHERE provider = 'MANUAL'), 0) " +
            "FROM payments WHERE series_id = :seriesId AND status = 'PAID' " +
            "GROUP BY month ORDER BY month DESC", nativeQuery = true)
    List<Object[]> monthlyStatsBySeries(@Param("seriesId") Long seriesId);

    @Query(value = "SELECT COUNT(*), " +
            "COALESCE(SUM(CASE WHEN provider IN ('MANUAL', 'WALLET') THEN amount / 100 ELSE ROUND(amount / 104.0) END), 0), " +
            "COUNT(*) FILTER (WHERE created_at >= date_trunc('month', LOCALTIMESTAMP)), " +
            "COALESCE(SUM(CASE WHEN provider IN ('MANUAL', 'WALLET') THEN amount / 100 ELSE ROUND(amount / 104.0) END) " +
            "FILTER (WHERE created_at >= date_trunc('month', LOCALTIMESTAMP)), 0) " +
            "FROM payments WHERE status = 'PAID' AND payment_type <> 'WALLET_TOPUP'", nativeQuery = true)
    List<Object[]> salesSummary();
}
