package com.babynme.app.api.collections.service;

import com.babynme.app.api.collections.dto.CollectionKeywordResponse;
import com.babynme.app.api.collections.dto.CollectionMediaResponse;
import com.babynme.app.api.collections.dto.CollectionsResponse;
import com.babynme.app.api.media.dto.MediaAlbumItemResponse;
import com.babynme.app.api.media.dto.MediaUserSummary;
import com.babynme.app.api.media.service.GroupAccessService;
import com.babynme.app.domain.cluster.entity.ClusterEntity;
import com.babynme.app.domain.cluster.entity.GroupActiveRunEntity;
import com.babynme.app.domain.cluster.repository.ClusterMemberRepository;
import com.babynme.app.domain.cluster.repository.ClusterRepository;
import com.babynme.app.domain.cluster.repository.GroupActiveRunRepository;
import com.babynme.app.domain.cluster.repository.MediaClusterTempLinkRepository;
import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.domain.keyword.repository.KeywordRepository;
import com.babynme.app.domain.media.entity.MediaFileEntity;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaFileRepository;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.domain.user.repository.UserRepository;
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
    private final MediaClusterTempLinkRepository tempLinkRepository;
    private final MediaFileRepository mediaFileRepository;
    private final MediaItemRepository mediaItemRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;

    public CollectionQueryService(GroupAccessService groupAccessService,
                                  GroupActiveRunRepository groupActiveRunRepository,
                                  ClusterRepository clusterRepository,
                                  ClusterMemberRepository clusterMemberRepository,
                                  KeywordRepository keywordRepository,
                                  MediaClusterTempLinkRepository tempLinkRepository,
                                  MediaFileRepository mediaFileRepository,
                                  MediaItemRepository mediaItemRepository,
                                  UserRepository userRepository,
                                  StorageService storageService) {
        this.groupAccessService = groupAccessService;
        this.groupActiveRunRepository = groupActiveRunRepository;
        this.clusterRepository = clusterRepository;
        this.clusterMemberRepository = clusterMemberRepository;
        this.keywordRepository = keywordRepository;
        this.tempLinkRepository = tempLinkRepository;
        this.mediaFileRepository = mediaFileRepository;
        this.mediaItemRepository = mediaItemRepository;
        this.userRepository = userRepository;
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

        int safeLimit = Math.max(limit, 1);
        int fetchSize = safeLimit * 5;
        List<ClusterEntity> clusters = clusterRepository.findTopByRunIdAndSizeCount(
                activeTagRunId, 5, PageRequest.of(0, fetchSize)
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

        Map<UUID, Integer> tempLinkCounts = new HashMap<>();
        for (ClusterEntity cluster : clusters) {
            long count = tempLinkRepository.countDistinctActiveMediaIdsByClusterIdAndRunId(
                    cluster.getClusterId(),
                    activeTagRunId
            );
            tempLinkCounts.put(cluster.getClusterId(), (int) count);
        }

        List<ClusterEntity> sorted = new ArrayList<>(clusters);
        sorted.sort((a, b) -> {
            int aSize = (a.getSizeCount() == null ? 0 : a.getSizeCount())
                    + tempLinkCounts.getOrDefault(a.getClusterId(), 0);
            int bSize = (b.getSizeCount() == null ? 0 : b.getSizeCount())
                    + tempLinkCounts.getOrDefault(b.getClusterId(), 0);
            if (aSize != bSize) {
                return Integer.compare(bSize, aSize);
            }
            KeywordEntity aKw = keywordMap.get(a.getCanonicalTagId());
            KeywordEntity bKw = keywordMap.get(b.getCanonicalTagId());
            String aVal = aKw != null ? aKw.getValue() : null;
            String bVal = bKw != null ? bKw.getValue() : null;
            if (aVal == null && bVal == null) {
                return 0;
            }
            if (aVal == null) {
                return 1;
            }
            if (bVal == null) {
                return -1;
            }
            return aVal.compareTo(bVal);
        });

        List<ClusterEntity> selected = new ArrayList<>();
        Map<UUID, ClusterEntity> pickedByCategory = new HashMap<>();
        for (ClusterEntity cluster : sorted) {
            if (selected.size() >= safeLimit) {
                break;
            }
            UUID categoryId = cluster.getCategory() != null ? cluster.getCategory().getCategoryId() : null;
            if (pickedByCategory.containsKey(categoryId)) {
                continue;
            }
            pickedByCategory.put(categoryId, cluster);
            selected.add(cluster);
            if (selected.size() >= 6) {
                break;
            }
        }
        if (selected.size() < safeLimit) {
            for (ClusterEntity cluster : sorted) {
                if (selected.size() >= safeLimit) {
                    break;
                }
                if (selected.contains(cluster)) {
                    continue;
                }
                selected.add(cluster);
            }
        }

        List<CollectionKeywordResponse> responses = new ArrayList<>();
        for (ClusterEntity cluster : selected) {
            KeywordEntity keyword = keywordMap.get(cluster.getCanonicalTagId());
            if (keyword == null) {
                continue;
            }
            UUID responseCategoryId = null;
            String responseCategoryValue = null;
            if (cluster.getCategory() != null) {
                responseCategoryId = cluster.getCategory().getCategoryId();
                responseCategoryValue = cluster.getCategory().getName();
            }
            int sizeCount = (cluster.getSizeCount() == null ? 0 : cluster.getSizeCount())
                    + tempLinkCounts.getOrDefault(cluster.getClusterId(), 0);
            responses.add(new CollectionKeywordResponse(
                    responseCategoryId,
                    responseCategoryValue,
                    keyword.getKeywordId(),
                    keyword.getValue(),
                    sizeCount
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

        OffsetDateTime cursorTakenAt = null;
        UUID cursorMediaId = null;
        if (cursor != null && !cursor.isBlank()) {
            Cursor parsed = parseCursor(cursor);
            cursorTakenAt = parsed.takenAt;
            cursorMediaId = parsed.mediaId;
        }

        List<MediaItemEntity> page;
        boolean hasKeywords = !keywordIds.isEmpty();
        if (cursorTakenAt == null || cursorMediaId == null) {
            if (hasKeywords) {
                page = mediaItemRepository.findPageByKeywordIdsOrTempCluster(
                        groupId,
                        keywordIds,
                        cluster.getClusterId(),
                        activeTagRunId,
                        PageRequest.of(0, PAGE_SIZE)
                );
            } else {
                page = mediaItemRepository.findPageByTempCluster(
                        groupId,
                        cluster.getClusterId(),
                        activeTagRunId,
                        PageRequest.of(0, PAGE_SIZE)
                );
            }
        } else {
            if (hasKeywords) {
                page = mediaItemRepository.findPageByKeywordIdsOrTempCluster(
                        groupId,
                        keywordIds,
                        cluster.getClusterId(),
                        activeTagRunId,
                        cursorTakenAt,
                        cursorMediaId,
                        PageRequest.of(0, PAGE_SIZE)
                );
            } else {
                page = mediaItemRepository.findPageByTempCluster(
                        groupId,
                        cluster.getClusterId(),
                        activeTagRunId,
                        cursorTakenAt,
                        cursorMediaId,
                        PageRequest.of(0, PAGE_SIZE)
                );
            }
        }

        Map<UUID, MediaSideUrls> sideUrls = loadSideUrls(page);
        List<MediaAlbumItemResponse> items = new ArrayList<>();
        for (MediaItemEntity item : page) {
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
        if (page.size() == PAGE_SIZE) {
            MediaItemEntity last = page.get(page.size() - 1);
            nextCursor = formatCursor(last.getTakenAt(), last.getMediaId());
        }

        return new CollectionMediaResponse(items, nextCursor);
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
