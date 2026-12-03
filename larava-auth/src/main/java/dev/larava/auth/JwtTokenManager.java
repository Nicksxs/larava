package dev.larava.auth;

import dev.larava.core.Json;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Zero-dependency HMAC-SHA256 JWT token issuer and verifier.
 */
public final class JwtTokenManager {

    public record JwtClaims(String subject, Instant expiresAt, Map<String, Object> claims) {}

    private static final Base64.Encoder B64_ENC = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64_DEC = Base64.getUrlDecoder();
    private static final String HEADER_B64 = B64_ENC.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));

    private final byte[] secret;

    public JwtTokenManager(String secret) {
        if (secret == null || secret.length() < 16) {
            throw new IllegalArgumentException("JWT secret must be at least 16 characters");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(String subject, Duration ttl, Map<String, Object> extraClaims) {
        Instant now = Instant.now();
        Instant exp = now.plus(ttl);
        Map<String, Object> payload = new LinkedHashMap<>();
        if (extraClaims != null) {
            payload.putAll(extraClaims);
        }
        payload.put("sub", subject);
        payload.put("iat", now.getEpochSecond());
        payload.put("exp", exp.getEpochSecond());

        String payloadB64 = B64_ENC.encodeToString(Json.encode(payload).getBytes(StandardCharsets.UTF_8));
        String signingInput = HEADER_B64 + "." + payloadB64;
        String sigB64 = B64_ENC.encodeToString(hmacSha256(signingInput));
        return signingInput + "." + sigB64;
    }

    public Optional<JwtClaims> verify(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return Optional.empty();
        }
        try {
            String signingInput = parts[0] + "." + parts[1];
            byte[] expectedSig = hmacSha256(signingInput);
            byte[] actualSig = B64_DEC.decode(parts[2]);
            if (!MessageDigest.isEqual(expectedSig, actualSig)) {
                return Optional.empty();
            }
            String payloadJson = new String(B64_DEC.decode(parts[1]), StandardCharsets.UTF_8);
            Map<String, Object> claims = Json.decodeMap(payloadJson);
            Object expObj = claims.get("exp");
            if (!(expObj instanceof Number expNum)) {
                return Optional.empty();
            }
            Instant exp = Instant.ofEpochSecond(expNum.longValue());
            if (Instant.now().isAfter(exp)) {
                return Optional.empty();
            }
            String sub = String.valueOf(claims.get("sub"));
            return Optional.of(new JwtClaims(sub, exp, claims));
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    private byte[] hmacSha256(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret, "HmacSHA256"));
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (Exception e) {
            throw new IllegalStateException("HMAC-SHA256 failed", e);
        }
    }
}
