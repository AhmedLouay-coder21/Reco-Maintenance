package com.Reco.backend.service;

import com.Reco.backend.model.User;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

/**
 * Row-level authorization checks that cannot be expressed as URL rules.
 */
@Service
public class AccessControlService {

    private static final String ADMIN_ROLE = "ROLE_ADMIN";

    /**
     * Allows the request only when the authenticated caller is the owner of
     * the target user or an administrator.
     *
     * @throws AccessDeniedException when the caller is neither the owner nor an admin
     */
    public void requireSelfOrAdmin(User targetUser) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()) {
            throw new AccessDeniedException("Access denied");
        }

        if (hasRole(authentication, ADMIN_ROLE)) {
            return;
        }

        if (!targetUser.getEmail().equals(authentication.getName())) {
            throw new AccessDeniedException("Access denied");
        }
    }

    private boolean hasRole(Authentication authentication, String role) {
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role::equals);
    }
}
