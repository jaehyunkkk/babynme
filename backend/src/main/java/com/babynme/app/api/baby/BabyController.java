package com.babynme.app.api.baby;

import com.babynme.app.api.baby.dto.BabyCreateRequest;
import com.babynme.app.api.baby.dto.BabyListResponse;
import com.babynme.app.api.baby.dto.BabyPhotoListResponse;
import com.babynme.app.api.baby.dto.BabyResponse;
import com.babynme.app.api.baby.dto.BabyUpdateRequest;
import com.babynme.app.api.baby.service.BabyService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/groups/{groupId}/babies")
public class BabyController {

    private final BabyService babyService;

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<BabyResponse> createBaby(@PathVariable UUID groupId,
                                                   @RequestPart("data") @Valid BabyCreateRequest request,
                                                   @RequestPart(value = "baby_picture", required = false) MultipartFile image,
                                                   @AuthenticationPrincipal(expression = "userId") UUID userId) {
        return ResponseEntity.ok(babyService.createBaby(groupId, request, image, userId));
    }

    @GetMapping
    public ResponseEntity<BabyListResponse> getBabies(@PathVariable UUID groupId,
                                                      @AuthenticationPrincipal(expression = "userId") UUID userId) {
        return ResponseEntity.ok(babyService.getBabies(groupId, userId));
    }

    @GetMapping("/{babyId}/photos")
    public ResponseEntity<BabyPhotoListResponse> getBabyPhotos(@PathVariable UUID groupId,
                                                               @PathVariable UUID babyId,
                                                               @RequestParam(required = false) String cursor,
                                                               @AuthenticationPrincipal(expression = "userId") UUID userId) {
        return ResponseEntity.ok(babyService.getBabyPhotos(groupId, babyId, cursor, userId));
    }

    @PutMapping(value = "/{babyId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Void> updateBaby(@PathVariable UUID groupId,
                                           @PathVariable UUID babyId,
                                           @RequestPart("data") @Valid BabyUpdateRequest request,
                                           @RequestPart(value = "baby_picture", required = false) MultipartFile image,
                                           @AuthenticationPrincipal(expression = "userId") UUID userId) {
        babyService.updateBaby(groupId, babyId, request, image, userId);
        return ResponseEntity.ok().build();
    }

    @DeleteMapping("/{babyId}")
    public ResponseEntity<Void> deleteBaby(@PathVariable UUID groupId,
                                           @PathVariable UUID babyId,
                                           @AuthenticationPrincipal(expression = "userId") UUID userId) {
        babyService.deleteBaby(groupId, babyId, userId);
        return ResponseEntity.ok().build();
    }
}