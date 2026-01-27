package com.babynme.app.api.media.service;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class DummyGroupAccessService implements GroupAccessService {
    @Override
    public void ensureMember(UUID groupId, UUID userId) {
        // TODO: Replace dummy authorization when group membership merge is complete.
        // TODO: Enforce role check (OWNER/MEMBER) here once real group data is available.
        // Current behavior: allow all authenticated users.
    }

    @Override
    public void ensureWriteMember(UUID groupId, UUID userId) {
        // TODO: Replace dummy authorization when group membership merge is complete.
        // TODO: Enforce role check (OWNER/MEMBER) here once real group data is available.
        // Current behavior: allow all authenticated users.
    }
}
