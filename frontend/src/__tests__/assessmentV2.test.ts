import test from 'node:test';
import assert from 'node:assert/strict';
import {
  EVIDENCE_SOURCE_META,
  formatInterestScore,
  formatProficiency,
  validateArtifactUrl,
  VERIFICATION_STATUS_META,
} from '../features/assessment-v2/helpers';

test('formatInterestScore distinguishes null (Unassessed) from numeric 0', () => {
  assert.equal(formatInterestScore(null), 'Unassessed');
  assert.equal(formatInterestScore(undefined), 'Unassessed');
  assert.equal(formatInterestScore(0), '0 / 100');
  assert.equal(formatInterestScore(75.4), '75 / 100');
  assert.equal(formatInterestScore(100), '100 / 100');
});

test('formatProficiency distinguishes null (Unassessed) from numeric 0', () => {
  assert.equal(formatProficiency(null), 'Unassessed');
  assert.equal(formatProficiency(undefined), 'Unassessed');
  assert.match(formatProficiency(0), /^0 /);
  assert.match(formatProficiency(5), /^5 /);
});

test('validateArtifactUrl allows blank and http/https, rejects unsafe schemes', () => {
  assert.equal(validateArtifactUrl(''), null);
  assert.equal(validateArtifactUrl('   '), null);
  assert.equal(validateArtifactUrl('https://github.com/student/project'), null);
  assert.equal(validateArtifactUrl('http://example.edu/lab1'), null);
  assert.notEqual(validateArtifactUrl('javascript:alert(1)'), null);
  assert.notEqual(validateArtifactUrl('ftp://files.example.com/a'), null);
  assert.notEqual(validateArtifactUrl('not-a-url'), null);
});

test('evidence source and verification status labels are cleanly defined and separate', () => {
  assert.equal(Object.keys(EVIDENCE_SOURCE_META).length, 6);
  assert.equal(Object.keys(VERIFICATION_STATUS_META).length, 3);
  assert.equal(VERIFICATION_STATUS_META.UNVERIFIED.label, 'Unverified');
  assert.equal(VERIFICATION_STATUS_META.PARTIALLY_VERIFIED.label, 'Partially Verified');
  assert.equal(VERIFICATION_STATUS_META.VERIFIED.label, 'Verified');
});
