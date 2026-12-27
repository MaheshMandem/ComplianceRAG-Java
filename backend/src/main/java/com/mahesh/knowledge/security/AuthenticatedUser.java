package com.mahesh.knowledge.security;

public record AuthenticatedUser(
        String username,
        String displayName,
        String tenantId,
        String role
) {}
