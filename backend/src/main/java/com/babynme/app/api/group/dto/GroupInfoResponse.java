package com.babynme.app.api.group.dto;

import com.babynme.app.domain.group.entity.GroupMemberEntity;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.UUID;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class GroupInfoResponse {
    private UUID groupId;
    private String groupName;
    private GroupMemberEntity.GroupRole role;
}