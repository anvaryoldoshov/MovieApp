package com.example.movieapp.service;

import com.example.movieapp.dto.PageResponse;
import com.example.movieapp.dto.UserDto;
import com.example.movieapp.entities.User;
import com.example.movieapp.entities.UserDevice;
import com.example.movieapp.enums.Role;
import com.example.movieapp.exception.UserNotFoundException;
import com.example.movieapp.mapper.UserMapper;
import com.example.movieapp.repository.MovieAccessRepository;
import com.example.movieapp.repository.PaymentRepository;
import com.example.movieapp.repository.RefreshTokenRepository;
import com.example.movieapp.repository.UserDeviceRepository;
import com.example.movieapp.repository.UserPlanSubscriptionRepo;
import com.example.movieapp.repository.UserRepo;
import com.example.movieapp.entities.UserPlanSubscription;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UserService {
    private final UserRepo userRepo;
    private final CommentService commentService;
    private final ReminderService reminderService;
    private final UserMapper userMapper;
    private final RefreshTokenRepository refreshTokenRepository;
    private final UserDeviceRepository userDeviceRepository;
    private final WalletService walletService;
    private final MovieAccessRepository movieAccessRepository;
    private final PaymentRepository paymentRepository;
    private final UserPlanSubscriptionRepo userPlanSubscriptionRepo;

    public User getUserByEmail(String email) {
        Optional<User> byEmail = userRepo.findByEmail(email);
        return byEmail.orElse(null);
    }

    public ResponseEntity<UserDto> updateUser(Long id, UserDto userDto) {
        Optional<User> optionalUser = userRepo.findById(id);
        if (!optionalUser.isPresent()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body(null);
        }

        User user = optionalUser.get();
        user.setUsername(userDto.getUsername());
        user.setEmail(userDto.getEmail());

        User updatedUser = userRepo.save(user);

        return ResponseEntity.ok(userMapper.toDto(updatedUser));
    }

    public ResponseEntity<List<UserDto>> getAllUsers() {
        List<User> users = userRepo.findAll();
        java.util.Map<Long, List<UserPlanSubscription>> subsByUser = userPlanSubscriptionRepo.findAllWithUserAndPlan().stream()
                .collect(Collectors.groupingBy(s -> s.getUser().getId()));
        List<UserDto> userDtos = users.stream()
                .map(u -> withPlans(userMapper.toDto(u), subsByUser.getOrDefault(u.getId(), List.of())))
                .collect(Collectors.toList());
        return ResponseEntity.ok(userDtos);
    }

    public PageResponse<UserDto> getUsersPage(int page, int size, String search) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 200), Sort.by(Sort.Direction.DESC, "id"));
        String term = search == null ? "" : search.trim().toLowerCase();
        Page<User> users;
        if (term.isEmpty()) {
            users = userRepo.findAll(pageable);
        } else {
            Long num = term.matches("\\d{1,18}") ? Long.valueOf(term) : -1L;
            String like = "%" + term + "%";
            String tgLike = "%" + term.replaceFirst("^@", "") + "%";
            users = userRepo.search(num, like, tgLike, pageable);
        }
        List<Long> ids = users.getContent().stream().map(User::getId).toList();
        java.util.Map<Long, List<UserPlanSubscription>> subsByUser = ids.isEmpty()
                ? java.util.Map.of()
                : userPlanSubscriptionRepo.findWithPlanByUserIds(ids).stream()
                    .collect(Collectors.groupingBy(s -> s.getUser().getId()));
        java.util.Map<Long, Long> balances = walletService.balancesOf(ids);
        List<UserDto> content = users.getContent().stream()
                .map(u -> {
                    UserDto dto = withPlans(userMapper.toDto(u), subsByUser.getOrDefault(u.getId(), List.of()));
                    dto.setWalletBalance(balances.getOrDefault(u.getId(), 0L));
                    return dto;
                })
                .toList();
        return new PageResponse<>(content, users.getNumber(), users.getSize(), users.getTotalElements(), users.getTotalPages());
    }

    public ResponseEntity<UserDto> getUserById(long id) {
        User user = userRepo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        UserDto dto = withPlans(userMapper.toDto(user), userPlanSubscriptionRepo.findByUser_Id(user.getId()));
        dto.setWalletBalance(walletService.balanceOf(user.getId()));
        return ResponseEntity.ok().body(dto);
    }

    public ResponseEntity<?> makeAdmin(Long userId) {
        User user = userRepo.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User topilmadi"));
        user.setRole(Role.ADMIN);
        userRepo.save(user);
        return ResponseEntity.ok("Foydalanuvchi admin qilindi");
    }

    @Transactional
    public void deleteAccountByEmail(String email) {
        User user = userRepo.findByEmail(email).orElseThrow(UserNotFoundException::new);
        deleteAccountData(user);
    }

    public void assertUserExistsByEmail(String email) {
        userRepo.findByEmail(email).orElseThrow(UserNotFoundException::new);
    }

    public void updateFcmToken(String email, String fcmToken) {
        User user = userRepo.findByEmail(email).orElseThrow(UserNotFoundException::new);
        UserDevice device = userDeviceRepository.findByUser(user).orElseThrow(UserNotFoundException::new);
        device.setFcmToken(fcmToken);
        userDeviceRepository.save(device);
    }

    private static UserDto withPlans(UserDto dto, List<UserPlanSubscription> subs) {
        java.time.LocalDate today = java.time.LocalDate.now();
        dto.setPlans(subs.stream()
                .filter(s -> s.isActiveOn(today))
                .map(s -> UserDto.PlanSubscription.builder()
                        .planId(s.getPlan().getId())
                        .name(s.getPlan().getName())
                        .startDate(s.getStartDate())
                        .endDate(s.getEndDate())
                        .build())
                .toList());
        return dto;
    }

    private void deleteAccountData(User user) {
        refreshTokenRepository.deleteByUser(user);
        userDeviceRepository.deleteByUser(user);
        movieAccessRepository.deleteByUserId(user.getId());
        userPlanSubscriptionRepo.deleteAll(userPlanSubscriptionRepo.findByUser_Id(user.getId()));
        walletService.deleteForUser(user.getId());
        paymentRepository.deleteByUserId(user.getId());
        commentService.deleteByUser(user.getId());
        reminderService.deleteByUser(user.getId());
        userRepo.delete(user);
    }
}
