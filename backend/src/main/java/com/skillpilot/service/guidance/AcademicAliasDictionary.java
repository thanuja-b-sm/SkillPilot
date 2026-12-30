package com.skillpilot.service.guidance;

import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Versioned, curated academic field-name normalization and alias dictionary (academic-aliases-v1.0).
 *
 * - Maps ONLY exact lexical variants and unambiguous abbreviations.
 * - Does NOT equate distinct disciplines (e.g., computer_science != software_engineering).
 * - Rejects broad/ambiguous labels (e.g., "computing", "engineering") as AMBIGUOUS_FIELD.
 */
@Component
public class AcademicAliasDictionary {

    public static final String VERSION = "academic-aliases-v1.0";

    private static final Map<String, String> EXACT_ALIASES = Map.ofEntries(
            Map.entry("cs", "computer_science"),
            Map.entry("comp sci", "computer_science"),
            Map.entry("computer science", "computer_science"),
            Map.entry("se", "software_engineering"),
            Map.entry("software eng", "software_engineering"),
            Map.entry("software engineering", "software_engineering"),
            Map.entry("it", "information_technology"),
            Map.entry("info tech", "information_technology"),
            Map.entry("information technology", "information_technology"),
            Map.entry("ds", "data_science"),
            Map.entry("data science", "data_science"),
            Map.entry("ce", "computer_engineering"),
            Map.entry("computer eng", "computer_engineering"),
            Map.entry("computer engineering", "computer_engineering")
    );

    private static final Set<String> AMBIGUOUS_LABELS = Set.of(
            "computing",
            "engineering",
            "science",
            "technology",
            "general studies",
            "studies"
    );

    private static final String[] STRIP_PREFIXES_REGEX = {
            "^bachelor\\s+of\\s+science\\s+in\\s+",
            "^bachelor\\s+of\\s+arts\\s+in\\s+",
            "^bachelor\\s+of\\s+engineering\\s+in\\s+",
            "^bachelor\\s+of\\s+",
            "^master\\s+of\\s+science\\s+in\\s+",
            "^master\\s+of\\s+",
            "^b\\s*sc\\s+hons\\s+in\\s+",
            "^b\\s*sc\\s+in\\s+",
            "^b\\s*sc\\s+",
            "^m\\s*sc\\s+in\\s+",
            "^m\\s*sc\\s+",
            "^degree\\s+in\\s+",
            "^major\\s+in\\s+"
    };

    public record ResolutionResult(String normalizedText, String canonicalKey, boolean ambiguous) {}

    public ResolutionResult resolve(String rawField) {
        if (rawField == null || rawField.isBlank()) {
            return new ResolutionResult("", null, false);
        }
        String norm = normalize(rawField);
        if (norm.isEmpty()) {
            return new ResolutionResult("", null, false);
        }
        if (AMBIGUOUS_LABELS.contains(norm)) {
            return new ResolutionResult(norm, null, true);
        }
        String alias = EXACT_ALIASES.get(norm);
        if (alias != null) {
            return new ResolutionResult(norm, alias, false);
        }
        // Unlisted specific discipline gets its own exact normalized key so distinct fields never cross-match
        return new ResolutionResult(norm, norm.replace(' ', '_'), false);
    }

    public String normalize(String raw) {
        String s = raw.trim().toLowerCase(Locale.ROOT)
                .replaceAll("[&.,/\\-()]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
        for (String prefix : STRIP_PREFIXES_REGEX) {
            s = s.replaceFirst(prefix, "").trim();
        }
        s = s.replaceAll("\\s+(hons|honours)$", "").trim();
        return s;
    }
}
