package com.babynme.app.api.media.service;

import com.babynme.app.domain.baby.entity.BabyEntity;
import com.babynme.app.domain.baby.entity.BabyMediaEntity;
import com.babynme.app.domain.baby.repository.BabyMediaRepository;
import com.babynme.app.domain.baby.repository.BabyRepository;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.infra.ai.FaceRecognitionClient;
import com.babynme.app.infra.ai.VerificationResult;
import com.babynme.app.infra.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException; // 추가된 임포트
import org.springframework.resilience.annotation.Retryable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class FaceRecognitionService {
    private static final Logger log = LoggerFactory.getLogger(FaceRecognitionService.class);

    private final BabyRepository babyRepository;
    private final MediaItemRepository mediaItemRepository;
    private final FaceRecognitionClient faceRecognitionClient;
    private final StorageService storageService;
    private final BabyMediaRepository babyMediaRepository;
    private final boolean faceRecognitionEnabled;

    public FaceRecognitionService(BabyRepository babyRepository,
                                  MediaItemRepository mediaItemRepository,
                                  FaceRecognitionClient faceRecognitionClient,
                                  StorageService storageService,
                                  BabyMediaRepository babyMediaRepository,
                                  @Value("${baby.face.recognition.enabled:false}") boolean faceRecognitionEnabled) {
        this.babyRepository = babyRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.faceRecognitionClient = faceRecognitionClient;
        this.storageService = storageService;
        this.babyMediaRepository = babyMediaRepository;
        this.faceRecognitionEnabled = faceRecognitionEnabled;
    }

    @Retryable(
            retryFor = ObjectOptimisticLockingFailureException.class,
            maxAttempts = 3,
            backoff = @Backoff(delay = 100)
    )
    @Transactional
    public void identifyAndLinkBaby(UUID groupId, UUID mediaId) {
        log.info("verify start");
        if (!faceRecognitionEnabled) {
            log.info("Face recognition is disabled. Skipping for mediaId: {}", mediaId);
            return;
        }

        // 1. 초기 조회 (읽기 전용 목적, 이미지는 변하지 않으므로 여기서 조회한 URL 사용)
        MediaItemEntity initialMediaItem = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElse(null);

        if (initialMediaItem == null) {
            log.warn("MediaItem not found for mediaId: {} and groupId: {}", mediaId, groupId);
            return;
        }

        List<BabyEntity> babies = babyRepository.findByGroup_GroupId(groupId);
        if (babies.isEmpty()) {
            log.info("No babies found for groupId: {}. Skipping face recognition.", groupId);
            return;
        }

        try {
            // Get the newly uploaded photo's content
            byte[] uploadedPhotoBytes = storageService.download(initialMediaItem.getStorageUrl());
            if (uploadedPhotoBytes == null || uploadedPhotoBytes.length == 0) {
                log.warn("Uploaded media has no content for mediaId: {}", mediaId);
                return;
            }

            List<BabyEntity> eligibleBabies = new ArrayList<>();
            List<byte[]> eligibleBabyProfilePhotoBytes = new ArrayList<>();

            for (BabyEntity baby : babies) {
                String pictureUrl = baby.getPictureUrl();
                log.info("Checking baby: {}, Picture URL: {}", baby.getId(), pictureUrl);

                if (pictureUrl == null || pictureUrl.isBlank()) {
                    log.debug("Baby {} has no profile image URL. Skipping.", baby.getId());
                    continue;
                }
                try {
                    byte[] profilePhotoBytes = storageService.download(pictureUrl);
                    if (profilePhotoBytes != null && profilePhotoBytes.length > 0) {
                        log.info("Successfully downloaded profile image for baby: {}", baby.getId());
                        eligibleBabies.add(baby);
                        eligibleBabyProfilePhotoBytes.add(profilePhotoBytes);
                    } else {
                        log.warn("Downloaded profile image for baby {} is null or empty. URL: {}", baby.getId(), pictureUrl);
                    }
                } catch (IOException e) {
                    log.error("Failed to download profile image for baby: {}. URL: {}", baby.getId(), pictureUrl, e);
                }
            }

            if (eligibleBabies.isEmpty()) {
                log.info("No eligible babies with profile images found for groupId: {}. Skipping face recognition.", groupId);
                return;
            }

            // --- AI 분석 수행 (시간이 소요됨) ---
            List<VerificationResult> results = faceRecognitionClient.verifyFaces(uploadedPhotoBytes, eligibleBabyProfilePhotoBytes);

            BabyEntity identifiedBaby = null;
            double maxSimilarity = 0.0;
            for (int i = 0; i < results.size(); i++) {
                VerificationResult result = results.get(i);
                if (result.isVerified() && result.getSimilarity() > maxSimilarity) {
                    maxSimilarity = result.getSimilarity();
                    identifiedBaby = eligibleBabies.get(i);
                }
            }

            if (identifiedBaby != null) {
                // [Method 1 적용] 저장 직전에 부모 엔티티 및 상태를 최신으로 다시 조회 (Reload)
                // AI 분석 동안 데이터가 변했을 수 있으므로, 영속성 컨텍스트를 최신 상태로 맞춥니다.

                UUID targetBabyId = identifiedBaby.getId();

                // 1. 미디어 아이템 재조회 (락 충돌 방지: 부모 엔티티의 버전 불일치 방지)
                if (!mediaItemRepository.existsById(mediaId)) {
                    log.warn("MediaItem {} was deleted during processing. Skipping link.", mediaId);
                    return;
                }

                // 2. 관계 존재 여부 최종 확인
                if (!babyMediaRepository.existsByBabyIdAndMediaId(targetBabyId, mediaId)) {
                    try {
                        BabyMediaEntity babyMediaLink = new BabyMediaEntity();
                        babyMediaLink.setBabyMediaId(UUID.randomUUID());

                        // 단순 ID 세팅이 아니라, 필요하다면 fresh entity를 로딩해서 set 할 수도 있음.
                        // 여기서는 ID 기반 매핑이라 가정하고 진행하되, 위에서 존재 여부를 체크함.
                        babyMediaLink.setBabyId(targetBabyId);
                        babyMediaLink.setMediaId(mediaId);
                        babyMediaLink.setCreatedAt(OffsetDateTime.now());

                        babyMediaRepository.save(babyMediaLink);
                        log.info("Linked mediaId: {} to babyId: {} with similarity: {}", mediaId, targetBabyId, maxSimilarity);

                    } catch (ObjectOptimisticLockingFailureException oe) {
                        // 재조회 후 저장 시도했으나 여전히 충돌난 경우 (극히 드묾)
                        log.warn("Optimistic locking failure during save. The record might have been modified concurrently.", oe);
                    } catch (DataIntegrityViolationException e) {
                        log.warn("Race condition detected: Link between mediaId {} and babyId {} was created by another transaction. " +
                                "Ignoring DataIntegrityViolationException.", mediaId, targetBabyId);
                    }
                } else {
                    log.info("Link between mediaId: {} and babyId: {} already exists. Skipping creation.", mediaId, targetBabyId);
                }
            } else {
                log.info("No baby identified for mediaId: {}", mediaId);
            }

        } catch (IOException e) {
            log.error("Error processing media for face recognition for mediaId: {}", mediaId, e);
        } catch (Exception e) {
            log.error("An unexpected error occurred during face recognition for mediaId: {}", mediaId, e);
        }
    }
}