package com.kit.incident.auth;

import com.kit.incident.auth.dto.UserSummaryDto;
import com.kit.incident.domain.entity.Team;
import com.kit.incident.domain.enums.Role;
import com.kit.incident.incident.dto.AuditLogResponse;
import com.kit.incident.incident.dto.PageResponse;
import com.kit.incident.repository.AuditLogRepository;
import com.kit.incident.repository.TeamRepository;
import com.kit.incident.repository.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class DirectoryController {

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final AuditLogRepository auditLogRepository;

    public DirectoryController(UserRepository userRepository,
                               TeamRepository teamRepository,
                               AuditLogRepository auditLogRepository) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping("/directory/agents")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public List<UserSummaryDto> listAgents() {
        return userRepository.findByRoleAndActiveTrue(Role.SUPPORT_AGENT).stream()
                .map(UserSummaryDto::from)
                .toList();
    }

    @GetMapping("/directory/teams")
    @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'ADMIN')")
    public List<TeamDto> listTeams() {
        return teamRepository.findAll().stream()
                .map(t -> new TeamDto(t.getId(), t.getName(), t.getDescription()))
                .toList();
    }

    @GetMapping("/admin/audit-logs")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<AuditLogResponse> listAuditLogs(
            @PageableDefault(size = 25, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        Page<AuditLogResponse> page = auditLogRepository.findAll(pageable).map(AuditLogResponse::from);
        return PageResponse.from(page);
    }

    public record TeamDto(UUID id, String name, String description) {
    }
}
