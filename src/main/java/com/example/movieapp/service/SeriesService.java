package com.example.movieapp.service;

import com.example.movieapp.dto.GetDetailsResponse;
import com.example.movieapp.dto.SalesSummaryDto;
import com.example.movieapp.dto.SeriesDto;
import com.example.movieapp.dto.SeriesLikeResponse;
import com.example.movieapp.dto.SeriesMonthlyStatDto;
import com.example.movieapp.dto.SeriesStatDto;
import com.example.movieapp.entities.Episode;
import com.example.movieapp.entities.Series;
import com.example.movieapp.entities.SeriesLike;
import com.example.movieapp.entities.User;
import com.example.movieapp.exception.SeriesHasActiveSubscribersException;
import com.example.movieapp.exception.SeriesNotFoundException;
import com.example.movieapp.exception.UserNotFoundException;
import com.example.movieapp.mapper.EpisodeMapper;
import com.example.movieapp.mapper.SeriesMapper;
import com.example.movieapp.dto.EpisodePartDto;
import com.example.movieapp.repository.BannerRepo;
import com.example.movieapp.repository.EpisodeRepo;
import com.example.movieapp.repository.GenreRepo;
import com.example.movieapp.repository.MovieAccessRepository;
import com.example.movieapp.repository.PaymentRepository;
import com.example.movieapp.repository.PromoCodeRepository;
import com.example.movieapp.repository.SeasonRepo;
import com.example.movieapp.repository.SeriesLikeRepo;
import com.example.movieapp.repository.SeriesRepo;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.repository.WatchProgressRepo;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SeriesService {

    // Admin bo'lmagan (mobil) foydalanuvchilarga faqat shu statusdagi seriallar ko'rinadi -
    // boshqa barcha holatlar (UNLISTED, DRAFT, ARCHIVED, REMOVED) admin tomonidan aniq
    // "Efirda"ga o'tkazilmaguncha yashirin hisoblanadi. HomeService ham shu ro'yxatdan foydalanadi.
    public static final Set<String> VISIBLE_STATUSES = Set.of("PUBLISHED", "COMING_SOON");

    private final SubscriptionPlanService subscriptionPlanService;
    private final SeriesRepo seriesRepo;
    private final SeriesMapper seriesMapper;
    private final EpisodeRepo episodeRepo;
    private final EpisodeMapper episodeMapper;
    private final BannerRepo bannerRepo;
    private final MovieAccessRepository movieAccessRepository;
    private final PaymentRepository paymentRepository;
    private final PromoCodeRepository promoCodeRepository;
    private final GenreRepo genreRepo;
    private final SeasonRepo seasonRepo;
    private final BunnyStreamService bunnyStreamService;
    private final SeriesLikeRepo seriesLikeRepo;
    private final CommentService commentService;
    private final ReminderService reminderService;
    private final UserRepo userRepo;
    private final WatchProgressService watchProgressService;
    private final WatchProgressRepo watchProgressRepo;

    @Transactional
    public Series createOrFetch(SeriesDto dto) {
        if (dto.getId() != null) {
            return seriesRepo.findById(dto.getId()).orElseThrow(() -> new RuntimeException("Series topilmadi: " + dto.getId()));
        }
        Series entity = seriesMapper.toEntity(dto);
        return seriesRepo.save(entity);
    }


    public ResponseEntity<List<SeriesDto>> findAll(boolean includeHidden) {
        List<SeriesDto> series = seriesRepo.findAllByOrderBySortOrderAscIdAsc().stream()
                .filter(s -> includeHidden || VISIBLE_STATUSES.contains(s.getStatus()))
                .map(s -> {
                    SeriesDto dto = seriesMapper.toDto(s);
                    dto.setHasEpisode(episodeRepo.existsBySeriesId(s.getId()));
                    return dto;
                })
                .toList();
        return ResponseEntity.ok(series);
    }

    @Transactional
    public GetDetailsResponse getDetails(Long seriesId, boolean hasAccess, Long userId, boolean includeScheduled) {
        Series series = seriesRepo.findById(seriesId).orElseThrow(SeriesNotFoundException::new);

        series.setViewCount((series.getViewCount() == null ? 0L : series.getViewCount()) + 1L);
        seriesRepo.save(series);

        List<Episode> episodes = FreeEpisodes.sorted(episodeRepo.findBySeriesId(seriesId));
        Set<Long> freeIdsAll = FreeEpisodes.ids(episodes);
        List<EpisodePartDto> parts = episodeMapper.toPartDtoList(episodes.stream()
                .filter(e -> includeScheduled || !e.isScheduled())
                .toList());
        Set<Long> remindedIds = reminderService.remindedEpisodeIds(userId, parts.stream()
                .filter(EpisodePartDto::isScheduled).map(EpisodePartDto::getEpisodeId).toList());

        // Har serialning birinchi qismi (serialdagi tartib bo'yicha) obunasiz ham ochiq
        Set<Long> freeIds = freeIdsAll;
        Map<Long, Integer> progressMap = userId != null
                ? watchProgressService.getProgressMap(userId, parts.stream().map(EpisodePartDto::getEpisodeId).toList())
                : Map.of();
        for (int i = 0; i < parts.size(); i++) {
            EpisodePartDto part = parts.get(i);
            boolean isFree = freeIds.contains(part.getEpisodeId());
            part.setFree(isFree);
            part.setHasAccess(hasAccess || isFree);
            part.setWatchedSeconds(progressMap.getOrDefault(part.getEpisodeId(), 0));
            part.setReminded(remindedIds.contains(part.getEpisodeId()));
        }

        long likeCount = seriesLikeRepo.countBySeries_Id(seriesId);
        boolean liked = userId != null && seriesLikeRepo.existsBySeries_IdAndUser_Id(seriesId, userId);

        return GetDetailsResponse.builder()
                .id(series.getId())
                .title(series.getTitle())
                .parts(parts)
                .hasAccess(hasAccess)
                .likeCount(likeCount)
                .liked(liked)
                .viewCount(series.getViewCount())
                .telegramFreeUrl(series.getTelegramFreeUrl())
                .telegramFreeCount(series.getTelegramFreeCount())
                .commentCount(commentService.count(seriesId))
                .reminded(reminderService.isReminded(seriesId, userId))
                .build();
    }

    /**
     * Foydalanuvchi like bosgan (va hozir ko'rinadigan) seriallar.
     */
    public List<SeriesDto> getLikedSeries(Long userId) {
        return seriesLikeRepo.findByUser_IdOrderByCreatedAtDesc(userId).stream()
                .map(SeriesLike::getSeries)
                .filter(s -> s != null && VISIBLE_STATUSES.contains(s.getStatus()))
                .map(s -> {
                    SeriesDto dto = seriesMapper.toDto(s);
                    dto.setHasEpisode(episodeRepo.existsBySeriesId(s.getId()));
                    return dto;
                })
                .toList();
    }

    /**
     * Foydalanuvchi serialga like bosadi/olib tashlaydi (toggle).
     */
    @Transactional
    // "Tez kunda" serialning qismlari efirga chiqquncha oddiy foydalanuvchilarga berilmaydi (admin ko'ra oladi).
    public boolean isComingSoonLocked(Long seriesId, Authentication authentication) {
        boolean admin = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_ADMIN"));
        return !admin && seriesRepo.findById(seriesId)
                .map(s -> ReminderService.COMING_SOON.equals(s.getStatus()))
                .orElse(false);
    }

    public SeriesLikeResponse toggleLike(Long seriesId, Long userId) {
        Series series = seriesRepo.findById(seriesId).orElseThrow(SeriesNotFoundException::new);
        User user = userRepo.findById(userId).orElseThrow(UserNotFoundException::new);

        boolean liked;
        Optional<SeriesLike> existing = seriesLikeRepo.findBySeries_IdAndUser_Id(seriesId, userId);
        if (existing.isPresent()) {
            seriesLikeRepo.delete(existing.get());
            liked = false;
        } else {
            SeriesLike like = SeriesLike.builder()
                    .series(series)
                    .user(user)
                    .createdAt(Instant.now())
                    .build();
            seriesLikeRepo.save(like);
            liked = true;
        }

        long likeCount = seriesLikeRepo.countBySeries_Id(seriesId);
        return new SeriesLikeResponse(liked, likeCount);
    }

    public ResponseEntity<Map<String, Object>> saveSeries(SeriesDto seriesDto) {
        Series series = seriesMapper.toEntity(seriesDto);

        if (seriesDto.getImagePath() != null) {
            series.setImagePath(seriesDto.getImagePath());
        }

        if (seriesDto.getGenreIds() != null) {
            series.setGenres(genreRepo.findAllById(seriesDto.getGenreIds()));
        }

        series.setSortOrder(seriesRepo.findMaxSortOrder() + 1);
        applyTelegramFree(series, seriesDto);
        series.setBunnyCollectionId(bunnyStreamService.extractCollectionId(seriesDto.getBunnyCollectionId()));
        series.setSubscriptionBased(false);

        Series saved = seriesRepo.save(series);
        subscriptionPlanService.syncSubscriptionBasedFlags();

        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("message", "Series saved successfully", "id", saved.getId()));
    }

    public ResponseEntity<SeriesDto> updateSeries(Long seriesId, SeriesDto seriesDto) {
        return seriesRepo.findById(seriesId).map(series -> {
            String previousStatus = series.getStatus();
            series.setTitle(seriesDto.getTitle());
            series.setStatus(seriesDto.getStatus());
            series.setImagePath(seriesDto.getImagePath());
            series.setMonthlyPrice(seriesDto.getMonthlyPrice());
            series.setQuarterlyPrice(seriesDto.getQuarterlyPrice());
            applyTelegramFree(series, seriesDto);
            series.setBunnyCollectionId(bunnyStreamService.extractCollectionId(seriesDto.getBunnyCollectionId()));
            if (seriesDto.getGenreIds() != null) {
                series.setGenres(genreRepo.findAllById(seriesDto.getGenreIds()));
            }
            Series updated = seriesRepo.save(series);
            reminderService.notifyIfReleased(updated, previousStatus);

            SeriesDto dto = seriesMapper.toDto(updated);
            dto.setHasEpisode(episodeRepo.existsBySeriesId(updated.getId()));

            return ResponseEntity.ok(dto);
        }).orElse(ResponseEntity.notFound().build());
    }

    /**
     * Adminda seriallar ro'yxatini qo'lda tartiblash (drag & drop). orderedIds ro'yxatidagi
     * ketma-ketlik yangi tartibni belgilaydi.
     */
    @Transactional
    public ResponseEntity<?> reorderSeries(List<Long> orderedIds) {
        List<Series> seriesList = seriesRepo.findAllById(orderedIds);
        Map<Long, Series> byId = seriesList.stream()
                .collect(java.util.stream.Collectors.toMap(Series::getId, s -> s));

        for (int i = 0; i < orderedIds.size(); i++) {
            Series series = byId.get(orderedIds.get(i));
            if (series != null) {
                series.setSortOrder(i);
            }
        }

        seriesRepo.saveAll(seriesList);
        return ResponseEntity.ok().build();
    }

    @Transactional
    public ResponseEntity<?> deleteSeries(Long seriesId) {
        if (movieAccessRepository.existsActivePaidAccessByMovieId(seriesId)) {
            throw new SeriesHasActiveSubscribersException();
        }
        subscriptionPlanService.removeSeriesFromPlans(seriesId);
        movieAccessRepository.deleteByMovie_Id(seriesId);
        bannerRepo.deleteBySeriesId(seriesId);
        commentService.deleteBySeries(seriesId);
        reminderService.deleteBySeries(seriesId);
        paymentRepository.detachSeries(seriesId);
        promoCodeRepository.detachSeries(seriesId);
        watchProgressRepo.deleteBySeriesId(seriesId);
        seriesLikeRepo.deleteBySeriesId(seriesId);
        // Epizodlar avval o'chirilishi kerak, chunki ular fasllarga bog'langan (FK)
        episodeRepo.deleteAll(episodeRepo.findBySeriesId(seriesId));
        seasonRepo.deleteBySeries_Id(seriesId);
        seriesRepo.deleteById(seriesId);
        return ResponseEntity.ok().build();
    }

    /**
     * Har bir serial/film uchun hozirgi kunda faol (to'lovli, muddati tugamagan) obunachilar soni.
     */
    public List<SeriesStatDto> getSeriesStatistics() {
        Map<Long, Long> countsBySeriesId = movieAccessRepository.countActiveSubscribersGroupedBySeries().stream()
                .collect(java.util.stream.Collectors.toMap(
                        row -> (Long) row[0],
                        row -> (Long) row[1]
                ));

        return seriesRepo.findAll().stream()
                .map(s -> new SeriesStatDto(
                        s.getId(),
                        s.getTitle(),
                        s.getImagePath(),
                        countsBySeriesId.getOrDefault(s.getId(), 0L)
                ))
                .sorted((a, b) -> Long.compare(b.getSubscriberCount(), a.getSubscriberCount()))
                .toList();
    }

    /** Bitta serial bo'yicha oyma-oy sotuvlar: summa sotib olingan paytdagi narx bo'yicha hisoblanadi. */
    public SeriesMonthlyStatDto getSeriesMonthlyStatistics(Long seriesId) {
        Series series = seriesRepo.findById(seriesId).orElseThrow(SeriesNotFoundException::new);
        List<SeriesMonthlyStatDto.Month> months = paymentRepository.monthlyStatsBySeries(seriesId).stream()
                .map(row -> new SeriesMonthlyStatDto.Month(
                        (String) row[0],
                        ((Number) row[1]).longValue(),
                        ((Number) row[2]).longValue(),
                        ((Number) row[3]).longValue(),
                        ((Number) row[4]).longValue(),
                        ((Number) row[5]).longValue(),
                        ((Number) row[6]).longValue()))
                .toList();
        return new SeriesMonthlyStatDto(
                series.getId(),
                series.getTitle(),
                series.getImagePath(),
                movieAccessRepository.countActiveSubscribersBySeries(seriesId),
                months.stream().mapToLong(SeriesMonthlyStatDto.Month::getPurchases).sum(),
                months.stream().mapToLong(SeriesMonthlyStatDto.Month::getAmount).sum(),
                months.stream().mapToLong(SeriesMonthlyStatDto.Month::getPaidAmount).sum(),
                months.stream().mapToLong(SeriesMonthlyStatDto.Month::getManualAmount).sum(),
                months);
    }

    /** Barcha seriallar va tariflar bo'yicha jami hamda shu oydagi sotuvlar. */
    public SalesSummaryDto getSalesSummary() {
        Object[] row = paymentRepository.salesSummary().get(0);
        return new SalesSummaryDto(
                ((Number) row[0]).longValue(),
                ((Number) row[1]).longValue(),
                ((Number) row[2]).longValue(),
                ((Number) row[3]).longValue());
    }

    /** Telegram havolasi bo'sh bo'lsa — Telegram'da bepul qism yo'q, soni ham tozalanadi. */
    private static void applyTelegramFree(Series series, SeriesDto dto) {
        String url = dto.getTelegramFreeUrl() == null ? null : dto.getTelegramFreeUrl().trim();
        boolean hasUrl = url != null && !url.isEmpty();
        series.setTelegramFreeUrl(hasUrl ? url : null);
        Integer count = dto.getTelegramFreeCount();
        series.setTelegramFreeCount(hasUrl && count != null && count > 0 ? count : null);
    }
}
