package com.smartaps.smartchat.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartaps.smartchat.config.TwilioConfig;
import com.smartaps.smartchat.domain.Client;
import com.smartaps.smartchat.domain.Message;
import com.smartaps.smartchat.repository.ClientRepository;
import com.smartaps.smartchat.repository.MessageRepository;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Date;
import java.util.UUID;

@Service
public class TwilioContactService {
    private final TwilioConfig config;
    private final TwilioService twilio;
    private final ClientRepository clients;
    private final MessageRepository messages;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    public TwilioContactService(TwilioConfig config, TwilioService twilio, ClientRepository clients,
                                MessageRepository messages, ObjectMapper json) {
        this.config = config;
        this.twilio = twilio;
        this.clients = clients;
        this.messages = messages;
        this.json = json;
    }

    // Le contact et le SMS sont indépendants : un échec du pilote Contact API ne bloque pas le SMS.
    public synchronized Client synchroniser(Client client) {
        if (!config.isContactsEnabled()) {
            client.setTwilioContactStatut("OPTIONNEL_DESACTIVE");
        } else if (!"SYNCHRONISE".equals(client.getTwilioContactStatut())) {
            client.setTwilioContactStatut(ajouterContact(client));
            clients.save(client);
        }
        if (Boolean.TRUE.equals(client.getSmsBienvenueAutorise()) && client.getWelcomeSmsSid() == null) {
            envoyerBienvenue(client);
        } else if (client.getWelcomeSmsSid() != null && config.isConfigured()) {
            try {
                var remote = com.twilio.rest.api.v2010.account.Message.fetcher(client.getWelcomeSmsSid()).fetch();
                if (remote.getStatus() != null) client.setWelcomeSmsStatut(remote.getStatus().toString().toUpperCase(java.util.Locale.ROOT));
            } catch (RuntimeException ignored) {
                // Conserver le dernier statut connu si Twilio est indisponible.
            }
        } else if (!Boolean.TRUE.equals(client.getSmsBienvenueAutorise())) {
            client.setWelcomeSmsStatut("ACCORD_REQUIS");
        }
        return clients.save(client);
    }

    private String ajouterContact(Client client) {
        if (!config.isConfigured()) return "TWILIO_NON_CONFIGURE";
        if (client.getPaysIso() == null || !client.getPaysIso().matches("[A-Z]{2}")) return "PAYS_REQUIS";
        String phone = normaliser(client.getTelephone());
        if (!phone.matches("\\+[1-9][0-9]{7,14}")) return "TELEPHONE_INVALIDE";
        try {
            var contact = new java.util.LinkedHashMap<String, String>();
            contact.put("contact_id", phone);
            contact.put("correlation_id", UUID.randomUUID().toString().replace("-", ""));
            contact.put("country_iso_code", client.getPaysIso());
            if (client.getCodePostal() != null && !client.getCodePostal().isBlank()) contact.put("zip_code", client.getCodePostal().trim());
            String item = json.writeValueAsString(contact);
            String body = "Items=" + URLEncoder.encode(item, StandardCharsets.UTF_8);
            String credentials = Base64.getEncoder().encodeToString(
                    (config.getAccountSid() + ":" + config.getAuthToken()).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(URI.create("https://accounts.twilio.com/v1/Contacts/Bulk"))
                    .timeout(Duration.ofSeconds(8)).header("Authorization", "Basic " + credentials)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() == 401 || response.statusCode() == 403) return "ACCES_PILOTE_REQUIS";
            if (response.statusCode() == 404) return "CONTACT_API_INDISPONIBLE_404";
            if (response.statusCode() / 100 != 2) return "ERREUR_TWILIO_" + response.statusCode();
            JsonNode result = json.readTree(response.body()).path("items").path(0);
            if (result.path("error_code").asInt(-1) == 0) return "SYNCHRONISE";
            return result.path("error_messages").toString().contains("ZIP") ? "CODE_POSTAL_REQUIS" : "CONTACT_REFUSE";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "ERREUR_CONTACT";
        } catch (Exception e) {
            return "ERREUR_CONTACT";
        }
    }

    private void envoyerBienvenue(Client client) {
        if (!config.isSmsConfigured()) { client.setWelcomeSmsStatut("TWILIO_NON_CONFIGURE"); return; }
        String phone = normaliser(client.getTelephone());
        if (!phone.matches("\\+[1-9][0-9]{7,14}")) { client.setWelcomeSmsStatut("TELEPHONE_INVALIDE"); return; }
        String contenu = "Bienvenue chez SmartChat Bank. Votre accès au service est enregistré. Tapez MENU pour commencer.";
        try {
            String sid = twilio.envoyerSms(phone, contenu);
            client.setWelcomeSmsSid(sid);
            client.setWelcomeSmsStatut("EN_FILE");
            clients.save(client);
            messages.save(Message.builder().client(client).twilioSid(sid).contenu(contenu)
                    .typeMessage("SORTANT").canal("SMS").dateEnvoi(new Date()).statut("EN_FILE").build());
        } catch (RuntimeException e) {
            if (client.getWelcomeSmsSid() == null) client.setWelcomeSmsStatut("ERREUR_ENVOI");
        }
    }

    public static String normaliser(String value) {
        return value == null ? "" : value.trim().replaceAll("[\\s()\\-]", "");
    }
}
