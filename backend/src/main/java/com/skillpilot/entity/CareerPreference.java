package com.skillpilot.entity;

/**
 * Authoritative career intent preference.
 * Canonical states: INTERESTED, MAYBE, NOT_FOR_ME.
 */
public enum CareerPreference {
    INTERESTED,
    MAYBE,
    NOT_FOR_ME,
    @Deprecated
    DISMISSED;

    public static CareerPreference fromString(String value) {
        if (value == null || value.isBlank()) {
            return INTERESTED;
        }
        String normalized = value.trim().toUpperCase();
        if ("NOT_FOR_ME".equals(normalized) || "DISMISSED".equals(normalized)
                || "REJECTED".equals(normalized) || "UNINTERESTED".equals(normalized)) {
            return NOT_FOR_ME;
        }
        try {
            return CareerPreference.valueOf(normalized);
        } catch (IllegalArgumentException e) {
            return INTERESTED;
        }
    }

    public boolean isExcluded() {
        return this == NOT_FOR_ME || this == DISMISSED;
    }
}

