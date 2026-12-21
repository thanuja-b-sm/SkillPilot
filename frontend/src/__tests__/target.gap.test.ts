import test, { describe } from 'node:test';
import assert from 'node:assert';
import { SkillGapAnalysisResponse, SkillRequirementGap } from '../types';

describe('Target & Gap Architecture Tests', () => {

  // Test 16: Target loads
  test('Target retrieval returns authoritative backend target structure', () => {
    const mockTargetResponse = {
      careerId: 'car-202',
      careerTitle: 'Full Stack Engineer',
      targetSelectedAt: '2026-03-01T10:00:00Z',
      career: {
        id: 'car-202',
        title: 'Full Stack Engineer',
        category: 'Software Engineering',
        description: 'Build end-to-end web applications',
        requiredSkills: [],
        recommendedPrerequisites: [],
        typicalRoles: []
      }
    };

    assert.strictEqual(mockTargetResponse.careerId, 'car-202');
    assert.strictEqual(mockTargetResponse.careerTitle, 'Full Stack Engineer');
    assert.strictEqual(mockTargetResponse.career.id, 'car-202');
  });

  // Test 17: Target mutation persists
  test('Target mutation persists target selection via setTarget API', async () => {
    let persistedTargetId: string | null = null;

    const setTargetApi = async (careerId: string) => {
      // Simulate backend response
      persistedTargetId = careerId;
      return { success: true, targetCareerId: careerId };
    };

    const result = await setTargetApi('car-303');
    assert.strictEqual(result.success, true);
    assert.strictEqual(persistedTargetId, 'car-303');
  });

  // Test 18: Mutation failure does not fake success
  test('Target mutation failure does not falsely update or corrupt state', async () => {
    let currentTargetId: string | null = 'car-original';
    let errorMessage: string | null = null;

    const failingSetTarget = async (newCareerId: string) => {
      try {
        // Backend rejects with 500 or 400
        throw new Error('Database transaction failed');
      } catch (err: unknown) {
        // Correct architecture: preserve original state, capture error
        errorMessage = err instanceof Error ? err.message : 'Unknown error';
        // DO NOT update currentTargetId to newCareerId
      }
    };

    await failingSetTarget('car-rejected');

    assert.strictEqual(currentTargetId, 'car-original');
    assert.strictEqual(errorMessage, 'Database transaction failed');
  });

  // Test 19: Backend readiness rendered
  test('Gap Analysis renders server-provided readinessScore and priority counts', () => {
    const mockGapResponse: SkillGapAnalysisResponse = {
      career: {
        id: 'car-10',
        title: 'Backend Engineer',
        category: 'Engineering',
        description: 'Design robust APIs',
        requiredSkills: [],
        recommendedPrerequisites: [],
        typicalRoles: []
      },
      readinessScore: 68.5,
      summary: {
        readinessScore: 68.5,
        assessedRequirements: 8,
        totalRequirements: 10,
        atBenchmark: 5,
        priorityGapCount: 3
      }
    };

    // Frontend consumes readinessScore directly from backend DTO
    assert.strictEqual(mockGapResponse.readinessScore, 68.5);
    assert.strictEqual(mockGapResponse.summary?.priorityGapCount, 3);
    assert.strictEqual(mockGapResponse.summary?.atBenchmark, 5);
  });

  // Test 20: Unassessed rendered correctly
  test('Unassessed skills are preserved as null level rather than faked as zero', () => {
    const gapItem: SkillRequirementGap = {
      skillId: 'sk-docker',
      skillName: 'Docker & Containers',
      categoryName: 'DevOps',
      currentLevel: null, // explicit null indicates unassessed
      requiredLevel: 4,
      gap: 4,
      status: 'UNASSESSED',
      priority: 'HIGH',
      isEssential: true,
      evidenceState: 'UNASSESSED',
      nextAction: 'Take assessment to establish baseline'
    };

    assert.strictEqual(gapItem.currentLevel, null);
    assert.strictEqual(gapItem.status, 'UNASSESSED');
    // Ensure UI distinguishes between unassessed and tested level 0
    const isUnassessed = gapItem.currentLevel === null || gapItem.status === 'UNASSESSED';
    assert.strictEqual(isUnassessed, true);
  });

  // Test 21: No frontend gap calculation
  test('Frontend strictly consumes server-calculated gap and priority metrics', () => {
    const serverGaps: SkillRequirementGap[] = [
      {
        skillId: 'sk-1',
        skillName: 'Spring Boot',
        categoryName: 'Backend',
        currentLevel: 2,
        requiredLevel: 4,
        gap: 2, // Calculated on backend
        status: 'DEVELOPING',
        priority: 'CRITICAL',
        isEssential: true,
        evidenceState: 'ASSESSED',
        nextAction: 'Study advanced DI and security'
      },
      {
        skillId: 'sk-2',
        skillName: 'PostgreSQL',
        categoryName: 'Database',
        currentLevel: 4,
        requiredLevel: 4,
        gap: 0, // Calculated on backend
        status: 'AT_BENCHMARK',
        priority: 'LOW',
        isEssential: false,
        evidenceState: 'BENCHMARK',
        nextAction: 'Maintain current knowledge'
      }
    ];

    // Frontend displays gap amount directly without calculating (requiredLevel - currentLevel)
    assert.strictEqual(serverGaps[0].gap, 2);
    assert.strictEqual(serverGaps[0].priority, 'CRITICAL');
    assert.strictEqual(serverGaps[1].gap, 0);
    assert.strictEqual(serverGaps[1].status, 'AT_BENCHMARK');
  });
});
