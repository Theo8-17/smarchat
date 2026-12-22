package com.smartaps.smartchat;

import com.smartaps.smartchat.config.TwilioConfig;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.*;

class TwilioConfigTests {
    @Test
    void smsDoesNotRequireWhatsAppNumber() {
        TwilioConfig config = new TwilioConfig();
        assertFalse(config.isSmsConfigured());
        ReflectionTestUtils.setField(config, "accountSid", "test-sid");
        ReflectionTestUtils.setField(config, "authToken", "test-token");
        ReflectionTestUtils.setField(config, "smsNumber", "+15550000001");
        assertTrue(config.isSmsConfigured());
        assertFalse(config.isWhatsAppConfigured());
    }
}
