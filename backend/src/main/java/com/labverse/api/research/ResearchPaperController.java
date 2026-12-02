package com.labverse.api.research;

import jakarta.validation.Valid;
import java.io.IOException;
import java.util.List;
import java.util.UUID;
import org.apache.poi.openxml4j.exceptions.InvalidFormatException;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects/{projectId}/experiments/{experimentId}/papers")
public class ResearchPaperController {
    private final ResearchPaperService papers;

    public ResearchPaperController(ResearchPaperService papers) {
        this.papers = papers;
    }

    @GetMapping
    public List<ResearchPaperDtos.Summary> list(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return papers.list(authentication, projectId, experimentId);
    }

    @GetMapping("/sources")
    public List<ResearchPaperDtos.SourceOption> sources(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId) {
        return papers.sources(authentication, projectId, experimentId);
    }

    @GetMapping("/availability")
    public ResearchPaperDtos.GenerationAvailability availability() {
        return papers.availability();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ResearchPaperDtos.Response create(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @Valid @RequestBody ResearchPaperDtos.CreateRequest request) {
        return papers.create(authentication, projectId, experimentId, request);
    }

    @GetMapping("/{draftId}")
    public ResearchPaperDtos.Response get(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId) {
        return papers.get(authentication, projectId, experimentId, draftId);
    }

    @PutMapping("/{draftId}")
    public ResearchPaperDtos.Response update(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId,
            @Valid @RequestBody ResearchPaperDtos.UpdateRequest request) {
        return papers.update(authentication, projectId, experimentId, draftId, request);
    }

    @PostMapping("/{draftId}/generate")
    public ResearchPaperDtos.Response generate(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId,
            @Valid @RequestBody ResearchPaperDtos.GenerateRequest request) {
        return papers.generate(authentication, projectId, experimentId, draftId, request);
    }

    @GetMapping("/{draftId}/revisions")
    public ResearchPaperDtos.RevisionHistory history(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId) {
        return papers.history(authentication, projectId, experimentId, draftId);
    }

    @PostMapping("/{draftId}/revisions/{revisionNumber}/restore")
    public ResearchPaperDtos.Response restore(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId,
            @PathVariable int revisionNumber,
            @Valid @RequestBody ResearchPaperDtos.RestoreRequest request) {
        return papers.restore(
                authentication,
                projectId,
                experimentId,
                draftId,
                revisionNumber,
                request.expectedRevision());
    }

    @GetMapping(value = "/{draftId}/latex", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> exportLatex(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId) {
        ResearchPaperDtos.Response draft = papers.get(authentication, projectId, experimentId, draftId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename(draft.title(), ".tex")).build());
        return new ResponseEntity<>(
                ResearchPaperLatexExporter.export(
                        draft.title(), draft.manuscriptMarkdown(), draft.sourceSnapshots()),
                headers,
                HttpStatus.OK);
    }

    @GetMapping("/{draftId}/docx")
    public ResponseEntity<byte[]> exportDocx(
            Authentication authentication,
            @PathVariable UUID projectId,
            @PathVariable UUID experimentId,
            @PathVariable UUID draftId) {
        ResearchPaperDtos.Response draft = papers.get(authentication, projectId, experimentId, draftId);
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document"));
        headers.setContentDisposition(
                ContentDisposition.attachment().filename(filename(draft.title(), ".docx")).build());
        try {
            return new ResponseEntity<>(
                    ResearchPaperDocumentExporter.export(
                            draft.title(), draft.manuscriptMarkdown(), draft.sourceSnapshots()),
                    headers,
                    HttpStatus.OK);
        } catch (IOException | InvalidFormatException exception) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR, "The DOCX manuscript could not be generated.");
        }
    }

    private String filename(String title, String extension) {
        String base = title.replaceAll("[^A-Za-z0-9._-]+", "-").replaceAll("^-+|-+$", "");
        return (base.isBlank() ? "research-paper" : base) + extension;
    }
}
