package com.babynme.app.domain.cluster.repository;

import com.babynme.app.domain.cluster.entity.ClusteringRunEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ClusteringRunRepository extends JpaRepository<ClusteringRunEntity, UUID> {
}
