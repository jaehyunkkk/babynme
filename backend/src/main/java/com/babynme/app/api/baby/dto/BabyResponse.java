package com.babynme.app.api.baby.dto;

import com.babynme.app.domain.baby.entity.BabyEntity;
import com.babynme.app.domain.baby.entity.Gender;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.UUID;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BabyResponse {
    private UUID babyId;
    private String babyName;
    private LocalDate birthDate;
    private Gender gender;
    private String pictureUrl;

    public static BabyResponse from(BabyEntity baby) {
        return BabyResponse.builder()
                .babyId(baby.getId())
                .babyName(baby.getBabyName())
                .birthDate(baby.getBirthDate())
                .gender(baby.getGender())
                .pictureUrl(baby.getPictureUrl())
                .build();
    }
}