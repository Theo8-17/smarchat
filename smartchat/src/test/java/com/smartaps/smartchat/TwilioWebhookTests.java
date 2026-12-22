package com.smartaps.smartchat;

import com.smartaps.smartchat.config.TwilioConfig;
import com.smartaps.smartchat.domain.Canal;
import com.smartaps.smartchat.service.MessageProcessingService;
import com.smartaps.smartchat.web.TwilioWebhookController;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class TwilioWebhookTests {
    private static final String PUBLIC_URL = "https://example.com/api/twilio/webhook?source=bank";
    private final MessageProcessingService processing = mock(MessageProcessingService.class);
    private MockMvc mvc;

    @BeforeEach
    void setup() {
        TwilioConfig config = mock(TwilioConfig.class);
        when(config.getAuthToken()).thenReturn("test-token");
        mvc = MockMvcBuilders.standaloneSetup(new TwilioWebhookController(processing, config, PUBLIC_URL)).build();
    }

    @Test
    void validatesExactPublicUrlBehindProxy() throws Exception {
        Map<String, String> form = Map.of("From", "whatsapp:+2250100000001", "Body", "MENU");
        mvc.perform(post("/api/twilio/webhook?source=bank").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("From=whatsapp%3A%2B2250100000001&Body=MENU")
                .header("X-Forwarded-Host", "untrusted.example")
                .header("X-Twilio-Signature", signature(PUBLIC_URL, form)))
                .andExpect(status().isOk()).andExpect(content().string("<Response></Response>"));
        verify(processing).processIncomingMessage("+2250100000001", "MENU", Canal.WHATSAPP);
    }

    @Test
    void repliesUsingTheNumberContacted() throws Exception {
        Map<String, String> form = Map.of("From", "+2250100000001", "To", "+12025550123", "Body", "MENU");
        mvc.perform(post("/api/twilio/webhook?source=bank").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("From=%2B2250100000001&To=%2B12025550123&Body=MENU")
                .header("X-Twilio-Signature", signature(PUBLIC_URL, form)))
                .andExpect(status().isOk());
        verify(processing).processIncomingMessage("+2250100000001", "MENU", Canal.SMS, "+12025550123");
    }

    @Test
    void rejectsInternalUrlWrongQueryAndMissingSignature() throws Exception {
        Map<String, String> form = Map.of("From", "+2250100000001", "Body", "MENU");
        for (String query : new String[]{"source=bank", "source=other"}) {
            mvc.perform(post("/api/twilio/webhook?" + query).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .content("From=%2B2250100000001&Body=MENU")
                    .header("X-Twilio-Signature", signature("http://localhost/api/twilio/webhook?" + query, form)))
                    .andExpect(status().isForbidden());
        }
        mvc.perform(post("/api/twilio/webhook?source=bank").contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .content("From=%2B2250100000001&Body=MENU"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(processing);
    }

    private String signature(String url, Map<String, String> form) throws Exception {
        StringBuilder payload = new StringBuilder(url);
        new TreeMap<>(form).forEach((key, value) -> payload.append(key).append(value));
        Mac mac = Mac.getInstance("HmacSHA1");
        mac.init(new SecretKeySpec("test-token".getBytes(StandardCharsets.UTF_8), "HmacSHA1"));
        return Base64.getEncoder().encodeToString(mac.doFinal(payload.toString().getBytes(StandardCharsets.UTF_8)));
    }
}
