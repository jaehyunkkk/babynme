package com.babynme.app.api.media.service;

import com.babynme.app.api.ai.event.AiAnalysisNeededEvent;
import com.babynme.app.api.ai.service.AiEnqueueService;
import com.babynme.app.api.media.dto.MediaAlbumItemResponse;
import com.babynme.app.api.media.dto.MediaAlbumResponse;
import com.babynme.app.api.media.dto.MediaBatchFileResponse;
import com.babynme.app.api.media.dto.MediaBatchFilesResponse;
import com.babynme.app.api.media.dto.MediaBatchItemRequest;
import com.babynme.app.api.media.dto.MediaBatchItemResponse;
import com.babynme.app.api.media.dto.MediaBatchResponse;
import com.babynme.app.api.media.dto.MediaCaptionRequest;
import com.babynme.app.api.media.dto.MediaDetailResponse;
import com.babynme.app.api.media.dto.MediaUserSummary;
import com.babynme.app.api.media.dto.MediaDateUpdateRequest;
import com.babynme.app.api.media.dto.MediaUploaderUpdateRequest;
import com.babynme.app.api.media.event.FaceRecognitionNeededEvent;
import com.babynme.app.domain.group.repository.GroupMemberRepository;
import com.babynme.app.domain.idempotency.entity.IdempotencyRequestEntity;
import com.babynme.app.domain.idempotency.repository.IdempotencyRequestRepository;
import com.babynme.app.domain.media.entity.MediaFileEntity;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.entity.MediaFileEntity;
import com.babynme.app.domain.media.repository.MediaFileRepository;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.domain.media.repository.MediaItemSpec;
import com.babynme.app.domain.user.repository.UserRepository;
import com.babynme.app.infra.storage.StorageService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.coobird.thumbnailator.Thumbnails;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@Transactional
public class MediaService {
    private static final Logger log = LoggerFactory.getLogger(MediaService.class);

    private static final Duration MEDIA_URL_TTL = Duration.ofMinutes(15);
    private static final int PAGE_SIZE = 20;
    private static final DateTimeFormatter CURSOR_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final MediaItemRepository mediaItemRepository;
    private final MediaFileRepository mediaFileRepository;
    private final UserRepository userRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final IdempotencyRequestRepository idempotencyRepository;
    private final StorageService storageService;
    private final GroupAccessService groupAccessService;
    private final ObjectMapper objectMapper;
    private final AiEnqueueService aiEnqueueService;
    private final ApplicationEventPublisher eventPublisher;

    public MediaService(MediaItemRepository mediaItemRepository,
                        MediaFileRepository mediaFileRepository,
                        UserRepository userRepository,
                        GroupMemberRepository groupMemberRepository,
                        IdempotencyRequestRepository idempotencyRepository,
                        StorageService storageService,
                        GroupAccessService groupAccessService,
                        ObjectMapper objectMapper,
                        AiEnqueueService aiEnqueueService,
                        ApplicationEventPublisher eventPublisher) {
        this.mediaItemRepository = mediaItemRepository;
        this.mediaFileRepository = mediaFileRepository;
        this.userRepository = userRepository;
        this.groupMemberRepository = groupMemberRepository;
        this.idempotencyRepository = idempotencyRepository;
        this.storageService = storageService;
        this.groupAccessService = groupAccessService;
        this.objectMapper = objectMapper;
        this.aiEnqueueService = aiEnqueueService;
        this.eventPublisher = eventPublisher;
    }

    public MediaBatchResponse uploadBatch(UUID groupId,
                                          UUID userId,
                                          String itemsJson,
                                          List<MultipartFile> files,
                                          UUID idempotencyKey) {
        groupAccessService.ensureWriteMember(groupId, userId);

        Optional<MediaBatchResponse> cached = loadIdempotency(userId, groupId, idempotencyKey);
        if (cached.isPresent()) {
            return cached.get();
        }

        List<MediaBatchItemRequest> items = parseItems(itemsJson);
        Map<String, MultipartFile> fileMap = mapFiles(files);
        List<MediaBatchItemResponse> results = new ArrayList<>();
        OffsetDateTime now = OffsetDateTime.now();

        for (MediaBatchItemRequest item : items) {
            MediaBatchItemResponse result = handleItem(groupId, userId, item, fileMap, now);
            results.add(result);
        }

        int total = results.size();
        int successCount = 0;
        int failCount = 0;
        for (MediaBatchItemResponse item : results) {
            if ("SUCCESS".equals(item.status())) {
                successCount++;
            } else if ("FAILED".equals(item.status())) {
                failCount++;
            }
        }

        MediaBatchResponse response = new MediaBatchResponse(total, successCount, failCount, results);
        saveIdempotency(userId, groupId, idempotencyKey, response, now);
        return response;
    }

    @Transactional(readOnly = true)
    public MediaAlbumResponse getAlbums(UUID groupId,
                                        UUID userId,
                                        String cursor,
                                        LocalDate startDate,
                                        LocalDate endDate,
                                        UUID babyId,
                                        UUID filterByUserId) {
        groupAccessService.ensureMember(groupId, userId);

        OffsetDateTime cursorTakenAt = null;
        UUID cursorMediaId = null;
        if (cursor != null && !cursor.isBlank()) {
            Cursor parsed = parseCursor(cursor);
            cursorTakenAt = parsed.takenAt;
            cursorMediaId = parsed.mediaId;
        }

        OffsetDateTime startAt = null;
        OffsetDateTime endAt = null;
        if (startDate != null) {
            startAt = startDate.atStartOfDay().atOffset(ZoneOffset.UTC);
        }
        if (endDate != null) {
            LocalDateTime endOfDay = endDate.plusDays(1).atStartOfDay().minusNanos(1);
            endAt = endOfDay.atOffset(ZoneOffset.UTC);
        }

        if (startDate != null || endDate != null) {
            cursorTakenAt = null;
            cursorMediaId = null;
        }

        Specification<MediaItemEntity> spec = Specification.where(MediaItemSpec.defaultCondition(groupId))
                .and(MediaItemSpec.filterDateRange(startAt, endAt))
                .and(MediaItemSpec.withCursor(cursorTakenAt, cursorMediaId));

        if (babyId != null) {
            spec = spec.and(MediaItemSpec.hasBabyId(babyId));
        }

        if (filterByUserId != null) {
            spec = spec.and(MediaItemSpec.withUserId(filterByUserId));
        }

        Pageable pageable = PageRequest.of(0, PAGE_SIZE, Sort.by(
                Sort.Order.desc("takenAt"),
                Sort.Order.desc("mediaId")
        ));

        Page<MediaItemEntity> pageResult = mediaItemRepository.findAll(spec, pageable);
        List<MediaItemEntity> content = pageResult.getContent();

        Map<UUID, MediaSideUrls> sideUrls = loadSideUrls(content);
        List<MediaAlbumItemResponse> items = new ArrayList<>();
        for (MediaItemEntity item : content) {
            MediaUserSummary uploadedBy = userRepository.findByUserIdAndDeletedAtIsNull(item.getUserId())
                    .map(user -> new MediaUserSummary(
                            user.getUserId(),
                            user.getNickname(),
                            storageService.presignGetUrl(user.getProfileImageUrl(), MEDIA_URL_TTL)
                    ))
                    .orElse(null);
            MediaSideUrls sides = sideUrls.get(item.getMediaId());
            String rearKey = sides != null && sides.rearKey != null ? sides.rearKey : item.getStorageUrl();
            String rearThumbKey = sides != null && sides.rearThumbKey != null ? sides.rearThumbKey : item.getThumbUrl();
            String frontKey = sides != null ? sides.frontKey : null;
            String frontThumbKey = sides != null ? sides.frontThumbKey : null;
            Short orientation = item.getOrientation() != null ? item.getOrientation() : (short) -1;
            items.add(new MediaAlbumItemResponse(
                    item.getMediaId(),
                    item.getGroupId(),
                    uploadedBy,
                    item.getMediaType(),
                    storageService.presignGetUrl(rearThumbKey, MEDIA_URL_TTL),
                    storageService.presignGetUrl(rearKey, MEDIA_URL_TTL),
                    storageService.presignGetUrl(frontThumbKey, MEDIA_URL_TTL),
                    storageService.presignGetUrl(frontKey, MEDIA_URL_TTL),
                    item.getTakenAt(),
                    item.getCameraFacing(),
                    orientation,
                    item.getCaption(),
                    item.getCreatedAt(),
                    item.getUpdatedAt()
            ));
        }

        String nextCursor = null;
        if ((startDate == null && endDate == null) && content.size() == PAGE_SIZE) {
            MediaItemEntity last = content.get(content.size() - 1);
            nextCursor = formatCursor(last.getTakenAt(), last.getMediaId());
        }

        return new MediaAlbumResponse(items, nextCursor);
    }

    private Map<UUID, MediaSideUrls> loadSideUrls(List<MediaItemEntity> items) {
        Map<UUID, MediaSideUrls> map = new HashMap<>();
        if (items == null || items.isEmpty()) {
            return map;
        }
        List<UUID> mediaIds = items.stream().map(MediaItemEntity::getMediaId).toList();
        List<MediaFileEntity> files = mediaFileRepository.findByMediaIdIn(mediaIds);
        for (MediaFileEntity file : files) {
            if (file == null || file.getMediaId() == null) {
                continue;
            }
            MediaSideUrls side = map.computeIfAbsent(file.getMediaId(), k -> new MediaSideUrls());
            String variant = file.getVariant();
            if (variant == null) {
                continue;
            }
            if ("FRONT".equalsIgnoreCase(variant)) {
                side.frontKey = file.getStorageUrl();
                side.frontThumbKey = file.getThumbUrl();
            } else if ("REAR".equalsIgnoreCase(variant)) {
                side.rearKey = file.getStorageUrl();
                side.rearThumbKey = file.getThumbUrl();
            }
        }
        return map;
    }

    private static class MediaSideUrls {
        private String frontKey;
        private String rearKey;
        private String frontThumbKey;
        private String rearThumbKey;
    }

    @Transactional(readOnly = true)
    public MediaDetailResponse getMediaDetail(UUID groupId, UUID userId, UUID mediaId) {
        groupAccessService.ensureMember(groupId, userId);

        MediaItemEntity item = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Media not found"));

        MediaUserSummary uploadedBy = userRepository.findByUserIdAndDeletedAtIsNull(item.getUserId())
                .map(user -> new MediaUserSummary(
                        user.getUserId(),
                        user.getNickname(),
                        storageService.presignGetUrl(user.getProfileImageUrl(), MEDIA_URL_TTL)
                ))
                .orElse(null);

        List<MediaFileEntity> files = mediaFileRepository.findByMediaId(mediaId);
        String frontStorageUrl = null;
        String frontThumbUrl = null;
        String rearStorageUrl = item.getStorageUrl();
        String rearThumbUrl = item.getThumbUrl();

        for (MediaFileEntity file : files) {
            if ("FRONT".equalsIgnoreCase(file.getVariant())) {
                frontStorageUrl = file.getStorageUrl();
                frontThumbUrl = file.getThumbUrl();
            } else if ("REAR".equalsIgnoreCase(file.getVariant())) {
                rearStorageUrl = file.getStorageUrl();
                rearThumbUrl = file.getThumbUrl();
            }
        }

        return new MediaDetailResponse(
                item.getMediaId(),
                item.getGroupId(),
                uploadedBy,
                item.getMediaType(),
                storageService.presignGetUrl(rearStorageUrl, MEDIA_URL_TTL),
                storageService.presignGetUrl(rearThumbUrl, MEDIA_URL_TTL),
                storageService.presignGetUrl(frontStorageUrl, MEDIA_URL_TTL),
                storageService.presignGetUrl(frontThumbUrl, MEDIA_URL_TTL),
                item.getTakenAt(),
                item.getCameraFacing(),
                item.getOrientation(),
                item.getDurationMs(),
                item.getCaption(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
    }

    public void updateCaption(UUID groupId, UUID userId, UUID mediaId, MediaCaptionRequest req) {
        groupAccessService.ensureWriteMember(groupId, userId);

        MediaItemEntity item = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Media not found"));
        item.setCaption(req.caption());
        item.setUpdatedAt(OffsetDateTime.now());
        aiEnqueueService.enqueueCaptionAnalysis(groupId, mediaId, req.caption());
    }

    public void updateTakenAt(UUID groupId, UUID userId, UUID mediaId, MediaDateUpdateRequest req) {
        groupAccessService.ensureWriteMember(groupId, userId);

        if (req == null || req.takenAt() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "takenAt is required");
        }

        MediaItemEntity item = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Media not found"));
        item.setTakenAt(req.takenAt());
        item.setUpdatedAt(OffsetDateTime.now());
    }

    public void updateUploader(UUID groupId, UUID userId, UUID mediaId, MediaUploaderUpdateRequest req) {
        groupAccessService.ensureWriteMember(groupId, userId);

        if (req == null || req.userId() == null) {
            throw new ResponseStatusException(BAD_REQUEST, "userId is required");
        }

        userRepository.findByUserIdAndDeletedAtIsNull(req.userId())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "User not found"));

        boolean isMember = groupMemberRepository.findByGroupGroupIdAndUserUserId(groupId, req.userId()).isPresent();
        if (!isMember) {
            throw new ResponseStatusException(BAD_REQUEST, "User is not a member of the group");
        }

        MediaItemEntity item = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Media not found"));
        item.setUserId(req.userId());
        item.setUpdatedAt(OffsetDateTime.now());
    }

    public void updateMediaFiles(UUID groupId,
                                 UUID userId,
                                 UUID mediaId,
                                 MultipartFile frontFile,
                                 MultipartFile rearFile) {
        groupAccessService.ensureWriteMember(groupId, userId);

        boolean frontProvided = frontFile != null;
        boolean rearProvided = rearFile != null;
        if (!frontProvided && !rearProvided) {
            throw new ResponseStatusException(BAD_REQUEST, "front or rear file is required");
        }
        if (frontProvided && frontFile.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "front file is empty");
        }
        if (rearProvided && rearFile.isEmpty()) {
            throw new ResponseStatusException(BAD_REQUEST, "rear file is empty");
        }

        MediaItemEntity item = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Media not found"));

        OffsetDateTime now = OffsetDateTime.now();
        List<MediaFileEntity> files = mediaFileRepository.findByMediaId(mediaId);
        MediaFileEntity frontEntity = null;
        MediaFileEntity rearEntity = null;
        for (MediaFileEntity file : files) {
            if (file == null || file.getVariant() == null) {
                continue;
            }
            if ("FRONT".equalsIgnoreCase(file.getVariant())) {
                frontEntity = file;
            } else if ("REAR".equalsIgnoreCase(file.getVariant())) {
                rearEntity = file;
            }
        }

        UploadOutcome frontOutcome = null;
        UploadOutcome rearOutcome = null;
        if (frontProvided) {
            frontOutcome = uploadFile(groupId, mediaId, "front", frontFile, true);
            if (!"SUCCESS".equals(frontOutcome.status)) {
                throw new ResponseStatusException(BAD_REQUEST, "front file upload failed");
            }
        }
        if (rearProvided) {
            rearOutcome = uploadFile(groupId, mediaId, "rear", rearFile, true);
            if (!"SUCCESS".equals(rearOutcome.status)) {
                throw new ResponseStatusException(BAD_REQUEST, "rear file upload failed");
            }
        }

        if (frontOutcome != null) {
            if (frontEntity != null) {
                deleteStorageKeys(frontEntity.getStorageUrl(), frontEntity.getThumbUrl());
                frontEntity.setStorageUrl(frontOutcome.key);
                frontEntity.setThumbUrl(frontOutcome.thumbKey);
                frontEntity.setUpdatedAt(now);
                mediaFileRepository.save(frontEntity);
            } else {
                mediaFileRepository.save(buildMediaFile(mediaId, "FRONT", frontOutcome.key, frontOutcome.thumbKey, now));
            }
        }

        if (rearOutcome != null) {
            if (rearEntity != null) {
                deleteStorageKeys(rearEntity.getStorageUrl(), rearEntity.getThumbUrl());
                rearEntity.setStorageUrl(rearOutcome.key);
                rearEntity.setThumbUrl(rearOutcome.thumbKey);
                rearEntity.setUpdatedAt(now);
                mediaFileRepository.save(rearEntity);
            } else {
                deleteStorageKeys(item.getStorageUrl(), item.getThumbUrl());
                mediaFileRepository.save(buildMediaFile(mediaId, "REAR", rearOutcome.key, rearOutcome.thumbKey, now));
            }

            if ("SUCCESS".equals(rearOutcome.status)) {
                // Defer vision analysis until after commit so updated URLs are visible.
                enqueueVisionAnalysisAfterCommit(groupId, mediaId);
            }
        }

        String frontKey = frontOutcome != null ? frontOutcome.key : (frontEntity != null ? frontEntity.getStorageUrl() : null);
        String frontThumbKey = frontOutcome != null ? frontOutcome.thumbKey : (frontEntity != null ? frontEntity.getThumbUrl() : null);
        String rearKey = rearOutcome != null ? rearOutcome.key : (rearEntity != null ? rearEntity.getStorageUrl() : item.getStorageUrl());
        String rearThumbKey = rearOutcome != null ? rearOutcome.thumbKey : (rearEntity != null ? rearEntity.getThumbUrl() : item.getThumbUrl());

        String representativeKey = rearKey != null ? rearKey : frontKey;
        String representativeThumbKey = rearThumbKey != null ? rearThumbKey : frontThumbKey;

        item.setStorageUrl(representativeKey);
        item.setThumbUrl(representativeThumbKey);
        item.setCameraFacing(resolveCameraFacingForUpdate(frontKey != null, rearKey != null));
        item.setUpdatedAt(now);
        mediaItemRepository.save(item);
    }

    public void deleteMedia(UUID groupId, UUID userId, UUID mediaId) {
        groupAccessService.ensureWriteMember(groupId, userId);

        MediaItemEntity item = mediaItemRepository.findByMediaIdAndGroupIdAndDeletedAtIsNull(mediaId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Media not found"));
        OffsetDateTime now = OffsetDateTime.now();
        item.setDeletedAt(now);
        item.setUpdatedAt(now);
    }

    public void regenerateThumbnails(UUID groupId, UUID userId) {
        groupAccessService.ensureOwner(groupId, userId);
        doRegenerateThumbnails(groupId);
    }

    @Async
    public void doRegenerateThumbnails(UUID groupId) {
        log.info("Starting thumbnail regeneration for group: {}", groupId);
        List<MediaItemEntity> mediaItems = mediaItemRepository.findAll(MediaItemSpec.defaultCondition(groupId));
        for (MediaItemEntity item : mediaItems) {
            try {
                regenerateThumbnailForItem(item);
            } catch (Exception e) {
                log.error("Failed to regenerate thumbnail for media item: {}", item.getMediaId(), e);
            }
        }
        log.info("Finished thumbnail regeneration for group: {}", groupId);
    }

    @Transactional
    public String regenerateThumbnailForItem(MediaItemEntity item) throws IOException {
        boolean itemUpdated = false;
        if ((item.getThumbUrl() == null || item.getThumbUrl().isBlank()) && (item.getStorageUrl() != null && !item.getStorageUrl().isBlank())) {
            String thumbKey = generateAndSaveThumb(item.getStorageUrl());
            if (thumbKey != null) {
                item.setThumbUrl(thumbKey);
                itemUpdated = true;
            }
        }

        List<MediaFileEntity> files = mediaFileRepository.findByMediaId(item.getMediaId());
        for (MediaFileEntity file : files) {
            if ((file.getThumbUrl() == null || file.getThumbUrl().isBlank()) && (file.getStorageUrl() != null && !file.getStorageUrl().isBlank())) {
                String thumbKey = generateAndSaveThumb(file.getStorageUrl());
                if (thumbKey != null) {
                    file.setThumbUrl(thumbKey);
                    mediaFileRepository.save(file);
                }
            }
        }

        if (itemUpdated) {
            mediaItemRepository.save(item);
        }
        return item.getThumbUrl();
    }

    private String generateAndSaveThumb(String storageKey) throws IOException {
        byte[] originalData = storageService.download(storageKey);
        if (originalData == null) {
            return null;
        }

        String thumbKey = buildThumbKey(storageKey);
        ByteArrayOutputStream thumbOutputStream = new ByteArrayOutputStream();
        Thumbnails.of(new java.io.ByteArrayInputStream(originalData))
            .size(400, 400)
            .toOutputStream(thumbOutputStream);
        byte[] thumbData = thumbOutputStream.toByteArray();

        storageService.upload(thumbKey, thumbData);
        return thumbKey;
    }

    private MediaBatchItemResponse handleItem(UUID groupId,
                                              UUID userId,
                                              MediaBatchItemRequest item,
                                              Map<String, MultipartFile> fileMap,
                                              OffsetDateTime now) {
        String frontKey = item.files() != null && item.files().front() != null
                ? item.files().front().clientFileKey()
                : null;
        String rearKey = item.files() != null && item.files().rear() != null
                ? item.files().rear().clientFileKey()
                : null;

        boolean frontRequested = frontKey != null && !frontKey.isBlank();
        boolean rearRequested = rearKey != null && !rearKey.isBlank();

        MultipartFile frontFile = frontRequested ? fileMap.get(frontKey) : null;
        MultipartFile rearFile = rearRequested ? fileMap.get(rearKey) : null;

        if (!frontRequested && !rearRequested) {
            return new MediaBatchItemResponse(
                    item.clientMediaKey(),
                    "FAILED",
                    null,
                    null,
                    new MediaBatchFilesResponse(
                            new MediaBatchFileResponse("SKIPPED", null, null),
                            new MediaBatchFileResponse("SKIPPED", null, null)
                    )
            );
        }

        UUID mediaId = UUID.randomUUID();
        String mediaType = resolveMediaType(item.mediaType(), frontFile, rearFile, rearRequested);

        UploadOutcome frontOutcome = uploadFile(groupId, mediaId, "front", frontFile, frontRequested);
        UploadOutcome rearOutcome = uploadFile(groupId, mediaId, "rear", rearFile, rearRequested);

        boolean anySuccess = "SUCCESS".equals(frontOutcome.status) || "SUCCESS".equals(rearOutcome.status);
        String itemStatus = (("FAILED".equals(frontOutcome.status) && frontRequested)
                || ("FAILED".equals(rearOutcome.status) && rearRequested))
                ? "FAILED"
                : "SUCCESS";

        String coverThumbUrl = null;
        if (anySuccess) {
            MediaItemEntity mediaItem = new MediaItemEntity();
            mediaItem.setMediaId(mediaId);
            mediaItem.setGroupId(groupId);
            mediaItem.setUserId(userId);
            mediaItem.setMediaType(mediaType);
            mediaItem.setCaption(item.caption());
            mediaItem.setTakenAt(item.takenAt() != null ? item.takenAt() : now);
            mediaItem.setCameraFacing(resolveCameraFacing(item.cameraFacing(), frontRequested, rearRequested));
            Short orientation = item.orientation() != null ? item.orientation() : (short) -1;
            mediaItem.setOrientation(orientation);
            mediaItem.setCreatedAt(now);
            mediaItem.setUpdatedAt(now);

            String representativeKey = "SUCCESS".equals(rearOutcome.status) ? rearOutcome.key : frontOutcome.key;
            String representativeThumbKey = "SUCCESS".equals(rearOutcome.status) ? rearOutcome.thumbKey : frontOutcome.thumbKey;
            mediaItem.setStorageUrl(representativeKey);
            mediaItem.setThumbUrl(representativeThumbKey);
            mediaItemRepository.save(mediaItem);
            
            eventPublisher.publishEvent(new AiAnalysisNeededEvent(groupId, mediaId, item.caption()));
            eventPublisher.publishEvent(new FaceRecognitionNeededEvent(mediaId, groupId));
            log.info("Published AiAnalysisNeededEvent and FaceRecognitionNeededEvent for mediaId: {}", mediaId);

            if ("SUCCESS".equals(frontOutcome.status)) {
                mediaFileRepository.save(buildMediaFile(mediaId, "FRONT", frontOutcome.key, frontOutcome.thumbKey, now));
            }
            if ("SUCCESS".equals(rearOutcome.status)) {
                mediaFileRepository.save(buildMediaFile(mediaId, "REAR", rearOutcome.key, rearOutcome.thumbKey, now));
            }

            if (mediaItem.getThumbUrl() != null) {
                coverThumbUrl = storageService.presignGetUrl(mediaItem.getThumbUrl(), MEDIA_URL_TTL);
            }
        } else {
            mediaId = null;
            itemStatus = "FAILED";
        }

        MediaBatchFileResponse frontResponse = new MediaBatchFileResponse(
                frontOutcome.status,
                storageService.presignGetUrl(frontOutcome.key, MEDIA_URL_TTL),
                storageService.presignGetUrl(frontOutcome.thumbKey, MEDIA_URL_TTL)
        );
        MediaBatchFileResponse rearResponse = new MediaBatchFileResponse(
                rearOutcome.status,
                storageService.presignGetUrl(rearOutcome.key, MEDIA_URL_TTL),
                storageService.presignGetUrl(rearOutcome.thumbKey, MEDIA_URL_TTL)
        );

        return new MediaBatchItemResponse(
                item.clientMediaKey(),
                itemStatus,
                mediaId,
                coverThumbUrl,
                new MediaBatchFilesResponse(frontResponse, rearResponse)
        );
    }

    private MediaFileEntity buildMediaFile(UUID mediaId,
                                           String variant,
                                           String storageKey,
                                           String thumbKey,
                                           OffsetDateTime now) {
        MediaFileEntity file = new MediaFileEntity();
        file.setMediaId(mediaId);
        file.setVariant(variant);
        file.setStorageUrl(storageKey);
        file.setThumbUrl(thumbKey);
        file.setCreatedAt(now);
        file.setUpdatedAt(now);
        return file;
    }

    private UploadOutcome uploadFile(UUID groupId,
                                     UUID mediaId,
                                     String variant,
                                     MultipartFile file,
                                     boolean requested) {
        if (!requested) {
            return new UploadOutcome("SKIPPED", null, null);
        }
        if (file == null || file.isEmpty()) {
            return new UploadOutcome("FAILED", null, null);
        }
        String key = buildMediaKey(groupId, mediaId, variant, file.getOriginalFilename());
        String thumbKey = buildThumbKey(key);
        try {
            // Create thumbnail
            ByteArrayOutputStream thumbOutputStream = new ByteArrayOutputStream();
            Thumbnails.of(file.getInputStream())
                .size(400, 400)
                .toOutputStream(thumbOutputStream);
            byte[] thumbData = thumbOutputStream.toByteArray();

            // Upload original
            storageService.upload(key, file);
            // Upload thumbnail
            storageService.upload(thumbKey, thumbData);

            return new UploadOutcome("SUCCESS", key, thumbKey);
        } catch (IOException e) {
            log.error("File upload failed", e);
            return new UploadOutcome("FAILED", null, null);
        }
    }

    private static String buildThumbKey(String originalKey) {
        int dotIndex = originalKey.lastIndexOf('.');
        if (dotIndex == -1) {
            return originalKey + "_thumb";
        }
        return originalKey.substring(0, dotIndex) + "_thumb" + originalKey.substring(dotIndex);
    }

    private String resolveMediaType(String value,
                                       MultipartFile frontFile,
                                       MultipartFile rearFile,
                                       boolean rearRequested) {
        if (value != null && !value.isBlank()) {
            return value.toUpperCase();
        }
        return "UNKNOWN";
    }

    private List<MediaBatchItemRequest> parseItems(String itemsJson) {
        if (itemsJson == null || itemsJson.isBlank()) {
            throw new ResponseStatusException(BAD_REQUEST, "items is required");
        }
        try {
            if (itemsJson.trim().startsWith("[")) {
                return objectMapper.readValue(itemsJson, new TypeReference<List<MediaBatchItemRequest>>() {});
            }
            MediaBatchRequest wrapper = objectMapper.readValue(itemsJson, MediaBatchRequest.class);
            return wrapper.items() != null ? wrapper.items() : List.of();
        } catch (JsonProcessingException e) {
            throw new ResponseStatusException(BAD_REQUEST, "items parse failed");
        }
    }

    private Map<String, MultipartFile> mapFiles(List<MultipartFile> files) {
        Map<String, MultipartFile> map = new HashMap<>();
        if (files == null) {
            return map;
        }
        for (MultipartFile file : files) {
            if (file == null) {
                continue;
            }
            String key = file.getOriginalFilename();
            if (key == null || key.isBlank()) {
                key = file.getName();
            }
            if (key != null && !key.isBlank()) {
                map.put(key, file);
            }
        }
        return map;
    }

    private Optional<MediaBatchResponse> loadIdempotency(UUID userId, UUID groupId, UUID idempotencyKey) {
        if (idempotencyKey == null) {
            return Optional.empty();
        }
        return idempotencyRepository.findByUserIdAndGroupIdAndIdempotencyKey(userId, groupId, idempotencyKey)
                .filter(entry -> entry.getExpiresAt().isAfter(OffsetDateTime.now()))
                .map(entry -> {
                    try {
                        return objectMapper.readValue(entry.getResponseJson(), MediaBatchResponse.class);
                    } catch (JsonProcessingException e) {
                        return null;
                    }
                });
    }

    private void saveIdempotency(UUID userId,
                                 UUID groupId,
                                 UUID idempotencyKey,
                                 MediaBatchResponse response,
                                 OffsetDateTime now) {
        if (idempotencyKey == null) {
            return;
        }
        IdempotencyRequestEntity entry = new IdempotencyRequestEntity();
        entry.setUserId(userId);
        entry.setGroupId(groupId);
        entry.setIdempotencyKey(idempotencyKey);
        entry.setCreatedAt(now);
        entry.setExpiresAt(now.plusHours(24));
        try {
            entry.setResponseJson(objectMapper.writeValueAsString(response));
        } catch (JsonProcessingException e) {
            return;
        }
        idempotencyRepository.save(entry);
    }

    private static String buildMediaKey(UUID groupId, UUID mediaId, String variant, String originalFilename) {
        String extension = fileExtension(originalFilename);
        String side = "rear".equalsIgnoreCase(variant) || "REAR".equalsIgnoreCase(variant) ? "rear" : "front";
        return "groups/" + groupId + "/media/" + mediaId + "/" + side + "/" + UUID.randomUUID() + extension;
    }

    private static String resolveCameraFacing(String value, boolean frontRequested, boolean rearRequested) {
        if (value != null && !value.isBlank()) {
            return value.toUpperCase();
        }
        if (frontRequested && rearRequested) {
            return "DUAL";
        }
        if (frontRequested) {
            return "FRONT";
        }
        if (rearRequested) {
            return "REAR";
        }
        return "UNKNOWN";
    }

    private static String resolveCameraFacingForUpdate(boolean hasFront, boolean hasRear) {
        if (hasFront && hasRear) {
            return "DUAL";
        }
        if (hasFront) {
            return "FRONT";
        }
        if (hasRear) {
            return "REAR";
        }
        return "UNKNOWN";
    }

    private static String fileExtension(String originalFilename) {
        if (originalFilename == null) {
            return ".bin";
        }
        int idx = originalFilename.lastIndexOf('.');
        if (idx < 0 || idx == originalFilename.length() - 1) {
            return ".bin";
        }
        return originalFilename.substring(idx);
    }

    private static String formatCursor(OffsetDateTime takenAt, UUID mediaId) {
        if (takenAt == null || mediaId == null) {
            return null;
        }
        String ts = CURSOR_FORMATTER.format(takenAt.atZoneSameInstant(ZoneOffset.UTC));
        return ts + "_" + mediaId;
    }

    private void enqueueVisionAnalysisAfterCommit(UUID groupId, UUID mediaId) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    aiEnqueueService.enqueueVisionAnalysis(groupId, mediaId);
                    log.info("Enqueued vision analysis after commit. mediaId={}", mediaId);
                }
            });
            return;
        }
        aiEnqueueService.enqueueVisionAnalysis(groupId, mediaId);
        log.info("Enqueued vision analysis (no tx sync). mediaId={}", mediaId);
    }


    private static Cursor parseCursor(String cursor) {
        String[] parts = cursor.split("_", 2);
        if (parts.length != 2) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid cursor");
        }
        try {
            LocalDateTime ts = LocalDateTime.parse(parts[0], CURSOR_FORMATTER);
            OffsetDateTime takenAt = OffsetDateTime.of(ts, ZoneOffset.UTC);
            UUID mediaId = UUID.fromString(parts[1]);
            return new Cursor(takenAt, mediaId);
        } catch (Exception e) {
            throw new ResponseStatusException(BAD_REQUEST, "Invalid cursor");
        }
    }

    private record UploadOutcome(String status, String key, String thumbKey) {}

    private record Cursor(OffsetDateTime takenAt, UUID mediaId) {}

    private record MediaBatchRequest(List<MediaBatchItemRequest> items) {}

    private void deleteStorageKeys(String... keys) {
        if (keys == null) {
            return;
        }
        for (String key : keys) {
            if (key == null || key.isBlank()) {
                continue;
            }
            try {
                storageService.delete(key);
            } catch (Exception e) {
                log.warn("Failed to delete storage key: {}", key, e);
            }
        }
    }
}
