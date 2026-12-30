/**
 * SkillPilot – AI-Powered Career Intelligence & Roadmap Platform
 */

import React, { Suspense, lazy } from 'react';
import { AppProvider, useApp } from './context/AppContext';
import { Header } from './components/Header';
import { Footer } from './components/Footer';
import { ToastContainer } from './components/ToastContainer';
import { AiAssistantWidget } from './components/AiAssistantWidget';
import { Compass } from 'lucide-react';

// Route-level lazy loading to reduce initial client bundle size
const HomePage = lazy(() => import('./pages/HomePage').then(m => ({ default: m.HomePage })));
const RegistrationPage = lazy(() => import('./pages/RegistrationPage').then(m => ({ default: m.RegistrationPage })));
const LoginPage = lazy(() => import('./pages/LoginPage').then(m => ({ default: m.LoginPage })));
const ProfilePage = lazy(() => import('./pages/ProfilePage').then(m => ({ default: m.ProfilePage })));
const CareerDiscoveryPage = lazy(() => import('./pages/CareerDiscoveryPage').then(m => ({ default: m.CareerDiscoveryPage })));
const QuestionnairePage = lazy(() => import('./pages/QuestionnairePage').then(m => ({ default: m.QuestionnairePage })));
const CareerResultsPage = lazy(() => import('./pages/CareerResultsPage').then(m => ({ default: m.CareerResultsPage })));
const TargetCareerSelectionPage = lazy(() => import('./pages/TargetCareerSelectionPage').then(m => ({ default: m.TargetCareerSelectionPage })));
const SkillGapAnalysisPage = lazy(() => import('./pages/SkillGapAnalysisPage').then(m => ({ default: m.SkillGapAnalysisPage })));
const RoadmapPage = lazy(() => import('./pages/RoadmapPage').then(m => ({ default: m.RoadmapPage })));
const SupportPage = lazy(() => import('./pages/SupportPage').then(m => ({ default: m.SupportPage })));
const ProgressiveAssessmentPage = lazy(() => import('./features/assessment-v2/ProgressiveAssessmentPage').then(m => ({ default: m.ProgressiveAssessmentPage })));
const SkillEvidencePage = lazy(() => import('./features/assessment-v2/SkillEvidencePage').then(m => ({ default: m.SkillEvidencePage })));
const GuidancePage = lazy(() => import('./features/guidance-v2/GuidancePage').then(m => ({ default: m.GuidancePage })));
const AdminDashboardPage = lazy(() => import('./pages/AdminDashboardPage').then(m => ({ default: m.AdminDashboardPage })));

const PageLoadingFallback: React.FC = () => (
  <div className="flex-1 w-full py-20 flex flex-col items-center justify-center space-y-3">
    <div className="w-10 h-10 rounded-xl bg-slate-900 text-blue-400 flex items-center justify-center shadow-sm">
      <Compass className="w-5 h-5 animate-spin" />
    </div>
    <p className="text-xs text-slate-500">Loading SkillPilot view...</p>
  </div>
);

const MainContent: React.FC = () => {
  const { activePage, isLoadingAuth } = useApp();

  const isProtectedRoute = ['profile', 'skill-gap', 'roadmap', 'target-selection', 'support', 'assessment-v2', 'evidence', 'guidance'].includes(activePage);

  if (isLoadingAuth && isProtectedRoute) {
    return (
      <main className="flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-16 flex flex-col items-center justify-center space-y-4">
        <div className="w-12 h-12 rounded-2xl bg-slate-900 text-blue-400 flex items-center justify-center shadow-md animate-pulse">
          <Compass className="w-6 h-6 animate-spin" />
        </div>
        <div className="text-center space-y-1">
          <p className="text-sm font-bold text-slate-900">SkillPilot Session Restoration</p>
          <p className="text-xs text-slate-500">Verifying secure authentication and loading your profile context...</p>
        </div>
      </main>
    );
  }

  return (
    <main className={activePage === 'landing' ? 'flex-1 w-full overflow-x-hidden' : 'flex-1 max-w-7xl w-full mx-auto px-4 sm:px-6 lg:px-8 py-8'}>
      <Suspense fallback={<PageLoadingFallback />}>
        {activePage === 'landing' && <HomePage />}
        {activePage === 'register' && <RegistrationPage />}
        {activePage === 'login' && <LoginPage />}
        {activePage === 'profile' && <ProfilePage />}
        {activePage === 'discovery' && <CareerDiscoveryPage />}
        {activePage === 'questionnaire' && <QuestionnairePage />}
        {activePage === 'results' && <CareerResultsPage />}
        {activePage === 'target-selection' && <TargetCareerSelectionPage />}
        {activePage === 'skill-gap' && <SkillGapAnalysisPage />}
        {activePage === 'roadmap' && <RoadmapPage />}
        {activePage === 'support' && <SupportPage />}
        {activePage === 'assessment-v2' && <ProgressiveAssessmentPage />}
        {activePage === 'evidence' && <SkillEvidencePage />}
        {activePage === 'guidance' && <GuidancePage />}
      </Suspense>
    </main>
  );
};

const MainLayout: React.FC = () => {
  const { activePage } = useApp();

  if (activePage === 'admin') {
    return (
      <Suspense fallback={<PageLoadingFallback />}>
        <AdminDashboardPage />
      </Suspense>
    );
  }

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 flex flex-col font-sans selection:bg-blue-100 selection:text-blue-900">
      <Header />
      <MainContent />
      <Footer />
      <AiAssistantWidget />
    </div>
  );
};

export default function App() {
  return (
    <AppProvider>
      <MainLayout />
      <ToastContainer />
    </AppProvider>
  );
}
