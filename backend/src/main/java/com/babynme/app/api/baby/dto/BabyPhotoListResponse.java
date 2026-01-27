package com.babynme.app.api.baby.dto;

import java.util.List;

public record BabyPhotoListResponse(
    List<BabyPhotoItemResponse> medias,
    String nextCursor
) {}
