import { apiClient } from './client';
import { UserProfile } from '../types';

export interface LoginRequest {
  email: string;
  password: string;
}

export interface RegisterRequest {
  name: string;
  email: string;
  password: string;
}

export interface VerifyEmailRequest {
  email: string;
  verificationCode: string;
}

export interface ResetPasswordRequest {
  email: string;
  resetCode: string;
  newPassword: string;
}

export interface AuthResponse {
  token: string;
  userProfile?: UserProfile;
  userRole?: string;
  requiresVerification?: boolean;
  message?: string;
}

export const authApi = {
  login: (payload: LoginRequest): Promise<AuthResponse> => {
    return apiClient.post<AuthResponse>('/api/auth/login', payload);
  },

  register: (payload: RegisterRequest): Promise<AuthResponse> => {
    return apiClient.post<AuthResponse>('/api/auth/register', payload);
  },

  verifyEmail: (payload: VerifyEmailRequest): Promise<AuthResponse> => {
    return apiClient.post<AuthResponse>('/api/auth/verify-email', payload);
  },

  resendVerification: (email: string): Promise<{ message: string }> => {
    return apiClient.post<{ message: string }>('/api/auth/resend-verification', { email });
  },

  forgotPassword: (email: string): Promise<{ message: string }> => {
    return apiClient.post<{ message: string }>('/api/auth/forgot-password', { email });
  },

  resetPassword: (payload: ResetPasswordRequest): Promise<{ message: string }> => {
    return apiClient.post<{ message: string }>('/api/auth/reset-password', payload);
  },

  getMe: (): Promise<UserProfile> => {
    return apiClient.get<UserProfile>('/api/auth/me');
  }
};
