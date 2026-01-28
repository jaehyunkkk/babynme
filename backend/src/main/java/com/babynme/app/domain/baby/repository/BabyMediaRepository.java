package com.babynme.app.domain.baby.repository;

import com.babynme.app.domain.baby.entity.BabyMediaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface BabyMediaRepository extends JpaRepository<BabyMediaEntity, UUID> {
    List<BabyMediaEntity> findByBabyId(UUID babyId);
    boolean existsByBabyIdAndMediaId(UUID babyId, UUID mediaId);
}
