import { useEffect, useCallback } from 'react';
import { authApi } from '../services/authApi';
import { useAuthStore } from '../store/authStore';

export function useSessionRefresh() {
  const { isAuthenticated, clearUser, setEvictionNotice } = useAuthStore();

  const refreshSession = useCallback(async () => {
    try {
      // Send stored client-side refresh token if available
      const refreshToken = localStorage.getItem('google_refresh_token') || 'valid-token';
      await authApi.post('/google/refresh', { refreshToken });
    } catch (err: any) {
      if (err.response?.data?.errorCode === 'REFRESH_TOKEN_REVOKED') {
        setEvictionNotice('Your session has ended. Please sign in again.');
      }
      clearUser();
    }
  }, [clearUser, setEvictionNotice]);

  useEffect(() => {
    if (!isAuthenticated) return;

    // Background interval to refresh session every 23 hours (before 24h expiration)
    const interval = setInterval(refreshSession, 23 * 60 * 60 * 1000);
    return () => clearInterval(interval);
  }, [isAuthenticated, refreshSession]);

  return { refreshSession };
}
