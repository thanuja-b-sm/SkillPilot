export type SuitabilityConfidence = 'HIGH' | 'MEDIUM' | 'LOW' | 'INSUFFICIENT_EVIDENCE';
export type AcademicAlignmentStatus =
  | 'MATCHED'
  | 'UNRELATED_FIELD'
  | 'AMBIGUOUS_FIELD'
  | 'STUDENT_FIELD_MISSING'
  | 'CAREER_EDUCATION_PROFILE_MISSING';

export type ReadinessBand =
  | 'UNAVAILABLE_NO_REQUIREMENTS'
  | 'NO_SKILL_EVIDENCE'
  | 'READY'
  | 'APPROACHING_READY'
  | 'DEVELOPING'
  | 'EARLY_STAGE';

export type GuidanceSortBy = 'suitability' | 'readiness' | 'fulfillment' | 'title';

export interface RiasecDimensionResult {
  score: number | null;
  weight: number;
  eligibleDimensions: number;
  totalDimensions: number;
  sourceScale: string | null;
  status: string;
}

export interface WorkValuesDimensionResult {
  score: number | null;
  weight: number;
  eligibleValues: number;
  totalValues: number;
  status: string;
}

export interface AcademicDimensionResult {
  score: number | null;
  weight: number;
  status: AcademicAlignmentStatus;
  relevanceTier: string | null;
  qualificationCompatibility: string;
  matchedField: string | null;
}

export interface SuitabilityResult {
  score: number | null;
  coveragePct: number;
  confidence: SuitabilityConfidence;
  isExploratory: boolean;
  elevationWarning: boolean;
  riasecAlignment: RiasecDimensionResult;
  workValuesAlignment: WorkValuesDimensionResult;
  academicAlignment: AcademicDimensionResult;
  alignedSignals: string[];
  mismatchSignals: string[];
  missingDimensions: string[];
  notice: string;
}

export interface VerificationSummary {
  verifiedAssessedCount: number;
  partiallyVerifiedAssessedCount: number;
  unverifiedAssessedCount: number;
  verificationRatePct: number | null;
  anyVerifiedAssessedCount: number;
  anyVerifiedScoredAssessedCount: number;
  anyVerifiedArtifactAssessedCount: number;
  anyVerifiedRatePct: number | null;
}

export interface MetSkillItem {
  skillId: string;
  skillName: string;
  requiredLevel: number;
  effectiveProficiency: number;
  isEssential: boolean;
  selectedEvidenceId: string;
  selectedSource: string;
  selectedVerificationStatus: string;
  anyVerifiedRecord: boolean;
  hasMultipleHistoricalProficiencyLevels: boolean;
  proficiencyRange: number[];
}

export interface SkillGapItem {
  skillId: string;
  skillName: string;
  requiredLevel: number;
  effectiveProficiency: number | null;
  levelDeficit: number | null;
  isEssential: boolean;
  status: 'UNASSESSED' | 'BELOW_REQUIRED';
  hasUnassessedEvidence: boolean;
  selectedEvidenceId: string | null;
  selectedSource: string | null;
  selectedVerificationStatus: string | null;
  anyVerifiedRecord: boolean;
  hasMultipleHistoricalProficiencyLevels: boolean;
  proficiencyRange: number[];
}

export interface ReadinessResult {
  readinessScore: number | null;
  conservativeFulfillmentScore: number | null;
  band: ReadinessBand;
  skillCoveragePct: number | null;
  assessedSkillsCount: number;
  totalRequiredSkillsCount: number;
  metSkillsCount: number;
  essentialMetCount: number;
  essentialTotalCount: number;
  verificationSummary: VerificationSummary;
  metSkills: MetSkillItem[];
  gaps: SkillGapItem[];
}

export interface CareerReferenceVersionsDto {
  careerRiasecProfileId: string | null;
  careerRiasecSourceScale: string | null;
  okbPublicationId: string | null;
  careerWorkValuesVersion: string | null;
  academicAliasVersion: string;
  careerRequirementsSnapshotSha256: string;
  inputSnapshotSha256: string;
  snapshotChecksumValid: boolean;
}

export interface GuidanceEvaluationDto {
  evaluationId: string;
  careerId: string;
  careerTitle: string;
  category: string;
  isCurrent: boolean;
  evaluatedAt: string;
  configVersion: string;
  suitabilityVersion: string;
  readinessVersion: string;
  phase3Snapshot: {
    interestProfileId: string | null;
    interestVersionCode: string | null;
  };
  careerReferenceVersions: CareerReferenceVersionsDto;
  suitability: SuitabilityResult;
  readiness: ReadinessResult;
}

export interface TargetGapAnalysisDto {
  careerId: string;
  careerTitle: string;
  category: string;
  selectionSource: string;
  sourceEvaluationId: string | null;
  targetSelectedAt: string;
  hasEvaluation: boolean;
  isStale: boolean;
  staleReason: string | null;
  evaluationId: string | null;
  evaluatedAt: string | null;
  configVersion: string | null;
  readinessVersion: string | null;
  readinessScore: number | null;
  conservativeFulfillmentScore: number | null;
  readinessBand: ReadinessBand | null;
  skillCoveragePct: number | null;
  verificationSummary: VerificationSummary | null;
  totalRequiredSkillsCount: number;
  essentialTotalCount: number;
  essentialMetCount: number;
  metSkillsCount: number;
  essentialGaps: SkillGapItem[];
  supportingGaps: SkillGapItem[];
  unassessedSkills: SkillGapItem[];
  metSkills: MetSkillItem[];
  snapshotChecksumValid: boolean;
}

export interface GuidanceConfigDto {
  id: string;
  configVersion: string;
  suitabilityVersion: string;
  readinessVersion: string;
  academicAliasVersion: string;
  riasecWeight: number;
  workValuesWeight: number;
  academicWeight: number;
  riasecWeightFloor: number;
  elevationWarningSpreadThreshold: number;
  essentialSkillMultiplier: number;
  status: string;
  isActive: boolean;
  publishedBy: string | null;
  publishedAt: string | null;
  rationale: string | null;
}

export interface PublishGuidanceConfigRequest {
  configVersion: string;
  riasecWeight: number;
  workValuesWeight: number;
  academicWeight: number;
  riasecWeightFloor: number;
  elevationWarningSpreadThreshold: number;
  essentialSkillMultiplier: number;
  rationale: string;
}

export interface GuidanceRuntimeSummaryDto {
  activeConfigVersion: string | null;
  suitabilityVersion: string;
  readinessVersion: string;
  academicAliasVersion: string;
  activeCareerCount: number;
  approvedRiasecCareerCount: number;
  approvedWorkValueRowCount: number;
  totalWorkValueRowCount: number;
  roadmapCapacityBufferRatio: number;
  roadmapMinCapacityBufferRatio: number;
  roadmapMaxCapacityBufferRatio: number;
}
