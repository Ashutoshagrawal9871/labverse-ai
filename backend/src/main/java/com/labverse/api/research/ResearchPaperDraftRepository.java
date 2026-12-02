package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ResearchPaperDraftRepository extends JpaRepository<ResearchPaperDraft, UUID> {
    List<ResearchPaperDraft> findAllByExperimentIdOrderByUpdatedAtDesc(UUID experimentId);

    Optional<ResearchPaperDraft> findByIdAndProjectIdAndExperimentId(
            UUID id,
            UUID projectId,
            UUID experimentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select draft from ResearchPaperDraft draft
            where draft.id = :id and draft.projectId = :projectId and draft.experimentId = :experimentId
            """)
    Optional<ResearchPaperDraft> findForUpdate(
            @Param("id") UUID id,
            @Param("projectId") UUID projectId,
            @Param("experimentId") UUID experimentId);
}
