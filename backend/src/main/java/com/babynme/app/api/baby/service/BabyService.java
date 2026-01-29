package com.babynme.app.api.baby.service;

import com.babynme.app.api.baby.dto.BabyCreateRequest;
import com.babynme.app.api.baby.dto.BabyListResponse;
import com.babynme.app.api.baby.dto.BabyPhotoItemResponse;
import com.babynme.app.api.baby.dto.BabyPhotoListResponse;
import com.babynme.app.api.baby.dto.BabyResponse;
import com.babynme.app.api.baby.dto.BabyUpdateRequest;
import com.babynme.app.api.media.dto.MediaUserSummary;
import com.babynme.app.api.ai.service.KeywordNormalizer;
import com.babynme.app.domain.baby.entity.BabyEntity;
import com.babynme.app.domain.baby.repository.BabyRepository;
import com.babynme.app.domain.group.entity.GroupEntity;
import com.babynme.app.domain.group.entity.GroupMemberEntity;
import com.babynme.app.domain.group.repository.GroupMemberRepository;
import com.babynme.app.domain.group.repository.GroupRepository;
import com.babynme.app.domain.keyword.entity.KeywordEntity;
import com.babynme.app.domain.keyword.repository.KeywordRepository;
import com.babynme.app.domain.media.entity.MediaFileEntity;
import com.babynme.app.domain.media.entity.MediaItemEntity;
import com.babynme.app.domain.media.repository.MediaFileRepository;
import com.babynme.app.domain.media.repository.MediaItemRepository;
import com.babynme.app.domain.user.repository.UserRepository;
import com.babynme.app.infra.storage.StorageService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BabyService {

    private static final DateTimeFormatter CURSOR_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Duration MEDIA_URL_TTL = Duration.ofMinutes(15);

    private final BabyRepository babyRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final StorageService storageService;
    // private final KeywordRepository keywordRepository; // Removed
    private final MediaItemRepository mediaItemRepository;
    private final MediaFileRepository mediaFileRepository;

    @Transactional
    public BabyResponse createBaby(UUID groupId, BabyCreateRequest request, MultipartFile image, UUID userId) {
        validateGroupWriteAccess(groupId, userId);
        GroupEntity group = groupRepository.findById(groupId)
                .orElseThrow(() -> new EntityNotFoundException("Group not found with id: " + groupId));

        String fileUrl = null;
        if (image != null && !image.isEmpty()) {
            try {
                fileUrl = storageService.upload(image);
            } catch (IOException e) {
                throw new RuntimeException("Failed to upload image to S3", e);
            }
        }

        try {
            BabyEntity baby = BabyEntity.builder()
                    .group(group)
                    .babyName(request.getBabyName())
                    .birthDate(request.getBirthDate())
                    .gender(request.getGender())
                    .pictureUrl(fileUrl)
                    .build();

            baby = babyRepository.save(baby);
            return BabyResponse.from(baby);
        } catch (Exception e) {
            if (fileUrl != null) {
                storageService.delete(fileUrl);
            }
            throw e;
        }
    }

    public BabyListResponse getBabies(UUID groupId, UUID userId) {
        validateGroupMember(groupId, userId);
        List<BabyEntity> babies = babyRepository.findByGroup_GroupId(groupId);
        List<BabyResponse> babyResponses = babies.stream()
                .map(BabyResponse::from)
                .collect(Collectors.toList());
        return new BabyListResponse(babyResponses);
    }

    public BabyPhotoListResponse getBabyPhotos(UUID groupId, UUID babyId, String cursor, UUID userId) {
        validateGroupMember(groupId, userId);

        BabyEntity baby = babyRepository.findById(babyId)
                .orElseThrow(() -> new EntityNotFoundException("Baby not found"));
        
        if (!baby.getGroup().getGroupId().equals(groupId)) {
            throw new IllegalArgumentException("Baby not in group");
        }

        OffsetDateTime cursorTakenAt = null;
        UUID cursorMediaId = null;
        if (cursor != null && !cursor.isBlank()) {
            Cursor parsed = parseCursor(cursor);
            cursorTakenAt = parsed.takenAt;
            cursorMediaId = parsed.mediaId;
        }

        List<MediaItemEntity> page;
        if (cursorTakenAt != null && cursorMediaId != null) {
            page = mediaItemRepository.findPageByBabyId(
                    groupId,
                    babyId,
                    cursorTakenAt,
                    cursorMediaId,
                    PageRequest.of(0, 20)
            );
        } else {
            page = mediaItemRepository.findFirstPageByBabyId(
                    groupId,
                    babyId,
                    PageRequest.of(0, 20)
            );
        }

        if (page.isEmpty()) {
            return new BabyPhotoListResponse(List.of(), null);
        }

        List<UUID> mediaIds = page.stream().map(MediaItemEntity::getMediaId).collect(Collectors.toList());
        List<MediaFileEntity> files = mediaFileRepository.findByMediaIdIn(mediaIds);
        Map<UUID, List<MediaFileEntity>> fileMap = files.stream()
                .collect(Collectors.groupingBy(MediaFileEntity::getMediaId));

        List<BabyPhotoItemResponse> items = new ArrayList<>();
        for (MediaItemEntity m : page) {
            items.add(mapToResponse(m, fileMap.get(m.getMediaId())));
        }

        String nextCursor = null;
        if (page.size() == 20) {
            MediaItemEntity last = page.get(page.size() - 1);
            nextCursor = formatCursor(last.getTakenAt(), last.getMediaId());
        }

        return new BabyPhotoListResponse(items, nextCursor);
    }

    @Transactional
    public void updateBaby(UUID groupId, UUID babyId, BabyUpdateRequest request, MultipartFile image, UUID userId) {
        validateGroupWriteAccess(groupId, userId);
        BabyEntity baby = babyRepository.findById(babyId)
                .orElseThrow(() -> new EntityNotFoundException("Baby not found with id: " + babyId));

        if (!baby.getGroup().getGroupId().equals(groupId)) {
            throw new IllegalArgumentException("Baby does not belong to the given group.");
        }

        String oldPictureUrl = baby.getPictureUrl();
        String newPictureUrl = oldPictureUrl;

        boolean newImageUploaded = false;
        if (image != null && !image.isEmpty()) {
            try {
                newPictureUrl = storageService.upload(image);
                newImageUploaded = true;
            } catch (IOException e) {
                throw new RuntimeException("Failed to upload new image", e);
            }
        }

        try {
            baby.update(request.getBabyName(), request.getBirthDate(), request.getGender(), newPictureUrl);
            babyRepository.saveAndFlush(baby);

            if (newImageUploaded && oldPictureUrl != null) {
                storageService.delete(oldPictureUrl);
            }
        } catch (Exception e) {
            if (newImageUploaded) {
                storageService.delete(newPictureUrl);
            }
            throw e;
        }
    }

    @Transactional
    public void deleteBaby(UUID groupId, UUID babyId, UUID userId) {
        validateGroupWriteAccess(groupId, userId);
        BabyEntity baby = babyRepository.findById(babyId)
                .orElseThrow(() -> new EntityNotFoundException("Baby not found with id: " + babyId));

        if (!baby.getGroup().getGroupId().equals(groupId)) {
            throw new IllegalArgumentException("Baby does not belong to the given group.");
        }

        String pictureUrl = baby.getPictureUrl();

        babyRepository.delete(baby);
        babyRepository.flush();

        if (pictureUrl != null) {
            storageService.delete(pictureUrl);
        }
    }

    private void validateGroupMember(UUID groupId, UUID userId) {
        userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException("User not found"));
        groupMemberRepository.findByGroupGroupIdAndUserUserId(groupId, userId)
                .orElseThrow(() -> new EntityNotFoundException("User is not a member of the group"));
    }

    private void validateGroupWriteAccess(UUID groupId, UUID userId) {
        userRepository.findById(userId).orElseThrow(() -> new EntityNotFoundException("User not found"));
        GroupMemberEntity member = groupMemberRepository.findByGroupGroupIdAndUserUserId(groupId, userId)
                .orElseThrow(() -> new EntityNotFoundException("User is not a member of the group"));

        if (member.getRole() == GroupMemberEntity.GroupRole.VIEWER) {
            throw new AccessDeniedException("User does not have permission to modify group data");
        }
    }

    private BabyPhotoItemResponse mapToResponse(MediaItemEntity item, List<MediaFileEntity> files) {
        MediaUserSummary uploadedBy = userRepository.findByUserIdAndDeletedAtIsNull(item.getUserId())
                .map(user -> new MediaUserSummary(
                        user.getUserId(),
                        user.getNickname(),
                        storageService.presignGetUrl(user.getProfileImageUrl(), MEDIA_URL_TTL)
                ))
                .orElse(null);
        
        String mediaType = item.getMediaType();
        String cameraFacing = "DUAL".equalsIgnoreCase(mediaType) ? "DUAL" : "BACK"; // Default
        String orientation = "1";

        String thumbUrl = storageService.presignGetUrl(item.getThumbUrl(), MEDIA_URL_TTL);
        String storageUrl = storageService.presignGetUrl(item.getStorageUrl(), MEDIA_URL_TTL);
        String subThumbUrl = null;
        String subStorageUrl = null;

        if ("DUAL".equalsIgnoreCase(mediaType) && files != null) {
            // Find the file that is NOT the representative one
            String mainKey = item.getStorageUrl();
            for (MediaFileEntity file : files) {
                if (!file.getStorageUrl().equals(mainKey)) {
                    subStorageUrl = storageService.presignGetUrl(file.getStorageUrl(), MEDIA_URL_TTL);
                    subThumbUrl = storageService.presignGetUrl(file.getThumbUrl(), MEDIA_URL_TTL);
                    break;
                }
            }
        }
        
        return new BabyPhotoItemResponse(
                item.getMediaId(),
                item.getGroupId(),
                uploadedBy,
                mediaType,
                thumbUrl,
                storageUrl,
                subThumbUrl,
                subStorageUrl,
                item.getTakenAt(),
                cameraFacing,
                orientation,
                item.getCaption(),
                item.getCreatedAt(),
                item.getUpdatedAt()
        );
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

    private record Cursor(OffsetDateTime takenAt, UUID mediaId) {}
}
