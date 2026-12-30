import React, { useState } from 'react';
import { useApp } from '../context/AppContext';
import { Compass, Github, ShieldCheck, X } from 'lucide-react';

export const Footer: React.FC = () => {
  const { navigateTo, userRole } = useApp();
  const [legalModal, setLegalModal] = useState<'privacy' | 'terms' | null>(null);

  return (
    <footer className="bg-slate-950 text-slate-400 border-t border-slate-900 pt-16 pb-12 mt-0">
      <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8">
        
        {/* Main Footer Grid */}
        <div className="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-5 gap-10 pb-12 border-b border-slate-800/80">
          
          {/* Brand Column (2 cols wide on large screens) */}
          <div className="lg:col-span-2 space-y-4 pr-0 lg:pr-8">
            <div 
              onClick={() => navigateTo('landing')}
              className="flex items-center gap-3 cursor-pointer group"
            >
              <div className="w-10 h-10 rounded-xl bg-blue-600 text-white flex items-center justify-center font-bold shadow-md shadow-blue-500/20 group-hover:bg-blue-500 transition-colors">
                <Compass className="w-5 h-5" />
              </div>
              <span className="text-xl font-extrabold text-white tracking-tight">
                Skill<span className="text-blue-500">Pilot</span>
              </span>
            </div>

            <p className="text-xs text-slate-400 leading-relaxed max-w-sm">
              Empowering students and professionals to discover their ideal career direction, diagnose granular skill gaps, and execute capacity-aware learning roadmaps.
            </p>

            {/* Public GitHub Repository Link */}
            <div className="pt-2 flex items-center gap-3">
              <a
                href="https://github.com/thanuja-b-sm/SkillPilot"
                target="_blank"
                rel="noreferrer"
                className="w-8 h-8 rounded-lg bg-slate-900 border border-slate-800 text-slate-400 hover:text-white hover:border-slate-700 flex items-center justify-center transition-colors"
                title="GitHub Repository"
              >
                <Github className="w-4 h-4" />
              </a>
            </div>
          </div>

          {/* Platform Navigation */}
          <div className="space-y-3">
            <h4 className="text-xs font-bold text-slate-200 uppercase tracking-wider">Platform</h4>
            <ul className="space-y-2.5 text-xs">
              <li>
                <button
                  onClick={() => navigateTo('assessment-v2')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Discover Yourself
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo('evidence')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Your Skills
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo('guidance')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Explore Careers
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo('target-selection')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Your Career Goal
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo('skill-gap')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Your Progress
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo('roadmap')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Learning Plan
                </button>
              </li>
            </ul>
          </div>

          {/* Account Navigation */}
          <div className="space-y-3">
            <h4 className="text-xs font-bold text-slate-200 uppercase tracking-wider">Account</h4>
            <ul className="space-y-2.5 text-xs">
              <li>
                <button 
                  onClick={() => navigateTo('login')} 
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Sign In
                </button>
              </li>
              <li>
                <button 
                  onClick={() => navigateTo('register')} 
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Create Account
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo(userRole === 'guest' ? 'login' : 'profile')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Your Profile
                </button>
              </li>
              <li>
                <button
                  onClick={() => navigateTo(userRole === 'guest' ? 'login' : 'support')}
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Support &amp; Help
                </button>
              </li>
              {userRole === 'admin' && (
                <li>
                  <button 
                    onClick={() => navigateTo('admin')} 
                    className="hover:text-amber-400 transition-colors flex items-center gap-1 cursor-pointer"
                  >
                    <ShieldCheck className="w-3.5 h-3.5 text-amber-400" />
                    <span>Admin Portal</span>
                  </button>
                </li>
              )}
            </ul>
          </div>

          {/* Legal Navigation */}
          <div className="space-y-3">
            <h4 className="text-xs font-bold text-slate-200 uppercase tracking-wider">Legal</h4>
            <ul className="space-y-2.5 text-xs">
              <li>
                <button 
                  onClick={() => setLegalModal('privacy')} 
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Privacy
                </button>
              </li>
              <li>
                <button 
                  onClick={() => setLegalModal('terms')} 
                  className="hover:text-blue-400 transition-colors cursor-pointer"
                >
                  Terms
                </button>
              </li>
            </ul>
          </div>

        </div>

        {/* Bottom Strip */}
        <div className="pt-8 flex flex-col sm:flex-row items-center justify-between gap-4 text-xs text-slate-500">
          <p>© {new Date().getFullYear()} SkillPilot. All rights reserved.</p>

          <div className="flex items-center gap-6">
            <div className="flex items-center gap-2 px-3 py-1 rounded-full bg-slate-900 border border-slate-800 text-[11px] text-slate-300">
              <span className="w-2 h-2 rounded-full bg-emerald-500 animate-pulse" />
              <span>SkillPilot v3.0</span>
            </div>
            <div className="flex items-center gap-4 text-xs">
              <button onClick={() => setLegalModal('privacy')} className="hover:text-slate-300 cursor-pointer">Privacy Policy</button>
              <button onClick={() => setLegalModal('terms')} className="hover:text-slate-300 cursor-pointer">Terms of Service</button>
            </div>
          </div>
        </div>

      </div>

      {/* Lightweight Privacy / Terms Modal */}
      {legalModal && (
        <div className="fixed inset-0 z-50 bg-slate-950/70 backdrop-blur-xs flex items-center justify-center p-4">
          <div className="bg-slate-900 text-slate-100 rounded-3xl max-w-lg w-full p-6 sm:p-8 space-y-4 shadow-2xl border border-slate-800">
            <div className="flex items-center justify-between border-b border-slate-800 pb-3">
              <h3 className="text-lg font-bold text-white">
                {legalModal === 'privacy' ? 'Privacy Policy' : 'Terms of Service'}
              </h3>
              <button 
                onClick={() => setLegalModal(null)}
                className="p-1 text-slate-400 hover:text-white rounded-lg cursor-pointer"
              >
                <X className="w-5 h-5" />
              </button>
            </div>
            <div className="text-xs text-slate-300 leading-relaxed space-y-3 max-h-80 overflow-y-auto pr-2">
              {legalModal === 'privacy' ? (
                <>
                  <p>
                    SkillPilot values your privacy. We collect only the information necessary to provide deterministic career intelligence, including self-assessed skill levels, academic background, and confirmed career interests.
                  </p>
                  <p>
                    We do not sell personal data to advertisers. Your data is used exclusively to calibrate compatibility scores, diagnose skill deficits, and generate personalized roadmaps.
                  </p>
                  <p>
                    You may update or delete your profile and learning roadmap at any time from your account settings.
                  </p>
                </>
              ) : (
                <>
                  <p>
                    By using SkillPilot, you acknowledge that career match scores, readiness ratings, and milestone schedules are recommendations generated from self-reported data and curated industry benchmarks.
                  </p>
                  <p>
                    SkillPilot provides educational planning assistance and does not guarantee employment or specific salary outcomes.
                  </p>
                  <p>
                    All intellectual property associated with the SkillPilot career intelligence framework remains the property of the platform creators.
                  </p>
                </>
              )}
            </div>
            <div className="pt-2 flex justify-end">
              <button
                onClick={() => setLegalModal(null)}
                className="px-4 py-2 bg-blue-600 hover:bg-blue-500 text-white font-bold text-xs rounded-xl transition cursor-pointer"
              >
                Close
              </button>
            </div>
          </div>
        </div>
      )}
    </footer>
  );
};
