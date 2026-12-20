package com.praveen.taskmanager;

import com.praveen.taskmanager.security.JwtService;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {

    private final JwtService jwt = new JwtService("test-secret-for-unit-tests-1234567890", 24);

    @Test
    void createdTokenValidatesWithSameClaims() {
        String token = jwt.createToken("admin@demo.com", "ADMIN");
        var claims = jwt.validate(token);
        assertTrue(claims.isPresent());
        assertEquals("admin@demo.com", claims.get().email());
        assertEquals("ADMIN", claims.get().role());
    }

    @Test
    void tamperedTokenIsRejected() {
        String token = jwt.createToken("member@demo.com", "MEMBER");
        String tampered = token.substring(0, token.length() - 2) + "xx";
        assertTrue(jwt.validate(tampered).isEmpty());
    }

    @Test
    void expiredTokenIsRejected() {
        JwtService expiring = new JwtService("test-secret-for-unit-tests-1234567890", -1);
        String token = expiring.createToken("member@demo.com", "MEMBER");
        assertTrue(expiring.validate(token).isEmpty());
    }
}
