package com.smartaps.smartchat.service;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import jakarta.servlet.http.HttpServletRequest;
import java.security.Key;
import java.security.SecureRandom;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermissions;
import java.io.IOException;
import java.util.Base64;
import java.util.Set;
import java.util.Date;

@Component
public class JwtService {
    static final long EXPIRATIONTIME = 86400000; // 24 heures
    static final String PREFIX = "Bearer ";
    private final Key key;

    public JwtService(@Value("${smartchat.jwt.secret:}") String secret,
                      @Value("${smartchat.jwt.key-file:${user.home}/.smartchat/jwt.key}") String keyFile) {
        if (secret != null && !secret.isBlank()) {
            byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) throw new IllegalStateException("La clé JWT doit contenir au moins 32 octets.");
            key = Keys.hmacShaKeyFor(bytes);
        } else {
            key = Keys.hmacShaKeyFor(loadKey(Path.of(keyFile)));
        }
    }

    private static byte[] loadKey(Path path) {
        try {
            Path absolute = path.toAbsolutePath();
            Files.createDirectories(absolute.getParent());
            if (Files.notExists(absolute)) {
                byte[] random = new byte[32];
                new SecureRandom().nextBytes(random);
                byte[] encoded = Base64.getEncoder().encode(random);
                try {
                    if (Files.getFileStore(absolute.getParent()).supportsFileAttributeView("posix")) {
                        try (var channel = Files.newByteChannel(absolute,
                                Set.of(StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE),
                                PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")))) {
                            channel.write(java.nio.ByteBuffer.wrap(encoded));
                        }
                    } else {
                        Files.write(absolute, encoded, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
                    }
                } catch (FileAlreadyExistsException ignored) {
                    // Une autre instance a créé la clé.
                }
            }
            byte[] bytes = Base64.getDecoder().decode(Files.readString(absolute).trim());
            if (bytes.length < 32) throw new IllegalStateException("Clé JWT locale trop courte.");
            return bytes;
        } catch (IOException | IllegalArgumentException e) {
            throw new IllegalStateException("Impossible de charger la clé JWT persistante.", e);
        }
    }

    public String getToken(String username) {
        return getToken(username, 0L);
    }

    public String getToken(String username, long authVersion) {
        return Jwts.builder()
                .setSubject(username)
                .claim("version", authVersion)
                .setExpiration(new Date(System.currentTimeMillis() + EXPIRATIONTIME))
                .signWith(key, SignatureAlgorithm.HS256)
                .compact();
    }

    public String getAuthUser(HttpServletRequest request) {
        return getClaims(request).getSubject();
    }

    public io.jsonwebtoken.Claims getClaims(HttpServletRequest request) {
        String token = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (token != null && token.startsWith(PREFIX)) {
            return Jwts.parserBuilder()
                    .setSigningKey(key).build()
                    .parseClaimsJws(token.replace(PREFIX, ""))
                    .getBody();
        }
        throw new IllegalArgumentException("Jeton absent.");
    }
}
