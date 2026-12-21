import { apiClient } from './client';
import {
  CareerMatchResult,
  RecommendationRunSummary,
  RecommendationRunDetail,
  RecommendationRunComparison
} from '../types';

export interface PaginatedRecommendationHistory {
  content: RecommendationRunSummary[];
  totalElements: number;
  totalPages: number;
  number: number;
  size: number;
}

export const matchesApi = {
  getMatches: (): Promise<CareerMatchResult[]> => {
    return apiClient.get<CareerMatchResult[]>('/api/careers/matches');
  },

  recalculateMatches: (): Promise<CareerMatchResult[]> => {
    return apiClient.post<CareerMatchResult[]>('/api/careers/matches/recalculate');
  },

  getRecommendationHistory: (page = 0, size = 10): Promise<PaginatedRecommendationHistory> => {
    return apiClient.get<PaginatedRecommendationHistory>(`/api/careers/recommendation-history?page=${page}&size=${size}`);
  },

  getRecommendationRunDetail: (runId: string): Promise<RecommendationRunDetail> => {
    return apiClient.get<RecommendationRunDetail>(`/api/careers/recommendation-history/${runId}`);
  },

  compareRecommendationRuns: (baseRunId: string, targetRunId: string): Promise<RecommendationRunComparison> => {
    return apiClient.get<RecommendationRunComparison>(
      `/api/careers/recommendation-history/compare?baseRunId=${encodeURIComponent(baseRunId)}&targetRunId=${encodeURIComponent(targetRunId)}`
    );
  }
};
