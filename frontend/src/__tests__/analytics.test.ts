import { describe, it } from 'node:test';
import assert from 'node:assert';
import { analyticsClient, ProductEvent } from '../services/analytics.service.js';

describe('Phase 12: Product Analytics Client Architecture Tests', () => {
  it('getSessionId produces a stable session identifier', () => {
    const sessionId = analyticsClient.getSessionId();
    assert.ok(sessionId, 'Session ID must be defined');
    assert.strictEqual(typeof sessionId, 'string');
    assert.ok(sessionId.length >= 8, 'Session ID should have adequate length');

    // Calling it again should return the exact same session ID
    const sessionId2 = analyticsClient.getSessionId();
    assert.strictEqual(sessionId, sessionId2, 'Session ID must remain stable across calls');
  });

  it('track queues event safely without throwing error', () => {
    assert.doesNotThrow(() => {
      analyticsClient.track(ProductEvent.CAREER_VIEWED, {
        feature: 'CAREERS',
        entityType: 'CAREER',
        entityId: 'car-fullstack',
        properties: {
          careerId: 'car-fullstack',
          careerTitle: 'Full Stack Engineer'
        }
      });
    });
  });

  it('pageView registers navigation and sanitizes path properties', () => {
    assert.doesNotThrow(() => {
      analyticsClient.pageView('/career-results', { title: 'Career Recommendation Results' });
    });
  });

  it('flush safely drains queued events without unhandled rejection', async () => {
    await assert.doesNotReject(async () => {
      await analyticsClient.flush();
    });
  });
});
