import { useCallback } from 'react';
import { useApp } from '../../context/AppContext';
import { 
  authApi, 
  LoginRequest, 
  RegisterRequest, 
  VerifyEmailRequest, 
  ResetPasswordRequest, 
  AuthResponse 
} from '../../api';

export function useAuth() {
  const { 
    userRole, 
    setUserRole, 
    token, 
    setToken, 
    userProfile, 
    setUserProfile, 
    isLoadingAuth, 
    loginWithAuthData, 
    navigateTo, 
    showToast 
  } = useApp();

  const login = useCallback(async (payload: LoginRequest): Promise<AuthResponse> => {
    const res = await authApi.login(payload);
    const roleStr = res.userRole || res.userProfile?.userRole || res.userProfile?.role;
    if (res.userProfile) {
      loginWithAuthData(res.token, res.userProfile, roleStr);
    }
    return res;
  }, [loginWithAuthData]);

  const register = useCallback(async (payload: RegisterRequest): Promise<AuthResponse> => {
    return authApi.register(payload);
  }, []);

  const verifyEmail = useCallback(async (payload: VerifyEmailRequest): Promise<AuthResponse> => {
    const res = await authApi.verifyEmail(payload);
    if (res.userProfile) {
      loginWithAuthData(res.token, res.userProfile, res.userRole || 'student', 'profile');
    }
    return res;
  }, [loginWithAuthData]);

  const resendVerification = useCallback(async (email: string) => {
    return authApi.resendVerification(email);
  }, []);

  const forgotPassword = useCallback(async (email: string) => {
    return authApi.forgotPassword(email);
  }, []);

  const resetPassword = useCallback(async (payload: ResetPasswordRequest) => {
    return authApi.resetPassword(payload);
  }, []);

  const logout = useCallback(() => {
    setUserRole('guest');
  }, [setUserRole]);

  return {
    userRole,
    setUserRole,
    token,
    setToken,
    userProfile,
    setUserProfile,
    isLoadingAuth,
    isAuthenticated: userRole !== 'guest' && Boolean(token),
    isAdmin: userRole === 'admin',
    login,
    register,
    verifyEmail,
    resendVerification,
    forgotPassword,
    resetPassword,
    logout,
    navigateTo,
    showToast
  };
}
