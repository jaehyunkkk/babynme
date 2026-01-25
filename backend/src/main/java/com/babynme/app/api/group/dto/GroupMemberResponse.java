package com.babynme.app.api.group.dto;

import com.babynme.app.domain.group.entity.GroupMemberEntity;
import lombok.*;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class GroupMemberResponse {
    private UUID userId;
    private String nickname;
    private GroupMemberEntity.GroupRole role;
    private GroupMemberEntity.GroupRelation relation;

    public static GroupMemberResponse of(GroupMemberEntity groupMember) {
        return new GroupMemberResponse(
                groupMember.getUser().getUserId(),
                groupMember.getUser().getNickname(),
                groupMember.getRole(),
                groupMember.getRelation()
        );
    }

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GroupMemberListResponse {
        private List<GroupMemberResponse> groupMembers;
    }
}