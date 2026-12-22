package com.smartaps.smartchat.config;

import com.smartaps.smartchat.service.JwtService;
import com.smartaps.smartchat.repository.AdminRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Component
public class AuthenticationFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final AdminRepository admins;

    public AuthenticationFilter(JwtService jwtService, AdminRepository admins) {
        this.jwtService = jwtService;
        this.admins = admins;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String authorizationHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        /*
         * Aucun token :
         * on laisse Spring Security décider si la route est publique ou protégée.
         */
        if (authorizationHeader == null
                || !authorizationHeader.startsWith("Bearer ")) {

            filterChain.doFilter(request, response);
            return;
        }

        try {
            var claims = jwtService.getClaims(request);
            String user = claims.getSubject();
            Number version = (Number) claims.get("version");
            long tokenVersion = version == null ? 0L : version.longValue();
            var account = admins.findByLogin(user).orElse(null);
            boolean valid = account != null && (account.getAuthVersion() == null ? 0L : account.getAuthVersion()) == tokenVersion
                    && (account.getStatut() == null || "ACTIF".equalsIgnoreCase(account.getStatut()));
            if (valid && user != null
                    && SecurityContextHolder.getContext().getAuthentication() == null) {

                Authentication authentication = new UsernamePasswordAuthenticationToken(
                        user,
                        null,
                        Collections.emptyList());

                SecurityContextHolder.getContext()
                        .setAuthentication(authentication);
            }

        } catch (Exception exception) {
            /*
             * Token invalide :
             * on nettoie le contexte.
             * Spring Security refusera ensuite la requête si la route est protégée.
             */
            SecurityContextHolder.clearContext();
        }

        filterChain.doFilter(request, response);
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {

        String path = request.getServletPath();

        return path.startsWith("/api/messages/")
                || path.equals("/api/twilio/webhook")
                || path.equals("/login")
                || path.equals("/api/auth/login");
    }
}
