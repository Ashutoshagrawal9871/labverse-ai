package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RobotArmSimulationRunRepository extends JpaRepository<RobotArmSimulationRun, UUID> {
    List<RobotArmSimulationRun> findAllByDesignIdOrderByCreatedAtDesc(UUID designId);

    List<RobotArmSimulationRun> findTop5ByDesignIdOrderByCreatedAtDesc(UUID designId);

    Optional<RobotArmSimulationRun> findByIdAndDesignId(UUID id, UUID designId);
}
