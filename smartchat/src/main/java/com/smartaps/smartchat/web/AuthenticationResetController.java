package com.smartaps.smartchat.web;

import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.OtpRepository;
import com.smartaps.smartchat.repository.SessionRepository;
import jakarta.transaction.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/admin/clients")
public class AuthenticationResetController {
    private final ClientRepository clients;
    private final SessionRepository sessions;
    private final OtpRepository otps;
    private final PasswordEncoder passwords;

    public AuthenticationResetController(ClientRepository clients, SessionRepository sessions,
                                         OtpRepository otps, PasswordEncoder passwords) {
        this.clients = clients;
        this.sessions = sessions;
        this.otps = otps;
        this.passwords = passwords;
    }

    @PostMapping("/{id}/reinitialiser-authentification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void reset(@PathVariable Long id, @RequestBody ResetInput input) {
        if (input.pin() == null || !input.pin().matches("[0-9]{4,6}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Le PIN doit contenir 4 à 6 chiffres.");
        }
        var client = clients.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        sessions.findAllByClientAndActiveTrue(client).forEach(session -> {
            session.setActive(false);
            session.setMontantTemporaire(null);
            session.setDestinataireTemporaire(null);
            sessions.save(session);
        });
        otps.findAllByClientAndUtiliseFalse(client).forEach(otp -> {
            otp.setUtilise(true);
            otps.save(otp);
        });
        client.setPin(passwords.encode(input.pin()));
        clients.save(client);
    }

    public record ResetInput(String pin) {}
}
