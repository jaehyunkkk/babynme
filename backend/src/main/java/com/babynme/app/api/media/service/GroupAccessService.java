package com.babynme.app.api.media.service;

import java.util.UUID;

public interface GroupAccessService {
    void ensureMember(UUID groupId, UUID userId);
    void ensureWriteMember(UUID groupId, UUID userId);
    void ensureOwner(UUID groupId, UUID userId);
}
