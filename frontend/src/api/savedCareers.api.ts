import { apiClient } from './client';
import { SavedCareer } from '../types';

export const savedCareersApi = {
  getAll: (): Promise<SavedCareer[]> => {
    return apiClient.get<SavedCareer[]>('/api/user/saved-careers');
  },

  save: (careerId: string, notes?: string): Promise<SavedCareer> => {
    return apiClient.post<SavedCareer>(`/api/user/saved-careers/${careerId}`, {
      notes: notes || ''
    });
  },

  remove: (careerId: string): Promise<void> => {
    return apiClient.delete<void>(`/api/user/saved-careers/${careerId}`);
  }
};
