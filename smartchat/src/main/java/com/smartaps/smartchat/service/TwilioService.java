package com.smartaps.smartchat.service;

import com.smartaps.smartchat.config.TwilioConfig;
import com.twilio.Twilio;
import com.twilio.rest.api.v2010.account.Message;
import com.twilio.type.PhoneNumber;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

@Service
public class TwilioService {

    private static final String WHATSAPP_PREFIX = "whatsapp:";

    private final TwilioConfig twilioConfig;

    public TwilioService(TwilioConfig twilioConfig) {
        this.twilioConfig = twilioConfig;
    }

    @PostConstruct
    public void initialiserTwilio() {

        if (!twilioConfig.isConfigured()) {
            System.out.println(
                    "Twilio non configuré : les envois réels sont indisponibles.");
            return;
        }

        Twilio.init(
                twilioConfig.getAccountSid(),
                twilioConfig.getAuthToken());

        System.out.println("Client Twilio initialisé.");
    }

    public String envoyerSms(
            String destinataire,
            String contenu) {
        return envoyerSms(destinataire, contenu, null);
    }

    public String envoyerSms(String destinataire, String contenu, String numeroTwilio) {

        verifierConfiguration(numeroTwilio == null || numeroTwilio.isBlank()
                ? twilioConfig.isSmsConfigured() : twilioConfig.isConfigured(), "SMS");

        String numeroDestinataire = retirerPrefixeWhatsApp(destinataire);

        Message message = Message.creator(
                new PhoneNumber(numeroDestinataire),
                new PhoneNumber(numeroTwilio == null || numeroTwilio.isBlank()
                        ? twilioConfig.getSmsNumber() : retirerPrefixeWhatsApp(numeroTwilio)),
                contenu).create();

        return message.getSid();
    }

    public String envoyerWhatsApp(
            String destinataire,
            String contenu) {
        return envoyerWhatsApp(destinataire, contenu, null);
    }

    public String envoyerWhatsApp(String destinataire, String contenu, String numeroTwilio) {

        verifierConfiguration(numeroTwilio == null || numeroTwilio.isBlank()
                ? twilioConfig.isWhatsAppConfigured() : twilioConfig.isConfigured(), "WhatsApp");

        String numeroDestinataire = ajouterPrefixeWhatsApp(destinataire);

        String numeroExpediteur = ajouterPrefixeWhatsApp(
                numeroTwilio == null || numeroTwilio.isBlank() ? twilioConfig.getWhatsappNumber() : numeroTwilio);

        Message message = Message.creator(
                new PhoneNumber(numeroDestinataire),
                new PhoneNumber(numeroExpediteur),
                contenu).create();

        return message.getSid();
    }

    private void verifierConfiguration(boolean configured, String canal) {
        if (!configured) {
            throw new IllegalStateException(
                    "Twilio n'est pas configuré pour " + canal + ". Vérifiez les identifiants et le numéro expéditeur.");
        }
    }

    private String ajouterPrefixeWhatsApp(String numero) {

        if (numero == null || numero.isBlank()) {
            throw new IllegalArgumentException(
                    "Le numéro WhatsApp est obligatoire.");
        }

        String numeroNettoye = numero.trim();

        if (numeroNettoye.startsWith(WHATSAPP_PREFIX)) {
            return numeroNettoye;
        }

        return WHATSAPP_PREFIX + numeroNettoye;
    }

    private String retirerPrefixeWhatsApp(String numero) {

        if (numero == null || numero.isBlank()) {
            throw new IllegalArgumentException(
                    "Le numéro SMS est obligatoire.");
        }

        String numeroNettoye = numero.trim();

        if (numeroNettoye.startsWith(WHATSAPP_PREFIX)) {
            return numeroNettoye.substring(
                    WHATSAPP_PREFIX.length());
        }

        return numeroNettoye;
    }
}
