package com.babynme.app.api.collections.dto;

import com.babynme.app.api.media.dto.MediaAlbumItemResponse;

import java.util.List;

public record CollectionMediaResponse(List<MediaAlbumItemResponse> medias, String nextCursor) {}
