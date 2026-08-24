import React from 'react';
import { useGoogleOAuth } from '../hooks/useGoogleOAuth';
import { useAuthStore } from '../store/authStore';
import { Link } from 'react-router-dom';

export const LoginPage: React.FC = () => {
  const { initiateGoogleLogin } = useGoogleOAuth();
  const { evictionNotice } = useAuthStore();

  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-indigo-950 via-slate-900 to-black p-4 selection:bg-indigo-500 selection:text-white">
      <div className="relative w-full max-w-md overflow-hidden rounded-3xl border border-white/10 bg-white/5 p-8 shadow-2xl backdrop-blur-2xl sm:p-10">
        {/* Glow effect */}
        <div className="absolute -top-24 -left-24 h-48 w-48 rounded-full bg-indigo-500/20 blur-3xl pointer-events-none" />
        <div className="absolute -bottom-24 -right-24 h-48 w-48 rounded-full bg-purple-500/20 blur-3xl pointer-events-none" />

        {/* Header */}
        <div className="text-center">
          <div className="mx-auto flex h-14 w-14 items-center justify-center rounded-2xl bg-gradient-to-tr from-indigo-600 to-violet-500 shadow-lg shadow-indigo-500/30">
            <svg className="h-7 w-7 text-white" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path strokeLinecap="round" strokeLinejoin="round" strokeWidth="2" d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z" />
            </svg>
          </div>
          <h1 className="mt-5 text-2xl font-extrabold tracking-tight text-white sm:text-3xl">
            Welcome to ChatMessage
          </h1>
          <p className="mt-2 text-sm text-slate-400">
            End-to-End Encrypted Secure Messaging
          </p>
        </div>

        {/* Eviction Notice Banner (FR-021) */}
        {evictionNotice && (
          <div className="mt-6 rounded-2xl border border-amber-500/30 bg-amber-500/10 p-4 text-amber-300 backdrop-blur-md">
            <div className="flex items-start gap-3">
              <span className="text-lg">⚠️</span>
              <div className="text-sm font-medium leading-relaxed">{evictionNotice}</div>
            </div>
          </div>
        )}

        {/* Actions */}
        <div className="mt-8 space-y-4">
          <button
            id="google-signin-btn"
            type="button"
            onClick={initiateGoogleLogin}
            className="group relative flex w-full items-center justify-center gap-3 rounded-2xl border border-white/10 bg-white/10 px-5 py-3.5 text-sm font-semibold text-white shadow-lg transition-all duration-200 hover:bg-white/20 hover:scale-[1.01] active:scale-[0.99]"
          >
            {/* Google G Logo */}
            <svg className="h-5 w-5" viewBox="0 0 24 24">
              <path
                fill="#4285F4"
                d="M23.745 12.27c0-.7-.06-1.4-.19-2.07H12v4.51h6.6c-.29 1.52-1.14 2.82-2.4 3.68v3.05h3.88c2.27-2.09 3.66-5.17 3.66-9.17z"
              />
              <path
                fill="#34A853"
                d="M12 24c3.24 0 5.95-1.08 7.93-2.91l-3.88-3.05c-1.08.72-2.45 1.16-4.05 1.16-3.12 0-5.77-2.1-6.72-4.93H1.25v3.15C3.26 21.36 7.34 24 12 24z"
              />
              <path
                fill="#FBBC05"
                d="M5.28 14.27c-.25-.72-.38-1.49-.38-2.27s.13-1.55.38-2.27V6.58H1.25C.45 8.18 0 10.04 0 12s.45 3.82 1.25 5.42l4.03-3.15z"
              />
              <path
                fill="#EA4335"
                d="M12 4.75c1.77 0 3.35.61 4.6 1.8l3.42-3.42C17.95 1.19 15.24 0 12 0 7.34 0 3.26 2.64 1.25 6.58l4.03 3.15c.95-2.83 3.6-4.98 6.72-4.98z"
              />
            </svg>
            <span>Continue with Google</span>
          </button>

          <div className="relative my-6 text-center">
            <div className="absolute inset-0 flex items-center">
              <div className="w-full border-t border-white/10" />
            </div>
            <span className="relative bg-slate-900/80 px-3 text-xs uppercase tracking-wider text-slate-400">
              or
            </span>
          </div>

          <Link
            to="/register"
            className="flex w-full items-center justify-center rounded-2xl border border-indigo-500/30 bg-indigo-500/10 px-5 py-3.5 text-sm font-semibold text-indigo-300 transition-all duration-200 hover:bg-indigo-500/20 hover:text-white"
          >
            Create account with email
          </Link>
        </div>

        {/* Footer */}
        <p className="mt-8 text-center text-xs text-slate-500">
          By signing in, you agree to our Terms of Service and Privacy Policy. E2EE identity keys are generated locally on your device.
        </p>
      </div>
    </div>
  );
};

export default LoginPage;
