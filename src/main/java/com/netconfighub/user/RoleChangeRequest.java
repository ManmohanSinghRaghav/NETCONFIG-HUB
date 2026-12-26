package com.netconfighub.user;

import jakarta.validation.constraints.NotNull;

public record RoleChangeRequest(@NotNull UserRole role) {
}
