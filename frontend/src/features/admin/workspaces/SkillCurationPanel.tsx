import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { CheckCircle2, XCircle, RefreshCw, Shield, Layers, AlertTriangle } from 'lucide-react';
import { marketApi } from '../../../api/market.api';

const LEVEL_LABELS: Record<number, string> = {
  1: '1 — Awareness (recognizes core terminology)',
  2: '2 — Foundational (guided basic exercises)',
  3: '3 — Working / Applied (routine independent tasks)',
  4: '4 — Proficient (non-trivial project design/debugging)',
  5: '5 — Specialist (architecture/production optimization)',
};

const statusBadge = (status: string) => {
  if (status === 'APPROVED') {
    return 'bg-emerald-950/80 text-emerald-300 border-emerald-700/70';
  }
  if (status === 'REJECTED') {
    return 'bg-rose-950/80 text-rose-300 border-rose-700/70';
  }
  return 'bg-amber-950/80 text-amber-300 border-amber-700/70';
};

type SkillProposal = Awaited<ReturnType<typeof marketApi.getCurationSkillProposals>>[number];
type RequirementProposal = Awaited<ReturnType<typeof marketApi.getCurationRequirementProposals>>[number];

export const SkillCurationPanel: React.FC = () => {
  const [skillProposals, setSkillProposals] = useState<SkillProposal[]>([]);
  const [reqProposals, setReqProposals] = useState<RequirementProposal[]>([]);
  const [statusFilter, setStatusFilter] = useState<string>('');
  const [isLoading, setIsLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [editingLevels, setEditingLevels] = useState<Record<string, number>>({});
  const [editingEssential, setEditingEssential] = useState<Record<string, boolean>>({});
  const [reviewNotes, setReviewNotes] = useState<Record<string, string>>({});

  const loadProposals = useCallback(async () => {
    try {
      setIsLoading(true);
      setError(null);
      const [skills, reqs] = await Promise.all([
        marketApi.getCurationSkillProposals(statusFilter || undefined),
        marketApi.getCurationRequirementProposals(statusFilter || undefined),
      ]);
      setSkillProposals(skills);
      setReqProposals(reqs);
    } catch (err: any) {
      setError(err?.message || 'Failed to load skill curation proposals.');
    } finally {
      setIsLoading(false);
    }
  }, [statusFilter]);

  useEffect(() => {
    loadProposals();
  }, [loadProposals]);

  const groupedByCareer = useMemo(() => {
    const map: Record<string, RequirementProposal[]> = {};
    for (const r of reqProposals) {
      if (!map[r.careerId]) map[r.careerId] = [];
      map[r.careerId].push(r);
    }
    return Object.entries(map).sort(([a], [b]) => a.localeCompare(b));
  }, [reqProposals]);

  const handleReviewSkill = async (item: SkillProposal, action: 'APPROVE' | 'REJECT') => {
    if (!window.confirm(`${action === 'APPROVE' ? 'Approve' : 'Reject'} canonical skill proposal "${item.name}" (${item.proposedSkillId})?\n\nApproving this skill does NOT automatically approve any career-skill requirement using it.`)) {
      return;
    }
    try {
      setError(null);
      await marketApi.reviewCurationSkillProposal(item.id, action, reviewNotes[item.id]?.trim() || undefined);
      setNotice(`Skill proposal "${item.proposedSkillId}" marked as ${action === 'APPROVE' ? 'APPROVED' : 'REJECTED'}.`);
      await loadProposals();
    } catch (err: any) {
      setError(err?.message || 'Failed to review skill proposal.');
    }
  };

  const handleReviewRequirement = async (item: RequirementProposal, action: 'APPROVE' | 'REJECT') => {
    const nextLevel = editingLevels[item.id] ?? item.proposedRequiredLevel;
    const nextEssential = editingEssential[item.id] ?? item.proposedIsEssential;
    if (!window.confirm(`${action === 'APPROVE' ? 'Approve' : 'Reject'} requirement "${item.skillId}" for "${item.careerId}" at Level ${nextLevel} (${nextEssential ? 'Essential' : 'Optional'})?\n\nPending and rejected proposals never affect student readiness calculations.`)) {
      return;
    }
    try {
      setError(null);
      await marketApi.reviewCurationRequirementProposal(item.id, {
        action,
        editedLevel: nextLevel,
        editedIsEssential: nextEssential,
        note: reviewNotes[item.id]?.trim() || undefined,
      });
      setNotice(`Requirement "${item.careerId} -> ${item.skillId}" marked as ${action === 'APPROVE' ? 'APPROVED' : 'REJECTED'}.`);
      await loadProposals();
    } catch (err: any) {
      setError(err?.message || 'Failed to review requirement proposal.');
    }
  };

  return (
    <div className="space-y-6" data-testid="skill-curation-panel">
      {/* Safeguard banner */}
      <div className="bg-indigo-950/40 border border-indigo-700/60 rounded-xl p-4 text-xs text-indigo-100 space-y-1.5">
        <div className="font-bold text-indigo-300 flex items-center gap-2">
          <Shield className="w-4 h-4" />
          Independent Skill &amp; Requirement Review Safeguards (No Bulk Approval)
        </div>
        <ul className="list-disc list-inside text-slate-300 space-y-0.5">
          <li>Approving a <strong>canonical skill proposal</strong> does <strong>not</strong> approve any career requirement using that skill.</li>
          <li>Pending and rejected proposals <strong>never</strong> affect student Readiness evaluations or authoritative catalogue data until explicitly promoted.</li>
        </ul>
      </div>

      {/* Filter & refresh */}
      <div className="flex flex-wrap items-center justify-between gap-3">
        <div className="flex items-center gap-2 text-xs">
          <span className="text-slate-400 font-semibold">Status:</span>
          {['', 'PENDING_REVIEW', 'APPROVED', 'REJECTED'].map(st => (
            <button
              key={st || 'ALL'}
              type="button"
              onClick={() => setStatusFilter(st)}
              className={`px-2.5 py-1 rounded-lg border font-semibold cursor-pointer ${
                statusFilter === st
                  ? 'bg-indigo-600 text-white border-indigo-500'
                  : 'bg-slate-900 text-slate-300 border-slate-700 hover:bg-slate-800'
              }`}
            >
              {st ? st.replace('_', ' ') : 'All'}
            </button>
          ))}
        </div>
        <button
          type="button"
          onClick={loadProposals}
          disabled={isLoading}
          className="flex items-center gap-1.5 px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg text-xs font-semibold border border-slate-700 cursor-pointer"
        >
          <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
          Refresh
        </button>
      </div>

      {notice && (
        <div className="p-3 rounded-lg bg-emerald-950/60 border border-emerald-700/70 text-emerald-200 text-xs flex justify-between">
          <span>{notice}</span>
          <button type="button" onClick={() => setNotice(null)} className="opacity-75 hover:opacity-100 cursor-pointer">Dismiss</button>
        </div>
      )}
      {error && (
        <div className="p-3 rounded-lg bg-rose-950/60 border border-rose-700/70 text-rose-200 text-xs flex justify-between items-center gap-2">
          <span className="flex items-center gap-1.5"><AlertTriangle className="w-3.5 h-3.5" />{error}</span>
          <button type="button" onClick={() => setError(null)} className="opacity-75 hover:opacity-100 cursor-pointer">Dismiss</button>
        </div>
      )}

      {/* Section 1: Skill Proposals */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
        <div className="flex items-center justify-between">
          <h3 className="text-sm font-bold text-white flex items-center gap-2">
            <Layers className="w-4 h-4 text-indigo-400" />
            New Canonical Skill Proposals ({skillProposals.length})
          </h3>
        </div>

        {skillProposals.length === 0 ? (
          <div className="text-xs text-slate-400 bg-slate-950 border border-slate-800 rounded-lg p-4">
            No canonical skill proposals in this filter state.
          </div>
        ) : (
          <div className="space-y-3">
            {skillProposals.map(sp => (
              <div key={sp.id} data-testid={`skill-proposal-${sp.proposedSkillId}`} className="bg-slate-950 border border-slate-800 rounded-xl p-4 space-y-2.5 text-xs">
                <div className="flex flex-wrap items-start justify-between gap-2">
                  <div>
                    <div className="font-bold text-white text-sm">{sp.name}</div>
                    <div className="font-mono text-[11px] text-slate-400">
                      {sp.proposedSkillId} · Category: {sp.categoryId} · {sp.sourceProvider} {sp.sourceVersion}
                    </div>
                  </div>
                  <span className={`px-2 py-0.5 rounded-full border text-[10px] font-bold uppercase ${statusBadge(sp.reviewStatus)}`}>
                    {sp.reviewStatus}
                  </span>
                </div>
                <p className="text-slate-300">{sp.definition}</p>
                {sp.relatedSkillIdsJson && (
                  <p className="text-[11px] text-slate-400">Related existing skills: <span className="font-mono text-slate-300">{sp.relatedSkillIdsJson}</span></p>
                )}
                {sp.evidenceJson && (
                  <p className="text-[11px] text-slate-400">Evidence: <span className="font-mono text-slate-300">{sp.evidenceJson}</span></p>
                )}
                {sp.rationale && (
                  <p className="text-[11px] text-slate-400">Rationale: <span className="text-slate-200">{sp.rationale}</span></p>
                )}
                {(sp.reviewedBy || sp.reviewedAt) && (
                  <p className="text-[11px] text-slate-500">
                    Reviewed by <strong>{sp.reviewedBy ?? '—'}</strong>{sp.reviewedAt ? ` at ${sp.reviewedAt}` : ''}
                    {sp.reviewNote ? ` · "${sp.reviewNote}"` : ''}
                  </p>
                )}
                {sp.reviewStatus === 'PENDING_REVIEW' && (
                  <div className="flex flex-wrap items-center gap-2 pt-1">
                    <input
                      type="text"
                      placeholder="Optional review note..."
                      value={reviewNotes[sp.id] ?? ''}
                      onChange={e => setReviewNotes(prev => ({ ...prev, [sp.id]: e.target.value }))}
                      className="flex-1 min-w-[180px] bg-slate-900 border border-slate-700 rounded-lg px-2.5 py-1.5 text-xs text-white"
                    />
                    <button
                      type="button"
                      onClick={() => handleReviewSkill(sp, 'APPROVE')}
                      className="flex items-center gap-1 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg font-bold cursor-pointer"
                    >
                      <CheckCircle2 className="w-3.5 h-3.5" /> Approve
                    </button>
                    <button
                      type="button"
                      onClick={() => handleReviewSkill(sp, 'REJECT')}
                      className="flex items-center gap-1 px-3 py-1.5 bg-rose-600 hover:bg-rose-500 text-white rounded-lg font-bold cursor-pointer"
                    >
                      <XCircle className="w-3.5 h-3.5" /> Reject
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </div>

      {/* Section 2: Career-Skill Requirement Proposals */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
        <h3 className="text-sm font-bold text-white">
          Career-to-Skill Requirement Proposals ({reqProposals.length})
        </h3>
        <p className="text-[11px] text-slate-400">
          Proficiency guide: 1 Awareness · 2 Foundational · 3 Working/Applied · 4 Proficient · 5 Specialist
        </p>

        {groupedByCareer.length === 0 ? (
          <div className="text-xs text-slate-400 bg-slate-950 border border-slate-800 rounded-lg p-4">
            No career-skill requirement proposals in this filter state.
          </div>
        ) : (
          <div className="space-y-4">
            {groupedByCareer.map(([careerId, items]) => (
              <div key={careerId} className="bg-slate-950 border border-slate-800 rounded-xl p-4 space-y-3">
                <div className="font-bold text-indigo-300 font-mono text-xs">{careerId} ({items.length})</div>
                <div className="space-y-2.5">
                  {items.map(r => {
                    const levelVal = editingLevels[r.id] ?? r.proposedRequiredLevel;
                    const essVal = editingEssential[r.id] ?? r.proposedIsEssential;
                    return (
                      <div key={r.id} data-testid={`req-proposal-${r.careerId}-${r.skillId}`} className="bg-slate-900 border border-slate-800 rounded-lg p-3 space-y-2 text-xs">
                        <div className="flex flex-wrap items-center justify-between gap-2">
                          <div>
                            <span className="font-mono font-bold text-white">{r.skillId}</span>{' '}
                            {r.isNewSkillProposal && (
                              <span className="text-[10px] px-1.5 py-0.5 rounded bg-indigo-950 border border-indigo-700 text-indigo-300">NEW SKILL</span>
                            )}
                            <span className="text-[11px] text-slate-400 ml-2">{r.sourceProvider} {r.sourceVersion}</span>
                          </div>
                          <span className={`px-2 py-0.5 rounded-full border text-[10px] font-bold uppercase ${statusBadge(r.reviewStatus)}`}>
                            {r.reviewStatus}
                          </span>
                        </div>

                        <div className="text-[11px] text-slate-300">
                          {LEVEL_LABELS[levelVal] ?? `Level ${levelVal}`} · <strong>{essVal ? 'Essential' : 'Optional'}</strong>
                        </div>
                        {r.evidenceJson && <p className="text-[11px] text-slate-400">Evidence: <span className="font-mono">{r.evidenceJson}</span></p>}
                        {r.rationale && <p className="text-[11px] text-slate-400">Rationale: <span className="text-slate-200">{r.rationale}</span></p>}
                        {(r.reviewedBy || r.reviewedAt) && (
                          <p className="text-[11px] text-slate-500">
                            Reviewed by <strong>{r.reviewedBy ?? '—'}</strong>{r.reviewedAt ? ` at ${r.reviewedAt}` : ''}
                            {r.reviewNote ? ` · "${r.reviewNote}"` : ''}
                          </p>
                        )}

                        {r.reviewStatus === 'PENDING_REVIEW' && (
                          <div className="flex flex-wrap items-center gap-2 pt-1">
                            <select
                              value={levelVal}
                              onChange={e => setEditingLevels(prev => ({ ...prev, [r.id]: Number(e.target.value) }))}
                              className="bg-slate-950 border border-slate-700 rounded px-2 py-1 text-xs text-white"
                              aria-label="Required proficiency level"
                            >
                              {[1, 2, 3, 4, 5].map(l => <option key={l} value={l}>Level {l}</option>)}
                            </select>
                            <label className="flex items-center gap-1 text-[11px] text-slate-300 cursor-pointer">
                              <input
                                type="checkbox"
                                checked={essVal}
                                onChange={e => setEditingEssential(prev => ({ ...prev, [r.id]: e.target.checked }))}
                              />
                              Essential
                            </label>
                            <input
                              type="text"
                              placeholder="Optional note..."
                              value={reviewNotes[r.id] ?? ''}
                              onChange={e => setReviewNotes(prev => ({ ...prev, [r.id]: e.target.value }))}
                              className="flex-1 min-w-[140px] bg-slate-950 border border-slate-700 rounded px-2 py-1 text-xs text-white"
                            />
                            <button
                              type="button"
                              onClick={() => handleReviewRequirement(r, 'APPROVE')}
                              className="flex items-center gap-1 px-2.5 py-1 bg-emerald-600 hover:bg-emerald-500 text-white rounded font-bold cursor-pointer"
                            >
                              <CheckCircle2 className="w-3.5 h-3.5" /> Approve
                            </button>
                            <button
                              type="button"
                              onClick={() => handleReviewRequirement(r, 'REJECT')}
                              className="flex items-center gap-1 px-2.5 py-1 bg-rose-600 hover:bg-rose-500 text-white rounded font-bold cursor-pointer"
                            >
                              <XCircle className="w-3.5 h-3.5" /> Reject
                            </button>
                          </div>
                        )}
                      </div>
                    );
                  })}
                </div>
              </div>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};
