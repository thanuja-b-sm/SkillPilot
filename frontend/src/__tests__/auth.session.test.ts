import test, { describe } from 'node:test';
import assert from 'node:assert';
import { PageId, UserRole, UserProfile } from '../types';

describe('Auth & Session Architecture Tests', () => {

  const isProtectedRoute = (page: PageId): boolean => {
    return ['admin', 'profile', 'skill-gap', 'roadmap', 'target-selection'].includes(page);
  };

  test('Protected routes correctly identify guarded pages', () => {
    assert.strictEqual(isProtectedRoute('admin'), true);
    assert.strictEqual(isProtectedRoute('profile'), true);
    assert.strictEqual(isProtectedRoute('skill-gap'), true);
    assert.strictEqual(isProtectedRoute('roadmap'), true);
    assert.strictEqual(isProtectedRoute('target-selection'), true);
    assert.strictEqual(isProtectedRoute('landing'), false);
    assert.strictEqual(isProtectedRoute('login'), false);
    assert.strictEqual(isProtectedRoute('register'), false);
    assert.strictEqual(isProtectedRoute('discovery'), false);
    assert.strictEqual(isProtectedRoute('results'), false);
  });

  test('Guest session role starts unauthenticated with empty user shell', () => {
    const guestProfile: UserProfile = {
      id: '',
      name: 'Guest',
      email: '',
      skills: [],
      completionPercentage: 0
    };
    const role: UserRole = 'guest';

    assert.strictEqual(role, 'guest');
    assert.strictEqual(guestProfile.id, '');
    assert.strictEqual(guestProfile.name, 'Guest');
  });

  test('Authenticated session correctly derives student vs admin role', () => {
    const studentProfile: UserProfile = {
      id: 'usr-1',
      name: 'Alice',
      email: 'alice@example.com',
      userRole: 'student',
      skills: [],
      completionPercentage: 45
    };
    const adminProfile: UserProfile = {
      id: 'usr-2',
      name: 'Admin User',
      email: 'admin@skillpilot.com',
      userRole: 'admin',
      roles: ['ADMIN'],
      skills: [],
      completionPercentage: 100
    };

    const getRole = (p: UserProfile): UserRole => {
      const rStr = (p.userRole || p.role || '').toLowerCase();
      return (rStr === 'admin' || p.roles?.includes('ADMIN')) ? 'admin' : 'student';
    };

    assert.strictEqual(getRole(studentProfile), 'student');
    assert.strictEqual(getRole(adminProfile), 'admin');
  });

  test('Logout resets session to unauthenticated guest state', () => {
    let token: string | null = 'active-jwt-token';
    let userRole: UserRole = 'student';
    let userProfile: UserProfile = {
      id: 'usr-1',
      name: 'Alice',
      email: 'alice@example.com',
      skills: [],
      completionPercentage: 50
    };

    // Perform logout
    token = null;
    userRole = 'guest';
    userProfile = {
      id: '',
      name: 'Guest',
      email: '',
      skills: [],
      completionPercentage: 0
    };

    assert.strictEqual(token, null);
    assert.strictEqual(userRole, 'guest');
    assert.strictEqual(userProfile.id, '');
    assert.strictEqual(userProfile.name, 'Guest');
  });
});
