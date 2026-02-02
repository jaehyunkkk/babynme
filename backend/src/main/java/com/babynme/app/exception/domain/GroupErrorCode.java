package com.babynme.app.exception.domain;

import com.babynme.app.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum GroupErrorCode implements ErrorCode {

    GROUP_NOT_FOUND(HttpStatus.NOT_FOUND, "Group not found"),
    USER_NOT_FOUND_IN_GROUP(HttpStatus.NOT_FOUND, "User not found in group"),
    INVITE_CODE_NOT_FOUND(HttpStatus.NOT_FOUND, "Invalid invite code."),
    ALREADY_JOINED_GROUP(HttpStatus.BAD_REQUEST, "User already joined group."),
    NOT_GROUP_OWNER(HttpStatus.FORBIDDEN, "Group owner access required."),
    OWNER_CANNOT_LEAVE(HttpStatus.BAD_REQUEST, "Group owner cannot leave the group. (Delegation needed)");

    private final HttpStatus status;
    private final String message;
}
