package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Client;
import org.springframework.stereotype.Service;
import org.springframework.security.crypto.password.PasswordEncoder;

@Service
public class AuthService {
    private final PasswordEncoder passwords;

    public AuthService(PasswordEncoder passwords) { this.passwords = passwords; }

    public boolean verifierPin(Client client, String pinSaisi) {
        if (client.getPin() == null || pinSaisi == null) return false;
        String stored = client.getPin();
        if (stored.startsWith("$2")) return passwords.matches(pinSaisi, stored);
        return stored.equals(pinSaisi); // Compatibilité avec les anciens PIN.
    }
}
