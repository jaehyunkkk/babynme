package com.babynme.app.domain.group.repository;

import com.babynme.app.domain.group.entity.GroupEntity;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface GroupRepository extends JpaRepository<GroupEntity, UUID> {
    @EntityGraph(attributePaths = {"members", "members.user"}) // N+1 예방
    @Query("SELECT g FROM GroupEntity g WHERE g.inviteCodeMember = :inviteCode OR g.inviteCodeViewer = :inviteCode")
    Optional<GroupEntity> findByAnyInviteCode(@Param("inviteCode") String inviteCode);
}