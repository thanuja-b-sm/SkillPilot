export type AssessmentLevel = 'LEVEL_1' | 'LEVEL_2';
export type ConstructDomain = 'RIASEC' | 'WORK_VALUE';
export type InstrumentStatus = 'DRAFT' | 'PUBLISHED' | 'RETIRED';
export type SessionStatus = 'IN_PROGRESS' | 'COMPLETED' | 'ABANDONED';
export type ResponseFormat = 'LIKERT_5_INTEREST' | 'LIKERT_5_IMPORTANCE';

export type SkillEvidenceSource =
  | 'SELF_REPORT'
  | 'COURSEWORK'
  | 'PRACTICAL_ASSESSMENT'
  | 'PROJECT'
  | 'EMPLOYMENT'
  | 'CERTIFICATION';

export type VerificationStatus = 'UNVERIFIED' | 'PARTIALLY_VERIFIED' | 'VERIFIED';

export interface VersionStatusDto {
  id: string;
  versionCode: string;
  title: string;
  status: InstrumentStatus;
  isExploratory: boolean;
  disclaimerText: string;
  hasConsented: boolean;
  consentAt: string | null;
  publishedAt: string | null;
}

export interface OptionDto {
  optionId: string;
  optionCode: string;
  label: string;
  numericValue: number;
}

export interface ItemDto {
  itemId: string;
  itemCode: string;
  level: AssessmentLevel;
  constructDomain: ConstructDomain;
  dimensionCode: string;
  promptText: string;
  responseFormat: ResponseFormat;
  options: OptionDto[];
}

export interface SessionSummaryDto {
  sessionId: string;
  versionCode: string;
  level: AssessmentLevel;
  parentSessionId: string | null;
  status: SessionStatus;
  answeredCount: number;
  totalAssignedCount: number;
  startedAt: string;
  lastActivityAt: string;
  completedAt: string | null;
}

export interface SessionDetailDto {
  sessionId: string;
  versionCode: string;
  level: AssessmentLevel;
  parentSessionId: string | null;
  status: SessionStatus;
  isExploratory: boolean;
  disclaimerText: string;
  answeredCount: number;
  totalAssignedCount: number;
  resumedOrIdempotent: boolean;
  triggeredRuleCodes: string[];
  items: ItemDto[];
  responses: Record<string, string>;
}

export interface ResponseSavedDto {
  responseId: string;
  sessionId: string;
  itemId: string;
  optionId: string;
  numericValue: number;
  answeredCount: number;
  totalAssignedCount: number;
  updatedAt: string;
}

export interface DimensionCoverage {
  answered: number;
  total: number;
  eligible: boolean;
}

export interface Level2RecommendationDto {
  recommended: boolean;
  suggestedItemCount: number;
  reasons: string[];
}

export interface InterestProfileDto {
  profileId: string;
  sessionId: string;
  versionCode: string;
  isExploratory: boolean;
  isCurrent: boolean;
  riasecScores: Record<string, number | null>;
  dimensionCoverage: Record<string, DimensionCoverage>;
  workValues: Record<string, number | null>;
  overallCoveragePct: number;
  level2Recommendation: Level2RecommendationDto;
  notice: string;
  createdAt: string;
}

export interface CompleteSessionResponseDto {
  session: SessionSummaryDto;
  profile: InterestProfileDto;
}

export interface EvidenceAuditDto {
  id: string;
  actionType: string;
  actorId: string;
  previousStatus: string | null;
  newStatus: string | null;
  rationale: string | null;
  createdAt: string;
}

export interface EvidenceDto {
  id: string;
  skillId: string;
  skillName: string;
  proficiencyLevel: number | null;
  evidenceSource: SkillEvidenceSource;
  verificationStatus: VerificationStatus;
  title: string;
  description: string | null;
  artifactUrl: string | null;
  issuer: string | null;
  evidenceDate: string | null;
  verifiedBy: string | null;
  verifiedAt: string | null;
  verificationRationale: string | null;
  isArchived: boolean;
  createdAt: string;
  updatedAt: string;
  auditHistory: EvidenceAuditDto[];
}

export interface AdminEvidenceDto {
  id: string;
  studentId: string;
  studentName: string;
  studentEmail: string;
  skillId: string;
  skillName: string;
  proficiencyLevel: number | null;
  evidenceSource: SkillEvidenceSource;
  verificationStatus: VerificationStatus;
  title: string;
  description: string | null;
  artifactUrl: string | null;
  issuer: string | null;
  evidenceDate: string | null;
  verifiedBy: string | null;
  verifiedAt: string | null;
  verificationRationale: string | null;
  updatedAt: string;
}

export interface CreateOrUpdateEvidenceRequest {
  skillId: string;
  proficiencyLevel: number | null;
  evidenceSource: SkillEvidenceSource;
  title: string;
  description?: string | null;
  artifactUrl?: string | null;
  issuer?: string | null;
  evidenceDate?: string | null;
}

export interface EvidencePageResponse<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export interface EvidenceSummaryItem {
  skillId: string;
  skillName: string;
  evidenceCount: number;
  verifiedCount: number;
  highestDeclaredProficiency: number | null;
  sources: SkillEvidenceSource[];
}

export interface EvidenceSummaryResponseDto {
  items: EvidenceSummaryItem[];
}

export interface AdminVersionSummaryDto {
  id: string;
  versionCode: string;
  title: string;
  status: InstrumentStatus;
  isExploratory: boolean;
  itemCount: number;
  publishedAt: string | null;
}

export interface AdminAssessmentOverviewDto {
  publishedVersionId: string | null;
  publishedVersionCode: string | null;
  publishedVersionTitle: string | null;
  versionCount: number;
  activeItemCount: number;
  level1ItemCount: number;
  level2ItemCount: number;
  riasecItemCount: number;
  workValueItemCount: number;
  activeRuleCount: number;
  totalSessions: number;
  completedSessions: number;
  inProgressSessions: number;
  abandonedSessions: number;
  currentInterestProfileCount: number;
}

export interface AdminAssessmentItemDto {
  id: string;
  itemCode: string;
  level: AssessmentLevel;
  constructDomain: ConstructDomain;
  dimensionCode: string;
  promptText: string;
  responseFormat: ResponseFormat;
  displayOrder: number;
  isActive: boolean;
}

export interface AdminAdaptiveRuleDto {
  id: string;
  ruleCode: string;
  priority: number;
  triggerType: string;
  description: string | null;
  conditionJson: string;
  isActive: boolean;
}

export interface AdminVersionDetailDto {
  id: string;
  versionCode: string;
  title: string;
  status: InstrumentStatus;
  isExploratory: boolean;
  disclaimerText: string | null;
  publishedAt: string | null;
  items: AdminAssessmentItemDto[];
  adaptiveRules: AdminAdaptiveRuleDto[];
}
