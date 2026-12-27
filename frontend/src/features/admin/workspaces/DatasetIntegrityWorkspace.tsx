import React, { useEffect } from 'react';
import { 
  ShieldCheck, 
  RefreshCw, 
  AlertTriangle, 
  CheckCircle2, 
  XCircle, 
  Layers, 
  Briefcase, 
  BookOpen, 
  HelpCircle, 
  GitFork, 
  Compass, 
  GraduationCap, 
  Repeat
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';

interface DatasetIntegrityWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const DatasetIntegrityWorkspace: React.FC<DatasetIntegrityWorkspaceProps> = ({ adminCenter }) => {
  const { integrityReport, isValidatingIntegrity, runIntegrityChecks, systemHealth, metricsSummary } = adminCenter;

  useEffect(() => {
    if (!integrityReport) {
      runIntegrityChecks();
    }
  }, [integrityReport, runIntegrityChecks]);

  const getStatusIcon = (status: string) => {
    switch (status) {
      case 'PASS':
        return <CheckCircle2 className="w-4 h-4 text-emerald-400" />;
      case 'WARNING':
        return <AlertTriangle className="w-4 h-4 text-amber-400" />;
      default:
        return <XCircle className="w-4 h-4 text-rose-400" />;
    }
  };

  const getStatusBadge = (status: string) => {
    switch (status) {
      case 'PASS':
        return 'bg-emerald-950/60 text-emerald-300 border-emerald-800';
      case 'WARNING':
        return 'bg-amber-950/60 text-amber-300 border-amber-800';
      default:
        return 'bg-rose-950/60 text-rose-300 border-rose-800';
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <ShieldCheck className="w-5 h-5 text-emerald-400" />
              Live Dataset Governance & Integrity Center
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
              {systemHealth?.activeDatasetVersion || 'Active'}
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Real-time validation engine verifying master data consistency, DAG acyclicity, essential competencies, and questionnaire signals.
          </p>
        </div>

        <button
          onClick={() => runIntegrityChecks()}
          disabled={isValidatingIntegrity}
          className="inline-flex items-center gap-2 px-4 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 rounded-lg shadow-sm transition shrink-0"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isValidatingIntegrity ? 'animate-spin' : ''}`} />
          Run Full Integrity Audit
        </button>
      </div>

      {/* High-Level Score & Status Banner */}
      <div className="grid grid-cols-1 md:grid-cols-4 gap-4">
        <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 flex items-center gap-4">
          <div className={`w-12 h-12 rounded-xl flex items-center justify-center font-bold text-lg font-mono border ${
            (integrityReport?.integrityScore || 100) >= 95
              ? 'bg-emerald-950/60 text-emerald-300 border-emerald-800'
              : (integrityReport?.integrityScore || 100) >= 80
              ? 'bg-amber-950/60 text-amber-300 border-amber-800'
              : 'bg-rose-950/60 text-rose-300 border-rose-800'
          }`}>
            {integrityReport?.integrityScore ?? 100}%
          </div>
          <div>
            <div className="text-xs text-slate-400">Integrity Health</div>
            <div className="text-sm font-bold text-white">{integrityReport?.overallStatus || 'HEALTHY'}</div>
          </div>
        </div>

        <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 flex items-center gap-3">
          <div className="w-10 h-10 rounded-lg bg-indigo-950/60 border border-indigo-800 flex items-center justify-center text-indigo-400">
            <Briefcase className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs text-slate-400">Careers Governed</div>
            <div className="text-base font-bold text-white font-mono">
              {metricsSummary?.activeCareers ?? systemHealth?.masterDataCounts?.careers ?? 0}
            </div>
          </div>
        </div>

        <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 flex items-center gap-3">
          <div className="w-10 h-10 rounded-lg bg-emerald-950/60 border border-emerald-800 flex items-center justify-center text-emerald-400">
            <Layers className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs text-slate-400">Skills Catalog</div>
            <div className="text-base font-bold text-white font-mono">
              {metricsSummary?.activeSkills ?? systemHealth?.masterDataCounts?.skills ?? 0}
            </div>
          </div>
        </div>

        <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 flex items-center gap-3">
          <div className="w-10 h-10 rounded-lg bg-cyan-950/60 border border-cyan-800 flex items-center justify-center text-cyan-400">
            <BookOpen className="w-5 h-5" />
          </div>
          <div>
            <div className="text-xs text-slate-400">Learning Materials</div>
            <div className="text-base font-bold text-white font-mono">
              {metricsSummary?.activeResources ?? systemHealth?.masterDataCounts?.resources ?? 0}
            </div>
          </div>
        </div>
      </div>

      {/* Detailed Integrity Checks Breakdown */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
        <div className="p-4 bg-slate-950/80 border-b border-slate-800 flex items-center justify-between">
          <h3 className="font-bold text-white text-sm">Automated Governance Checklist</h3>
          <span className="text-xs text-slate-400 font-mono">
            Last Executed: {integrityReport?.evaluatedAt ? new Date(integrityReport.evaluatedAt).toLocaleTimeString() : 'Pending'}
          </span>
        </div>

        <div className="divide-y divide-slate-800/80">
          {integrityReport?.checks?.map((chk, idx) => (
            <div key={idx} className="p-4 hover:bg-slate-850/50 transition text-xs space-y-2">
              <div className="flex items-center justify-between">
                <div className="flex items-center gap-2.5">
                  {getStatusIcon(chk.status)}
                  <span className="font-bold text-white text-sm">{chk.checkName}</span>
                </div>
                <span className={`px-2 py-0.5 rounded text-[10px] font-semibold border ${getStatusBadge(chk.status)}`}>
                  {chk.status}
                </span>
              </div>

              <p className="text-slate-300 text-xs">{chk.message}</p>

              {chk.details && chk.details.length > 0 && (
                <div className="mt-2 p-2.5 bg-slate-950/60 rounded border border-slate-800/80 space-y-1">
                  {chk.details.map((d, dIdx) => (
                    <div key={dIdx} className="text-[11px] text-slate-400 font-mono flex items-center gap-1.5">
                      <span className="text-indigo-400">&bull;</span>
                      {d}
                    </div>
                  ))}
                </div>
              )}
            </div>
          ))}

          {(!integrityReport?.checks || integrityReport.checks.length === 0) && (
            <div className="py-12 text-center text-slate-500 text-xs">
              Press &ldquo;Run Full Integrity Audit&rdquo; to execute dataset validation rules.
            </div>
          )}
        </div>
      </div>
    </div>
  );
};
