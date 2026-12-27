/**
 * SkillPilot V3 Canonical Product Analytics & Behavior Intelligence Client
 *
 * Implements:
 * - Session ID lifecycle (sessionStorage)
 * - Queue buffer with 4s timer / 10-item auto-flush
 * - Debouncing/throttling against React re-render storms
 * - Client-side privacy scrubbing (disallowed sensitive parameters)
 * - Beacon / keepalive flush on pagehide
 */

import { analyticsApi, ProductEventPayload } from '../api/analytics.api';
import { getStoredToken } from '../api/client';

// Canonical event names matching backend ProductEventTaxonomy
export const ProductEvent = {
  // Auth
  USER_REGISTERED: 'USER_REGISTERED',
  USER_LOGIN: 'USER_LOGIN',
  USER_LOGOUT: 'USER_LOGOUT',
  PROFILE_UPDATED: 'PROFILE_UPDATED',

  // Discovery
  DISCOVERY_STARTED: 'DISCOVERY_STARTED',
  QUESTION_ANSWERED: 'QUESTION_ANSWERED',
  INTERESTS_UPDATED: 'INTERESTS_UPDATED',
  SKILL_ASSESSED: 'SKILL_ASSESSED',
  DISCOVERY_COMPLETED: 'DISCOVERY_COMPLETED',

  // Career Matching & Targeting
  MATCHES_VIEWED: 'MATCHES_VIEWED',
  CAREER_VIEWED: 'CAREER_VIEWED',
  CAREER_COMPARED: 'CAREER_COMPARED',
  CAREER_SAVED: 'CAREER_SAVED',
  CAREER_UNSAVED: 'CAREER_UNSAVED',
  CAREER_TARGETED: 'CAREER_TARGETED',
  TARGET_CHANGED: 'TARGET_CHANGED',

  // Skill Gap & Market
  SKILL_GAP_VIEWED: 'SKILL_GAP_VIEWED',
  BENCHMARK_INTERACTED: 'BENCHMARK_INTERACTED',

  // Roadmap Execution
  ROADMAP_GENERATED: 'ROADMAP_GENERATED',
  ROADMAP_REGENERATED: 'ROADMAP_REGENERATED',
  ROADMAP_VIEWED: 'ROADMAP_VIEWED',
  ROADMAP_TASK_STARTED: 'ROADMAP_TASK_STARTED',
  ROADMAP_TASK_COMPLETED: 'ROADMAP_TASK_COMPLETED',
  ROADMAP_TASK_SKIPPED: 'ROADMAP_TASK_SKIPPED',
  ROADMAP_TASK_DEFERRED: 'ROADMAP_TASK_DEFERRED',
  ROADMAP_TASK_MOVED: 'ROADMAP_TASK_MOVED',

  // Learning Resources
  RESOURCE_OPENED: 'RESOURCE_OPENED',
  RESOURCE_SAVED: 'RESOURCE_SAVED',
  RESOURCE_UNSAVED: 'RESOURCE_UNSAVED',
  RESOURCE_RATED: 'RESOURCE_RATED',

  // AI Experience Layer
  AI_PROMPT_SENT: 'AI_PROMPT_SENT',
  AI_RESPONSE_RECEIVED: 'AI_RESPONSE_RECEIVED',
  AI_RESPONSE_FALLBACK: 'AI_RESPONSE_FALLBACK',

  // Support
  SUPPORT_TICKET_CREATED: 'SUPPORT_TICKET_CREATED',
  SUPPORT_TICKET_REPLIED: 'SUPPORT_TICKET_REPLIED',
  SUPPORT_TICKET_RESOLVED: 'SUPPORT_TICKET_RESOLVED',
  SUPPORT_TICKET_REOPENED: 'SUPPORT_TICKET_REOPENED',

  // Navigation
  PAGE_VIEWED: 'PAGE_VIEWED'
} as const;

export type ProductEventType = typeof ProductEvent[keyof typeof ProductEvent];

const PROHIBITED_KEYS = new Set([
  'password', 'passwordhash', 'secret', 'token', 'jwt', 'apikey', 'api_key',
  'otp', 'code', 'ticketbody', 'ticket_body', 'message', 'replytext', 'reply_text',
  'adminnote', 'admin_notes', 'prompt', 'userprompt', 'user_prompt', 'systemprompt',
  'system_prompt', 'emailcontent', 'body'
]);

class AnalyticsService {
  private queue: ProductEventPayload[] = [];
  private flushTimer: ReturnType<typeof setTimeout> | null = null;
  private readonly FLUSH_INTERVAL_MS = 4000;
  private readonly BATCH_THRESHOLD = 10;
  private readonly THROTTLE_WINDOW_MS = 5000;
  private recentEvents: Map<string, number> = new Map();
  private sessionId: string;

  constructor() {
    this.sessionId = this.getOrCreateSessionId();
    this.initLifecycleListeners();
  }

  public getSessionId(): string {
    return this.sessionId;
  }

  private getOrCreateSessionId(): string {
    if (typeof window === 'undefined') return 'session_test_node_env';
    try {
      let id = sessionStorage.getItem('sp_analytics_session_id');
      if (!id) {
        id = 'sess_' + Math.random().toString(36).substring(2, 15) + '_' + Date.now().toString(36);
        sessionStorage.setItem('sp_analytics_session_id', id);
      }
      return id;
    } catch {
      return 'sess_fallback_' + Date.now();
    }
  }

  private initLifecycleListeners() {
    if (typeof window === 'undefined') return;

    window.addEventListener('pagehide', () => {
      this.flushSync();
    });

    document.addEventListener('visibilitychange', () => {
      if (document.visibilityState === 'hidden') {
        this.flushSync();
      }
    });
  }

  private sanitizeProperties(props?: Record<string, unknown>): Record<string, unknown> | undefined {
    if (!props) return undefined;
    const clean: Record<string, unknown> = {};

    for (const [key, value] of Object.entries(props)) {
      const lowerKey = key.toLowerCase().replace(/[^a-z0-9]/g, '');
      if (PROHIBITED_KEYS.has(lowerKey)) {
        continue;
      }

      if (typeof value === 'string') {
        clean[key] = value.length > 256 ? value.substring(0, 256) + '...' : value;
      } else if (typeof value === 'number' || typeof value === 'boolean') {
        clean[key] = value;
      } else if (value === null) {
        clean[key] = null;
      } else if (Array.isArray(value)) {
        clean[key] = value.slice(0, 20);
      }
    }

    return clean;
  }

  /**
   * Tracks a canonical product event with debouncing for high-frequency render events
   */
  public track(
    eventName: ProductEventType,
    options?: {
      feature?: string;
      entityType?: string;
      entityId?: string;
      properties?: Record<string, unknown>;
      correlationId?: string;
      force?: boolean;
    }
  ): void {
    const feature = options?.feature || 'GENERAL';
    const entityId = options?.entityId;

    // Throttle duplicate view/navigation events in a 5s window
    const throttleKey = `${eventName}:${entityId || ''}`;
    const now = Date.now();
    const lastSeen = this.recentEvents.get(throttleKey);

    if (!options?.force && lastSeen && now - lastSeen < this.THROTTLE_WINDOW_MS) {
      return; // Skip throttled re-render storm
    }
    this.recentEvents.set(throttleKey, now);

    // Garbage-collect throttle cache if large
    if (this.recentEvents.size > 200) {
      for (const [k, timestamp] of this.recentEvents.entries()) {
        if (now - timestamp > this.THROTTLE_WINDOW_MS * 2) {
          this.recentEvents.delete(k);
        }
      }
    }

    const payload: ProductEventPayload = {
      eventName,
      eventVersion: 1,
      source: 'FRONTEND',
      feature,
      entityType: options?.entityType,
      entityId: options?.entityId,
      properties: this.sanitizeProperties(options?.properties),
      idempotencyKey: 'fe_' + Math.random().toString(36).substring(2, 11) + '_' + Date.now(),
      correlationId: options?.correlationId,
      occurredAt: new Date().toISOString()
    };

    this.queue.push(payload);

    if (this.queue.length >= this.BATCH_THRESHOLD) {
      this.flush();
    } else {
      this.scheduleFlush();
    }
  }

  private scheduleFlush() {
    if (this.flushTimer !== null) return;
    this.flushTimer = setTimeout(() => {
      this.flush();
    }, this.FLUSH_INTERVAL_MS);
  }

  public async flush(): Promise<void> {
    if (this.flushTimer !== null) {
      clearTimeout(this.flushTimer);
      this.flushTimer = null;
    }

    if (this.queue.length === 0) return;

    const batch = [...this.queue];
    this.queue = [];

    try {
      await analyticsApi.ingestEvents(batch);
    } catch {
      // Re-queue items if batch failed, up to 50 items cap
      this.queue = [...batch.slice(-30), ...this.queue].slice(0, 50);
    }
  }

  private flushSync(): void {
    if (this.queue.length === 0) return;
    const batch = [...this.queue];
    this.queue = [];

    try {
      const token = getStoredToken();
      const body = JSON.stringify({ events: batch });
      const headers: Record<string, string> = { 'Content-Type': 'application/json' };
      if (token) headers['Authorization'] = `Bearer ${token}`;

      if (typeof navigator !== 'undefined' && 'sendBeacon' in navigator && !token) {
        // sendBeacon doesn't support custom Authorization header
        const blob = new Blob([body], { type: 'application/json' });
        navigator.sendBeacon('/api/analytics/events', blob);
      } else {
        fetch('/api/analytics/events', {
          method: 'POST',
          headers,
          body,
          keepalive: true
        }).catch(() => {});
      }
    } catch {
      // Ignore background unload failure
    }
  }

  // ==========================================
  // CONVENIENCE INSTRUMENTATION METHODS
  // ==========================================

  public pageView(pageName: string, properties?: Record<string, unknown>): void {
    const currentPath = typeof window !== 'undefined' ? window.location.pathname : pageName;
    this.track(ProductEvent.PAGE_VIEWED, {
      feature: 'NAVIGATION',
      entityType: 'PAGE',
      entityId: pageName,
      properties: { path: currentPath, ...properties }
    });
  }

  public careerView(careerId: string, careerTitle: string, properties?: Record<string, unknown>): void {
    this.track(ProductEvent.CAREER_VIEWED, {
      feature: 'CAREERS',
      entityType: 'CAREER',
      entityId: careerId,
      properties: { title: careerTitle, ...properties }
    });
  }

  public matchesView(matchCount?: number, properties?: Record<string, unknown>): void {
    this.track(ProductEvent.MATCHES_VIEWED, {
      feature: 'MATCHING',
      properties: { matchCount, ...properties }
    });
  }

  public skillGapView(careerId?: string, careerTitle?: string, gapCount?: number): void {
    this.track(ProductEvent.SKILL_GAP_VIEWED, {
      feature: 'SKILL_GAP',
      entityType: 'CAREER',
      entityId: careerId,
      properties: { title: careerTitle, gapCount }
    });
  }

  public roadmapView(roadmapId?: string, careerId?: string, progressPct?: number): void {
    this.track(ProductEvent.ROADMAP_VIEWED, {
      feature: 'ROADMAP',
      entityType: 'ROADMAP',
      entityId: roadmapId,
      properties: { careerId, progressPct }
    });
  }

  public benchmarkInteracted(careerId?: string, benchmarkType?: string): void {
    this.track(ProductEvent.BENCHMARK_INTERACTED, {
      feature: 'MARKET',
      entityType: 'CAREER',
      entityId: careerId,
      properties: { benchmarkType }
    });
  }

  public careerCompared(careerId1: string, careerId2: string): void {
    this.track(ProductEvent.CAREER_COMPARED, {
      feature: 'CAREERS',
      entityType: 'CAREER',
      entityId: careerId1,
      properties: { comparedTo: careerId2 }
    });
  }
}

export const analytics = new AnalyticsService();
export const analyticsClient = analytics;
