import { test, describe, beforeEach, afterEach } from 'node:test';
import assert from 'node:assert';
import { learningResourceApi } from '../api/learningResource.api';
import { setStoredToken } from '../api/client';
import { LearningResource } from '../types';

describe('Phase 8: Learning Resources Architecture Tests', () => {
  let originalFetch: typeof globalThis.fetch;
  let interceptedCalls: Array<{ url: string; method: string; body?: any; headers?: any }> = [];

  beforeEach(() => {
    originalFetch = globalThis.fetch;
    interceptedCalls = [];
    setStoredToken('test-phase8-token');

    globalThis.fetch = (async (input: RequestInfo | URL, init?: RequestInit) => {
      const url = input.toString();
      const method = init?.method || 'GET';
      const body = init?.body ? JSON.parse(init.body.toString()) : undefined;
      interceptedCalls.push({ url, method, body, headers: init?.headers });

      if (url.includes('/api/skills/python/learning-resources')) {
        const dummy: LearningResource[] = [
          {
            id: 'res-python-tut',
            title: 'Official Python Tutorial',
            provider: 'Python Software Foundation',
            url: 'https://docs.python.org/3/tutorial/',
            resourceType: 'TUTORIAL',
            difficulty: 'BEGINNER',
            language: 'en',
            estimatedMinutes: 240,
            accessType: 'FREE',
            isFree: true,
            source: 'CURATED',
            status: 'ACTIVE',
            whyRecommended: 'Official documentation and tutorials directly develop Python core proficiency.'
          }
        ];
        return new Response(JSON.stringify(dummy), {
          status: 200,
          headers: { 'Content-Type': 'application/json' }
        });
      }

      if (url.includes('/api/user/roadmap/tasks/task-123/resources')) {
        const dummy: LearningResource[] = [
          {
            id: 'res-aws-getstarted',
            title: 'AWS Getting Started Resource Center',
            provider: 'Amazon Web Services',
            url: 'https://aws.amazon.com/getting-started/',
            resourceType: 'TUTORIAL',
            difficulty: 'BEGINNER',
            language: 'en',
            estimatedMinutes: 120,
            accessType: 'FREE',
            isFree: true,
            source: 'CURATED',
            status: 'ACTIVE',
            whyRecommended: 'Directly addresses AWS cloud architecture foundations.'
          }
        ];
        return new Response(JSON.stringify(dummy), {
          status: 200,
          headers: { 'Content-Type': 'application/json' }
        });
      }

      if (url.includes('/api/user/learning-resources/res-1/track')) {
        return new Response(JSON.stringify({ success: true, message: 'Tracked' }), {
          status: 200,
          headers: { 'Content-Type': 'application/json' }
        });
      }

      if (url.includes('/api/user/learning-resources/saved')) {
        return new Response(JSON.stringify([]), {
          status: 200,
          headers: { 'Content-Type': 'application/json' }
        });
      }

      return new Response(JSON.stringify({}), {
        status: 200,
        headers: { 'Content-Type': 'application/json' }
      });
    }) as any;
  });

  afterEach(() => {
    globalThis.fetch = originalFetch;
    setStoredToken(null);
  });

  test('getBySkill retrieves authoritative learning resources for a skill', async () => {
    const res = await learningResourceApi.getBySkill('python');
    assert.strictEqual(res.length, 1);
    assert.strictEqual(res[0].id, 'res-python-tut');
    assert.strictEqual(res[0].provider, 'Python Software Foundation');
    assert.strictEqual(res[0].accessType, 'FREE');
    assert.strictEqual(interceptedCalls[0].url.endsWith('/api/skills/python/learning-resources'), true);
    assert.strictEqual(interceptedCalls[0].method, 'GET');
  });

  test('getByTask retrieves recommended learning resources for a roadmap task', async () => {
    const res = await learningResourceApi.getByTask('task-123');
    assert.strictEqual(res.length, 1);
    assert.strictEqual(res[0].id, 'res-aws-getstarted');
    assert.strictEqual(res[0].difficulty, 'BEGINNER');
    assert.strictEqual(interceptedCalls[0].url.endsWith('/api/user/roadmap/tasks/task-123/resources'), true);
    assert.strictEqual(interceptedCalls[0].method, 'GET');
  });

  test('track persists OPENED and SAVED signals with taskId query parameter', async () => {
    const trackRes = await learningResourceApi.track('res-1', { interactionType: 'OPENED' }, 'task-123');
    assert.strictEqual(trackRes.success, true);
    assert.strictEqual(interceptedCalls.length, 1);
    assert.strictEqual(interceptedCalls[0].url.includes('/api/user/learning-resources/res-1/track?taskId=task-123'), true);
    assert.strictEqual(interceptedCalls[0].method, 'POST');
    assert.deepStrictEqual(interceptedCalls[0].body, { interactionType: 'OPENED' });
  });

  test('Frontend enforces evidence boundary: tracking interaction does not touch task status or skill score', async () => {
    await learningResourceApi.track('res-1', { interactionType: 'SAVED' });
    // Verify only the learning-resources endpoint was hit, never roadmap or user skills
    assert.strictEqual(interceptedCalls.length, 1);
    assert.strictEqual(interceptedCalls[0].url.includes('/api/user/learning-resources/res-1/track'), true);
    assert.strictEqual(interceptedCalls.some(c => c.url.includes('/complete') || c.url.includes('/skills')), false);
  });
});
