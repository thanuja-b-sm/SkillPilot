package com.skillpilot.entity;

/**
 * Concrete work orientation / cognitive preference signals measured by the career questionnaire.
 * Conceptually distinct from technical skill proficiency.
 */
public enum WorkOrientationDimension {
    ANALYTICAL("Analytical & Quantitative", "Orientation toward data exploration, statistical analysis, and algorithmic decomposition."),
    SYSTEMS("Systems & Architectural", "Orientation toward high availability, distributed architecture, and platform scalability."),
    CREATIVE("Creative & Ergonomic", "Orientation toward user-centered design, UI ergonomics, and visual craft."),
    PEOPLE("People & Communication", "Orientation toward stakeholder alignment, cross-functional collaboration, and user research."),
    STRUCTURED_EXECUTION("Structured & Methodical", "Preference for rigorous processes, precision, and disciplined execution."),
    EXPLORATORY("Exploratory & Experimental", "Preference for novel research, rapid hypothesis testing, and technology exploration."),
    LEADERSHIP_OWNERSHIP("Ownership & Direction", "Orientation toward project accountability, technical vision, and leadership.");

    private final String displayName;
    private final String description;

    WorkOrientationDimension(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }
}
