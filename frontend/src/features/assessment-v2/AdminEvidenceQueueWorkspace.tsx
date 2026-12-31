import React, { useCallback, useEffect, useState } from 'react';
import { adminPhase3Api } from './api';
import type { AdminEvidenceDto, AdminVersionSummaryDto, EvidenceAuditDto, VerificationStatus } from './types';
import { EVIDENCE_SOURCE_META, formatProficiency, VERIFICATION_STATUS_META } from './helpers';
import { AlertCircle, CheckCircle2, ExternalLink, History, Loader2, RefreshCw } from 'lucide-react';

export const AdminEvidenceQueueWorkspace: React.FC = () => {
  const [versions, setVersions] = useState<AdminVersionSummaryDto[]>([]);
  const [queue, setQueue] = useState<AdminEvidenceDto[]>([]);
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const [selectedId, setSelectedId] = useState<string | null>(null);
  const [audit, setAudit] = useState<EvidenceAuditDto[]>([]);
  const [decisionStatus, setDecisionStatus] = useState<VerificationStatus>('VERIFIED');
  const [rationale, setRationale] = useState('');
  const [submitting, setSubmitting] = useState(false);

  const loadAll = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const [verList, evPage] = await Promise.all([
        adminPhase3Api.listVersions(),
        adminPhase3Api.listEvidence({
          verificationStatus: statusFilter ? (statusFilter as VerificationStatus) : undefined,
          page: 0,
          size: 50,
        }),
      ]);
      setVersions(verList);
      setQueue(evPage.content ?? []);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load evidence verification queue.');
    } finally {
      setLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    loadAll();
  }, [loadAll]);

  const openInspect = async (item: AdminEvidenceDto) => {
    setSelectedId(item.id);
    setDecisionStatus(item.verificationStatus === 'VERIFIED' ? 'PARTIALLY_VERIFIED' : 'VERIFIED');
    setRationale('');
    try {
      const history = await adminPhase3Api.getAudit(item.id);
      setAudit(history);
    } catch {
      setAudit([]);
    }
  };

  const handleVerify = async (id: string) => {
    if (!rationale.trim()) {
      setError('A reviewer rationale is required before updating verification status.');
      return;
    }
    setSubmitting(true);
    setError(null);
    try {
      await adminPhase3Api.verify(id, decisionStatus, rationale.trim());
      setRationale('');
      setSelectedId(null);
      await loadAll();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Verification update failed.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6" data-testid="admin-evidence-workspace">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div>
          <h2 className="text-lg font-bold text-white">Discovery Versions &amp; Evidence Verification</h2>
          <p className="text-xs text-slate-400">
            Read-only inspection of progressive assessment versions and manual verification queue for student skill evidence.
          </p>
        </div>
        <button
          type="button"
          onClick={loadAll}
          className="inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 border border-slate-700 text-xs font-semibold text-slate-200 cursor-pointer"
        >
          <RefreshCw className="w-3.5 h-3.5" /> Refresh
        </button>
      </div>

      {error && (
        <div role="alert" className="p-3 rounded-xl bg-rose-950/60 border border-rose-800 text-rose-200 text-xs flex items-center gap-2">
          <AlertCircle className="w-4 h-4 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* Read-only Assessment Versions */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-4 space-y-3">
        <h3 className="text-xs font-bold text-slate-300 uppercase tracking-wider">Progressive Assessment Versions</h3>
        {versions.length === 0 ? (
          <p className="text-xs text-slate-500">No assessment versions found.</p>
        ) : (
          <div className="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {versions.map(v => (
              <div key={v.id} className="p-3 rounded-xl bg-slate-950 border border-slate-800 space-y-1 text-xs">
                <div className="flex items-center justify-between gap-2">
                  <span className="font-bold text-white">{v.versionCode}</span>
                  <span className="px-2 py-0.5 rounded-full text-[10px] font-semibold bg-emerald-950 text-emerald-300 border border-emerald-800">
                    {v.status}
                  </span>
                </div>
                <p className="text-slate-300">{v.title}</p>
                <p className="text-slate-500">{v.itemCount} items · Exploratory</p>
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Filter & Queue */}
      <div className="bg-slate-900 border border-slate-800 rounded-2xl p-4 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <h3 className="text-xs font-bold text-slate-300 uppercase tracking-wider">Student Evidence Verification Queue</h3>
          <select
            value={statusFilter}
            onChange={e => setStatusFilter(e.target.value)}
            data-testid="admin-evidence-status-filter"
            className="rounded-lg bg-slate-950 border border-slate-700 text-xs text-slate-200 px-3 py-1.5"
          >
            <option value="">All Statuses</option>
            <option value="UNVERIFIED">Unverified</option>
            <option value="PARTIALLY_VERIFIED">Partially Verified</option>
            <option value="VERIFIED">Verified</option>
          </select>
        </div>

        {loading ? (
          <div className="py-10 flex justify-center">
            <Loader2 className="w-5 h-5 animate-spin text-indigo-400" />
          </div>
        ) : queue.length === 0 ? (
          <p className="text-xs text-slate-500 py-6 text-center">No student evidence records match this filter.</p>
        ) : (
          <div className="space-y-3">
            {queue.map(item => {
              const isOpen = selectedId === item.id;
              return (
                <div key={item.id} className="p-4 rounded-xl bg-slate-950 border border-slate-800 space-y-3" data-testid={`admin-evidence-row-${item.id}`}>
                  <div className="flex flex-wrap items-start justify-between gap-3">
                    <div className="space-y-1 text-xs">
                      <p className="font-bold text-white">
                        {item.title} <span className="text-slate-400 font-normal">· {item.skillName}</span>
                      </p>
                      <p className="text-slate-400">
                        Student: {item.studentName} ({item.studentEmail})
                      </p>
                      <div className="flex flex-wrap items-center gap-2 pt-1 text-[11px]">
                        <span className="px-2 py-0.5 rounded-full bg-slate-800 text-slate-200">
                          Proficiency: {formatProficiency(item.proficiencyLevel)}
                        </span>
                        <span className="px-2 py-0.5 rounded-full bg-slate-800 text-slate-200">
                          Source: {EVIDENCE_SOURCE_META[item.evidenceSource].label}
                        </span>
                        <span className="px-2 py-0.5 rounded-full bg-indigo-950 text-indigo-300 border border-indigo-800">
                          Status: {VERIFICATION_STATUS_META[item.verificationStatus].label}
                        </span>
                        {item.artifactUrl && (
                          <a href={item.artifactUrl} target="_blank" rel="noopener noreferrer" className="inline-flex items-center gap-1 text-indigo-400 hover:underline">
                            Link <ExternalLink className="w-3 h-3" />
                          </a>
                        )}
                      </div>
                    </div>
                    <button
                      type="button"
                      onClick={() => (isOpen ? setSelectedId(null) : openInspect(item))}
                      className="px-3 py-1.5 rounded-lg bg-indigo-600 hover:bg-indigo-500 text-white text-xs font-semibold cursor-pointer"
                    >
                      {isOpen ? 'Close' : 'Review'}
                    </button>
                  </div>

                  {isOpen && (
                    <div className="pt-3 border-t border-slate-800 space-y-3">
                      <div className="grid sm:grid-cols-3 gap-3 text-xs">
                        <label className="space-y-1">
                          <span className="text-slate-400 font-semibold">New Status</span>
                          <select
                            value={decisionStatus}
                            onChange={e => setDecisionStatus(e.target.value as VerificationStatus)}
                            data-testid="admin-verify-status-select"
                            className="w-full rounded-lg bg-slate-900 border border-slate-700 text-slate-200 px-2.5 py-2"
                          >
                            <option value="VERIFIED">VERIFIED</option>
                            <option value="PARTIALLY_VERIFIED">PARTIALLY_VERIFIED</option>
                            <option value="UNVERIFIED">UNVERIFIED</option>
                          </select>
                        </label>
                        <label className="space-y-1 sm:col-span-2">
                          <span className="text-slate-400 font-semibold">Reviewer Rationale *</span>
                          <input
                            type="text"
                            value={rationale}
                            onChange={e => setRationale(e.target.value)}
                            placeholder="Explain why this evidence was verified or left unverified..."
                            data-testid="admin-verify-rationale-input"
                            className="w-full rounded-lg bg-slate-900 border border-slate-700 text-slate-200 px-3 py-2"
                          />
                        </label>
                      </div>

                      <button
                        type="button"
                        disabled={submitting || !rationale.trim()}
                        onClick={() => handleVerify(item.id)}
                        data-testid="admin-verify-submit-btn"
                        className="inline-flex items-center gap-1.5 px-4 py-2 rounded-lg bg-emerald-600 hover:bg-emerald-500 disabled:bg-slate-700 text-white text-xs font-semibold cursor-pointer"
                      >
                        <CheckCircle2 className="w-3.5 h-3.5" /> Save Verification Decision
                      </button>

                      {audit.length > 0 && (
                        <div className="pt-2 space-y-1.5">
                          <p className="text-[11px] font-semibold text-slate-400 flex items-center gap-1">
                            <History className="w-3 h-3" /> Audit History
                          </p>
                          <div className="space-y-1 text-[11px] text-slate-400">
                            {audit.map(a => (
                              <div key={a.id} className="bg-slate-900/70 rounded px-2.5 py-1.5">
                                <span className="font-semibold text-slate-200">{a.actionType}</span> · {a.previousStatus ?? '—'} → {a.newStatus ?? '—'}
                                {a.rationale && ` · "${a.rationale}"`}
                              </div>
                            ))}
                          </div>
                        </div>
                      )}
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};
