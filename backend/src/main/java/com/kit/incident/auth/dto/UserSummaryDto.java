package com.kit.incident.auth.dto;

import com.kit.incident.domain.entity.User;
import com.kit.incident.domain.enums.Role;
import java.util.UUID;

public record UserSummaryDto(
        UUID id,
        String email,
        String fullName,
        Role role,
        boolean active
) {
    public static UserSummaryDto from(User user) {
        return new UserSummaryDto(
                user.getId(),
                user.getEmail(),
                user.getFullName(),
                user.getRole(),
                user.isActive()
        );
    }
}
