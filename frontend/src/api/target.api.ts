import { apiClient } from './client';

export interface TargetCareerData {
  careerId: string;
  careerName?: string;
  selectionSource?: 'GUIDANCE_V2' | 'MANUAL_CATALOGUE' | string;
  sourceEvaluationId?: string | null;
  selectedAt?: string;
  updatedAt?: string;
  active?: boolean;
}

export interface TargetCareerHistoryData {
  id: string;
  careerId: string;
  careerName: string;
  selectionSource: string;
  sourceEvaluationId?: string | null;
  selectedAt: string;
  replacedAt?: string | null;
}

export const targetCareerApi = {
  getTarget: (): Promise<TargetCareerData | null> => {
    return apiClient.get<TargetCareerData | null>('/api/user/target-career');
  },

  setTarget: (
    careerId: string,
    options?: { selectionSource?: 'GUIDANCE_V2' | 'MANUAL_CATALOGUE'; sourceEvaluationId?: string | null }
  ): Promise<TargetCareerData> => {
    return apiClient.put<TargetCareerData>('/api/user/target-career', {
      careerId,
      selectionSource: options?.selectionSource,
      sourceEvaluationId: options?.sourceEvaluationId ?? undefined,
    });
  },

  getHistory: (): Promise<TargetCareerHistoryData[]> => {
    return apiClient.get<TargetCareerHistoryData[]>('/api/user/target-career/history');
  },
};
