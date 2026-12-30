package com.skillpilot.service.guidance;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

/**
 * Deterministic canonical JSON serializer and SHA-256 verifier for Phase 4 input snapshots.
 */
@Component
public class CanonicalSnapshotSerializer {

    private final ObjectMapper canonicalMapper;

    public CanonicalSnapshotSerializer(ObjectMapper baseMapper) {
        this.canonicalMapper = baseMapper.copy()
                .configure(SerializationFeature.ORDER_MAP_ENTRIES_BY_KEYS, true)
                .configure(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS, false);
    }

    public record SerializedSnapshot(String canonicalJson, String sha256Hex) {}

    public SerializedSnapshot serialize(Object payload) {
        try {
            String json = canonicalMapper.writeValueAsString(payload);
            return new SerializedSnapshot(json, sha256(json));
        } catch (Exception e) {
            throw new IllegalStateException("Failed to serialize canonical Phase 4 snapshot", e);
        }
    }

    public boolean verifyChecksum(String canonicalJson, String expectedSha256Hex) {
        if (canonicalJson == null || expectedSha256Hex == null) return false;
        return sha256(canonicalJson).equalsIgnoreCase(expectedSha256Hex.trim());
    }

    public static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", e);
        }
    }
}
