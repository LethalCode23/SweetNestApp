package com.dh.demo.config;

import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Criterio único de "es administrador" en el backend: la authority {@link #ADMIN}
 * (sale de {@code Profile.name} en {@code User.getAuthorities()}).
 * No usar {@code hasControlAccess} para decisiones de seguridad.
 */
public final class SecurityUtils {

    public static final String ADMIN = "Administrador";

    private SecurityUtils() {
    }

    public static boolean isAdmin(Authentication authentication) {

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return false;
        }

        return authentication.getAuthorities().stream()
                .anyMatch(a -> ADMIN.equals(a.getAuthority()));
    }

    /** ¿El request actual viene de un administrador? (también funciona en rutas permitAll con token). */
    public static boolean currentUserIsAdmin() {
        return isAdmin(SecurityContextHolder.getContext().getAuthentication());
    }
}
