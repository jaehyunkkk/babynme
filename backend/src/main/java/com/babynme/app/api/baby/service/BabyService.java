package com.babynme.app.api.baby.service;

import com.babynme.app.api.baby.dto.BabyCreateRequest;
import com.babynme.app.api.baby.dto.BabyListResponse;
import com.babynme.app.api.baby.dto.BabyResponse;
import com.babynme.app.api.baby.dto.BabyUpdateRequest;
import com.babynme.app.domain.baby.entity.BabyEntity;
import com.babynme.app.domain.baby.repository.BabyRepository;
import com.babynme.app.domain.group.entity.GroupEntity;
import com.babynme.app.domain.group.entity.GroupMemberEntity;
import com.babynme.app.domain.group.repository.GroupMemberRepository;
import com.babynme.app.domain.group.repository.GroupRepository;
import com.babynme.app.domain.user.repository.UserRepository;
import com.babynme.app.infra.storage.S3StorageService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class BabyService {

    private final BabyRepository babyRepository;
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final S3StorageService s3StorageService;

    @Transactional
    public BabyResponse createBaby(UUID groupId, BabyCreateRequest request, MultipartFile image, UUID userId) {
        validateGroupWriteAccess(groupId, userId);
        GroupEntity group = groupRepository.findById(groupId)
                .orElseThrow(() -> new EntityNotFoundException("Group not found with id: " + groupId));

        String fileUrl = null;
        if (image != null && !image.isEmpty()) {
            try {
                fileUrl = s3StorageService.upload(image);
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
            // Rollback S3 upload if DB save fails
            if (fileUrl != null) {
                s3StorageService.delete(fileUrl);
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

    @Transactional
    public void updateBaby(UUID groupId, UUID babyId, BabyUpdateRequest request, MultipartFile image, UUID userId) {
        validateGroupWriteAccess(groupId, userId);
        BabyEntity baby = babyRepository.findById(babyId)
                .orElseThrow(() -> new EntityNotFoundException("Baby not found with id: " + babyId));

        if (!baby.getGroup().getGroupId().equals(groupId)) {
            throw new IllegalArgumentException("Baby does not belong to the given group.");
        }

        String oldPictureUrl = baby.getPictureUrl();
        String newPictureUrl = oldPictureUrl; // Default to keep existing

        // 1. If new image provided, upload it first
        boolean newImageUploaded = false;
        if (image != null && !image.isEmpty()) {
            try {
                newPictureUrl = s3StorageService.upload(image);
                newImageUploaded = true;
            } catch (IOException e) {
                throw new RuntimeException("Failed to upload new image", e);
            }
        }

        try {
            // 2. Update DB
            baby.update(request.getBabyName(), request.getBirthDate(), request.getGender(), newPictureUrl);
            babyRepository.saveAndFlush(baby); // Flush to detect DB errors immediately

            // 3. If DB update successful and new image uploaded, delete old image
            if (newImageUploaded && oldPictureUrl != null) {
                s3StorageService.delete(oldPictureUrl);
            }
        } catch (Exception e) {
            // 4. If DB update failed, delete the newly uploaded image (compensation)
            if (newImageUploaded) {
                s3StorageService.delete(newPictureUrl);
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

        // 1. Delete from DB first
        babyRepository.delete(baby);
        babyRepository.flush(); // Ensure DB delete is processed

        // 2. Delete from S3 (only if DB delete didn't throw exception)
        if (pictureUrl != null) {
            s3StorageService.delete(pictureUrl);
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
}