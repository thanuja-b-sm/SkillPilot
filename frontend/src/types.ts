export type PageId = 
  | 'landing' 
  | 'register' 
  | 'login' 
  | 'profile' 
  | 'discovery'
  | 'questionnaire' 
  | 'results' 
  | 'target-selection' 
  | 'skill-gap' 
  | 'roadmap' 
  | 'support'
  | 'assessment-v2'
  | 'evidence'
  | 'guidance'
  | 'admin';

export type UserRole = 'guest' | 'student' | 'admin';

export type GapSeverity = 'critical' | 'high' | 'medium' | 'low';

export type CareerInterestPreference = 'INTERESTED' | 'MAYBE' | 'DISMISSED';

export interface CareerCategory {
  name: string;
  careerCount: number;
  exampleRoles: string[];
  careerTitles: string[];
}

export interface UserCareerInterestItem {
  careerId: string;
  careerTitle: string;
  category: string;
  preference: CareerInterestPreference;
}

export interface UserInterests {
  domains: string[];
  careerInterests: UserCareerInterestItem[];
}

export interface SkillCategory {
  id: string;
  name: string;
  description?: string;
  icon?: string;
  displayOrder?: number;
  isActive?: boolean;
  skillCount?: number;
}

export interface RelevantSkill {
  skillId: string;
  name: string;
  skillName?: string;
  categoryId?: string;
  categoryName?: string;
  category: string;
  reason: string;
  appearanceCount: number;
  weightScore?: number;
  relevanceScore?: number;
  isEssential: boolean;
  recommendedLevel: number;
  currentLevel: number;
  careerTitles: string[];
}

export interface SkillMeta {
  id: string;
  name: string;
  category: 'Technical' | 'Domain Knowledge' | 'Tools & Frameworks' | 'Soft Skills' | string;
  description?: string;
  isActive?: boolean;
}

export interface UserSkill {
  skillId: string;
  name: string;
  category: 'Technical' | 'Domain Knowledge' | 'Tools & Frameworks' | 'Soft Skills';
  level: number; // 0 to 5
}

export interface UserProfile {
  id: string;
  name: string;
  email: string;
  title?: string;
  education?: string;
  institutionName?: string;
  degreeLevel?: string;
  majorFieldOfStudy?: string;
  graduationYear?: number;
  educationStatus?: string;
  experienceYears?: number;
  employmentStatus?: string;
  currentJobTitle?: string;
  currentIndustry?: string;
  relevantExperienceYears?: number;
  location?: string;
  country?: string;
  preferredWorkMode?: string;
  preferredEmploymentType?: string;
  careerGoal?: string;
  weeklyHoursAvailable?: number;
  preferredLearningPace?: string;
  preferredRoadmapDuration?: number;
  careerInterests?: string;
  skills: UserSkill[];
  completionPercentage: number;
  userRole?: string;
  role?: string;
  roles?: string[];
}

export interface QuestionOption {
  id: string;
  text?: string;
  optionText?: string;
  associatedSkills?: { id?: string; skillId: string; weight: number }[];
  weightMultiplier?: number;
  displayOrder?: number;
  skillMappings?: { id: string; skillId: string; weight: number }[];
}

export interface QuestionItem {
  id: string;
  section?: string;
  question?: string;
  questionText?: string;
  category?: string;
  displayOrder?: number;
  description?: string;
  type?: 'single' | 'multiple' | 'scale';
  isActive?: boolean;
  options: QuestionOption[];
}

export interface SkillRequirement {
  id?: string;
  skillId: string;
  skillName?: string;
  skill?: { id: string; name: string };
  category?: 'Technical' | 'Domain Knowledge' | 'Tools & Frameworks' | 'Soft Skills' | string;
  requiredLevel: number; // 1 to 5
  isEssential: boolean;
}

export interface Career {
  id: string;
  title: string;
  category: string;
  description: string;
  isActive?: boolean;
  requiredSkills: SkillRequirement[];
  recommendedPrerequisites: string[];
  typicalRoles: string[];
}

export interface CareerMatchResult {
  careerId?: string;
  careerTitle?: string;
  career: Career;

  fitScore?: number;
  fitLabel?: 'STRONG FIT' | 'GOOD FIT' | 'POSSIBLE FIT' | 'WEAK FIT' | string;
  confidence?: 'HIGH' | 'MEDIUM' | 'LOW' | 'INSUFFICIENT_EVIDENCE' | string;
  confidenceLabel?: string;
  recommendationLevel?: 'STRONG_MATCH' | 'GOOD_MATCH' | 'POSSIBLE_MATCH' | 'LOW_MATCH' | 'INSUFFICIENT_EVIDENCE' | 'NOT_FOR_ME' | string;
  dimensionScores?: Record<string, number>;
  dimensionExplanations?: Record<string, string>;
  confidenceReasons?: string[];
  strengths?: string[];
  gaps?: string[];
  evidenceCoverage?: number;
  skillCoverage?: number;
  assessedSkillsCount?: number;
  totalRequiredSkillsCount?: number;
  algorithmVersion?: string;
  isExcluded?: boolean;
  userPreference?: 'INTERESTED' | 'MAYBE' | 'NOT_FOR_ME' | 'DISMISSED' | string | null;

  // Compatibility aliases
  matchScore: number; // 0 - 100 (maps to fitScore)
  readinessScore?: number;
  isRecommended?: boolean;
  keyStrengths: string[];
  keyGaps: string[];
  confidenceLevel: 'High' | 'Medium' | 'Moderate' | 'Low' | string;
  fitReason: string;
  systemCalculatedBadge: string;
}

export type GapStatus = 'AT_BENCHMARK' | 'DEVELOPING' | 'SIGNIFICANT_GAP' | 'UNASSESSED';
export type GapPriority = 'CRITICAL' | 'HIGH' | 'MEDIUM' | 'LOW';

export interface SkillRequirementGap {
  skillId: string;
  skillName: string;
  categoryName: string;
  currentLevel: number | null; // null if unassessed
  requiredLevel: number;
  gap: number | null; // null if unassessed
  status: GapStatus;
  priority: GapPriority;
  isEssential: boolean;
  evidenceState: string;
  nextAction: string;
  whyItMatters?: string;
  gapPercentage?: number | null;
  priorityReason?: string;
  evidenceSource?: string;
  evidenceConfidence?: string;
  lastUpdated?: string;
  dependencyStatus?: 'BLOCKS_OTHER_REQUIREMENTS' | 'BLOCKED_BY_PREREQUISITES' | 'INDEPENDENT' | string;
  unblockedSkills?: string[];
  missingPrerequisites?: string[];
  readinessImpact?: string;
  // Backward-compatibility aliases
  gapAmount?: number;
  severity?: string;
  category?: string;
  recommendedAction?: string;
}

export interface GapAnalysisSummary {
  readinessScore: number;
  demonstratedReadinessScore?: number;
  overallReadinessScore?: number;
  evidenceCoverage?: number;
  assessedRequirements: number;
  totalRequirements: number;
  unassessedRequirements?: number;
  atBenchmark: number;
  priorityGapCount: number;
  significantGapCount?: number;
  developingCount?: number;
}

export interface FocusFirstItem {
  skillId: string;
  skillName: string;
  categoryName: string;
  currentLevel: number | null;
  requiredLevel: number;
  gap: number | null;
  status: GapStatus;
  priority: GapPriority;
  isEssential: boolean;
  focusReason: string;
  nextAction: string;
  dependencyStatus: string;
  unblockedSkills: string[];
  missingPrerequisites: string[];
}

export interface CategoryDiagnostic {
  categoryName: string;
  totalRequirements: number;
  assessedCount: number;
  atBenchmarkCount: number;
  gapCount: number;
  unassessedCount: number;
  categoryReadiness: number;
}

export interface SkillGapItem {
  skillId: string;
  skillName: string;
  category: string;
  currentLevel: number | null;
  requiredLevel: number;
  gapAmount: number;
  severity: string;
  isEssential: boolean;
  recommendedAction: string;
}

export interface SkillGapAnalysisResponse {
  career: Career;
  readinessScore: number;
  summary?: GapAnalysisSummary;
  priorities?: SkillRequirementGap[];
  requirements?: SkillRequirementGap[];
  focusFirst?: FocusFirstItem[];
  categoryDiagnostics?: CategoryDiagnostic[];
  evidenceCoverage?: number;
  algorithmVersion?: string;
  // Compatibility fields
  skillReadiness?: number;
  experienceAlignment?: number;
  educationAlignment?: number;
  overallReadiness?: number;
  skills?: SkillRequirementGap[] | SkillGapItem[];
  strengths?: string[];
  missingSkills?: SkillRequirementGap[] | SkillGapItem[];
  totalRequiredSkills?: number;
  completedSkills?: number;
}

export interface RoadmapCurrentFocus {
  taskId: string;
  taskTitle: string;
  taskType: string;
  milestoneId: string;
  milestoneTitle: string;
  skillId?: string | null;
  skillName?: string | null;
  plannedWeek: number;
  estimatedHours: number;
  whyThisMatters?: string | null;
  unblocksSkills?: string[];
  status?: string;
}

export interface RoadmapNextAction {
  actionType: 'CONTINUE_TASK' | 'START_TASK' | 'REVIEW_TASK' | 'ASSESS_SKILL' | 'RESCHEDULE' | 'REGENERATE_ROADMAP' | 'CELEBRATE_COMPLETION' | string;
  title?: string;
  description?: string;
  targetTaskId?: string | null;
  targetSkillId?: string | null;
  taskId?: string;
  taskTitle?: string;
  headline?: string;
  rationale?: string;
  ctaText?: string;
}

export interface RoadmapTask {
  id: string;
  milestoneId: string;
  taskOrder: number;
  taskType: 'LEARN' | 'PRACTICE' | 'BUILD' | 'ASSESS' | 'REVIEW' | 'EVIDENCE_UPDATE' | 'VALIDATE' | 'REFLECT' | string;
  title: string;
  description: string;
  estimatedHours: number;
  plannedWeek: number;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | 'BLOCKED' | 'SKIPPED' | 'DEFERRED' | 'OVERDUE' | 'OBSOLETE' | string;
  completedAt?: string | null;
  skippedAt?: string | null;
  note?: string | null;
  sourceRequirementSkillId?: string | null;
  learningOutcome?: string | null;
  effortProvenance?: string | null;
}

export interface RoadmapMilestone {
  id: string;
  phaseId?: string;
  skillId?: string | null;
  skillName?: string | null;
  title: string;
  description: string;
  targetLevel: number;
  priority: string;
  estimatedHours: number;
  completedHours?: number;
  startWeek: number;
  endWeek: number;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | 'BLOCKED' | 'SKIPPED' | string;
  completionPercentage: number;
  tasksCount: number;
  completedTasksCount: number;
  completedAt?: string | null;
  effortProvenance?: string | null;
  effortConfidence?: string | null;
  tasks: RoadmapTask[];

  // Legacy compatibility fields
  phaseOrder?: number;
  monthRange?: string;
  phaseTitle?: string;
  focusArea?: string;
  goals?: string[];
  expectedOutcome?: string;
  recommendedCourses?: string[];
  targetSkillId?: string;
  currentLevel?: number;
  requiredLevel?: number;
  gapSeverity?: string;
  notes?: string;
}

export interface RoadmapPhase {
  id: string;
  phaseOrder: number;
  title: string;
  objective: string;
  startWeek: number;
  endWeek: number;
  status: 'NOT_STARTED' | 'IN_PROGRESS' | 'COMPLETED' | 'BLOCKED' | 'SKIPPED' | string;
  completionPercentage: number;
  estimatedHours: number;
  completedHours: number;
  milestones: RoadmapMilestone[];
}

export interface RoadmapDeferredGap {
  skillId: string;
  skillName: string;
  currentLevel?: number | null;
  requiredLevel: number;
  priority: string;
  estimatedHours: number;
  reason: string;
}

export interface RoadmapActivity {
  id: string;
  activityType: string;
  taskId?: string | null;
  metadata?: string | null;
  createdAt: string;
}

export interface CareerRoadmap {
  id?: string;
  userId?: string;
  careerId: string;
  careerTitle: string;
  careerCategory?: string;
  durationMonths?: number;
  durationWeeks?: number;
  weeklyHours?: number;
  availableHours?: number;
  planningBudgetHours?: number;
  weeklyCapacityHours?: number;
  weeklyPlannedHours?: number;
  weeklyUtilization?: number;
  plannedHours?: number;
  completedHours?: number;
  remainingHours?: number;
  startDate?: string;
  expectedEndDate?: string;
  status?: 'ACTIVE' | 'COMPLETED' | 'ARCHIVED' | 'STALE' | string;
  algorithmVersion?: string;
  sourceEvaluationId?: string | null;
  sourceSnapshotSha256?: string | null;
  sourceConfigVersion?: string | null;
  capacityBufferRatio?: number;
  versionNumber?: number;
  supersedesRoadmapId?: string | null;
  startingLevel?: string | null;
  desiredLevel?: string | null;
  personalInstructions?: string | null;
  preferenceSignals?: string[];
  pacingProfile?: string | null;
  feasibilityStatus?: 'REALISTIC' | 'STRETCHED' | 'NOT_FEASIBLE' | string | null;
  estimatedRequiredHours?: number | null;
  feasibilityMessage?: string | null;
  suggestedDurationMonths?: number | null;
  suggestedWeeklyHours?: number | null;
  planningRationale?: string | null;
  gapFingerprint?: string | null;
  adaptiveStatus?: 'ON_TRACK' | 'AT_RISK' | 'BEHIND' | 'ADAPTED' | 'STALE' | 'COMPLETED' | string;
  currentFocus?: RoadmapCurrentFocus | null;
  nextBestAction?: RoadmapNextAction | null;
  isStale?: boolean;
  staleReason?: string | null;
  staleReasonCode?: string | null;
  hasProvisionalMetadata?: boolean;
  provisionalSkillCount?: number;
  onTrackStatus?: 'ON_TRACK' | 'AT_RISK' | 'BEHIND' | 'COMPLETED' | string;
  onTrackMessage?: string;
  currentCalendarWeek?: number;
  progressPercentage?: number;
  totalMilestonesCount?: number;
  completedMilestonesCount?: number;
  totalTasksCount?: number;
  completedTasksCount?: number;
  deferredGapsCount?: number;
  deferredGaps?: RoadmapDeferredGap[];
  phases: RoadmapPhase[];
  recentActivity?: RoadmapActivity[];

  // Legacy compatibility fields
  overallTimeline?: string;
  overallReadiness?: number;
  aiExplanation?: string;
}

export interface SystemConfig {
  technicalWeight: number;
  questionnaireWeight: number;
  essentialSkillPenalty: number;
  minimumMatchThreshold: number;
}

export interface SystemHealthResponse {
  status: 'HEALTHY' | 'WARNING' | 'ERROR';
  healthScore: number;
  activeCareersCount: number;
  activeSkillsCount: number;
  totalRequirementsCount: number;
  totalQuestionnaireMappingsCount: number;
  totalQuestionsCount: number;
  warnings: string[];
  errors: string[];
}

export interface SavedCareer {
  id: string;
  careerId: string;
  title: string;
  category: string;
  description: string;
  notes?: string;
  savedAt: string;
}

export type CareerMatch = CareerMatchResult;
export type Roadmap = CareerRoadmap;

export interface RecommendationRunSummary {
  runId: string;
  userId: string;
  algorithmVersion: string;
  datasetVersion: string;
  status: 'CURRENT' | 'SUPERSEDED' | 'FAILED' | string;
  trigger: string;
  resultCount: number;
  topCareerId?: string;
  topCareerTitle?: string;
  topFitScore?: number;
  topConfidence?: string;
  changeType?: string;
  changedDimensions?: string[];
  generatedAt: string;
  inputFingerprint: string;
}

export interface RecommendationRunDetail {
  runId: string;
  userId: string;
  algorithmVersion: string;
  datasetVersion: string;
  status: string;
  trigger: string;
  resultCount: number;
  topCareerId?: string;
  topCareerTitle?: string;
  topFitScore?: number;
  topConfidence?: string;
  changeType?: string;
  changedDimensions?: string[];
  generatedAt: string;
  inputFingerprint: string;
  results: CareerMatchResult[];
  configSnapshot: Record<string, any>;
  evidenceSnapshot: Record<string, any>;
  requirementsSnapshot: Array<Record<string, any>>;
}

export interface RankingChange {
  careerId: string;
  careerTitle: string;
  baseRank?: number;
  targetRank?: number;
  rankDelta?: number;
  baseFitScore?: number;
  targetFitScore?: number;
  scoreDelta?: number;
  baseConfidence?: string;
  targetConfidence?: string;
  status: 'MOVED_UP' | 'MOVED_DOWN' | 'UNCHANGED' | 'NEW_ENTRY' | 'DROPPED_OUT' | string;
}

export interface RecommendationRunComparison {
  baseRunId: string;
  targetRunId: string;
  baseGeneratedAt: string;
  targetGeneratedAt: string;
  changeType?: string;
  changedDimensions: string[];
  rankingChanges: RankingChange[];
  topCareerChanged: boolean;
  baseTopCareer?: string;
  targetTopCareer?: string;
  summary: string;
}

// ==========================================
// PHASE 8: REAL LEARNING RESOURCES INTELLIGENCE
// ==========================================

export type LearningResourceType =
  | 'COURSE'
  | 'TUTORIAL'
  | 'DOCUMENTATION'
  | 'BOOK'
  | 'VIDEO'
  | 'PROJECT'
  | 'PRACTICE'
  | 'ARTICLE'
  | 'REFERENCE';

export type LearningResourceDifficulty =
  | 'BEGINNER'
  | 'INTERMEDIATE'
  | 'ADVANCED'
  | 'ALL_LEVELS';

export type LearningResourceAccessType =
  | 'FREE'
  | 'PAID'
  | 'FREEMIUM'
  | 'UNKNOWN';

export type LearningResourceStatus =
  | 'ACTIVE'
  | 'UNVERIFIED'
  | 'UNAVAILABLE'
  | 'ARCHIVED';

export type LearningResourceRelevance =
  | 'PRIMARY'
  | 'SECONDARY'
  | 'SUPPLEMENTARY'
  | 'REFERENCE';

export type LearningResourceInteractionType =
  | 'OPENED'
  | 'SAVED'
  | 'UNSAVED'
  | 'HELPFUL'
  | 'NOT_HELPFUL'
  | 'COMPLETED_SELF_REPORTED';

export type LearningResourceFeedback =
  | 'HELPFUL'
  | 'NOT_HELPFUL';

export interface LearningResource {
  id: string;
  title: string;
  provider: string;
  url: string;
  resourceType: LearningResourceType;
  type?: string;
  description?: string;
  difficulty: LearningResourceDifficulty;
  language: string;
  estimatedMinutes?: number | null;
  accessType: LearningResourceAccessType;
  costType?: string;
  isFree?: boolean | null;
  source: string;
  status: LearningResourceStatus;
  lastVerifiedAt?: string | null;
  relevance?: LearningResourceRelevance;
  relevanceScore?: number;
  whyRecommended?: string;
  isSaved?: boolean;
  skills?: { skillId: string; skillName?: string }[];
  mappedSkillIds?: string[];
  verificationStatus?: string;
  verificationMethod?: string;
  lastVerificationAttemptAt?: string | null;
  lastHttpStatus?: number | null;
  finalCanonicalUrl?: string | null;
  verificationFailureReason?: string | null;
  verifierVersion?: string | null;
  sourceAuthority?: string;
  clickCount?: number;
  completionCount?: number;
}

export interface UserResourceTrackRequest {
  interactionType: LearningResourceInteractionType;
  feedback?: LearningResourceFeedback;
  notes?: string;
}

export interface SupportTicket {
  id: string;
  ticketNumber: string;
  userId: string;
  userName: string;
  userEmail: string;
  category: string;
  subject: string;
  description: string;
  priority: 'LOW' | 'MEDIUM' | 'HIGH' | 'URGENT';
  status: 'OPEN' | 'IN_PROGRESS' | 'WAITING_FOR_USER' | 'RESOLVED' | 'CLOSED';
  assignedAdminId?: string;
  createdAt: string;
  updatedAt: string;
}

export interface SupportTicketMessage {
  id: string;
  ticketId: string;
  senderId: string;
  senderRole: string;
  message: string;
  isInternalNote: boolean;
  createdAt: string;
}

// ==========================================
// PHASE 10: CAREER MARKET INTELLIGENCE & INGESTION
// ==========================================

export type MarketMetricType =
  | 'CURRENT_JOB_POSTINGS'
  | 'JOB_POSTING_TREND'
  | 'MEDIAN_SALARY'
  | 'SALARY_RANGE_LOW'
  | 'SALARY_RANGE_HIGH'
  | 'SALARY_TREND'
  | 'EMPLOYMENT_COUNT'
  | 'EMPLOYMENT_TREND'
  | 'PROJECTED_GROWTH'
  | 'PROJECTED_ANNUAL_OPENINGS'
  | 'TOP_EMPLOYERS'
  | 'TOP_SKILLS';

export type MarketSourceType =
  | 'ONET'
  | 'ESCO'
  | 'BLS'
  | 'DCS_SRI_LANKA'
  | 'ILOSTAT'
  | 'ADZUNA'
  | 'ADMIN_IMPORT'
  | 'SYNTHESIS'
  | string;

export type IngestionChangeType =
  | 'NEW'
  | 'UPDATED'
  | 'UNCHANGED'
  | 'RETIRED'
  | 'CONFLICT';

export type StagingStatus =
  | 'PENDING_REVIEW'
  | 'APPROVED'
  | 'REJECTED'
  | 'PUBLISHED';

export interface MarketObservation {
  id: string;
  careerId: string;
  source: MarketSourceType;
  sourceExternalId?: string;
  metricType: MarketMetricType;
  value: number;
  unit: string;
  currency?: string;
  geography: string;
  periodStart?: string;
  periodEnd?: string;
  sampleSize?: number;
  coverage?: string;
  methodology?: string;
  sourceVersion?: string;
  retrievedAt?: string;
  createdAt?: string;
}

export interface MarketSkillDemand {
  id: string;
  careerId: string;
  skillName: string;
  frequencyCount?: number;
  importanceScore?: number;
  source: string;
  period?: string;
  geography: string;
}

export interface CareerMarketProfile {
  careerId: string;
  careerTitle: string;
  geography: string;
  demandTrend?: 'RISING' | 'STABLE' | 'DECLINING' | 'INSUFFICIENT_DATA' | string;
  demandLevel?: string;
  activeJobPostings?: number;
  currentJobPostings?: number;
  medianSalary?: number;
  salaryMin?: number;
  salaryMax?: number;
  salaryRangeLow?: number;
  salaryRangeHigh?: number;
  currency?: string;
  salaryPeriod?: string;
  salaryFormatted?: string;
  salaryStatus?: string;
  observedEmploymentGrowth?: number;
  observedGrowthRate?: number;
  projectedEmploymentGrowth?: number;
  projectedGrowthRate?: number;
  projectedAnnualOpenings?: number;
  employmentCount?: number;
  topMarketSkills?: string[];
  topSkills?: Array<{ skillId?: string; skillName: string; demandShare?: number; requestCount?: number; source?: string }>;
  topEmployers?: string[];
  sources?: any[];
  primarySource?: string;
  freshnessStatus?: 'CURRENT' | 'STALE' | 'PARTIAL' | 'UNAVAILABLE' | string;
  lastRetrievedAt?: string;
  lastUpdated?: string;
  licenseAttribution?: string;
  coverageLevel?: 'SUPPORTED' | 'PARTIAL' | 'UNAVAILABLE' | string;
  coverage?: string;
  confidence?: string;
  availability?: boolean;
  observations?: MarketObservation[];
  medianSalaryProvenance?: 'OBSERVED' | 'UNAVAILABLE' | string;
  employmentProvenance?: 'OBSERVED' | 'UNAVAILABLE' | string;
  projectedGrowthProvenance?: 'PROJECTED' | 'UNAVAILABLE' | string;
  projectedOpeningsProvenance?: 'PROJECTED' | 'UNAVAILABLE' | string;
  vacancyProvenance?: 'LIVE' | 'UNAVAILABLE' | string;
  dataClassification?: 'LIVE_PROVIDER' | 'OFFICIAL_BULK_DATA' | 'ADMIN_IMPORTED' | 'TEST_FIXTURE' | string;
}

export interface MarketSourceHealth {
  source?: string;
  sourceName?: string;
  displayName: string;
  sourceType?: string;
  status: string;
  acquisitionMode?: string;
  freshnessStatus?: 'CURRENT' | 'STALE' | 'UNKNOWN' | 'NOT_IMPORTED' | 'RETIRED' | string;
  currentRelease?: string;
  latestImportedRelease?: string;
  lastImportedAt?: string;
  publishedRecordCount?: number;
  pendingReviewCount?: number;
  failedRunCount?: number;
  recommendedAction?: string;
  currentVersion?: string;
  supportedGeographies?: string[];
  coverageGeographies?: string;
  recordCount?: number;
  lastAttemptAt?: string;
  lastSuccessAt?: string;
  lastFailureAt?: string;
  lastError?: string;
  failureCount?: number;
  consecutiveFailures?: number;
  licenseType?: string;
  licenseName?: string;
  attributionText?: string;
  termsUrl?: string;
  commercialUseAllowed?: boolean;
  isConfigured?: boolean;
}

export interface DataIngestionRun {
  id: string;
  source: MarketSourceType;
  sourceVersion?: string;
  triggerType: string;
  startedAt: string;
  completedAt?: string;
  status: 'PENDING' | 'RUNNING' | 'COMPLETED' | 'FAILED' | 'PUBLISHED' | string;
  recordCount: number;
  newCount: number;
  updatedCount: number;
  unchangedCount: number;
  rejectedCount: number;
  reviewCount?: number;
  publishedCount: number;
  errorCount?: number;
  checksum?: string;
  errorLog?: string;
  createdBy?: string;
}

export interface StagedCareerRecord {
  id: string;
  ingestionRunId?: string;
  source: MarketSourceType;
  sourceExternalId: string;
  sourceTitle: string;
  proposedCareerId?: string;
  proposedTitle: string;
  proposedCategory?: string;
  proposedDescription?: string;
  changeType: IngestionChangeType | string;
  reviewStatus: StagingStatus | 'MERGED' | 'DEFERRED' | string;
  mappingStatus?: string;
  confidence: string;
  stagedSkillsJson?: string;
  stagedAliasesJson?: string;
  diffSummaryJson?: string;
  validationIssues?: string;
  reviewedBy?: string;
  reviewedAt?: string;
  createdAt: string;
}

export interface CsvValidationPreview {
  valid: boolean;
  totalRows: number;
  validRows: number;
  errorRows: number;
  duplicateRows?: number;
  detectedSchema?: string;
  columns: string[];
  previewData: Record<string, any>[];
  errors: { rowNumber: number; field: string; error: string; value: string }[];
}

export interface CareerExternalMapping {
  id: string;
  careerId: string;
  careerTitle?: string;
  source: MarketSourceType;
  externalId: string;
  sourceVersion?: string;
  mappingConfidence?: string;
  createdAt: string;
  updatedAt?: string;
}

export interface CareerAlias {
  id: string;
  careerId: string;
  careerTitle?: string;
  aliasTitle: string;
  source?: string;
  createdAt: string;
}

export type {
  AiStructuredResponse,
  AiTelemetryStatusResponse,
  AiHealthReport,
  AiChatMessage,
  EnhanceSummaryRequest
} from './api/ai.api';



