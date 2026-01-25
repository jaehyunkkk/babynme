package com.babynme.app.api.group.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class InviteCodeResponse {
    private String inviteCodeMember;
    private String inviteCodeViewer;
    private OffsetDateTime updatedAt;
}