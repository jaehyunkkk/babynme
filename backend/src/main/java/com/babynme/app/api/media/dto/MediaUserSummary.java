package com.babynme.app.api.media.dto;

import java.util.UUID;

public record MediaUserSummary(UUID userId, String nickname, String profileImageUrl) {}
