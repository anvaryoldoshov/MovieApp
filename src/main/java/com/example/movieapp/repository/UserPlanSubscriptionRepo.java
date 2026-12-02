package com.example.movieapp.repository;

import com.example.movieapp.entities.UserPlanSubscription;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface UserPlanSubscriptionRepo extends JpaRepository<UserPlanSubscription, Long> {

    List<UserPlanSubscription> findByUser_Id(Long userId);

    @Query("SELECT s FROM UserPlanSubscription s JOIN FETCH s.user JOIN FETCH s.plan")
    List<UserPlanSubscription> findAllWithUserAndPlan();

    List<UserPlanSubscription> findByUser_IdIn(Collection<Long> userIds);

    @Query("SELECT s FROM UserPlanSubscription s JOIN FETCH s.user JOIN FETCH s.plan WHERE s.user.id IN :userIds")
    List<UserPlanSubscription> findWithPlanByUserIds(@Param("userIds") Collection<Long> userIds);

    Optional<UserPlanSubscription> findByUser_IdAndPlan_Id(Long userId, Long planId);

    @Query("SELECT s FROM UserPlanSubscription s WHERE s.user.id = :userId " +
            "AND (s.endDate IS NULL OR s.endDate >= :today)")
    List<UserPlanSubscription> findActive(@Param("userId") Long userId, @Param("today") LocalDate today);

    @Query("SELECT DISTINCT s.user.id FROM UserPlanSubscription s WHERE s.plan.id IN :planIds " +
            "AND (s.endDate IS NULL OR s.endDate >= CURRENT_DATE)")
    List<Long> findActiveUserIdsByPlanIds(@Param("planIds") Collection<Long> planIds);

    @Query("SELECT DISTINCT s.user.id FROM UserPlanSubscription s WHERE s.plan.id IN :planIds")
    List<Long> findUserIdsByPlanIds(@Param("planIds") Collection<Long> planIds);

    @Query("SELECT COUNT(DISTINCT s.user.id) FROM UserPlanSubscription s WHERE s.plan.id = :planId " +
            "AND (s.endDate IS NULL OR s.endDate >= CURRENT_DATE)")
    long countActiveByPlanId(@Param("planId") Long planId);

    boolean existsByPlan_Id(Long planId);

    List<UserPlanSubscription> findByEndDateAndReminderSentFalse(LocalDate endDate);
}
