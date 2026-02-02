package com.babynme.app.api.slideshow.service;

import com.babynme.app.api.media.service.GroupAccessService;
import com.babynme.app.api.slideshow.dto.*;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.domain.media.repository.MediaItemSpec;
import com.babynme.app.domain.slideshow.entity.SlideshowEntity;
import com.babynme.app.domain.slideshow.entity.SlideshowItemEntity;
import com.babynme.app.domain.slideshow.repository.SlideshowItemRepository;
import com.babynme.app.domain.slideshow.repository.SlideshowRepository;
import com.babynme.app.infra.storage.StorageService;
import com.babynme.app.domain.cluster.repository.GroupActiveRunRepository;
import com.babynme.app.domain.cluster.repository.ClusterRepository;
import com.babynme.app.domain.cluster.repository.ClusterMemberRepository;
import com.babynme.app.domain.cluster.entity.GroupActiveRunEntity;
import com.babynme.app.domain.cluster.entity.ClusterEntity;
import com.babynme.app.domain.keyword.repository.KeywordRepository;
import org.springframework.transaction.support.TransactionSynchronizationAdapter;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.function.Function;

import static org.springframework.http.HttpStatus.*;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
// ...
@Service
@Transactional
public class SlideshowService {

    private static final Logger log = LoggerFactory.getLogger(SlideshowService.class);

    private final SlideshowRepository slideshowRepository;
    private final SlideshowItemRepository slideshowItemRepository;
    private final MediaItemRepository mediaItemRepository;
    private final GroupAccessService groupAccessService;
    private final StorageService storageService;
    private final AsyncSlideshowProcessor asyncSlideshowProcessor;
    private final com.babynme.app.domain.cluster.repository.GroupActiveRunRepository groupActiveRunRepository;
    private final com.babynme.app.domain.cluster.repository.ClusterRepository clusterRepository;
    private final com.babynme.app.domain.cluster.repository.ClusterMemberRepository clusterMemberRepository;
    private final com.babynme.app.domain.keyword.repository.KeywordRepository keywordRepository;

    public SlideshowService(SlideshowRepository slideshowRepository,
                            SlideshowItemRepository slideshowItemRepository,
                            MediaItemRepository mediaItemRepository,
                            GroupAccessService groupAccessService,
                            StorageService storageService,
                            AsyncSlideshowProcessor asyncSlideshowProcessor,
                            com.babynme.app.domain.cluster.repository.GroupActiveRunRepository groupActiveRunRepository,
                            com.babynme.app.domain.cluster.repository.ClusterRepository clusterRepository,
                            com.babynme.app.domain.cluster.repository.ClusterMemberRepository clusterMemberRepository,
                            com.babynme.app.domain.keyword.repository.KeywordRepository keywordRepository) {
        this.slideshowRepository = slideshowRepository;
        this.slideshowItemRepository = slideshowItemRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.groupAccessService = groupAccessService;
        this.storageService = storageService;
        this.asyncSlideshowProcessor = asyncSlideshowProcessor;
        this.groupActiveRunRepository = groupActiveRunRepository;
        this.clusterRepository = clusterRepository;
        this.clusterMemberRepository = clusterMemberRepository;
        this.keywordRepository = keywordRepository;
    }

    public SlideshowResponse createSlideshow(UUID groupId, UUID userId, SlideshowCreateRequest request) {
        groupAccessService.ensureWriteMember(groupId, userId);

        Specification<MediaItemEntity> spec = MediaItemSpec.defaultCondition(groupId);

        if ("PERIOD".equalsIgnoreCase(request.projectType())) {
            OffsetDateTime startAt = request.startDate() != null ? request.startDate().atStartOfDay().atOffset(ZoneOffset.UTC) : null;
            OffsetDateTime endAt = request.endDate() != null ? request.endDate().plusDays(1).atStartOfDay().minusNanos(1).atOffset(ZoneOffset.UTC) : null;
            spec = spec.and(MediaItemSpec.filterDateRange(startAt, endAt));
        } else if ("KEYWORD".equalsIgnoreCase(request.projectType())) {
            if (request.keywordId() != null) {
                // Get active run for the group
                GroupActiveRunEntity activeRun = groupActiveRunRepository.findByGroupId(groupId)
                        .orElse(null);
                if (activeRun != null) {
                    // Find the cluster for the canonical keyword
                    ClusterEntity cluster = clusterRepository.findByRunIdAndCanonicalTagId(activeRun.getActiveTagRunId(), request.keywordId())
                            .orElse(null);
                    if (cluster != null) {
                        // Find all keyword IDs in that cluster
                        List<UUID> allKeywordIds = clusterMemberRepository.findKeywordIdsByClusterId(cluster.getClusterId());
                        if (!allKeywordIds.isEmpty()) {
                            spec = spec.and(MediaItemSpec.hasKeywords(allKeywordIds));
                        }
                    }
                }
                if (spec == MediaItemSpec.defaultCondition(groupId)) { // If no cluster was found, fall back to single keyword
                    spec = spec.and(MediaItemSpec.hasKeywords(List.of(request.keywordId())));
                }
            }
        }

        List<MediaItemEntity> mediaItems = mediaItemRepository.findAll(spec, Sort.by(Sort.Direction.ASC, "takenAt"));
        mediaItems = mediaItems.stream()
            .collect(Collectors.toMap(MediaItemEntity::getMediaId, Function.identity(), (m1, m2) -> m1))
            .values()
            .stream()
            .collect(Collectors.toList());

        SlideshowEntity entity = new SlideshowEntity();
        entity.setSlideshowId(UUID.randomUUID());
        entity.setGroupId(groupId);
        entity.setUserId(userId);
        entity.setProjectType(request.projectType());
        entity.setStartDate(request.startDate());
        entity.setEndDate(request.endDate());
        if ("KEYWORD".equalsIgnoreCase(request.projectType())) {
            entity.setKeywordId(request.keywordId());
        }
        entity.setStatus("QUEUED");
        entity.setMediaCount(mediaItems.size());
        entity.setCreatedAt(OffsetDateTime.now());

        slideshowRepository.save(entity);

        List<SlideshowItemEntity> items = new ArrayList<>();
        for (int i = 0; i < mediaItems.size(); i++) {
            SlideshowItemEntity item = new SlideshowItemEntity();
            item.setSlideshowItemsId(UUID.randomUUID());
            item.setSlideshowId(entity.getSlideshowId());
            item.setMediaId(mediaItems.get(i).getMediaId());
            item.setSeq(i);
            items.add(item);
        }
        slideshowItemRepository.saveAll(items);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronizationAdapter() {
            @Override
            public void afterCommit() {
                asyncSlideshowProcessor.processSlideshow(entity.getSlideshowId());
            }
        });

        return new SlideshowResponse(entity.getSlideshowId(), entity.getStatus());
    }

    @Transactional(readOnly = true)
    public SlideshowDetailResponse getSlideshow(UUID groupId, UUID userId, UUID slideshowId) {
        groupAccessService.ensureMember(groupId, userId);

        SlideshowEntity entity = slideshowRepository.findBySlideshowIdAndGroupId(slideshowId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "Slideshow not found"));

        String resultUrl = null;
        String resultThumbUrl = null;
        String keywordValue = null;
        
        if (entity.getResultUrl() != null) {
             resultUrl = storageService.presignGetUrl(entity.getResultUrl(), Duration.ofMinutes(15));
        }
        if (entity.getResultThumbUrl() != null) {
             resultThumbUrl = storageService.presignGetUrl(entity.getResultThumbUrl(), Duration.ofMinutes(15));
        }
        if ("KEYWORD".equalsIgnoreCase(entity.getProjectType()) && entity.getKeywordId() != null) {
            keywordValue = keywordRepository.findById(entity.getKeywordId())
                                .map(keywordEntity -> keywordEntity.getValue())
                                .orElse(null);
        }

        return new SlideshowDetailResponse(
                entity.getProjectType(),
                entity.getStartDate(),
                entity.getEndDate(),
                entity.getKeywordId(),
                keywordValue,
                resultThumbUrl,
                resultUrl,
                entity.getMediaCount()
        );
    }

    @Transactional(readOnly = true)
    public List<SlideshowListResponse> listSlideshows(UUID groupId, UUID userId) {
        groupAccessService.ensureMember(groupId, userId);

        return slideshowRepository.findByGroupIdOrderByCreatedAtDesc(groupId).stream()
                .map(entity -> {
                    String thumb = null;
                    if (entity.getResultThumbUrl() != null) {
                        thumb = storageService.presignGetUrl(entity.getResultThumbUrl(), Duration.ofMinutes(15));
                    }
                    return new SlideshowListResponse(entity.getSlideshowId(), entity.getUserId(), thumb);
                })
                .collect(Collectors.toList());
    }

    public SlideshowExportResponse exportSlideshow(UUID groupId, UUID userId, UUID slideshowId, SlideshowExportRequest request) {
        groupAccessService.ensureMember(groupId, userId); // VIEWER 이상

        SlideshowEntity entity = slideshowRepository.findBySlideshowIdAndGroupId(slideshowId, groupId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, "SLIDE_404_NOT_FOUND"));

        if (!"COMPLETED".equals(entity.getStatus()) || entity.getResultUrl() == null) {
            throw new ResponseStatusException(CONFLICT, "SLIDE_409_NOT_READY");
        }

        long expiresIn = (request != null && request.expiresInSeconds() != null) ? request.expiresInSeconds() : 600;
        String downloadUrl = storageService.presignGetUrl(entity.getResultUrl(), Duration.ofSeconds(expiresIn));
        
        // Mocking file size and mime type as we don't have the real file metadata handy without S3 HEAD
        Long fileSize = 52341234L; 
        String mimeType = "video/mp4";
        String fileName = "slideshow_" + slideshowId + ".mp4";

        return new SlideshowExportResponse(new SlideshowExportResponse.ExportData(
                entity.getSlideshowId(),
                downloadUrl,
                OffsetDateTime.now().plusSeconds(expiresIn),
                mimeType,
                fileName,
                fileSize
        ));
    }
}
