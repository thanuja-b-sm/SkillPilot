import React, { useState } from 'react';
import { 
  Activity, 
  Cpu, 
  Database, 
  ShieldAlert, 
  AlertTriangle, 
  CheckCircle2, 
  Clock, 
  Download, 
  RefreshCw, 
  RotateCcw, 
  Power, 
  Check, 
  Copy, 
  FileText, 
  ShieldCheck,
  Server,
  Layers,
  Info
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { useApp } from '../../../context/AppContext';

interface SystemOperationsWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const SystemOperationsWorkspace: React.FC<SystemOperationsWorkspaceProps> = ({ adminCenter }) => {
  const { 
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
    downloadBackup,
    resolveError 
  } = adminCenter;

  const { showToast } = useApp();

  // Sub-tab selection
  const [activeTab, setActiveTab] = useState<'metrics' | 'maintenance' | 'errors' | 'audit' | 'backups'>('metrics');

  // Maintenance form state
  const [maintenanceMsg, setMaintenanceMsg] = useState(
    maintenanceState?.maintenanceMessage || 'System maintenance in progress. Non-admin operations are temporarily paused.'
  );

  React.useEffect(() => {
    if (maintenanceState?.maintenanceMessage) {
      setMaintenanceMsg(maintenanceState.maintenanceMessage);
    }
  }, [maintenanceState?.maintenanceMessage]);

  // Expanded error row state
  const [expandedErrorId, setExpandedErrorId] = useState<string | null>(null);

  // Restart feedback state
  const [restartFeedback, setRestartFeedback] = useState<{ supported: boolean; message: string } | null>(null);

  const memUsedMb = systemHealth?.jvmUsedMemoryMb ?? 0;
  const memMaxMb = systemHealth?.jvmMaxMemoryMb ?? 1;
  const memPercent = Math.min(100, Math.round((memUsedMb / (memMaxMb || 1)) * 100));

  const handleDownloadBackup = async (backupId: string, filename: string) => {
    try {
      await downloadBackup(backupId, filename);
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to download backup', 'error');
    }
  };

  const handleVerifyBackup = async (backupId: string, filename: string) => {
    if (!window.confirm(`Restore ${filename} into a new isolated temporary database, verify its schema and row counts, then remove only that temporary database? The active database will not be changed.`)) return;
    try { await verifyBackupRestore(backupId); } catch { /* the admin hook reports the failure */ }
  };

  const formatUptime = (seconds: number) => {
    const d = Math.floor(seconds / (3600 * 24));
    const h = Math.floor((seconds % (3600 * 24)) / 3600);
    const m = Math.floor((seconds % 3600) / 60);
    if (d > 0) return `${d}d ${h}h ${m}m`;
    if (h > 0) return `${h}h ${m}m`;
    return `${m}m`;
  };

  const handleCopyChecksum = (sha: string) => {
    navigator.clipboard.writeText(sha);
    showToast('SHA-256 checksum copied to clipboard.', 'success');
  };

  const handleMaintenanceToggle = async (enable: boolean) => {
    try {
      await toggleMaintenance(enable, maintenanceMsg);
    } catch {
      // toast in hook
    }
  };

  const handleRestart = async () => {
    if (!window.confirm('Are you sure you want to request a server restart?')) return;
    try {
      const res = await triggerRestart();
      setRestartFeedback({
        supported: res.restartSupported,
        message: res.message
      });
    } catch {
      // toast in hook
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <Activity className="w-5 h-5 text-indigo-400" />
              System Reliability & Operations Center
            </h2>
            <span className={`px-2 py-0.5 text-xs font-semibold rounded border ${
              maintenanceState?.isMaintenanceMode 
                ? 'bg-amber-950 text-amber-300 border-amber-800' 
                : 'bg-emerald-950 text-emerald-300 border-emerald-800'
            }`}>
              {maintenanceState?.isMaintenanceMode ? 'MAINTENANCE MODE' : 'OPERATIONAL'}
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Real JVM diagnostics, automated database backup dumps, unhandled exception logs, and administrative audit streams.
          </p>
        </div>

        <button
          onClick={() => refreshOverview()}
          disabled={isLoadingOverview}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-slate-300 bg-slate-800 hover:bg-slate-700 rounded-lg border border-slate-700 transition shrink-0"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoadingOverview ? 'animate-spin' : ''}`} />
          Refresh Operations
        </button>
      </div>

      {/* Tabs */}
      <div className="flex overflow-x-auto border-b border-slate-800 bg-slate-950/40 text-xs">
        <button
          onClick={() => setActiveTab('metrics')}
          className={`px-4 py-3 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-2 ${
            activeTab === 'metrics' ? 'border-indigo-500 text-white font-semibold' : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <Cpu className="w-4 h-4 text-cyan-400" />
          Hardware & Telemetry
        </button>
        <button
          onClick={() => setActiveTab('maintenance')}
          className={`px-4 py-3 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-2 ${
            activeTab === 'maintenance' ? 'border-indigo-500 text-white font-semibold' : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <Power className="w-4 h-4 text-amber-400" />
          Maintenance & Lifecycle
        </button>
        <button
          onClick={() => setActiveTab('errors')}
          className={`px-4 py-3 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-2 ${
            activeTab === 'errors' ? 'border-indigo-500 text-white font-semibold' : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <AlertTriangle className="w-4 h-4 text-rose-400" />
          Error Center ({recentErrors.filter(e => !e.isResolved).length})
        </button>
        <button
          onClick={() => setActiveTab('audit')}
          className={`px-4 py-3 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-2 ${
            activeTab === 'audit' ? 'border-indigo-500 text-white font-semibold' : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <ShieldCheck className="w-4 h-4 text-indigo-400" />
          Admin Audit Logs
        </button>
        <button
          onClick={() => setActiveTab('backups')}
          className={`px-4 py-3 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-2 ${
            activeTab === 'backups' ? 'border-indigo-500 text-white font-semibold' : 'border-transparent text-slate-400 hover:text-slate-200'
          }`}
        >
          <Database className="w-4 h-4 text-emerald-400" />
          Database Backups ({backups.length})
        </button>
      </div>

      {/* TAB 1: METRICS & HARDWARE */}
      {activeTab === 'metrics' && (
        <div className="space-y-6">
          <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-4">
              <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
                <span>JVM Uptime</span>
                <Clock className="w-4 h-4 text-indigo-400" />
              </div>
              <div className="text-xl font-bold text-white font-mono">
                {systemHealth?.uptimeFormatted || formatUptime(systemHealth?.uptimeSeconds || 0)}
              </div>
              <div className="text-[11px] text-slate-500 mt-1">Process PID running continuously</div>
            </div>

            <div className="bg-slate-900 border border-slate-800 rounded-xl p-4">
              <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
                <span>Database Latency</span>
                <Database className="w-4 h-4 text-emerald-400" />
              </div>
              <div className="text-xl font-bold text-emerald-400 font-mono">
                {systemHealth?.databaseLatencyMs ?? 0} ms
              </div>
              <div className="text-[11px] text-slate-500 mt-1">{systemHealth?.databaseStatus || 'JDBC SELECT 1 Ping'}</div>
            </div>

            <div className="bg-slate-900 border border-slate-800 rounded-xl p-4">
              <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
                <span>Heap Memory</span>
                <Cpu className="w-4 h-4 text-cyan-400" />
              </div>
              <div className="text-xl font-bold text-white font-mono">
                {memUsedMb} MB <span className="text-xs text-slate-500 font-normal">/ {memMaxMb} MB</span>
              </div>
              <div className="w-full bg-slate-800 h-1.5 rounded-full overflow-hidden mt-2">
                <div 
                  className={`h-full rounded-full ${memPercent > 85 ? 'bg-rose-500' : memPercent > 65 ? 'bg-amber-400' : 'bg-cyan-500'}`} 
                  style={{ width: `${memPercent}%` }} 
                />
              </div>
            </div>

            <div className="bg-slate-900 border border-slate-800 rounded-xl p-4">
              <div className="flex items-center justify-between text-xs text-slate-400 mb-1">
                <span>Thread Count</span>
                <Server className="w-4 h-4 text-purple-400" />
              </div>
              <div className="text-xl font-bold text-white font-mono">
                {systemHealth?.activeThreadCount ?? 0}
              </div>
              <div className="text-[11px] text-slate-500 mt-1">Live worker threads</div>
            </div>
          </div>

          {/* Database Safety & Migration Compatibility */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-2 pb-2 border-b border-slate-800">
              <div>
                <h3 className="text-sm font-bold text-white flex items-center gap-2">
                  <ShieldCheck className="w-4 h-4 text-emerald-400" />
                  Database Safety &amp; Migration Compatibility
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  Read-only startup preflight inspection. Destructive migrations are blocked before execution.
                </p>
              </div>
              <span className={`px-2.5 py-1 rounded text-[11px] font-mono font-semibold border ${
                !databaseSafety
                  ? 'bg-slate-800 text-slate-400 border-slate-700'
                  : databaseSafety.upgradeBlocked
                  ? 'bg-rose-950 text-rose-300 border-rose-800'
                  : 'bg-emerald-950 text-emerald-300 border-emerald-800'
              }`}>
                {databaseSafety ? databaseSafety.compatibilityStatus : 'UNAVAILABLE'}
              </span>
            </div>

            {databaseSafety ? (
              <div className="space-y-3 text-xs">
                <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
                  <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                    <div className="text-slate-400 text-[11px]">Database</div>
                    <div className="text-white font-mono font-bold mt-0.5">{databaseSafety.databaseProduct} {databaseSafety.databaseVersion}</div>
                  </div>
                  <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                    <div className="text-slate-400 text-[11px]">Active Schema</div>
                    <div className="text-white font-mono font-bold mt-0.5">{databaseSafety.schemaName}</div>
                  </div>
                  <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                    <div className="text-slate-400 text-[11px]">Flyway Version</div>
                    <div className="text-indigo-300 font-mono font-bold mt-0.5">V{databaseSafety.currentVersion} / V{databaseSafety.targetVersion}</div>
                  </div>
                  <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                    <div className="text-slate-400 text-[11px]">Upgrade Blocked</div>
                    <div className={`font-mono font-bold mt-0.5 ${databaseSafety.upgradeBlocked ? 'text-rose-400' : 'text-emerald-400'}`}>
                      {databaseSafety.upgradeBlocked ? 'YES' : 'NO'}
                    </div>
                  </div>
                </div>
                {databaseSafety.blockReasons && databaseSafety.blockReasons.length > 0 && (
                  <div className="p-3 bg-rose-950/40 border border-rose-800 rounded-lg text-rose-200 space-y-1">
                    <div className="font-bold text-rose-300">Block Reasons:</div>
                    <ul className="list-disc list-inside space-y-0.5">
                      {databaseSafety.blockReasons.map((r, i) => <li key={i}>{r}</li>)}
                    </ul>
                  </div>
                )}
                <p className="text-[11px] text-slate-400">{databaseSafety.guidance}</p>
              </div>
            ) : (
              <p className="text-xs text-slate-500">Database safety status could not be retrieved.</p>
            )}
          </div>

          {/* Database Table Counts Grid */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Database className="w-4 h-4 text-indigo-400" />
              Relational Database Live Row Counts
            </h3>
            <p className="text-xs text-slate-400">
              Direct table counts sampled from database metadata without synthetic generation.
            </p>

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 pt-2">
              <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-xs">Active Careers</div>
                <div className="text-base font-bold text-white font-mono mt-0.5">
                  {metricsSummary?.activeCareers ?? systemHealth?.masterDataCounts?.careers ?? 0}
                </div>
              </div>
              <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-xs">Active Skills</div>
                <div className="text-base font-bold text-white font-mono mt-0.5">
                  {metricsSummary?.activeSkills ?? systemHealth?.masterDataCounts?.skills ?? 0}
                </div>
              </div>
              <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-xs">Active Questions</div>
                <div className="text-base font-bold text-white font-mono mt-0.5">
                  {metricsSummary?.activeQuestions ?? systemHealth?.masterDataCounts?.questions ?? 0}
                </div>
              </div>
              <div className="p-3 bg-slate-950/60 rounded-lg border border-slate-800">
                <div className="text-slate-400 text-xs">Registered Users</div>
                <div className="text-base font-bold text-white font-mono mt-0.5">
                  {metricsSummary?.totalUsers ?? systemHealth?.masterDataCounts?.users ?? 0}
                </div>
              </div>
            </div>
          </div>
        </div>
      )}

      {/* TAB 2: MAINTENANCE & LIFECYCLE */}
      {activeTab === 'maintenance' && (
        <div className="space-y-6">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div>
                <h3 className="text-sm font-bold text-white flex items-center gap-2">
                  <Power className="w-4 h-4 text-amber-400" />
                  Server-Side Maintenance Mode
                </h3>
                <p className="text-xs text-slate-400 mt-0.5">
                  When enabled, all non-admin API requests will immediately return HTTP 503 Service Unavailable with the broadcast message below. Administrators retain full access.
                </p>
              </div>

              <span className={`px-2.5 py-1 rounded-md text-xs font-semibold border ${
                maintenanceState?.isMaintenanceMode 
                  ? 'bg-amber-950 text-amber-300 border-amber-800' 
                  : 'bg-emerald-950 text-emerald-300 border-emerald-800'
              }`}>
                {maintenanceState?.isMaintenanceMode ? 'ACTIVE' : 'OFF'}
              </span>
            </div>

            <div className="space-y-2 text-xs">
              <label className="block text-slate-300 font-medium">Broadcast Message for Users</label>
              <textarea
                rows={3}
                value={maintenanceMsg}
                onChange={e => setMaintenanceMsg(e.target.value)}
                className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
              />
            </div>

            <div className="flex items-center justify-between pt-2">
              <div className="text-xs text-slate-500">
                {maintenanceState?.updatedBy && (
                  <span>Last modified by: <strong className="text-slate-400">{maintenanceState.updatedBy}</strong> at {new Date(maintenanceState.updatedAt).toLocaleString()}</span>
                )}
              </div>

              <div className="flex gap-2">
                {maintenanceState?.isMaintenanceMode ? (
                  <button
                    onClick={() => handleMaintenanceToggle(false)}
                    className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-semibold transition"
                  >
                    Deactivate Maintenance (Resume Normal Operation)
                  </button>
                ) : (
                  <button
                    onClick={() => handleMaintenanceToggle(true)}
                    className="px-4 py-2 bg-amber-600 hover:bg-amber-500 text-slate-950 font-bold rounded-lg text-xs transition"
                  >
                    Activate Maintenance Mode
                  </button>
                )}
              </div>
            </div>
          </div>

          {/* Emergency Restart Card */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-3">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <RotateCcw className="w-4 h-4 text-rose-400" />
              Application Restart
            </h3>
            <p className="text-xs text-slate-400">
              Requests graceful termination of the JVM process. In standalone environments, an external process supervisor (e.g. systemd or Docker restart policy) must manage process spawning.
            </p>

            <button
              onClick={handleRestart}
              className="px-4 py-2 bg-rose-950/40 hover:bg-rose-900/50 text-rose-300 border border-rose-900/60 rounded-lg text-xs font-semibold flex items-center gap-2 transition"
            >
              <RotateCcw className="w-3.5 h-3.5" />
              Request Graceful Restart
            </button>

            {restartFeedback && (
              <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 text-xs text-slate-300">
                <div className="font-semibold text-white mb-1">Restart Request Handled:</div>
                <p className="text-slate-400">{restartFeedback.message}</p>
              </div>
            )}
          </div>
        </div>
      )}

      {/* TAB 3: ERROR CENTER */}
      {activeTab === 'errors' && (
        <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
          <div className="p-4 bg-slate-950/80 border-b border-slate-800 flex items-center justify-between">
            <div>
              <h3 className="font-bold text-white text-sm">Operational Exception Log</h3>
              <p className="text-xs text-slate-400 mt-0.5">Unhandled runtime exceptions captured by GlobalExceptionHandler.</p>
            </div>
          </div>

          <div className="divide-y divide-slate-800/80">
            {recentErrors.map((err) => {
              const isExpanded = expandedErrorId === err.id;
              return (
                <div key={err.id} className="p-4 hover:bg-slate-850/40 transition text-xs space-y-2">
                  <div className="flex items-center justify-between gap-3">
                    <div className="flex items-center gap-2">
                      <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${
                        err.isResolved ? 'bg-slate-800 text-slate-400 border-slate-700' : 'bg-rose-950 text-rose-300 border-rose-800'
                      }`}>
                        {err.isResolved ? 'RESOLVED' : 'UNRESOLVED'}
                      </span>
                      <span className="font-mono font-bold text-white">{err.errorType}</span>
                      <span className="text-slate-500 font-mono text-[11px]">{new Date(err.timestamp).toLocaleString()}</span>
                    </div>

                    <div className="flex items-center gap-2">
                      {!err.isResolved && (
                        <button
                          onClick={() => resolveError(err.id)}
                          className="px-2.5 py-1 text-xs font-semibold text-emerald-300 bg-emerald-950/60 hover:bg-emerald-900/60 rounded border border-emerald-800/60 flex items-center gap-1"
                        >
                          <Check className="w-3 h-3" />
                          Resolve
                        </button>
                      )}
                      <button
                        onClick={() => setExpandedErrorId(isExpanded ? null : err.id)}
                        className="px-2.5 py-1 text-xs font-medium text-slate-400 hover:text-white bg-slate-800 rounded"
                      >
                        {isExpanded ? 'Hide Trace' : 'View Trace'}
                      </button>
                    </div>
                  </div>

                  <p className="text-slate-200">{err.safeMessage}</p>

                  {err.endpoint && (
                    <div className="text-[11px] text-slate-500 font-mono">
                      Endpoint: {err.httpMethod} {err.endpoint} &bull; HTTP {err.httpStatus} {err.errorCode ? `(${err.errorCode})` : ''}
                    </div>
                  )}

                  {isExpanded && err.stackTraceSnippet && (
                    <div className="p-3 bg-slate-950 rounded-lg border border-slate-800 font-mono text-[11px] text-rose-300/80 whitespace-pre-wrap overflow-x-auto max-h-48 mt-2">
                      {err.stackTraceSnippet}
                    </div>
                  )}
                </div>
              );
            })}

            {recentErrors.length === 0 && (
              <div className="py-12 text-center text-slate-500 text-xs">
                Zero exceptions captured. System operating reliably.
              </div>
            )}
          </div>
        </div>
      )}

      {/* TAB 4: AUDIT LOGS */}
      {activeTab === 'audit' && (
        <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
          <div className="p-4 bg-slate-950/80 border-b border-slate-800 flex items-center justify-between">
            <div>
              <h3 className="font-bold text-white text-sm">Administrative Audit Trail</h3>
              <p className="text-xs text-slate-400 mt-0.5">Authoritative ledger of administrative data modifications.</p>
            </div>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-left text-xs text-slate-300">
              <thead className="bg-slate-950/70 text-slate-400 font-semibold border-b border-slate-800 text-[11px] uppercase tracking-wider">
                <tr>
                  <th className="py-3 px-4">Timestamp</th>
                  <th className="py-3 px-3">Admin</th>
                  <th className="py-3 px-3">Action</th>
                  <th className="py-3 px-3">Entity</th>
                  <th className="py-3 px-3">IP Address</th>
                  <th className="py-3 px-4">Summary</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800/60 font-mono text-[11px]">
                {recentAuditLogs.map((log) => (
                  <tr key={log.id} className="hover:bg-slate-850/40 transition">
                    <td className="py-3 px-4 text-slate-400 whitespace-nowrap">
                      {new Date(log.createdAt).toLocaleString()}
                    </td>
                    <td className="py-3 px-3 text-indigo-400 font-semibold">
                      {log.actorEmail}
                    </td>
                    <td className="py-3 px-3 text-cyan-300 font-bold">
                      {log.action}
                    </td>
                    <td className="py-3 px-3 text-slate-300">
                      {log.entityType} {log.entityId ? `[${log.entityId}]` : ''}
                    </td>
                    <td className="py-3 px-3 text-slate-500">
                      {log.ipAddress || '127.0.0.1'}
                    </td>
                    <td className="py-3 px-4 text-slate-400 font-sans text-xs truncate max-w-xs">
                      {log.afterSummary || log.beforeSummary || 'Executed successfully'}
                    </td>
                  </tr>
                ))}

                {recentAuditLogs.length === 0 && (
                  <tr>
                    <td colSpan={6} className="py-10 text-center text-slate-500 font-sans text-xs">
                      No administrative audit records logged yet.
                    </td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TAB 5: DATABASE BACKUPS */}
      {activeTab === 'backups' && (
        <div className="space-y-6">
          <div className="flex items-center justify-between bg-slate-900 p-4 rounded-xl border border-slate-800">
            <div>
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <Database className="w-4 h-4 text-indigo-400" />
                Database Backup Center
              </h3>
              <p className="text-xs text-slate-400 mt-0.5">
                Native MySQL archives include schema and data. File completion and isolated restore verification have separate statuses.
              </p>
            </div>

            <button
              onClick={() => createBackup()}
              className="px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg text-xs font-semibold flex items-center gap-1.5 shadow-sm transition"
            >
              <Download className="w-3.5 h-3.5" />
              Generate Full Database Backup
            </button>
          </div>

          {/* Backups Table */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-300">
                <thead className="bg-slate-950/70 text-slate-400 font-semibold border-b border-slate-800 text-[11px] uppercase tracking-wider">
                  <tr>
                    <th className="py-3 px-4">Filename</th>
                    <th className="py-3 px-3">Size</th>
                    <th className="py-3 px-3">SHA-256 Checksum</th>
                    <th className="py-3 px-3">Created</th>
                    <th className="py-3 px-3">Restore status</th>
                    <th className="py-3 px-4 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60 font-mono text-[11px]">
                  {backups.map((b) => (
                    <tr key={b.id} className="hover:bg-slate-850/40 transition">
                      <td className="py-3 px-4 font-semibold text-white">
                        {b.filename}
                      </td>
                      <td className="py-3 px-3 text-slate-300">
                        {b.sizeBytes ? `${(b.sizeBytes / 1024).toFixed(1)} KB` : 'N/A'}
                      </td>
                      <td className="py-3 px-3 text-slate-400">
                        <div className="flex items-center gap-1.5">
                          <span className="truncate max-w-[140px]">{b.checksumSha256 || 'N/A'}</span>
                          {b.checksumSha256 && (
                            <button
                              onClick={() => handleCopyChecksum(b.checksumSha256)}
                              className="text-slate-500 hover:text-white"
                              title="Copy SHA-256"
                            >
                              <Copy className="w-3 h-3" />
                            </button>
                          )}
                        </div>
                      </td>
                      <td className="py-3 px-3 text-slate-400">
                        {new Date(b.createdAt).toLocaleString()}
                      </td>
                      <td className="py-3 px-3 text-slate-300">
                        <span className={b.status === 'RESTORE_VERIFIED' ? 'text-emerald-400' : b.status === 'FAILED' ? 'text-rose-400' : 'text-amber-300'}>{b.status}</span>
                        {b.restoreVerifiedAt && <div className="text-[10px] text-slate-500">{new Date(b.restoreVerifiedAt).toLocaleString()}</div>}
                        {b.verificationError && <div className="text-[10px] text-rose-300 mt-0.5 max-w-[220px] truncate" title={b.verificationError}>{b.verificationError}</div>}
                      </td>
                      <td className="py-3 px-4 text-right">
                        {b.formatVersion === 'skillpilot-mysql-zip-v1' && b.status !== 'RESTORE_VERIFIED' && b.status !== 'FAILED' && <button
                          type="button"
                          onClick={() => handleVerifyBackup(b.id, b.filename)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 mr-2 text-xs font-medium text-emerald-400 bg-emerald-950/50 hover:bg-emerald-900/60 border border-emerald-800/60 rounded transition font-sans cursor-pointer"
                        >
                          <ShieldCheck className="w-3 h-3" />
                          Verify restore
                        </button>}
                        <button
                          type="button"
                          onClick={() => handleDownloadBackup(b.id, b.filename)}
                          className="inline-flex items-center gap-1 px-2.5 py-1 text-xs font-medium text-indigo-400 bg-indigo-950/60 hover:bg-indigo-900/60 border border-indigo-800/60 rounded transition font-sans cursor-pointer"
                        >
                          <Download className="w-3 h-3" />
                          Download archive
                        </button>
                      </td>
                    </tr>
                  ))}

                  {backups.length === 0 && (
                    <tr>
                      <td colSpan={6} className="py-8 text-center text-slate-500 font-sans text-xs">
                        No database backups recorded. Click &ldquo;Generate Full Database Backup&rdquo; to create one.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>

          {/* Safe Restore Policy Card */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 text-xs space-y-2">
            <div className="flex items-center gap-2 text-indigo-300 font-semibold">
              <ShieldCheck className="w-4 h-4 text-indigo-400" />
              Truthful Disaster Recovery & Restore Safeguard
            </div>
            <p className="text-slate-400 leading-relaxed text-[11px]">
              File checksum verifies archive bytes. “RESTORE_VERIFIED” appears only after native MySQL restores into a generated isolated schema and validates table counts and schema version. This action never replaces the active database. Failed temporary schemas remain available for operator inspection.
            </p>
          </div>
        </div>
      )}
    </div>
  );
};
