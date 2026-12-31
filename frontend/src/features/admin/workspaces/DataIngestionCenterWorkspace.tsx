import React, { useState, useEffect } from 'react';
import {
  Database,
  Globe,
  RefreshCw,
  CheckCircle2,
  XCircle,
  AlertTriangle,
  Play,
  FileText,
  UploadCloud,
  CheckCheck,
  Eye,
  Sliders,
  ExternalLink,
  Shield,
  Layers,
  ArrowRight,
  TrendingUp,
  Tag,
  Search,
  Plus,
  Trash2,
  FileSpreadsheet,
  Download,
  Activity
} from 'lucide-react';
import { marketApi } from '../../../api/market.api';
import { SkillCurationPanel } from './SkillCurationPanel';
import { apiClient } from '../../../api/client';
import {
  MarketSourceHealth,
  DataIngestionRun,
  StagedCareerRecord,
  CsvValidationPreview,
  CareerExternalMapping,
  CareerAlias
} from '../../../types';

interface DataIngestionCenterWorkspaceProps {
  adminCenter: any;
}

type IngestionTab = 'sources' | 'runs' | 'staging' | 'csv' | 'mappings' | 'curation' | 'publish';

export const DataIngestionCenterWorkspace: React.FC<DataIngestionCenterWorkspaceProps> = ({ adminCenter }) => {
  const [activeTab, setActiveTab] = useState<IngestionTab>('sources');
  const [isLoading, setIsLoading] = useState(false);
  const [feedbackMessage, setFeedbackMessage] = useState<{ text: string; type: 'success' | 'error' | 'info' } | null>(null);

  // Sources State
  const [sources, setSources] = useState<MarketSourceHealth[]>([]);
  const [isTestingSource, setIsTestingSource] = useState<string | null>(null);

  // Ingestion Runs State
  const [runs, setRuns] = useState<DataIngestionRun[]>([]);
  const [isTriggering, setIsTriggering] = useState<string | null>(null);

  // Staging / Review State
  const [stagedRecords, setStagedRecords] = useState<StagedCareerRecord[]>([]);
  const [stagedTotal, setStagedTotal] = useState(0);
  const [stagingSourceFilter, setStagingSourceFilter] = useState<string>('');
  const [stagingStatusFilter, setStagingStatusFilter] = useState<string>('PENDING_REVIEW');
  const [selectedRecordForDiff, setSelectedRecordForDiff] = useState<StagedCareerRecord | null>(null);
  const [reviewNote, setReviewNote] = useState('');

  // Release Import State (unified O*NET / BLS workflow; DCS deferred)
  const [importProvider, setImportProvider] = useState<'ONET' | 'BLS'>('ONET');
  const [importVersion, setImportVersion] = useState('');
  const [isDevFixture, setIsDevFixture] = useState(false);
  const [csvInputText, setCsvInputText] = useState('');
  const [csvImportType, setCsvImportType] = useState<'CAREERS' | 'MARKET_OBSERVATIONS'>('CAREERS');
  const [csvPreview, setCsvPreview] = useState<any | null>(null);
  const [isCsvValidating, setIsCsvValidating] = useState(false);
  const [isStagingImport, setIsStagingImport] = useState(false);

  // Mappings State
  const [mappings, setMappings] = useState<CareerExternalMapping[]>([]);
  const [aliases, setAliases] = useState<CareerAlias[]>([]);
  const [mappingCareerFilter, setMappingCareerFilter] = useState('');
  const [newMappingCareerId, setNewMappingCareerId] = useState('');
  const [newMappingSource, setNewMappingSource] = useState('ONET');
  const [newMappingExternalId, setNewMappingExternalId] = useState('');
  const [newAliasCareerId, setNewAliasCareerId] = useState('');
  const [newAliasText, setNewAliasText] = useState('');

  // Publish State
  const [publishNotes, setPublishNotes] = useState('Reviewed ICT catalog release');
  const [isPublishing, setIsPublishing] = useState(false);
  const [publishPreview, setPublishPreview] = useState<Awaited<ReturnType<typeof marketApi.getPublishPreview>> | null>(null);
  const [selectedPublishIds, setSelectedPublishIds] = useState<string[]>([]);
  const [isLoadingPreview, setIsLoadingPreview] = useState(false);

  const careersList = adminCenter?.careers || [];

  const showFeedback = (text: string, type: 'success' | 'error' | 'info') => {
    setFeedbackMessage({ text, type });
    setTimeout(() => setFeedbackMessage(null), 5000);
  };

  // 1. Fetch Sources
  const loadSources = async () => {
    try {
      setIsLoading(true);
      const data = await marketApi.getIngestionSources();
      setSources(data);
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to load source health', 'error');
    } finally {
      setIsLoading(false);
    }
  };

  // 2. Fetch Runs
  const loadRuns = async () => {
    try {
      setIsLoading(true);
      const data = await marketApi.getIngestionRuns(0, 30);
      setRuns(data.content || []);
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to load ingestion runs', 'error');
    } finally {
      setIsLoading(false);
    }
  };

  // 3. Fetch Staged Records
  const loadStagedRecords = async () => {
    try {
      setIsLoading(true);
      const data = await marketApi.getStagedCareers(
        stagingSourceFilter || undefined,
        stagingStatusFilter || undefined,
        0,
        50
      );
      const records = Array.isArray(data.content) ? data.content : [];
      const filtered = stagingSourceFilter
        ? records.filter(r => r.source?.toUpperCase() === stagingSourceFilter.toUpperCase())
        : records;
      setStagedRecords(filtered);
      setStagedTotal(stagingSourceFilter ? filtered.length : (data.totalElements || 0));
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to load staged records', 'error');
    } finally {
      setIsLoading(false);
    }
  };

  // 4. Fetch Mappings & Aliases
  const loadMappingsAndAliases = async () => {
    try {
      setIsLoading(true);
      const [mRes, aRes] = await Promise.all([
        marketApi.getCareerMappings(mappingCareerFilter || undefined),
        marketApi.getCareerAliases(mappingCareerFilter || undefined)
      ]);
      setMappings(mRes);
      setAliases(aRes);
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to load mappings', 'error');
    } finally {
      setIsLoading(false);
    }
  };

  useEffect(() => {
    if (activeTab === 'sources') loadSources();
    if (activeTab === 'runs') loadRuns();
    if (activeTab === 'staging') loadStagedRecords();
    if (activeTab === 'mappings') loadMappingsAndAliases();
    if (activeTab === 'publish') loadPublishPreview();
  }, [activeTab, stagingSourceFilter, stagingStatusFilter, mappingCareerFilter]);

  // Test Live Connection
  const handleTestSource = async (source: string) => {
    try {
      setIsTestingSource(source);
      const res = await marketApi.testSourceConnection(source);
      if (res.status === 'HEALTHY' || res.status === 'CONFIGURED' || res.status === 'AVAILABLE') {
        showFeedback(`${source} connection test SUCCESS: Connected successfully!`, 'success');
      } else if (res.status === 'AUTHENTICATION_FAILED') {
        showFeedback(`${source} connection test FAILED: Authentication failed (${res.lastError || 'Invalid credentials'})`, 'error');
      } else {
        showFeedback(`${source} status: ${res.status} (${res.lastError || 'No error details'})`, 'info');
      }
      loadSources();
    } catch (err: any) {
      showFeedback(err?.message || `Failed to test ${source}`, 'error');
    } finally {
      setIsTestingSource(null);
    }
  };

  // Trigger Ingestion Run
  const handleTriggerIngestion = async (source: string) => {
    try {
      setIsTriggering(source);
      const result = await marketApi.triggerIngestion(source);
      showFeedback(`Ingestion run triggered for ${source}. Records processed: ${result.recordCount ?? 0}`, 'success');
      loadRuns();
      if (activeTab === 'sources') loadSources();
    } catch (err: any) {
      showFeedback(err?.message || 'Ingestion failed', 'error');
    } finally {
      setIsTriggering(null);
    }
  };

  // Staging Review Single
  const handleReviewStaged = async (id: string, action: 'APPROVE' | 'REJECT') => {
    try {
      await marketApi.reviewStagedRecord(id, action, reviewNote || undefined);
      showFeedback(`Record marked as ${action}`, 'success');
      setSelectedRecordForDiff(null);
      setReviewNote('');
      loadStagedRecords();
    } catch (err: any) {
      showFeedback(err?.message || 'Review action failed', 'error');
    }
  };

  // Bulk Approve
  const handleBulkApprove = async () => {
    try {
      const res = await marketApi.bulkApproveStagedRecords(undefined, true);
      showFeedback(res.message || `Approved ${res.approvedCount} records.`, 'success');
      loadStagedRecords();
    } catch (err: any) {
      showFeedback(err?.message || 'Bulk approval failed', 'error');
    }
  };

  // Publish Preview
  const loadPublishPreview = async (explicitIds?: string[]) => {
    try {
      setIsLoadingPreview(true);
      const res = await marketApi.getPublishPreview(explicitIds);
      setPublishPreview(res);
      if (!explicitIds) {
        // Default to selecting NO unrelated records if mixed; pre-select ready PHASE4_BUNDLE records only when present,
        // otherwise select ready records explicitly so admin always confirms exact checkboxes.
        const readyIds = res.approvedRecords.filter(r => r.readyForPublication).map(r => r.id);
        setSelectedPublishIds(readyIds);
      }
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to load publish preview', 'error');
    } finally {
      setIsLoadingPreview(false);
    }
  };

  // Publish
  const handlePublish = async () => {
    const idsToPublish = selectedPublishIds;
    if (publishPreview && idsToPublish.length === 0) {
      showFeedback('Select at least one approved record to publish.', 'error');
      return;
    }
    const summaryText = publishPreview
      ? `Publish ${idsToPublish.length} selected approved record(s) as dataset version ${publishPreview.proposedVersion}?\n\nActive careers: ${publishPreview.currentActiveCareerCount} -> ${publishPreview.projectedActiveCareerCount}\nPending review / rejected / unselected records will NOT be published.`
      : 'Are you sure you want to promote approved staged records to authoritative master data and create a new dataset version?';
    if (!window.confirm(summaryText)) {
      return;
    }
    try {
      setIsPublishing(true);
      const res = await marketApi.publishStagedCareers({
        notes: publishNotes,
        ...(idsToPublish.length > 0 ? { recordIds: idsToPublish } : {}),
      });
      showFeedback(
        `Published ${res.publishedCount} records as version ${res.versionNumber} (Integrity: ${res.integrityStatus} ${res.integrityScore}/100)`,
        'success'
      );
      await Promise.all([
        loadStagedRecords(),
        loadSources(),
        loadPublishPreview(),
        adminCenter?.refreshCareers?.(),
        adminCenter?.refreshOverview?.(),
      ]);
    } catch (err: any) {
      showFeedback(err?.message || 'Publish failed', 'error');
    } finally {
      setIsPublishing(false);
    }
  };

  // Unified Release Import Preview (strictly read-only) & Stage
  const handlePreviewReleaseImport = async () => {
    if (!csvInputText.trim()) {
      showFeedback('Please paste CSV or TSV release content to preview.', 'error');
      return;
    }
    try {
      setIsCsvValidating(true);
      const res = await marketApi.previewDatasetImportText(
        importProvider,
        csvInputText,
        importVersion.trim() || undefined,
        isDevFixture
      );
      setCsvPreview(res);
      showFeedback(
        `Preview complete (${res.dataClassification}): ${res.validRows} valid, ${res.rejectedCount ?? 0} rejected, ${res.duplicateCount ?? 0} duplicates.`,
        res.valid ? 'success' : 'info'
      );
    } catch (err: any) {
      showFeedback(err?.message || 'Release preview failed', 'error');
    } finally {
      setIsCsvValidating(false);
    }
  };

  const handleStageReleaseImport = async () => {
    if (!csvPreview || !csvPreview.valid) {
      showFeedback('Run Preview first and fix all validation errors before staging.', 'error');
      return;
    }
    try {
      setIsStagingImport(true);
      const run = await marketApi.stageDatasetImportText(
        importProvider,
        csvInputText,
        importVersion.trim() || undefined,
        isDevFixture
      );
      showFeedback(
        `Staged ${importProvider} import run (${run.status}): ${run.newCount ?? 0} new, ${run.updatedCount ?? 0} updated, ${run.unchangedCount ?? 0} unchanged.`,
        'success'
      );
      setCsvInputText('');
      setCsvPreview(null);
      loadRuns();
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to stage dataset import', 'error');
    } finally {
      setIsStagingImport(false);
    }
  };

  const handleValidateCsv = async (_apply: boolean) => {
    await handlePreviewReleaseImport();
  };

  const handleDownloadTemplate = async () => {
    try {
      const template = await marketApi.getMarketCsvTemplate(csvImportType);
      const blob = new Blob([template], { type: 'text/csv;charset=utf-8;' });
      const url = URL.createObjectURL(blob);
      const link = document.createElement('a');
      link.setAttribute('href', url);
      link.setAttribute('download', `${csvImportType.toLowerCase()}_template.csv`);
      document.body.appendChild(link);
      link.click();
      document.body.removeChild(link);
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to download template', 'error');
    }
  };

  // Add Mapping
  const handleAddMapping = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newMappingCareerId || !newMappingExternalId) return;
    try {
      await marketApi.addCareerMapping({
        careerId: newMappingCareerId,
        source: newMappingSource,
        externalId: newMappingExternalId,
        sourceVersion: '31.0',
        mappingConfidence: 'HIGH'
      });
      showFeedback('Mapping created successfully', 'success');
      setNewMappingExternalId('');
      loadMappingsAndAliases();
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to create mapping', 'error');
    }
  };

  // Add Alias
  const handleAddAlias = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newAliasCareerId || !newAliasText) return;
    try {
      await marketApi.addCareerAlias({
        careerId: newAliasCareerId,
        aliasTitle: newAliasText,
        source: 'MANUAL_ADMIN'
      });
      showFeedback('Alias registered', 'success');
      setNewAliasText('');
      loadMappingsAndAliases();
    } catch (err: any) {
      showFeedback(err?.message || 'Failed to register alias', 'error');
    }
  };

  return (
    <div className="flex-1 overflow-y-auto p-6 space-y-6 bg-slate-950 text-slate-100 font-sans">
      {/* Top Banner */}
      <div className="flex flex-col md:flex-row md:items-center justify-between gap-4 pb-4 border-b border-slate-800">
        <div>
          <div className="flex items-center gap-3">
            <div className="w-10 h-10 rounded-xl bg-indigo-600/20 border border-indigo-500/40 text-indigo-400 flex items-center justify-center font-bold">
              <Database className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-xl font-black text-white flex items-center gap-2">
                Data Ingestion Center
                <span className="text-[10px] uppercase font-mono px-2 py-0.5 rounded-full bg-indigo-950 text-indigo-300 border border-indigo-800">
                  O*NET &amp; BLS
                </span>
              </h1>
              <p className="text-xs text-slate-400">
                Active providers: O*NET 31.1 (taxonomy) and BLS (U.S. May 2025 OEWS &amp; 2025–2035 Projections). Sri Lanka DCS is deferred; retired providers retain read-only historical provenance.
              </p>
            </div>
          </div>
        </div>

        {/* Global Action / Refresh */}
        <div className="flex items-center gap-2">
          <button
            onClick={() => {
              if (activeTab === 'sources') loadSources();
              if (activeTab === 'runs') loadRuns();
              if (activeTab === 'staging') loadStagedRecords();
              if (activeTab === 'mappings') loadMappingsAndAliases();
            }}
            disabled={isLoading}
            className="flex items-center gap-1.5 px-3 py-2 bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs font-semibold rounded-lg border border-slate-700 transition"
          >
            <RefreshCw className={`w-3.5 h-3.5 ${isLoading ? 'animate-spin' : ''}`} />
            Refresh
          </button>
        </div>
      </div>

      {/* Notifications */}
      {feedbackMessage && (
        <div
          className={`p-3 rounded-lg text-xs font-medium flex items-center justify-between border ${
            feedbackMessage.type === 'success'
              ? 'bg-emerald-950/70 border-emerald-800 text-emerald-200'
              : feedbackMessage.type === 'error'
              ? 'bg-rose-950/70 border-rose-800 text-rose-200'
              : 'bg-indigo-950/70 border-indigo-800 text-indigo-200'
          }`}
        >
          <span>{feedbackMessage.text}</span>
          <button onClick={() => setFeedbackMessage(null)} className="text-xs opacity-75 hover:opacity-100">
            Dismiss
          </button>
        </div>
      )}

      {/* Tab Navigation */}
      <div className="flex flex-wrap gap-2 border-b border-slate-800/80 pb-3">
        {[
          { key: 'sources', label: 'Sources & Health', icon: Globe },
          { key: 'runs', label: 'Ingestion Runs', icon: Play },
          { key: 'staging', label: `Staged Queue (${stagedTotal})`, icon: Eye },
          { key: 'csv', label: 'Release Import (Preview -> Stage)', icon: FileSpreadsheet },
          { key: 'mappings', label: 'Mappings & Aliases', icon: Sliders },
          { key: 'curation', label: 'Skill & Requirement Curation', icon: CheckCheck },
          { key: 'publish', label: 'Publish Center', icon: UploadCloud }
        ].map(t => {
          const Icon = t.icon;
          const isActive = activeTab === t.key;
          return (
            <button
              key={t.key}
              onClick={() => setActiveTab(t.key as IngestionTab)}
              className={`flex items-center gap-2 px-3.5 py-2 rounded-xl text-xs font-bold transition ${
                isActive
                  ? 'bg-indigo-600 text-white shadow-lg shadow-indigo-600/25 border border-indigo-500'
                  : 'bg-slate-900/80 text-slate-400 hover:text-white hover:bg-slate-800 border border-slate-800'
              }`}
            >
              <Icon className="w-3.5 h-3.5" />
              {t.label}
            </button>
          );
        })}
      </div>

      {/* ========================================================================= */}
      {/* TAB 1: SOURCES & HEALTH                                                   */}
      {/* ========================================================================= */}
      {activeTab === 'sources' && (
        <div className="space-y-6">
          <div className="space-y-3">
            <h2 className="text-xs font-bold uppercase tracking-wider text-indigo-300">Active External Data Providers</h2>
            <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
              {sources
                .filter(src => ['ONET', 'BLS'].includes((src.source || src.sourceName || '').toUpperCase()))
                .map(src => {
                  const srcKey = (src.source || src.sourceName || 'UNKNOWN').toUpperCase();
                  const isVerified = src.status === 'CONNECTION_VERIFIED' || src.status === 'IMPORTED';
                  const isFailed = src.status === 'AUTHENTICATION_FAILED' || src.status === 'IMPORT_FAILED';
                  const isNotConfigured = src.status === 'NOT_CONFIGURED' || src.status === 'DATASET_NOT_IMPORTED';

                  return (
                    <div
                      key={srcKey}
                      className="bg-slate-900/90 border border-indigo-800/50 rounded-xl p-4 flex flex-col justify-between space-y-4"
                    >
                      <div className="space-y-2.5">
                        <div className="flex items-start justify-between gap-2">
                          <div>
                            <div className="font-bold text-white text-sm">{src.displayName || srcKey}</div>
                            <span className="text-[10px] font-mono text-indigo-400 uppercase">
                              {srcKey === 'ONET' ? 'ONET — Occupation & Skills Taxonomy' : 'BLS — U.S. Reference Market Data (File Import Only)'}
                            </span>
                          </div>
                          <span
                            className={`text-[10px] font-mono px-2 py-0.5 rounded-full border whitespace-nowrap ${
                              isVerified
                                ? 'bg-emerald-950 text-emerald-300 border-emerald-800'
                                : isFailed
                                ? 'bg-rose-950 text-rose-300 border-rose-800'
                                : isNotConfigured
                                ? 'bg-amber-950 text-amber-300 border-amber-800'
                                : 'bg-slate-800 text-slate-300 border-slate-700'
                            }`}
                          >
                            {src.status}
                          </span>
                        </div>

                        <div className="text-xs text-slate-400 space-y-1.5 pt-1 border-t border-slate-800/60">
                          <div>Latest Imported Release: <span className="text-slate-200 font-mono">{src.latestImportedRelease || src.currentRelease || 'Not imported'}</span></div>
                          <div>Freshness: <span className={`font-mono font-semibold ${
                            src.freshnessStatus === 'CURRENT' ? 'text-emerald-400'
                              : src.freshnessStatus === 'STALE' ? 'text-amber-300'
                              : 'text-slate-300'
                          }`}>{src.freshnessStatus || 'UNKNOWN'}</span></div>
                          <div>Geography: <span className="text-indigo-400 font-mono font-medium">{src.coverageGeographies || (srcKey === 'BLS' ? 'US' : 'US / Global Taxonomy')}</span></div>
                          <div className="grid grid-cols-3 gap-2 pt-1">
                            <div className="bg-slate-950/60 border border-slate-800 rounded p-1.5 text-center">
                              <div className="text-[10px] text-slate-500">Published</div>
                              <div className="font-mono font-bold text-white">{src.publishedRecordCount ?? 0}</div>
                            </div>
                            <div className="bg-slate-950/60 border border-slate-800 rounded p-1.5 text-center">
                              <div className="text-[10px] text-slate-500">Pending</div>
                              <div className="font-mono font-bold text-amber-300">{src.pendingReviewCount ?? 0}</div>
                            </div>
                            <div className="bg-slate-950/60 border border-slate-800 rounded p-1.5 text-center">
                              <div className="text-[10px] text-slate-500">Failed Runs</div>
                              <div className="font-mono font-bold text-rose-400">{src.failedRunCount ?? 0}</div>
                            </div>
                          </div>
                          {src.lastImportedAt && (
                            <div className="text-[11px] text-slate-500">Last Imported: <span className="text-emerald-400">{new Date(src.lastImportedAt).toLocaleString()}</span></div>
                          )}
                          {src.recommendedAction && (
                            <div className="p-2 rounded bg-indigo-950/30 border border-indigo-900/50 text-indigo-200 text-[11px] mt-1">
                              <span className="font-bold block text-indigo-300 text-[10px] uppercase">Next Action</span>
                              {src.recommendedAction}
                            </div>
                          )}
                          {src.lastError && (
                            <div className="p-2 rounded bg-amber-950/30 border border-amber-900/50 text-amber-200 text-[11px] mt-2">
                              {src.lastError}
                            </div>
                          )}
                          {src.attributionText && (
                            <p className="text-[10px] text-slate-500 italic pt-1 border-t border-slate-800/80">{src.attributionText}</p>
                          )}
                        </div>
                      </div>

                      <div className="pt-3 border-t border-slate-800/80 flex flex-wrap items-center justify-between gap-2">
                        {src.termsUrl ? (
                          <a href={src.termsUrl} target="_blank" rel="noreferrer" className="text-[11px] text-indigo-400 hover:underline flex items-center gap-1">
                            License <ExternalLink className="w-2.5 h-2.5" />
                          </a>
                        ) : <span className="text-[11px] text-slate-500">Official Public Release</span>}

                        <div className="flex items-center gap-2">
                          <button
                            onClick={() => {
                              setImportProvider(srcKey as 'ONET' | 'BLS');
                              setCsvImportType(srcKey === 'ONET' ? 'CAREERS' : 'MARKET_OBSERVATIONS');
                              setActiveTab('csv');
                            }}
                            className="flex items-center gap-1 px-2.5 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold transition"
                          >
                            <UploadCloud className="w-3 h-3" />
                            Import Release
                          </button>
                        </div>
                      </div>
                    </div>
                  );
                })}
            </div>
          </div>

        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 2: INGESTION RUNS                                                     */}
      {/* ========================================================================= */}
      {activeTab === 'runs' && (
        <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
          <div className="p-4 border-b border-slate-800 flex items-center justify-between">
            <h2 className="text-sm font-bold text-white flex items-center gap-2">
              <Play className="w-4 h-4 text-indigo-400" />
              Historical Ingestion Runs
            </h2>
            <span className="text-xs text-slate-400">{runs.length} runs recorded</span>
          </div>

          <div className="overflow-x-auto">
            <table className="w-full text-xs text-left">
              <thead className="bg-slate-950 text-slate-400 font-mono text-[11px] uppercase border-b border-slate-800">
                <tr>
                  <th className="py-2.5 px-4">Source</th>
                  <th className="py-2.5 px-4">Status</th>
                  <th className="py-2.5 px-4">Started</th>
                  <th className="py-2.5 px-4">Duration</th>
                  <th className="py-2.5 px-4">Total</th>
                  <th className="py-2.5 px-4">New</th>
                  <th className="py-2.5 px-4">Updated</th>
                  <th className="py-2.5 px-4">Unchanged</th>
                  <th className="py-2.5 px-4">Rejected</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-800 text-slate-300">
                {runs.length === 0 ? (
                  <tr>
                    <td colSpan={9} className="py-6 text-center text-slate-500">
                      No ingestion runs recorded yet.
                    </td>
                  </tr>
                ) : (
                  runs.map(run => {
                    const durationMs =
                      run.completedAt && run.startedAt
                        ? Math.max(0, new Date(run.completedAt).getTime() - new Date(run.startedAt).getTime())
                        : null;
                    return (
                      <tr key={run.id} className="hover:bg-slate-800/40">
                        <td className="py-3 px-4 font-mono font-bold text-white">{run.source}</td>
                        <td className="py-3 px-4">
                          <span
                            className={`px-2 py-0.5 rounded font-mono text-[10px] ${
                              run.status === 'COMPLETED'
                                ? 'bg-emerald-950 text-emerald-300 border border-emerald-800'
                                : run.status === 'FAILED'
                                ? 'bg-rose-950 text-rose-300 border border-rose-800'
                                : 'bg-amber-950 text-amber-300 border border-amber-800'
                            }`}
                          >
                            {run.status}
                          </span>
                        </td>
                        <td className="py-3 px-4 text-slate-400">
                          {new Date(run.startedAt).toLocaleString()}
                        </td>
                        <td className="py-3 px-4 font-mono text-slate-400">
                          {durationMs !== null ? `${durationMs}ms` : '-'}
                        </td>
                        <td className="py-3 px-4 font-mono font-bold text-slate-200">{run.recordCount ?? 0}</td>
                        <td className="py-3 px-4 font-mono text-emerald-400 font-bold">+{run.newCount ?? 0}</td>
                        <td className="py-3 px-4 font-mono text-indigo-400">~{run.updatedCount ?? 0}</td>
                        <td className="py-3 px-4 font-mono text-slate-500">{run.unchangedCount ?? 0}</td>
                        <td className="py-3 px-4 font-mono text-rose-400">{run.rejectedCount ?? 0}</td>
                      </tr>
                    );
                  })
                )}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 3: STAGED QUEUE & DIFF REVIEW                                         */}
      {/* ========================================================================= */}
      {activeTab === 'staging' && (
        <div className="space-y-4">
          {/* Filter Bar */}
          <div className="flex flex-wrap items-center justify-between gap-3 bg-slate-900 border border-slate-800 p-3 rounded-xl">
            <div className="flex items-center gap-3">
              <select
                value={stagingStatusFilter}
                onChange={e => setStagingStatusFilter(e.target.value)}
                className="bg-slate-950 border border-slate-700 text-xs text-white rounded-lg px-2.5 py-1.5"
              >
                <option value="">All Statuses</option>
                <option value="PENDING_REVIEW">Pending Review</option>
                <option value="APPROVED">Approved</option>
                <option value="REJECTED">Rejected</option>
                <option value="PUBLISHED">Published</option>
              </select>

              <select
                value={stagingSourceFilter}
                onChange={e => setStagingSourceFilter(e.target.value)}
                className="bg-slate-950 border border-slate-700 text-xs text-white rounded-lg px-2.5 py-1.5"
              >
                <option value="">All Sources</option>
                <option value="ONET">O*NET (Active)</option>
                <option value="ESCO">ESCO (Historical/Retired)</option>
                <option value="ADMIN_IMPORT">Admin CSV Import</option>
              </select>
            </div>

            <div className="flex flex-wrap items-center gap-2">
              {stagingStatusFilter === 'PENDING_REVIEW' && (
                <button
                  onClick={handleBulkApprove}
                  className="flex items-center gap-1.5 px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-bold transition shadow-sm cursor-pointer"
                >
                  <CheckCheck className="w-3.5 h-3.5" />
                  Bulk Approve High-Confidence Matches
                </button>
              )}
            </div>
          </div>

          {/* Staged Records Table */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
            <div className="overflow-x-auto">
              <table className="w-full text-xs text-left">
                <thead className="bg-slate-950 text-slate-400 font-mono text-[11px] uppercase border-b border-slate-800">
                  <tr>
                    <th className="py-2.5 px-4">Title</th>
                    <th className="py-2.5 px-4">Source & ID</th>
                    <th className="py-2.5 px-4">Change Type</th>
                    <th className="py-2.5 px-4">Match Confidence</th>
                    <th className="py-2.5 px-4">Matched Internal Career</th>
                    <th className="py-2.5 px-4">Status</th>
                    <th className="py-2.5 px-4 text-right">Actions</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800 text-slate-300">
                  {stagedRecords.length === 0 ? (
                    <tr>
                      <td colSpan={7} className="py-8 text-center text-slate-500">
                        No staged records match current filters.
                      </td>
                    </tr>
                  ) : (
                    stagedRecords.map(item => (
                      <tr key={item.id} className="hover:bg-slate-800/40">
                        <td className="py-3 px-4 font-bold text-white">{item.proposedTitle || item.sourceTitle}</td>
                        <td className="py-3 px-4 font-mono text-[11px] text-slate-400">
                          {item.source}: {item.sourceExternalId}
                        </td>
                        <td className="py-3 px-4">
                          <span
                            className={`px-2 py-0.5 rounded text-[10px] font-mono font-bold ${
                              item.changeType === 'NEW'
                                ? 'bg-emerald-950 text-emerald-300 border border-emerald-800'
                                : item.changeType === 'UPDATED'
                                ? 'bg-indigo-950 text-indigo-300 border border-indigo-800'
                                : 'bg-slate-800 text-slate-400'
                            }`}
                          >
                            {item.changeType}
                          </span>
                        </td>
                        <td className="py-3 px-4 font-mono font-bold text-emerald-400">
                          {item.confidence || item.mappingStatus || 'UNKNOWN'}
                        </td>
                        <td className="py-3 px-4 text-slate-300">
                          {item.proposedCareerId
                            ? careersList.find((c: any) => c.id === item.proposedCareerId)?.title || item.proposedCareerId
                            : <span className="text-slate-500 italic">None (New Career)</span>}
                        </td>
                        <td className="py-3 px-4">
                          <span
                            className={`px-2 py-0.5 rounded text-[10px] font-mono ${
                              item.reviewStatus === 'APPROVED'
                                ? 'bg-emerald-950 text-emerald-300 border border-emerald-800'
                                : item.reviewStatus === 'REJECTED'
                                ? 'bg-rose-950 text-rose-300 border border-rose-800'
                                : item.reviewStatus === 'PUBLISHED'
                                ? 'bg-blue-950 text-blue-300 border border-blue-800'
                                : 'bg-amber-950 text-amber-300 border border-amber-800'
                            }`}
                          >
                            {item.reviewStatus}
                          </span>
                        </td>
                        <td className="py-3 px-4 text-right space-x-2">
                          <button
                            onClick={() => setSelectedRecordForDiff(item)}
                            className="px-2.5 py-1 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded text-xs font-semibold transition"
                          >
                            Inspect Diff
                          </button>
                          {item.reviewStatus === 'PENDING_REVIEW' && (
                            <>
                              <button
                                onClick={() => handleReviewStaged(item.id, 'APPROVE')}
                                className="px-2.5 py-1 bg-emerald-600 hover:bg-emerald-500 text-white rounded text-xs font-bold transition"
                              >
                                Approve
                              </button>
                              <button
                                onClick={() => handleReviewStaged(item.id, 'REJECT')}
                                className="px-2.5 py-1 bg-rose-600 hover:bg-rose-500 text-white rounded text-xs font-bold transition"
                              >
                                Reject
                              </button>
                            </>
                          )}
                        </td>
                      </tr>
                    ))
                  )}
                </tbody>
              </table>
            </div>
          </div>

          {/* Diff Modal */}
          {selectedRecordForDiff && (
            <div className="fixed inset-0 z-50 bg-black/80 flex items-center justify-center p-4">
              <div className="bg-slate-900 border border-slate-800 rounded-2xl max-w-2xl w-full p-6 space-y-4 max-h-[85vh] overflow-y-auto">
                <div className="flex items-center justify-between border-b border-slate-800 pb-3">
                  <div>
                    <h3 className="text-base font-bold text-white">
                      Inspect Record: {selectedRecordForDiff.proposedTitle || selectedRecordForDiff.sourceTitle}
                    </h3>
                    <p className="text-xs text-slate-400">
                      Source: {selectedRecordForDiff.source} | External ID: {selectedRecordForDiff.sourceExternalId} | Change: {selectedRecordForDiff.changeType}
                    </p>
                  </div>
                  <button
                    onClick={() => setSelectedRecordForDiff(null)}
                    className="p-1 text-slate-400 hover:text-white"
                  >
                    <XCircle className="w-5 h-5" />
                  </button>
                </div>

                {/* Diff & Staged Payload Viewer */}
                <div className="space-y-3">
                  {selectedRecordForDiff.proposedDescription && (
                    <div className="bg-slate-950 p-3 rounded-lg border border-slate-800 text-xs text-slate-300">
                      <span className="font-bold text-slate-400 block text-[10px] uppercase mb-1">Proposed Description</span>
                      {selectedRecordForDiff.proposedDescription}
                    </div>
                  )}

                  {selectedRecordForDiff.diffSummaryJson && (() => {
                    try {
                      const rawParsed = JSON.parse(selectedRecordForDiff.diffSummaryJson) as Record<string, unknown>;
                      if (rawParsed.bundleType === 'PHASE4_ICT_EXPANSION') {
                        const rawR = (rawParsed.riasecRaw1to7 ?? {}) as Record<string, number>;
                        const normR = (rawParsed.riasecNormalized0to100 ?? {}) as Record<string, number>;
                        const skills = Array.isArray(rawParsed.sourceSkillsPendingReview)
                          ? (rawParsed.sourceSkillsPendingReview as Array<Record<string, unknown>>)
                          : [];
                        const overlap = rawParsed.overlapNotice as Record<string, unknown> | undefined;
                        const existingMappings = overlap && Array.isArray(overlap.existingCareerMappings)
                          ? (overlap.existingCareerMappings as Array<Record<string, unknown>>)
                          : [];
                        return (
                          <div className="space-y-3" data-testid="phase4-candidate-inspect">
                            {overlap && overlap.warning === true && (
                              <div className="bg-amber-950/50 p-3 rounded-lg border border-amber-700/70 text-xs text-amber-200 space-y-1.5" data-testid="phase4-overlap-warning">
                                <div className="font-bold text-amber-300 uppercase text-[11px]">
                                  Overlap Warning — Manual Review Required
                                </div>
                                <p>{String(overlap.message ?? '')}</p>
                                {Number(overlap.priorStagedCount ?? 0) > 0 && (
                                  <p className="text-[11px] text-amber-100/90">
                                    Prior staged records: <strong>{String(overlap.priorStagedCount)}</strong>
                                    {Array.isArray(overlap.priorSourceVersions) && overlap.priorSourceVersions.length > 0 && (
                                      <> ({overlap.priorSourceVersions.map(String).join(', ')})</>
                                    )}
                                    {Array.isArray(overlap.priorProposedCareerIds) && overlap.priorProposedCareerIds.length > 0 && (
                                      <> · Proposed IDs: <strong>{overlap.priorProposedCareerIds.map(String).join(', ')}</strong></>
                                    )}
                                  </p>
                                )}
                                {existingMappings.length > 0 && (
                                  <div className="text-[11px] text-amber-100/90">
                                    Existing career mappings:{' '}
                                    {existingMappings
                                      .map(m => `${String(m.careerId ?? '?')} (${String(m.sourceVersion ?? '?')}, ${String(m.reviewStatus ?? '?')})`)
                                      .join('; ')}
                                  </div>
                                )}
                              </div>
                            )}
                            <div className="bg-slate-950 p-3 rounded-lg border border-indigo-800/60 text-xs text-slate-300 space-y-1">
                              <div className="font-bold text-indigo-300 uppercase text-[11px]">
                                Phase 4 O*NET {String(rawParsed.sourceRelease ?? '31.1')} ICT Candidate Provenance
                              </div>
                              <p>
                                License: <strong>{String(rawParsed.license ?? 'CC BY 4.0')}</strong> · Scale: <strong>{String(rawParsed.sourceScaleRiasec ?? 'ONET_1_7')}</strong>
                              </p>
                              <p className="text-[11px] text-slate-400">
                                {String(rawParsed.attribution ?? '')}
                              </p>
                            </div>
                            <div className="bg-slate-950 p-3 rounded-lg border border-slate-800 space-y-2">
                              <div className="font-bold text-slate-200 text-xs uppercase">RIASEC Profile (Raw 1–7 vs Normalized 0–100)</div>
                              <div className="grid grid-cols-3 sm:grid-cols-6 gap-2 text-center text-[11px]">
                                {['R', 'I', 'A', 'S', 'E', 'C'].map(dim => (
                                  <div key={dim} className="p-2 rounded bg-slate-900 border border-slate-800">
                                    <div className="font-bold text-indigo-300">{dim}</div>
                                    <div className="text-slate-400">Raw: {rawR[dim] ?? '—'}</div>
                                    <div className="text-emerald-300 font-semibold">Norm: {normR[dim] ?? '—'}</div>
                                  </div>
                                ))}
                              </div>
                            </div>
                            {skills.length > 0 && (
                              <div className="bg-slate-950 p-3 rounded-lg border border-slate-800 space-y-2">
                                <div className="font-bold text-amber-300 text-xs uppercase">
                                  Source O*NET Skills ({skills.length}) — Pending Review (Not Active Readiness Requirements)
                                </div>
                                <div className="max-h-40 overflow-y-auto divide-y divide-slate-800 text-[11px]">
                                  {skills.map((s, idx) => (
                                    <div key={idx} className="py-1.5 flex items-center justify-between gap-2 text-slate-300">
                                      <span>{String(s.source_label ?? s.source_element_id ?? '')}</span>
                                      <span className="text-slate-400 font-mono">
                                        IM: {String(s.onet_importance_im ?? '—')} · LV: {String(s.onet_level_lv ?? '—')} · Req: Unset
                                      </span>
                                    </div>
                                  ))}
                                </div>
                              </div>
                            )}
                          </div>
                        );
                      }
                      const parsed = rawParsed as Record<string, { before?: unknown; after?: unknown }>;
                      const entries = Object.entries(parsed);
                      if (entries.length > 0 && typeof entries[0][1] === 'object' && entries[0][1] !== null) {
                        return entries.map(([field, diff]) => (
                          <div key={field} className="bg-slate-950 p-3 rounded-lg border border-slate-800 space-y-1">
                            <div className="font-mono text-xs text-indigo-400 font-bold uppercase">{field}</div>
                            <div className="grid grid-cols-2 gap-2 text-xs">
                              <div className="bg-rose-950/40 border border-rose-800/60 p-2 rounded text-rose-200">
                                <span className="font-bold block text-[10px] text-rose-400 uppercase">Current (Before)</span>
                                {JSON.stringify(diff.before)}
                              </div>
                              <div className="bg-emerald-950/40 border border-emerald-800/60 p-2 rounded text-emerald-200">
                                <span className="font-bold block text-[10px] text-emerald-400 uppercase">Incoming (After)</span>
                                {JSON.stringify(diff.after)}
                              </div>
                            </div>
                          </div>
                        ));
                      }
                      return null;
                    } catch {
                      return (
                        <div className="bg-slate-950 p-3 rounded-lg border border-slate-800 text-xs font-mono text-slate-300">
                          {selectedRecordForDiff.diffSummaryJson}
                        </div>
                      );
                    }
                  })()}

                  {(selectedRecordForDiff.stagedSkillsJson || selectedRecordForDiff.stagedAliasesJson) && (
                    <div className="bg-slate-950 p-3 rounded-lg border border-slate-800 space-y-2">
                      {selectedRecordForDiff.stagedSkillsJson && (
                        <div>
                          <span className="text-[10px] font-bold text-slate-400 uppercase">Staged Skills JSON</span>
                          <pre className="text-[11px] font-mono text-slate-300 mt-1 p-2 bg-slate-900 rounded overflow-x-auto">
                            {selectedRecordForDiff.stagedSkillsJson}
                          </pre>
                        </div>
                      )}
                      {selectedRecordForDiff.stagedAliasesJson && (
                        <div>
                          <span className="text-[10px] font-bold text-slate-400 uppercase">Staged Aliases JSON</span>
                          <pre className="text-[11px] font-mono text-slate-300 mt-1 p-2 bg-slate-900 rounded overflow-x-auto">
                            {selectedRecordForDiff.stagedAliasesJson}
                          </pre>
                        </div>
                      )}
                    </div>
                  )}

                  {selectedRecordForDiff.validationIssues && (
                    <div className="bg-amber-950/40 border border-amber-800/60 p-3 rounded-lg text-xs text-amber-200">
                      <span className="font-bold uppercase text-[10px] text-amber-400 block">Validation Notes</span>
                      {selectedRecordForDiff.validationIssues}
                    </div>
                  )}

                  {/* Review Notes */}
                  <div className="space-y-1.5 pt-2">
                    <label className="text-xs font-bold text-slate-300">Admin Review Note:</label>
                    <input
                      type="text"
                      value={reviewNote}
                      onChange={e => setReviewNote(e.target.value)}
                      placeholder="Optional notes for this staging decision..."
                      className="w-full bg-slate-950 border border-slate-800 text-xs text-white rounded-lg p-2.5"
                    />
                  </div>
                </div>

                <div className="flex items-center justify-end gap-2 pt-3 border-t border-slate-800">
                  <button
                    onClick={() => setSelectedRecordForDiff(null)}
                    className="px-4 py-2 bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs font-semibold rounded-lg"
                  >
                    Cancel
                  </button>
                  {selectedRecordForDiff.reviewStatus === 'PENDING_REVIEW' && (
                    <>
                      <button
                        onClick={() => handleReviewStaged(selectedRecordForDiff.id, 'REJECT')}
                        className="px-4 py-2 bg-rose-600 hover:bg-rose-500 text-white text-xs font-bold rounded-lg"
                      >
                        Reject
                      </button>
                      <button
                        onClick={() => handleReviewStaged(selectedRecordForDiff.id, 'APPROVE')}
                        className="px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white text-xs font-bold rounded-lg"
                      >
                        Approve
                      </button>
                    </>
                  )}
                </div>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 4: CSV / XLSX IMPORT CENTER                                           */}
      {/* ========================================================================= */}
      {activeTab === 'csv' && (
        <div className="space-y-6">
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
            <div className="flex flex-col md:flex-row md:items-center justify-between gap-3">
              <div>
                <h3 className="text-sm font-bold text-white flex items-center gap-2">
                  <FileSpreadsheet className="w-4 h-4 text-indigo-400" />
                  CSV / Data Ingestion Gateway
                </h3>
                <p className="text-xs text-slate-400">
                  Upload or paste standardized tabular labor data. All rows are validated with schema checks before application.
                </p>
              </div>

              <div className="flex flex-wrap items-center gap-2">
                <select
                  value={importProvider}
                  onChange={e => {
                    const p = e.target.value as 'ONET' | 'BLS';
                    setImportProvider(p);
                    setCsvImportType(p === 'ONET' ? 'CAREERS' : 'MARKET_OBSERVATIONS');
                    setCsvPreview(null);
                  }}
                  className="bg-slate-950 border border-slate-700 text-xs text-white rounded-lg px-2.5 py-1.5"
                >
                  <option value="ONET">O*NET Release (TSV/CSV)</option>
                  <option value="BLS">BLS May 2025 OEWS / 2025–2035 Projections (US CSV/TSV)</option>
                </select>

                <input
                  type="text"
                  value={importVersion}
                  onChange={e => setImportVersion(e.target.value)}
                  placeholder={importProvider === 'ONET' ? 'Release (e.g. 31.1)' : 'Release (e.g. OEWS-2025-MAY or EP-2025-2035)'}
                  className="bg-slate-950 border border-slate-700 text-xs text-white rounded-lg px-2.5 py-1.5 w-44 font-mono"
                />

                <label className="flex items-center gap-1.5 text-[11px] text-amber-300 bg-amber-950/30 border border-amber-900/50 rounded-lg px-2.5 py-1.5 cursor-pointer">
                  <input
                    type="checkbox"
                    checked={isDevFixture}
                    onChange={e => setIsDevFixture(e.target.checked)}
                    className="accent-amber-500"
                  />
                  Dev Fixture
                </label>

                <button
                  onClick={handleDownloadTemplate}
                  className="flex items-center gap-1 px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-semibold rounded-lg border border-slate-700 transition"
                >
                  <Download className="w-3.5 h-3.5" />
                  Template
                </button>
              </div>
            </div>

            {/* CSV Text Area */}
            <div className="space-y-2">
              <label className="text-xs font-bold text-slate-300">Raw CSV Input:</label>
              <textarea
                rows={8}
                value={csvInputText}
                onChange={e => setCsvInputText(e.target.value)}
                placeholder="Paste CSV rows here including header row..."
                className="w-full bg-slate-950 border border-slate-800 rounded-xl p-3 text-xs font-mono text-slate-200 focus:outline-none focus:border-indigo-500"
              />
            </div>

            <div className="flex items-center justify-end gap-2">
              <button
                onClick={handlePreviewReleaseImport}
                disabled={isCsvValidating}
                className="flex items-center gap-1.5 px-4 py-2 bg-indigo-600 hover:bg-indigo-500 text-white rounded-lg text-xs font-bold transition"
              >
                <CheckCircle2 className="w-3.5 h-3.5" />
                {isCsvValidating ? 'Validating...' : 'Validate & Preview (Read-Only)'}
              </button>
              {csvPreview && csvPreview.valid && (
                <button
                  onClick={handleStageReleaseImport}
                  disabled={isStagingImport}
                  className="flex items-center gap-1.5 px-4 py-2 bg-emerald-600 hover:bg-emerald-500 text-white rounded-lg text-xs font-bold transition"
                >
                  <UploadCloud className="w-3.5 h-3.5" />
                  {isStagingImport ? 'Staging...' : 'Stage Validated Import'}
                </button>
              )}
            </div>
          </div>

          {/* Validation Preview */}
          {csvPreview && (
            <div className="bg-slate-900 border border-slate-800 rounded-xl p-4 space-y-4">
              <div className="flex items-center justify-between">
                <h4 className="text-xs font-bold text-white uppercase tracking-wider">
                  Validation Results Preview
                </h4>
                <div className="flex items-center gap-2">
                  <span className="text-xs font-mono text-emerald-400 font-bold">
                    {csvPreview.validRows} Valid Rows
                  </span>
                  {csvPreview.errorRows > 0 && (
                    <span className="text-xs font-mono text-rose-400 font-bold">
                      {csvPreview.errorRows} Error Rows
                    </span>
                  )}
                </div>
              </div>

              {csvPreview.errors && csvPreview.errors.length > 0 && (
                <div className="bg-rose-950/40 border border-rose-800 rounded-lg p-3 space-y-1">
                  <div className="text-xs font-bold text-rose-300">Detected Schema / Row Errors:</div>
                  <ul className="text-xs text-rose-200 list-disc list-inside space-y-0.5">
                    {csvPreview.errors.map((err: any, idx: number) => (
                      <li key={idx}>
                        Row {err.rowNumber} [{err.field}]: {err.message || err.error} (Value: "{err.rawValue ?? err.value}")
                      </li>
                    ))}
                  </ul>
                </div>
              )}

              {/* Preview Table */}
              <div className="overflow-x-auto border border-slate-800 rounded-lg">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-950 text-slate-400 font-mono text-[10px] uppercase">
                    <tr>
                      {(Object.keys((csvPreview.previewRows || csvPreview.previewData || [{}])[0] || {})).map((col: string) => (
                        <th key={col} className="p-2 border-r border-slate-800 last:border-r-0">
                          {col}
                        </th>
                      ))}
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800 text-slate-300">
                    {(csvPreview.previewRows || csvPreview.previewData || []).map((row: any, idx: number) => (
                      <tr key={idx} className="hover:bg-slate-800/30">
                        {Object.keys(row).map((col: string) => (
                          <td key={col} className="p-2 border-r border-slate-800 last:border-r-0 font-mono">
                            {row[col] ?? '-'}
                          </td>
                        ))}
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            </div>
          )}
        </div>
      )}

      {/* ========================================================================= */}
      {/* TAB 5: MAPPINGS & ALIASES                                                 */}
      {/* ========================================================================= */}
      {activeTab === 'mappings' && (
        <div className="space-y-4">
          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 bg-slate-900 border border-slate-800 rounded-xl p-4 text-xs">
            <div className="space-y-2">
              <div className="font-bold text-indigo-300">External Occupation Mapping (Crosswalk)</div>
              <p className="text-slate-400 leading-relaxed">
                Links a canonical SkillPilot career to an external occupation identifier (O*NET SOC or BLS SOC). Used by <span className="font-mono text-slate-300">CareerIngestionPipelineService</span> during imports and market observation lookups — it does <strong>not</strong> directly change student suitability or readiness scores.
              </p>
              <div className="p-2 rounded-lg bg-slate-950 border border-slate-800 font-mono text-[10px] text-indigo-200">
                External data -&gt; Occupation ID -&gt; Mapping lookup -&gt; Canonical SkillPilot career -&gt; Staged ingestion
              </div>
              <p className="text-[11px] font-mono text-slate-300">
                Example: Backend Developer &rarr; ONET 15-1252.00
              </p>
            </div>
            <div className="space-y-2">
              <div className="font-bold text-emerald-300">Career Title Alias (Normalization)</div>
              <p className="text-slate-400 leading-relaxed">
                Links an alternative job title to an existing canonical career (case-insensitive, trimmed). Checked as a fallback when an external source lacks an ID match during staging and duplicate detection.
              </p>
              <div className="p-2 rounded-lg bg-slate-950 border border-slate-800 font-mono text-[10px] text-emerald-200">
                Alternative job title -&gt; Alias lookup -&gt; Canonical SkillPilot career
              </div>
              <p className="text-[11px] font-mono text-slate-300">
                Example: Server-Side Developer &rarr; Backend Developer
              </p>
            </div>
            <div className="md:col-span-2 pt-2 border-t border-slate-800 text-[11px] text-slate-400 flex flex-wrap gap-x-6 gap-y-1">
              <span><strong className="text-slate-300">When changes take effect:</strong> Immediately for the next ingestion run / market lookup (no restart needed). Already-staged records are not retroactively rewritten.</span>
              <span><strong className="text-slate-300">Unmapped occupations:</strong> Staged as <span className="font-mono text-amber-300">NEW_CAREER</span> candidates awaiting admin review.</span>
              <span><strong className="text-slate-300">Duplicate mappings:</strong> Upserted on <span className="font-mono text-slate-300">(careerId, source, externalId)</span>.</span>
            </div>
          </div>
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-6">
          {/* External Mappings Section */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Sliders className="w-4 h-4 text-indigo-400" />
              Career External Mappings (O*NET / BLS Crosswalk)
            </h3>

            <form onSubmit={handleAddMapping} className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-3">
              <div className="text-xs font-bold text-slate-300">Register New Mapping:</div>
              <div className="grid grid-cols-1 md:grid-cols-3 gap-2">
                <select
                  value={newMappingCareerId}
                  onChange={e => setNewMappingCareerId(e.target.value)}
                  className="bg-slate-900 border border-slate-800 text-xs text-white rounded p-2"
                >
                  <option value="">Select Career...</option>
                  {careersList.map((c: any) => (
                    <option key={c.id} value={c.id}>{c.title}</option>
                  ))}
                </select>

                <select
                  value={newMappingSource}
                  onChange={e => setNewMappingSource(e.target.value)}
                  className="bg-slate-900 border border-slate-800 text-xs text-white rounded p-2"
                >
                  <option value="ONET">O*NET (SOC)</option>
                  <option value="BLS">BLS (SOC)</option>
                </select>

                <input
                  type="text"
                  placeholder="External ID (e.g. 15-1252.00)"
                  value={newMappingExternalId}
                  onChange={e => setNewMappingExternalId(e.target.value)}
                  className="bg-slate-900 border border-slate-800 text-xs text-white rounded p-2 font-mono"
                />
              </div>
              <button
                type="submit"
                className="px-3 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-bold"
              >
                Add Mapping
              </button>
            </form>

            <div className="space-y-2 max-h-80 overflow-y-auto">
              {mappings.map(m => (
                <div key={m.id} className="bg-slate-950 p-2.5 rounded-lg border border-slate-800 flex items-center justify-between text-xs">
                  <div>
                    <span className="font-bold text-white">{m.careerTitle || m.careerId}</span>
                    <span className="text-slate-400 block font-mono text-[11px]">
                      {m.source}: {m.externalId} ({m.mappingConfidence ? `${m.mappingConfidence} conf` : 'Confidence unavailable'})
                    </span>
                  </div>
                  <button
                    onClick={async () => {
                      await marketApi.deleteCareerMapping(m.id);
                      loadMappingsAndAliases();
                    }}
                    className="p-1 text-slate-500 hover:text-rose-400"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          </div>

          {/* Career Aliases Section */}
          <div className="bg-slate-900 border border-slate-800 rounded-xl p-5 space-y-4">
            <h3 className="text-sm font-bold text-white flex items-center gap-2">
              <Tag className="w-4 h-4 text-emerald-400" />
              Career Title Aliases (Deterministic Normalization)
            </h3>

            <form onSubmit={handleAddAlias} className="bg-slate-950 p-3 rounded-xl border border-slate-800 space-y-3">
              <div className="text-xs font-bold text-slate-300">Register New Title Alias:</div>
              <div className="grid grid-cols-1 md:grid-cols-2 gap-2">
                <select
                  value={newAliasCareerId}
                  onChange={e => setNewAliasCareerId(e.target.value)}
                  className="bg-slate-900 border border-slate-800 text-xs text-white rounded p-2"
                >
                  <option value="">Select Career...</option>
                  {careersList.map((c: any) => (
                    <option key={c.id} value={c.id}>{c.title}</option>
                  ))}
                </select>

                <input
                  type="text"
                  placeholder="Alternate Title (e.g. Backend Dev)"
                  value={newAliasText}
                  onChange={e => setNewAliasText(e.target.value)}
                  className="bg-slate-900 border border-slate-800 text-xs text-white rounded p-2"
                />
              </div>
              <button
                type="submit"
                className="px-3 py-1.5 bg-emerald-600 hover:bg-emerald-500 text-white rounded text-xs font-bold"
              >
                Add Alias
              </button>
            </form>

            <div className="space-y-2 max-h-80 overflow-y-auto">
              {aliases.map(a => (
                <div key={a.id} className="bg-slate-950 p-2.5 rounded-lg border border-slate-800 flex items-center justify-between text-xs">
                  <div>
                    <span className="font-bold text-white">"{a.aliasTitle}"</span>
                    <span className="text-slate-400 block text-[11px]">
                      Maps to: {a.careerTitle || a.careerId}
                    </span>
                  </div>
                  <button
                    onClick={async () => {
                      await marketApi.deleteCareerAlias(a.id);
                      loadMappingsAndAliases();
                    }}
                    className="p-1 text-slate-500 hover:text-rose-400"
                  >
                    <Trash2 className="w-3.5 h-3.5" />
                  </button>
                </div>
              ))}
            </div>
          </div>
        </div>
        </div>
      )}

      {/* TAB 5B: SKILL & REQUIREMENT CURATION (V46) */}
      {activeTab === 'curation' && <SkillCurationPanel />}

      {/* ========================================================================= */}
      {/* TAB 6: PUBLISH CENTER & DATASET RELEASES                                  */}
      {/* ========================================================================= */}
      {activeTab === 'publish' && (
        <div className="max-w-4xl mx-auto bg-slate-900 border border-slate-800 rounded-2xl p-6 space-y-6">
          <div className="flex items-center justify-between gap-3 flex-wrap">
            <div className="flex items-center gap-3">
              <div className="w-12 h-12 rounded-2xl bg-indigo-600/20 border border-indigo-500/40 text-indigo-400 flex items-center justify-center font-bold">
                <UploadCloud className="w-6 h-6" />
              </div>
              <div>
                <h3 className="text-base font-bold text-white">Dataset Release Preview & Selective Promotion</h3>
                <p className="text-xs text-slate-400">
                  Review exactly which approved records will be published. Approving a candidate does not publish it automatically.
                </p>
              </div>
            </div>
            <button
              type="button"
              onClick={() => loadPublishPreview()}
              disabled={isLoadingPreview}
              className="px-3 py-1.5 bg-slate-800 hover:bg-slate-700 text-slate-200 rounded-lg text-xs font-semibold border border-slate-700 cursor-pointer"
            >
              {isLoadingPreview ? 'Refreshing...' : 'Refresh Preview'}
            </button>
          </div>

          {publishPreview && (
            <>
              <div className="grid grid-cols-2 sm:grid-cols-4 gap-3 text-xs">
                <div className="bg-slate-950 border border-slate-800 rounded-xl p-3">
                  <div className="text-slate-400">Dataset Version</div>
                  <div className="font-bold text-white font-mono mt-1">
                    {publishPreview.currentActiveVersion} → {publishPreview.proposedVersion}
                  </div>
                </div>
                <div className="bg-slate-950 border border-slate-800 rounded-xl p-3">
                  <div className="text-slate-400">Active Careers</div>
                  <div className="font-bold text-emerald-300 mt-1">
                    {publishPreview.currentActiveCareerCount} → {publishPreview.projectedActiveCareerCount}
                  </div>
                </div>
                <div className="bg-slate-950 border border-slate-800 rounded-xl p-3">
                  <div className="text-slate-400">Approved (Ready / Incomplete)</div>
                  <div className="font-bold text-indigo-300 mt-1">
                    {publishPreview.approvedReadyCount} / {publishPreview.approvedIncompleteCount}
                  </div>
                </div>
                <div className="bg-slate-950 border border-slate-800 rounded-xl p-3">
                  <div className="text-slate-400">Pending / Rejected / Published</div>
                  <div className="font-bold text-slate-200 mt-1">
                    {publishPreview.pendingReviewCount} / {publishPreview.rejectedCount} / {publishPreview.publishedCount}
                  </div>
                </div>
              </div>

              <div className="bg-slate-950 border border-slate-800 rounded-xl p-4 text-xs space-y-1.5">
                <div className="font-bold text-slate-200">Release Impact Summary (selected records)</div>
                <div className="text-slate-400">
                  New careers: <strong className="text-white">{publishPreview.newCareersCount}</strong> · Updated careers: <strong className="text-white">{publishPreview.updatedCareersCount}</strong> · New 6/6 RIASEC profiles: <strong className="text-white">{publishPreview.newRiasecProfilesCount}</strong> · Excluded unreviewed source skills: <strong className="text-amber-300">{publishPreview.excludedSourceSkillsCount}</strong>
                </div>
              </div>

              {publishPreview.validationWarnings.length > 0 && (
                <div className="bg-amber-950/40 border border-amber-700/60 rounded-xl p-3 text-xs text-amber-200 space-y-1">
                  <div className="font-bold text-amber-300">Warnings & Review Notices</div>
                  <ul className="list-disc list-inside space-y-0.5">
                    {publishPreview.validationWarnings.map((w, i) => <li key={i}>{w}</li>)}
                  </ul>
                </div>
              )}

              <div className="overflow-x-auto border border-slate-800 rounded-xl">
                <table className="w-full text-xs text-left">
                  <thead className="bg-slate-950 text-slate-400 uppercase text-[10px]">
                    <tr>
                      <th className="p-2.5">Publish?</th>
                      <th className="p-2.5">Career / ID</th>
                      <th className="p-2.5">Source / Release</th>
                      <th className="p-2.5">Type</th>
                      <th className="p-2.5">RIASEC</th>
                      <th className="p-2.5">Pending Skills</th>
                      <th className="p-2.5">Status</th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-slate-800">
                    {publishPreview.approvedRecords.length === 0 ? (
                      <tr><td colSpan={7} className="p-4 text-center text-slate-500">No approved records waiting for publication.</td></tr>
                    ) : publishPreview.approvedRecords.map(rec => {
                      const checked = selectedPublishIds.includes(rec.id);
                      return (
                        <tr key={rec.id} className="hover:bg-slate-800/40">
                          <td className="p-2.5">
                            <input
                              type="checkbox"
                              checked={checked}
                              disabled={!rec.readyForPublication}
                              onChange={e => {
                                setSelectedPublishIds(prev => e.target.checked ? [...prev, rec.id] : prev.filter(id => id !== rec.id));
                              }}
                            />
                          </td>
                          <td className="p-2.5">
                            <div className="font-semibold text-white">{rec.proposedTitle}</div>
                            <div className="text-[11px] font-mono text-slate-400">{rec.proposedCareerId} · {rec.proposedCategory}</div>
                          </td>
                          <td className="p-2.5 font-mono text-[11px] text-slate-300">
                            {rec.source} {rec.sourceExternalId}<div className="text-slate-500">{rec.sourceVersion ?? '—'} · {rec.triggerType ?? '—'}</div>
                          </td>
                          <td className="p-2.5 text-slate-300">{rec.changeType}</td>
                          <td className="p-2.5">
                            {rec.hasPhase4Riasec && rec.riasecComplete ? (
                              <span className="text-emerald-300 font-semibold">6/6 Ready</span>
                            ) : (
                              <span className="text-slate-400">None</span>
                            )}
                          </td>
                          <td className="p-2.5 text-slate-400">{rec.pendingSourceSkillsCount} excluded</td>
                          <td className="p-2.5">
                            {rec.readyForPublication ? (
                              <span className="text-emerald-300 font-semibold">Ready</span>
                            ) : (
                              <span className="text-rose-300 font-semibold">{rec.validationIssues.join('; ')}</span>
                            )}
                            {rec.hasOverlapWarning && (
                              <div className="text-[10px] text-amber-300">Overlap warning</div>
                            )}
                          </td>
                        </tr>
                      );
                    })}
                  </tbody>
                </table>
              </div>
            </>
          )}

          <div className="space-y-2">
            <label className="text-xs font-bold text-slate-300">Release Notes / Changelog:</label>
            <input
              type="text"
              value={publishNotes}
              onChange={e => setPublishNotes(e.target.value)}
              placeholder="e.g. Reviewed O*NET release 31.1 catalog import"
              className="w-full bg-slate-950 border border-slate-800 rounded-xl p-3 text-xs text-white focus:outline-none focus:border-indigo-500"
            />
          </div>

          <div className="pt-2">
            <button
              onClick={handlePublish}
              disabled={isPublishing || (publishPreview !== null && selectedPublishIds.length === 0)}
              className="w-full py-3 bg-indigo-600 hover:bg-indigo-500 disabled:opacity-50 text-white rounded-xl text-xs font-bold transition shadow-lg shadow-indigo-600/30 flex items-center justify-center gap-2 cursor-pointer"
            >
              <UploadCloud className="w-4 h-4" />
              {isPublishing ? 'Promoting Dataset...' : `Publish ${selectedPublishIds.length} Selected Approved Record(s)`}
            </button>
          </div>
        </div>
      )}
    </div>
  );
};
