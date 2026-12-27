package com.skillpilot.entity;

/**
 * Trustworthiness and reliability rating of a specific career evidence record.
 * This represents how reliable the evidence is, NOT a matching score.
 */
public enum EvidenceConfidence {
    HIGH,       // Verified, structured, or explicit direct input
    MEDIUM,     // Unverified self-reported input or moderate signal
    LOW         // Inferred, weak, or partial signal
}
