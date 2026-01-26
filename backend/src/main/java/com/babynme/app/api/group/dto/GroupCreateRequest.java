package com.babynme.app.api.group.dto;

import com.babynme.app.domain.group.entity.GroupMemberEntity;
import lombok.Data;

@Data
public class GroupCreateRequest {
    private String groupName;
    private GroupMemberEntity.GroupRelation relation;
}