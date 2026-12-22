package com.kenml.soloduo.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AdminAuthorizationService {

    private final String adminToken;

    public AdminAuthorizationService(@Value("${admin.token:}") String adminToken) {
        if (adminToken != null && !adminToken.isBlank()
                && adminToken.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalArgumentException("ADMIN_TOKEN debe tener al menos 32 bytes");
        }
        this.adminToken = adminToken;
    }

    public void requireAdmin(String authorization) {
        if (adminToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "La administración no está configurada");
        }

        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Se requiere autenticación de administrador");
        }

        byte[] supplied = authorization.substring(7).getBytes(StandardCharsets.UTF_8);
        byte[] expected = adminToken.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, supplied)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Token de administrador inválido");
        }
    }
}
