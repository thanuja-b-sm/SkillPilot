import { apiClient } from './client';
import { UserProfile } from '../types';

export const profileApi = {
  get: (): Promise<UserProfile> => {
    return apiClient.get<UserProfile>('/api/user/profile');
  },

  update: (data: Partial<UserProfile>): Promise<UserProfile> => {
    return apiClient.put<UserProfile>('/api/user/profile', data);
  }
};
