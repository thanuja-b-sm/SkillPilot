import { apiClient } from './client';

export interface TargetCareerData {
  careerId: string;
  careerName?: string;
  selectedAt?: string;
  active?: boolean;
}

export const targetCareerApi = {
  getTarget: (): Promise<TargetCareerData | null> => {
    return apiClient.get<TargetCareerData | null>('/api/user/target-career');
  },

  setTarget: (careerId: string): Promise<TargetCareerData> => {
    return apiClient.put<TargetCareerData>('/api/user/target-career', { careerId });
  }
};
