import { useState, useCallback, useEffect } from 'react';
import { useApp } from '../../../context/AppContext';
import { adminApi, CareerImpactData, SkillImpactData } from '../../../api';
import { Career, SkillMeta, QuestionItem } from '../../../types';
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
} from '../types/admin.types';

export function useAdminCenter() {
  const { userRole, token, showToast } = useApp();

  // --- OVERVIEW & SYSTEM OPERATIONS STATE ---
  const [systemHealth, setSystemHealth] = useState<SystemHealthStatus | null>(null);
  const [metricsSummary, setMetricsSummary] = useState<SystemMetricsSummary | null>(null);
  const [maintenanceState, setMaintenanceState] = useState<SystemMaintenanceState | null>(null);
  const [recentErrors, setRecentErrors] = useState<SystemErrorEvent[]>([]);
  const [recentAuditLogs, setRecentAuditLogs] = useState<AdminAuditLog[]>([]);
  const [backups, setBackups] = useState<DatabaseBackupRecord[]>([]);
  const [databaseSafety, setDatabaseSafety] = useState<DatabaseSafetyReport | null>(null);
  const [isLoadingOverview, setIsLoadingOverview] = useState(false);

  // --- MASTER DATA STATE ---
  const [careers, setCareers] = useState<Career[]>([]);
  const [skills, setSkills] = useState<SkillMeta[]>([]);
  const [questions, setQuestions] = useState<QuestionItem[]>([]);
  const [isLoadingMasterData, setIsLoadingMasterData] = useState(false);

  // --- MATCHING CONFIGURATION STATE ---
  const [activeConfig, setActiveConfig] = useState<MatchingConfigData | null>(null);
  const [configHistory, setConfigHistory] = useState<MatchingConfigData[]>([]);
  const [isLoadingConfig, setIsLoadingConfig] = useState(false);

  // --- DATASET INTEGRITY STATE ---
  const [integrityReport, setIntegrityReport] = useState<DatasetIntegrityReport | null>(null);
  const [isValidatingIntegrity, setIsValidatingIntegrity] = useState(false);

  // --- USER DIRECTORY STATE ---
  const [usersPage, setUsersPage] = useState<PageResponse<AdminUserSummary> | null>(null);
  const [isLoadingUsers, setIsLoadingUsers] = useState(false);

  // --- SUPPORT TICKETS STATE ---
  const [ticketsPage, setTicketsPage] = useState<PageResponse<SupportTicket> | null>(null);
  const [ticketStats, setTicketStats] = useState<TicketSummaryStats | null>(null);
  const [isLoadingTickets, setIsLoadingTickets] = useState(false);

  const isAdmin = userRole === 'admin' && !!token;

  // =========================================================================
  // OVERVIEW & OPERATIONS
  // =========================================================================
  const refreshOverview = useCallback(async () => {
    if (!isAdmin) return;
    setIsLoadingOverview(true);
    try {
      const [h, m, maint, errs, logs, bkups, dbSafety] = await Promise.all([
        adminApi.getSystemHealthStatus().catch(() => null),
        adminApi.getMetricsSummary().catch(() => null),
        adminApi.getMaintenanceState().catch(() => null),
        adminApi.getSystemErrors(0, 10).catch(() => null),
        adminApi.getAuditLogs(0, 10).catch(() => null),
        adminApi.getBackups().catch(() => []),
        adminApi.getDatabaseSafetyStatus().catch(() => null)
      ]);
      if (h) setSystemHealth(h);
      if (m) setMetricsSummary(m);
      if (maint) setMaintenanceState(maint);
      if (errs && errs.content) setRecentErrors(errs.content);
      if (logs && logs.content) setRecentAuditLogs(logs.content);
      if (bkups) setBackups(Array.isArray(bkups) ? bkups : []);
      if (dbSafety) setDatabaseSafety(dbSafety);
    } catch (err) {
      console.warn('Failed to load admin overview:', err);
    } finally {
      setIsLoadingOverview(false);
    }
  }, [isAdmin]);

  const toggleMaintenance = useCallback(async (isMaintenanceMode: boolean, message?: string) => {
    try {
      const updated = await adminApi.setMaintenanceMode({ isMaintenanceMode, message });
      setMaintenanceState(updated);
      showToast(isMaintenanceMode ? 'Platform set to Maintenance Mode.' : 'Platform returned to Operational.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update maintenance mode', 'error');
      throw err;
    }
  }, [showToast]);

  const triggerRestart = useCallback(async () => {
    try {
      const res = await adminApi.requestRestart();
      if (!res.restartSupported) {
        showToast(res.message, 'warning');
      } else {
        showToast('System restart initiated.', 'success');
      }
      return res;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Restart request failed', 'error');
      throw err;
    }
  }, [showToast]);

  const createBackup = useCallback(async () => {
    try {
      const newBackup = await adminApi.createBackup();
      setBackups(prev => [newBackup, ...prev]);
      showToast(`Database export completed: ${newBackup.filename}. Restore verification is still required.`, 'success');
      return newBackup;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Backup generation failed', 'error');
      throw err;
    }
  }, [showToast]);

  const verifyBackupRestore = useCallback(async (backupId: string) => {
    try {
      const verified = await adminApi.verifyBackupRestore(backupId);
      setBackups(prev => prev.map(backup => backup.id === backupId ? verified : backup));
      showToast('Backup restored and verified in an isolated MySQL database.', 'success');
      return verified;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Isolated restore verification failed', 'error');
      throw err;
    }
  }, [showToast]);

  const resolveError = useCallback(async (errorId: string) => {
    try {
      const updated = await adminApi.resolveSystemError(errorId);
      setRecentErrors(prev => prev.map(e => e.id === errorId ? updated : e));
      showToast('Error event marked as resolved.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to resolve error', 'error');
      throw err;
    }
  }, [showToast]);

  // =========================================================================
  // MASTER DATA: CAREERS, SKILLS, QUESTIONS
  // =========================================================================
  const refreshCareers = useCallback(async () => {
    if (!isAdmin) return;
    try {
      const data = await adminApi.getAllCareers();
      setCareers(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to load careers:', err);
    }
  }, [isAdmin]);

  const refreshSkills = useCallback(async () => {
    if (!isAdmin) return;
    try {
      const data = await adminApi.getAllSkills();
      setSkills(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to load skills:', err);
    }
  }, [isAdmin]);

  const refreshQuestions = useCallback(async () => {
    if (!isAdmin) return;
    try {
      const data = await adminApi.getAllQuestions();
      setQuestions(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to load questions:', err);
    }
  }, [isAdmin]);

  const refreshMasterData = useCallback(async () => {
    if (!isAdmin) return;
    setIsLoadingMasterData(true);
    try {
      await Promise.all([refreshCareers(), refreshSkills(), refreshQuestions()]);
    } finally {
      setIsLoadingMasterData(false);
    }
  }, [isAdmin, refreshCareers, refreshSkills, refreshQuestions]);

  // Career mutations
  const createCareer = useCallback(async (career: Partial<Career>) => {
    const created = await adminApi.createCareer(career);
    await refreshCareers();
    showToast(`Career '${created.title}' created.`, 'success');
    return created;
  }, [refreshCareers, showToast]);

  const updateCareer = useCallback(async (id: string, career: Partial<Career>) => {
    const updated = await adminApi.updateCareer(id, career);
    await refreshCareers();
    showToast(`Career '${updated.title}' updated.`, 'success');
    return updated;
  }, [refreshCareers, showToast]);

  const activateCareer = useCallback(async (id: string) => {
    const updated = await adminApi.activateCareer(id);
    await refreshCareers();
    showToast(`Career '${updated.title}' activated.`, 'success');
    return updated;
  }, [refreshCareers, showToast]);

  const deleteCareer = useCallback(async (id: string) => {
    await adminApi.deleteCareer(id);
    await refreshCareers();
    showToast('Career deactivated.', 'success');
  }, [refreshCareers, showToast]);

  const addCareerRequirement = useCallback(async (careerId: string, req: { skillId: string; requiredLevel: number; isEssential?: boolean }) => {
    const updated = await adminApi.addCareerRequirement(careerId, req);
    await refreshCareers();
    showToast('Skill requirement added.', 'success');
    return updated;
  }, [refreshCareers, showToast]);

  const deleteCareerRequirement = useCallback(async (reqId: string) => {
    await adminApi.deleteCareerRequirement(reqId);
    await refreshCareers();
    showToast('Skill requirement removed.', 'success');
  }, [refreshCareers, showToast]);

  // Skill mutations
  const createSkill = useCallback(async (skill: { name: string; category: string; description?: string }) => {
    const created = await adminApi.createSkill(skill);
    await refreshSkills();
    showToast(`Skill '${created.name}' created.`, 'success');
    return created;
  }, [refreshSkills, showToast]);

  const updateSkill = useCallback(async (id: string, skill: { name: string; category: string; description?: string }) => {
    const updated = await adminApi.updateSkill(id, skill);
    await refreshSkills();
    showToast(`Skill '${updated.name}' updated.`, 'success');
    return updated;
  }, [refreshSkills, showToast]);

  const activateSkill = useCallback(async (id: string) => {
    const updated = await adminApi.activateSkill(id);
    await refreshSkills();
    showToast(`Skill '${updated.name}' activated.`, 'success');
    return updated;
  }, [refreshSkills, showToast]);

  const deleteSkill = useCallback(async (id: string) => {
    await adminApi.deleteSkill(id);
    await refreshSkills();
    showToast('Skill deactivated.', 'success');
  }, [refreshSkills, showToast]);

  // =========================================================================
  // MATCHING CONFIGURATION
  // =========================================================================
  const refreshConfig = useCallback(async () => {
    if (!isAdmin) return;
    setIsLoadingConfig(true);
    try {
      const data = await adminApi.getMatchingConfig();
      if (data) {
        setActiveConfig(data.active);
        setConfigHistory(data.history || []);
      }
    } catch (err) {
      console.warn('Failed to load matching config:', err);
    } finally {
      setIsLoadingConfig(false);
    }
  }, [isAdmin]);

  const publishConfig = useCallback(async (payload: MatchingConfigPublishPayload) => {
    try {
      const published = await adminApi.publishMatchingConfig(payload);
      await refreshConfig();
      showToast(`Matching Configuration published: ${published.version}`, 'success');
      return published;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Configuration publish failed', 'error');
      throw err;
    }
  }, [refreshConfig, showToast]);

  // =========================================================================
  // DATASET INTEGRITY
  // =========================================================================
  const runIntegrityChecks = useCallback(async () => {
    if (!isAdmin) return;
    setIsValidatingIntegrity(true);
    try {
      const report = await adminApi.getDatasetIntegrity();
      setIntegrityReport(report);
      showToast(`Integrity check complete: ${report.overallStatus} (Score: ${report.integrityScore}/100)`, 'info');
      return report;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Integrity evaluation failed', 'error');
      throw err;
    } finally {
      setIsValidatingIntegrity(false);
    }
  }, [isAdmin, showToast]);

  // =========================================================================
  // USER DIRECTORY
  // =========================================================================
  const searchUsers = useCallback(async (query?: string, role?: string, isActive?: boolean, page = 0, size = 20) => {
    if (!isAdmin) return;
    setIsLoadingUsers(true);
    try {
      const res = await adminApi.searchUsers(query, role, isActive, page, size);
      setUsersPage(res);
      return res;
    } catch (err) {
      console.warn('Failed to search users:', err);
    } finally {
      setIsLoadingUsers(false);
    }
  }, [isAdmin]);

  const setUserActive = useCallback(async (userId: string, isActive: boolean) => {
    try {
      const updated = await adminApi.updateUserStatus(userId, isActive);
      showToast(`User ${updated.email} is now ${isActive ? 'ACTIVE' : 'DISABLED'}.`, 'success');
      return updated;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update user status', 'error');
      throw err;
    }
  }, [showToast]);

  const setUserRole = useCallback(async (userId: string, role: string) => {
    try {
      const updated = await adminApi.updateUserRole(userId, role);
      showToast(`User ${updated.email} role changed to ${role}.`, 'success');
      return updated;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to update user role', 'error');
      throw err;
    }
  }, [showToast]);

  const triggerPasswordReset = useCallback(async (userId: string) => {
    try {
      const res = await adminApi.initiatePasswordReset(userId);
      showToast(res.message, 'success');
      return res;
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to trigger reset', 'error');
      throw err;
    }
  }, [showToast]);

  // =========================================================================
  // SUPPORT TICKETS
  // =========================================================================
  const loadTickets = useCallback(async (status?: string, page = 0, size = 20) => {
    if (!isAdmin) return;
    setIsLoadingTickets(true);
    try {
      const [tickets, stats] = await Promise.all([
        adminApi.getAdminTickets(status, page, size),
        adminApi.getAdminTicketStats()
      ]);
      setTicketsPage(tickets);
      setTicketStats(stats);
    } catch (err) {
      console.warn('Failed to load tickets:', err);
    } finally {
      setIsLoadingTickets(false);
    }
  }, [isAdmin]);

  // Initial load when admin authenticates
  useEffect(() => {
    if (isAdmin) {
      refreshOverview();
      refreshMasterData();
      refreshConfig();
      loadTickets();
      searchUsers('', 'ALL', undefined, 0, 20);
    }
  }, [isAdmin, refreshOverview, refreshMasterData, refreshConfig, loadTickets, searchUsers]);

  return {
    isAdmin,
    // Overview & Operations
    systemHealth,
    metricsSummary,
    maintenanceState,
    recentErrors,
    recentAuditLogs,
    backups,
    databaseSafety,
    isLoadingOverview,
    refreshOverview,
    toggleMaintenance,
    triggerRestart,
    createBackup,
    verifyBackupRestore,
    downloadBackup: adminApi.downloadBackup,
    resolveError,
    // Master Data
    careers,
    skills,
    questions,
    isLoadingMasterData,
    refreshCareers,
    refreshSkills,
    refreshQuestions,
    refreshMasterData,
    createCareer,
    updateCareer,
    activateCareer,
    deleteCareer,
    addCareerRequirement,
    deleteCareerRequirement,
    createSkill,
    updateSkill,
    activateSkill,
    deleteSkill,
    // Matching Config
    activeConfig,
    configHistory,
    isLoadingConfig,
    refreshConfig,
    publishConfig,
    // Dataset Integrity
    integrityReport,
    isValidatingIntegrity,
    runIntegrityChecks,
    // Users
    usersPage,
    isLoadingUsers,
    searchUsers,
    getUserDetail: adminApi.getUserDetail,
    setUserActive,
    setUserRole,
    triggerPasswordReset,
    // Support
    ticketsPage,
    ticketStats,
    isLoadingTickets,
    loadTickets,
    getTicketDetails: adminApi.getAdminTicketDetails,
    addTicketMessage: adminApi.addAdminTicketMessage,
    updateTicketStatus: adminApi.updateTicketStatus,
    assignTicket: adminApi.assignTicket,
    // Learning Resources
    // Extra Career Intelligence
    getCareerOrientation: adminApi.getCareerOrientation,
    addCareerOrientation: adminApi.addCareerOrientation,
    deleteCareerOrientation: adminApi.deleteCareerOrientation,
    getCareerEducation: adminApi.getCareerEducation,
    addCareerEducation: adminApi.addCareerEducation,
    deleteCareerEducation: adminApi.deleteCareerEducation,
    getCareerTransferableRoles: adminApi.getCareerTransferableRoles,
    addCareerTransferableRole: adminApi.addCareerTransferableRole,
    deleteCareerTransferableRole: adminApi.deleteCareerTransferableRole,
    // Skill Prerequisites
    getSkillPrerequisites: adminApi.getSkillPrerequisites,
    addSkillPrerequisite: adminApi.addSkillPrerequisite,
    removeSkillPrerequisite: adminApi.removeSkillPrerequisite
  };
}
