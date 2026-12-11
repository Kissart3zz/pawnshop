package com.example.pawnshop.config;

import com.example.pawnshop.model.User;
import com.example.pawnshop.repository.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

public class RoleChangeFilter extends OncePerRequestFilter {

    private final UserRepository userRepository;

    public RoleChangeFilter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {

            filterChain.doFilter(request, response);
            return;
        }

        User user = userRepository
                .findByUsername(authentication.getName())
                .orElse(null);

        boolean roleMatches = false;

        if (user != null && user.getRole() != null) {
            String expectedRole = "ROLE_" + user.getRole().name();

            roleMatches = authentication.getAuthorities().stream()
                    .anyMatch(authority ->
                            expectedRole.equals(authority.getAuthority()));
        }

        if (!roleMatches) {
            SecurityContextHolder.clearContext();

            HttpSession session = request.getSession(false);

            if (session != null) {
                session.invalidate();
            }

            response.sendRedirect(
                    request.getContextPath() + "/login?roleChanged");
            return;
        }

        filterChain.doFilter(request, response);
    }
}