package com.tally.payload.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.time.LocalDateTime;

@Data
public class CustomerDto {
    private Long id;

    @NotBlank
    private String fullName;

    @Email
    private String email;

    private String phone;
    private LocalDateTime createdAt;
}
