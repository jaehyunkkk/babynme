package com.babynme.app.api.media.service;

import com.babynme.app.domain.group.entity.GroupMemberEntity;
import com.babynme.app.domain.group.repository.GroupMemberRepository;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

import static org.springframework.http.HttpStatus.FORBIDDEN;

@Service
public class GroupAccessServiceImpl implements GroupAccessService {
    private final GroupMemberRepository groupMemberRepository;

    public GroupAccessServiceImpl(GroupMemberRepository groupMemberRepository) {
        this.groupMemberRepository = groupMemberRepository;
    }

    @Override
    public void ensureMember(UUID groupId, UUID userId) {
        requireMember(groupId, userId);
    }

    @Override
    public void ensureWriteMember(UUID groupId, UUID userId) {
        GroupMemberEntity member = requireMember(groupId, userId);
        if (member.getRole() == GroupMemberEntity.GroupRole.VIEWER) {
            throw new ResponseStatusException(FORBIDDEN, "Write access denied");
        }
    }

    @Override
    public void ensureOwner(UUID groupId, UUID userId) {
        GroupMemberEntity member = requireMember(groupId, userId);
        if (member.getRole() != GroupMemberEntity.GroupRole.OWNER) {
            throw new ResponseStatusException(FORBIDDEN, "Owner access required");
        }
    }

    private GroupMemberEntity requireMember(UUID groupId, UUID userId) {
        return groupMemberRepository.findByGroupGroupIdAndUserUserId(groupId, userId)
                .orElseThrow(() -> new ResponseStatusException(FORBIDDEN, "Not a group member"));
    }
}
