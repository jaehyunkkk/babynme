package com.babynme.app.api.media;

import com.babynme.app.api.media.dto.MediaAlbumResponse;
import com.babynme.app.api.media.dto.MediaBatchResponse;
import com.babynme.app.api.media.dto.MediaCaptionRequest;
import com.babynme.app.api.media.dto.MediaDateUpdateRequest;
import com.babynme.app.api.media.dto.MediaDetailResponse;
import com.babynme.app.api.media.dto.MediaUploaderUpdateRequest;
import com.babynme.app.api.media.service.MediaService;
import com.babynme.app.config.security.CustomUserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping({"/api/v1"})
public class MediaController {
    private final MediaService mediaService;

    public MediaController(MediaService mediaService) {
        this.mediaService = mediaService;
    }

    @PostMapping(value = "/groups/{groupId}/media/batch", consumes = "multipart/form-data")
    public MediaBatchResponse uploadBatch(@PathVariable UUID groupId,
                                          @RequestPart("items") String itemsJson,
                                          @RequestPart("files") List<MultipartFile> files,
                                          @RequestHeader(value = "Idempotency-Key", required = false) UUID idempotencyKey,
                                          @AuthenticationPrincipal CustomUserPrincipal principal) {
        return mediaService.uploadBatch(groupId, principal.getUserId(), itemsJson, files, idempotencyKey);
    }

    @GetMapping("/groups/{groupId}/albums")
    public MediaAlbumResponse getAlbums(@PathVariable UUID groupId,
                                        @RequestParam(required = false) String cursor,
                                        @RequestParam(required = false) LocalDate startDate,
                                        @RequestParam(required = false) LocalDate endDate,
                                        @RequestParam(required = false) UUID babyId,
                                        @RequestParam(required = false) UUID filterByUserId,
                                        @AuthenticationPrincipal CustomUserPrincipal principal) {
        return mediaService.getAlbums(groupId, principal.getUserId(), cursor, startDate, endDate, babyId, filterByUserId);
    }

    @GetMapping("/groups/{groupId}/media/{mediaId}")
    public MediaDetailResponse getMedia(@PathVariable UUID groupId,
                                        @PathVariable UUID mediaId,
                                        @AuthenticationPrincipal CustomUserPrincipal principal) {
        return mediaService.getMediaDetail(groupId, principal.getUserId(), mediaId);
    }

    @PutMapping("/groups/{groupId}/media/{mediaId}/caption")
    public void updateCaption(@PathVariable UUID groupId,
                              @PathVariable UUID mediaId,
                              @RequestBody MediaCaptionRequest req,
                              @AuthenticationPrincipal CustomUserPrincipal principal) {
        mediaService.updateCaption(groupId, principal.getUserId(), mediaId, req);
    }

    @PutMapping("/groups/{groupId}/media/{mediaId}/taken-at")
    public void updateTakenAt(@PathVariable UUID groupId,
                              @PathVariable UUID mediaId,
                              @RequestBody MediaDateUpdateRequest req,
                              @AuthenticationPrincipal CustomUserPrincipal principal) {
        mediaService.updateTakenAt(groupId, principal.getUserId(), mediaId, req);
    }

    @PutMapping(value = "/groups/{groupId}/media/{mediaId}/files", consumes = "multipart/form-data")
    public void updateMediaFiles(@PathVariable UUID groupId,
                                 @PathVariable UUID mediaId,
                                 @RequestPart(value = "front", required = false) MultipartFile frontFile,
                                 @RequestPart(value = "rear", required = false) MultipartFile rearFile,
                                 @AuthenticationPrincipal CustomUserPrincipal principal) {
        mediaService.updateMediaFiles(groupId, principal.getUserId(), mediaId, frontFile, rearFile);
    }

    @PutMapping("/groups/{groupId}/media/{mediaId}/uploader")
    public void updateUploader(@PathVariable UUID groupId,
                               @PathVariable UUID mediaId,
                               @RequestBody MediaUploaderUpdateRequest req,
                               @AuthenticationPrincipal CustomUserPrincipal principal) {
        mediaService.updateUploader(groupId, principal.getUserId(), mediaId, req);
    }

    @DeleteMapping("/groups/{groupId}/media/{mediaId}")
    public void deleteMedia(@PathVariable UUID groupId,
                            @PathVariable UUID mediaId,
                            @AuthenticationPrincipal CustomUserPrincipal principal) {
        mediaService.deleteMedia(groupId, principal.getUserId(), mediaId);
    }

    @PostMapping("/groups/{groupId}/media/regenerate-thumbnails")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void regenerateThumbnails(@PathVariable UUID groupId,
                                     @AuthenticationPrincipal CustomUserPrincipal principal) {
        mediaService.regenerateThumbnails(groupId, principal.getUserId());
    }
}
