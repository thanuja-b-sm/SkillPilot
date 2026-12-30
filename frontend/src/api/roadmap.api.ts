import { apiClient } from './client';
import { CareerRoadmap } from '../types';

export const roadmapApi = {
  getConfig: (): Promise<{ capacityBufferRatio: number }> => {
    return apiClient.get<{ capacityBufferRatio: number }>('/api/user/roadmap/config');
  },

  get: (): Promise<CareerRoadmap> => {
    return apiClient.get<CareerRoadmap>('/api/user/roadmap');
  },

  getHistory: (): Promise<CareerRoadmap[]> => {
    return apiClient.get<CareerRoadmap[]>('/api/user/roadmap/history');
  },

  getById: (roadmapId: string): Promise<CareerRoadmap> => {
    return apiClient.get<CareerRoadmap>(`/api/user/roadmaps/${roadmapId}`);
  },

  generate: (
    durationMonths?: number,
    weeklyHours?: number,
    capacityBufferRatio?: number,
    desiredLevel?: string,
    personalInstructions?: string
  ): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>('/api/user/roadmap/generate', {
      durationMonths,
      weeklyHours,
      ...(capacityBufferRatio !== undefined ? { capacityBufferRatio } : {}),
      ...(desiredLevel ? { desiredLevel } : {}),
      ...(personalInstructions ? { personalInstructions } : {})
    });
  },

  regenerate: (
    durationMonths?: number,
    weeklyHours?: number,
    capacityBufferRatio?: number,
    desiredLevel?: string,
    personalInstructions?: string
  ): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>('/api/user/roadmap/regenerate', {
      durationMonths,
      weeklyHours,
      ...(capacityBufferRatio !== undefined ? { capacityBufferRatio } : {}),
      ...(desiredLevel ? { desiredLevel } : {}),
      ...(personalInstructions ? { personalInstructions } : {})
    });
  },

  updatePreferences: (durationMonths?: number, weeklyHours?: number): Promise<CareerRoadmap> => {
    return apiClient.put<CareerRoadmap>('/api/user/roadmap/preferences', {
      durationMonths,
      weeklyHours
    });
  },

  completeTask: (taskId: string, completed: boolean, note?: string): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>(`/api/user/roadmap/tasks/${taskId}/complete`, {
      completed,
      note
    });
  },

  moveTask: (taskId: string, newPlannedWeek: number): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>(`/api/user/roadmap/tasks/${taskId}/move`, {
      newPlannedWeek
    });
  },

  addNoteToTask: (taskId: string, note: string): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>(`/api/user/roadmap/tasks/${taskId}/note`, {
      note
    });
  },

  skipTask: (taskId: string, reason?: string): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>(`/api/user/roadmap/tasks/${taskId}/skip`, {
      reason
    });
  },

  deferTask: (taskId: string, deferWeeks?: number, reason?: string): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>(`/api/user/roadmap/tasks/${taskId}/defer`, {
      deferWeeks,
      reason
    });
  },

  replan: (): Promise<CareerRoadmap> => {
    return apiClient.post<CareerRoadmap>('/api/user/roadmap/replan');
  }
};
