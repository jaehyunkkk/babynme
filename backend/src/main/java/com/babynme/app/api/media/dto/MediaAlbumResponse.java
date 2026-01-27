package com.babynme.app.api.media.dto;

import java.util.List;

public record MediaAlbumResponse(List<MediaAlbumItemResponse> items, String nextCursor) {}
