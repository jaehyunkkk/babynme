package com.babynme.app.api.baby.dto;

import com.babynme.app.domain.baby.entity.Gender;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;

import java.time.LocalDate;

@Getter
public class BabyCreateRequest {
    @NotBlank(message = "Baby name is required")
    private String babyName;

    @NotNull(message = "Birth date is required")
    private LocalDate birthDate;

    @NotNull(message = "Gender is required")
    private Gender gender;
}