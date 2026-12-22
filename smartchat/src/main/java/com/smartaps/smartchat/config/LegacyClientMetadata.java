package com.smartaps.smartchat.config;

import com.smartaps.smartchat.repository.ClientRepository;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class LegacyClientMetadata {
    @Bean
    ApplicationRunner normalizeLegacyClients(ClientRepository clients, TwilioConfig twilio) {
        return args -> clients.findAll().forEach(client -> {
            boolean changed = false;
            if ((client.getPaysIso() == null || client.getPaysIso().isBlank()) && client.getTelephone() != null
                    && client.getTelephone().replaceAll("[\\s()\\-]", "").matches("\\+225[0-9]{10}")) {
                client.setPaysIso("CI");
                changed = true;
            }
            if (!twilio.isContactsEnabled() && !"SYNCHRONISE".equals(client.getTwilioContactStatut())
                    && !"OPTIONNEL_DESACTIVE".equals(client.getTwilioContactStatut())) {
                client.setTwilioContactStatut("OPTIONNEL_DESACTIVE");
                changed = true;
            }
            if (twilio.isContactsEnabled() && "OPTIONNEL_DESACTIVE".equals(client.getTwilioContactStatut())) {
                client.setTwilioContactStatut("A_SYNCHRONISER");
                changed = true;
            }
            if (client.getWelcomeSmsSid() == null && client.getWelcomeSmsStatut() == null) {
                client.setWelcomeSmsStatut(Boolean.TRUE.equals(client.getSmsBienvenueAutorise())
                        ? "EN_ATTENTE" : "ACCORD_REQUIS");
                changed = true;
            }
            if (changed) clients.save(client);
        });
    }
}
