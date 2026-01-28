package com.babynme.app.api.collections.service;

import com.babynme.app.api.collections.dto.CollectionKeywordResponse;
import com.babynme.app.api.collections.dto.CollectionMediaResponse;
import com.babynme.app.api.collections.dto.CollectionsResponse;
import com.babynme.app.api.media.dto.MediaAlbumItemResponse;
import com.babynme.app.api.media.service.GroupAccessService;
import com.babynme.app.domain.cluster.entity.ClusterEntity;
import com.babynme.app.domain.cluster.entity.GroupActiveRunEntity;
import com.babynme.app.domain.cluster.repository.ClusterMemberRepository;
import com.babynme.app.domain.cluster.repository.ClusterRepository;
import com.babynme.app.domain.cluster.repository.GroupActiveRunRepository;
import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.domain.keyword.repository.KeywordRepository;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.infra.storage.StorageService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class CollectionQueryService {
    private static final Duration MEDIA_URL_TTL = Duration.ofMinutes(15);
    private static final int PAGE_SIZE = 20;
    private static final DateTimeFormatter CURSOR_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private final GroupAccessService groupAccessService;
    private final GroupActiveRunRepository groupActiveRunRepository;
    private final ClusterRepository clusterRepository;
    private final ClusterMemberRepository clusterMemberRepository;
    private final KeywordRepository keywordRepository;
    private final MediaItemRepository mediaItemRepository;
    private final StorageService storageService;

    public CollectionQueryService(GroupAccessService groupAccessService,
                                  GroupActiveRunRepository groupActiveRunRepository,
                                  ClusterRepository clusterRepository,
                                  ClusterMemberRepository clusterMemberRepository,
                                  KeywordRepository keywordRepository,
                                  MediaItemRepository mediaItemRepository,
                                  StorageService storageService) {
        this.groupAccessService = groupAccessService;
        this.groupActiveRunRepository = groupActiveRunRepository;
        this.clusterRepository = clusterRepository;
        this.clusterMemberRepository = clusterMemberRepository;
        this.keywordRepository = keywordRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.storageService = storageService;
    }

    public CollectionsResponse getCollections(UUID groupId, UUID userId, String type, int limit) {
        groupAccessService.ensureMember(groupId, userId);
        if (type != null && !"TAG".equalsIgnoreCase(type)) {
            return new CollectionsResponse(List.of());
        }
        UUID activeTagRunId = groupActiveRunRepository.findByGroupId(groupId)
                .map(GroupActiveRunEntity::getActiveTagRunId)
                .orElse(null);
        if (activeTagRunId == null) {
            return new CollectionsResponse(List.of());
        }

        List<ClusterEntity> clusters = clusterRepository.findTopByRunIdAndSizeCount(
                activeTagRunId, 5, PageRequest.of(0, Math.max(limit, 1))
        );
        if (clusters.isEmpty()) {
            return new CollectionsResponse(List.of());
        }

        List<UUID> keywordIds = new ArrayList<>();
        for (ClusterEntity cluster : clusters) {
            if (cluster.getCanonicalTagId() != null) {
                keywordIds.add(cluster.getCanonicalTagId());
            }
        }
        Map<UUID, KeywordEntity> keywordMap = new HashMap<>();
        if (!keywordIds.isEmpty()) {
            for (KeywordEntity keyword : keywordRepository.findAllById(keywordIds)) {
                keywordMap.put(keyword.getKeywordId(), keyword);
            }
        }

        List<CollectionKeywordResponse> responses = new ArrayList<>();
        for (ClusterEntity cluster : clusters) {
            KeywordEntity keyword = keywordMap.get(cluster.getCanonicalTagId());
            if (keyword == null) {
                continue;
            }
            responses.add(new CollectionKeywordResponse(
                    null,
                    null,
                    keyword.getKeywordId(),
                    keyword.getValue(),
                    cluster.getSizeCount() == null ? 0 : cluster.getSizeCount()
            ));
        }
        return new CollectionsResponse(responses);
    }

    public CollectionMediaResponse getCollectionMedia(UUID groupId, UUID userId, UUID keywordId, String cursor) {
        groupAccessService.ensureMember(groupId, userId);
        UUID activeTagRunId = groupActiveRunRepository.findByGroupId(groupId)
                .map(GroupActiveRunEntity::getActiveTagRunId)
                .orElse(null);
        if (activeTagRunId == null) {
            return new CollectionMediaResponse(List.of(), null);
        }

        ClusterEntity cluster = clusterRepository.findByRunIdAndCanonicalTagId(activeTagRunId, keywordId)
                .orElse(null);
        if (cluster == null) {
            return new CollectionMediaResponse(List.of(), null);
        }

        List<UUID> keywordIds = clusterMemberRepository.findKeywordIdsByClusterId(cluster.getClusterId());
        if (keywordIds.isEmpty()) {
            return new CollectionMediaResponse(List.of(), null);
        }

        OffsetDateTime cursorTakenAt = null;
        UUID cursorMediaId = null;
        if (cursor != null && !cursor.isBlank()) {
            Cursor parsed = parseCursor(cursor);
            cursorTakenAt = parsed.takenAt;
            cursorMediaId = parsed.mediaId;
        }

        List<MediaItemEntity> page;
        if (cursorTakenAt == null || cursorMediaId == null) {
            page = mediaItemRepository.findPageByKeywordIds(
                    groupId,
                    keywordIds,
                    PageRequest.of(0, PAGE_SIZE)
            );
        } else {
            page = mediaItemRepository.findPageByKeywordIds(
                    groupId,
                    keywordIds,
                    cursorTakenAt,
                    cursorMediaId,
                    PageRequest.of(0, PAGE_SIZE)
            );
        }

        List<MediaAlbumItemResponse> items = new ArrayList<>();
        for (MediaItemEntity item : page) {
            items.add(new MediaAlbumItemResponse(
                    item.getMediaId(),
                    item.getMediaType(),
                    item.getCaption(),
                    item.getTakenAt(),
                    storageService.presignGetUrl(item.getStorageUrl(), MEDIA_URL_TTL),
                    storageService.presignGetUrl(item.getThumbUrl(), MEDIA_URL_TTL)
            ));
        }

        String nextCursor = null;
        if (page.size() == PAGE_SIZE) {
            MediaItemEntity last = page.get(page.size() - 1);
            nextCursor = formatCursor(last.getTakenAt(), last.getMediaId());
        }

        return new CollectionMediaResponse(items, nextCursor);
    }

    private static String formatCursor(OffsetDateTime takenAt, UUID mediaId) {
        if (takenAt == null || mediaId == null) {
            return null;
        }
        String ts = CURSOR_FORMATTER.format(takenAt.atZoneSameInstant(ZoneOffset.UTC));
        return ts + "_" + mediaId;
    }

    private static Cursor parseCursor(String cursor) {
        String[] parts = cursor.split("_", 2);
        if (parts.length != 2) {
            return new Cursor(null, null);
        }
        try {
            LocalDateTime ts = LocalDateTime.parse(parts[0], CURSOR_FORMATTER);
            OffsetDateTime takenAt = OffsetDateTime.of(ts, ZoneOffset.UTC);
            UUID mediaId = UUID.fromString(parts[1]);
            return new Cursor(takenAt, mediaId);
        } catch (Exception e) {
            return new Cursor(null, null);
        }
    }

    private record Cursor(OffsetDateTime takenAt, UUID mediaId) {}
}
