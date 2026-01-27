package com.babynme.app.api.baby.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.util.List;

@Getter
@AllArgsConstructor
public class BabyListResponse {
    private List<BabyResponse> babies;
}
