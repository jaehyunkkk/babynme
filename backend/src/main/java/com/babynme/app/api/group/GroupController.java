package com.babynme.app.api.group;

import com.babynme.app.api.group.dto.*;
import com.babynme.app.api.group.service.GroupService;
import com.babynme.app.config.security.CustomUserPrincipal;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/groups")
@RequiredArgsConstructor
public class GroupController {
    private final GroupService groupService;

    @PostMapping
    public ResponseEntity<GroupResponse> createGroup(
            @RequestBody GroupCreateRequest request,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        GroupResponse response = groupService.createGroup(request, userPrincipal.getUserId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/me")
    public ResponseEntity<GroupResponse> getMyGroup(
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        GroupResponse response = groupService.getMyGroup(userPrincipal.getUserId());
        return ResponseEntity.ok(response);
    }

    @PutMapping("/{groupId}")
    public ResponseEntity<GroupResponse> updateGroup(
            @PathVariable UUID groupId,
            @RequestBody GroupCreateRequest request,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        groupService.updateGroup(groupId, request, userPrincipal.getUserId());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/{groupId}/members")
    public ResponseEntity<GroupMemberResponse.GroupMemberListResponse> getGroupMembers(
            @PathVariable UUID groupId,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        List<GroupMemberResponse> response = groupService.getGroupMembers(groupId, userPrincipal.getUserId());
        return ResponseEntity.ok(new GroupMemberResponse.GroupMemberListResponse(response));
    }

    @GetMapping("/{groupId}/invites")
    public ResponseEntity<InviteCodeResponse> getInviteCodes(
            @PathVariable UUID groupId,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        InviteCodeResponse response = groupService.getInviteCodes(groupId, userPrincipal.getUserId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{groupId}/invites/refresh")
    public ResponseEntity<InviteCodeResponse> refreshInviteCodes(
            @PathVariable UUID groupId,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        InviteCodeResponse response = groupService.refreshInviteCodes(groupId, userPrincipal.getUserId());
        return ResponseEntity.ok(response);
    }

    @GetMapping("/invite/{inviteCode}")
    public ResponseEntity<GroupInfoResponse> selectGroupByInviteCode(
            @PathVariable String inviteCode) {
        GroupInfoResponse response = groupService.getGroupByInviteCode(inviteCode);
        return ResponseEntity.ok(response);
    }

    @PostMapping("/invite/{inviteCode}")
    public ResponseEntity<GroupResponse> joinGroup(
            @PathVariable String inviteCode,
            @RequestBody GroupJoinRequest request,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        GroupResponse response = groupService.joinGroup(inviteCode, request, userPrincipal.getUserId());
        return ResponseEntity.ok(response);
    }

    @PostMapping("/{groupId}/leave")
    public ResponseEntity<Void> leaveGroup(
            @PathVariable UUID groupId,
            @AuthenticationPrincipal CustomUserPrincipal userPrincipal) {
        groupService.leaveGroup(groupId, userPrincipal.getUserId());
        return ResponseEntity.ok().build();
    }
}