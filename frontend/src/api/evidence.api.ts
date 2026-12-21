import { apiClient } from './client';

export interface TargetCareerEvidence {
  careerId: string;
  careerTitle: string;
  category: string;
  selectedAt: string;
  source: string;
  confidence: string;
}

export interface CareerIntentEvidence {
  careerId: string;
  careerTitle: string;
  category: string;
  preference: string; // 'INTERESTED' | 'MAYBE' | 'NOT_FOR_ME'
  source: string;
  confidence: string;
  updatedAt?: string;
}

export interface InterestEvidence {
  domain: string;
  source: string;
  confidence: string;
  updatedAt?: string;
}

export interface SkillEvidence {
  skillId: string;
  skillName: string;
  categoryId?: string;
  categoryName?: string;
  currentLevel: number | null; // null = unassessed, 0 = explicit zero, 1..5 = assessed
  status: 'ASSESSED' | 'UNASSESSED';
  source: string | null;
  confidence: string | null;
  updatedAt?: string;
  verifiedAt?: string;
}

export interface EducationEvidence {
  degreeLevel?: string;
  majorFieldOfStudy?: string;
  institutionName?: string;
  graduationYear?: number;
  educationStatus?: string;
  recorded: boolean;
  source?: string;
  confidence?: string;
  verifiedAt?: string;
  updatedAt?: string;
}

export interface ExperienceEvidence {
  currentJobTitle?: string;
  currentIndustry?: string;
  experienceYears?: number;
  relevantExperienceYears?: number;
  employmentStatus?: string;
  recorded: boolean;
  source?: string;
  confidence?: string;
  verifiedAt?: string;
  updatedAt?: string;
}

export interface WorkOrientationSignal {
  dimension: string;
  title: string;
  description: string;
  score: number | null;
  signalLevel: 'STRONG' | 'MODERATE' | 'DEVELOPING' | 'MINIMAL' | 'UNASSESSED';
  hasEvidence: boolean;
  source?: string;
  confidence?: string;
  answeredQuestionsCount: number;
  totalRelevantQuestionsCount: number;
}

export interface WorkPreferencesEvidence {
  preferredWorkMode?: string;
  preferredEmploymentType?: string;
  weeklyHoursAvailable?: number;
  preferredLearningPace?: string;
  preferredRoadmapDuration?: number;
  careerGoal?: string;
  recorded: boolean;
  source?: string;
  confidence?: string;
}

export interface EvidenceCoverage {
  dimensionCoverage: Record<string, 'COMPLETE' | 'PARTIAL' | 'NONE'>;
  totalDimensionsAssessed: number;
  totalDimensionsCount: number;
  baselineEstablished: boolean;
  coverageSummary: string;
}

export interface CareerEvidenceSummary {
  userId: string;
  userName: string;
  lastEvaluatedAt: string;
  targetCareer: TargetCareerEvidence | null;
  careerIntent: CareerIntentEvidence[];
  interests: InterestEvidence[];
  skills: SkillEvidence[];
  education: EducationEvidence;
  experience: ExperienceEvidence;
  workOrientation: WorkOrientationSignal[];
  workPreferences: WorkPreferencesEvidence;
  coverage: EvidenceCoverage;
}

export const evidenceApi = {
  getSummary: (): Promise<CareerEvidenceSummary> => {
    return apiClient.get<CareerEvidenceSummary>('/user/career-evidence');
  },
};
