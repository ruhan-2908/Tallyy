package com.tally.payload.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ProfileUpdateDto {
    @NotBlank
    @Size(max = 120)
    private String fullName;

    @Size(max = 32)
    private String phone;
}
