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
        // Validation simple : doit contenir exactement 10 chiffres
        return texte != null && texte.matches("^\\d{10}$");
    }
}