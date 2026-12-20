package com.praveen.taskmanager.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;

/**
 * Minimal JWT implementation using only the JDK (no extra dependency).
 *
 * A JWT is three Base64Url parts joined by dots:
 *   header.payload.signature
 * The signature is HMAC-SHA256 of "header.payload" using our secret.
 * Anyone can read the payload, but only the server (which knows the
 * secret) can create a valid signature, so tampering is detected.
 */
@Service
public class JwtService {

    public record Claims(String email, String role) {
    }

    private final String secret;
    private final long expirationHours;

    public JwtService(@Value("${jwt.secret}") String secret,
                      @Value("${jwt.expiration-hours:24}") long expirationHours) {
        this.secret = secret;
        this.expirationHours = expirationHours;
    }

    public String createToken(String email, String role) {
        long exp = System.currentTimeMillis() / 1000 + expirationHours * 3600;
        String header = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
        String payload = base64Url("{\"sub\":\"" + escape(email) + "\",\"role\":\"" + escape(role)
                + "\",\"exp\":" + exp + "}");
        String unsigned = header + "." + payload;
        return unsigned + "." + sign(unsigned);
    }

    /** Returns the claims if the signature is valid and the token has not expired. */
    public Optional<Claims> validate(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) return Optional.empty();

            String expectedSignature = sign(parts[0] + "." + parts[1]);
            boolean signatureOk = MessageDigest.isEqual(
                    expectedSignature.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8));
            if (!signatureOk) return Optional.empty();

            String payloadJson = new String(Base64.getUrlDecoder().decode(parts[1]), StandardCharsets.UTF_8);
            long exp = extractLong(payloadJson, "exp");
            if (exp < System.currentTimeMillis() / 1000) return Optional.empty();

            return Optional.of(new Claims(extractString(payloadJson, "sub"), extractString(payloadJson, "role")));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException("Could not sign JWT", e);
        }
    }

    private static String base64Url(String text) {
        return Base64.getUrlEncoder().withoutPadding().encodeToString(text.getBytes(StandardCharsets.UTF_8));
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    // Tiny extractors are enough here: the payload is JSON we created ourselves
    // and its signature has already been verified before we parse it.
    private static String extractString(String json, String key) {
        String marker = "\"" + key + "\":\"";
        int start = json.indexOf(marker);
        if (start < 0) return "";
        start += marker.length();
        int end = json.indexOf('"', start);
        return json.substring(start, end);
    }

    private static long extractLong(String json, String key) {
        String marker = "\"" + key + "\":";
        int start = json.indexOf(marker);
        if (start < 0) return 0;
        start += marker.length();
        int end = start;
        while (end < json.length() && (Character.isDigit(json.charAt(end)) || json.charAt(end) == '-')) end++;
        return Long.parseLong(json.substring(start, end));
    }
}
