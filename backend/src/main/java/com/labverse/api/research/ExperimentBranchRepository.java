package com.labverse.api.research;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperimentBranchRepository extends JpaRepository<ExperimentBranch, UUID> {
    List<ExperimentBranch> findTop50ByProjectIdOrderByCreatedAtDesc(UUID projectId);
}
