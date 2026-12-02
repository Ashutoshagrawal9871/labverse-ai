package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RobotDesignRevisionRepository extends JpaRepository<RobotDesignRevision, UUID> {
    Optional<RobotDesignRevision> findByDesignIdAndRevisionNumber(UUID designId, int revisionNumber);

    List<RobotDesignRevision> findAllByDesignIdOrderByRevisionNumberDesc(UUID designId);
}
