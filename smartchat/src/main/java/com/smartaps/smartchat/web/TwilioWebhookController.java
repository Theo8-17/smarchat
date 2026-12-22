package com.smartaps.smartchat.web;

import com.smartaps.smartchat.domain.Canal;
import com.smartaps.smartchat.service.MessageProcessingService;
import com.smartaps.smartchat.config.TwilioConfig;
import com.twilio.security.RequestValidator;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.util.MultiValueMap;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/twilio")
public class TwilioWebhookController {

    private static final String WHATSAPP_PREFIX = "whatsapp:";

    private final MessageProcessingService messageProcessingService;
    private final TwilioConfig twilioConfig;
    private final String publicWebhookUrl;

    public TwilioWebhookController(
            MessageProcessingService messageProcessingService, TwilioConfig twilioConfig,
            @Value("${twilio.webhook-url:}") String publicWebhookUrl) {

        this.messageProcessingService = messageProcessingService;
        this.twilioConfig = twilioConfig;
        this.publicWebhookUrl = publicWebhookUrl == null ? "" : publicWebhookUrl.trim();
        if (!this.publicWebhookUrl.isEmpty()) {
            java.net.URI uri = java.net.URI.create(this.publicWebhookUrl);
            if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || uri.getFragment() != null) {
                throw new IllegalArgumentException("twilio.webhook-url doit être une URL HTTPS publique sans fragment.");
            }
        }
    }

    @PostMapping(value = "/webhook", consumes = MediaType.APPLICATION_FORM_URLENCODED_VALUE, produces = MediaType.APPLICATION_XML_VALUE)
    public ResponseEntity<String> receiveMessage(
            @RequestBody MultiValueMap<String, String> form, HttpServletRequest request) {

        Map<String, String> params = form.toSingleValueMap();

        String token = twilioConfig.getAuthToken();
        String signature = request.getHeader("X-Twilio-Signature");
        String url = publicWebhookUrl == null ? "" : publicWebhookUrl.trim();
        if (!url.isEmpty()) {
            String expectedQuery = java.net.URI.create(url).getRawQuery();
            if (!java.util.Objects.equals(expectedQuery, request.getQueryString())) {
                return ResponseEntity.status(403).body("<Response></Response>");
            }
        } else {
            url = request.getRequestURL().toString();
            if (request.getQueryString() != null) url += "?" + request.getQueryString();
        }
        if (token == null || token.isBlank() || signature == null
                || !new RequestValidator(token).validate(url, params, signature)) {
            return ResponseEntity.status(403).body("<Response></Response>");
        }

        String telephoneBrut = params.get("From");
        String contenuBrut = params.get("Body");

        if (telephoneBrut == null
                || telephoneBrut.isBlank()
                || contenuBrut == null
                || contenuBrut.isBlank()) {

            return ResponseEntity
                    .badRequest()
                    .body("<Response></Response>");
        }

        Canal canal = detecterCanal(telephoneBrut);

        String telephone = normaliserTelephone(telephoneBrut);

        String contenu = contenuBrut.trim();

        String destinataireTwilio = params.get("To");
        if (destinataireTwilio == null || destinataireTwilio.isBlank()) {
            messageProcessingService.processIncomingMessage(telephone, contenu, canal);
        } else {
            messageProcessingService.processIncomingMessage(telephone, contenu, canal, destinataireTwilio);
        }

        return ResponseEntity.ok(
                "<Response></Response>");
    }

    private Canal detecterCanal(String telephoneBrut) {

        String valeur = telephoneBrut.trim().toLowerCase();

        if (valeur.startsWith(WHATSAPP_PREFIX)) {
            return Canal.WHATSAPP;
        }

        return Canal.SMS;
    }

    private String normaliserTelephone(
            String telephoneBrut) {

        String numero = telephoneBrut.trim();

        if (numero.toLowerCase()
                .startsWith(WHATSAPP_PREFIX)) {

            numero = numero.substring(
                    WHATSAPP_PREFIX.length());
        }

        numero = numero
                .replace(" ", "")
                .replace("-", "")
                .replace("(", "")
                .replace(")", "");

        if (!numero.startsWith("+")
                && numero.startsWith("225")) {

            numero = "+" + numero;
        }

        return numero;
    }
}
