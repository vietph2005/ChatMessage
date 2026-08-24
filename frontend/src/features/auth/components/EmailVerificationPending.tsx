import React, { useState } from 'react';
import { useLocation, Link } from 'react-router-dom';
import { authService } from '../services/authApi';

export const EmailVerificationPending: React.FC = () => {
  const location = useLocation();
  const email = (location.state as any)?.email || '';
  const [resendStatus, setResendStatus] = useState<string | null>(null);
  const [isResending, setIsResending] = useState(false);

  const handleResend = async () => {
    if (!email) return;
    setIsResending(true);
    setResendStatus(null);
    try {
      await authService.resendVerification(email);
      setResendStatus('A new verification email has been sent! Check your inbox.');
    } catch (err: any) {
      if (err.response?.data?.errorCode === 'RESEND_RATE_LIMIT_EXCEEDED') {
        setResendStatus('Too many requests. Please wait a few minutes before resending.');
      } else {
        setResendStatus('Failed to resend verification email.');
      }
    } finally {
      setIsResending(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-indigo-950 via-slate-900 to-black p-4">
      <div className="w-full max-w-md rounded-3xl border border-white/10 bg-white/5 p-8 text-center shadow-2xl backdrop-blur-2xl sm:p-10">
        <div className="mx-auto flex h-16 w-16 items-center justify-center rounded-2xl bg-indigo-500/10 text-3xl text-indigo-400">
          ✉️
        </div>
        <h1 className="mt-5 text-2xl font-bold text-white">Check Your Inbox</h1>
        <p className="mt-2 text-sm text-slate-300 leading-relaxed">
          We sent a verification link to <strong className="text-white">{email || 'your email'}</strong>. Please click the link to activate your account.
        </p>

        {resendStatus && (
          <div className="mt-4 rounded-xl border border-indigo-500/30 bg-indigo-500/10 p-3 text-xs text-indigo-300">
            {resendStatus}
          </div>
        )}

        <div className="mt-6 space-y-3">
          <button
            onClick={handleResend}
            disabled={isResending || !email}
            className="w-full rounded-2xl border border-indigo-500/30 bg-indigo-500/20 px-4 py-3 text-sm font-semibold text-indigo-300 hover:bg-indigo-500/30 disabled:opacity-50 transition"
          >
            {isResending ? 'Sending...' : 'Resend Verification Email'}
          </button>

          <Link
            to="/login"
            className="block text-xs text-slate-400 hover:text-slate-200"
          >
            Back to Sign In
          </Link>
        </div>
      </div>
    </div>
  );
};

export default EmailVerificationPending;
