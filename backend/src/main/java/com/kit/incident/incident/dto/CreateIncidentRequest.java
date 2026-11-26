package com.kit.incident.incident.dto;

import com.kit.incident.domain.enums.IncidentPriority;
import com.kit.incident.domain.enums.IncidentSeverity;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateIncidentRequest(
        @NotBlank(message = "Title is required")
        @Size(min = 3, max = 255, message = "Title must be between 3 and 255 characters")
        String title,

        @NotBlank(message = "Description is required")
        @Size(min = 5, max = 10000, message = "Description must be between 5 and 10000 characters")
        String description,

        @Size(max = 150, message = "Affected service must be at most 150 characters")
        String affectedService,

        @Size(max = 100, message = "Category must be at most 100 characters")
        String category,

        @Size(max = 5000, message = "Impact details must be at most 5000 characters")
        String impactDetails,

        IncidentPriority priority,
        IncidentSeverity severity
) {
}
