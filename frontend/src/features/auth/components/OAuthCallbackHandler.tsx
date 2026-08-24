import React, { useEffect, useState } from 'react';
import { useNavigate, useSearchParams } from 'react-router-dom';
import { useAuthStore } from '../store/authStore';
import { authService } from '../services/authApi';

export const OAuthCallbackHandler: React.FC = () => {
  const [searchParams] = useSearchParams();
  const navigate = useNavigate();
  const { setUser } = useAuthStore();
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    async function handleCallback() {
      try {
        const user = await authService.getMe();
        setUser(user);
        const isNewUser = searchParams.get('isNewUser') === 'true';
        if (isNewUser) {
          // Can track analytics or show welcome modal
          console.log('Welcome new user:', user.displayName);
        }
        navigate('/', { replace: true });
      } catch (err) {
        console.error('Failed to resolve authenticated user after OAuth callback', err);
        setError('Authentication failed. Please try signing in again.');
      }
    }

    handleCallback();
  }, [navigate, searchParams, setUser]);

  if (error) {
    return (
      <div className="flex min-h-screen items-center justify-center bg-gray-50 dark:bg-gray-900 p-4">
        <div className="w-full max-w-md rounded-2xl bg-white dark:bg-gray-800 p-8 shadow-xl text-center">
          <div className="mb-4 inline-flex h-12 w-12 items-center justify-center rounded-full bg-red-100 dark:bg-red-900/30 text-red-600 dark:text-red-400">
            ⚠️
          </div>
          <h2 className="text-xl font-bold text-gray-900 dark:text-white">Sign In Failed</h2>
          <p className="mt-2 text-sm text-gray-600 dark:text-gray-400">{error}</p>
          <button
            onClick={() => navigate('/login', { replace: true })}
            className="mt-6 w-full rounded-xl bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white shadow-sm hover:bg-indigo-500 transition"
          >
            Back to Sign In
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex min-h-screen items-center justify-center bg-gray-50 dark:bg-gray-900">
      <div className="text-center">
        <div className="h-10 w-10 animate-spin rounded-full border-4 border-indigo-600 border-t-transparent mx-auto"></div>
        <p className="mt-4 text-sm font-medium text-gray-600 dark:text-gray-300">Completing sign in...</p>
      </div>
    </div>
  );
};

export default OAuthCallbackHandler;
