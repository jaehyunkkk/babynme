package com.babynme.app.api.group.service;

import com.babynme.app.api.group.dto.*;
import com.babynme.app.api.media.service.GroupAccessService;
import com.babynme.app.domain.group.entity.GroupEntity;
import com.babynme.app.domain.group.entity.GroupMemberEntity;
import com.babynme.app.domain.group.repository.GroupMemberRepository;
import com.babynme.app.domain.group.repository.GroupRepository;
import com.babynme.app.domain.user.entity.UserEntity;
import com.babynme.app.domain.user.repository.UserRepository;
import com.babynme.app.exception.CommonErrorCode;
import com.babynme.app.exception.CustomException;
import com.babynme.app.exception.domain.GroupErrorCode;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.RandomStringUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@Service
@RequiredArgsConstructor
public class GroupService {
    private final GroupRepository groupRepository;
    private final GroupMemberRepository groupMemberRepository;
    private final UserRepository userRepository;
    private final GroupAccessService groupAccessService;

    @Transactional
    public GroupResponse createGroup(GroupCreateRequest request, UUID userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow(
                ()->new CustomException(CommonErrorCode.USER_NOT_FOUND)
        );

        if (groupMemberRepository.findByUserUserId(userId).isPresent()) {
            throw new CustomException(GroupErrorCode.ALREADY_JOINED_GROUP);
        }

        GroupEntity group = new GroupEntity();
        group.setGroupName(request.getGroupName());
        group.setInviteCodeMember(generateInviteCode());
        group.setInviteCodeViewer(generateInviteCode());
        group.setInviteCodeUpdatedAt(OffsetDateTime.now());

        GroupEntity savedGroup = groupRepository.save(group);

        GroupMemberEntity groupMember = new GroupMemberEntity();
        groupMember.setGroup(savedGroup);
        groupMember.setUser(user);
        groupMember.setRole(GroupMemberEntity.GroupRole.OWNER);
        groupMember.setRelation(request.getRelation());

        GroupMemberEntity savedGroupMember = groupMemberRepository.save(groupMember);

        return GroupResponse.of(savedGroupMember);
    }

    @Transactional(readOnly = true)
    public GroupResponse getMyGroup(UUID userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow(
                ()->new CustomException(CommonErrorCode.USER_NOT_FOUND)
        );

        GroupMemberEntity groupMember = groupMemberRepository.findByUserUserId(userId).orElseThrow(
                () -> new CustomException(GroupErrorCode.USER_NOT_FOUND_IN_GROUP)
        );

        return GroupResponse.of(groupMember);
    }

    @Transactional
    public void updateGroup(UUID groupId, GroupCreateRequest request, UUID userId) {
        GroupMemberEntity groupMember = groupMemberRepository.findByUserUserId(userId).orElseThrow(
                () -> new CustomException(GroupErrorCode.USER_NOT_FOUND_IN_GROUP)
        );

        GroupEntity group = groupMember.getGroup();
        if (!group.getGroupId().equals(groupId))
            throw new CustomException(GroupErrorCode.GROUP_NOT_FOUND);
        ensureOwner(groupMember);

        group.setGroupName(request.getGroupName());
        groupRepository.save(group);
    }

    public List<GroupMemberResponse> getGroupMembers(UUID groupId, UUID userId) {
        groupAccessService.ensureMember(groupId, userId);

        // 가입된 그룹 없음
        GroupMemberEntity groupMember = groupMemberRepository.findByUserUserId(userId).orElseThrow(
                () -> new CustomException(GroupErrorCode.USER_NOT_FOUND_IN_GROUP)
        );

        //groupId에 해당하는 그룹이 없음
        GroupEntity group = groupMember.getGroup();
        if (!group.getGroupId().equals(groupId))
            throw new CustomException(GroupErrorCode.GROUP_NOT_FOUND);

        List<GroupMemberEntity> members = groupMemberRepository.findAllByGroupIdWithUser(groupId);

        return members.stream()
                .map(member -> new GroupMemberResponse(
                        member.getUser().getUserId(),
                        member.getUser().getNickname(), // 이미 Fetch Join으로 가져와서 추가 쿼리 없음
                        member.getRole(),
                        member.getRelation()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public InviteCodeResponse getInviteCodes(UUID groupId, UUID userId) {
        GroupMemberEntity groupMember = groupMemberRepository.findByUserUserId(userId).orElseThrow(
                () -> new CustomException(GroupErrorCode.USER_NOT_FOUND_IN_GROUP)
        );

        GroupEntity group = groupMember.getGroup();
        if (!group.getGroupId().equals(groupId))
            throw new CustomException(GroupErrorCode.GROUP_NOT_FOUND);
        ensureOwner(groupMember);

        return new InviteCodeResponse(
                group.getInviteCodeMember(),
                group.getInviteCodeViewer(),
                group.getInviteCodeUpdatedAt());
    }

    @Transactional
    public InviteCodeResponse refreshInviteCodes(UUID groupId, UUID userId) {
        GroupMemberEntity groupMember = groupMemberRepository.findByUserUserId(userId).orElseThrow(
                () -> new CustomException(GroupErrorCode.USER_NOT_FOUND_IN_GROUP)
        );

        GroupEntity group = groupMember.getGroup();
        if (!group.getGroupId().equals(groupId))
            throw new CustomException(GroupErrorCode.GROUP_NOT_FOUND);
        ensureOwner(groupMember);

        group.setInviteCodeMember(generateInviteCode());
        group.setInviteCodeViewer(generateInviteCode());
        group.setInviteCodeUpdatedAt(OffsetDateTime.now());
        groupRepository.save(group);

        return new InviteCodeResponse(
                group.getInviteCodeMember(),
                group.getInviteCodeViewer(),
                group.getInviteCodeUpdatedAt());
    }

    public GroupInfoResponse getGroupByInviteCode(String inviteCode) {
        GroupEntity group = groupRepository.findByAnyInviteCode(inviteCode)
                .orElseThrow(() -> new CustomException(GroupErrorCode.INVITE_CODE_NOT_FOUND));

        GroupMemberEntity.GroupRole assignedRole = inviteCode.equals(group.getInviteCodeMember())
                ? GroupMemberEntity.GroupRole.MEMBER
                : GroupMemberEntity.GroupRole.VIEWER;

        return new GroupInfoResponse(
                group.getGroupId(),
                group.getGroupName(),
                assignedRole
        );
    }

    public GroupResponse joinGroup(String inviteCode, GroupJoinRequest request, UUID userId) {
        UserEntity user = userRepository.findById(userId).orElseThrow(
                ()->new CustomException(CommonErrorCode.USER_NOT_FOUND)
        );

        if(groupMemberRepository.existsByUserUserId(userId))
                throw new CustomException(GroupErrorCode.ALREADY_JOINED_GROUP);

        GroupEntity group = groupRepository.findByAnyInviteCode(inviteCode)
                .orElseThrow(() -> new CustomException(GroupErrorCode.INVITE_CODE_NOT_FOUND));

        GroupMemberEntity.GroupRole role = inviteCode.equals(group.getInviteCodeMember())
                ? GroupMemberEntity.GroupRole.MEMBER
                : GroupMemberEntity.GroupRole.VIEWER;

        GroupMemberEntity newMember = new GroupMemberEntity();
        newMember.setGroup(group);
        newMember.setUser(user);
        newMember.setRole(role);
        newMember.setRelation(request.getRelation());

        group.addMember(newMember);

        GroupMemberEntity savedMember = groupMemberRepository.save(newMember);

        return new GroupResponse(
                group.getGroupId(),
                group.getGroupName(),
                savedMember.getRole(),
                savedMember.getRelation());
    }

    @Transactional
    public void leaveGroup(UUID groupId, UUID userId) {
        GroupMemberEntity member = groupMemberRepository.findByGroupGroupIdAndUserUserId(groupId, userId)
                .orElseThrow(() -> new CustomException(GroupErrorCode.USER_NOT_FOUND_IN_GROUP));
        if (member.getRole() == GroupMemberEntity.GroupRole.OWNER) {
            throw new CustomException(GroupErrorCode.OWNER_CANNOT_LEAVE);
        }

        member.getGroup().getMembers().remove(member);

        groupMemberRepository.delete(member);
    }

    private String generateInviteCode() {
        return RandomStringUtils.randomAlphanumeric(6).toUpperCase();
    }

    private void ensureOwner(GroupMemberEntity member) {
        if (member.getRole() != GroupMemberEntity.GroupRole.OWNER) {
            throw new CustomException(GroupErrorCode.NOT_GROUP_OWNER);
        }
    }
}
