package com.smartaps.smartchat;

import com.smartaps.smartchat.service.JwtService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class JwtPersistenceTests {
    @TempDir Path directory;

    @Test
    void tokenRemainsValidAfterRestart() {
        String file = directory.resolve("jwt.key").toString();
        String token = new JwtService("", file).getToken("admin");
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer " + token);
        assertEquals("admin", new JwtService("", file).getAuthUser(request));
    }
}
