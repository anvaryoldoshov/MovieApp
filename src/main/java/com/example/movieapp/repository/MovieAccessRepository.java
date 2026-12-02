package com.example.movieapp.repository;

import com.example.movieapp.entities.MovieAccess;
import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MovieAccessRepository extends JpaRepository<MovieAccess, Long> {
    boolean existsByUserIdAndMovieIdAndPaidTrue(Long userId, Long movieId);

    @Query("SELECT m.user.id, m.movie.id, m.movie.title FROM MovieAccess m WHERE m.paid = true")
    List<Object[]> findAllPaidUserSeriesPairs();

    @Query("SELECT DISTINCT m.user.id FROM MovieAccess m WHERE m.movie.id IN :seriesIds " +
            "AND m.paid = true AND (m.accessEndDate IS NULL OR m.accessEndDate >= CURRENT_DATE)")
    List<Long> findActivePaidUserIdsBySeriesIds(@Param("seriesIds") Collection<Long> seriesIds);

    @Query("SELECT COUNT(m) > 0 FROM MovieAccess m WHERE m.movie.id = :seriesId " +
            "AND m.paid = true AND (m.accessEndDate IS NULL OR m.accessEndDate >= CURRENT_DATE)")
    boolean existsActivePaidAccessByMovieId(@Param("seriesId") Long seriesId);

    boolean existsByUserIdAndMovieId(Long userId, Long seriesId);

    @Query("SELECT m FROM MovieAccess m WHERE m.user.id = :userId AND m.paid = true " +
            "AND (m.accessEndDate IS NULL OR m.accessEndDate >= CURRENT_DATE) " +
            "AND EXISTS (SELECT 1 FROM Payment p WHERE p.user.id = :userId AND p.series.id = m.movie.id " +
            "AND p.status = com.example.movieapp.enums.PaymentStatus.PAID)")
    List<MovieAccess> findActiveAppPaidAccesses(@Param("userId") Long userId);

    void deleteByMovie_Id(Long movieId);

    Collection<MovieAccess> findByUserIdAndPaidTrue(Long userId);

    List<MovieAccess> findByPaidTrueAndCreatedAtBefore(LocalDateTime oneMonthAgo);

    Optional<MovieAccess> findByUserIdAndMovieIdAndPaidTrue(Long userId, Long movieId);

    List<MovieAccess> findByUserId(Long userId);

    void deleteByUserIdAndPaidIsTrue(Long userId);

    void deleteByUserId(Long userId);

    Optional<MovieAccess> findByUserAndMovie(User user, Series series);

    List<MovieAccess> findByUserAndPaidIsTrue(User user);

    Optional<MovieAccess> findByUser_IdAndMovie_IdAndPaidIsTrue(Long userId, Long serialId);

    Optional<MovieAccess> findByUser_IdAndMovie_IdAndPaidIsFalse(Long userId, Long serialId);

    List<MovieAccess> findByPaidTrueAndAccessEndDateIsNotNullAndAccessEndDateBefore(java.time.LocalDate date);

    List<MovieAccess> findByPaidTrueAndAccessEndDateAndReminderSentFalse(java.time.LocalDate date);

    @Query("SELECT m.movie.id, COUNT(DISTINCT m.user.id) FROM MovieAccess m " +
            "WHERE m.paid = true AND (m.accessEndDate IS NULL OR m.accessEndDate >= CURRENT_DATE) " +
            "GROUP BY m.movie.id")
    List<Object[]> countActiveSubscribersGroupedBySeries();

    @Query("SELECT COUNT(DISTINCT m.user.id) FROM MovieAccess m " +
            "WHERE m.movie.id = :seriesId AND m.paid = true " +
            "AND (m.accessEndDate IS NULL OR m.accessEndDate >= CURRENT_DATE)")
    long countActiveSubscribersBySeries(@Param("seriesId") Long seriesId);

}
