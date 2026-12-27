import React, { useState, useMemo } from 'react';
import { useApp } from '../context/AppContext';
import { profileApi } from '../services/api';
import { 
  User, 
  GraduationCap, 
  Briefcase, 
  Compass, 
  Sliders, 
  CheckCircle2, 
  AlertCircle, 
  Edit3, 
  X, 
  Save, 
  ArrowRight, 
  Sparkles, 
  Target, 
  Check,
  Building,
  MapPin,
  Calendar,
  Layers,
  ChevronRight,
  LifeBuoy,
  Bell,
  ExternalLink
} from 'lucide-react';

type ActiveModal = 'identity' | 'education' | 'experience' | null;

const DEGREE_OPTIONS = [
  "High School Diploma",
  "Associate's Degree",
  "Bachelor's Degree",
  "Master's Degree",
  "Doctorate / PhD",
  "Self-Taught / Bootcamp"
];

const EDUCATION_STATUS_OPTIONS = [
  "Enrolled / In Progress",
  "Completed / Graduated"
];

const EMPLOYMENT_STATUS_OPTIONS = [
  "Student / Learning",
  "Employed Full-Time",
  "Employed Part-Time",
  "Freelance / Contractor",
  "Job Seeking / Transitioning"
];

import { useTargetCareer } from '../features/target/useTargetCareer';
import { useCareerMatches } from '../features/matches/useCareerMatches';

export const ProfilePage: React.FC = () => {
  const { 
    userProfile, 
    setUserProfile, 
    navigateTo, 
    showToast
  } = useApp();
  const { selectedTargetCareer, careers } = useTargetCareer();
  const { recalculate: recalculateCareerMatches } = useCareerMatches();


  const [activeModal, setActiveModal] = useState<ActiveModal>(null);
  const [isSaving, setIsSaving] = useState(false);

  // Local form state for editing sections
  const [identityForm, setIdentityForm] = useState({
    name: '',
    title: '',
    location: '',
    country: ''
  });

  const [educationForm, setEducationForm] = useState({
    degreeLevel: '',
    majorFieldOfStudy: '',
    institutionName: '',
    graduationYear: '' as string | number,
    educationStatus: ''
  });

  const [experienceForm, setExperienceForm] = useState({
    employmentStatus: '',
    currentJobTitle: '',
    currentIndustry: '',
    experienceYears: 0,
    relevantExperienceYears: 0
  });

  // Notification Preferences backed by localStorage
  const [notifyTicketUpdates, setNotifyTicketUpdates] = useState<boolean>(() => {
    try {
      const stored = localStorage.getItem('sp_notify_ticket_updates');
      return stored !== null ? JSON.parse(stored) : true;
    } catch {
      return true;
    }
  });

  const [notifySystemAnnouncements, setNotifySystemAnnouncements] = useState<boolean>(() => {
    try {
      const stored = localStorage.getItem('sp_notify_system_announcements');
      return stored !== null ? JSON.parse(stored) : true;
    } catch {
      return true;
    }
  });

  const toggleTicketNotifications = () => {
    const next = !notifyTicketUpdates;
    setNotifyTicketUpdates(next);
    localStorage.setItem('sp_notify_ticket_updates', JSON.stringify(next));
    showToast(next ? 'Support ticket update notifications enabled' : 'Support ticket notifications muted', 'info');
  };

  const toggleSystemAnnouncements = () => {
    const next = !notifySystemAnnouncements;
    setNotifySystemAnnouncements(next);
    localStorage.setItem('sp_notify_system_announcements', JSON.stringify(next));
    showToast(next ? 'System announcements enabled' : 'System announcements muted', 'info');
  };

  // Sync modal states with current profile data when opening
  const openModal = (modal: ActiveModal) => {
    if (modal === 'identity') {
      setIdentityForm({
        name: userProfile.name || '',
        title: userProfile.title || '',
        location: userProfile.location || '',
        country: userProfile.country || ''
      });
    } else if (modal === 'education') {
      setEducationForm({
        degreeLevel: userProfile.degreeLevel || '',
        majorFieldOfStudy: userProfile.majorFieldOfStudy || '',
        institutionName: userProfile.institutionName || '',
        graduationYear: userProfile.graduationYear ?? '',
        educationStatus: userProfile.educationStatus || ''
      });
    } else if (modal === 'experience') {
      setExperienceForm({
        employmentStatus: userProfile.employmentStatus || '',
        currentJobTitle: userProfile.currentJobTitle || '',
        currentIndustry: userProfile.currentIndustry || '',
        experienceYears: userProfile.experienceYears ?? 0,
        relevantExperienceYears: userProfile.relevantExperienceYears ?? 0
      });
    }
    setActiveModal(modal);
  };

  const closeModal = () => {
    setActiveModal(null);
  };

  const handlePillarClick = (pillarId: string) => {
    if (pillarId === 'skills' || pillarId === 'interests') {
      navigateTo('discovery');
    } else {
      openModal(pillarId as ActiveModal);
    }
  };

  // Section completion evaluation
  const isIdentityComplete = Boolean(
    userProfile.name?.trim() && 
    userProfile.title?.trim() && 
    (userProfile.location?.trim() || userProfile.country?.trim())
  );

  const isEducationComplete = Boolean(
    userProfile.degreeLevel?.trim() && 
    userProfile.majorFieldOfStudy?.trim() && 
    userProfile.institutionName?.trim()
  );

  const isExperienceComplete = Boolean(
    userProfile.employmentStatus?.trim()
  );

  const isInterestsSelected = Boolean(
    userProfile.careerInterests && userProfile.careerInterests.trim().length > 0
  );

  const assessedSkillsCount = useMemo(() => {
    if (!userProfile.skills) return 0;
    return userProfile.skills.filter(s => s.level > 0).length;
  }, [userProfile.skills]);

  const isSkillsAssessed = assessedSkillsCount > 0;

  const readinessPillars = [
    { id: 'identity', label: 'Identity', isComplete: isIdentityComplete, missingMsg: 'Add your professional title and location.' },
    { id: 'education', label: 'Education', isComplete: isEducationComplete, missingMsg: 'Add your degree, major, and institution.' },
    { id: 'experience', label: 'Experience', isComplete: isExperienceComplete, missingMsg: 'Set your current employment status.' },
    { id: 'interests', label: 'Interests', isComplete: isInterestsSelected, missingMsg: 'Explore and calibrate interest domains in Career Discovery.' },
    { id: 'skills', label: 'Skills', isComplete: isSkillsAssessed, missingMsg: 'Assess relevant skills via Career Discovery.' }
  ];

  const completedPillarsCount = readinessPillars.filter(p => p.isComplete).length;
  const nextIncompletePillar = readinessPillars.find(p => !p.isComplete);

  // Top rated skills for compact skills card display
  const topSkills = useMemo(() => {
    if (!userProfile.skills) return [];
    return [...userProfile.skills]
      .filter(s => s.level > 0)
      .sort((a, b) => b.level - a.level)
      .slice(0, 5);
  }, [userProfile.skills]);

  const getLevelLabel = (lvl: number): string => {
    switch (lvl) {
      case 1: return 'Tried it';
      case 2: return 'Simple tasks';
      case 3: return 'Comfortable';
      case 4: return 'Strong';
      case 5: return 'Expert';
      default: return 'Unrated';
    }
  };

  // Save handler for Identity
  const handleSaveIdentity = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!identityForm.name.trim()) {
      showToast('Name is required.', 'error');
      return;
    }
    setIsSaving(true);
    try {
      const updated = await profileApi.update({
        name: identityForm.name.trim(),
        title: identityForm.title.trim() || undefined,
        location: identityForm.location.trim() || undefined,
        country: identityForm.country.trim() || undefined
      });
      setUserProfile(updated);
      showToast('Identity updated successfully.', 'success');
      closeModal();
      recalculateCareerMatches().catch(() => null);
    } catch (err: any) {
      showToast(err.message || 'Failed to update identity.', 'error');
    } finally {
      setIsSaving(false);
    }
  };

  // Save handler for Education
  const handleSaveEducation = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSaving(true);
    try {
      const gradYear = educationForm.graduationYear === '' ? null : Number(educationForm.graduationYear);
      const updated = await profileApi.update({
        degreeLevel: educationForm.degreeLevel.trim() || undefined,
        majorFieldOfStudy: educationForm.majorFieldOfStudy.trim() || undefined,
        institutionName: educationForm.institutionName.trim() || undefined,
        graduationYear: gradYear !== null && !isNaN(gradYear) ? gradYear : undefined,
        educationStatus: educationForm.educationStatus.trim() || undefined,
        education: educationForm.degreeLevel && educationForm.majorFieldOfStudy 
          ? `${educationForm.degreeLevel} in ${educationForm.majorFieldOfStudy}` 
          : undefined
      });
      setUserProfile(updated);
      showToast('Education foundation saved.', 'success');
      closeModal();
      recalculateCareerMatches().catch(() => null);
    } catch (err: any) {
      showToast(err.message || 'Failed to update education.', 'error');
    } finally {
      setIsSaving(false);
    }
  };

  // Save handler for Experience
  const handleSaveExperience = async (e: React.FormEvent) => {
    e.preventDefault();
    setIsSaving(true);
    try {
      const updated = await profileApi.update({
        employmentStatus: experienceForm.employmentStatus.trim() || undefined,
        currentJobTitle: experienceForm.currentJobTitle.trim() || undefined,
        currentIndustry: experienceForm.currentIndustry.trim() || undefined,
        experienceYears: Number(experienceForm.experienceYears) || 0,
        relevantExperienceYears: Number(experienceForm.relevantExperienceYears) || 0
      });
      setUserProfile(updated);
      showToast('Experience background saved.', 'success');
      closeModal();
      recalculateCareerMatches().catch(() => null);
    } catch (err: any) {
      showToast(err.message || 'Failed to update experience.', 'error');
    } finally {
      setIsSaving(false);
    }
  };

  return (
    <div className="max-w-5xl mx-auto space-y-6 text-left pb-16">
      
      {/* Page Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4">
        <div>
          <span className="text-xs font-bold text-blue-600 uppercase tracking-wider bg-blue-50 px-2.5 py-1 rounded-md border border-blue-200">
            Career Foundation
          </span>
          <h1 className="text-2xl sm:text-3xl font-extrabold text-slate-950 mt-1.5">
            Your Career Profile
          </h1>
          <p className="text-xs sm:text-sm text-slate-600 mt-1 max-w-xl">
            A compact, progressive record of your identity, academic training, experience, domain interests, and assessed skills.
          </p>
        </div>

        {/* Dedicated Target Career Indicator */}
        {selectedTargetCareer ? (
          <div className="flex items-center gap-3 p-3.5 bg-blue-50/70 border border-blue-200 rounded-2xl shadow-xs shrink-0">
            <div className="w-10 h-10 rounded-xl bg-blue-600 text-white flex items-center justify-center shrink-0 shadow-xs">
              <Target className="w-5 h-5" />
            </div>
            <div>
              <span className="text-[10px] font-bold uppercase tracking-wider text-blue-700">Active Target</span>
              <h4 className="text-xs sm:text-sm font-extrabold text-slate-900 leading-snug">{selectedTargetCareer.title}</h4>
              <button 
                onClick={() => navigateTo('target-selection')}
                className="text-[11px] font-semibold text-blue-700 hover:text-blue-900 flex items-center gap-0.5 mt-0.5 cursor-pointer"
              >
                <span>Switch target</span>
                <ChevronRight className="w-3 h-3" />
              </button>
            </div>
          </div>
        ) : (
          <button
            onClick={() => navigateTo('target-selection')}
            className="flex items-center gap-2 px-4 py-2.5 bg-slate-900 hover:bg-slate-800 text-white text-xs font-bold rounded-xl shadow-xs transition-colors cursor-pointer shrink-0"
          >
            <Target className="w-4 h-4 text-blue-400" />
            <span>Select Target Career</span>
          </button>
        )}
      </div>

      {/* Semantic Profile Readiness Panel */}
      <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs space-y-4">
        <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3 pb-3 border-b border-slate-100">
          <div>
            <div className="flex items-center gap-2">
              <Sparkles className="w-4 h-4 text-blue-600" />
              <h2 className="text-sm font-bold text-slate-950">Profile Readiness</h2>
              <span className="text-xs font-extrabold px-2 py-0.5 rounded-full bg-slate-100 text-slate-700">
                {completedPillarsCount} of 5 Complete
              </span>
            </div>
            <p className="text-xs text-slate-500 mt-0.5">
              Meaningful completeness states that power career intelligence and milestone generation.
            </p>
          </div>

          {/* Quick status pill */}
          <div className="text-right">
            {completedPillarsCount === 5 ? (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-emerald-50 text-emerald-700 border border-emerald-200">
                <CheckCircle2 className="w-3.5 h-3.5" /> Fully Calibrated
              </span>
            ) : (
              <span className="inline-flex items-center gap-1.5 px-3 py-1 rounded-full text-xs font-bold bg-amber-50 text-amber-700 border border-amber-200">
                <AlertCircle className="w-3.5 h-3.5" /> Calibration in Progress
              </span>
            )}
          </div>
        </div>

        {/* 5 Pillar Indicators */}
        <div className="grid grid-cols-2 sm:grid-cols-5 gap-2.5">
          {readinessPillars.map(pillar => (
            <button
              key={pillar.id}
              type="button"
              onClick={() => handlePillarClick(pillar.id)}
              className={`p-3 rounded-2xl border text-left transition-all cursor-pointer ${
                pillar.isComplete 
                  ? 'bg-emerald-50/60 border-emerald-200 hover:border-emerald-300' 
                  : 'bg-slate-50 border-slate-200 hover:border-blue-300 hover:bg-blue-50/30'
              }`}
            >
              <div className="flex items-center justify-between mb-1">
                <span className="text-[11px] font-bold text-slate-800">{pillar.label}</span>
                {pillar.isComplete ? (
                  <CheckCircle2 className="w-3.5 h-3.5 text-emerald-600 shrink-0" />
                ) : (
                  <div className="w-2 h-2 rounded-full bg-amber-500 shrink-0" />
                )}
              </div>
              <span className={`text-[10px] font-semibold block ${pillar.isComplete ? 'text-emerald-700' : 'text-amber-700'}`}>
                {pillar.isComplete ? 'Complete' : 'Needs info'}
              </span>
            </button>
          ))}
        </div>

        {/* Progressive Guidance Message */}
        {nextIncompletePillar ? (
          <div className="bg-blue-50/70 border border-blue-200 rounded-2xl p-3.5 flex flex-col sm:flex-row sm:items-center justify-between gap-3 text-xs">
            <div className="flex items-center gap-2.5 text-blue-900">
              <span className="w-5 h-5 rounded-full bg-blue-600 text-white flex items-center justify-center font-bold text-[10px] shrink-0">
                !
              </span>
              <span>
                <strong className="font-bold">Next Recommended Action:</strong> {nextIncompletePillar.missingMsg}
              </span>
            </div>
            <button
              type="button"
              onClick={() => handlePillarClick(nextIncompletePillar.id)}
              className="px-3.5 py-1.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors shrink-0 self-start sm:self-auto cursor-pointer"
            >
              Complete {nextIncompletePillar.label}
            </button>
          </div>
        ) : (
          <div className="bg-emerald-50/70 border border-emerald-200 rounded-2xl p-3 flex items-center gap-2 text-xs text-emerald-900">
            <CheckCircle2 className="w-4 h-4 text-emerald-600 shrink-0" />
            <span>
              All profile sections are complete! Your career intelligence, skill gaps, and roadmaps are calibrated.
            </span>
          </div>
        )}
      </div>

      {/* 5 Compact Summary Cards Dashboard */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">

        {/* CARD 1: IDENTITY */}
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-slate-900 text-white flex items-center justify-center font-bold text-sm shadow-xs">
                  <User className="w-4 h-4 text-blue-400" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Identity</h3>
                  <span className="text-[10px] font-semibold text-slate-400">Account & Location</span>
                </div>
              </div>
              <span className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full border ${
                isIdentityComplete 
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200' 
                  : 'bg-amber-50 text-amber-700 border-amber-200'
              }`}>
                {isIdentityComplete ? 'Identity complete' : 'Incomplete'}
              </span>
            </div>

            <div className="space-y-1.5 pt-1 text-xs">
              <div className="font-extrabold text-slate-950 text-base">{userProfile.name || 'User'}</div>
              <div className="text-slate-600 font-medium">
                {userProfile.title || <span className="text-slate-400 italic">No professional headline added</span>}
              </div>
              <div className="flex items-center gap-1.5 text-slate-500 pt-1">
                <MapPin className="w-3.5 h-3.5 text-slate-400" />
                <span>
                  {[userProfile.location, userProfile.country].filter(Boolean).join(', ') || 'Location not specified'}
                </span>
              </div>
              <div className="text-slate-400 text-[11px] pt-0.5">{userProfile.email}</div>
            </div>
          </div>

          <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
            <span className="text-[11px] text-slate-400">Section 1 of 5</span>
            <button
              type="button"
              onClick={() => openModal('identity')}
              className="px-3.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-800 font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              <Edit3 className="w-3.5 h-3.5 text-slate-500" />
              <span>Edit Identity</span>
            </button>
          </div>
        </div>

        {/* CARD 2: EDUCATION */}
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 flex items-center justify-center font-bold text-sm shadow-xs">
                  <GraduationCap className="w-4.5 h-4.5" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Education</h3>
                  <span className="text-[10px] font-semibold text-slate-400">Academic Foundation</span>
                </div>
              </div>
              <span className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full border ${
                isEducationComplete 
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200' 
                  : 'bg-amber-50 text-amber-700 border-amber-200'
              }`}>
                {isEducationComplete ? 'Education complete' : 'Incomplete'}
              </span>
            </div>

            <div className="space-y-1.5 pt-1 text-xs">
              <div className="font-extrabold text-slate-950 text-sm">
                {userProfile.degreeLevel && userProfile.majorFieldOfStudy ? (
                  `${userProfile.degreeLevel} • ${userProfile.majorFieldOfStudy}`
                ) : userProfile.degreeLevel || userProfile.education || (
                  <span className="text-slate-400 italic">No academic credentials entered</span>
                )}
              </div>
              <div className="text-slate-600 font-medium flex items-center gap-1.5">
                <Building className="w-3.5 h-3.5 text-slate-400" />
                <span>{userProfile.institutionName || 'Institution not specified'}</span>
              </div>
              <div className="text-slate-500 flex items-center gap-1.5">
                <Calendar className="w-3.5 h-3.5 text-slate-400" />
                <span>
                  {userProfile.educationStatus || 'Status unset'}
                  {userProfile.graduationYear ? ` (Graduation ${userProfile.graduationYear})` : ''}
                </span>
              </div>
            </div>
          </div>

          <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
            <span className="text-[11px] text-slate-400">Section 2 of 5</span>
            <button
              type="button"
              onClick={() => openModal('education')}
              className="px-3.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-800 font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              <Edit3 className="w-3.5 h-3.5 text-slate-500" />
              <span>Edit Education</span>
            </button>
          </div>
        </div>

        {/* CARD 3: EXPERIENCE */}
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-slate-100 text-slate-800 border border-slate-200 flex items-center justify-center font-bold text-sm shadow-xs">
                  <Briefcase className="w-4 h-4 text-slate-700" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Experience</h3>
                  <span className="text-[10px] font-semibold text-slate-400">Work & Career Stage</span>
                </div>
              </div>
              <span className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full border ${
                isExperienceComplete 
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200' 
                  : 'bg-amber-50 text-amber-700 border-amber-200'
              }`}>
                {isExperienceComplete ? 'Experience complete' : 'Incomplete'}
              </span>
            </div>

            <div className="space-y-1.5 pt-1 text-xs">
              <div className="font-extrabold text-slate-950 text-sm">
                {userProfile.employmentStatus || <span className="text-slate-400 italic">No employment status set</span>}
              </div>
              <div className="text-slate-600 font-medium">
                {userProfile.currentJobTitle ? (
                  <span>{userProfile.currentJobTitle} {userProfile.currentIndustry ? `• ${userProfile.currentIndustry}` : ''}</span>
                ) : (
                  <span className="text-slate-400 italic">No current role specified</span>
                )}
              </div>
              <div className="text-slate-500">
                {userProfile.experienceYears !== undefined && userProfile.experienceYears > 0 ? (
                  <span>{userProfile.experienceYears} yrs total experience ({userProfile.relevantExperienceYears || 0} yrs domain-specific)</span>
                ) : (
                  <span>Entry level / Starting career</span>
                )}
              </div>
            </div>
          </div>

          <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
            <span className="text-[11px] text-slate-400">Section 3 of 5</span>
            <button
              type="button"
              onClick={() => openModal('experience')}
              className="px-3.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-800 font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              <Edit3 className="w-3.5 h-3.5 text-slate-500" />
              <span>Edit Experience</span>
            </button>
          </div>
        </div>

        {/* CARD 4: INTERESTS */}
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-purple-50 text-purple-700 border border-purple-200 flex items-center justify-center font-bold text-sm shadow-xs">
                  <Compass className="w-4 h-4 text-purple-600" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Career Interests</h3>
                  <span className="text-[10px] font-semibold text-slate-400">Domain Calibration</span>
                </div>
              </div>
              <span className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full border ${
                isInterestsSelected 
                  ? 'bg-emerald-50 text-emerald-700 border-emerald-200' 
                  : 'bg-amber-50 text-amber-700 border-amber-200'
              }`}>
                {isInterestsSelected ? 'Calibrated' : 'Needs calibration'}
              </span>
            </div>

            <div className="space-y-2 pt-1 text-xs">
              <p className="text-[11px] text-slate-500">
                Interest domains are authoritatively calibrated in Career Discovery to shape role relevance and skills.
              </p>

              {/* Domain badges */}
              <div className="flex flex-wrap gap-1.5 min-h-[28px] pt-0.5">
                {userProfile.careerInterests ? (
                  userProfile.careerInterests.split(',').map(tag => tag.trim()).filter(Boolean).map(t => (
                    <span key={t} className="px-2.5 py-0.5 rounded-lg bg-purple-50 text-purple-800 border border-purple-200 font-bold text-[10px]">
                      {t}
                    </span>
                  ))
                ) : (
                  <span className="text-slate-400 italic">No career interest domains chosen yet</span>
                )}
              </div>
            </div>
          </div>

          <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
            <span className="text-[11px] text-slate-400">Section 4 of 5</span>
            <button
              type="button"
              onClick={() => navigateTo('discovery')}
              className="px-3.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-800 font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              <Compass className="w-3.5 h-3.5 text-purple-600" />
              <span>Explore in Discovery</span>
            </button>
          </div>
        </div>

        {/* CARD 5: SKILLS MATRIX (Full Width) */}
        <div className="md:col-span-2 bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-4">
            <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-3">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-blue-600 text-white flex items-center justify-center font-bold text-sm shadow-xs">
                  <Sliders className="w-4 h-4" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Skills Self-Assessment</h3>
                  <span className="text-[10px] font-semibold text-slate-400">Core Technical & Applied Competencies</span>
                </div>
              </div>

              <div className="flex items-center gap-2">
                <span className={`text-[10px] font-bold px-2.5 py-0.5 rounded-full border ${
                  isSkillsAssessed 
                    ? 'bg-emerald-50 text-emerald-700 border-emerald-200' 
                    : 'bg-amber-50 text-amber-700 border-amber-200'
                }`}>
                  {isSkillsAssessed ? `${assessedSkillsCount} Skills assessed` : 'No skills assessed yet'}
                </span>
                <button
                  type="button"
                  onClick={() => navigateTo('discovery')}
                  className="px-3.5 py-1.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
                >
                  <Compass className="w-3.5 h-3.5" />
                  <span>Discover & Rate Skills</span>
                </button>
              </div>
            </div>

            {/* Top competencies showcase */}
            {topSkills.length > 0 ? (
              <div className="space-y-2">
                <span className="text-[11px] font-bold text-slate-500 uppercase tracking-wider block">
                  Top Assessed Proficiencies
                </span>
                <div className="grid grid-cols-2 sm:grid-cols-5 gap-2.5">
                  {topSkills.map(s => (
                    <div key={s.skillId} className="p-2.5 bg-slate-50 rounded-xl border border-slate-200/90 space-y-1">
                      <div className="flex items-center justify-between text-xs">
                        <span className="font-bold text-slate-900 truncate" title={s.name}>{s.name}</span>
                        <span className="text-[10px] font-extrabold text-blue-700 bg-blue-100/70 px-1.5 py-0.2 rounded-md">
                          Lvl {s.level}
                        </span>
                      </div>
                      <div className="w-full bg-slate-200 h-1.5 rounded-full overflow-hidden">
                        <div 
                          className="bg-blue-600 h-full rounded-full" 
                          style={{ width: `${(s.level / 5) * 100}%` }}
                        />
                      </div>
                      <span className="text-[9px] text-slate-400 block font-medium">
                        {getLevelLabel(s.level)}
                      </span>
                    </div>
                  ))}
                </div>
              </div>
            ) : (
              <div className="p-6 bg-slate-50 rounded-2xl border border-dashed border-slate-200 text-center space-y-2">
                <Sliders className="w-6 h-6 text-slate-400 mx-auto" />
                <p className="text-xs text-slate-600 font-medium max-w-md mx-auto">
                  You haven't rated any baseline skills yet. Discover skills relevant to your career interests and rate your comfort level.
                </p>
                <button
                  type="button"
                  onClick={() => navigateTo('discovery')}
                  className="px-4 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl shadow-xs transition-colors cursor-pointer flex items-center gap-1.5 mx-auto"
                >
                  <Compass className="w-3.5 h-3.5" />
                  <span>Start Career Discovery</span>
                </button>
              </div>
            )}
          </div>

          <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
            <span className="text-[11px] text-slate-400">Section 5 of 5</span>
            <span className="text-[11px] text-slate-500 font-medium">
              Source of truth for Career Fit and Gap Analysis
            </span>
          </div>
        </div>

      </div>

      {/* Help & Support and Notification Settings */}
      <div className="grid grid-cols-1 md:grid-cols-2 gap-4">
        {/* Help & Support Card */}
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 flex items-center justify-center font-bold text-sm shadow-xs">
                  <LifeBuoy className="w-4.5 h-4.5" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Help & Support</h3>
                  <span className="text-[10px] font-semibold text-slate-400">Assistance & Ticket Center</span>
                </div>
              </div>
              <span className="text-[10px] font-bold px-2.5 py-0.5 rounded-full bg-blue-50 text-blue-700 border border-blue-200">
                Active Desk
              </span>
            </div>

            <p className="text-xs text-slate-600">
              Need technical help, roadmap guidance, or have questions about skill assessments? Open a ticket to communicate directly with platform support.
            </p>
          </div>

          <div className="pt-3 border-t border-slate-100 flex items-center justify-between gap-3">
            <button
              type="button"
              onClick={() => navigateTo('support')}
              className="px-3.5 py-1.5 bg-slate-100 hover:bg-slate-200 text-slate-800 font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors cursor-pointer"
            >
              <span>My Support Tickets</span>
              <ChevronRight className="w-3.5 h-3.5 text-slate-400" />
            </button>
            <button
              type="button"
              onClick={() => navigateTo('support')}
              className="px-3.5 py-1.5 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl flex items-center gap-1.5 transition-colors shadow-xs cursor-pointer"
            >
              <LifeBuoy className="w-3.5 h-3.5" />
              <span>Contact Support</span>
            </button>
          </div>
        </div>

        {/* Notifications & System Updates Card */}
        <div className="bg-white rounded-3xl p-6 border border-slate-200 shadow-xs flex flex-col justify-between space-y-4 hover:border-slate-300 transition-colors">
          <div className="space-y-3">
            <div className="flex items-center justify-between">
              <div className="flex items-center gap-2.5">
                <div className="w-9 h-9 rounded-xl bg-slate-100 text-slate-800 border border-slate-200 flex items-center justify-center font-bold text-sm shadow-xs">
                  <Bell className="w-4.5 h-4.5 text-slate-700" />
                </div>
                <div>
                  <h3 className="text-sm font-bold text-slate-950">Notification Preferences</h3>
                  <span className="text-[10px] font-semibold text-slate-400">In-App & Lifecycle Alerts</span>
                </div>
              </div>
              <span className="text-[10px] font-bold px-2.5 py-0.5 rounded-full bg-emerald-50 text-emerald-700 border border-emerald-200">
                Configured
              </span>
            </div>

            <div className="space-y-2 pt-1 text-xs">
              <div className="flex items-center justify-between p-2 rounded-xl bg-slate-50 border border-slate-100">
                <div>
                  <div className="font-bold text-slate-800 text-[11px]">Support Ticket Updates</div>
                  <div className="text-[10px] text-slate-400">Receive in-app notifications on admin responses</div>
                </div>
                <button
                  type="button"
                  onClick={toggleTicketNotifications}
                  className={`w-9 h-5 rounded-full transition-colors relative cursor-pointer ${
                    notifyTicketUpdates ? 'bg-blue-600' : 'bg-slate-300'
                  }`}
                >
                  <span
                    className={`block w-3.5 h-3.5 rounded-full bg-white shadow-xs transform transition-transform absolute top-0.75 ${
                      notifyTicketUpdates ? 'left-4.5' : 'left-1'
                    }`}
                  />
                </button>
              </div>

              <div className="flex items-center justify-between p-2 rounded-xl bg-slate-50 border border-slate-100">
                <div>
                  <div className="font-bold text-slate-800 text-[11px]">System Announcements</div>
                  <div className="text-[10px] text-slate-400">Notices about dataset updates and scheduled maintenance</div>
                </div>
                <button
                  type="button"
                  onClick={toggleSystemAnnouncements}
                  className={`w-9 h-5 rounded-full transition-colors relative cursor-pointer ${
                    notifySystemAnnouncements ? 'bg-blue-600' : 'bg-slate-300'
                  }`}
                >
                  <span
                    className={`block w-3.5 h-3.5 rounded-full bg-white shadow-xs transform transition-transform absolute top-0.75 ${
                      notifySystemAnnouncements ? 'left-4.5' : 'left-1'
                    }`}
                  />
                </button>
              </div>
            </div>
          </div>

          <div className="pt-2 border-t border-slate-100 flex items-center justify-between">
            <span className="text-[11px] text-slate-400">Client-synced preferences</span>
            <span className="text-[11px] text-emerald-600 font-semibold flex items-center gap-1">
              <CheckCircle2 className="w-3.5 h-3.5" /> Auto-saved
            </span>
          </div>
        </div>
      </div>

      {/* Primary Action Guidance Footer */}
      <div className="p-6 bg-slate-900 rounded-3xl text-white flex flex-col sm:flex-row sm:items-center justify-between gap-4 shadow-md">
        <div>
          <h3 className="text-base font-extrabold text-white flex items-center gap-2">
            <Sparkles className="w-4 h-4 text-blue-400" /> What's Next?
          </h3>
          <p className="text-xs text-slate-300 mt-1 max-w-xl">
            Now that your profile is structured, explore algorithm-ranked career matches or advance your personalized learning roadmap.
          </p>
        </div>

        <div className="flex items-center gap-3">
          <button
            type="button"
            onClick={() => navigateTo('results')}
            className="px-4 py-2.5 bg-blue-600 hover:bg-blue-500 text-white text-xs font-bold rounded-xl shadow-xs transition-colors flex items-center gap-1.5 cursor-pointer"
          >
            <span>View Matches</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
          <button
            type="button"
            onClick={() => navigateTo('roadmap')}
            className="px-4 py-2.5 bg-slate-800 hover:bg-slate-700 text-slate-200 text-xs font-bold rounded-xl transition-colors flex items-center gap-1.5 cursor-pointer"
          >
            <span>My Roadmap</span>
            <ArrowRight className="w-3.5 h-3.5" />
          </button>
        </div>
      </div>


      {/* ========================================================= */}
      {/* MODAL 1: IDENTITY EDIT MODAL                             */}
      {/* ========================================================= */}
      {activeModal === 'identity' && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-6 sm:p-8 space-y-6 shadow-2xl border border-slate-200 animate-in fade-in zoom-in-95 duration-150">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <div className="flex items-center gap-2.5">
                <div className="w-8 h-8 rounded-xl bg-slate-900 text-white flex items-center justify-center font-bold text-xs">
                  <User className="w-4 h-4 text-blue-400" />
                </div>
                <h3 className="text-base font-bold text-slate-950">Edit Identity</h3>
              </div>
              <button 
                type="button" 
                onClick={closeModal} 
                className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveIdentity} className="space-y-4">
              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Full Name *</label>
                <input
                  type="text"
                  required
                  value={identityForm.name}
                  onChange={e => setIdentityForm({ ...identityForm, name: e.target.value })}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  placeholder="e.g. Alex Chen"
                />
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Professional Headline / Title</label>
                <input
                  type="text"
                  value={identityForm.title}
                  onChange={e => setIdentityForm({ ...identityForm, title: e.target.value })}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  placeholder="e.g. Undergraduate Computer Science Student"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">City / Region</label>
                  <input
                    type="text"
                    value={identityForm.location}
                    onChange={e => setIdentityForm({ ...identityForm, location: e.target.value })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                    placeholder="e.g. Colombo / San Francisco"
                  />
                </div>

                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Country</label>
                  <input
                    type="text"
                    value={identityForm.country}
                    onChange={e => setIdentityForm({ ...identityForm, country: e.target.value })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                    placeholder="e.g. Sri Lanka / United States"
                  />
                </div>
              </div>

              <div className="pt-4 border-t border-slate-100 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={closeModal}
                  className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSaving}
                  className="px-5 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl flex items-center gap-1.5 shadow-xs transition-colors cursor-pointer"
                >
                  <Save className="w-3.5 h-3.5" />
                  <span>{isSaving ? 'Saving...' : 'Save Identity'}</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* ========================================================= */}
      {/* MODAL 2: EDUCATION EDIT MODAL                             */}
      {/* ========================================================= */}
      {activeModal === 'education' && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-6 sm:p-8 space-y-6 shadow-2xl border border-slate-200 animate-in fade-in zoom-in-95 duration-150">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <div className="flex items-center gap-2.5">
                <div className="w-8 h-8 rounded-xl bg-blue-50 text-blue-700 border border-blue-200 flex items-center justify-center font-bold text-xs">
                  <GraduationCap className="w-4 h-4" />
                </div>
                <h3 className="text-base font-bold text-slate-950">Edit Education</h3>
              </div>
              <button 
                type="button" 
                onClick={closeModal} 
                className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveEducation} className="space-y-4">
              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Highest Degree / Academic Level</label>
                <select
                  value={educationForm.degreeLevel}
                  onChange={e => setEducationForm({ ...educationForm, degreeLevel: e.target.value })}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                >
                  <option value="">Select degree level</option>
                  {DEGREE_OPTIONS.map(d => (
                    <option key={d} value={d}>{d}</option>
                  ))}
                </select>
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Major / Field of Study</label>
                <input
                  type="text"
                  value={educationForm.majorFieldOfStudy}
                  onChange={e => setEducationForm({ ...educationForm, majorFieldOfStudy: e.target.value })}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  placeholder="e.g. Information Technology / Computer Science"
                />
              </div>

              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">University / Educational Institution</label>
                <input
                  type="text"
                  value={educationForm.institutionName}
                  onChange={e => setEducationForm({ ...educationForm, institutionName: e.target.value })}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  placeholder="e.g. University of Moratuwa"
                />
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Education Status</label>
                  <select
                    value={educationForm.educationStatus}
                    onChange={e => setEducationForm({ ...educationForm, educationStatus: e.target.value })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  >
                    <option value="">Select status</option>
                    {EDUCATION_STATUS_OPTIONS.map(st => (
                      <option key={st} value={st}>{st}</option>
                    ))}
                  </select>
                </div>

                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Graduation Year</label>
                  <input
                    type="number"
                    min="1960"
                    max="2035"
                    value={educationForm.graduationYear}
                    onChange={e => setEducationForm({ ...educationForm, graduationYear: e.target.value })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                    placeholder="e.g. 2026"
                  />
                </div>
              </div>

              <div className="pt-4 border-t border-slate-100 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={closeModal}
                  className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSaving}
                  className="px-5 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl flex items-center gap-1.5 shadow-xs transition-colors cursor-pointer"
                >
                  <Save className="w-3.5 h-3.5" />
                  <span>{isSaving ? 'Saving...' : 'Save Education'}</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

      {/* ========================================================= */}
      {/* MODAL 3: EXPERIENCE EDIT MODAL                            */}
      {/* ========================================================= */}
      {activeModal === 'experience' && (
        <div className="fixed inset-0 z-50 bg-slate-950/60 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-white rounded-3xl max-w-lg w-full p-6 sm:p-8 space-y-6 shadow-2xl border border-slate-200 animate-in fade-in zoom-in-95 duration-150">
            <div className="flex items-center justify-between pb-3 border-b border-slate-100">
              <div className="flex items-center gap-2.5">
                <div className="w-8 h-8 rounded-xl bg-slate-100 text-slate-800 border border-slate-200 flex items-center justify-center font-bold text-xs">
                  <Briefcase className="w-4 h-4 text-slate-700" />
                </div>
                <h3 className="text-base font-bold text-slate-950">Edit Experience</h3>
              </div>
              <button 
                type="button" 
                onClick={closeModal} 
                className="p-1.5 rounded-lg text-slate-400 hover:text-slate-700 hover:bg-slate-100 transition-colors cursor-pointer"
              >
                <X className="w-4 h-4" />
              </button>
            </div>

            <form onSubmit={handleSaveExperience} className="space-y-4">
              <div>
                <label className="block text-xs font-bold text-slate-800 mb-1">Employment Status</label>
                <select
                  value={experienceForm.employmentStatus}
                  onChange={e => setExperienceForm({ ...experienceForm, employmentStatus: e.target.value })}
                  className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                >
                  <option value="">Select employment status</option>
                  {EMPLOYMENT_STATUS_OPTIONS.map(st => (
                    <option key={st} value={st}>{st}</option>
                  ))}
                </select>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Current Job Title</label>
                  <input
                    type="text"
                    value={experienceForm.currentJobTitle}
                    onChange={e => setExperienceForm({ ...experienceForm, currentJobTitle: e.target.value })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                    placeholder="e.g. Intern / Junior Developer"
                  />
                </div>

                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Industry Sector</label>
                  <input
                    type="text"
                    value={experienceForm.currentIndustry}
                    onChange={e => setExperienceForm({ ...experienceForm, currentIndustry: e.target.value })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                    placeholder="e.g. Software & IT"
                  />
                </div>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-3">
                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Total Work Experience (Years)</label>
                  <input
                    type="number"
                    min="0"
                    max="40"
                    value={experienceForm.experienceYears}
                    onChange={e => setExperienceForm({ ...experienceForm, experienceYears: parseInt(e.target.value) || 0 })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>

                <div>
                  <label className="block text-xs font-bold text-slate-800 mb-1">Relevant Target Domain Experience (Years)</label>
                  <input
                    type="number"
                    min="0"
                    max="40"
                    value={experienceForm.relevantExperienceYears}
                    onChange={e => setExperienceForm({ ...experienceForm, relevantExperienceYears: parseInt(e.target.value) || 0 })}
                    className="w-full px-3.5 py-2.5 bg-slate-50 border border-slate-200 rounded-xl text-xs text-slate-950 focus:outline-none focus:ring-2 focus:ring-blue-600"
                  />
                </div>
              </div>

              <div className="pt-4 border-t border-slate-100 flex items-center justify-end gap-2.5">
                <button
                  type="button"
                  onClick={closeModal}
                  className="px-4 py-2 bg-slate-100 hover:bg-slate-200 text-slate-700 font-bold text-xs rounded-xl transition-colors cursor-pointer"
                >
                  Cancel
                </button>
                <button
                  type="submit"
                  disabled={isSaving}
                  className="px-5 py-2 bg-blue-600 hover:bg-blue-700 text-white font-bold text-xs rounded-xl flex items-center gap-1.5 shadow-xs transition-colors cursor-pointer"
                >
                  <Save className="w-3.5 h-3.5" />
                  <span>{isSaving ? 'Saving...' : 'Save Experience'}</span>
                </button>
              </div>
            </form>
          </div>
        </div>
      )}

    </div>
  );
};
