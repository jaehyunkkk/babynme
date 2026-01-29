package com.babynme.app.api.slideshow;

import com.babynme.app.api.slideshow.dto.*;
import com.babynme.app.api.slideshow.service.SlideshowService;
import com.babynme.app.config.security.CustomUserPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups/{groupId}/slideshows")
public class SlideshowController {

    private final SlideshowService slideshowService;

    public SlideshowController(SlideshowService slideshowService) {
        this.slideshowService = slideshowService;
    }

    @PostMapping
    public SlideshowResponse createSlideshow(@PathVariable UUID groupId,
                                             @RequestBody SlideshowCreateRequest request,
                                             @AuthenticationPrincipal CustomUserPrincipal principal) {
        return slideshowService.createSlideshow(groupId, principal.getUserId(), request);
    }

    @GetMapping("/{slideshowId}")
    public SlideshowDetailResponse getSlideshow(@PathVariable UUID groupId,
                                                @PathVariable UUID slideshowId,
                                                @AuthenticationPrincipal CustomUserPrincipal principal) {
        return slideshowService.getSlideshow(groupId, principal.getUserId(), slideshowId);
    }

    @GetMapping
    public List<SlideshowListResponse> listSlideshows(@PathVariable UUID groupId,
                                                      @AuthenticationPrincipal CustomUserPrincipal principal) {
        return slideshowService.listSlideshows(groupId, principal.getUserId());
    }

    @PostMapping("/{slideshowId}/export")
    public SlideshowExportResponse exportSlideshow(@PathVariable UUID groupId,
                                                   @PathVariable UUID slideshowId,
                                                   @RequestBody(required = false) SlideshowExportRequest request,
                                                   @AuthenticationPrincipal CustomUserPrincipal principal) {
        return slideshowService.exportSlideshow(groupId, principal.getUserId(), slideshowId, request);
    }
}
