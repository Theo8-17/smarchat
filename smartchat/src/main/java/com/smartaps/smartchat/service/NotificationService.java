package com.smartaps.smartchat.service;

import com.smartaps.smartchat.domain.Canal;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private final TwilioService twilioService;

    public NotificationService(TwilioService twilioService) {
        this.twilioService = twilioService;
    }

    public boolean envoyerCodeSecurite(String destinataire, String code, Canal canal, String numeroTwilio) {
        String contenu = "SmartChat Bank. Votre code de sécurité est : " + code + ". Il expire dans 5 minutes.";
        try {
            switch (canal == null ? Canal.SIMULATION : canal) {
                case SMS -> twilioService.envoyerSms(destinataire, contenu, numeroTwilio);
                case WHATSAPP -> twilioService.envoyerWhatsApp(destinataire, contenu, numeroTwilio);
                case SIMULATION -> simulerEnvoi(destinataire, contenu);
            }
            return true;
        } catch (RuntimeException e) {
            System.err.println("Envoi du code de sécurité impossible : " + e.getClass().getSimpleName());
            return false;
        }
    }

    public void envoyerReponse(
            String destinataire,
            String message,
            Canal canal) {
        envoyerReponse(destinataire, message, canal, null);
    }

    public void envoyerReponse(String destinataire, String message, Canal canal, String numeroTwilio) {

        if (destinataire == null || destinataire.isBlank()) {
            System.err.println(
                    "Notification impossible : destinataire absent.");
            return;
        }

        if (message == null || message.isBlank()) {
            System.err.println(
                    "Notification impossible : message vide.");
            return;
        }

        if (canal == null) {
            canal = Canal.SIMULATION;
        }

        switch (canal) {

            case SMS ->
                envoyerSms(destinataire, message, numeroTwilio);

            case WHATSAPP ->
                envoyerWhatsApp(destinataire, message, numeroTwilio);

            case SIMULATION ->
                simulerEnvoi(destinataire, message);
        }
    }

    private void simulerEnvoi(
            String destinataire,
            String message) {

        System.out.println();
        System.out.println(
                "===== SIMULATION NOTIFICATION =====");
        System.out.println(
                "Destinataire : " + destinataire);
        System.out.println("Message :");
        System.out.println(message);
        System.out.println(
                "===================================");
        System.out.println();
    }

    private void envoyerSms(
            String destinataire,
            String message, String numeroTwilio) {

        try {

            String messageSid = twilioService.envoyerSms(
                    destinataire,
                    message, numeroTwilio);

            System.out.println(
                    "SMS envoyé avec succès vers "
                            + destinataire
                            + ". SID : "
                            + messageSid);

        } catch (Exception exception) {

            System.err.println(
                    "--------------------------------");
            System.err.println("SMS NON ENVOYÉ");
            System.err.println(
                    "Destinataire : " + destinataire);
            System.err.println(
                    "Raison : " + exception.getMessage());
            System.err.println(
                    "--------------------------------");

            // Aucune RuntimeException :
            // le serveur continue de fonctionner.
        }
    }

    private void envoyerWhatsApp(
            String destinataire,
            String message, String numeroTwilio) {

        try {

            String messageSid = twilioService.envoyerWhatsApp(
                    destinataire,
                    message, numeroTwilio);

            System.out.println(
                    "Message WhatsApp envoyé avec succès vers "
                            + destinataire
                            + ". SID : "
                            + messageSid);

        } catch (Exception exception) {

            System.err.println(
                    "--------------------------------");
            System.err.println(
                    "MESSAGE WHATSAPP NON ENVOYÉ");
            System.err.println(
                    "Destinataire : " + destinataire);
            System.err.println(
                    "Raison : " + exception.getMessage());
            System.err.println(
                    "--------------------------------");

            // L'application ne plante pas.
        }
    }
}
