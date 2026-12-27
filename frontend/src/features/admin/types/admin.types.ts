export interface MatchingConfigData {
  id: string;
  version: string;
  algorithmVersion?: string;
  skillWeight: number;
  interestWeight: number;
  orientationWeight: number;
  experienceWeight: number;
  demandWeight?: number;
  educationWeight: number;
  thresholdStrongFit: number;
  thresholdGoodFit: number;
  thresholdPossibleFit: number;
  strongThreshold?: number;
  goodThreshold?: number;
  possibleThreshold?: number;
  minEvidenceThreshold?: number;
  status?: 'ACTIVE' | 'SUPERSEDED';
  publishedAt?: string;
  createdAt: string;
  createdBy?: string;
  changeDescription?: string;
  isActive?: boolean;
}

export interface MatchingConfigPublishPayload {
  version?: string;
  changeDescription?: string;
  skillWeight: number;
  interestWeight: number;
  orientationWeight: number;
  experienceWeight: number;
  demandWeight?: number;
  educationWeight: number;
  thresholdStrongFit: number;
  thresholdGoodFit: number;
  thresholdPossibleFit: number;
  strongThreshold?: number;
  goodThreshold?: number;
  possibleThreshold?: number;
  minEvidenceThreshold?: number;
}

export interface IntegrityCheckResult {
  category: string;
  checkName: string;
  status: 'PASS' | 'WARNING' | 'ERROR';
  message: string;
  details: string[];
}

export interface DatasetIntegrityReport {
  overallStatus: 'PASS' | 'WARNING' | 'ERROR';
  totalChecks: number;
  passedChecks: number;
  warningChecks: number;
  errorChecks: number;
  integrityScore: number;
  evaluatedAt: string;
  checks: IntegrityCheckResult[];
}

export interface SystemHealthStatus {
  apiStatus: string;
  uptimeSeconds: number;
  uptimeFormatted: string;
  jvmUsedMemoryMb: number;
  jvmTotalMemoryMb: number;
  jvmMaxMemoryMb: number;
  activeThreadCount: number;
  databaseStatus: string;
  databaseLatencyMs: number;
  isMaintenanceMode: boolean;
  maintenanceMessage: string;
  activeAlgorithmVersion: string;
  activeConfigVersion: string;
  activeDatasetVersion: string;
  masterDataCounts: Record<string, number>;
}

export interface SystemMetricsSummary {
  totalUsers: number;
  activeUsers: number;
  disabledUsers: number;
  totalCareers: number;
  activeCareers: number;
  totalSkills: number;
  activeSkills: number;
  totalQuestions: number;
  activeQuestions: number;
  totalResources: number;
  activeResources: number;
  totalRecommendationRuns: number;
  totalRoadmaps: number;
  openTickets: number;
  unresolvedErrors: number;
}

export interface SystemErrorEvent {
  id: string;
  timestamp: string;
  httpStatus: number;
  errorCode: string;
  endpoint: string;
  httpMethod: string;
  errorType: string;
  safeMessage: string;
  stackTraceSnippet?: string;
  userId?: string;
  isResolved: boolean;
  resolvedAt?: string;
  resolvedBy?: string;
}

export interface AdminAuditLog {
  id: string;
  actorId: string;
  actorEmail: string;
  action: string;
  entityType: string;
  entityId: string;
  beforeSummary?: string;
  afterSummary?: string;
  result: string;
  ipAddress?: string;
  createdAt: string;
}

export interface DatabaseBackupRecord {
  id: string;
  filename: string;
  sizeBytes: number;
  checksumSha256: string;
  status: string;
  formatVersion?: string;
  applicationVersion?: string;
  schemaVersion?: string;
  createdAt: string;
  restoreVerifiedAt?: string | null;
  verificationError?: string | null;
}

export interface DatabaseSafetyReport {
  databaseProduct: string;
  databaseVersion: string;
  schemaName: string;
  hasFlywayHistory: boolean;
  currentVersion: string;
  targetVersion: string;
  pendingVersions: string[];
  pendingDestructiveMigrations: string[];
  compatibilityStatus: string;
  upgradeBlocked: boolean;
  blockReasons: string[];
  guidance: string;
}

export interface SystemMaintenanceState {
  id: string;
  isMaintenanceMode: boolean;
  maintenanceMessage: string;
  updatedBy: string;
  updatedAt: string;
}

export interface AdminUserSummary {
  id: string;
  name: string;
  email: string;
  role: 'STUDENT' | 'ADMIN';
  isActive: boolean;
  isVerified: boolean;
  targetCareerTitle?: string;
  activeRoadmapsCount: number;
  supportTicketsCount: number;
  createdAt: string;
  updatedAt: string;
}

export interface AdminUserDetail extends AdminUserSummary {
  title?: string;
  education?: string;
  institutionName?: string;
  degreeLevel?: string;
  majorFieldOfStudy?: string;
  graduationYear?: number;
  targetCareerId?: string;
  roadmapsCount: number;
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

export interface TicketSummaryStats {
  openCount: number;
  inProgressCount: number;
  waitingForUserCount: number;
  resolvedCount: number;
  closedCount: number;
  totalCount: number;
}

export interface SkillPrerequisite {
  id: string;
  skillId: string;
  skillName: string;
  prerequisiteSkillId: string;
  prerequisiteSkillName: string;
  priorityOrder: number;
  isActive: boolean;
}

export interface CareerOrientationProfile {
  id: string;
  careerId: string;
  careerTitle: string;
  dimension: string;
  expectedLevel: number;
  importanceWeight: number;
  createdAt: string;
}

export interface CareerEducationProfile {
  id: string;
  careerId: string;
  careerTitle: string;
  fieldOfStudy: string;
  relevanceTier: string;
  relevanceScore?: number;
  degreeLevel?: string;
  createdAt: string;
}

export interface CareerTransferableRole {
  id: string;
  careerId: string;
  careerTitle: string;
  sourceRole: string;
  transferCoefficient: number;
  rationale?: string;
  createdAt: string;
}

export interface PageResponse<T> {
  content: T[];
  totalElements: number;
  totalPages: number;
  size: number;
  number: number;
  first?: boolean;
  last?: boolean;
}
