import { apiClient } from './client';
import { LearningResource, UserResourceTrackRequest } from '../types';

export interface AdminLearningResourcePayload {
  id?: string;
  title: string;
  provider: string;
  url: string;
  resourceType: string;
  description?: string;
  difficulty?: string;
  language?: string;
  estimatedMinutes?: number;
  accessType?: string;
  isFree?: boolean;
  source?: string;
  status?: string;
  skillMappings?: { skillId: string; relevance?: string; coverage?: string }[];
}

export const learningResourceApi = {
  getBySkill: (skillId: string): Promise<LearningResource[]> => {
    return apiClient.get<LearningResource[]>(`/api/skills/${skillId}/learning-resources`);
  },

  getByTask: (taskId: string): Promise<LearningResource[]> => {
    return apiClient.get<LearningResource[]>(`/api/user/roadmap/tasks/${taskId}/resources`);
  },

  track: (
    resourceId: string,
    request: UserResourceTrackRequest,
    taskId?: string
  ): Promise<{ success: boolean; message: string }> => {
    const url = taskId
      ? `/api/user/learning-resources/${resourceId}/track?taskId=${encodeURIComponent(taskId)}`
      : `/api/user/learning-resources/${resourceId}/track`;
    return apiClient.post<{ success: boolean; message: string }>(url, request);
  },

  getSaved: (): Promise<LearningResource[]> => {
    return apiClient.get<LearningResource[]>('/api/user/learning-resources/saved');
  },

  // Admin endpoints
  adminGetAll: (params?: { status?: string; skillId?: string; search?: string }): Promise<LearningResource[]> => {
    const query = new URLSearchParams();
    if (params?.status) query.append('status', params.status);
    if (params?.skillId) query.append('skillId', params.skillId);
    if (params?.search) query.append('search', params.search);
    const qs = query.toString() ? `?${query.toString()}` : '';
    return apiClient.get<LearningResource[]>(`/api/admin/learning-resources${qs}`);
  },

  adminCreate: (data: AdminLearningResourcePayload): Promise<LearningResource> => {
    return apiClient.post<LearningResource>('/api/admin/learning-resources', data);
  },

  adminUpdate: (id: string, data: AdminLearningResourcePayload): Promise<LearningResource> => {
    return apiClient.put<LearningResource>(`/api/admin/learning-resources/${id}`, data);
  },

  adminVerify: (id: string): Promise<LearningResource> => {
    return apiClient.post<LearningResource>(`/api/admin/learning-resources/${id}/verify`);
  },

  adminArchive: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/learning-resources/${id}`);
  }
};
