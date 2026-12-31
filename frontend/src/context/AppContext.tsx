import React, { createContext, useContext, useState, useEffect, useCallback, useRef } from 'react';
import { PageId, UserRole, UserProfile } from '../types';
import {
  DEFAULT_ADMIN_WORKSPACE,
  getAdminWorkspacePath,
  parseAdminWorkspaceFromLocation,
} from '../features/admin/routing';
import { 
  authApi, 
  onUnauthorized, 
  getStoredToken, 
  setStoredToken 
} from '../api';

export interface ToastAlert {
  id: string;
  type: 'success' | 'info' | 'warning' | 'error';
  message: string;
}

const EMPTY_USER_PROFILE: UserProfile = {
  id: '',
  name: 'Guest',
  email: '',
  title: '',
  education: '',
  experienceYears: 0,
  location: '',
  skills: [],
  completionPercentage: 0
};

export interface AppContextType {
  // Global Session State
  userRole: UserRole;
  setUserRole: (role: UserRole) => void;
  token: string | null;
  setToken: (t: string | null) => void;
  isLoadingAuth: boolean;
  userProfile: UserProfile;
  setUserProfile: React.Dispatch<React.SetStateAction<UserProfile>>;
  loginWithAuthData: (authToken: string, profile: UserProfile, roleStr?: string, targetPage?: PageId) => void;
  logout: () => void;

  // Global Navigation State
  activePage: PageId;
  navigateTo: (page: PageId, options?: { replace?: boolean }) => void;

  // Global Toast Notifications
  toasts: ToastAlert[];
  showToast: (message: string, type?: ToastAlert['type']) => void;
  removeToast: (id: string) => void;
}

const AppContext = createContext<AppContextType | undefined>(undefined);

const getPathForPage = (page: PageId): string => {
  if (page === 'landing') return '/';
  if (page === 'questionnaire') return '/discovery?step=assessment';
  if (page === 'results') return '/matches';
  if (page === 'target-selection') return '/target';
  if (page === 'skill-gap') return '/gap-analysis';
  if (page === 'support') return '/support';
  if (page === 'assessment-v2') return '/assessment-v2';
  if (page === 'evidence') return '/evidence';
  if (page === 'guidance') return '/guidance';
  if (page === 'admin') return getAdminWorkspacePath(DEFAULT_ADMIN_WORKSPACE);
  return `/${page}`;
};

const getPageFromPath = (path: string): PageId => {
  const clean = path.trim().toLowerCase().replace(/\/$/, '');
  if (clean === '' || clean === '/landing' || clean === '/') return 'landing';
  if (clean === '/register') return 'register';
  if (clean === '/login') return 'login';
  if (clean === '/profile') return 'profile';
  if (clean === '/discovery') return 'discovery';
  if (clean === '/assessment' || clean === '/questionnaire') {
    if (typeof window !== 'undefined' && window.location.pathname !== '/discovery') {
      window.history.replaceState({ page: 'discovery' }, '', '/discovery?step=assessment');
    }
    return 'discovery';
  }
  if (clean === '/matches' || clean === '/results') return 'results';
  if (clean === '/target-selection' || clean === '/target') return 'target-selection';
  if (clean === '/skill-gap' || clean === '/gap-analysis') return 'skill-gap';
  if (clean === '/roadmap') return 'roadmap';
  if (clean === '/support') return 'support';
  if (clean === '/assessment-v2') return 'assessment-v2';
  if (clean === '/evidence') return 'evidence';
  if (clean === '/guidance') return 'guidance';
  if (clean === '/admin' || clean.startsWith('/admin/')) return 'admin';
  return 'landing';
};

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [userRole, setUserRoleState] = useState<UserRole>('guest');
  const [activePage, setActivePageState] = useState<PageId>(() => getPageFromPath(window.location.pathname));
  const [token, setTokenState] = useState<string | null>(() => getStoredToken());
  const [isLoadingAuth, setIsLoadingAuth] = useState<boolean>(() => Boolean(getStoredToken()));
  const [userProfile, setUserProfile] = useState<UserProfile>(EMPTY_USER_PROFILE);
  const [toasts, setToasts] = useState<ToastAlert[]>([]);

  const isInitializingRef = useRef(false);

  // Toast notifications
  const showToast = useCallback((message: string, type: ToastAlert['type'] = 'info') => {
    if (!message.trim()) return;
    const id = Date.now().toString();
    setToasts(prev => [...prev, { id, type, message }]);
    setTimeout(() => {
      setToasts(prev => prev.filter(t => t.id !== id));
    }, 4000);
  }, []);

  const removeToast = useCallback((id: string) => {
    setToasts(prev => prev.filter(t => t.id !== id));
  }, []);

  // Token management
  const setToken = useCallback((t: string | null) => {
    setTokenState(t);
    setStoredToken(t);
  }, []);

  // Navigation
  const navigateTo = useCallback((page: PageId, options?: { replace?: boolean }) => {
    window.scrollTo({ top: 0, behavior: 'smooth' });
    if (page === 'questionnaire') {
      const targetPath = '/discovery?step=assessment';
      if (options?.replace) {
        window.history.replaceState({ page: 'discovery' }, '', targetPath);
      } else {
        window.history.pushState({ page: 'discovery' }, '', targetPath);
      }
      setActivePageState('discovery');
      return;
    }
    if (page === 'admin') {
      const parsed = parseAdminWorkspaceFromLocation(window.location.pathname, window.location.search);
      const targetPath = parsed ? parsed.canonicalPath : getAdminWorkspacePath(DEFAULT_ADMIN_WORKSPACE);
      const targetWorkspace = parsed ? parsed.workspace : DEFAULT_ADMIN_WORKSPACE;
      if (options?.replace) {
        window.history.replaceState({ page: 'admin', workspace: targetWorkspace }, '', targetPath);
      } else if (window.location.pathname !== targetPath || window.location.search) {
        window.history.pushState({ page: 'admin', workspace: targetWorkspace }, '', targetPath);
      }
      setActivePageState('admin');
      return;
    }
    const targetPath = getPathForPage(page);
    const samePathWithQuery = window.location.pathname === targetPath && Boolean(window.location.search);
    if (options?.replace) {
      window.history.replaceState({ page }, '', samePathWithQuery ? targetPath + window.location.search : targetPath);
    } else if (window.location.pathname !== targetPath) {
      window.history.pushState({ page }, '', targetPath);
    }
    setActivePageState(page);
  }, []);

  // Full logout
  const logout = useCallback(() => {
    setToken(null);
    setUserRoleState('guest');
    setUserProfile(EMPTY_USER_PROFILE);
    navigateTo('landing');
    showToast('Logged out of session', 'info');
  }, [setToken, navigateTo, showToast]);

  // Role switching
  const setUserRole = useCallback((role: UserRole) => {
    if (role === 'guest') {
      logout();
      return;
    }
    setUserRoleState(role);
    if (role === 'admin') {
      navigateTo('admin');
      showToast('Switched to Administrator Workspace', 'info');
    } else if (role === 'student') {
      if (activePage === 'admin' || activePage === 'landing') {
        navigateTo('results');
      }
      showToast('Student workspace ready', 'success');
    }
  }, [logout, activePage, navigateTo, showToast]);

  // Login handler
  const loginWithAuthData = useCallback((
    authToken: string, 
    profile: UserProfile, 
    roleStr?: string, 
    targetPage?: PageId
  ) => {
    setToken(authToken);
    if (profile) {
      setUserProfile(profile);
    }
    const rStr = (roleStr || profile?.userRole || profile?.role || '').toLowerCase();
    const isAdmin = rStr === 'admin' || profile?.roles?.includes('ADMIN');
    const role: UserRole = isAdmin ? 'admin' : 'student';
    setUserRoleState(role);

    const destination = targetPage || (role === 'admin' ? 'admin' : 'results');
    navigateTo(destination);
  }, [setToken, navigateTo]);

  // Session restoration on startup
  const initializeSession = useCallback(async (savedToken: string) => {
    if (isInitializingRef.current) return;
    isInitializingRef.current = true;
    setIsLoadingAuth(true);

    try {
      const profile = await authApi.getMe();
      if (profile && profile.id) {
        setUserProfile(profile);
        const roleStr = (profile.userRole || profile.role || '').toLowerCase();
        const isAdmin = roleStr === 'admin' || profile.roles?.includes('ADMIN');
        const role: UserRole = isAdmin ? 'admin' : 'student';
        setUserRoleState(role);
        setTokenState(savedToken);

        const initialPage = getPageFromPath(window.location.pathname);
        if (role === 'admin') {
          if (initialPage === 'landing' || initialPage === 'login' || initialPage === 'register') {
            navigateTo('admin', { replace: true });
          } else {
            navigateTo(initialPage, { replace: true });
          }
        } else {
          if (initialPage === 'admin') {
            showToast('Access denied. Administrator privileges required.', 'error');
            navigateTo('results', { replace: true });
          } else if (initialPage === 'login' || initialPage === 'register' || initialPage === 'landing') {
            navigateTo('results', { replace: true });
          } else {
            navigateTo(initialPage, { replace: true });
          }
        }
      }
    } catch (err: any) {
      if (err?.status === 401) {
        setStoredToken(null);
        setTokenState(null);
        setUserRoleState('guest');
        const initialPage = getPageFromPath(window.location.pathname);
        if (['admin', 'profile', 'skill-gap', 'roadmap', 'target-selection'].includes(initialPage)) {
          navigateTo('login', { replace: true });
        }
        showToast('Session expired. Please sign in again.', 'warning');
      } else {
        console.warn('Backend unavailable during session restoration. Retaining stored session.');
      }
    } finally {
      setIsLoadingAuth(false);
      isInitializingRef.current = false;
    }
  }, [navigateTo, showToast]);

  // Startup effect
  useEffect(() => {
    const savedToken = getStoredToken();
    if (savedToken) {
      initializeSession(savedToken);
    } else {
      setIsLoadingAuth(false);
    }
  }, [initializeSession]);

  // Handle global 401s from central API client
  useEffect(() => {
    const unsubscribe = onUnauthorized(() => {
      logout();
      showToast('Your session has expired. Please sign in again.', 'warning');
    });
    return unsubscribe;
  }, [logout, showToast]);

  // Popstate event listener for browser Back/Forward
  useEffect(() => {
    const handlePopState = (event: PopStateEvent) => {
      const pageFromState = event.state?.page as PageId | undefined;
      const pageFromUrl = getPageFromPath(window.location.pathname);
      const targetPage = pageFromState || pageFromUrl;
      setActivePageState(targetPage);
    };

    window.addEventListener('popstate', handlePopState);
    return () => window.removeEventListener('popstate', handlePopState);
  }, []);

  return (
    <AppContext.Provider value={{
      userRole,
      setUserRole,
      token,
      setToken,
      isLoadingAuth,
      userProfile,
      setUserProfile,
      loginWithAuthData,
      logout,
      activePage,
      navigateTo,
      toasts,
      showToast,
      removeToast
    }}>
      {children}
    </AppContext.Provider>
  );
};

export const useApp = () => {
  const context = useContext(AppContext);
  if (!context) {
    throw new Error('useApp must be used within an AppProvider');
  }
  return context;
};
