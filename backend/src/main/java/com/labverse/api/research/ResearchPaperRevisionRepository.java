package com.labverse.api.research;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ResearchPaperRevisionRepository extends JpaRepository<ResearchPaperRevision, UUID> {
    List<ResearchPaperRevision> findAllByDraftIdOrderByRevisionNumberDesc(UUID draftId);

    Optional<ResearchPaperRevision> findByDraftIdAndRevisionNumber(UUID draftId, int revisionNumber);
}
