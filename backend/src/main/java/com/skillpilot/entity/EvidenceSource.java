package com.skillpilot.entity;

/**
 * Authoritative classification of where a piece of career evidence originated.
 */
public enum EvidenceSource {
    USER_PROVIDED,      // Self-reported by user in profile or account forms
    SELF_ASSESSMENT,    // Explicit skill self-rating
    QUESTIONNAIRE,      // Structured career orientation questionnaire
    SYSTEM_DERIVED,     // System-computed from user actions or activity
    IMPORTED            // Synced from verified external records
}
