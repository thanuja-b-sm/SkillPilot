import { apiClient } from '../../api/client';
import type {
  AdminAssessmentOverviewDto,
  AdminEvidenceDto,
  AdminVersionDetailDto,
  AdminVersionSummaryDto,
  AssessmentLevel,
  CompleteSessionResponseDto,
  CreateOrUpdateEvidenceRequest,
  EvidenceAuditDto,
  EvidenceDto,
  EvidencePageResponse,
  EvidenceSummaryResponseDto,
  InterestProfileDto,
  ResponseSavedDto,
  SessionDetailDto,
  SessionSummaryDto,
  SkillEvidenceSource,
  VerificationStatus,
  VersionStatusDto,
} from './types';

export const assessmentV2Api = {
  getCurrentVersion: (): Promise<VersionStatusDto> =>
    apiClient.get('/api/v2/assessment/versions/current'),

  recordConsent: (): Promise<{ hasConsented: boolean; consentAt: string }> =>
    apiClient.post('/api/v2/assessment/consent'),

  startOrResumeSession: (
    level: AssessmentLevel,
    parentSessionId?: string | null,
    idempotencyKey?: string | null
  ): Promise<SessionDetailDto> =>
    apiClient.post('/api/v2/assessment/sessions', {
      level,
      parentSessionId: parentSessionId ?? null,
      idempotencyKey: idempotencyKey ?? null,
    }),

  listSessions: (): Promise<SessionSummaryDto[]> =>
    apiClient.get('/api/v2/assessment/sessions'),

  getSession: (sessionId: string): Promise<SessionDetailDto> =>
    apiClient.get(`/api/v2/assessment/sessions/${encodeURIComponent(sessionId)}`),

  saveResponse: (sessionId: string, itemId: string, optionId: string): Promise<ResponseSavedDto> =>
    apiClient.put(
      `/api/v2/assessment/sessions/${encodeURIComponent(sessionId)}/responses/${encodeURIComponent(itemId)}`,
      { optionId }
    ),

  completeSession: (sessionId: string): Promise<CompleteSessionResponseDto> =>
    apiClient.post(`/api/v2/assessment/sessions/${encodeURIComponent(sessionId)}/complete`),

  getCurrentProfile: (): Promise<InterestProfileDto> =>
    apiClient.get('/api/v2/assessment/profile/current'),
};

export const evidenceV2Api = {
  list: (params?: {
    skillId?: string;
    evidenceSource?: SkillEvidenceSource;
    verificationStatus?: VerificationStatus;
    page?: number;
    size?: number;
  }): Promise<EvidencePageResponse<EvidenceDto>> => {
    const qs = new URLSearchParams();
    if (params?.skillId) qs.set('skillId', params.skillId);
    if (params?.evidenceSource) qs.set('evidenceSource', params.evidenceSource);
    if (params?.verificationStatus) qs.set('verificationStatus', params.verificationStatus);
    if (params?.page !== undefined) qs.set('page', String(params.page));
    if (params?.size !== undefined) qs.set('size', String(params.size));
    const q = qs.toString();
    return apiClient.get(`/api/v2/evidence${q ? `?${q}` : ''}`);
  },

  summary: (): Promise<EvidenceSummaryResponseDto> =>
    apiClient.get('/api/v2/evidence/summary'),

  getOne: (id: string): Promise<EvidenceDto> =>
    apiClient.get(`/api/v2/evidence/${encodeURIComponent(id)}`),

  create: (payload: CreateOrUpdateEvidenceRequest): Promise<EvidenceDto> =>
    apiClient.post('/api/v2/evidence', payload),

  update: (id: string, payload: CreateOrUpdateEvidenceRequest): Promise<EvidenceDto> =>
    apiClient.put(`/api/v2/evidence/${encodeURIComponent(id)}`, payload),

  archive: (id: string): Promise<EvidenceDto> =>
    apiClient.delete(`/api/v2/evidence/${encodeURIComponent(id)}`),
};

export const adminPhase3Api = {
  getAssessmentOverview: (): Promise<AdminAssessmentOverviewDto> =>
    apiClient.get('/api/admin/assessment/overview'),

  listVersions: (): Promise<AdminVersionSummaryDto[]> =>
    apiClient.get('/api/admin/assessment/versions'),

  getVersionDetails: (versionId: string): Promise<AdminVersionDetailDto> =>
    apiClient.get(`/api/admin/assessment/versions/${encodeURIComponent(versionId)}/details`),

  listEvidence: (params?: {
    skillId?: string;
    evidenceSource?: SkillEvidenceSource;
    verificationStatus?: VerificationStatus;
    page?: number;
    size?: number;
  }): Promise<EvidencePageResponse<AdminEvidenceDto>> => {
    const qs = new URLSearchParams();
    if (params?.skillId) qs.set('skillId', params.skillId);
    if (params?.evidenceSource) qs.set('evidenceSource', params.evidenceSource);
    if (params?.verificationStatus) qs.set('verificationStatus', params.verificationStatus);
    if (params?.page !== undefined) qs.set('page', String(params.page));
    if (params?.size !== undefined) qs.set('size', String(params.size));
    const q = qs.toString();
    return apiClient.get(`/api/admin/evidence${q ? `?${q}` : ''}`);
  },

  getAudit: (id: string): Promise<EvidenceAuditDto[]> =>
    apiClient.get(`/api/admin/evidence/${encodeURIComponent(id)}/audit`),

  verify: (
    id: string,
    verificationStatus: VerificationStatus,
    rationale: string
  ): Promise<AdminEvidenceDto> =>
    apiClient.post(`/api/admin/evidence/${encodeURIComponent(id)}/verify`, {
      verificationStatus,
      rationale,
    }),
};
