package com.babynme.app.api.ai.event;

import java.util.UUID;

public record AiAnalysisNeededEvent(
    UUID groupId,
    UUID mediaId,
    String caption
) {
}
