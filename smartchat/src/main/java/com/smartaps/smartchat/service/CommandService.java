package com.smartaps.smartchat.service;

import org.springframework.stereotype.Service;

@Service
public class CommandService {

    public boolean estUnMontantValide(String texte) {
        try {
            double montant = Double.parseDouble(texte);
            return montant > 0;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    public boolean estUnNumeroValide(String texte) {

        if (texte == null) {
            return false;
        }

        String numero = texte
                .trim()
                .replace(" ", "")
                .replace("-", "");

        return numero.matches("^\\+?\\d{10,15}$");
    }

}