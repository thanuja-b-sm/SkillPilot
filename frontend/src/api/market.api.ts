import { apiClient } from './client';
import {
  CareerMarketProfile,
  MarketObservation,
  MarketSourceHealth,
  DataIngestionRun,
  StagedCareerRecord,
  CsvValidationPreview,
  CareerExternalMapping,
  CareerAlias
} from '../types';

export const marketApi = {
  // Public / Student endpoints
  getCareerMarketProfile: (careerId: string, geography: string = 'LK'): Promise<CareerMarketProfile> => {
    return apiClient.get<CareerMarketProfile>(`/api/careers/${careerId}/market?geography=${geography}`);
  },

  getMarketSources: (): Promise<MarketSourceHealth[]> => {
    return apiClient.get<MarketSourceHealth[]>('/api/market/sources');
  },

  // Admin Ingestion endpoints
  getIngestionSources: (): Promise<MarketSourceHealth[]> => {
    return apiClient.get<MarketSourceHealth[]>('/api/admin/ingestion/sources');
  },

  testSourceConnection: (source: string): Promise<MarketSourceHealth> => {
    return apiClient.post<MarketSourceHealth>(`/api/admin/ingestion/sources/${source}/test`, {});
  },

  refreshSource: (source: string): Promise<MarketSourceHealth> => {
    return apiClient.post<MarketSourceHealth>(`/api/admin/ingestion/sources/${source}/refresh`, {});
  },

  getIngestionRuns: (page: number = 0, size: number = 20): Promise<{ content: DataIngestionRun[]; totalElements: number }> => {
    return apiClient.get<{ content: DataIngestionRun[]; totalElements: number }>(`/api/admin/ingestion/runs?page=${page}&size=${size}`);
  },

  triggerIngestion: (source: string): Promise<DataIngestionRun> => {
    return apiClient.post<DataIngestionRun>(`/api/admin/ingestion/trigger?source=${encodeURIComponent(source)}`, {});
  },

  getStagedCareers: (source?: string, status?: string, page: number = 0, size: number = 50): Promise<{ content: StagedCareerRecord[]; totalElements: number }> => {
    const params = new URLSearchParams();
    if (source) params.append('source', source);
    if (status) params.append('status', status);
    params.append('page', page.toString());
    params.append('size', size.toString());
    return apiClient.get<{ content: StagedCareerRecord[]; totalElements: number }>(`/api/admin/ingestion/staged?${params.toString()}`);
  },

  reviewStagedRecord: (
    id: string,
    action: 'APPROVE' | 'REJECT' | 'MERGE' | 'DEFER',
    notes?: string,
    edits?: { editedTitle?: string; editedCategory?: string; editedDescription?: string }
  ): Promise<StagedCareerRecord> => {
    return apiClient.post<StagedCareerRecord>(`/api/admin/ingestion/staged/${id}/review`, {
      action,
      notes,
      ...edits
    });
  },

  bulkApproveStagedRecords: (ingestionRunId?: string, onlyHighConfidence: boolean = true): Promise<{ status?: string; approvedCount: number; message: string }> => {
    return apiClient.post<{ status?: string; approvedCount: number; message: string }>('/api/admin/ingestion/staged/bulk-approve', {
      ingestionRunId,
      onlyHighConfidence
    });
  },

  getPublishPreview: (recordIds?: string[]): Promise<{
    currentActiveVersion: string;
    proposedVersion: string;
    currentActiveCareerCount: number;
    projectedActiveCareerCount: number;
    approvedTotalCount: number;
    approvedReadyCount: number;
    approvedIncompleteCount: number;
    pendingReviewCount: number;
    rejectedCount: number;
    publishedCount: number;
    newCareersCount: number;
    updatedCareersCount: number;
    newRiasecProfilesCount: number;
    missingRiasecProfilesCount: number;
    excludedSourceSkillsCount: number;
    validationWarnings: string[];
    approvedRecords: Array<{
      id: string;
      source: string;
      sourceVersion?: string | null;
      triggerType?: string | null;
      sourceExternalId: string;
      proposedCareerId?: string | null;
      proposedTitle: string;
      proposedCategory: string;
      reviewedBy?: string | null;
      reviewedAt?: string | null;
      changeType: string;
      readyForPublication: boolean;
      validationIssues: string[];
      hasPhase4Riasec: boolean;
      riasecComplete: boolean;
      riasecNormalized?: Record<string, number> | null;
      pendingSourceSkillsCount: number;
      hasOverlapWarning: boolean;
      existingCareerMappingsCount: number;
      selected: boolean;
    }>;
  }> => {
    const qs = recordIds && recordIds.length > 0
      ? `?${recordIds.map(id => `recordIds=${encodeURIComponent(id)}`).join('&')}`
      : '';
    return apiClient.get(`/api/admin/ingestion/publish/preview${qs}`);
  },

  publishStagedCareers: (payload?: { versionName?: string; description?: string; notes?: string; recordIds?: string[] }): Promise<{
    status: string;
    newVersion: string;
    versionNumber: string;
    publishedCount: number;
    publishedRecordsCount: number;
    totalActiveCareers: number;
    createdCareers: number;
    updatedCareers: number;
    integrityStatus: string;
    integrityScore: number;
  }> => {
    return apiClient.post('/api/admin/ingestion/publish', payload || {});
  },

  // Unified O*NET / DCS Release Import endpoints (preview is strictly read-only)
  previewDatasetImportText: (
    provider: 'ONET' | 'DCS',
    content: string,
    sourceVersion?: string,
    developmentFixture: boolean = false
  ): Promise<any> => {
    const params = new URLSearchParams({ provider, developmentFixture: String(developmentFixture) });
    if (sourceVersion) params.append('sourceVersion', sourceVersion);
    return apiClient.postText(`/api/admin/ingestion/imports/preview-text?${params.toString()}`, content);
  },

  stageDatasetImportText: (
    provider: 'ONET' | 'DCS',
    content: string,
    sourceVersion?: string,
    developmentFixture: boolean = false
  ): Promise<DataIngestionRun> => {
    const params = new URLSearchParams({ provider, developmentFixture: String(developmentFixture) });
    if (sourceVersion) params.append('sourceVersion', sourceVersion);
    return apiClient.postText<DataIngestionRun>(`/api/admin/ingestion/imports/stage-text?${params.toString()}`, content);
  },

  // CSV Import endpoints
  uploadMarketCsvText: (csvText: string, type: string = 'CAREERS', apply: boolean = false): Promise<CsvValidationPreview> => {
    return apiClient.postText<CsvValidationPreview>(
      `/api/admin/market-import/upload-text?type=${encodeURIComponent(type)}&apply=${apply}`,
      csvText
    );
  },

  getMarketCsvTemplate: (type: string = 'CAREERS'): Promise<string> => {
    return apiClient.get<string>(`/api/admin/market-import/templates/${encodeURIComponent(type)}`);
  },

  // Mapping & Alias endpoints
  getCareerMappings: (careerId?: string): Promise<CareerExternalMapping[]> => {
    const param = careerId ? `?careerId=${encodeURIComponent(careerId)}` : '';
    return apiClient.get<CareerExternalMapping[]>(`/api/admin/mappings/careers${param}`);
  },

  addCareerMapping: (payload: { careerId: string; source: string; externalId: string; sourceVersion?: string; mappingConfidence?: string }): Promise<CareerExternalMapping> => {
    return apiClient.post<CareerExternalMapping>('/api/admin/mappings/careers', payload);
  },

  deleteCareerMapping: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/mappings/careers/${id}`);
  },

  getCareerAliases: (careerId?: string): Promise<CareerAlias[]> => {
    const param = careerId ? `?careerId=${encodeURIComponent(careerId)}` : '';
    return apiClient.get<CareerAlias[]>(`/api/admin/mappings/aliases${param}`);
  },

  addCareerAlias: (payload: { careerId: string; aliasTitle: string; source?: string }): Promise<CareerAlias> => {
    return apiClient.post<CareerAlias>('/api/admin/mappings/aliases', payload);
  },

  deleteCareerAlias: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/mappings/aliases/${id}`);
  },

  // Phase 4 V46 Skill & Career-Skill Requirement Curation APIs
  getCurationSkillProposals: (status?: string): Promise<Array<{
    id: string;
    proposedSkillId: string;
    name: string;
    categoryId: string;
    definition: string;
    relatedSkillIdsJson?: string | null;
    sourceProvider: string;
    sourceVersion: string;
    evidenceJson?: string | null;
    rationale?: string | null;
    reviewStatus: string;
    reviewNote?: string | null;
    reviewedBy?: string | null;
    reviewedAt?: string | null;
    publishedAt?: string | null;
  }>> => {
    const qs = status ? `?status=${encodeURIComponent(status)}` : '';
    return apiClient.get(`/api/admin/ingestion/curation/skills${qs}`);
  },

  getCurationRequirementProposals: (status?: string, careerId?: string): Promise<Array<{
    id: string;
    careerId: string;
    skillId: string;
    isNewSkillProposal: boolean;
    proposedRequiredLevel: number;
    proposedIsEssential: boolean;
    sourceProvider: string;
    sourceVersion: string;
    evidenceJson?: string | null;
    rationale?: string | null;
    reviewStatus: string;
    reviewNote?: string | null;
    reviewedBy?: string | null;
    reviewedAt?: string | null;
    publishedAt?: string | null;
  }>> => {
    const params = new URLSearchParams();
    if (status) params.append('status', status);
    if (careerId) params.append('careerId', careerId);
    const qs = params.toString() ? `?${params.toString()}` : '';
    return apiClient.get(`/api/admin/ingestion/curation/requirements${qs}`);
  },

  reviewCurationSkillProposal: (id: string, action: 'APPROVE' | 'REJECT', note?: string) => {
    return apiClient.post(`/api/admin/ingestion/curation/skills/${encodeURIComponent(id)}/review`, { action, note });
  },

  reviewCurationRequirementProposal: (
    id: string,
    payload: { action: 'APPROVE' | 'REJECT'; editedLevel?: number; editedIsEssential?: boolean; note?: string }
  ) => {
    return apiClient.post(`/api/admin/ingestion/curation/requirements/${encodeURIComponent(id)}/review`, payload);
  }
};
