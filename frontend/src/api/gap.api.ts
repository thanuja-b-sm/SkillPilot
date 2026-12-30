import { apiClient } from './client';
import type { TargetGapAnalysisDto } from '../features/guidance-v2/types';

export const gapApi = {
  /**
   * Authoritative read-only Gap Analysis backed by the exact persisted Phase 4 evaluation
   * for the student's single target career. Zero recalculation; zero second readiness formula.
   */
  getTargetGap: (): Promise<TargetGapAnalysisDto> => {
    return apiClient.get<TargetGapAnalysisDto>('/api/v2/guidance/target/gap');
  },
};
