package com.babynme.app.api.group.dto;

import com.babynme.app.domain.group.entity.GroupMemberEntity;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class GroupResponse {
    private UUID groupId;
    private String groupName;
    private GroupMemberEntity.GroupRole role;
    private GroupMemberEntity.GroupRelation relation;

    public static GroupResponse of(GroupMemberEntity groupMember) {
        return new GroupResponse(
                groupMember.getGroup().getGroupId(),
                groupMember.getGroup().getGroupName(),
                groupMember.getRole(),
                groupMember.getRelation()
        );
    }
}