import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { adminApi } from '../../../api';
import { AdminAuditLog } from '../types/admin.types';
import { 
  FileText, 
  Search, 
  Filter, 
  RefreshCw, 
  Clock, 
  CheckCircle2, 
  AlertCircle, 
  User, 
  Shield, 
  ChevronLeft, 
  ChevronRight,
  Database,
  ArrowRight,
  Eye
} from 'lucide-react';

interface AdminAuditWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const AdminAuditWorkspace: React.FC<AdminAuditWorkspaceProps> = ({ adminCenter }) => {
  const [logs, setLogs] = useState<AdminAuditLog[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [totalPages, setTotalPages] = useState(1);
  const [currentPage, setCurrentPage] = useState(0);
  const [pageSize, setPageSize] = useState(15);
  const [isLoading, setIsLoading] = useState(false);

  // Filters
  const [searchActor, setSearchActor] = useState('');
  const [filterAction, setFilterAction] = useState('ALL');
  const [filterEntity, setFilterEntity] = useState('ALL');

  // Selected Log Drawer
  const [selectedLog, setSelectedLog] = useState<AdminAuditLog | null>(null);

  const fetchAuditLogs = useCallback(async (page = 0) => {
    setIsLoading(true);
    try {
      const res = await adminApi.getAuditLogs(page, pageSize);
      if (res && res.content) {
        setLogs(res.content);
        setTotalElements(res.totalElements || res.content.length);
        setTotalPages(res.totalPages || 1);
        setCurrentPage(page);
      }
    } catch (err) {
      console.warn('Failed to load audit logs:', err);
    } finally {
      setIsLoading(false);
    }
  }, [pageSize]);

  useEffect(() => {
    fetchAuditLogs(0);
  }, [fetchAuditLogs]);

  // Unique actions and entities for filter dropdowns
  const availableActions = useMemo(() => {
    const set = new Set(logs.map(l => l.action).filter(Boolean));
    return Array.from(set);
  }, [logs]);

  const availableEntities = useMemo(() => {
    const set = new Set(logs.map(l => l.entityType).filter(Boolean));
    return Array.from(set);
  }, [logs]);

  // Filtered in-memory list
  const filteredLogs = useMemo(() => {
    return logs.filter(l => {
      const matchActor = !searchActor.trim() || 
        l.actorEmail.toLowerCase().includes(searchActor.toLowerCase()) ||
        l.actorId.toLowerCase().includes(searchActor.toLowerCase());
      const matchAction = filterAction === 'ALL' || l.action === filterAction;
      const matchEntity = filterEntity === 'ALL' || l.entityType === filterEntity;
      return matchActor && matchAction && matchEntity;
    });
  }, [logs, searchActor, filterAction, filterEntity]);

  return (
    <div className="space-y-5">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <FileText className="w-5 h-5 text-indigo-400" />
              Administrative Governance & Audit Center
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-slate-800 text-indigo-300 border border-slate-700">
              {totalElements} Events Recorded
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Immutable chronicle of all administrative actions, dataset publications, configuration rollouts, role changes, and emergency overrides.
          </p>
        </div>

        <button
          onClick={() => fetchAuditLogs(currentPage)}
          disabled={isLoading}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 text-xs font-semibold text-slate-300 bg-slate-800 hover:bg-slate-700 rounded-lg border border-slate-700 transition shrink-0 cursor-pointer"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          <span>Refresh Stream</span>
        </button>
      </div>

      {/* Filter Bar */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3 bg-slate-900/60 p-3 rounded-xl border border-slate-800 text-xs">
        <div className="relative">
          <Search className="w-3.5 h-3.5 text-slate-500 absolute left-3 top-1/2 -translate-y-1/2" />
          <input
            type="text"
            placeholder="Filter by actor email or ID..."
            value={searchActor}
            onChange={e => setSearchActor(e.target.value)}
            className="w-full pl-8 pr-3 py-1.5 bg-slate-950 border border-slate-800 rounded-lg text-slate-200 placeholder-slate-500 focus:outline-none focus:border-indigo-500"
          />
        </div>

        <div>
          <select
            value={filterAction}
            onChange={e => setFilterAction(e.target.value)}
            className="w-full px-3 py-1.5 bg-slate-950 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Action Types</option>
            {availableActions.map(a => (
              <option key={a} value={a}>{a}</option>
            ))}
          </select>
        </div>

        <div>
          <select
            value={filterEntity}
            onChange={e => setFilterEntity(e.target.value)}
            className="w-full px-3 py-1.5 bg-slate-950 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Entity Scopes</option>
            {availableEntities.map(e => (
              <option key={e} value={e}>{e}</option>
            ))}
          </select>
        </div>
      </div>

      {/* Audit Log Table */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs text-slate-300">
            <thead className="bg-slate-950/80 text-[11px] font-bold text-slate-400 uppercase tracking-wider border-b border-slate-800">
              <tr>
                <th className="p-3">Timestamp</th>
                <th className="p-3">Actor</th>
                <th className="p-3">Action</th>
                <th className="p-3">Target Entity</th>
                <th className="p-3">Result</th>
                <th className="p-3">IP Address</th>
                <th className="p-3 text-right">Details</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60 font-mono text-[11px]">
              {isLoading ? (
                <tr>
                  <td colSpan={7} className="p-8 text-center text-slate-500 font-sans animate-pulse">
                    Loading administrative audit trail...
                  </td>
                </tr>
              ) : filteredLogs.length === 0 ? (
                <tr>
                  <td colSpan={7} className="p-8 text-center text-slate-500 font-sans">
                    No audit records found matching current criteria.
                  </td>
                </tr>
              ) : (
                filteredLogs.map(l => (
                  <tr key={l.id} className="hover:bg-slate-800/40 transition">
                    <td className="p-3 text-slate-400 whitespace-nowrap">
                      {new Date(l.createdAt).toLocaleString()}
                    </td>
                    <td className="p-3 font-sans font-medium text-white whitespace-nowrap">
                      {l.actorEmail || l.actorId}
                    </td>
                    <td className="p-3">
                      <span className="px-2 py-0.5 rounded text-[10px] font-bold bg-indigo-950 text-indigo-300 border border-indigo-800/80">
                        {l.action}
                      </span>
                    </td>
                    <td className="p-3 text-slate-300 whitespace-nowrap">
                      <span className="text-slate-500">{l.entityType}:</span>{' '}
                      <span className="text-slate-300">{l.entityId ? l.entityId.substring(0, 18) : 'n/a'}</span>
                    </td>
                    <td className="p-3">
                      <span className={`px-1.5 py-0.2 rounded text-[10px] font-bold ${
                        l.result === 'SUCCESS' 
                          ? 'bg-emerald-950 text-emerald-300 border border-emerald-800' 
                          : 'bg-rose-950 text-rose-300 border border-rose-800'
                      }`}>
                        {l.result}
                      </span>
                    </td>
                    <td className="p-3 text-slate-500 text-[10px]">
                      {l.ipAddress || 'internal'}
                    </td>
                    <td className="p-3 text-right">
                      <button
                        onClick={() => setSelectedLog(l)}
                        className="px-2 py-1 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded text-[10px] font-sans font-medium transition cursor-pointer"
                      >
                        Inspect
                      </button>
                    </td>
                  </tr>
                ))
              )}
            </tbody>
          </table>
        </div>

        {/* Pagination Controls */}
        <div className="p-3 bg-slate-950/70 border-t border-slate-800 flex items-center justify-between text-xs text-slate-400">
          <span>
            Showing Page <strong className="text-white">{currentPage + 1}</strong> of <strong className="text-white">{totalPages}</strong>
          </span>

          <div className="flex items-center gap-1.5">
            <button
              onClick={() => fetchAuditLogs(Math.max(0, currentPage - 1))}
              disabled={currentPage === 0 || isLoading}
              className="p-1.5 bg-slate-800 hover:bg-slate-700 disabled:opacity-40 text-slate-300 rounded transition cursor-pointer"
            >
              <ChevronLeft className="w-4 h-4" />
            </button>
            <button
              onClick={() => fetchAuditLogs(Math.min(totalPages - 1, currentPage + 1))}
              disabled={currentPage >= totalPages - 1 || isLoading}
              className="p-1.5 bg-slate-800 hover:bg-slate-700 disabled:opacity-40 text-slate-300 rounded transition cursor-pointer"
            >
              <ChevronRight className="w-4 h-4" />
            </button>
          </div>
        </div>
      </div>

      {/* Detail Drawer Modal */}
      {selectedLog && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-2xl max-w-xl w-full p-6 space-y-4 shadow-2xl animate-in fade-in zoom-in-95 duration-150 text-xs">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <div className="flex items-center gap-2">
                <Shield className="w-4 h-4 text-indigo-400" />
                <h3 className="text-sm font-bold text-white">Audit Event Details</h3>
              </div>
              <button
                onClick={() => setSelectedLog(null)}
                className="text-slate-400 hover:text-white transition"
              >
                ✕
              </button>
            </div>

            <div className="grid grid-cols-2 gap-3 font-mono text-[11px]">
              <div>
                <span className="text-slate-500 block text-[10px]">Action</span>
                <span className="font-bold text-indigo-300">{selectedLog.action}</span>
              </div>
              <div>
                <span className="text-slate-500 block text-[10px]">Result</span>
                <span className="font-bold text-emerald-400">{selectedLog.result}</span>
              </div>
              <div>
                <span className="text-slate-500 block text-[10px]">Actor Email</span>
                <span className="text-slate-200">{selectedLog.actorEmail}</span>
              </div>
              <div>
                <span className="text-slate-500 block text-[10px]">Timestamp</span>
                <span className="text-slate-200">{new Date(selectedLog.createdAt).toLocaleString()}</span>
              </div>
              <div>
                <span className="text-slate-500 block text-[10px]">Entity Type</span>
                <span className="text-slate-200">{selectedLog.entityType}</span>
              </div>
              <div>
                <span className="text-slate-500 block text-[10px]">Entity ID</span>
                <span className="text-slate-200">{selectedLog.entityId}</span>
              </div>
            </div>

            {selectedLog.beforeSummary && (
              <div>
                <span className="text-slate-400 font-bold block mb-1">State Prior to Action:</span>
                <pre className="p-2.5 bg-slate-950 rounded-lg border border-slate-800 text-slate-300 text-[11px] font-mono overflow-x-auto whitespace-pre-wrap">
                  {selectedLog.beforeSummary}
                </pre>
              </div>
            )}

            {selectedLog.afterSummary && (
              <div>
                <span className="text-slate-400 font-bold block mb-1">State After Action:</span>
                <pre className="p-2.5 bg-slate-950 rounded-lg border border-slate-800 text-emerald-300 text-[11px] font-mono overflow-x-auto whitespace-pre-wrap">
                  {selectedLog.afterSummary}
                </pre>
              </div>
            )}

            <div className="pt-3 border-t border-slate-800 flex justify-end">
              <button
                onClick={() => setSelectedLog(null)}
                className="px-4 py-1.5 bg-slate-800 hover:bg-slate-700 text-white rounded-lg text-xs font-semibold transition"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
};
