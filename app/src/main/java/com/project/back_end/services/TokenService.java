
package com.project.back_end.services;

import com.project.back_end.repo.AdminRepository;
import com.project.back_end.repo.DoctorRepository;
import com.project.back_end.repo.PatientRepository;

import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.io.Decoders;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;

import java.util.Date;

@Component
public class TokenService {

    private final AdminRepository adminRepository;
    private final DoctorRepository doctorRepository;
    private final PatientRepository patientRepository;

    @Value("${jwt.secret}")
    private String secret;

    private static final long EXPIRATION_TIME =
            7L * 24 * 60 * 60 * 1000;

    // Constructor
    public TokenService(
            AdminRepository adminRepository,
            DoctorRepository doctorRepository,
            PatientRepository patientRepository) {

        this.adminRepository = adminRepository;
        this.doctorRepository = doctorRepository;
        this.patientRepository = patientRepository;
    }

    // 1. Generate JWT token
    public String generateToken(String identifier) {

        Date now = new Date();

        Date expiration =
                new Date(now.getTime() + EXPIRATION_TIME);

        return Jwts.builder()
                .subject(identifier)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(getSigningKey())
                .compact();
    }

    // 2. Extract identifier from JWT token
    public String extractIdentifier(String token) {

        return Jwts.parser()
                .verifyWith(getSigningKey())
                .build()
                .parseSignedClaims(token)
                .getPayload()
                .getSubject();
    }

    // 3. Validate JWT token
    public boolean validateToken(String token, String user) {

        if (token == null || token.isBlank() || user == null) {
            return false;
        }

        try {

            String identifier = extractIdentifier(token);

            if (identifier == null || identifier.isBlank()) {
                return false;
            }

            switch (user.toLowerCase(java.util.Locale.ROOT)) {

                case "admin":
                    return adminRepository
                            .findByUsername(identifier) != null;

                case "doctor":
                    return doctorRepository
                            .findByEmail(identifier) != null;

                case "patient":
                    return patientRepository
                            .findByEmail(identifier) != null;

                default:
                    return false;
            }

        } catch (JwtException | IllegalArgumentException e) {

            return false;
        }
    }

    // 4. Retrieve JWT signing key
    private SecretKey getSigningKey() {

        byte[] keyBytes = Decoders.BASE64.decode(secret);

        return Keys.hmacShaKeyFor(keyBytes);
    }
}
