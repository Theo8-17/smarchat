package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.AccountCredentials;
import com.smartaps.smartchat.service.JwtService;
import com.smartaps.smartchat.repository.AdminRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoginController {

    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final AdminRepository admins;

    public LoginController(JwtService jwtService, AuthenticationManager authenticationManager, AdminRepository admins) {
        this.jwtService = jwtService;
        this.authenticationManager = authenticationManager;
        this.admins = admins;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AccountCredentials credentials) {
        UsernamePasswordAuthenticationToken creds = new UsernamePasswordAuthenticationToken(credentials.username(),
                credentials.password());

        // Vérification via le Tier 2 (UserDetailsServiceImpl)
        Authentication auth = authenticationManager.authenticate(creds);

        // Génération du jeton JWT
        var admin = admins.findByLogin(auth.getName()).orElseThrow();
        String jwts = jwtService.getToken(auth.getName(), admin.getAuthVersion() == null ? 0L : admin.getAuthVersion());

        // Envoi du jeton dans le header de réponse
        return ResponseEntity.ok()
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwts)
                .header(HttpHeaders.ACCESS_CONTROL_EXPOSE_HEADERS, "Authorization")
                .build();
    }
}
