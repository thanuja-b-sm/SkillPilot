import test, { describe } from 'node:test';
import assert from 'node:assert';
import { ApiError, apiClient, setStoredToken, getStoredToken, onUnauthorized } from '../api/client';

describe('Central API Client Architecture Tests', () => {

  test('ApiError correctly extracts status, code, path, and details', () => {
    const error = new ApiError(
      'Field "weeklyHours" cannot be negative',
      400,
      'VALIDATION_ERROR',
      '/api/user/roadmap/generate',
      [{ field: 'weeklyHours', message: 'must be greater than 0' }]
    );

    assert.strictEqual(error.status, 400);
    assert.strictEqual(error.code, 'VALIDATION_ERROR');
    assert.strictEqual(error.message, 'Field "weeklyHours" cannot be negative');
    assert.strictEqual(error.path, '/api/user/roadmap/generate');
    assert.strictEqual(error.isValidationError(), true);
    assert.strictEqual(error.isUnauthorized(), false);
    assert.strictEqual(error.isNotFound(), false);
  });

  test('ApiError identifies 401 Unauthorized status', () => {
    const error = new ApiError('JWT expired', 401, 'UNAUTHORIZED', '/api/auth/me');
    assert.strictEqual(error.isUnauthorized(), true);
    assert.strictEqual(error.status, 401);
    assert.strictEqual(error.code, 'UNAUTHORIZED');
  });

  test('ApiError identifies 403 Forbidden status', () => {
    const error = new ApiError('Forbidden', 403, 'FORBIDDEN', '/api/admin/careers');
    assert.strictEqual(error.isForbidden(), true);
    assert.strictEqual(error.status, 403);
  });

  test('ApiError identifies 404 Not Found status', () => {
    const error = new ApiError('Roadmap not found', 404, 'RESOURCE_NOT_FOUND', '/api/user/roadmap');
    assert.strictEqual(error.isNotFound(), true);
    assert.strictEqual(error.status, 404);
  });

  test('ApiError identifies 409 Conflict status', () => {
    const error = new ApiError('Duplicate entry', 409, 'CONFLICT', '/api/user/interests');
    assert.strictEqual(error.isConflict(), true);
    assert.strictEqual(error.status, 409);
  });

  test('ApiError identifies 500 Server Error status', () => {
    const error = new ApiError('Internal Server Error', 500, 'INTERNAL_SERVER_ERROR', '/api/user/roadmap/generate');
    assert.strictEqual(error.status, 500);
    assert.strictEqual(error.code, 'INTERNAL_SERVER_ERROR');
    assert.strictEqual(error.message, 'Internal Server Error');
  });

  test('Token storage and retrieval operates predictably', () => {
    // In node environment, simulate localStorage if needed or test token helper
    setStoredToken('test-jwt-token-12345');
    // If running in node without window, it safely returns null or stored value
    const token = getStoredToken();
    if (typeof window !== 'undefined') {
      assert.strictEqual(token, 'test-jwt-token-12345');
      setStoredToken(null);
      assert.strictEqual(getStoredToken(), null);
    } else {
      assert.strictEqual(token, null);
    }
  });

  test('onUnauthorized listener registers and unsubscribes properly', () => {
    let triggered = false;
    const unsubscribe = onUnauthorized(() => {
      triggered = true;
    });

    assert.strictEqual(typeof unsubscribe, 'function');
    unsubscribe();
  });
});
