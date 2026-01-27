package com.babynme.app.api.media.dto;

import java.util.UUID;

public record MediaCaptionResponse(UUID mediaId, String caption) {}
