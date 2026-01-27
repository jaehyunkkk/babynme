package com.babynme.app.api.baby.dto;

import com.babynme.app.domain.baby.entity.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

import java.time.LocalDate;

@Getter
public class BabyUpdateRequest {
    @NotBlank(message = "Baby name is required")
    private String babyName;

    @NotNull(message = "Birth date is required")
    private LocalDate birthDate;

    @NotNull(message = "Gender is required")
    private Gender gender;
    
    // Optional: Used if client sends a URL string, but we prioritize MultipartFile
    private String pictureUrl; 
}