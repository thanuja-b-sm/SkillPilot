import { apiClient } from './client';
import { Career, CareerCategory } from '../types';

export const careersApi = {
  getAll: (): Promise<Career[]> => {
    return apiClient.get<Career[]>('/api/careers');
  },

  getById: (id: string): Promise<Career> => {
    return apiClient.get<Career>(`/api/careers/${id}`);
  },

  getCategories: (): Promise<CareerCategory[]> => {
    return apiClient.get<CareerCategory[]>('/api/careers/categories');
  },

  getByCategories: (categories: string[]): Promise<Career[]> => {
    const params = new URLSearchParams();
    categories.forEach(c => params.append('categories', c));
    return apiClient.get<Career[]>(`/api/careers?${params.toString()}`);
  }
};
