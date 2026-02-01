package com.babynme.app.exception.domain;

import com.babynme.app.exception.ErrorCode;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

@Getter
@RequiredArgsConstructor
public enum BabyErrorCode implements ErrorCode {

    BABY_NOT_FOUND(HttpStatus.NOT_FOUND, "Baby not found"),
    BABY_NOT_IN_GROUP(HttpStatus.BAD_REQUEST, "Baby does not belong to the given group");

    private final HttpStatus status;
    private final String message;
}
