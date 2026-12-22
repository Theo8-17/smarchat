package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Otp;
import com.smartaps.smartchat.repository.OtpRepository;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.security.SecureRandom;
import java.util.Optional;

@Service
public class OtpService {

    private final OtpRepository otpRepository;
    // Durée de validité de l'OTP (ex: 5 minutes)
    private static final long OTP_DURATION = 5 * 60 * 1000;
    private final SecureRandom random = new SecureRandom();

    public OtpService(OtpRepository otpRepository) {
        this.otpRepository = otpRepository;
    }

    /**
     * Génère un code OTP à 4 chiffres et l'enregistre en base
     */
    public String genererOTP(Client client) {
        return genererOTP(client, false);
    }

    public String genererOTP(Client client, boolean simulation) {
        // 1. Créer un code aléatoire
        invaliderCodes(client, simulation);
        String code = String.format("%04d", random.nextInt(10000));

        // 2. Calculer l'expiration
        Date expiration = new Date(System.currentTimeMillis() + OTP_DURATION);

        // 3. Sauvegarder dans la table OTP [2]
        Otp otp = Otp.builder()
                .client(client)
                .simulation(simulation)
                .code(code)
                .dateCreation(new Date())
                .dateExpiration(expiration)
                .utilise(false)
                .build();

        otpRepository.save(otp);
        return code;
    }

    public void invaliderCodes(Client client) {
        invaliderCodes(client, false);
    }

    public void invaliderCodes(Client client, boolean simulation) {
        otpRepository.findUnusedForChannel(client, simulation).forEach(otp -> {
            otp.setUtilise(true);
            otpRepository.save(otp);
        });
    }

    public Optional<String> codeSimulationActif(Client client) {
        Date now = new Date();
        return otpRepository.findUnusedForChannel(client, true).stream()
                .filter(otp -> otp.getDateExpiration() != null && otp.getDateExpiration().after(now))
                .max(java.util.Comparator.comparing(Otp::getDateCreation))
                .map(Otp::getCode);
    }

    /**
     * Vérifie si l'OTP saisi est valide (non utilisé et non expiré)
     */
    public boolean validerOTP(Client client, String codeSaisi) {
        return validerOTP(client, codeSaisi, false);
    }

    public boolean validerOTP(Client client, String codeSaisi, boolean simulation) {
        return otpRepository.findUnusedForChannel(client, simulation).stream()
                .filter(otp -> otp.getCode().equals(codeSaisi)).findFirst()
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
