package com.skillpilot.service.analytics;

import java.util.Set;

/**
 * Authoritative Canonical Product Event Taxonomy for SkillPilot V3.
 * Defines immutable, standardized event names and allowed set for data quality enforcement.
 */
public final class ProductEventTaxonomy {
    private ProductEventTaxonomy() {}

    // AUTH
    public static final String USER_REGISTERED = "USER_REGISTERED";
    public static final String USER_LOGIN = "USER_LOGIN";
    public static final String USER_LOGOUT = "USER_LOGOUT";

    // DISCOVERY
    public static final String DISCOVERY_STARTED = "DISCOVERY_STARTED";
    public static final String DISCOVERY_STEP_COMPLETED = "DISCOVERY_STEP_COMPLETED";
    public static final String DISCOVERY_COMPLETED = "DISCOVERY_COMPLETED";
    public static final String INTERESTS_UPDATED = "INTERESTS_UPDATED";

    // CAREERS
    public static final String CAREER_VIEWED = "CAREER_VIEWED";
    public static final String CAREER_SAVED = "CAREER_SAVED";
    public static final String CAREER_UNSAVED = "CAREER_UNSAVED";
    public static final String CAREER_TARGETED = "CAREER_TARGETED";
    public static final String TARGET_CHANGED = "TARGET_CHANGED";

    // MATCHES
    public static final String MATCHES_VIEWED = "MATCHES_VIEWED";
    public static final String CAREER_DETAILS_VIEWED = "CAREER_DETAILS_VIEWED";

    // SKILLS
    public static final String SKILL_ASSESSED = "SKILL_ASSESSED";
    public static final String SKILL_EVIDENCE_UPDATED = "SKILL_EVIDENCE_UPDATED";

    // SKILL GAP
    public static final String SKILL_GAP_VIEWED = "SKILL_GAP_VIEWED";

    // ROADMAP
    public static final String ROADMAP_GENERATED = "ROADMAP_GENERATED";
    public static final String ROADMAP_VIEWED = "ROADMAP_VIEWED";
    public static final String ROADMAP_REGENERATED = "ROADMAP_REGENERATED";
    public static final String ROADMAP_TASK_STARTED = "ROADMAP_TASK_STARTED";
    public static final String ROADMAP_TASK_COMPLETED = "ROADMAP_TASK_COMPLETED";
    public static final String ROADMAP_TASK_SKIPPED = "ROADMAP_TASK_SKIPPED";
    public static final String ROADMAP_TASK_DEFERRED = "ROADMAP_TASK_DEFERRED";
    public static final String ROADMAP_TASK_MOVED = "ROADMAP_TASK_MOVED";

    // RESOURCES
    public static final String RESOURCE_LIST_VIEWED = "RESOURCE_LIST_VIEWED";
    public static final String RESOURCE_OPENED = "RESOURCE_OPENED";
    public static final String RESOURCE_SAVED = "RESOURCE_SAVED";
    public static final String RESOURCE_UNSAVED = "RESOURCE_UNSAVED";

    // MARKET
    public static final String MARKET_SNAPSHOT_VIEWED = "MARKET_SNAPSHOT_VIEWED";

    // AI
    public static final String AI_EXPLANATION_REQUESTED = "AI_EXPLANATION_REQUESTED";
    public static final String AI_RESPONSE_RECEIVED = "AI_RESPONSE_RECEIVED";
    public static final String AI_RESPONSE_FALLBACK = "AI_RESPONSE_FALLBACK";

    // SUPPORT
    public static final String SUPPORT_TICKET_CREATED = "SUPPORT_TICKET_CREATED";
    public static final String SUPPORT_TICKET_REPLIED = "SUPPORT_TICKET_REPLIED";
    public static final String SUPPORT_TICKET_RESOLVED = "SUPPORT_TICKET_RESOLVED";
    public static final String SUPPORT_TICKET_REOPENED = "SUPPORT_TICKET_REOPENED";

    // NAVIGATION
    public static final String PAGE_VIEWED = "PAGE_VIEWED";

    public static final Set<String> ALLOWED_EVENTS = Set.of(
            USER_REGISTERED, USER_LOGIN, USER_LOGOUT,
            DISCOVERY_STARTED, DISCOVERY_STEP_COMPLETED, DISCOVERY_COMPLETED, INTERESTS_UPDATED,
            CAREER_VIEWED, CAREER_SAVED, CAREER_UNSAVED, CAREER_TARGETED, TARGET_CHANGED,
            MATCHES_VIEWED, CAREER_DETAILS_VIEWED,
            SKILL_ASSESSED, SKILL_EVIDENCE_UPDATED,
            SKILL_GAP_VIEWED,
            ROADMAP_GENERATED, ROADMAP_VIEWED, ROADMAP_REGENERATED,
            ROADMAP_TASK_STARTED, ROADMAP_TASK_COMPLETED, ROADMAP_TASK_SKIPPED,
            ROADMAP_TASK_DEFERRED, ROADMAP_TASK_MOVED,
            RESOURCE_LIST_VIEWED, RESOURCE_OPENED, RESOURCE_SAVED, RESOURCE_UNSAVED,
            MARKET_SNAPSHOT_VIEWED,
            AI_EXPLANATION_REQUESTED, AI_RESPONSE_RECEIVED, AI_RESPONSE_FALLBACK,
            SUPPORT_TICKET_CREATED, SUPPORT_TICKET_REPLIED, SUPPORT_TICKET_RESOLVED, SUPPORT_TICKET_REOPENED,
            PAGE_VIEWED
    );

    public static boolean isAllowed(String eventName) {
        return eventName != null && ALLOWED_EVENTS.contains(eventName);
    }
}
