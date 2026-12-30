import test from 'node:test';
import assert from 'node:assert/strict';
import { formatScore, partitionScatterPoints, sortGuidanceResults } from '../features/guidance-v2/helpers';
import type { GuidanceEvaluationDto } from '../features/guidance-v2/types';

function makeEval(
  id: string,
  title: string,
  suit: number | null,
  read: number | null,
  fulfill: number | null
): GuidanceEvaluationDto {
  return {
    evaluationId: `ev-${id}`,
    careerId: id,
    careerTitle: title,
    category: 'ICT',
    isCurrent: true,
    evaluatedAt: '2026-12-30T00:00:00Z',
    configVersion: 'phase4-v1.0',
    suitabilityVersion: 'suitability-v1',
    readinessVersion: 'readiness-v1',
    phase3Snapshot: { interestProfileId: null, interestVersionCode: null },
    careerReferenceVersions: {
      careerRiasecProfileId: null,
      careerRiasecSourceScale: null,
      okbPublicationId: null,
      careerWorkValuesVersion: null,
      academicAliasVersion: 'academic-aliases-v1.0',
      careerRequirementsSnapshotSha256: 'a'.repeat(64),
      inputSnapshotSha256: 'b'.repeat(64),
      snapshotChecksumValid: true,
    },
    suitability: {
      score: suit,
      coveragePct: suit === null ? 0 : 80,
      confidence: suit === null ? 'INSUFFICIENT_EVIDENCE' : 'HIGH',
      isExploratory: true,
      elevationWarning: false,
      riasecAlignment: { score: suit, weight: 0.55, eligibleDimensions: 6, totalDimensions: 6, sourceScale: null, status: 'AVAILABLE' },
      workValuesAlignment: { score: null, weight: 0.2, eligibleValues: 0, totalValues: 6, status: 'UNAVAILABLE_NO_CAREER_PROFILE' },
      academicAlignment: { score: null, weight: 0.25, status: 'STUDENT_FIELD_MISSING', relevanceTier: null, qualificationCompatibility: 'NOT_EVALUATED_NO_CAREER_REQUIREMENT', matchedField: null },
      alignedSignals: [],
      mismatchSignals: [],
      missingDimensions: [],
      notice: 'Exploratory',
    },
    readiness: {
      readinessScore: read,
      conservativeFulfillmentScore: fulfill,
      band: read === null ? 'NO_SKILL_EVIDENCE' : 'DEVELOPING',
      skillCoveragePct: read === null ? 0 : 75,
      assessedSkillsCount: read === null ? 0 : 3,
      totalRequiredSkillsCount: 4,
      metSkillsCount: 1,
      essentialMetCount: 1,
      essentialTotalCount: 3,
      verificationSummary: {
        verifiedAssessedCount: 0,
        partiallyVerifiedAssessedCount: 0,
        unverifiedAssessedCount: 0,
        verificationRatePct: null,
        anyVerifiedAssessedCount: 0,
        anyVerifiedScoredAssessedCount: 0,
        anyVerifiedArtifactAssessedCount: 0,
        anyVerifiedRatePct: null,
      },
      metSkills: [],
      gaps: [],
    },
  };
}

test('formatScore distinguishes null from explicit numeric 0', () => {
  assert.equal(formatScore(null, 'Unassessed'), 'Unassessed');
  assert.equal(formatScore(undefined, 'Unavailable'), 'Unavailable');
  assert.equal(formatScore(0), '0.0');
  assert.equal(formatScore(91.11), '91.1');
});

test('sortGuidanceResults sorts independently with NULL scores last', () => {
  const rows = [
    makeEval('c1', 'Alpha', null, 80, 70),
    makeEval('c2', 'Beta', 90, null, 0),
    makeEval('c3', 'Gamma', 60, 95, 85),
  ];
  assert.deepEqual(
    sortGuidanceResults(rows, 'suitability').map(r => r.careerId),
    ['c2', 'c3', 'c1']
  );
  assert.deepEqual(
    sortGuidanceResults(rows, 'readiness').map(r => r.careerId),
    ['c3', 'c1', 'c2']
  );
  assert.deepEqual(
    sortGuidanceResults(rows, 'fulfillment').map(r => r.careerId),
    ['c3', 'c1', 'c2']
  );
  assert.deepEqual(
    sortGuidanceResults(rows, 'title').map(r => r.careerId),
    ['c1', 'c2', 'c3']
  );
});

test('partitionScatterPoints never coerces NULL scores to zero on plot', () => {
  const rows = [
    makeEval('ok', 'Plottable', 80, 70, 50),
    makeEval('nosuit', 'NoSuit', null, 70, 50),
    makeEval('noread', 'NoRead', 80, null, null),
  ];
  const { plottable, excluded } = partitionScatterPoints(rows);
  assert.deepEqual(plottable.map(r => r.careerId), ['ok']);
  assert.deepEqual(excluded.map(r => r.careerId), ['nosuit', 'noread']);
});
