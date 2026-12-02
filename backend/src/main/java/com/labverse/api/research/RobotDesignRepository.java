package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RobotDesignRepository extends JpaRepository<RobotDesign, UUID> {
    List<RobotDesign> findAllByProjectIdOrderByUpdatedAtDesc(UUID projectId);

    List<RobotDesign> findTop10ByProjectIdOrderByUpdatedAtDesc(UUID projectId);

    Optional<RobotDesign> findByIdAndProjectId(UUID id, UUID projectId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select design from RobotDesign design where design.id = :id and design.projectId = :projectId")
    Optional<RobotDesign> findForUpdateByIdAndProjectId(
            @Param("id") UUID id,
            @Param("projectId") UUID projectId);
}
