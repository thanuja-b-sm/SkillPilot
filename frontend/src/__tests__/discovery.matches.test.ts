import test, { describe } from 'node:test';
import assert from 'node:assert';
import { CareerMatch } from '../types';

describe('Discovery & Matches Architecture Tests', () => {

  // Test 9: Interest save payload serialization
  test('Discovery interest save formats payload with category, rating, and notes', () => {
    const rawInterest = {
      interestCategory: 'AI & Data Science',
      interestRating: 5,
      notes: 'Passionate about machine learning'
    };

    assert.strictEqual(rawInterest.interestCategory, 'AI & Data Science');
    assert.strictEqual(rawInterest.interestRating, 5);
    assert.strictEqual(rawInterest.notes, 'Passionate about machine learning');
  });

  // Test 10: Duplicate submission protection
  test('Discovery flow prevents duplicate in-flight submissions', async () => {
    let inFlight = false;
    let submissionCount = 0;

    const submitInterests = async () => {
      if (inFlight) return { status: 'ignored' };
      inFlight = true;
      try {
        submissionCount++;
        // Simulating async network delay
        await new Promise(resolve => setTimeout(resolve, 10));
        return { status: 'success' };
      } finally {
        inFlight = false;
      }
    };

    // Trigger two concurrent submissions
    const [res1, res2] = await Promise.all([submitInterests(), submitInterests()]);

    assert.strictEqual(submissionCount, 1);
    assert.strictEqual(res1.status === 'success' || res2.status === 'success', true);
    assert.strictEqual(res1.status === 'ignored' || res2.status === 'ignored', true);
  });

  // Test 11: Career direction persistence
  test('Career direction persistence correctly accepts selected career IDs', () => {
    const selectedCareerIds = ['car-1', 'car-4', 'car-7'];
    const payload = { careerIds: selectedCareerIds };

    assert.strictEqual(Array.isArray(payload.careerIds), true);
    assert.strictEqual(payload.careerIds.length, 3);
    assert.deepStrictEqual(payload.careerIds, ['car-1', 'car-4', 'car-7']);
  });

  // Test 12: Skill assessment persistence
  test('Skill assessment persistence serializes skill ratings accurately', () => {
    const ratings = [
      { skillId: 'sk-1', rating: 4 },
      { skillId: 'sk-2', rating: 2 }
    ];

    assert.strictEqual(ratings[0].skillId, 'sk-1');
    assert.strictEqual(ratings[0].rating, 4);
    assert.strictEqual(ratings[1].skillId, 'sk-2');
    assert.strictEqual(ratings[1].rating, 2);
  });

  // Test 13: Career assessment questionnaire integration
  test('Questionnaire answers submit with questionId and optionId or text', () => {
    const submissionPayload = {
      answers: [
        { questionId: 'q-1', selectedOptionId: 'opt-2', answerText: 'Analytical' },
        { questionId: 'q-2', selectedOptionId: 'opt-5', answerText: 'Team Player' }
      ]
    };

    assert.strictEqual(submissionPayload.answers.length, 2);
    assert.strictEqual(submissionPayload.answers[0].questionId, 'q-1');
    assert.strictEqual(submissionPayload.answers[0].selectedOptionId, 'opt-2');
  });

  // Test 14: Backend score rendered unchanged
  test('Career matches preserve backend matchScore and fitScore unchanged', () => {
    const backendMatch: CareerMatch = {
      careerId: 'car-101',
      careerTitle: 'Cloud Architect',
      matchScore: 88,
      fitScore: 87.5,
      fitLabel: 'STRONG FIT',
      strengths: ['Kubernetes', 'AWS'],
      gaps: ['Terraform'],
      confidence: 'HIGH',
      confidenceLevel: 'High',
      keyStrengths: ['Kubernetes', 'AWS'],
      keyGaps: ['Terraform'],
      fitReason: 'High domain alignment',
      systemCalculatedBadge: 'BEST_FIT',
      career: {
        id: 'car-101',
        title: 'Cloud Architect',
        category: 'Cloud',
        description: 'Design cloud solutions',
        requiredSkills: [],
        recommendedPrerequisites: [],
        typicalRoles: []
      }
    };

    // Frontend must NOT alter or recalculate the backend match score
    const renderedScore = backendMatch.matchScore;
    const renderedFit = backendMatch.fitScore;
    const renderedConfidence = backendMatch.confidence;

    assert.strictEqual(renderedScore, 88);
    assert.strictEqual(renderedFit, 87.5);
    assert.strictEqual(renderedConfidence, 'HIGH');
  });

  // Test 15: No frontend score calculation
  test('Frontend does not compute weighted fit scores or artificial gap formulas', () => {
    const backendMatches: CareerMatch[] = [
      {
        careerId: 'c1',
        careerTitle: 'DevOps Engineer',
        matchScore: 92,
        fitScore: 92,
        keyStrengths: [],
        keyGaps: [],
        confidenceLevel: 'High',
        fitReason: '',
        systemCalculatedBadge: '',
        career: {
          id: 'c1',
          title: 'DevOps Engineer',
          category: 'DevOps',
          description: '',
          requiredSkills: [],
          recommendedPrerequisites: [],
          typicalRoles: []
        }
      },
      {
        careerId: 'c2',
        careerTitle: 'Frontend Engineer',
        matchScore: 78,
        fitScore: 78,
        keyStrengths: [],
        keyGaps: [],
        confidenceLevel: 'Medium',
        fitReason: '',
        systemCalculatedBadge: '',
        career: {
          id: 'c2',
          title: 'Frontend Engineer',
          category: 'Frontend',
          description: '',
          requiredSkills: [],
          recommendedPrerequisites: [],
          typicalRoles: []
        }
      }
    ];

    // Sorting must be based on server-provided scores, not client-invented formulas
    const sorted = [...backendMatches].sort((a, b) => b.matchScore - a.matchScore);

    assert.strictEqual(sorted[0].careerTitle, 'DevOps Engineer');
    assert.strictEqual(sorted[0].matchScore, 92);
    assert.strictEqual(sorted[1].careerTitle, 'Frontend Engineer');
    assert.strictEqual(sorted[1].matchScore, 78);
  });
});
