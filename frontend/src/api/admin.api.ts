import { apiClient } from './client';
import { 
  Career, 
  SkillMeta, 
  QuestionItem, 
  SystemConfig, 
  SystemHealthResponse 
} from '../types';
import {
  MatchingConfigData,
  MatchingConfigPublishPayload,
  DatasetIntegrityReport,
  SystemHealthStatus,
  SystemMetricsSummary,
  SystemErrorEvent,
  AdminAuditLog,
  DatabaseBackupRecord,
  DatabaseSafetyReport,
  SystemMaintenanceState,
  AdminUserSummary,
  AdminUserDetail,
  SupportTicket,
  SupportTicketMessage,
  TicketSummaryStats,
  SkillPrerequisite,
  CareerOrientationProfile,
  CareerEducationProfile,
  CareerTransferableRole,
  PageResponse
} from '../features/admin/types/admin.types';

export interface CareerImpactData {
  careerId: string;
  careerTitle: string;
  essentialSkillCount: number;
  totalSkillCount: number;
  activeMatchResultCount: number;
  activeRoadmapCount: number;
}

export interface SkillImpactData {
  skillId: string;
  skillName: string;
  careerCount: number;
  essentialCareerCount: number;
  questionCount: number;
  userAssessedCount: number;
  averageLevel: number;
}

export const adminApi = {
  // Legacy / Master Data Health
  getStats: (): Promise<Record<string, number>> => {
    return apiClient.get<Record<string, number>>('/api/admin/stats');
  },

  getHealth: (): Promise<SystemHealthResponse> => {
    return apiClient.get<SystemHealthResponse>('/api/admin/health-check');
  },

  getMailHealth: (): Promise<Record<string, unknown>> => {
    return apiClient.get<Record<string, unknown>>('/api/admin/system/mail-health');
  },

  // System Configuration (Legacy V1 weights)
  getConfig: (): Promise<SystemConfig> => {
    return apiClient.get<SystemConfig>('/api/admin/config');
  },

  updateConfig: (config: Partial<SystemConfig>): Promise<SystemConfig> => {
    return apiClient.put<SystemConfig>('/api/admin/config', config);
  },

  // --- VERSIONED MATCHING INTELLIGENCE CONFIGURATION ---
  getMatchingConfig: (): Promise<{ active: MatchingConfigData; history: MatchingConfigData[] }> => {
    return apiClient.get<{ active: MatchingConfigData; history: MatchingConfigData[] }>('/api/admin/matching-config');
  },

  publishMatchingConfig: (payload: MatchingConfigPublishPayload): Promise<MatchingConfigData> => {
    return apiClient.post<MatchingConfigData>('/api/admin/matching-config/publish', payload);
  },

  // --- DATASET INTEGRITY VALIDATION ---
  getDatasetIntegrity: (): Promise<DatasetIntegrityReport> => {
    return apiClient.get<DatasetIntegrityReport>('/api/admin/dataset/integrity');
  },

  // --- SYSTEM OPERATIONS & HEALTH ---
  getSystemHealthStatus: (): Promise<SystemHealthStatus> => {
    return apiClient.get<SystemHealthStatus>('/api/admin/operations/health');
  },

  getMetricsSummary: (): Promise<SystemMetricsSummary> => {
    return apiClient.get<SystemMetricsSummary>('/api/admin/operations/metrics');
  },

  getMaintenanceState: (): Promise<SystemMaintenanceState> => {
    return apiClient.get<SystemMaintenanceState>('/api/admin/operations/maintenance');
  },

  setMaintenanceMode: (payload: { isMaintenanceMode: boolean; message?: string }): Promise<SystemMaintenanceState> => {
    return apiClient.post<SystemMaintenanceState>('/api/admin/operations/maintenance', payload);
  },

  requestRestart: (): Promise<{ restartSupported: boolean; status: string; message: string }> => {
    return apiClient.post<{ restartSupported: boolean; status: string; message: string }>('/api/admin/operations/restart');
  },

  getSystemErrors: (page = 0, size = 20): Promise<PageResponse<SystemErrorEvent>> => {
    return apiClient.get<PageResponse<SystemErrorEvent>>(`/api/admin/operations/errors?page=${page}&size=${size}`);
  },

  resolveSystemError: (errorId: string): Promise<SystemErrorEvent> => {
    return apiClient.put<SystemErrorEvent>(`/api/admin/operations/errors/${errorId}/resolve`);
  },

  getAuditLogs: (page = 0, size = 20): Promise<PageResponse<AdminAuditLog>> => {
    return apiClient.get<PageResponse<AdminAuditLog>>(`/api/admin/operations/audit-logs?page=${page}&size=${size}`);
  },

  getDatabaseSafetyStatus: (): Promise<DatabaseSafetyReport> => {
    return apiClient.get<DatabaseSafetyReport>('/api/admin/operations/database-safety');
  },

  getBackups: (): Promise<DatabaseBackupRecord[]> => {
    return apiClient.get<DatabaseBackupRecord[]>('/api/admin/operations/backups');
  },

  createBackup: (): Promise<DatabaseBackupRecord> => {
    return apiClient.post<DatabaseBackupRecord>('/api/admin/operations/backups');
  },

  verifyBackupRestore: (backupId: string): Promise<DatabaseBackupRecord> => {
    return apiClient.post<DatabaseBackupRecord>(
      `/api/admin/operations/backups/${encodeURIComponent(backupId)}/verify-restore`,
      { confirmIsolatedRestore: true },
    );
  },

  downloadBackup: (backupId: string, filename: string): Promise<void> => {
    return apiClient.downloadFile(`/api/admin/operations/backups/${encodeURIComponent(backupId)}/download`, filename);
  },

  checkRestoreStatus: (): Promise<Record<string, unknown>> => {
    return apiClient.get<Record<string, unknown>>('/api/admin/operations/backups/restore-check');
  },

  // --- USER DIRECTORY & MANAGEMENT ---
  searchUsers: (query?: string, role?: string, isActive?: boolean, page = 0, size = 20): Promise<PageResponse<AdminUserSummary>> => {
    const params = new URLSearchParams();
    if (query) params.append('query', query);
    if (role && role !== 'ALL') params.append('role', role);
    if (isActive !== undefined) params.append('isActive', String(isActive));
    params.append('page', String(page));
    params.append('size', String(size));
    return apiClient.get<PageResponse<AdminUserSummary>>(`/api/admin/users?${params.toString()}`);
  },

  getUserDetail: (userId: string): Promise<AdminUserDetail> => {
    return apiClient.get<AdminUserDetail>(`/api/admin/users/${userId}`);
  },

  updateUserStatus: (userId: string, isActive: boolean): Promise<AdminUserDetail> => {
    return apiClient.put<AdminUserDetail>(`/api/admin/users/${userId}/status`, { isActive });
  },

  updateUserRole: (userId: string, role: string): Promise<AdminUserDetail> => {
    return apiClient.put<AdminUserDetail>(`/api/admin/users/${userId}/role`, { role });
  },

  initiatePasswordReset: (userId: string): Promise<{ success: boolean; message: string }> => {
    return apiClient.post<{ success: boolean; message: string }>(`/api/admin/users/${userId}/reset-password`);
  },

  // --- SUPPORT TICKETS ---
  getAdminTickets: (status?: string, page = 0, size = 20): Promise<PageResponse<SupportTicket>> => {
    const params = new URLSearchParams();
    if (status && status !== 'ALL') params.append('status', status);
    params.append('page', String(page));
    params.append('size', String(size));
    return apiClient.get<PageResponse<SupportTicket>>(`/api/admin/support-tickets?${params.toString()}`);
  },

  getAdminTicketStats: (): Promise<TicketSummaryStats> => {
    return apiClient.get<TicketSummaryStats>('/api/admin/support-tickets/stats');
  },

  getAdminTicketDetails: (ticketId: string): Promise<{ ticket: SupportTicket; messages: SupportTicketMessage[] }> => {
    return apiClient.get<{ ticket: SupportTicket; messages: SupportTicketMessage[] }>(`/api/admin/support-tickets/${ticketId}`);
  },

  addAdminTicketMessage: (ticketId: string, message: string, isInternalNote = false): Promise<SupportTicketMessage> => {
    return apiClient.post<SupportTicketMessage>(`/api/admin/support-tickets/${ticketId}/messages`, { message, isInternalNote });
  },

  updateTicketStatus: (ticketId: string, status: string): Promise<SupportTicket> => {
    return apiClient.put<SupportTicket>(`/api/admin/support-tickets/${ticketId}/status`, { status });
  },

  assignTicket: (ticketId: string, adminId: string): Promise<SupportTicket> => {
    return apiClient.put<SupportTicket>(`/api/admin/support-tickets/${ticketId}/assign?adminId=${encodeURIComponent(adminId)}`);
  },

  // --- CAREERS CRUD ---
  getAllCareers: (search?: string, active?: boolean): Promise<Career[]> => {
    const params = new URLSearchParams();
    if (search) params.append('search', search);
    if (active !== undefined) params.append('active', String(active));
    const qs = params.toString() ? `?${params.toString()}` : '';
    return apiClient.get<Career[]>(`/api/admin/careers${qs}`);
  },

  createCareer: (career: Partial<Career>): Promise<Career> => {
    return apiClient.post<Career>('/api/admin/careers', career);
  },

  updateCareer: (id: string, career: Partial<Career>): Promise<Career> => {
    return apiClient.put<Career>(`/api/admin/careers/${id}`, career);
  },

  activateCareer: (id: string): Promise<Career> => {
    return apiClient.put<Career>(`/api/admin/careers/${id}/activate`);
  },

  deleteCareer: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/careers/${id}`);
  },

  getCareerImpact: (id: string): Promise<CareerImpactData> => {
    return apiClient.get<CareerImpactData>(`/api/admin/careers/${id}/impact`);
  },

  addCareerRequirement: (careerId: string, req: { skillId: string; requiredLevel: number; isEssential?: boolean }): Promise<Career> => {
    return apiClient.post<Career>(`/api/admin/careers/${careerId}/requirements`, req);
  },

  deleteCareerRequirement: (reqId: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/career-requirements/${reqId}`);
  },

  // Career Orientation Profiles
  getCareerOrientation: (careerId: string): Promise<CareerOrientationProfile[]> => {
    return apiClient.get<CareerOrientationProfile[]>(`/api/admin/careers/${careerId}/orientation`);
  },

  addCareerOrientation: (careerId: string, req: { dimension: string; expectedLevel: number; importanceWeight?: number }): Promise<CareerOrientationProfile> => {
    return apiClient.post<CareerOrientationProfile>(`/api/admin/careers/${careerId}/orientation`, req);
  },

  deleteCareerOrientation: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/careers/orientation/${id}`);
  },

  // Career Education Profiles
  getCareerEducation: (careerId: string): Promise<CareerEducationProfile[]> => {
    return apiClient.get<CareerEducationProfile[]>(`/api/admin/careers/${careerId}/education`);
  },

  addCareerEducation: (careerId: string, req: { fieldOfStudy: string; relevanceTier: string; relevanceScore?: number }): Promise<CareerEducationProfile> => {
    return apiClient.post<CareerEducationProfile>(`/api/admin/careers/${careerId}/education`, req);
  },

  deleteCareerEducation: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/careers/education/${id}`);
  },

  // Career Transferable Roles
  getCareerTransferableRoles: (careerId: string): Promise<CareerTransferableRole[]> => {
    return apiClient.get<CareerTransferableRole[]>(`/api/admin/careers/${careerId}/transferable-roles`);
  },

  addCareerTransferableRole: (careerId: string, req: { sourceRole: string; transferCoefficient: number; rationale?: string }): Promise<CareerTransferableRole> => {
    return apiClient.post<CareerTransferableRole>(`/api/admin/careers/${careerId}/transferable-roles`, req);
  },

  deleteCareerTransferableRole: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/careers/transferable-roles/${id}`);
  },

  // --- SKILLS CRUD ---
  getAllSkills: (search?: string, active?: boolean): Promise<SkillMeta[]> => {
    const params = new URLSearchParams();
    if (search) params.append('search', search);
    if (active !== undefined) params.append('active', String(active));
    const qs = params.toString() ? `?${params.toString()}` : '';
    return apiClient.get<SkillMeta[]>(`/api/admin/skills${qs}`);
  },

  createSkill: (skill: { name: string; category: string; description?: string }): Promise<SkillMeta> => {
    return apiClient.post<SkillMeta>('/api/admin/skills', skill);
  },

  updateSkill: (id: string, skill: { name: string; category: string; description?: string }): Promise<SkillMeta> => {
    return apiClient.put<SkillMeta>(`/api/admin/skills/${id}`, skill);
  },

  activateSkill: (id: string): Promise<SkillMeta> => {
    return apiClient.put<SkillMeta>(`/api/admin/skills/${id}/activate`);
  },

  deleteSkill: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/skills/${id}`);
  },

  getSkillImpact: (id: string): Promise<SkillImpactData> => {
    return apiClient.get<SkillImpactData>(`/api/admin/skills/${id}/impact`);
  },

  // Skill Prerequisites
  getSkillPrerequisites: (skillId: string): Promise<SkillPrerequisite[]> => {
    return apiClient.get<SkillPrerequisite[]>(`/api/admin/skills/${skillId}/prerequisites`);
  },

  addSkillPrerequisite: (skillId: string, req: { prerequisiteSkillId: string; priorityOrder?: number }): Promise<SkillPrerequisite> => {
    return apiClient.post<SkillPrerequisite>(`/api/admin/skills/${skillId}/prerequisites`, req);
  },

  removeSkillPrerequisite: (skillId: string, prerequisiteSkillId: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/skills/${skillId}/prerequisites/${prerequisiteSkillId}`);
  },

  // --- QUESTIONNAIRE CRUD ---
  getAllQuestions: (search?: string, active?: boolean): Promise<QuestionItem[]> => {
    const params = new URLSearchParams();
    if (search) params.append('search', search);
    if (active !== undefined) params.append('active', String(active));
    const qs = params.toString() ? `?${params.toString()}` : '';
    return apiClient.get<QuestionItem[]>(`/api/admin/questionnaire${qs}`);
  },

  createQuestion: (question: Partial<QuestionItem>): Promise<QuestionItem> => {
    return apiClient.post<QuestionItem>('/api/admin/questionnaire', question);
  },

  updateQuestion: (id: string, question: Partial<QuestionItem>): Promise<QuestionItem> => {
    return apiClient.put<QuestionItem>(`/api/admin/questionnaire/${id}`, question);
  },

  deleteQuestion: (id: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/questionnaire/${id}`);
  },

  addOption: (questionId: string, optionText: string, displayOrder?: number): Promise<void> => {
    return apiClient.post<void>(`/api/admin/questions/${questionId}/options`, { optionText, displayOrder: displayOrder || 1 });
  },

  updateOption: (optionId: string, optionText: string, displayOrder?: number): Promise<void> => {
    return apiClient.put<void>(`/api/admin/question-options/${optionId}`, { optionText, displayOrder: displayOrder || 1 });
  },

  deleteOption: (optionId: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/question-options/${optionId}`);
  },

  addQuestionSkillMapping: (req: { optionId: string; skillId: string; weight: number }): Promise<void> => {
    return apiClient.post<void>('/api/admin/question-skill-mappings', req);
  },

  deleteQuestionSkillMapping: (mappingId: string): Promise<void> => {
    return apiClient.delete<void>(`/api/admin/question-skill-mappings/${mappingId}`);
  }
};
