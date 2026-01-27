package com.babynme.app.api.media.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MediaBatchFilesRequest(MediaBatchFileRequest front, MediaBatchFileRequest rear) {}
