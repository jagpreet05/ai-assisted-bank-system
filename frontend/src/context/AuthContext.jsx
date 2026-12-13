import { createContext, useContext, useState, useEffect, useCallback } from 'react';
import { authApi } from '../api/auth.js';
import { customersApi } from '../api/customers.js';
import {
  setToken,
  getToken,
  clearAuth,
  setUserInfo,
  getUserInfo,
  isTokenExpired,
  UNAUTHORIZED_EVENT,
} from '../api/client.js';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);       // { customerId, email, role, onboardingStatus, fullName }
  const [loading, setLoading] = useState(true); // true while checking stored token

  // Rehydrate session from localStorage on mount and sync fresh profile from backend
  useEffect(() => {
    let active = true;
    const stored = getUserInfo();
    const token = getToken();
    if (stored && token && !isTokenExpired(token)) {
      setUser(stored);
      setLoading(false);
      customersApi.getMe()
        .then((profile) => {
          if (!active || !profile) return;
          const synced = {
            ...stored,
            customerId: profile.customerId ?? stored.customerId,
            email: profile.email ?? stored.email,
            role: profile.role ?? stored.role,
            onboardingStatus: profile.onboardingStatus ?? stored.onboardingStatus,
            fullName: profile.fullName ?? stored.fullName,
          };
          setUserInfo(synced);
          setUser(synced);
        })
        .catch(() => {
          // 401 is handled globally by UNAUTHORIZED_EVENT; ignore transient network errors
        });
    } else {
      if (stored || token) {
        clearAuth();
      }
      setLoading(false);
    }
    return () => { active = false; };
  }, []);

  // Clear session state if an authenticated API request receives 401 Unauthorized
  useEffect(() => {
    const handleUnauthorized = () => {
      clearAuth();
      setUser(null);
    };
    window.addEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);
    return () => window.removeEventListener(UNAUTHORIZED_EVENT, handleUnauthorized);
  }, []);

  /**
   * Login: authenticate, store token & user info.
   */
  const login = useCallback(async (email, password) => {
    const data = await authApi.login(email, password);
    setToken(data.accessToken);

    // Fetch full profile for fullName
    let fullName = data.email;
    try {
      const profile = await customersApi.getById(data.customerId);
      fullName = profile.fullName;
    } catch {
      // non-critical, fallback to email
    }

    const userInfo = {
      customerId: data.customerId,
      email: data.email,
      role: data.role,
      onboardingStatus: data.onboardingStatus,
      fullName,
      expiresIn: data.expiresIn,
    };

    setUserInfo(userInfo);
    setUser(userInfo);
    return userInfo;
  }, []);

  /**
   * Logout: clear tokens and local state.
   */
  const logout = useCallback(() => {
    clearAuth();
    setUser(null);
  }, []);

  /**
   * Refresh user profile from backend.
   */
  const refreshUser = useCallback(async () => {
    if (!user) return;
    try {
      const profile = await customersApi.getById(user.customerId);
      const updated = { ...user, fullName: profile.fullName, onboardingStatus: profile.onboardingStatus };
      setUserInfo(updated);
      setUser(updated);
    } catch {
      // silently ignore
    }
  }, [user]);

  const isAdmin = user?.role === 'ADMIN';
  const isCustomer = user?.role === 'CUSTOMER';
  const isApproved = user?.onboardingStatus === 'APPROVED';

  return (
    <AuthContext.Provider value={{ user, loading, login, logout, refreshUser, isAdmin, isCustomer, isApproved }}>
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used inside AuthProvider');
  return ctx;
}
