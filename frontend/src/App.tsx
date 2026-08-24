import React, { useState, useEffect } from 'react';
import { BrowserRouter, Routes, Route, useNavigate } from 'react-router-dom';
import { Shield, MessageSquare, Users, LogOut } from 'lucide-react';
import { stompService } from './api/stompClient';
import { setAuthToken } from './api/httpClient';
import { ChatView } from './features/messaging/ChatView';
import { LoginPage } from './features/auth/components/LoginPage';
import { SignInPage } from './features/auth/components/SignInPage';
import { RegisterPage } from './features/auth/components/RegisterPage';
import { EmailVerificationPending } from './features/auth/components/EmailVerificationPending';
import { VerifyEmailPage } from './features/auth/components/VerifyEmailPage';
import { ForgotPasswordPage } from './features/auth/components/ForgotPasswordPage';
import { ResetPasswordPage } from './features/auth/components/ResetPasswordPage';
import { OAuthCallbackHandler } from './features/auth/components/OAuthCallbackHandler';
import { ProtectedRoute } from './shared/components/ProtectedRoute';
import { useAuthStore } from './features/auth/store/authStore';
import { authService } from './features/auth/services/authApi';
import { useSessionRefresh } from './features/auth/hooks/useSessionRefresh';

interface UserContact {
  id: string;
  name: string;
}

const DEMO_CONTACTS: UserContact[] = [
  { id: 'bob-test-uuid', name: 'Bob Smith' },
  { id: 'alice-test-uuid', name: 'Alice Walker' },
  { id: 'charlie-test-uuid', name: 'Charlie Brown' },
];

const MainChatDashboard: React.FC = () => {
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const currentUser = user?.userId || 'alice-test-uuid';
  const [activeContact, setActiveContact] = useState<UserContact | null>(DEMO_CONTACTS[0]);

  // Activate background silent session refresh (US3 - T040/T067)
  useSessionRefresh();

  useEffect(() => {
    const mockToken = `mock-jwt-token-for-${currentUser}`;
    setAuthToken(mockToken);
    stompService.initialize(mockToken);

    return () => {
      stompService.disconnect();
    };
  }, [currentUser]);

  const handleLogout = async () => {
    await authService.logout();
    navigate('/login');
  };

  return (
    <div className="flex h-screen w-screen bg-slate-950 text-slate-100 antialiased overflow-hidden font-sans">
      {/* Sidebar */}
      <aside className="w-80 border-r border-slate-800 bg-slate-900/50 flex flex-col flex-shrink-0">
        {/* Brand & User Profile */}
        <div className="h-16 px-4 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center space-x-2 text-cyan-400">
            <Shield className="w-6 h-6" />
            <span className="font-bold tracking-tight text-lg text-slate-100">ChatMessage</span>
          </div>

          <div className="flex items-center space-x-2">
            {user?.profilePictureUrl && (
              <img
                src={user.profilePictureUrl}
                alt={user.displayName}
                className="w-7 h-7 rounded-full border border-cyan-500/40"
              />
            )}
            <button
              onClick={handleLogout}
              title="Sign Out"
              className="p-1.5 rounded-lg text-slate-400 hover:text-red-400 hover:bg-slate-800/80 transition"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* User Info */}
        {user && (
          <div className="px-4 py-2 bg-slate-900/80 border-b border-slate-800/50 text-xs text-slate-400 flex items-center justify-between">
            <span className="truncate">{user.displayName || user.email}</span>
            <span className="text-[10px] bg-cyan-950 text-cyan-400 px-1.5 py-0.5 rounded border border-cyan-800/40">
              {user.authMethod}
            </span>
          </div>
        )}

        {/* Contacts */}
        <div className="p-3">
          <div className="text-[11px] uppercase tracking-wider font-semibold text-slate-500 px-3 py-2 flex items-center space-x-1.5">
            <Users className="w-3.5 h-3.5" />
            <span>Encrypted Chats</span>
          </div>
          <div className="space-y-1">
            {DEMO_CONTACTS.filter((c) => c.id !== currentUser).map((contact) => {
              const isActive = activeContact?.id === contact.id;

              return (
                <button
                  key={contact.id}
                  onClick={() => setActiveContact(contact)}
                  className={`w-full text-left p-3 rounded-xl flex items-center space-x-3 transition ${
                    isActive
                      ? 'bg-cyan-950/40 border border-cyan-800/60 text-slate-100 shadow-sm'
                      : 'hover:bg-slate-800/60 text-slate-400 hover:text-slate-200 border border-transparent'
                  }`}
                >
                  <div className="w-9 h-9 rounded-full bg-gradient-to-tr from-cyan-600 to-blue-600 flex items-center justify-center font-bold text-white text-xs">
                    {contact.name.substring(0, 2).toUpperCase()}
                  </div>
                  <div className="flex-1 min-w-0">
                    <p className="font-medium text-sm text-slate-200 truncate">{contact.name}</p>
                    <p className="text-xs text-slate-500 truncate">E2EE Chat</p>
                  </div>
                </button>
              );
            })}
          </div>
        </div>
      </aside>

      {/* Main Chat Container */}
      <main className="flex-1 flex flex-col min-w-0">
        {activeContact ? (
          <ChatView
            key={activeContact.id}
            localUserId={currentUser}
            remoteUserId={activeContact.id}
            remoteUserName={activeContact.name}
          />
        ) : (
          <div className="flex-1 flex flex-col items-center justify-center text-slate-500 space-y-2">
            <MessageSquare className="w-12 h-12 stroke-[1.5]" />
            <p className="text-sm">Select a contact to start an end-to-end encrypted chat</p>
          </div>
        )}
      </main>
    </div>
  );
};

export const App: React.FC = () => {
  const { setLoading, setUser, clearUser } = useAuthStore();

  useEffect(() => {
    async function checkCurrentSession() {
      try {
        const currentUser = await authService.getMe();
        setUser(currentUser);
      } catch {
        clearUser();
      } finally {
        setLoading(false);
      }
    }

    checkCurrentSession();
  }, [clearUser, setLoading, setUser]);

  return (
    <BrowserRouter>
      <Routes>
        <Route path="/login" element={<LoginPage />} />
        <Route path="/signin" element={<SignInPage />} />
        <Route path="/register" element={<RegisterPage />} />
        <Route path="/verify-pending" element={<EmailVerificationPending />} />
        <Route path="/verify-email" element={<VerifyEmailPage />} />
        <Route path="/forgot-password" element={<ForgotPasswordPage />} />
        <Route path="/reset-password" element={<ResetPasswordPage />} />
        <Route path="/auth/callback" element={<OAuthCallbackHandler />} />
        <Route
          path="/*"
          element={
            <ProtectedRoute>
              <MainChatDashboard />
            </ProtectedRoute>
          }
        />
      </Routes>
    </BrowserRouter>
  );
};

export default App;
