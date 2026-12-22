package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Admin;
import com.smartaps.smartchat.repository.AdminRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.StreamSupport;

@RestController
@RequestMapping("/api/admin/utilisateurs")
public class AdminAccountsController {
    private final AdminRepository admins;
    private final PasswordEncoder passwords;

    public AdminAccountsController(AdminRepository admins, PasswordEncoder passwords) {
        this.admins = admins;
        this.passwords = passwords;
    }

    @GetMapping
    public List<AccountView> list(Authentication auth) {
        requireAdmin(auth);
        return StreamSupport.stream(admins.findAll().spliterator(), false)
                .map(a -> new AccountView(a.getIdAdmin(), a.getLogin(), a.getPrenom(), a.getNom(), a.getRole(), a.getStatut()))
                .toList();
    }

    @PatchMapping("/{id}/mot-de-passe")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void reset(@PathVariable Long id, @RequestBody PasswordInput input, Authentication auth) {
        requireAdmin(auth);
        String password = input.motDePasse();
        if (password == null || password.length() < 8 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le mot de passe doit contenir au moins 8 caractères et au plus 72 octets.");
        }
        Admin account = admins.findForPasswordReset(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        account.setMotDePasse(passwords.encode(password));
        account.setAuthVersion((account.getAuthVersion() == null ? 0L : account.getAuthVersion()) + 1);
        admins.save(account);
    }

    private void requireAdmin(Authentication auth) {
        Admin actor = auth == null ? null : admins.findByLogin(auth.getName()).orElse(null);
        String role = actor == null || actor.getRole() == null ? "" : actor.getRole().toUpperCase(java.util.Locale.ROOT);
        if (!(role.equals("ADMIN") || role.equals("ROLE_ADMIN") || role.equals("SUPER_ADMIN") || role.equals("ROLE_SUPER_ADMIN"))
                || (actor.getStatut() != null && !"ACTIF".equalsIgnoreCase(actor.getStatut()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Droits administrateur requis.");
        }
    }

    public record AccountView(Long id, String login, String prenom, String nom, String role, String statut) {}
    public record PasswordInput(String motDePasse) {}
}
