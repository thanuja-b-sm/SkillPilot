import React, { useState, useEffect, useCallback } from 'react';
import { 
  BookOpen, 
  Search, 
  Plus, 
  CheckCircle2, 
  XCircle, 
  Archive, 
  ExternalLink, 
  Edit3, 
  Filter, 
  BarChart2, 
  Clock, 
  DollarSign, 
  X,
  Loader2,
  Check
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { LearningResource } from '../../../types';
import { learningResourceApi } from '../../../api';
import { useApp } from '../../../context/AppContext';

interface LearningResourcesWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const LearningResourcesWorkspace: React.FC<LearningResourcesWorkspaceProps> = ({ adminCenter }) => {
  const { skills } = adminCenter;
  const { showToast } = useApp();

  const [resources, setResources] = useState<LearningResource[]>([]);
  const [isLoading, setIsLoading] = useState(false);

  // Filters
  const [searchTerm, setSearchTerm] = useState('');
  const [statusFilter, setStatusFilter] = useState('ALL');
  const [typeFilter, setTypeFilter] = useState('ALL');

  // Resource Create / Edit Modal
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [editingResource, setEditingResource] = useState<LearningResource | null>(null);
  const [formData, setFormData] = useState({
    title: '',
    url: '',
    provider: '',
    resourceType: 'COURSE',
    description: '',
    difficulty: 'BEGINNER',
    estimatedMinutes: 60,
    accessType: 'FREE',
    skillIds: [] as string[]
  });

  const loadResources = useCallback(async () => {
    setIsLoading(true);
    try {
      const data = await learningResourceApi.adminGetAll({
        search: searchTerm || undefined,
        status: statusFilter === 'ALL' ? undefined : statusFilter
      });
      setResources(Array.isArray(data) ? data : []);
    } catch (err) {
      console.warn('Failed to load learning resources:', err);
    } finally {
      setIsLoading(false);
    }
  }, [searchTerm, statusFilter]);

  const filteredResources = resources.filter(r =>
    typeFilter === 'ALL' || r.resourceType === typeFilter
  );

  useEffect(() => {
    loadResources();
  }, [loadResources]);

  const handleVerify = async (id: string) => {
    try {
      await learningResourceApi.adminVerify(id);
      showToast('Learning resource verified successfully.', 'success');
      await loadResources();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Verification failed', 'error');
    }
  };

  const handleArchive = async (id: string) => {
    try {
      await learningResourceApi.adminArchive(id);
      showToast('Learning resource archived.', 'success');
      await loadResources();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Archival failed', 'error');
    }
  };

  const handleOpenCreate = () => {
    setEditingResource(null);
    setFormData({
      title: '',
      url: '',
      provider: '',
      resourceType: 'COURSE',
      description: '',
      difficulty: 'BEGINNER',
      estimatedMinutes: 60,
      accessType: 'FREE',
      skillIds: []
    });
    setIsModalOpen(true);
  };

  const handleOpenEdit = (res: LearningResource) => {
    setEditingResource(res);
    setFormData({
      title: res.title,
      url: res.url,
      provider: res.provider || '',
      resourceType: res.resourceType || res.type || 'COURSE',
      description: res.description || '',
      difficulty: res.difficulty || 'BEGINNER',
      estimatedMinutes: res.estimatedMinutes || 60,
      accessType: res.accessType || res.costType || 'FREE',
      skillIds: res.mappedSkillIds || res.skills?.map(s => s.skillId) || []
    });
    setIsModalOpen(true);
  };

  const handleSaveResource = async (e: React.FormEvent) => {
    e.preventDefault();
    const payload = {
      title: formData.title.trim(),
      provider: formData.provider.trim(),
      url: formData.url.trim(),
      resourceType: formData.resourceType,
      description: formData.description.trim() || undefined,
      difficulty: formData.difficulty,
      estimatedMinutes: formData.estimatedMinutes,
      accessType: formData.accessType,
      isFree: formData.accessType === 'FREE',
      skillMappings: formData.skillIds.map(skillId => ({ skillId, relevance: 'PRIMARY' }))
    };
    try {
      if (editingResource) {
        await learningResourceApi.adminUpdate(editingResource.id, payload);
        showToast('Resource updated.', 'success');
      } else {
        await learningResourceApi.adminCreate(payload);
        showToast('Resource added.', 'success');
      }
      setIsModalOpen(false);
      await loadResources();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save resource', 'error');
    }
  };

  const toggleSkillSelection = (skillId: string) => {
    setFormData(prev => ({
      ...prev,
      skillIds: prev.skillIds.includes(skillId)
        ? prev.skillIds.filter(id => id !== skillId)
        : [...prev.skillIds, skillId]
    }));
  };

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <BookOpen className="w-5 h-5 text-indigo-400" />
              Learning Resources Governance (Phase 8)
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
              {filteredResources.length} Catalogs Governed
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Curate real learning materials, track engagement telemetry, verify quality standards, and map to required competencies.
          </p>
        </div>

        <button
          onClick={handleOpenCreate}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm transition shrink-0"
        >
          <Plus className="w-4 h-4" />
          Add Resource
        </button>
      </div>

      {/* Filters Bar */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div className="relative">
          <Search className="w-4 h-4 absolute left-3 top-2.5 text-slate-500" />
          <input
            type="text"
            placeholder="Search by title, provider, or URL..."
            value={searchTerm}
            onChange={e => setSearchTerm(e.target.value)}
            className="w-full pl-9 pr-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 placeholder-slate-500 focus:outline-none focus:border-indigo-500"
          />
        </div>

        <div>
          <select
            value={statusFilter}
            onChange={e => setStatusFilter(e.target.value)}
            className="w-full px-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Resource Statuses</option>
            <option value="ACTIVE">Active (Verified)</option>
            <option value="UNVERIFIED">Unverified</option>
            <option value="UNAVAILABLE">Unavailable</option>
            <option value="ARCHIVED">Archived Only</option>
          </select>
        </div>

        <div>
          <select
            value={typeFilter}
            onChange={e => setTypeFilter(e.target.value)}
            className="w-full px-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Formats</option>
            <option value="COURSE">Interactive Course</option>
            <option value="DOCUMENTATION">Official Documentation</option>
            <option value="TUTORIAL">Hands-on Tutorial</option>
            <option value="BOOK">Technical Book</option>
            <option value="VIDEO">Video Course</option>
            <option value="PROJECT">Hands-on Project</option>
            <option value="PRACTICE">Practice Lab</option>
            <option value="ARTICLE">Technical Article</option>
            <option value="REFERENCE">Reference</option>
          </select>
        </div>
      </div>

      {/* Resources Table */}
      <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
        <div className="overflow-x-auto">
          <table className="w-full text-left text-xs text-slate-300">
            <thead className="bg-slate-950/70 text-slate-400 font-semibold border-b border-slate-800 text-[11px] uppercase tracking-wider">
              <tr>
                <th className="py-3 px-4">Resource & Provider</th>
                <th className="py-3 px-3">Type & Level</th>
                <th className="py-3 px-3">Mapped Skills</th>
                <th className="py-3 px-3 text-center">Source & Verified</th>
                <th className="py-3 px-3 text-center">Status</th>
                <th className="py-3 px-4 text-right">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-800/60">
              {filteredResources.map((res) => {
                const isVerified = res.status === 'ACTIVE';
                const isArchived = res.status === 'ARCHIVED';
                const mappedIds = res.mappedSkillIds || res.skills?.map(s => s.skillId) || [];

                return (
                  <tr key={res.id} className="hover:bg-slate-850/50 transition">
                    <td className="py-3 px-4">
                      <div className="flex items-center gap-2">
                        <span className="font-semibold text-white">{res.title}</span>
                        <a 
                          href={res.url} 
                          target="_blank" 
                          rel="noopener noreferrer" 
                          className="text-slate-500 hover:text-indigo-400 transition"
                          title="Open external resource"
                        >
                          <ExternalLink className="w-3.5 h-3.5" />
                        </a>
                      </div>
                      <div className="text-[11px] text-slate-500 flex items-center gap-2 mt-0.5">
                        <span>{res.provider || 'Independent'}</span>
                        <span>&bull;</span>
                        <span className="font-mono">{res.accessType}</span>
                        <span>&bull;</span>
                        <span>{res.estimatedMinutes ? `${res.estimatedMinutes}m` : 'Self-paced'}</span>
                      </div>
                    </td>

                    <td className="py-3 px-3">
                      <div className="space-y-1">
                        <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-slate-800 text-slate-300 border border-slate-700">
                          {res.resourceType}
                        </span>
                        <div className="text-[10px] text-slate-400 uppercase font-mono tracking-wider">
                          {res.difficulty}
                        </div>
                      </div>
                    </td>

                    <td className="py-3 px-3">
                      <div className="flex flex-wrap gap-1 max-w-[220px]">
                        {mappedIds.length > 0 ? (
                          mappedIds.map((sid, idx) => {
                            const skillName = skills.find(s => s.id === sid)?.name || sid;
                            return (
                              <span 
                                key={idx} 
                                className="px-1.5 py-0.5 rounded text-[10px] bg-slate-950 border border-slate-800 text-slate-300 font-mono"
                              >
                                {skillName}
                              </span>
                            );
                          })
                        ) : (
                          <span className="text-[11px] text-slate-500 italic">None</span>
                        )}
                      </div>
                    </td>

                    <td className="py-3 px-3 text-center">
                      <div className="text-[11px] text-slate-300 font-mono">
                        <div>{res.source || 'CURATED'}</div>
                        <div className="text-[10px] text-slate-500">
                          {res.lastVerifiedAt ? new Date(res.lastVerifiedAt).toLocaleDateString() : 'Not verified'}
                        </div>
                      </div>
                    </td>

                    <td className="py-3 px-3 text-center">
                      {isVerified ? (
                        <span className="inline-flex items-center gap-1 text-[11px] text-emerald-400 font-medium">
                          <CheckCircle2 className="w-3.5 h-3.5" />
                          Active
                        </span>
                      ) : isArchived ? (
                        <span className="inline-flex items-center gap-1 text-[11px] text-slate-500 font-medium">
                          <Archive className="w-3.5 h-3.5" />
                          Archived
                        </span>
                      ) : (
                        <span className="inline-flex items-center gap-1 text-[11px] text-amber-400 font-medium">
                          {res.status}
                        </span>
                      )}
                    </td>

                    <td className="py-3 px-4 text-right">
                      <div className="flex items-center justify-end gap-1.5">
                        {!isVerified && !isArchived && (
                          <button
                            onClick={() => handleVerify(res.id)}
                            className="p-1.5 hover:bg-emerald-950/40 text-slate-400 hover:text-emerald-400 rounded transition"
                            title="Verify Resource"
                          >
                            <Check className="w-4 h-4" />
                          </button>
                        )}
                        <button
                          onClick={() => handleOpenEdit(res)}
                          className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded transition"
                          title="Edit Details"
                        >
                          <Edit3 className="w-4 h-4" />
                        </button>
                        {!isArchived ? (
                          <button
                            onClick={() => handleArchive(res.id)}
                            className="p-1.5 hover:bg-rose-950/40 text-slate-400 hover:text-rose-400 rounded transition"
                            title="Archive Resource"
                          >
                            <Archive className="w-4 h-4" />
                          </button>
                        ) : (
                          <button
                            onClick={() => handleVerify(res.id)}
                            className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-emerald-400 rounded transition"
                            title="Restore Resource"
                          >
                            <CheckCircle2 className="w-4 h-4" />
                          </button>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}

              {filteredResources.length === 0 && !isLoading && (
                <tr>
                  <td colSpan={6} className="py-8 text-center text-slate-500">
                    No learning resources found matching filters.
                  </td>
                </tr>
              )}
            </tbody>
          </table>
        </div>
      </div>

      {/* CREATE / EDIT MODAL */}
      {isModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl w-full max-w-lg p-5 shadow-2xl max-h-[90vh] overflow-y-auto">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <BookOpen className="w-4 h-4 text-indigo-400" />
                {editingResource ? 'Edit Learning Resource' : 'Add Governed Learning Resource'}
              </h3>
              <button onClick={() => setIsModalOpen(false)} className="text-slate-400 hover:text-white">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveResource} className="mt-4 space-y-3 text-xs">
              <div>
                <label className="block text-slate-400 mb-1">Title *</label>
                <input
                  type="text"
                  placeholder="e.g. Full Stack Open 2026, MIT OCW Distributed Systems"
                  value={formData.title}
                  onChange={e => setFormData({ ...formData, title: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                />
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Destination URL *</label>
                <input
                  type="url"
                  placeholder="https://..."
                  value={formData.url}
                  onChange={e => setFormData({ ...formData, url: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                />
              </div>

              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Provider *</label>
                  <input
                    type="text"
                    placeholder="e.g. University of Helsinki, Coursera, FreeCodeCamp"
                    value={formData.provider}
                    onChange={e => setFormData({ ...formData, provider: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    required
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Format Type</label>
                  <select
                    value={formData.resourceType}
                    onChange={e => setFormData({ ...formData, resourceType: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  >
                    <option value="COURSE">Interactive Course</option>
                    <option value="DOCUMENTATION">Official Docs</option>
                    <option value="TUTORIAL">Tutorial</option>
                    <option value="BOOK">Book</option>
                    <option value="VIDEO">Video</option>
                    <option value="PROJECT">Project</option>
                    <option value="PRACTICE">Practice</option>
                    <option value="ARTICLE">Article</option>
                    <option value="REFERENCE">Reference</option>
                  </select>
                </div>
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Description</label>
                <textarea
                  rows={2}
                  placeholder="Concise learning outcome summary..."
                  value={formData.description}
                  onChange={e => setFormData({ ...formData, description: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                />
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Difficulty</label>
                  <select
                    value={formData.difficulty}
                    onChange={e => setFormData({ ...formData, difficulty: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  >
                    <option value="BEGINNER">Beginner</option>
                    <option value="INTERMEDIATE">Intermediate</option>
                    <option value="ADVANCED">Advanced</option>
                    <option value="ALL_LEVELS">All Levels</option>
                  </select>
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Est. Minutes</label>
                  <input
                    type="number"
                    value={formData.estimatedMinutes}
                    onChange={e => setFormData({ ...formData, estimatedMinutes: Number(e.target.value) })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Access Type</label>
                  <select
                    value={formData.accessType}
                    onChange={e => setFormData({ ...formData, accessType: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  >
                    <option value="FREE">FREE</option>
                    <option value="PAID">PAID</option>
                    <option value="FREEMIUM">FREEMIUM</option>
                    <option value="UNKNOWN">UNKNOWN</option>
                  </select>
                </div>
              </div>

              {/* Mapped Skills Selection Multi-Select */}
              <div>
                <label className="block text-slate-400 mb-1">Associated Skill Competencies</label>
                <div className="p-3 bg-slate-950 border border-slate-800 rounded-lg max-h-36 overflow-y-auto space-y-1">
                  {skills.map(skill => {
                    const isSelected = formData.skillIds.includes(skill.id);
                    return (
                      <label 
                        key={skill.id} 
                        className={`flex items-center justify-between p-1.5 rounded cursor-pointer text-xs ${
                          isSelected ? 'bg-indigo-950/60 text-white' : 'hover:bg-slate-900 text-slate-400'
                        }`}
                      >
                        <span>{skill.name} ({skill.category})</span>
                        <input
                          type="checkbox"
                          checked={isSelected}
                          onChange={() => toggleSkillSelection(skill.id)}
                          className="rounded bg-slate-900 border-slate-800 text-indigo-600"
                        />
                      </label>
                    );
                  })}
                </div>
              </div>

              <div className="pt-3 border-t border-slate-800 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsModalOpen(false)}
                  className="px-3 py-1.5 text-xs text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm"
                >
                  {editingResource ? 'Save Changes' : 'Create Resource'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
