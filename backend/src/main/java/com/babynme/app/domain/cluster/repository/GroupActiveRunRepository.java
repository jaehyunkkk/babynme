package com.babynme.app.domain.cluster.repository;

import com.babynme.app.domain.cluster.entity.GroupActiveRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface GroupActiveRunRepository extends JpaRepository<GroupActiveRunEntity, UUID> {
    Optional<GroupActiveRunEntity> findByGroupId(UUID groupId);
}
