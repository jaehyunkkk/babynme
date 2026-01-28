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



    @Transactional

    public void identifyAndLinkBaby(UUID groupId, UUID mediaId) {

        log.info("verify start");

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

            byte[] uploadedPhotoBytes = storageService.download(mediaItem.getStorageUrl());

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

                if (!babyMediaRepository.existsByBabyIdAndMediaId(identifiedBaby.getId(), mediaId)) {

                    try {

                        BabyMediaEntity babyMediaLink = new BabyMediaEntity();

                        babyMediaLink.setBabyMediaId(UUID.randomUUID());

                        babyMediaLink.setBabyId(identifiedBaby.getId());

                        babyMediaLink.setMediaId(mediaId);

                        babyMediaLink.setCreatedAt(OffsetDateTime.now());

                        babyMediaRepository.save(babyMediaLink);

                        log.info("Linked mediaId: {} to babyId: {} with similarity: {}", mediaId, identifiedBaby.getId(), maxSimilarity);

                    } catch (DataIntegrityViolationException e) {

                        log.warn("Race condition detected: Link between mediaId {} and babyId {} was created by another transaction. " +

                                 "Ignoring DataIntegrityViolationException.", mediaId, identifiedBaby.getId());

                    }

                } else {

                    log.info("Link between mediaId: {} and babyId: {} already exists. Skipping creation.", mediaId, identifiedBaby.getId());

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
