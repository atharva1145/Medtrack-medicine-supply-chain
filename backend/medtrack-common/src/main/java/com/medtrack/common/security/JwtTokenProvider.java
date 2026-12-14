package com.medtrack.common.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

@Component
public class JwtTokenProvider {

    private static final String HMAC_ALG = "HmacSHA256";
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final byte[] secretBytes;
    private final long expirationSeconds;
    private final ObjectMapper objectMapper;

    public JwtTokenProvider(
            @Value("${medtrack.security.jwt-secret:MedTrack-SupplyChain-Coordination-JWT-Secret-Key-2026!}") String secret,
            @Value("${medtrack.security.jwt-expiration-seconds:86400}") long expirationSeconds,
            ObjectMapper objectMapper) {
        this.secretBytes = secret.getBytes(StandardCharsets.UTF_8);
        this.expirationSeconds = expirationSeconds;
        this.objectMapper = objectMapper;
    }

    public String createToken(MedTrackPrincipal principal) {
        try {
            String headerJson = objectMapper.writeValueAsString(Map.of("alg", "HS256", "typ", "JWT"));
            Map<String, Object> claims = new LinkedHashMap<>();
            claims.put("sub", principal.email());
            claims.put("userId", principal.userId());
            claims.put("fullName", principal.fullName());
            claims.put("role", principal.role());
            if (principal.organizationId() != null) {
                claims.put("organizationId", principal.organizationId());
            }
            claims.put("iat", Instant.now().getEpochSecond());
            claims.put("exp", Instant.now().plusSeconds(expirationSeconds).getEpochSecond());
            String payloadJson = objectMapper.writeValueAsString(claims);

            String unsigned = encode(headerJson.getBytes(StandardCharsets.UTF_8)) + "."
                    + encode(payloadJson.getBytes(StandardCharsets.UTF_8));
            String signature = sign(unsigned);
            return unsigned + "." + signature;
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to create JWT token", ex);
        }
    }

    @SuppressWarnings("unchecked")
    public Optional<MedTrackPrincipal> parseAndValidate(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            String unsigned = parts[0] + "." + parts[1];
            String expectedSig = sign(unsigned);
            if (!MessageDigest.isEqual(
                    expectedSig.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                return Optional.empty();
            }
            byte[] payloadBytes = URL_DECODER.decode(parts[1]);
            Map<String, Object> claims = objectMapper.readValue(payloadBytes, Map.class);
            long exp = ((Number) claims.get("exp")).longValue();
            if (Instant.now().getEpochSecond() > exp) {
                return Optional.empty();
            }
            Long userId = claims.get("userId") != null ? ((Number) claims.get("userId")).longValue() : null;
            Long orgId = claims.get("organizationId") != null ? ((Number) claims.get("organizationId")).longValue() : null;
            return Optional.of(new MedTrackPrincipal(
                    userId,
                    String.valueOf(claims.get("sub")),
                    String.valueOf(claims.get("fullName")),
                    String.valueOf(claims.get("role")),
                    orgId
            ));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String sign(String data) throws Exception {
        Mac mac = Mac.getInstance(HMAC_ALG);
        mac.init(new SecretKeySpec(secretBytes, HMAC_ALG));
        return encode(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
    }

    private String encode(byte[] bytes) {
        return URL_ENCODER.encodeToString(bytes);
    }
}
