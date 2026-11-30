package com.example.movieapp.dto;

import com.example.movieapp.enums.Role;
import lombok.Data;

import java.time.LocalDate;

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
}
