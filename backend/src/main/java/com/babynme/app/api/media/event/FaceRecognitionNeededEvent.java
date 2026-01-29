package com.babynme.app.api.media.event;

import java.util.UUID;

public record FaceRecognitionNeededEvent(
    UUID mediaId,
    UUID groupId
) {
}
