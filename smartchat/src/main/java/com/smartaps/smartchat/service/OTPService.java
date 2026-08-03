package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Otp;
import com.smartaps.smartchat.repository.OtpRepository;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.Random;

@Service
public class OtpService {

    private final OtpRepository otpRepository;
    // Durée de validité de l'OTP (ex: 5 minutes)
    private static final long OTP_DURATION = 5 * 60 * 1000;

    public OtpService(OtpRepository otpRepository) {
        this.otpRepository = otpRepository;
    }

    /**
     * Génère un code OTP à 4 chiffres et l'enregistre en base
     */
    public String genererOTP(Client client) {
        // 1. Créer un code aléatoire
        String code = String.format("%04d", new Random().nextInt(10000));

        // 2. Calculer l'expiration
        Date expiration = new Date(System.currentTimeMillis() + OTP_DURATION);

        // 3. Sauvegarder dans la table OTP [2]
        Otp otp = Otp.builder()
                .client(client)
                .code(code)
                .dateCreation(new Date())
                .dateExpiration(expiration)
                .utilise(false)
                .build();

        otpRepository.save(otp);
        return code;
    }

    /**
     * Vérifie si l'OTP saisi est valide (non utilisé et non expiré)
     */
    public boolean validerOTP(Client client, String codeSaisi) {
        return otpRepository.findByClientAndCodeAndUtiliseFalse(client, codeSaisi)
                .map(otp -> {
                    if (otp.getDateExpiration().after(new Date())) {
                        otp.setUtilise(true); // Marquer comme consommé [2]
                        otpRepository.save(otp);
                        return true;
                    }
                    return false;
                }).orElse(false);
    }
}