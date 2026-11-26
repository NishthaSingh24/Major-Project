package com.kit.incident.knowledge;

import com.kit.incident.incident.dto.PageResponse;
import com.kit.incident.knowledge.dto.KnowledgeSourceResponse;
import com.kit.incident.security.CustomUserDetails;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/knowledge/sources")
@PreAuthorize("hasRole('ADMIN')")
public class KnowledgeController {

    private final KnowledgeService knowledgeService;

    public KnowledgeController(KnowledgeService knowledgeService) {
        this.knowledgeService = knowledgeService;
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public KnowledgeSourceResponse upload(@RequestPart("file") MultipartFile file,
                                          @RequestParam(required = false) String title,
                                          @AuthenticationPrincipal CustomUserDetails principal) {
        return knowledgeService.uploadAndIndex(file, title, principal);
    }

    @GetMapping
    public PageResponse<KnowledgeSourceResponse> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        return knowledgeService.listSources(pageable);
    }

    @GetMapping("/{id}")
    public KnowledgeSourceResponse get(@PathVariable UUID id) {
        return knowledgeService.getSource(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable UUID id,
                       @AuthenticationPrincipal CustomUserDetails principal) {
        knowledgeService.deleteSource(id, principal);
    }
}
