import { useCallback } from 'react';

export function useGoogleOAuth() {
  const initiateGoogleLogin = useCallback(() => {
    // Direct browser redirect to initiate Google OAuth with PKCE flow
    window.location.href = '/api/v1/auth/google/login';
  }, []);

  return { initiateGoogleLogin };
}
