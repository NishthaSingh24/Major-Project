package com.kit.incident.incident.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateCommentRequest(
        @NotBlank(message = "Comment body is required")
        @Size(max = 5000, message = "Comment body must be at most 5000 characters")
        String body,

        boolean internal
) {
}
