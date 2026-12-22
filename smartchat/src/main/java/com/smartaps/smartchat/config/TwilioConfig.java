package com.smartaps.smartchat.config;

import lombok.Getter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

@Configuration
@Getter
public class TwilioConfig {

    @Value("${twilio.account.sid}")
    private String accountSid;

    @Value("${twilio.auth.token}")
    private String authToken;

    @Value("${twilio.sms.number}")
    private String smsNumber;

    @Value("${twilio.whatsapp.number}")
    private String whatsappNumber;

    @Value("${twilio.contacts.enabled:true}")
    private boolean contactsEnabled;

    public boolean isConfigured() {
        return hasText(accountSid)
                && hasText(authToken);
    }

    public boolean isSmsConfigured() {
        return isConfigured() && hasText(smsNumber);
    }

    public boolean isWhatsAppConfigured() {
        return isConfigured() && hasText(whatsappNumber);
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
