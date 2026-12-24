package com.example.movieapp.dto;

import com.example.movieapp.enums.Role;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Data
public class UserDto {
    private Long id;
    private String username;
    private String email;
    private Long userId;
    private Role role;
    private Long telegramChatId;
    private String telegramUsername;
    private Boolean subscription;
    private LocalDate subscriptionStartDate;
    private LocalDate subscriptionEndDate;
    private List<PlanSubscription> plans; // faol tarif obunalari
    private Long walletBalance; // ilova balansi (so'm)

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PlanSubscription {
        private Long planId;
        private String name;
        private LocalDate startDate;
        private LocalDate endDate;
    }
}
