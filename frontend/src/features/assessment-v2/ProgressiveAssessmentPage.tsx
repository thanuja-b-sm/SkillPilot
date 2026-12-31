import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { useApp } from '../../context/AppContext';
import { assessmentV2Api } from './api';
import type { InterestProfileDto, SessionDetailDto, SessionSummaryDto, VersionStatusDto } from './types';
import { formatInterestScore, RIASEC_LABELS, WORK_VALUE_LABELS } from './helpers';
import {
  AlertCircle,
  ArrowLeft,
  ArrowRight,
  CheckCircle2,
  ClipboardCheck,
  Compass,
  Info,
  Loader2,
  RefreshCw,
  ShieldCheck,
  Sparkles,
} from 'lucide-react';

type ViewMode = 'loading' | 'consent' | 'session' | 'invite-l2' | 'profile';

export const ProgressiveAssessmentPage: React.FC = () => {
  const { userRole, navigateTo, showToast } = useApp();

  const [mode, setMode] = useState<ViewMode>('loading');
  const [error, setError] = useState<string | null>(null);
  const [version, setVersion] = useState<VersionStatusDto | null>(null);
  const [consentChecked, setConsentChecked] = useState(false);
  const [submittingConsent, setSubmittingConsent] = useState(false);

  const [sessions, setSessions] = useState<SessionSummaryDto[]>([]);
  const [activeSession, setActiveSession] = useState<SessionDetailDto | null>(null);
  const [currentIdx, setCurrentIdx] = useState(0);
  const [responses, setResponses] = useState<Record<string, string>>({});
  const [savingItemId, setSavingItemId] = useState<string | null>(null);
  const [completing, setCompleting] = useState(false);
  const [startingL2, setStartingL2] = useState(false);
  const advanceTimerRef = useRef<number | null>(null);

  const clearAdvanceTimer = useCallback(() => {
    if (advanceTimerRef.current !== null) {
      window.clearTimeout(advanceTimerRef.current);
      advanceTimerRef.current = null;
    }
  }, []);

  useEffect(() => () => clearAdvanceTimer(), [clearAdvanceTimer]);

  const [profile, setProfile] = useState<InterestProfileDto | null>(null);

  const loadInitialState = useCallback(async () => {
    if (userRole === 'guest') {
      setMode('consent');
      return;
    }
    setMode('loading');
    setError(null);
    try {
      const [ver, sessList] = await Promise.all([
        assessmentV2Api.getCurrentVersion(),
        assessmentV2Api.listSessions(),
      ]);
      setVersion(ver);
      setSessions(sessList);

      if (!ver.hasConsented) {
        setMode('consent');
        return;
      }

      const inProgress = sessList.find(s => s.status === 'IN_PROGRESS');
      if (inProgress) {
        const detail = await assessmentV2Api.getSession(inProgress.sessionId);
        setActiveSession(detail);
        setResponses(detail.responses || {});
        const firstUnanswered = detail.items.findIndex(i => !detail.responses?.[i.itemId]);
        setCurrentIdx(firstUnanswered >= 0 ? firstUnanswered : 0);
        setMode('session');
        return;
      }

      try {
        const currentProf = await assessmentV2Api.getCurrentProfile();
        setProfile(currentProf);
        setMode('profile');
      } catch {
        setMode('consent');
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not load discovery assessment.');
      setMode('consent');
    }
  }, [userRole]);

  useEffect(() => {
    loadInitialState();
  }, [loadInitialState]);

  const handleConsentAndStart = async () => {
    if (userRole === 'guest') {
      navigateTo('login');
      return;
    }
    if (!version?.hasConsented && !consentChecked) {
      showToast('Please review and accept the exploratory assessment notice before starting.', 'warning');
      return;
    }
    setSubmittingConsent(true);
    setError(null);
    try {
      if (!version?.hasConsented) {
        await assessmentV2Api.recordConsent();
      }
      const key = `l1-${Date.now()}`;
      const detail = await assessmentV2Api.startOrResumeSession('LEVEL_1', null, key);
      setActiveSession(detail);
      setResponses(detail.responses || {});
      const firstUnanswered = detail.items.findIndex(i => !detail.responses?.[i.itemId]);
      setCurrentIdx(firstUnanswered >= 0 ? firstUnanswered : 0);
      setMode('session');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to start discovery session.');
    } finally {
      setSubmittingConsent(false);
    }
  };

  const handleSelectOption = async (itemId: string, optionId: string) => {
    if (!activeSession) return;
    clearAdvanceTimer();
    const indexAtClick = currentIdx;
    const isLastItem = indexAtClick >= activeSession.items.length - 1;
    setSavingItemId(itemId);
    setError(null);
    setResponses(prev => ({ ...prev, [itemId]: optionId }));
    try {
      const saved = await assessmentV2Api.saveResponse(activeSession.sessionId, itemId, optionId);
      setActiveSession(prev =>
        prev
          ? {
              ...prev,
              answeredCount: saved.answeredCount,
              totalAssignedCount: saved.totalAssignedCount,
            }
          : prev
      );
      // Automatically advance after a short visual confirmation, NEVER auto-submitting the final question
      if (!isLastItem) {
        advanceTimerRef.current = window.setTimeout(() => {
          setCurrentIdx(prev => (prev === indexAtClick ? Math.min(activeSession.items.length - 1, prev + 1) : prev));
          advanceTimerRef.current = null;
        }, 420);
      }
    } catch (err) {
      setError(err instanceof Error ? err.message : 'We could not save that answer. You can try again or move forward manually.');
    } finally {
      setSavingItemId(null);
    }
  };

  const handleCompleteSession = async () => {
    if (!activeSession) return;
    setCompleting(true);
    setError(null);
    try {
      const res = await assessmentV2Api.completeSession(activeSession.sessionId);
      setProfile(res.profile);
      setActiveSession(null);
      const updatedList = await assessmentV2Api.listSessions();
      setSessions(updatedList);
      if (res.session.level === 'LEVEL_1' && res.profile.level2Recommendation?.recommended) {
        setMode('invite-l2');
      } else {
        setMode('profile');
      }
      showToast('Your exploratory interest profile has been saved.', 'success');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not complete session.');
    } finally {
      setCompleting(false);
    }
  };

  const handleStartLevel2 = async () => {
    if (!profile) return;
    setStartingL2(true);
    setError(null);
    try {
      const detail = await assessmentV2Api.startOrResumeSession('LEVEL_2', profile.sessionId, `l2-${profile.sessionId}`);
      setActiveSession(detail);
      setResponses(detail.responses || {});
      setCurrentIdx(0);
      setMode('session');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not start optional follow-up.');
    } finally {
      setStartingL2(false);
    }
  };

  const handleRetakeLevel1 = async () => {
    setSubmittingConsent(true);
    setError(null);
    try {
      const detail = await assessmentV2Api.startOrResumeSession('LEVEL_1', null, `l1-retake-${Date.now()}`);
      setActiveSession(detail);
      setResponses(detail.responses || {});
      setCurrentIdx(0);
      setMode('session');
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Could not start a new discovery check.');
    } finally {
      setSubmittingConsent(false);
    }
  };

  const currentItem = activeSession?.items[currentIdx];
  const answeredCount = useMemo(
    () => (activeSession ? activeSession.items.filter(i => Boolean(responses[i.itemId])).length : 0),
    [activeSession, responses]
  );

  if (userRole === 'guest') {
    return (
      <div className="max-w-2xl mx-auto py-12 px-4 text-center space-y-5">
        <div className="w-12 h-12 rounded-2xl bg-blue-50 text-blue-600 flex items-center justify-center mx-auto">
          <Compass className="w-6 h-6" />
        </div>
        <h1 className="text-2xl font-bold text-slate-900">Guided Career Discovery (Exploratory)</h1>
        <p className="text-sm text-slate-600">
          Sign in to take SkillPilot&apos;s quick 3–5 minute exploratory interest check and manage your skill evidence.
        </p>
        <button
          type="button"
          onClick={() => navigateTo('login')}
          className="px-6 py-2.5 bg-blue-600 hover:bg-blue-700 text-white rounded-xl text-sm font-semibold cursor-pointer"
        >
          Sign In to Continue
        </button>
      </div>
    );
  }

  if (mode === 'loading') {
    return (
      <div className="py-20 flex flex-col items-center justify-center gap-3 text-slate-500">
        <Loader2 className="w-6 h-6 animate-spin text-blue-600" />
        <p className="text-sm">Loading your guided discovery assessment...</p>
      </div>
    );
  }

  return (
    <div className="max-w-4xl mx-auto space-y-6 pb-12" data-testid="assessment-v2-page">
      {/* Header banner */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-3">
        <div>
          <div className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-700 bg-blue-50 border border-blue-200 px-2.5 py-0.5 rounded-full mb-2">
            <Sparkles className="w-3.5 h-3.5" /> Exploratory Discovery · {version?.versionCode ?? 'sp-discovery-v1'}
          </div>
          <h1 className="text-2xl font-bold text-slate-900">
            {mode === 'consent' && 'Discover Yourself'}
            {mode === 'session' && (activeSession?.level === 'LEVEL_2' ? 'A Few Quick Follow-Up Questions' : 'Tell Us About Your Interests')}
            {mode === 'invite-l2' && 'Want to Fine-Tune Your Results? (Optional)'}
            {mode === 'profile' && 'Your Interests Summary'}
          </h1>
        </div>
        <button
          type="button"
          onClick={() => navigateTo('evidence')}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-xs font-semibold text-slate-700 cursor-pointer self-start"
          data-testid="goto-evidence-btn"
        >
          <ClipboardCheck className="w-4 h-4 text-blue-600" />
          Manage Your Skills
        </button>
      </div>

      {error && (
        <div role="alert" className="p-3.5 rounded-xl bg-rose-50 border border-rose-200 text-rose-800 text-sm flex items-start gap-2.5">
          <AlertCircle className="w-4 h-4 mt-0.5 shrink-0" />
          <span>{error}</span>
        </div>
      )}

      {/* CONSENT / START VIEW */}
      {mode === 'consent' && (
        <div className="bg-white border border-slate-200 rounded-2xl p-6 sm:p-8 shadow-xs space-y-6">
          <div className="grid sm:grid-cols-3 gap-4 text-xs">
            <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
              <p className="font-bold text-slate-900">Level 1: ~3–5 minutes</p>
              <p className="text-slate-600">24 short questions covering ICT interest areas and work values.</p>
            </div>
            <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
              <p className="font-bold text-slate-900">Level 2: Optional (~1–3.5 min)</p>
              <p className="text-slate-600">2–12 quick follow-ups if any top areas are tied or close together.</p>
            </div>
            <div className="p-4 rounded-xl bg-slate-50 border border-slate-100 space-y-1">
              <p className="font-bold text-slate-900">Save &amp; Resume Anytime</p>
              <p className="text-slate-600">Every answer is saved automatically as you progress.</p>
            </div>
          </div>

          <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 text-amber-900 text-xs leading-relaxed flex items-start gap-2.5">
            <Info className="w-4 h-4 mt-0.5 shrink-0 text-amber-600" />
            <div>
              <p className="font-semibold mb-1">Important Exploratory Notice</p>
              <p>
                {version?.disclaimerText ??
                  'This is an original SkillPilot exploratory interest assessment grounded in RIASEC theory. It is NOT a clinically validated psychometric instrument, does not measure ability, and does not predict career success.'}
              </p>
            </div>
          </div>

          {!version?.hasConsented && (
            <label className="flex items-start gap-3 p-4 rounded-xl border border-slate-200 bg-slate-50/70 cursor-pointer">
              <input
                type="checkbox"
                checked={consentChecked}
                onChange={e => setConsentChecked(e.target.checked)}
                className="mt-0.5 w-4 h-4 rounded border-slate-300 text-blue-600 focus:ring-blue-500"
                data-testid="assessment-consent-checkbox"
              />
              <span className="text-sm text-slate-700 leading-snug">
                I understand this exploratory assessment provides self-reflection guidance only, not a standardized psychological test or career guarantee, and I consent to SkillPilot saving my responses.
              </span>
            </label>
          )}

          <div className="flex flex-wrap items-center gap-3 pt-2">
            <button
              type="button"
              disabled={submittingConsent || (!version?.hasConsented && !consentChecked)}
              onClick={handleConsentAndStart}
              data-testid="start-level1-btn"
              className="inline-flex items-center gap-2 px-6 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:bg-slate-300 disabled:cursor-not-allowed text-white text-sm font-semibold transition cursor-pointer"
            >
              {submittingConsent ? <Loader2 className="w-4 h-4 animate-spin" /> : <ArrowRight className="w-4 h-4" />}
              {version?.hasConsented ? 'Start Level 1 Discovery' : 'I Understand & Start Level 1'}
            </button>
          </div>
        </div>
      )}

      {/* SESSION STEPPER */}
      {mode === 'session' && activeSession && currentItem && (
        <div className="bg-white border border-slate-200 rounded-2xl p-6 sm:p-8 shadow-xs space-y-6">
          <div className="space-y-2">
            <div className="flex items-center justify-between text-xs text-slate-600">
              <span>
                Question <strong>{currentIdx + 1}</strong> of <strong>{activeSession.items.length}</strong>
                {activeSession.resumedOrIdempotent && (
                  <span className="ml-2 text-blue-600 font-medium">(Resumed)</span>
                )}
              </span>
              <span data-testid="answered-progress-label">
                {answeredCount} / {activeSession.items.length} answered
              </span>
            </div>
            <div className="w-full h-2 rounded-full bg-slate-100 overflow-hidden" role="progressbar" aria-valuenow={answeredCount} aria-valuemin={0} aria-valuemax={activeSession.items.length}>
              <div
                className="h-full bg-blue-600 transition-all duration-300"
                style={{ width: `${Math.round((answeredCount / Math.max(1, activeSession.items.length)) * 100)}%` }}
              />
            </div>
          </div>

          <div className="space-y-4">
            <div className="inline-flex items-center gap-2 text-[11px] font-semibold uppercase tracking-wide text-slate-500">
              <span>
                {currentItem.constructDomain === 'WORK_VALUE'
                  ? 'Work Values'
                  : 'Interest Area'}
              </span>
              {savingItemId === currentItem.itemId && (
                <span className="inline-flex items-center gap-1 text-blue-600 normal-case">
                  <Loader2 className="w-3 h-3 animate-spin" /> Saving...
                </span>
              )}
            </div>

            <h2 className="text-lg sm:text-xl font-semibold text-slate-900 leading-snug">
              {currentItem.promptText}
            </h2>

            <div role="radiogroup" aria-label={currentItem.promptText} className="grid gap-2.5 pt-1">
              {currentItem.options.map(opt => {
                const selected = responses[currentItem.itemId] === opt.optionId;
                return (
                  <button
                    key={opt.optionId}
                    type="button"
                    role="radio"
                    aria-checked={selected}
                    onClick={() => handleSelectOption(currentItem.itemId, opt.optionId)}
                    data-testid={`option-value-${opt.numericValue}`}
                    className={`w-full text-left px-4 py-3 rounded-xl border text-sm transition flex items-center justify-between cursor-pointer ${
                      selected
                        ? 'border-blue-600 bg-blue-50 text-blue-900 font-semibold shadow-xs'
                        : 'border-slate-200 bg-white hover:border-slate-300 hover:bg-slate-50 text-slate-700'
                    }`}
                  >
                    <span>{opt.label}</span>
                    {selected && <CheckCircle2 className="w-4 h-4 text-blue-600 shrink-0" />}
                  </button>
                );
              })}
            </div>
          </div>

          <div className="flex flex-wrap items-center justify-between gap-3 pt-4 border-t border-slate-100">
            <button
              type="button"
              disabled={currentIdx === 0}
              onClick={() => {
                clearAdvanceTimer();
                setCurrentIdx(i => Math.max(0, i - 1));
              }}
              className="inline-flex items-center gap-1.5 px-4 py-2 rounded-xl border border-slate-200 text-xs font-semibold text-slate-700 hover:bg-slate-50 disabled:opacity-40 cursor-pointer"
            >
              <ArrowLeft className="w-4 h-4" /> Previous
            </button>

            <div className="flex items-center gap-2">
              {currentIdx < activeSession.items.length - 1 ? (
                <button
                  type="button"
                  onClick={() => {
                    clearAdvanceTimer();
                    setCurrentIdx(i => Math.min(activeSession.items.length - 1, i + 1));
                  }}
                  data-testid="next-item-btn"
                  className="inline-flex items-center gap-1.5 px-5 py-2 rounded-xl bg-slate-900 hover:bg-slate-800 text-white text-xs font-semibold cursor-pointer"
                >
                  Next <ArrowRight className="w-4 h-4" />
                </button>
              ) : (
                <button
                  type="button"
                  disabled={completing || answeredCount === 0}
                  onClick={handleCompleteSession}
                  data-testid="complete-session-btn"
                  className="inline-flex items-center gap-1.5 px-5 py-2 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:bg-slate-300 text-white text-xs font-semibold cursor-pointer"
                >
                  {completing ? <Loader2 className="w-4 h-4 animate-spin" /> : <CheckCircle2 className="w-4 h-4" />}
                  {activeSession.level === 'LEVEL_2' ? 'Complete Follow-Up' : 'View Exploratory Profile'}
                </button>
              )}
            </div>
          </div>

          <p className="text-[11px] text-slate-500 pt-1">
            Exploratory guidance notice: your answers help you reflect on interests; you may skip items and leave areas unassessed.
          </p>
        </div>
      )}

      {/* OPTIONAL LEVEL 2 INVITATION */}
      {mode === 'invite-l2' && profile && (
        <div className="bg-white border border-slate-200 rounded-2xl p-6 sm:p-8 shadow-xs space-y-5" data-testid="level2-invitation-card">
          <div className="flex items-start gap-3">
            <div className="w-10 h-10 rounded-xl bg-blue-50 text-blue-600 flex items-center justify-center shrink-0">
              <ShieldCheck className="w-5 h-5" />
            </div>
            <div className="space-y-1">
              <h2 className="text-lg font-bold text-slate-900">Your Level 1 profile is saved!</h2>
              <p className="text-sm text-slate-600">
                Would you like to answer <strong>{profile.level2Recommendation.suggestedItemCount}</strong> quick optional follow-up questions (~1–3.5 minutes) to clarify your profile?
              </p>
            </div>
          </div>

          {profile.level2Recommendation.reasons.length > 0 && (
            <ul className="space-y-2 bg-slate-50 border border-slate-100 rounded-xl p-4 text-xs text-slate-700 list-disc list-inside">
              {profile.level2Recommendation.reasons.map((r, i) => (
                <li key={i}>{r}</li>
              ))}
            </ul>
          )}

          <p className="text-xs text-slate-500">
            Skipping this step keeps your completed Level 1 exploratory profile as your active profile.
          </p>

          <div className="flex flex-wrap gap-3 pt-2">
            <button
              type="button"
              disabled={startingL2}
              onClick={handleStartLevel2}
              data-testid="start-level2-btn"
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-sm font-semibold cursor-pointer"
            >
              {startingL2 ? <Loader2 className="w-4 h-4 animate-spin" /> : <ArrowRight className="w-4 h-4" />}
              Start Optional Follow-Up
            </button>
            <button
              type="button"
              onClick={() => setMode('profile')}
              data-testid="skip-level2-btn"
              className="px-5 py-2.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 text-sm font-semibold cursor-pointer"
            >
              Keep Level 1 Profile for Now
            </button>
          </div>
        </div>
      )}

      {/* EXPLORATORY PROFILE VIEW */}
      {mode === 'profile' && profile && (
        <div className="space-y-6" data-testid="exploratory-profile-view">
          <div className="p-4 rounded-xl bg-amber-50 border border-amber-200 text-amber-900 text-xs flex items-start gap-2.5">
            <Info className="w-4 h-4 mt-0.5 shrink-0 text-amber-600" />
            <div>
              <span className="font-semibold">Exploratory Profile ({profile.versionCode}):</span>{' '}
              {profile.notice}
            </div>
          </div>

          <div className="bg-white border border-slate-200 rounded-2xl p-6 shadow-xs space-y-5">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <h2 className="text-base font-bold text-slate-900">RIASEC Interest Dimensions</h2>
              <span className="text-xs text-slate-500">
                Overall response coverage: <strong>{Math.round(profile.overallCoveragePct)}%</strong>
              </span>
            </div>

            <div className="grid gap-4">
              {['R', 'I', 'A', 'S', 'E', 'C'].map(code => {
                const meta = RIASEC_LABELS[code];
                const score = profile.riasecScores?.[code];
                const cov = profile.dimensionCoverage?.[code];
                const isUnassessed = score === null || score === undefined;
                return (
                  <div key={code} className="space-y-1.5" data-testid={`riasec-row-${code}`}>
                    <div className="flex items-center justify-between text-xs">
                      <div className="flex items-center gap-2">
                        <span className="font-bold text-slate-900">{meta.name} ({code})</span>
                        {cov && (
                          <span className="text-[11px] text-slate-500">
                            {cov.answered}/{cov.total} answered
                          </span>
                        )}
                      </div>
                      <span className={`font-semibold ${isUnassessed ? 'text-slate-400 italic' : 'text-slate-900'}`}>
                        {formatInterestScore(score)}
                      </span>
                    </div>
                    <div className="w-full h-2.5 rounded-full bg-slate-100 overflow-hidden">
                      {!isUnassessed && (
                        <div className={`h-full ${meta.color} rounded-full`} style={{ width: `${Math.max(2, Math.min(100, score))}%` }} />
                      )}
                    </div>
                    <p className="text-[11px] text-slate-500">{meta.summary}</p>
                  </div>
                );
              })}
            </div>
          </div>

          {Object.keys(profile.workValues ?? {}).length > 0 && (
            <div className="bg-white border border-slate-200 rounded-2xl p-6 shadow-xs space-y-4">
              <h2 className="text-base font-bold text-slate-900">Work Values</h2>
              <div className="grid sm:grid-cols-2 gap-3">
                {Object.entries(profile.workValues).map(([k, v]) => {
                  const val = v as number | null;
                  return (
                    <div key={k} className="flex items-center justify-between p-3 rounded-xl bg-slate-50 border border-slate-100 text-xs">
                      <span className="font-medium text-slate-700">{WORK_VALUE_LABELS[k] ?? k}</span>
                      <span className={`font-semibold ${val === null ? 'text-slate-400 italic' : 'text-slate-900'}`}>
                        {formatInterestScore(val)}
                      </span>
                    </div>
                  );
                })}
              </div>
            </div>
          )}

          <div className="flex flex-wrap items-center gap-3">
            {profile.level2Recommendation?.recommended && (
              <button
                type="button"
                disabled={startingL2}
                onClick={handleStartLevel2}
                className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer"
              >
                <Sparkles className="w-4 h-4" /> Take Optional Level 2 Follow-Up ({profile.level2Recommendation.suggestedItemCount} items)
              </button>
            )}
            <button
              type="button"
              onClick={() => navigateTo('evidence')}
              data-testid="continue-to-skills-btn"
              className="inline-flex items-center gap-2 px-5 py-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 text-white text-xs font-semibold cursor-pointer shadow-xs transition-colors"
            >
              Continue to Your Skills <ArrowRight className="w-4 h-4" />
            </button>
            <button
              type="button"
              disabled={submittingConsent}
              onClick={handleRetakeLevel1}
              className="inline-flex items-center gap-2 px-4 py-2.5 rounded-xl border border-slate-200 bg-white hover:bg-slate-50 text-slate-700 text-xs font-semibold cursor-pointer"
            >
              <RefreshCw className="w-3.5 h-3.5" /> Retake Assessment
            </button>
          </div>

          {sessions.length > 0 && (
            <div className="bg-white border border-slate-200 rounded-2xl p-5 shadow-xs space-y-2">
              <h3 className="text-xs font-bold text-slate-700 uppercase tracking-wide">Session History</h3>
              <div className="divide-y divide-slate-100 text-xs">
                {sessions.map(s => (
                  <div key={s.sessionId} className="py-2 flex flex-wrap items-center justify-between gap-2">
                    <span className="font-medium text-slate-800">
                      {s.level === 'LEVEL_1' ? 'Level 1 Discovery' : 'Level 2 Follow-Up'} · {s.versionCode}
                    </span>
                    <span className="text-slate-500">
                      {s.status} ({s.answeredCount}/{s.totalAssignedCount})
                    </span>
                  </div>
                ))}
              </div>
            </div>
          )}
        </div>
      )}
    </div>
  );
};
