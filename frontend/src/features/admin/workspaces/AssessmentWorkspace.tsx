import React, { useState } from 'react';
import { 
  HelpCircle, 
  Search, 
  Plus, 
  Trash2, 
  CheckCircle2, 
  Edit3, 
  Layers, 
  ChevronDown, 
  ChevronRight, 
  X,
  Sliders
} from 'lucide-react';
import { useAdminCenter } from '../hooks/useAdminCenter';
import { QuestionItem, QuestionOption } from '../../../types';
import { adminApi } from '../../../api';
import { useApp } from '../../../context/AppContext';

interface AssessmentWorkspaceProps {
  adminCenter: ReturnType<typeof useAdminCenter>;
}

export const AssessmentWorkspace: React.FC<AssessmentWorkspaceProps> = ({ adminCenter }) => {
  const { questions, skills, refreshQuestions } = adminCenter;
  const { showToast } = useApp();

  const [searchTerm, setSearchTerm] = useState('');
  const [expandedQuestionId, setExpandedQuestionId] = useState<string | null>(null);

  // Question Modal
  const [isQuestionModalOpen, setIsQuestionModalOpen] = useState(false);
  const [editingQuestion, setEditingQuestion] = useState<QuestionItem | null>(null);
  const [questionText, setQuestionText] = useState('');
  const [questionCategory, setQuestionCategory] = useState('Technical');
  const [questionType, setQuestionType] = useState<'single' | 'multiple' | 'scale'>('single');
  const [questionOrder, setQuestionOrder] = useState(1);

  // Add Option Form
  const [activeOptionQuestionId, setActiveOptionQuestionId] = useState<string | null>(null);
  const [newOptionText, setNewOptionText] = useState('');

  // Skill Mapping Modal / inline state
  const [selectedOptionForMapping, setSelectedOptionForMapping] = useState<QuestionOption | null>(null);
  const [mappingSkillId, setMappingSkillId] = useState('');
  const [mappingWeight, setMappingWeight] = useState(3);

  const filteredQuestions = questions.filter(q => {
    const text = q.question || q.questionText || '';
    const cat = q.section || q.category || '';
    return text.toLowerCase().includes(searchTerm.toLowerCase()) ||
           cat.toLowerCase().includes(searchTerm.toLowerCase());
  });

  const handleOpenCreateQuestion = () => {
    setEditingQuestion(null);
    setQuestionText('');
    setQuestionCategory('Technical');
    setQuestionType('single');
    setQuestionOrder(questions.length + 1);
    setIsQuestionModalOpen(true);
  };

  const handleOpenEditQuestion = (q: QuestionItem) => {
    setEditingQuestion(q);
    setQuestionText(q.question || q.questionText || '');
    setQuestionCategory(q.section || q.category || 'Technical');
    setQuestionType(q.type || 'single');
    setQuestionOrder(q.displayOrder || 1);
    setIsQuestionModalOpen(true);
  };

  const handleSaveQuestion = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      const payload = {
        question: questionText.trim(),
        section: questionCategory.trim(),
        type: questionType,
        displayOrder: questionOrder
      };
      if (editingQuestion) {
        await adminApi.updateQuestion(editingQuestion.id, payload);
        showToast('Question updated.', 'success');
      } else {
        await adminApi.createQuestion(payload);
        showToast('Question created.', 'success');
      }
      setIsQuestionModalOpen(false);
      await refreshQuestions();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to save question', 'error');
    }
  };

  const handleDeleteQuestion = async (id: string) => {
    if (!window.confirm('Are you sure you want to delete this question?')) return;
    try {
      await adminApi.deleteQuestion(id);
      showToast('Question deleted.', 'success');
      await refreshQuestions();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to delete question', 'error');
    }
  };

  const handleAddOption = async (questionId: string) => {
    if (!newOptionText.trim()) return;
    try {
      await adminApi.addOption(questionId, newOptionText);
      setNewOptionText('');
      setActiveOptionQuestionId(null);
      showToast('Option added.', 'success');
      await refreshQuestions();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to add option', 'error');
    }
  };

  const handleDeleteOption = async (optionId: string) => {
    try {
      await adminApi.deleteOption(optionId);
      showToast('Option removed.', 'success');
      await refreshQuestions();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to remove option', 'error');
    }
  };

  const handleAddSkillMapping = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!selectedOptionForMapping || !mappingSkillId) return;
    try {
      await adminApi.addQuestionSkillMapping({
        optionId: selectedOptionForMapping.id,
        skillId: mappingSkillId,
        weight: mappingWeight
      });
      showToast('Skill signal mapped to option.', 'success');
      setSelectedOptionForMapping(null);
      setMappingSkillId('');
      await refreshQuestions();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to add skill mapping', 'error');
    }
  };

  const handleDeleteSkillMapping = async (mappingId: string) => {
    try {
      await adminApi.deleteQuestionSkillMapping(mappingId);
      showToast('Skill mapping removed.', 'success');
      await refreshQuestions();
    } catch (err) {
      showToast(err instanceof Error ? err.message : 'Failed to remove skill mapping', 'error');
    }
  };

  return (
    <div className="space-y-6">
      {/* Header Strip */}
      <div className="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4 bg-slate-900 p-4 rounded-xl border border-slate-800">
        <div>
          <div className="flex items-center gap-2">
            <h2 className="text-lg font-bold text-white flex items-center gap-2">
              <HelpCircle className="w-5 h-5 text-indigo-400" />
              Assessment Questionnaire Intelligence
            </h2>
            <span className="px-2 py-0.5 text-xs font-mono font-semibold rounded bg-indigo-950 text-indigo-300 border border-indigo-800">
              {questions.length} Active Questions
            </span>
          </div>
          <p className="text-xs text-slate-400 mt-0.5">
            Manage diagnostic questions, options, and informational skill taxonomy links. Work-orientation mappings (V35) drive V5 orientation fit; skill links do not alter student skill proficiency.
          </p>
        </div>

        <button
          onClick={handleOpenCreateQuestion}
          className="inline-flex items-center gap-1.5 px-3.5 py-2 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm transition shrink-0"
        >
          <Plus className="w-4 h-4" />
          Add Question
        </button>
      </div>

      {/* Search Bar */}
      <div className="relative">
        <Search className="w-4 h-4 absolute left-3 top-2.5 text-slate-500" />
        <input
          type="text"
          placeholder="Search questions by text or category..."
          value={searchTerm}
          onChange={e => setSearchTerm(e.target.value)}
          className="w-full pl-9 pr-3 py-2 text-xs bg-slate-900 border border-slate-800 rounded-lg text-slate-200 placeholder-slate-500 focus:outline-none focus:border-indigo-500"
        />
      </div>

      {/* Question Items Accordion List */}
      <div className="space-y-3">
        {filteredQuestions.map((q) => {
          const isExpanded = expandedQuestionId === q.id;
          return (
            <div key={q.id} className="bg-slate-900 border border-slate-800 rounded-xl overflow-hidden">
              <div 
                onClick={() => setExpandedQuestionId(isExpanded ? null : q.id)}
                className="p-4 flex items-center justify-between cursor-pointer hover:bg-slate-850 transition"
              >
                <div className="flex items-center gap-3">
                  <span className="w-7 h-7 rounded-lg bg-slate-800 text-slate-300 font-mono text-xs font-semibold flex items-center justify-center shrink-0">
                    {q.displayOrder || 1}
                  </span>
                  <div>
                    <h3 className="text-sm font-semibold text-white">{q.question || q.questionText}</h3>
                    <div className="flex items-center gap-2 mt-1">
                      <span className="px-2 py-0.5 rounded text-[10px] font-medium bg-slate-800 text-slate-300">
                        {q.section || q.category || 'General'}
                      </span>
                      <span className="px-1.5 py-0.5 rounded text-[10px] font-mono bg-slate-950 text-slate-400 border border-slate-800">
                        {q.type || 'single'}
                      </span>
                      <span className="text-[11px] text-slate-500 font-mono">
                        {q.options?.length || 0} Options
                      </span>
                    </div>
                  </div>
                </div>

                <div className="flex items-center gap-2" onClick={e => e.stopPropagation()}>
                  <button
                    onClick={() => handleOpenEditQuestion(q)}
                    className="p-1.5 text-slate-400 hover:text-white rounded hover:bg-slate-800 transition"
                    title="Edit Question"
                  >
                    <Edit3 className="w-4 h-4" />
                  </button>
                  <button
                    onClick={() => handleDeleteQuestion(q.id)}
                    className="p-1.5 text-slate-400 hover:text-rose-400 rounded hover:bg-slate-800 transition"
                    title="Delete Question"
                  >
                    <Trash2 className="w-4 h-4" />
                  </button>
                  <button
                    onClick={() => setExpandedQuestionId(isExpanded ? null : q.id)}
                    className="p-1.5 text-slate-400 hover:text-white rounded transition"
                  >
                    {isExpanded ? <ChevronDown className="w-4 h-4" /> : <ChevronRight className="w-4 h-4" />}
                  </button>
                </div>
              </div>

              {/* Expanded Options & Skill Mappings */}
              {isExpanded && (
                <div className="p-4 bg-slate-950/60 border-t border-slate-800/80 space-y-4">
                  <div className="flex items-center justify-between">
                    <h4 className="text-xs font-bold text-slate-300 uppercase tracking-wider">Configured Options & Skill Weights</h4>
                    <button
                      onClick={() => setActiveOptionQuestionId(activeOptionQuestionId === q.id ? null : q.id)}
                      className="inline-flex items-center gap-1 text-xs text-indigo-400 hover:text-indigo-300 font-medium"
                    >
                      <Plus className="w-3.5 h-3.5" />
                      Add Option
                    </button>
                  </div>

                  {/* Add Option Form */}
                  {activeOptionQuestionId === q.id && (
                    <div className="p-3 bg-slate-900 rounded-lg border border-slate-800 space-y-2">
                      <input
                        type="text"
                        placeholder="Option text..."
                        value={newOptionText}
                        onChange={e => setNewOptionText(e.target.value)}
                        className="w-full px-3 py-1.5 bg-slate-950 border border-slate-800 rounded text-slate-200 text-xs"
                      />
                      <div className="flex justify-end gap-2">
                        <button
                          type="button"
                          onClick={() => setActiveOptionQuestionId(null)}
                          className="px-2.5 py-1 text-xs text-slate-400"
                        >
                          Cancel
                        </button>
                        <button
                          type="button"
                          onClick={() => handleAddOption(q.id)}
                          className="px-3 py-1 text-xs font-semibold text-white bg-indigo-600 rounded"
                        >
                          Save Option
                        </button>
                      </div>
                    </div>
                  )}

                  {/* Options List */}
                  <div className="space-y-3">
                    {q.options?.map((opt, optIdx) => (
                      <div key={opt.id} className="p-3 bg-slate-900/80 border border-slate-800/80 rounded-lg text-xs space-y-2">
                        <div className="flex items-center justify-between">
                          <div className="flex items-center gap-2">
                            <span className="font-mono text-slate-500 font-semibold">{String.fromCharCode(65 + optIdx)}.</span>
                            <span className="font-medium text-slate-200">{opt.text || opt.optionText}</span>
                          </div>

                          <div className="flex items-center gap-2">
                            <button
                              onClick={() => setSelectedOptionForMapping(opt)}
                              className="px-2 py-0.5 text-[11px] font-medium text-indigo-400 bg-indigo-950/60 rounded border border-indigo-800/60 hover:bg-indigo-900/60 transition"
                            >
                              + Map Skill Signal
                            </button>
                            <button
                              onClick={() => handleDeleteOption(opt.id)}
                              className="p-1 text-slate-500 hover:text-rose-400"
                            >
                              <Trash2 className="w-3.5 h-3.5" />
                            </button>
                          </div>
                        </div>

                        {/* Mapped Skills for this option */}
                        {((opt.associatedSkills && opt.associatedSkills.length > 0) || (opt.skillMappings && opt.skillMappings.length > 0)) && (
                          <div className="pt-2 border-t border-slate-800/60 flex flex-wrap gap-2">
                            {(opt.associatedSkills || opt.skillMappings || []).map((m, mIdx) => {
                              const skillObj = skills.find(s => s.id === m.skillId);
                              const skillName = skillObj ? skillObj.name : m.skillId;
                              return (
                                <span 
                                  key={m.id || `${opt.id}-${m.skillId}-${mIdx}`} 
                                  className="inline-flex items-center gap-1.5 px-2 py-0.5 rounded bg-slate-950 border border-slate-800 text-[10px] text-slate-300 font-mono"
                                >
                                  <span>{skillName}</span>
                                  <strong className="text-cyan-400 font-semibold">+{m.weight}</strong>
                                  {m.id && (
                                    <button
                                      onClick={() => handleDeleteSkillMapping(m.id!)}
                                      className="text-slate-500 hover:text-rose-400 ml-0.5"
                                    >
                                      &times;
                                    </button>
                                  )}
                                </span>
                              );
                            })}
                          </div>
                        )}
                      </div>
                    ))}

                    {(!q.options || q.options.length === 0) && (
                      <div className="py-4 text-center text-slate-500 text-xs">
                        No options added yet for this question.
                      </div>
                    )}
                  </div>
                </div>
              )}
            </div>
          );
        })}
      </div>

      {/* QUESTION MODAL */}
      {isQuestionModalOpen && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl w-full max-w-md p-5 shadow-2xl">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <HelpCircle className="w-4 h-4 text-indigo-400" />
                {editingQuestion ? 'Edit Assessment Question' : 'Create Assessment Question'}
              </h3>
              <button onClick={() => setIsQuestionModalOpen(false)} className="text-slate-400 hover:text-white">
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveQuestion} className="mt-4 space-y-3 text-xs">
              <div>
                <label className="block text-slate-400 mb-1">Question Prompt Text *</label>
                <textarea
                  rows={3}
                  value={questionText}
                  onChange={e => setQuestionText(e.target.value)}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                />
              </div>

              <div className="grid grid-cols-3 gap-3">
                <div>
                  <label className="block text-slate-400 mb-1">Section / Category *</label>
                  <input
                    type="text"
                    value={questionCategory}
                    onChange={e => setQuestionCategory(e.target.value)}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                    required
                  />
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Question Type *</label>
                  <select
                    value={questionType}
                    onChange={e => setQuestionType(e.target.value as 'single' | 'multiple' | 'scale')}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  >
                    <option value="single">Single Choice</option>
                    <option value="multiple">Multiple Choice</option>
                    <option value="scale">Scale</option>
                  </select>
                </div>
                <div>
                  <label className="block text-slate-400 mb-1">Display Order</label>
                  <input
                    type="number"
                    value={questionOrder}
                    onChange={e => setQuestionOrder(Number(e.target.value))}
                    className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  />
                </div>
              </div>

              <div className="pt-3 border-t border-slate-800 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setIsQuestionModalOpen(false)}
                  className="px-3 py-1.5 text-xs text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm"
                >
                  {editingQuestion ? 'Update Question' : 'Save Question'}
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* SKILL MAPPING MODAL */}
      {selectedOptionForMapping && (
        <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-4">
          <div className="bg-slate-900 border border-slate-800 rounded-xl w-full max-w-sm p-5 shadow-2xl">
            <div className="flex items-center justify-between pb-3 border-b border-slate-800">
              <h3 className="font-bold text-white text-sm flex items-center gap-2">
                <Layers className="w-4 h-4 text-cyan-400" />
                Map Skill Signal to Option
              </h3>
              <button onClick={() => setSelectedOptionForMapping(null)} className="text-slate-400 hover:text-white">
                <X className="w-4 h-4" />
              </button>
            </div>

            <div className="mt-3 p-2.5 bg-slate-950 rounded border border-slate-800 text-xs text-slate-300 mb-3 italic">
              &ldquo;{selectedOptionForMapping.text || selectedOptionForMapping.optionText}&rdquo;
            </div>

            <form onSubmit={handleAddSkillMapping} className="space-y-3 text-xs">
              <div>
                <label className="block text-slate-400 mb-1">Target Skill Competency *</label>
                <select
                  value={mappingSkillId}
                  onChange={e => setMappingSkillId(e.target.value)}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200"
                  required
                >
                  <option value="">Select skill...</option>
                  {skills.map(s => (
                    <option key={s.id} value={s.id}>{s.name} ({s.category})</option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-slate-400 mb-1">Signal Weight (Integer 1 - 5)</label>
                <input
                  type="number"
                  step="1"
                  min="1"
                  max="5"
                  value={mappingWeight}
                  onChange={e => setMappingWeight(Number(e.target.value))}
                  className="w-full px-3 py-2 bg-slate-950 border border-slate-800 rounded-lg text-slate-200 font-mono"
                />
              </div>

              <div className="pt-3 border-t border-slate-800 flex justify-end gap-2">
                <button
                  type="button"
                  onClick={() => setSelectedOptionForMapping(null)}
                  className="px-3 py-1.5 text-xs text-slate-400 hover:text-white"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  className="px-4 py-1.5 text-xs font-semibold text-white bg-indigo-600 hover:bg-indigo-500 rounded-lg shadow-sm"
                >
                  Add Mapping
                </button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
};
