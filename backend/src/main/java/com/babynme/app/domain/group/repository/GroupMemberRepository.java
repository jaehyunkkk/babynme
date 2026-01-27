package com.babynme.app.domain.group.repository;

import com.babynme.app.domain.group.entity.GroupMemberEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GroupMemberRepository extends JpaRepository<GroupMemberEntity, UUID> {
    Optional<GroupMemberEntity> findByUserUserId(UUID userId);

    @Query("SELECT gm FROM GroupMemberEntity gm " +
            "JOIN FETCH gm.user " +
            "WHERE gm.group.groupId = :groupId")
    List<GroupMemberEntity> findAllByGroupIdWithUser(UUID groupId);

    Optional<GroupMemberEntity> findByGroupGroupIdAndUserUserId(UUID groupId, UUID userId);

    boolean existsByUserUserId(UUID userId);
}