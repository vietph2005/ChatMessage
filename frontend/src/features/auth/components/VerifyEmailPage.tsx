import React, { useEffect, useState } from 'react';
import { useSearchParams, Link } from 'react-router-dom';
import { authService } from '../services/authApi';

export const VerifyEmailPage: React.FC = () => {
  const [searchParams] = useSearchParams();
  const token = searchParams.get('token') || '';
  const [status, setStatus] = useState<'verifying' | 'success' | 'error'>('verifying');
  const [errorMessage, setErrorMessage] = useState<string>('');

  useEffect(() => {
    async function activate() {
      if (!token) {
        setStatus('error');
        setErrorMessage('Missing verification token.');
        return;
      }
      try {
        await authService.verifyEmail(token);
        setStatus('success');
      } catch (err: any) {
        setStatus('error');
        const data = err.response?.data;
        if (data?.errorCode === 'VERIFICATION_TOKEN_EXPIRED') {
          setErrorMessage('This verification link has expired. Please request a new one.');
        } else if (data?.errorCode === 'VERIFICATION_TOKEN_CONSUMED') {
          setErrorMessage('This email has already been verified. You can sign in directly.');
        } else {
          setErrorMessage(data?.message || 'Verification failed.');
        }
      }
    }

    activate();
  }, [token]);

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-indigo-950 via-slate-900 to-black p-4">
      <div className="w-full max-w-md rounded-3xl border border-white/10 bg-white/5 p-8 text-center shadow-2xl backdrop-blur-2xl sm:p-10">
        {status === 'verifying' && (
          <div>
            <div className="h-10 w-10 animate-spin rounded-full border-4 border-indigo-600 border-t-transparent mx-auto"></div>
            <h2 className="mt-4 text-xl font-bold text-white">Verifying your email...</h2>
          </div>
        )}

        {status === 'success' && (
          <div>
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-emerald-500/10 text-3xl">
              ✅
            </div>
            <h2 className="mt-4 text-xl font-bold text-white">Email Verified!</h2>
            <p className="mt-2 text-sm text-slate-300">Your account is now active. You can sign in and start chatting securely.</p>
            <Link
              to="/signin"
              className="mt-6 inline-block w-full rounded-2xl bg-indigo-600 px-5 py-3 text-sm font-semibold text-white hover:bg-indigo-500"
            >
              Sign In
            </Link>
          </div>
        )}

        {status === 'error' && (
          <div>
            <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-red-500/10 text-3xl">
              ⚠️
            </div>
            <h2 className="mt-4 text-xl font-bold text-white">Verification Failed</h2>
            <p className="mt-2 text-sm text-red-300">{errorMessage}</p>
            <Link
              to="/signin"
              className="mt-6 inline-block w-full rounded-2xl border border-white/10 bg-white/10 px-5 py-3 text-sm font-semibold text-white hover:bg-white/20"
            >
              Back to Sign In
            </Link>
          </div>
        )}
      </div>
    </div>
  );
};

export default VerifyEmailPage;
