package com.skillpilot.service.okb;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;

/**
 * Deterministic, provider- and row-ID-independent canonical mapping identity.
 *
 * Format (always fits VARCHAR(128), FULL 64-char SHA-256 for externalId):
 *   <prefix>:<normalizedTargetId>:<NORMALIZED_PROVIDER>:<full_sha256_64(normalizedExternalId)>
 * where prefix is "occ" (OCCUPATION) or "skl" (SKILL).
 *
 * If targetId + provider pushes total length past 128 chars, targetId is hashed to a
 * 32-char SHA-256 hex digest (128 bits) while externalId ALWAYS retains its full 64-char
 * SHA-256 digest (256 bits). Used identically by legacy backfill, candidate generation,
 * revision creation, lookup, and superseding.
 */
public final class OkbMappingKey {

    private static final int MAX_KEY_LENGTH = 128;

    private OkbMappingKey() {
    }

    public static String forOccupation(String careerId, String provider, String externalId) {
        return build("occ", careerId, provider, externalId);
    }

    public static String forSkill(String skillId, String provider, String externalId) {
        return build("skl", skillId, provider, externalId);
    }

    private static String build(String entityPrefix, String targetId, String provider, String externalId) {
        String normTarget = requireNonBlank(targetId, "targetId").toLowerCase(Locale.ROOT);
        String normProvider = requireNonBlank(provider, "provider").toUpperCase(Locale.ROOT);
        String normExt = requireNonBlank(externalId, "externalId");
        String fullExtHash = sha256Hex(normExt); // full 64-char SHA-256

        String key = entityPrefix + ":" + normTarget + ":" + normProvider + ":" + fullExtHash;
        if (key.length() > MAX_KEY_LENGTH) {
            String targetHash = sha256Hex(normTarget).substring(0, 32);
            String provPart = normProvider.length() > 16 ? sha256Hex(normProvider).substring(0, 16) : normProvider;
            key = entityPrefix + ":" + targetHash + ":" + provPart + ":" + fullExtHash;
        }
        return key;
    }

    private static String requireNonBlank(String value, String name) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("Mapping key component '" + name + "' must not be blank");
        }
        return value.trim();
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(md.digest(input.getBytes(StandardCharsets.UTF_8))).toLowerCase(Locale.ROOT);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
