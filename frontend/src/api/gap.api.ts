import { apiClient } from './client';
import { SkillGapAnalysisResponse } from '../types';

export const gapApi = {
  getSkillGap: (): Promise<SkillGapAnalysisResponse> => {
    return apiClient.get<SkillGapAnalysisResponse>('/api/user/target-career/skill-gap');
  }
};
