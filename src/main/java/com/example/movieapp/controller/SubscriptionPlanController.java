package com.example.movieapp.controller;

import com.example.movieapp.dto.SeriesDto;
import com.example.movieapp.dto.SeriesPurchaseOptionsDto;
import com.example.movieapp.dto.SubscriptionPlanDto;
import com.example.movieapp.dto.SubscriptionPlanView;
import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.User;
import com.example.movieapp.exception.SeriesNotFoundException;
import com.example.movieapp.mapper.SeriesMapper;
import com.example.movieapp.repository.EpisodeRepo;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.service.MovieAccessService;
import com.example.movieapp.service.SubscriptionPlanService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class SubscriptionPlanController {

    private final SubscriptionPlanService subscriptionPlanService;
    private final MovieAccessService movieAccessService;
    private final SeriesRepo seriesRepo;
    private final EpisodeRepo episodeRepo;
    private final UserRepo userRepo;
    private final SeriesMapper seriesMapper;

    /** Ilova uchun: sotuvdagi tariflar (narx, seriallar soni, muqovalar). */
    @GetMapping("/subscription/plans")
    public ResponseEntity<List<SubscriptionPlanView>> getActivePlans() {
        return ResponseEntity.ok(subscriptionPlanService.activeViews());
    }

    @GetMapping("/subscription/plans/{id}")
    public ResponseEntity<SubscriptionPlanView> getPlan(@PathVariable Long id) {
        return ResponseEntity.ok(subscriptionPlanService.view(id));
    }

    /** Tarifga kiradigan seriallar (jild ko'rinishi uchun); kirish huquqi joriy foydalanuvchi bo'yicha. */
    @GetMapping("/subscription/plans/{id}/series")
    public ResponseEntity<List<SeriesDto>> getPlanSeries(@PathVariable Long id) {
        Long userId = currentUserId();
        List<SeriesDto> list = subscriptionPlanService.planSeries(id).stream().map(s -> {
            SeriesDto dto = seriesMapper.toDto(s);
            dto.setHasEpisode(episodeRepo.existsBySeriesId(s.getId()));
            dto.setHasAccess(userId != null && movieAccessService.canUserWatchMovie(userId, s.getId()));
            return dto;
        }).toList();
        return ResponseEntity.ok(list);
    }

    /** Serialni ochish variantlari: o'z narxi va shu serial kiradigan sotuvdagi tariflar. */
    @GetMapping("/subscription/series/{seriesId}/options")
    public ResponseEntity<SeriesPurchaseOptionsDto> getSeriesOptions(@PathVariable Long seriesId) {
        Series series = seriesRepo.findById(seriesId).orElseThrow(SeriesNotFoundException::new);
        Long userId = currentUserId();
        return ResponseEntity.ok(SeriesPurchaseOptionsDto.builder()
                .seriesId(series.getId())
                .title(series.getTitle())
                .imagePath(series.getImagePath())
                .monthlyPrice(series.getMonthlyPrice())
                .quarterlyPrice(series.getQuarterlyPrice())
                .hasAccess(userId != null && movieAccessService.canUserWatchMovie(userId, seriesId))
                .plans(subscriptionPlanService.activePlansCovering(seriesId))
                .build());
    }

    /** Admin uchun: faol va nofaol barcha tariflar */
    @GetMapping("/admin/subscription/plans")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<SubscriptionPlanView>> getAllPlans() {
        return ResponseEntity.ok(subscriptionPlanService.adminViews());
    }

    @PostMapping("/admin/subscription/plans")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubscriptionPlanView> createPlan(@RequestBody SubscriptionPlanDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(subscriptionPlanService.create(dto));
    }

    @PutMapping("/admin/subscription/plans/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<SubscriptionPlanView> updatePlan(@PathVariable Long id,
                                                            @RequestBody SubscriptionPlanDto dto) {
        return ResponseEntity.ok(subscriptionPlanService.update(id, dto));
    }

    @DeleteMapping("/admin/subscription/plans/{id}")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> deletePlan(@PathVariable Long id) {
        subscriptionPlanService.delete(id);
        return ResponseEntity.noContent().build();
    }

    private Long currentUserId() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || "anonymousUser".equals(auth.getName())) {
            return null;
        }
        return userRepo.findByEmail(auth.getName()).map(User::getId).orElse(null);
    }
}
