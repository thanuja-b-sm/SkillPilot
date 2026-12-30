import React from 'react';
import { useApp } from '../context/AppContext';
import {
  Compass,
  User,
  BarChart2,
  Target,
  GitCommit,
  Map,
  ShieldCheck,
  LogOut,
  ChevronRight,
  Lock,
  ClipboardList,
  FolderCheck,
} from 'lucide-react';

export const Header: React.FC = () => {
  const { userRole, setUserRole, activePage, navigateTo, userProfile, isLoadingAuth } = useApp();

  const studentNavItems = [
    { id: 'profile' as const, label: 'Your Profile', icon: User },
    { id: 'assessment-v2' as const, label: 'Discover Yourself', icon: ClipboardList },
    { id: 'evidence' as const, label: 'Your Skills', icon: FolderCheck },
    { id: 'guidance' as const, label: 'Explore Careers', icon: BarChart2 },
    { id: 'target-selection' as const, label: 'Your Career Goal', icon: Target },
    { id: 'skill-gap' as const, label: 'Your Progress', icon: GitCommit },
    { id: 'roadmap' as const, label: 'Learning Plan', icon: Map },
  ];

  return (
    <header className="sticky top-0 z-40 bg-white/95 backdrop-blur-md border-b border-slate-200/80 shadow-xs">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 h-16 flex items-center justify-between gap-4">
        {/* Brand Logo */}
        <div
          onClick={() => { if (!isLoadingAuth) navigateTo(userRole === 'admin' ? 'admin' : 'landing'); }}
          className="flex items-center gap-3 cursor-pointer group shrink-0"
        >
          <div className="w-10 h-10 rounded-xl bg-slate-900 text-blue-400 flex items-center justify-center shadow-md border border-slate-800 group-hover:bg-blue-600 group-hover:text-white transition-colors">
            <Compass className="w-5 h-5 transition-transform group-hover:rotate-45" />
          </div>
          <div>
            <div className="flex items-center gap-2">
              <span className="text-lg font-bold text-slate-900 tracking-tight">Skill<span className="text-blue-600">Pilot</span></span>
            </div>
            <p className="text-[11px] text-slate-500 font-medium -mt-0.5 hidden sm:block">Career Guide for Students</p>
          </div>
        </div>

        {/* Navigation Bar Links */}
        <nav className="hidden lg:flex items-center gap-1 text-sm font-medium" aria-label="Primary navigation">
          {isLoadingAuth ? (
            <div className="flex items-center gap-2 text-xs text-slate-400 animate-pulse">
              <span>Loading your account...</span>
            </div>
          ) : userRole === 'guest' ? (
            <>
              <button
                onClick={() => navigateTo('landing')}
                className={`px-3 py-2 rounded-lg transition-colors flex items-center gap-1.5 ${
                  activePage === 'landing' ? 'bg-blue-50 text-blue-700 font-semibold' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-50'
                }`}
              >
                Overview
              </button>
              <button
                onClick={() => navigateTo('assessment-v2')}
                className={`px-3 py-2 rounded-lg transition-colors flex items-center gap-1.5 ${
                  activePage === 'assessment-v2' ? 'bg-blue-50 text-blue-700 font-semibold' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-50'
                }`}
              >
                <ClipboardList className="w-4 h-4" /> Discover Yourself
                <Lock className="w-3 h-3 text-amber-500 ml-0.5" />
              </button>
              <button
                onClick={() => navigateTo('guidance')}
                className={`px-3 py-2 rounded-lg transition-colors flex items-center gap-1.5 ${
                  activePage === 'guidance' ? 'bg-blue-50 text-blue-700 font-semibold' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-50'
                }`}
              >
                <BarChart2 className="w-4 h-4" /> Explore Careers
                <Lock className="w-3 h-3 text-amber-500 ml-0.5" />
              </button>
              <button
                onClick={() => navigateTo('roadmap')}
                className={`px-3 py-2 rounded-lg transition-colors flex items-center gap-1.5 ${
                  activePage === 'roadmap' ? 'bg-blue-50 text-blue-700 font-semibold' : 'text-slate-600 hover:text-slate-900 hover:bg-slate-50'
                }`}
              >
                <Map className="w-4 h-4" /> Learning Plan
                <Lock className="w-3 h-3 text-amber-500 ml-0.5" />
              </button>
            </>
          ) : (userRole === 'student' || (userRole === 'admin' && activePage !== 'admin')) ? (
            <div className="flex items-center bg-slate-100/80 p-1 rounded-xl border border-slate-200 text-xs">
              {studentNavItems.map((item, idx) => {
                const Icon = item.icon;
                const active = activePage === item.id;
                return (
                  <React.Fragment key={item.id}>
                    {idx > 0 && <ChevronRight className="w-3 h-3 text-slate-300 shrink-0" />}
                    <button
                      onClick={() => navigateTo(item.id)}
                      data-testid={`nav-${item.id}`}
                      className={`px-2.5 py-1.5 rounded-lg transition-all flex items-center gap-1.5 cursor-pointer whitespace-nowrap ${
                        active ? 'bg-white text-blue-700 font-semibold shadow-xs' : 'text-slate-600 hover:text-slate-900'
                      }`}
                    >
                      <Icon className="w-3.5 h-3.5" /> {item.label}
                    </button>
                  </React.Fragment>
                );
              })}
            </div>
          ) : (
            <div className="flex items-center gap-2">
              <span className="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-amber-50 text-amber-800 border border-amber-200 font-medium text-xs">
                <ShieldCheck className="w-4 h-4 text-amber-600" /> SkillPilot Admin
              </span>
            </div>
          )}
        </nav>

        {/* Action Buttons */}
        <div className="flex items-center gap-3">
          {isLoadingAuth ? (
            <div className="px-3.5 py-1.5 bg-slate-100 rounded-xl text-xs text-slate-500 font-medium animate-pulse">
              Loading...
            </div>
          ) : userRole === 'guest' ? (
            <div className="flex items-center gap-2">
              <button
                onClick={() => navigateTo('login')}
                className="px-3.5 py-2 text-sm font-medium text-slate-700 hover:text-slate-900 hover:bg-slate-100 rounded-xl transition-colors cursor-pointer"
              >
                Sign In
              </button>
              <button
                onClick={() => navigateTo('register')}
                className="px-4 py-2 text-sm font-medium text-white bg-blue-600 hover:bg-blue-700 rounded-xl shadow-xs transition-colors cursor-pointer"
              >
                Get Started
              </button>
            </div>
          ) : userRole === 'student' ? (
            <div className="flex items-center gap-2">
              <div
                onClick={() => navigateTo('profile')}
                className="hidden sm:flex items-center gap-2.5 px-3 py-1.5 bg-slate-50 hover:bg-slate-100 border border-slate-200 rounded-xl cursor-pointer transition-colors"
              >
                <div className="w-7 h-7 rounded-lg bg-blue-600 text-white font-bold text-xs flex items-center justify-center">
                  {userProfile.name.charAt(0)}
                </div>
                <div className="text-left leading-tight">
                  <p className="text-xs font-bold text-slate-800">{userProfile.name}</p>
                  <p className="text-[10px] text-slate-500 truncate max-w-[120px]">{userProfile.title}</p>
                </div>
              </div>

              <button
                onClick={() => setUserRole('guest')}
                title="Sign out"
                aria-label="Sign out"
                className="p-2 text-slate-500 hover:text-slate-800 hover:bg-slate-100 rounded-xl transition-colors cursor-pointer"
              >
                <LogOut className="w-4 h-4" />
              </button>
            </div>
          ) : (
            <div className="flex items-center gap-2">
              <button
                onClick={() => navigateTo('admin')}
                className="px-3.5 py-2 text-xs font-bold text-amber-950 bg-amber-400 hover:bg-amber-300 rounded-xl shadow-xs transition-all flex items-center gap-1.5 border border-amber-500/30 cursor-pointer"
              >
                <ShieldCheck className="w-4 h-4 text-amber-900" />
                <span>Admin Center</span>
              </button>
              <button
                onClick={() => setUserRole('guest')}
                title="Log Out of Admin Session"
                className="px-3 py-2 text-slate-600 hover:text-red-600 hover:bg-red-50 rounded-xl transition-colors flex items-center gap-1.5 border border-slate-200 font-semibold text-xs cursor-pointer"
              >
                <LogOut className="w-4 h-4" />
                <span>Log Out</span>
              </button>
            </div>
          )}
        </div>
      </div>

      {/* Mobile Step Strip for Student View */}
      {!isLoadingAuth && (userRole === 'student' || (userRole === 'admin' && activePage !== 'admin')) && (
        <div className="lg:hidden bg-slate-50 border-t border-slate-200 px-4 py-2 overflow-x-auto flex items-center gap-2 text-xs" aria-label="Mobile navigation">
          {studentNavItems.map((item, idx) => (
            <React.Fragment key={item.id}>
              {idx > 0 && <ChevronRight className="w-3 h-3 text-slate-300 shrink-0" />}
              <button
                onClick={() => navigateTo(item.id)}
                className={`px-2.5 py-1 rounded-md shrink-0 cursor-pointer ${
                  activePage === item.id ? 'bg-blue-600 text-white font-medium' : 'text-slate-600 bg-white border border-slate-200'
                }`}
              >
                {item.label}
              </button>
            </React.Fragment>
          ))}
        </div>
      )}
    </header>
  );
};
