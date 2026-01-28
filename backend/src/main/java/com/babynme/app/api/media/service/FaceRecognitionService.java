package com.babynme.app.api.media.service;

import com.babynme.app.domain.baby.entity.BabyEntity;
import com.babynme.app.domain.baby.repository.BabyRepository;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.infra.ai.FaceRecognitionClient;
import com.babynme.app.infra.ai.VerificationResult;
import com.babynme.app.infra.storage.StorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FaceRecognitionService {
    private static final Logger log = LoggerFactory.getLogger(FaceRecognitionService.class);

    private final BabyRepository babyRepository;
    private final MediaItemRepository mediaItemRepository;
    private final FaceRecognitionClient faceRecognitionClient;
    private final StorageService storageService;
    private final boolean faceRecognitionEnabled;

    public FaceRecognitionService(BabyRepository babyRepository,
                                  MediaItemRepository mediaItemRepository,
                                  FaceRecognitionClient faceRecognitionClient,
                                  StorageService storageService,
                                  @Value("${baby.face.recognition.enabled:false}") boolean faceRecognitionEnabled) {
        this.babyRepository = babyRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.faceRecognitionClient = faceRecognitionClient;
        this.storageService = storageService;
        this.faceRecognitionEnabled = faceRecognitionEnabled;
    }

    @Transactional
    public void identifyAndLinkBaby(UUID groupId, UUID mediaId) {
        if (!faceRecognitionEnabled) {
            log.info("Face recognition is disabled. Skipping for mediaId: {}", mediaId);
            return;
        }

        MediaItemEntity mediaItem = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElse(null);

        if (mediaItem == null) {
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
            byte[] uploadedPhotoBytes = storageService.download(mediaItem.getStorageUrl());
            if (uploadedPhotoBytes == null || uploadedPhotoBytes.length == 0) {
                log.warn("Uploaded media has no content for mediaId: {}", mediaId);
                return;
            }

            List<BabyEntity> eligibleBabies = new ArrayList<>();
            List<byte[]> eligibleBabyProfilePhotoBytes = new ArrayList<>();

            for (BabyEntity baby : babies) {
                if (baby.getPictureUrl() == null || baby.getPictureUrl().isBlank()) {
                    log.debug("Baby {} has no profile image. Skipping for face recognition.", baby.getId());
                    continue;
                }
                try {
                    byte[] profilePhotoBytes = storageService.download(baby.getPictureUrl());
                    if (profilePhotoBytes != null && profilePhotoBytes.length > 0) {
                        eligibleBabies.add(baby);
                        eligibleBabyProfilePhotoBytes.add(profilePhotoBytes);
                    }
                } catch (IOException e) {
                    log.warn("Failed to download profile image for babyId: {}. Skipping this baby for face recognition.", baby.getId(), e);
                }
            }

            if (eligibleBabies.isEmpty()) {
                log.info("No eligible babies with profile images found for groupId: {}. Skipping face recognition.", groupId);
                return;
            }

            List<VerificationResult> results = faceRecognitionClient.verifyFaces(uploadedPhotoBytes, eligibleBabyProfilePhotoBytes);

            BabyEntity identifiedBaby = null;
            double maxSimilarity = 0.0;
            // Assuming results correspond to the order of targetImages sent
            for (int i = 0; i < results.size(); i++) {
                VerificationResult result = results.get(i);
                // Consider a threshold for verification, e.g., result.similarity() > 0.7
                if (result.verified() && result.similarity() > maxSimilarity) { // Assuming a higher similarity means better match
                    maxSimilarity = result.similarity();
                    identifiedBaby = eligibleBabies.get(i);
                }
            }

            if (identifiedBaby != null) {
                mediaItem.setBabyId(identifiedBaby.getId());
                mediaItemRepository.save(mediaItem);
                log.info("Linked mediaId: {} to babyId: {} with similarity: {}", mediaId, identifiedBaby.getId(), maxSimilarity);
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
