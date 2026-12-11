package com.transtrack.core.identity.infrastructure;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.transtrack.core.identity.domain.Role;
import com.transtrack.core.shared.security.TokenVerifier;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Generates and verifies signed HS256 JWT access tokens containing user identity and assigned roles.
 */
@Service
public class JwtTokenService implements TokenVerifier {

    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final long ACCESS_TOKEN_SECONDS = 15 * 60L;
    private static final Base64.Encoder URL_ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder URL_DECODER = Base64.getUrlDecoder();

    private final ObjectMapper objectMapper;
    private final OtpProperties properties;

    public JwtTokenService(ObjectMapper objectMapper, OtpProperties properties) {
        this.objectMapper = objectMapper;
        this.properties = properties;
    }

    public String generateAccessToken(UUID userId, String phone, List<Role> roles) {
        Instant now = Instant.now();
        Map<String, Object> header = Map.of("alg", "HS256", "typ", "JWT");
        Map<String, Object> payload = Map.of(
                "sub", userId.toString(),
                "phone", phone,
                "roles", roles.stream().map(Role::name).toList(),
                "iat", now.getEpochSecond(),
                "exp", now.plusSeconds(ACCESS_TOKEN_SECONDS).getEpochSecond()
        );

        String encodedHeader = encodeJson(header);
        String encodedPayload = encodeJson(payload);
        String signingInput = encodedHeader + "." + encodedPayload;
        String signature = sign(signingInput);
        return signingInput + "." + signature;
    }

    @Override
    public Optional<AuthenticatedPrincipal> verify(String token) {
        try {
            String[] parts = token.split("\\.");
            if (parts.length != 3) {
                return Optional.empty();
            }
            String expectedSig = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(
                    expectedSig.getBytes(StandardCharsets.UTF_8),
                    parts[2].getBytes(StandardCharsets.UTF_8))) {
                return Optional.empty();
            }

            JsonNode payload = objectMapper.readTree(URL_DECODER.decode(parts[1]));
            long exp = payload.path("exp").asLong(0);
            if (exp <= Instant.now().getEpochSecond()) {
                return Optional.empty();
            }

            UUID userId = UUID.fromString(payload.path("sub").asText());
            List<String> roles = new ArrayList<>();
            payload.path("roles").forEach(node -> roles.add(node.asText()));
            return Optional.of(new AuthenticatedPrincipal(userId, roles));
        } catch (Exception ex) {
            return Optional.empty();
        }
    }

    private String encodeJson(Object value) {
        try {
            byte[] json = objectMapper.writeValueAsBytes(value);
            return URL_ENCODER.encodeToString(json);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize JWT payload", ex);
        }
    }

    private String sign(String input) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            SecretKeySpec keySpec = new SecretKeySpec(
                    properties.hmacSecret().getBytes(StandardCharsets.UTF_8),
                    HMAC_ALGORITHM
            );
            mac.init(keySpec);
            return URL_ENCODER.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Failed to sign JWT", ex);
        }
    }
}
