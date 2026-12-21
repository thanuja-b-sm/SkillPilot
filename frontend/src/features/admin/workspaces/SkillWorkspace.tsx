import React, { useState, useEffect } from 'react';
import { 
  Layers, 
  Search, 
  Plus, 
  CheckCircle2, 
  XCircle, 
  Trash2, 
  GitFork, 
  BarChart2, 
  BookOpen, 
  Briefcase, 
  AlertCircle, 
  X, 
  ChevronRight,
  ShieldAlert
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { SkillMeta, Career } from '../../../types';
import { SkillPrerequisite } from '../types/admin.types';
import { adminApi, SkillImpactData } from '../../../api';
import { useApp } from '../../../context/AppContext';

interface SkillWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const SkillWorkspace: React.FC<SkillWorkspaceProps> = ({ adminCenter }) => {
  const { 
    skills, 
    careers, 
    isLoadingMasterData, 
    createSkill, 
    updateSkill, 
    activateSkill, 
    deleteSkill, 
    getSkillPrerequisites, 
    addSkillPrerequisite, 
    removeSkillPrerequisite 
  } = adminCenter;

  const { showToast } = useApp();

  // Search & Filters
  const [searchTerm, setSearchTerm] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');

  // Selected Skill & Tabs
  const [selectedSkill, setSelectedSkill] = useState<SkillMeta | null>(null);
  const [activeTab, setActiveTab] = useState<'info' | 'prerequisites' | 'impact'>('info');

  // Drawer Sub-data
  const [prerequisites, setPrerequisites] = useState<SkillPrerequisite[]>([]);
  const [skillImpact, setSkillImpact] = useState<SkillImpactData | null>(null);
  const [isLoadingSubData, setIsLoadingSubData] = useState(false);

  // Prerequisite form state
  const [prereqSkillId, setPrereqSkillId] = useState('');
  const [prereqPriority, setPrereqPriority] = useState(1);

  // Modals / Forms
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [newSkillData, setNewSkillData] = useState({
    name: '',
    category: 'Technical',
    description: ''
  });

  const categories = Array.from(new Set(skills.map(s => s.category || 'General')));

  const filteredSkills = skills.filter(s => {
    const matchesSearch = s.name.toLowerCase().includes(searchTerm.toLowerCase()) ||
                          (s.description && s.description.toLowerCase().includes(searchTerm.toLowerCase()));
    const matchesCategory = categoryFilter === 'ALL' || s.category === categoryFilter;
    const matchesStatus = statusFilter === 'ALL' ||
                          (statusFilter === 'ACTIVE' ? s.isActive !== false : s.isActive === false);
    return matchesSearch && matchesCategory && matchesStatus;
  });

  // Load sub-data for selected skill
  useEffect(() => {
    if (!selectedSkill) return;

    let isMounted = true;
    setIsLoadingSubData(true);

    Promise.all([
      adminApi.getSkillPrerequisites(selectedSkill.id).catch(() => []),
      adminApi.getSkillImpact(selectedSkill.id).catch(() => null)
    ]).then(([prereqs, impact]) => {
      if (!isMounted) return;
      setPrerequisites(Array.isArray(prereqs) ? prereqs : []);
      setSkillImpact(impact);
      setIsLoadingSubData(false);
    });

    return () => {
      isMounted = false;
    };
  }, [selectedSkill]);

  // Keep selected skill in sync with master list
  useEffect(() => {
    if (selectedSkill) {
      const fresh = skills.find(s => s.id === selectedSkill.id);
      if (fresh) setSelectedSkill(fresh);
    }
  }, [skills]);

  const handleCreateSkill = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newSkillData.name.trim()) {
      showToast('Skill name is required.', 'error');
      return;
    }
    try {
      const created = await createSkill(newSkillData);
      setIsCreateModalOpen(false);
      setSelectedSkill(created);
      setActiveTab('info');
      setNewSkillData({ name: '', category: 'Technical', description: '' });
    } catch {
      // handled
    }
  };

  const handleAddPrerequisite = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedSkill || !prereqSkillId) return;

    if (prereqSkillId === selectedSkill.id) {
      showToast('A skill cannot be a prerequisite of itself.', 'error');
      return;
    }

    try {
      const added = await addSkillPrerequisite(selectedSkill.id, {
        prerequisiteSkillId: prereqSkillId,
        priorityOrder: prereqPriority
      });
      setPrerequisites(prev => [...prev, added]);
      setPrereqSkillId('');
      showToast('Prerequisite dependency added successfully.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Prerequisite addition rejected (Cycle or Duplicate)', 'error');
    }
  };

  const handleRemovePrerequisite = async (prereqId: string) => {
    if (!selectedSkill) return;
    try {
      await removeSkillPrerequisite(selectedSkill.id, prereqId);
      setPrerequisites(prev => prev.filter(p => p.prerequisiteSkillId !== prereqId));
      showToast('Prerequisite removed.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to remove prerequisite', 'error');
    }
  };

  // Find careers that require this skill
  const dependentCareers = selectedSkill
    ? careers.filter(c => c.requiredSkills?.some(r => r.skillId === selectedSkill.id))
    : [];

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <Layers className="w-5 h-5 text-indigo-400" />
              Skills & DAG Dependency Governance
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-emerald-950 text-emerald-300 border border-emerald-800">
              {skills.length} Governed Skills
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Governed competencies catalog, DAG prerequisites with cycle detection, and career requirement dependencies.
          </p>
        </div>

        <button
          onClick={() => setIsCreateModalOpen(true)}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm transition shrink-0"
        >
          <Plus className="w-4 h-4" />
          Create Skill
        </button>
      </div>

      {/* Filter and Search Bar */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div className="relative">
          <Search className="w-4 h-4 absolute left-3 top-2.5 text-slate-500" />
          <input
            type="text"
            placeholder="Search skills by name or description..."
            value={searchTerm}
            onChange={e => setSearchTerm(e.target.value)}
            className="w-full pl-9 pr-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 placeholder-slate-500 focus:outline-none focus:border-indigo-500"
          />
        </div>

        <div>
          <select
            value={categoryFilter}
            onChange={e => setCategoryFilter(e.target.value)}
            className="w-full px-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Categories ({skills.length})</option>
            {categories.map(cat => (
              <option key={cat} value={cat}>{cat}</option>
            ))}
          </select>
        </div>

        <div>
          <select
            value={statusFilter}
            onChange={e => setStatusFilter(e.target.value as any)}
            className="w-full px-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 focus:outline-none focus:border-indigo-500"
          >
            <option value="ALL">All Statuses</option>
            <option value="ACTIVE">Active Only</option>
            <option value="INACTIVE">Deactivated Only</option>
          </select>
        </div>
      </div>

      {/* Main Table + Drawer Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Skills Table */}
        <div className={`${selectedSkill ? 'lg:col-span-6' : 'lg:col-span-12'} transition-all duration-200`}>
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-300">
                <thead className="bg-slate-950/70 text-slate-400 font-semibold border-b border-slate-800 text-[11px] uppercase tracking-wider">
                  <tr>
                    <th className="py-3 px-4">Skill Name</th>
                    <th className="py-3 px-3">Category</th>
                    <th className="py-3 px-3 text-center">Status</th>
                    <th className="py-3 px-4 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {filteredSkills.map(s => {
                    const isSelected = selectedSkill?.id === s.id;
                    return (
                      <tr
                        key={s.id}
                        onClick={() => setSelectedSkill(s)}
                        className={`hover:bg-slate-800/40 cursor-pointer transition ${
                          isSelected ? 'bg-indigo-950/30 border-l-2 border-indigo-500' : ''
                        }`}
                      >
                        <td className="py-3 px-4">
                          <div className="font-semibold text-white">{s.name}</div>
                          <div className="text-[11px] text-slate-500 font-mono line-clamp-1">{s.description || 'No description'}</div>
                        </td>
                        <td className="py-3 px-3">
                          <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-slate-800 text-slate-300 border border-slate-700">
                            {s.category}
                          </span>
                        </td>
                        <td className="py-3 px-3 text-center">
                          {s.isActive !== false ? (
                            <span className="inline-flex items-center gap-1 text-[11px] text-emerald-400 font-medium">
                              <CheckCircle2 className="w-3.5 h-3.5" />
                              Active
                            </span>
                          ) : (
                            <span className="inline-flex items-center gap-1 text-[11px] text-slate-500 font-medium">
                              <XCircle className="w-3.5 h-3.5" />
                              Inactive
                            </span>
                          )}
                        </td>
                        <td className="py-3 px-4 text-right" onClick={e => e.stopPropagation()}>
                          <button
                            onClick={() => setSelectedSkill(s)}
                            className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded transition"
                            title="Inspect Skill & Prerequisites"
                          >
                            <ChevronRight className="w-4 h-4" />
                          </button>
                        </td>
                      </tr>
                    );
                  })}

                  {filteredSkills.length === 0 && (
                    <tr>
                      <td colSpan={4} className="py-8 text-center text-slate-500">
                        No skills match your search criteria.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Selected Skill Deep Inspector Drawer */}
        {selectedSkill && (
          <div className="lg:col-span-6 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-md flex flex-col">
            <div className="p-4 bg-slate-950/80 border-b border-slate-800 flex items-start justify-between gap-3">
              <div>
                <div className="flex items-center gap-2">
                  <h3 className="text-base font-bold text-white">{selectedSkill.name}</h3>
                  <span className="px-2 py-0.5 text-[10px] font-medium rounded bg-slate-800 text-slate-300 border border-slate-700">
                    {selectedSkill.category}
                  </span>
                </div>
                <p className="text-xs text-slate-400 mt-1 line-clamp-1">{selectedSkill.description || 'No description provided.'}</p>
              </div>

              <button
                onClick={() => setSelectedSkill(null)}
                className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded transition"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            {/* Tab Strip */}
            <div className="flex overflow-x-auto border-b border-slate-800 bg-slate-950/40 text-xs">
              <button
                onClick={() => setActiveTab('info')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition ${
                  activeTab === 'info' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Details & State
              </button>
              <button
                onClick={() => setActiveTab('prerequisites')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-1.5 ${
                  activeTab === 'prerequisites' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Prerequisites (DAG)
                <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-slate-800 text-slate-300">
                  {prerequisites.length}
                </span>
              </button>
              <button
                onClick={() => setActiveTab('impact')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-1.5 ${
                  activeTab === 'impact' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Downstream Careers
                <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-slate-800 text-slate-300">
                  {dependentCareers.length}
                </span>
              </button>
            </div>

            {/* Tab Contents */}
            <div className="p-4 space-y-4 max-h-[520px] overflow-y-auto">
              {/* TAB 1: DETAILS */}
              {activeTab === 'info' && (
                <div className="space-y-4">
                  <div className="text-xs">
                    <label className="block text-slate-400 mb-1">Skill Name</label>
                    <input
                      type="text"
                      value={selectedSkill.name}
                      onChange={e => setSelectedSkill({ ...selectedSkill, name: e.target.value })}
                      className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    />
                  </div>

                  <div className="text-xs">
                    <label className="block text-slate-400 mb-1">Category</label>
                    <input
                      type="text"
                      value={selectedSkill.category || ''}
                      onChange={e => setSelectedSkill({ ...selectedSkill, category: e.target.value })}
                      className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    />
                  </div>

                  <div className="text-xs">
                    <label className="block text-slate-400 mb-1">Description</label>
                    <textarea
                      rows={3}
                      value={selectedSkill.description || ''}
                      onChange={e => setSelectedSkill({ ...selectedSkill, description: e.target.value })}
                      className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    />
                  </div>

                  <div className="pt-3 border-t border-slate-800 flex items-center justify-between">
                    <div>
                      {selectedSkill.isActive !== false ? (
                        <button
                          type="button"
                          onClick={() => deleteSkill(selectedSkill.id)}
                          className="px-3 py-1.5 text-xs font-medium text-rose-400 bg-rose-950/30 hover:bg-rose-900/40 rounded-lg border border-rose-900/50"
                        >
                          Deactivate Skill
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => activateSkill(selectedSkill.id)}
                          className="px-3 py-1.5 text-xs font-medium text-emerald-400 bg-emerald-950/30 hover:bg-emerald-900/40 rounded-lg border border-emerald-900/50"
                        >
                          Activate Skill
                        </button>
                      )}
                    </div>

                    <button
                      type="button"
                      onClick={() => updateSkill(selectedSkill.id, {
                        name: selectedSkill.name,
                        category: selectedSkill.category,
                        description: selectedSkill.description
                      })}
                      className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm"
                    >
                      Save Skill Changes
                    </button>
                  </div>
                </div>
              )}

              {/* TAB 2: PREREQUISITES (DAG) */}
              {activeTab === 'prerequisites' && (
                <div className="space-y-4">
                  {/* DAG Safety Banner */}
                  <div className="bg-indigo-950/40 border border-indigo-800/60 rounded-lg p-3 text-xs text-indigo-300 flex items-start gap-2.5">
                    <GitFork className="w-4 h-4 text-indigo-400 shrink-0 mt-0.5" />
                    <div>
                      <div className="font-semibold text-white">Directed Acyclic Graph (DAG) Protection Active</div>
                      <div className="text-[11px] text-indigo-300/80 mt-0.5">
                        Skill dependencies are validated server-side with reachability BFS. Circular dependencies (A &rarr; B &rarr; A) are rejected automatically with HTTP 400.
                      </div>
                    </div>
                  </div>

                  {/* Add Prerequisite Form */}
                  <form onSubmit={handleAddPrerequisite} className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 space-y-2 text-xs">
                    <div className="font-semibold text-slate-200 mb-1">Add Required Prerequisite</div>
                    <div className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                      <div className="sm:col-span-8">
                        <select
                          value={prereqSkillId}
                          onChange={e => setPrereqSkillId(e.target.value)}
                          className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                          required
                        >
                          <option value="">Select prerequisite skill...</option>
                          {skills
                            .filter(s => s.id !== selectedSkill.id)
                            .map(s => (
                              <option key={s.id} value={s.id}>{s.name} ({s.category})</option>
                            ))}
                        </select>
                      </div>

                      <div className="sm:col-span-4 text-right">
                        <button
                          type="submit"
                          className="w-full py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold"
                        >
                          Add Dependency
                        </button>
                      </div>
                    </div>
                  </form>

                  {/* Current Prerequisites List */}
                  <div className="space-y-2">
                    {prerequisites.map(p => {
                      const prereqSkill = skills.find(s => s.id === p.prerequisiteSkillId);
                      const name = prereqSkill ? prereqSkill.name : p.prerequisiteSkillName || p.prerequisiteSkillId;
                      return (
                        <div key={p.id || p.prerequisiteSkillId} className="p-2.5 bg-slate-950/40 border border-slate-800/80 rounded-lg flex items-center justify-between text-xs">
                          <div className="flex items-center gap-2">
                            <span className="font-semibold text-slate-200">{name}</span>
                            {prereqSkill?.category && (
                              <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-800 text-slate-400">
                                {prereqSkill.category}
                              </span>
                            )}
                          </div>

                          <button
                            onClick={() => handleRemovePrerequisite(p.prerequisiteSkillId)}
                            className="p-1 text-slate-500 hover:text-rose-400 rounded transition"
                            title="Remove prerequisite"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      );
                    })}

                    {prerequisites.length === 0 && (
                      <div className="py-6 text-center text-slate-500 text-xs">
                        No prerequisite dependencies configured for this skill.
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* TAB 3: DOWNSTREAM IMPACT */}
              {activeTab === 'impact' && (
                <div className="space-y-4">
                  <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800">
                    <div className="text-xs font-semibold text-slate-200 mb-2 flex items-center gap-2">
                      <Briefcase className="w-4 h-4 text-indigo-400" />
                      Target Careers Requiring {selectedSkill.name}
                    </div>

                    <div className="space-y-2 mt-2">
                      {dependentCareers.map(c => {
                        const req = c.requiredSkills?.find(r => r.skillId === selectedSkill.id);
                        return (
                          <div key={c.id} className="p-2.5 bg-slate-900 rounded border border-slate-800/80 flex items-center justify-between text-xs">
                            <div>
                              <div className="font-semibold text-slate-200">{c.title}</div>
                              <div className="text-[10px] text-slate-500">{c.category}</div>
                            </div>
                            <div className="flex items-center gap-2">
                              <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                                req?.isEssential ? 'bg-rose-950/60 text-rose-300 border border-rose-900/60' : 'bg-slate-800 text-slate-300'
                              }`}>
                                {req?.isEssential ? 'Essential' : 'Supporting'}
                              </span>
                              <span className="font-mono text-slate-400">
                                Lvl {req?.requiredLevel}/5
                              </span>
                            </div>
                          </div>
                        );
                      })}

                      {dependentCareers.length === 0 && (
                        <div className="py-4 text-center text-slate-500 text-xs">
                          No careers currently list this skill in their requirements.
                        </div>
                      )}
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {/* CREATE SKILL MODAL */}
      {isCreateModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl w-full max-w-md p-5 shadow-2xl">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <Layers className="w-4 h-4 text-indigo-400" />
                Add Competency to Catalog
              </h3>
              <button onClick={() => setIsCreateModalOpen(false)} className="text-slate-400 hover:text-white">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateSkill} className="mt-4 space-y-3 text-xs">
              <div>
                <label className="block text-slate-400 mb-1">Skill Name *</label>
                <input
                  type="text"
                  placeholder="e.g. GraphQL, Kubernetes, Rust"
                  value={newSkillData.name}
                  onChange={e => setNewSkillData({ ...newSkillData, name: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                />
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Category</label>
                <input
                  type="text"
                  value={newSkillData.category}
                  onChange={e => setNewSkillData({ ...newSkillData, category: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                />
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Description</label>
                <textarea
                  rows={2}
                  placeholder="Competency description and learning goals..."
                  value={newSkillData.description}
                  onChange={e => setNewSkillData({ ...newSkillData, description: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                />
              </div>

              <div className="pt-3 border-t border-slate-800 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsCreateModalOpen(false)}
                  className="px-3 py-1.5 text-xs text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm"
                >
                  Create Skill
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
