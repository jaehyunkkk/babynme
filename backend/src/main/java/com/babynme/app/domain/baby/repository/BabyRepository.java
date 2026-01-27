package com.babynme.app.domain.baby.repository;

import com.babynme.app.domain.baby.entity.BabyEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BabyRepository extends JpaRepository<BabyEntity, UUID> {
    List<BabyEntity> findByGroup_GroupId(UUID groupId);
}