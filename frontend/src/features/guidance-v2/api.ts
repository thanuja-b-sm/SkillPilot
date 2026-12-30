import { apiClient } from '../../api/client';
import type { GuidanceConfigDto, GuidanceEvaluationDto, GuidanceSortBy } from './types';

export const guidanceV2Api = {
  evaluate: (sortBy: GuidanceSortBy = 'suitability'): Promise<GuidanceEvaluationDto[]> =>
    apiClient.post(`/api/v2/guidance/evaluate?sortBy=${encodeURIComponent(sortBy)}`),

  listCareers: (sortBy: GuidanceSortBy = 'suitability', category?: string): Promise<GuidanceEvaluationDto[]> => {
    const qs = new URLSearchParams({ sortBy });
    if (category) qs.set('category', category);
    return apiClient.get(`/api/v2/guidance/careers?${qs.toString()}`);
  },

  getDetail: (careerId: string): Promise<GuidanceEvaluationDto> =>
    apiClient.get(`/api/v2/guidance/careers/${encodeURIComponent(careerId)}`),

  getHistory: (careerId: string): Promise<GuidanceEvaluationDto[]> =>
    apiClient.get(`/api/v2/guidance/careers/${encodeURIComponent(careerId)}/history`),
};

export const adminGuidanceApi = {
  listConfigs: (): Promise<GuidanceConfigDto[]> =>
    apiClient.get('/api/admin/guidance/configs'),
};
