import React, { useState, useEffect } from 'react';
import { 
  Briefcase, 
  Search, 
  Plus, 
  CheckCircle2, 
  XCircle, 
  Edit3, 
  Trash2, 
  Sparkles, 
  GraduationCap, 
  Repeat, 
  BarChart2, 
  Sliders, 
  X,
  Loader2,
  ChevronRight,
  ShieldAlert,
  ArrowRight
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { Career, SkillMeta } from '../../../types';
import { 
  CareerOrientationProfile, 
  CareerEducationProfile, 
  CareerTransferableRole 
} from '../types/admin.types';
import { adminApi, CareerImpactData } from '../../../api';
import { useApp } from '../../../context/AppContext';

interface CareerWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const CareerWorkspace: React.FC<CareerWorkspaceProps> = ({ adminCenter }) => {
  const { 
    careers, 
    skills, 
    isLoadingMasterData, 
    createCareer, 
    updateCareer, 
    activateCareer, 
    deleteCareer, 
    addCareerRequirement, 
    deleteCareerRequirement 
  } = adminCenter;

  const { showToast } = useApp();

  // Filters & Search
  const [searchTerm, setSearchTerm] = useState('');
  const [categoryFilter, setCategoryFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');

  // Selected Career Drawer & Active Tab
  const [selectedCareer, setSelectedCareer] = useState<Career | null>(null);
  const [activeTab, setActiveTab] = useState<'info' | 'requirements' | 'orientation' | 'education' | 'transferable' | 'impact'>('info');

  // Drawer Sub-data
  const [orientationProfiles, setOrientationProfiles] = useState<CareerOrientationProfile[]>([]);
  const [educationProfiles, setEducationProfiles] = useState<CareerEducationProfile[]>([]);
  const [transferableRoles, setTransferableRoles] = useState<CareerTransferableRole[]>([]);
  const [careerImpact, setCareerImpact] = useState<CareerImpactData | null>(null);
  const [isLoadingSubData, setIsLoadingSubData] = useState(false);

  // Modals / Forms
  const [isCreateModalOpen, setIsCreateModalOpen] = useState(false);
  const [newCareerData, setNewCareerData] = useState({
    id: '',
    title: '',
    category: 'Software Engineering',
    description: '',
    typicalRolesText: '',
    recommendedPrerequisitesText: ''
  });

  // Requirement form state
  const [reqSkillId, setReqSkillId] = useState('');
  const [reqLevel, setReqLevel] = useState(3);
  const [reqIsEssential, setReqIsEssential] = useState(true);

  // Orientation form state
  const [oriDimension, setOriDimension] = useState('ANALYTICAL');
  const [oriLevel, setOriLevel] = useState(4);
  const [oriWeight, setOriWeight] = useState(1);

  // Education form state
  const [eduField, setEduField] = useState('');
  const [eduTier, setEduTier] = useState('PRIMARY');
  const [eduScore, setEduScore] = useState(1.0);

  // Transferable form state
  const [transSource, setTransSource] = useState('');
  const [transCoeff, setTransCoeff] = useState(0.75);
  const [transRationale, setTransRationale] = useState('');

  // Categories extraction
  const categories = Array.from(new Set(careers.map(c => c.category || 'General')));

  // Filtered list
  const filteredCareers = careers.filter(c => {
    const matchesSearch = c.title.toLowerCase().includes(searchTerm.toLowerCase()) ||
                          c.id.toLowerCase().includes(searchTerm.toLowerCase()) ||
                          (c.description && c.description.toLowerCase().includes(searchTerm.toLowerCase()));
    const matchesCategory = categoryFilter === 'ALL' || c.category === categoryFilter;
    const matchesStatus = statusFilter === 'ALL' || 
                          (statusFilter === 'ACTIVE' ? c.isActive !== false : c.isActive === false);
    return matchesSearch && matchesCategory && matchesStatus;
  });

  // Load sub-data whenever selected career changes
  useEffect(() => {
    if (!selectedCareer) return;

    let isMounted = true;
    setIsLoadingSubData(true);

    Promise.all([
      adminApi.getCareerOrientation(selectedCareer.id).catch(() => []),
      adminApi.getCareerEducation(selectedCareer.id).catch(() => []),
      adminApi.getCareerTransferableRoles(selectedCareer.id).catch(() => []),
      adminApi.getCareerImpact(selectedCareer.id).catch(() => null)
    ]).then(([ori, edu, trans, imp]) => {
      if (!isMounted) return;
      setOrientationProfiles(Array.isArray(ori) ? ori : []);
      setEducationProfiles(Array.isArray(edu) ? edu : []);
      setTransferableRoles(Array.isArray(trans) ? trans : []);
      setCareerImpact(imp);
      setIsLoadingSubData(false);
    });

    return () => {
      isMounted = false;
    };
  }, [selectedCareer]);

  // Keep selected career updated when master career list updates
  useEffect(() => {
    if (selectedCareer) {
      const fresh = careers.find(c => c.id === selectedCareer.id);
      if (fresh) setSelectedCareer(fresh);
    }
  }, [careers]);

  const handleCreateCareer = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!newCareerData.title.trim() || !newCareerData.category.trim() || !newCareerData.description.trim()) {
      showToast('Career title, category, and description are required.', 'error');
      return;
    }
    try {
      const typicalRoles = newCareerData.typicalRolesText
        .split(',')
        .map(s => s.trim())
        .filter(Boolean);
      const recommendedPrerequisites = newCareerData.recommendedPrerequisitesText
        .split(',')
        .map(s => s.trim())
        .filter(Boolean);

      const created = await createCareer({
        id: newCareerData.id.trim() || undefined,
        title: newCareerData.title.trim(),
        category: newCareerData.category.trim(),
        description: newCareerData.description.trim(),
        typicalRoles,
        recommendedPrerequisites
      });
      setIsCreateModalOpen(false);
      setSelectedCareer(created);
      setActiveTab('info');
      setNewCareerData({
        id: '',
        title: '',
        category: 'Software Engineering',
        description: '',
        typicalRolesText: '',
        recommendedPrerequisitesText: ''
      });
    } catch {
      // toast shown in hook
    }
  };

  const handleAddRequirement = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedCareer || !reqSkillId) return;
    try {
      await addCareerRequirement(selectedCareer.id, {
        skillId: reqSkillId,
        requiredLevel: reqLevel,
        isEssential: reqIsEssential
      });
      setReqSkillId('');
    } catch {
      // toast handled
    }
  };

  const handleAddOrientation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedCareer) return;
    try {
      const added = await adminApi.addCareerOrientation(selectedCareer.id, {
        dimension: oriDimension,
        expectedLevel: oriLevel,
        importanceWeight: oriWeight
      });
      setOrientationProfiles(prev => [...prev.filter(p => p.dimension !== oriDimension), added]);
      showToast(`Orientation dimension '${oriDimension}' added.`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save orientation', 'error');
    }
  };

  const handleDeleteOrientation = async (id: string) => {
    try {
      await adminApi.deleteCareerOrientation(id);
      setOrientationProfiles(prev => prev.filter(p => p.id !== id));
      showToast('Orientation dimension removed.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to remove orientation', 'error');
    }
  };

  const handleAddEducation = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedCareer || !eduField) return;
    try {
      const added = await adminApi.addCareerEducation(selectedCareer.id, {
        fieldOfStudy: eduField,
        relevanceTier: eduTier,
        relevanceScore: eduScore
      });
      setEducationProfiles(prev => [...prev, added]);
      setEduField('');
      showToast(`Education profile '${eduField}' added.`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save education profile', 'error');
    }
  };

  const handleDeleteEducation = async (id: string) => {
    try {
      await adminApi.deleteCareerEducation(id);
      setEducationProfiles(prev => prev.filter(p => p.id !== id));
      showToast('Education profile removed.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to remove education profile', 'error');
    }
  };

  const handleAddTransferable = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedCareer || !transSource) return;
    try {
      const added = await adminApi.addCareerTransferableRole(selectedCareer.id, {
        sourceRole: transSource,
        transferCoefficient: transCoeff,
        rationale: transRationale
      });
      setTransferableRoles(prev => [...prev, added]);
      setTransSource('');
      setTransRationale('');
      showToast(`Transferable role '${transSource}' added.`, 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save transferable role', 'error');
    }
  };

  const handleDeleteTransferable = async (id: string) => {
    try {
      await adminApi.deleteCareerTransferableRole(id);
      setTransferableRoles(prev => prev.filter(p => p.id !== id));
      showToast('Transferable role removed.', 'success');
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to remove transferable role', 'error');
    }
  };

  return (
    <div className="space-y-6">
      {/* Header & Actions Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <h2 className="text-lg font-bold text-white flex items-center gap-2">
            <Briefcase className="w-5 h-5 text-indigo-400" />
            Careers Master Data Governance
          </h2>
          <p className="text-xs text-slate-400 mt-0.5">
            Manage target career archetypes, required skill thresholds, work-style orientation, and education baselines.
          </p>
        </div>

        <button
          onClick={() => setIsCreateModalOpen(true)}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm transition shrink-0"
        >
          <Plus className="w-4 h-4" />
          Create Career
        </button>
      </div>

      {/* Filter & Search Bar */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
        <div className="relative">
          <Search className="w-4 h-4 absolute left-3 top-2.5 text-slate-500" />
          <input
            type="text"
            placeholder="Search by title, ID, or description..."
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
            <option value="ALL">All Categories ({careers.length})</option>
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

      {/* Main Careers Table & Drawer Layout */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-6 items-start">
        {/* Table Column */}
        <div className={`${selectedCareer ? 'lg:col-span-6' : 'lg:col-span-12'} transition-all duration-200`}>
          <div className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-sm">
            <div className="overflow-x-auto">
              <table className="w-full text-left text-xs text-slate-300">
                <thead className="bg-slate-950/70 text-slate-400 font-semibold border-b border-slate-800 text-[11px] uppercase tracking-wider">
                  <tr>
                    <th className="py-3 px-4">Career</th>
                    <th className="py-3 px-3">Category</th>
                    <th className="py-3 px-3 text-center">Reqs</th>
                    <th className="py-3 px-3 text-center">Status</th>
                    <th className="py-3 px-4 text-right">Action</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-slate-800/60">
                  {filteredCareers.map((c) => {
                    const isSelected = selectedCareer?.id === c.id;
                    const reqCount = c.requiredSkills?.length || 0;
                    const essentialCount = c.requiredSkills?.filter(r => r.isEssential).length || 0;

                    return (
                      <tr 
                        key={c.id} 
                        onClick={() => setSelectedCareer(c)}
                        className={`hover:bg-slate-800/40 cursor-pointer transition ${
                          isSelected ? 'bg-indigo-950/30 border-l-2 border-indigo-500' : ''
                        }`}
                      >
                        <td className="py-3 px-4">
                          <div className="font-semibold text-white">{c.title}</div>
                          <div className="text-[11px] text-slate-500 font-mono">{c.id}</div>
                        </td>
                        <td className="py-3 px-3">
                          <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-slate-800 text-slate-300 border border-slate-700">
                            {c.category}
                          </span>
                        </td>
                        <td className="py-3 px-3 text-center">
                          <span className="font-mono font-medium text-slate-300" title={`${essentialCount} Essential, ${reqCount - essentialCount} Supporting`}>
                            {reqCount}
                          </span>
                        </td>
                        <td className="py-3 px-3 text-center">
                          {c.isActive !== false ? (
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
                            onClick={() => setSelectedCareer(c)}
                            className="p-1.5 hover:bg-slate-800 text-slate-400 hover:text-white rounded transition"
                            title="Inspect Deep Configuration"
                          >
                            <ChevronRight className="w-4 h-4" />
                          </button>
                        </td>
                      </tr>
                    );
                  })}

                  {filteredCareers.length === 0 && (
                    <tr>
                      <td colSpan={5} className="py-8 text-center text-slate-500">
                        No careers found matching your criteria.
                      </td>
                    </tr>
                  )}
                </tbody>
              </table>
            </div>
          </div>
        </div>

        {/* Selected Career Deep Inspector Drawer */}
        {selectedCareer && (
          <div className="lg:col-span-6 bg-slate-900 border border-slate-800 rounded-xl overflow-hidden shadow-md flex flex-col">
            {/* Drawer Top Header */}
            <div className="p-4 bg-slate-950/80 border-b border-slate-800 flex items-start justify-between gap-3">
              <div>
                <div className="flex items-center gap-2">
                  <h3 className="text-base font-bold text-white">{selectedCareer.title}</h3>
                  <span className="px-2 py-0.5 text-[10px] font-mono font-medium rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
                    {selectedCareer.id}
                  </span>
                </div>
                <p className="text-xs text-slate-400 mt-1 line-clamp-1">{selectedCareer.description || 'No description provided.'}</p>
              </div>

              <button
                onClick={() => setSelectedCareer(null)}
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
                Basic Details
              </button>
              <button
                onClick={() => setActiveTab('requirements')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-1.5 ${
                  activeTab === 'requirements' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Skill Requirements
                <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-slate-800 text-slate-300">
                  {selectedCareer.requiredSkills?.length || 0}
                </span>
              </button>
              <button
                onClick={() => setActiveTab('orientation')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-1.5 ${
                  activeTab === 'orientation' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Orientation (7D)
                <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-slate-800 text-slate-300">
                  {orientationProfiles.length}
                </span>
              </button>
              <button
                onClick={() => setActiveTab('education')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-1.5 ${
                  activeTab === 'education' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Education
                <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-slate-800 text-slate-300">
                  {educationProfiles.length}
                </span>
              </button>
              <button
                onClick={() => setActiveTab('transferable')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition flex items-center gap-1.5 ${
                  activeTab === 'transferable' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Transferable
                <span className="px-1.5 py-0.2 rounded-full text-[10px] bg-slate-800 text-slate-300">
                  {transferableRoles.length}
                </span>
              </button>
              <button
                onClick={() => setActiveTab('impact')}
                className={`px-3 py-2.5 font-medium border-b-2 whitespace-nowrap transition ${
                  activeTab === 'impact' ? 'border-indigo-500 text-white' : 'border-transparent text-slate-400 hover:text-slate-200'
                }`}
              >
                Impact Telemetry
              </button>
            </div>

            {/* Tab Contents */}
            <div className="p-4 space-y-4 max-h-[520px] overflow-y-auto">
              {/* TAB 1: BASIC DETAILS */}
              {activeTab === 'info' && (
                <div className="space-y-4">
                  <div className="grid grid-cols-2 gap-3 text-xs">
                    <div>
                      <label className="block text-slate-400 mb-1">Career ID</label>
                      <input 
                        type="text" 
                        value={selectedCareer.id} 
                        readOnly
                        className="w-full px-3 py-2 bg-slate-950/60 border border-slate-800 rounded-lg text-slate-400 font-mono"
                      />
                    </div>
                    <div>
                      <label className="block text-slate-400 mb-1">Category *</label>
                      <input 
                        type="text" 
                        value={selectedCareer.category || ''} 
                        onChange={e => setSelectedCareer({ ...selectedCareer, category: e.target.value })}
                        className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                      />
                    </div>
                  </div>

                  <div className="text-xs">
                    <label className="block text-slate-400 mb-1">Title *</label>
                    <input 
                      type="text" 
                      value={selectedCareer.title} 
                      onChange={e => setSelectedCareer({ ...selectedCareer, title: e.target.value })}
                      className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    />
                  </div>

                  <div className="text-xs">
                    <label className="block text-slate-400 mb-1">Description *</label>
                    <textarea 
                      rows={3}
                      value={selectedCareer.description || ''} 
                      onChange={e => setSelectedCareer({ ...selectedCareer, description: e.target.value })}
                      className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    />
                  </div>

                  <div className="grid grid-cols-1 sm:grid-cols-2 gap-3 text-xs">
                    <div>
                      <label className="block text-slate-400 mb-1">Typical Roles (comma-separated)</label>
                      <input 
                        type="text" 
                        value={(selectedCareer.typicalRoles || []).join(', ')} 
                        onChange={e => setSelectedCareer({
                          ...selectedCareer,
                          typicalRoles: e.target.value.split(',').map(v => v.trim()).filter(Boolean)
                        })}
                        className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                      />
                    </div>
                    <div>
                      <label className="block text-slate-400 mb-1">Recommended Prerequisites (comma-separated)</label>
                      <input 
                        type="text" 
                        value={(selectedCareer.recommendedPrerequisites || []).join(', ')} 
                        onChange={e => setSelectedCareer({
                          ...selectedCareer,
                          recommendedPrerequisites: e.target.value.split(',').map(v => v.trim()).filter(Boolean)
                        })}
                        className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                      />
                    </div>
                  </div>

                  <div className="pt-3 border-t border-slate-800 flex items-center justify-between">
                    <div>
                      {selectedCareer.isActive !== false ? (
                        <button
                          type="button"
                          onClick={() => deleteCareer(selectedCareer.id)}
                          className="px-3 py-1.5 text-xs font-medium text-rose-400 bg-rose-950/30 hover:bg-rose-900/40 rounded-lg border border-rose-900/50"
                        >
                          Deactivate Career
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => activateCareer(selectedCareer.id)}
                          className="px-3 py-1.5 text-xs font-medium text-emerald-400 bg-emerald-950/30 hover:bg-emerald-900/40 rounded-lg border border-emerald-900/50"
                        >
                          Activate Career
                        </button>
                      )}
                    </div>

                    <button
                      type="button"
                      onClick={() => updateCareer(selectedCareer.id, selectedCareer)}
                      className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm"
                    >
                      Save Career Changes
                    </button>
                  </div>
                </div>
              )}

              {/* TAB 2: SKILL REQUIREMENTS */}
              {activeTab === 'requirements' && (
                <div className="space-y-4">
                  {/* Add Requirement inline form */}
                  <form onSubmit={handleAddRequirement} className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 space-y-2 text-xs">
                    <div className="font-semibold text-slate-200 mb-1">Add Required Skill Threshold</div>
                    <div className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                      <div className="sm:col-span-6">
                        <select
                          value={reqSkillId}
                          onChange={e => setReqSkillId(e.target.value)}
                          className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                          required
                        >
                          <option value="">Select skill from catalog...</option>
                          {skills.map(s => (
                            <option key={s.id} value={s.id}>{s.name} ({s.category})</option>
                          ))}
                        </select>
                      </div>

                      <div className="sm:col-span-3">
                        <select
                          value={reqLevel}
                          onChange={e => setReqLevel(Number(e.target.value))}
                          className="w-full px-2 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                        >
                          <option value={1}>Lvl 1 - Novice</option>
                          <option value={2}>Lvl 2 - Beginner</option>
                          <option value={3}>Lvl 3 - Intermediate</option>
                          <option value={4}>Lvl 4 - Advanced</option>
                          <option value={5}>Lvl 5 - Expert</option>
                        </select>
                      </div>

                      <div className="sm:col-span-3 flex items-center justify-between">
                        <label className="flex items-center gap-1.5 cursor-pointer text-slate-300">
                          <input
                            type="checkbox"
                            checked={reqIsEssential}
                            onChange={e => setReqIsEssential(e.target.checked)}
                            className="rounded bg-slate-900 border-slate-800 text-indigo-600"
                          />
                          Essential
                        </label>
                        <button
                          type="submit"
                          className="px-2.5 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold"
                        >
                          Add
                        </button>
                      </div>
                    </div>
                  </form>

                  {/* Requirements List */}
                  <div className="space-y-2">
                    {selectedCareer.requiredSkills?.map(req => {
                      const skillObj = skills.find(s => s.id === req.skillId);
                      const skillName = skillObj ? skillObj.name : req.skillName || req.skillId;
                      return (
                        <div key={req.id || req.skillId} className="p-2.5 bg-slate-950/40 border border-slate-800/80 rounded-lg flex items-center justify-between gap-3 text-xs">
                          <div className="flex items-center gap-2.5">
                            <span className={`px-2 py-0.5 rounded text-[10px] font-semibold ${
                              req.isEssential 
                                ? 'bg-rose-950/60 text-rose-300 border border-rose-900/60' 
                                : 'bg-slate-800 text-slate-300 border border-slate-700'
                            }`}>
                              {req.isEssential ? 'Essential' : 'Supporting'}
                            </span>
                            <span className="font-semibold text-slate-200">{skillName}</span>
                          </div>

                          <div className="flex items-center gap-3">
                            <span className="font-mono text-slate-400">
                              Required Level: <strong className="text-indigo-400">{req.requiredLevel} / 5</strong>
                            </span>
                            {req.id && (
                              <button
                                onClick={() => deleteCareerRequirement(req.id!)}
                                className="p-1 text-slate-500 hover:text-rose-400 rounded transition"
                                title="Delete requirement"
                              >
                                <Trash2 className="w-3.5 h-3.5" />
                              </button>
                            )}
                          </div>
                        </div>
                      );
                    })}

                    {(!selectedCareer.requiredSkills || selectedCareer.requiredSkills.length === 0) && (
                      <div className="py-6 text-center text-slate-500 text-xs">
                        No skill requirements configured for this career.
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* TAB 3: ORIENTATION DIMENSIONS (7D) */}
              {activeTab === 'orientation' && (
                <div className="space-y-4">
                  <form onSubmit={handleAddOrientation} className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 space-y-2 text-xs">
                    <div className="font-semibold text-slate-200 mb-1">Set 7D Orientation Dimension</div>
                    <div className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                      <div className="sm:col-span-5">
                        <select
                          value={oriDimension}
                          onChange={e => setOriDimension(e.target.value)}
                          className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                        >
                          {[
                            { value: 'ANALYTICAL', label: 'Analytical' },
                            { value: 'SYSTEMS', label: 'Systems' },
                            { value: 'CREATIVE', label: 'Creative' },
                            { value: 'PEOPLE', label: 'People' },
                            { value: 'STRUCTURED_EXECUTION', label: 'Structured Execution' },
                            { value: 'EXPLORATORY', label: 'Exploratory' },
                            { value: 'LEADERSHIP_OWNERSHIP', label: 'Leadership & Ownership' }
                          ].map(d => (
                            <option key={d.value} value={d.value}>{d.label}</option>
                          ))}
                        </select>
                      </div>

                      <div className="sm:col-span-4 flex items-center gap-2">
                        <span className="text-slate-400 text-[11px] whitespace-nowrap">Level (1-5):</span>
                        <input
                          type="number"
                          step="1"
                          min="1"
                          max="5"
                          value={oriLevel}
                          onChange={e => setOriLevel(Math.max(1, Math.min(5, Number(e.target.value))))}
                          className="w-full px-2 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs font-mono"
                        />
                      </div>

                      <div className="sm:col-span-3 text-right">
                        <button
                          type="submit"
                          className="w-full py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold"
                        >
                          Save
                        </button>
                      </div>
                    </div>
                  </form>

                  <div className="space-y-2">
                    {orientationProfiles.map(p => (
                      <div key={p.id} className="p-2.5 bg-slate-950/40 border border-slate-800/80 rounded-lg flex items-center justify-between text-xs">
                        <div className="flex items-center gap-2">
                          <Sliders className="w-3.5 h-3.5 text-cyan-400" />
                          <span className="font-semibold text-slate-200">{p.dimension}</span>
                        </div>
                        <div className="flex items-center gap-3">
                          <span className="font-mono text-cyan-300 font-semibold">
                            {p.expectedLevel <= 5 ? `Lvl ${p.expectedLevel} / 5` : `${p.expectedLevel}%`}
                          </span>
                          <button
                            onClick={() => handleDeleteOrientation(p.id)}
                            className="p-1 text-slate-500 hover:text-rose-400 rounded transition"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      </div>
                    ))}

                    {orientationProfiles.length === 0 && (
                      <div className="py-6 text-center text-slate-500 text-xs">
                        No orientation dimensions configured yet.
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* TAB 4: EDUCATION PROFILES */}
              {activeTab === 'education' && (
                <div className="space-y-4">
                  <form onSubmit={handleAddEducation} className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 space-y-2 text-xs">
                    <div className="font-semibold text-slate-200 mb-1">Add Education Relevance Profile</div>
                    <div className="grid grid-cols-1 sm:grid-cols-12 gap-2 items-center">
                      <div className="sm:col-span-5">
                        <input
                          type="text"
                          placeholder="Field of study (e.g. Computer Science)"
                          value={eduField}
                          onChange={e => setEduField(e.target.value)}
                          className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                          required
                        />
                      </div>

                      <div className="sm:col-span-4">
                        <select
                          value={eduTier}
                          onChange={e => {
                            const nextTier = e.target.value;
                            setEduTier(nextTier);
                            setEduScore(
                              nextTier === 'PRIMARY' ? 1.0 :
                              nextTier === 'TRANSFERABLE' ? 0.85 :
                              nextTier === 'ADJACENT' ? 0.6 : 0.25
                            );
                          }}
                          className="w-full px-2 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                        >
                          <option value="PRIMARY">PRIMARY (1.0)</option>
                          <option value="TRANSFERABLE">TRANSFERABLE (0.85)</option>
                          <option value="ADJACENT">ADJACENT (0.60)</option>
                          <option value="UNRELATED">UNRELATED (0.25)</option>
                        </select>
                      </div>

                      <div className="sm:col-span-3 text-right">
                        <button
                          type="submit"
                          className="w-full py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold"
                        >
                          Add Profile
                        </button>
                      </div>
                    </div>
                  </form>

                  <div className="space-y-2">
                    {educationProfiles.map(edu => (
                      <div key={edu.id} className="p-2.5 bg-slate-950/40 border border-slate-800/80 rounded-lg flex items-center justify-between text-xs">
                        <div className="flex items-center gap-2">
                          <GraduationCap className="w-3.5 h-3.5 text-purple-400" />
                          <span className="font-semibold text-slate-200">{edu.fieldOfStudy}</span>
                          <span className="px-1.5 py-0.5 rounded text-[10px] bg-slate-800 text-slate-300 font-mono">
                            {edu.relevanceTier}
                          </span>
                        </div>
                        <div className="flex items-center gap-3">
                          <span className="font-mono text-purple-300 font-semibold">{Math.round((edu.relevanceScore || 1.0) * 100)}%</span>
                          <button
                            onClick={() => handleDeleteEducation(edu.id)}
                            className="p-1 text-slate-500 hover:text-rose-400 rounded transition"
                          >
                            <Trash2 className="w-3.5 h-3.5" />
                          </button>
                        </div>
                      </div>
                    ))}

                    {educationProfiles.length === 0 && (
                      <div className="py-6 text-center text-slate-500 text-xs">
                        No education relevance profiles defined.
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* TAB 5: TRANSFERABLE ROLES */}
              {activeTab === 'transferable' && (
                <div className="space-y-4">
                  <form onSubmit={handleAddTransferable} className="bg-slate-950/60 p-3 rounded-lg border border-slate-800 space-y-2 text-xs">
                    <div className="font-semibold text-slate-200 mb-1">Add Transferable Career Transition</div>
                    <div className="space-y-2">
                      <div className="grid grid-cols-1 sm:grid-cols-2 gap-2">
                        <input
                          type="text"
                          placeholder="Source role (e.g. Junior QA Engineer)"
                          value={transSource}
                          onChange={e => setTransSource(e.target.value)}
                          className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                          required
                        />
                        <div className="flex items-center gap-2">
                          <span className="text-slate-400 text-[11px] whitespace-nowrap">Overlap Coefficient:</span>
                          <input
                            type="number"
                            step="0.05"
                            min="0"
                            max="1.0"
                            value={transCoeff}
                            onChange={e => setTransCoeff(Number(e.target.value))}
                            className="w-full px-2 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs font-mono"
                          />
                        </div>
                      </div>

                      <div className="flex gap-2">
                        <input
                          type="text"
                          placeholder="Transition rationale / overlap description..."
                          value={transRationale}
                          onChange={e => setTransRationale(e.target.value)}
                          className="w-full px-2.5 py-1.5 bg-slate-900 border border-slate-800 rounded text-slate-200 text-xs"
                        />
                        <button
                          type="submit"
                          className="px-4 py-1.5 bg-indigo-600 hover:bg-indigo-500 text-white rounded text-xs font-semibold shrink-0"
                        >
                          Add Transition
                        </button>
                      </div>
                    </div>
                  </form>

                  <div className="space-y-2">
                    {transferableRoles.map(tr => (
                      <div key={tr.id} className="p-2.5 bg-slate-950/40 border border-slate-800/80 rounded-lg flex items-center justify-between text-xs">
                        <div>
                          <div className="flex items-center gap-2">
                            <Repeat className="w-3.5 h-3.5 text-amber-400" />
                            <span className="font-semibold text-slate-200">{tr.sourceRole}</span>
                            <span className="font-mono text-amber-300 font-semibold">{Math.round(tr.transferCoefficient * 100)}% Overlap</span>
                          </div>
                          {tr.rationale && (
                            <p className="text-[11px] text-slate-400 mt-1">{tr.rationale}</p>
                          )}
                        </div>
                        <button
                          onClick={() => handleDeleteTransferable(tr.id)}
                          className="p-1 text-slate-500 hover:text-rose-400 rounded transition"
                        >
                          <Trash2 className="w-3.5 h-3.5" />
                        </button>
                      </div>
                    ))}

                    {transferableRoles.length === 0 && (
                      <div className="py-6 text-center text-slate-500 text-xs">
                        No transferable transitions mapped.
                      </div>
                    )}
                  </div>
                </div>
              )}

              {/* TAB 6: IMPACT TELEMETRY */}
              {activeTab === 'impact' && (
                <div className="space-y-3">
                  <div className="bg-slate-950/50 p-3 rounded-lg border border-slate-800">
                    <div className="text-xs font-semibold text-slate-200 mb-2 flex items-center gap-2">
                      <BarChart2 className="w-4 h-4 text-emerald-400" />
                      Platform Impact Telemetry
                    </div>
                    <div className="grid grid-cols-2 gap-3 text-xs">
                      <div className="p-2 bg-slate-900 rounded border border-slate-800">
                        <div className="text-slate-400 text-[11px]">Active Roadmaps</div>
                        <div className="text-lg font-bold text-white font-mono">{careerImpact?.activeRoadmapCount ?? 0}</div>
                        <div className="text-[10px] text-slate-500">Students actively training</div>
                      </div>
                      <div className="p-2 bg-slate-900 rounded border border-slate-800">
                        <div className="text-slate-400 text-[11px]">Match Results</div>
                        <div className="text-lg font-bold text-white font-mono">{careerImpact?.activeMatchResultCount ?? 0}</div>
                        <div className="text-[10px] text-slate-500">Top recommendations generated</div>
                      </div>
                    </div>
                  </div>
                </div>
              )}
            </div>
          </div>
        )}
      </div>

      {/* CREATE CAREER MODAL */}
      {isCreateModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl w-full max-w-md p-5 shadow-2xl">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <Briefcase className="w-4 h-4 text-indigo-400" />
                Create Target Career Archetype
              </h3>
              <button 
                onClick={() => setIsCreateModalOpen(false)}
                className="text-slate-400 hover:text-white"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleCreateCareer} className="mt-4 space-y-3 text-xs">
              <div className="grid grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Career ID Slug (optional)</label>
                  <input
                    type="text"
                    placeholder="e.g. cloud-architect"
                    value={newCareerData.id}
                    onChange={e => setNewCareerData({ ...newCareerData, id: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200 font-mono"
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Category *</label>
                  <input
                    type="text"
                    value={newCareerData.category}
                    onChange={e => setNewCareerData({ ...newCareerData, category: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    required
                  />
                </div>
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Title *</label>
                <input
                  type="text"
                  placeholder="e.g. Cloud Solutions Architect"
                  value={newCareerData.title}
                  onChange={e => setNewCareerData({ ...newCareerData, title: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                />
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Description *</label>
                <textarea
                  rows={2}
                  placeholder="High-level description of this role..."
                  value={newCareerData.description}
                  onChange={e => setNewCareerData({ ...newCareerData, description: e.target.value })}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Typical Roles (comma-separated)</label>
                  <input
                    type="text"
                    placeholder="e.g. Cloud Architect, SRE"
                    value={newCareerData.typicalRolesText}
                    onChange={e => setNewCareerData({ ...newCareerData, typicalRolesText: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Prerequisites (comma-separated)</label>
                  <input
                    type="text"
                    placeholder="e.g. Networking Basics, Linux"
                    value={newCareerData.recommendedPrerequisitesText}
                    onChange={e => setNewCareerData({ ...newCareerData, recommendedPrerequisitesText: e.target.value })}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  />
                </div>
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
                  Create Archetype
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
