export { apiClient, ApiError, onUnauthorized, getStoredToken, setStoredToken } from './client';
export type { BackendErrorPayload } from './client';

export { authApi } from './auth.api';
export type { LoginRequest, RegisterRequest, VerifyEmailRequest, ResetPasswordRequest, AuthResponse } from './auth.api';

export { profileApi } from './profile.api';
export { discoveryApi, interestsApi } from './discovery.api';
export type { UserAnswerItem } from './discovery.api';

export { matchesApi } from './matches.api';
export type { PaginatedRecommendationHistory } from './matches.api';
export { targetCareerApi } from './target.api';
export type { TargetCareerData } from './target.api';

export { gapApi } from './gap.api';
export { roadmapApi } from './roadmap.api';
export { savedCareersApi } from './savedCareers.api';
export { skillsApi } from './skills.api';
export { careersApi } from './careers.api';
export { adminApi } from './admin.api';
export type { CareerImpactData, SkillImpactData } from './admin.api';
export { aiApi } from './ai.api';
export type { EnhanceSummaryRequest } from './ai.api';

export { evidenceApi } from './evidence.api';
export type { CareerEvidenceSummary, EvidenceCoverage, SkillEvidence, WorkOrientationSignal } from './evidence.api';

export { learningResourceApi } from './learningResource.api';
export { supportApi } from './support.api';
export type { SupportTicketCreatePayload } from './support.api';
export { marketApi } from './market.api';


