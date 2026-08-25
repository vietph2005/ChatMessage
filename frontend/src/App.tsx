import React, { useState, useEffect } from 'react';
import { BrowserRouter, Routes, Route, useNavigate } from 'react-router-dom';
import { Shield, MessageSquare, LogOut } from 'lucide-react';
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
import { ensurePrekeysInitialized } from './features/prekey/initPrekeys';
import { ContactTabNavigation, ContactTab } from './features/contacts/components/ContactTabNavigation';
import { UserDirectoryList } from './features/contacts/components/UserDirectoryList';
import { RecentContactsList } from './features/contacts/components/RecentContactsList';
import { UserSearchInput } from './features/contacts/components/UserSearchInput';
import { useRecentContacts, UserContact } from './features/contacts/hooks/useRecentContacts';
import { usePresenceTracking } from './features/contacts/hooks/usePresenceTracking';

const MainChatDashboard: React.FC = () => {
  const { user } = useAuthStore();
  const navigate = useNavigate();
  const currentUser = user?.userId || '';

  const [activeTab, setActiveTab] = useState<ContactTab>('recent');
  const [activeContact, setActiveContact] = useState<UserContact | null>(null);

  // Custom hooks for recent contacts and real-time presence
  const { recentContacts, addOrPromoteContact, removeRecentContact } = useRecentContacts(currentUser);
  const { isUserOnline } = usePresenceTracking(currentUser);

  // Activate background silent session refresh
  useSessionRefresh();

  // Auto-select first contact if none active and recent exists
  useEffect(() => {
    if (!activeContact && recentContacts.length > 0) {
      setActiveContact(recentContacts[0]);
    }
  }, [recentContacts, activeContact]);

  // Ensure E2EE Keys are generated and published for the current user
  useEffect(() => {
    if (!currentUser) return;
    ensurePrekeysInitialized(currentUser);
  }, [currentUser]);

  // Connect STOMP WebSocket
  useEffect(() => {
    if (!currentUser) return;
    const token = `session-for-${currentUser}`;
    setAuthToken(token);
    stompService.initialize(token);

    return () => {
      stompService.disconnect();
    };
  }, [currentUser]);

  const handleSelectContact = (contact: UserContact) => {
    setActiveContact(contact);
    addOrPromoteContact(contact);
  };

  const handleLogout = async () => {
    await authService.logout();
    navigate('/login');
  };

  return (
    <div className="flex h-screen w-screen bg-slate-950 text-slate-100 antialiased overflow-hidden font-sans">
      {/* Sidebar */}
      <aside className="w-80 border-r border-slate-800 bg-slate-900/50 flex flex-col flex-shrink-0">
        {/* Brand & Current User Profile Header */}
        <div className="h-16 px-4 border-b border-slate-800 flex items-center justify-between">
          <div className="flex items-center space-x-2 text-cyan-400">
            <Shield className="w-6 h-6" />
            <span className="font-bold tracking-tight text-lg text-slate-100">ChatMessage</span>
          </div>

          <div className="flex items-center space-x-2">
            {user?.profilePictureUrl ? (
              <img
                src={user.profilePictureUrl}
                alt={user.displayName}
                className="w-7 h-7 rounded-full border border-cyan-500/40 object-cover"
              />
            ) : (
              <div className="w-7 h-7 rounded-full bg-cyan-900/80 border border-cyan-500/40 flex items-center justify-center text-xs font-bold text-cyan-300">
                {(user?.displayName || user?.email || 'U').substring(0, 2).toUpperCase()}
              </div>
            )}
            <button
              onClick={handleLogout}
              title="Đăng xuất"
              className="p-1.5 rounded-lg text-slate-400 hover:text-red-400 hover:bg-slate-800/80 transition"
            >
              <LogOut className="w-4 h-4" />
            </button>
          </div>
        </div>

        {/* Current User Info Bar */}
        {user && (
          <div className="px-4 py-2 bg-slate-900/80 border-b border-slate-800/50 text-xs text-slate-400 flex items-center justify-between">
            <div className="flex items-center space-x-2 truncate">
              <span className="w-2 h-2 rounded-full bg-emerald-400"></span>
              <span className="truncate font-medium text-slate-300">{user.displayName || user.email}</span>
            </div>
            <span className="text-[10px] bg-cyan-950 text-cyan-400 px-1.5 py-0.5 rounded border border-cyan-800/40">
              {user.authMethod || 'ACTIVE'}
            </span>
          </div>
        )}

        {/* Real-time Search Across Registered Users */}
        <UserSearchInput onSelectUser={handleSelectContact} isUserOnline={isUserOnline} />

        {/* 2-Tab Navigation: "Gần đây" and "Danh bạ" */}
        <ContactTabNavigation
          activeTab={activeTab}
          onTabChange={setActiveTab}
          recentCount={recentContacts.length}
        />

        {/* Contacts / Directory Content */}
        <div className="flex-1 overflow-y-auto px-3 pb-3">
          {activeTab === 'recent' ? (
            <RecentContactsList
              contacts={recentContacts}
              activeContactId={activeContact?.id}
              onSelectContact={handleSelectContact}
              onRemoveContact={removeRecentContact}
              isUserOnline={isUserOnline}
              onGoToDirectory={() => setActiveTab('directory')}
            />
          ) : (
            <UserDirectoryList
              activeContactId={activeContact?.id}
              onSelectContact={handleSelectContact}
              isUserOnline={isUserOnline}
            />
          )}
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
            onBack={() => setActiveContact(null)}
          />
        ) : (
          <div className="flex-1 flex flex-col items-center justify-center text-slate-500 space-y-3 p-6 text-center">
            <div className="w-16 h-16 rounded-2xl bg-slate-900 border border-slate-800 flex items-center justify-center text-cyan-400 shadow-inner">
              <MessageSquare className="w-8 h-8 stroke-[1.5]" />
            </div>
            <div>
              <h2 className="text-base font-semibold text-slate-200">Bắt đầu trò chuyện mã hóa</h2>
              <p className="text-xs text-slate-500 max-w-sm mt-1">
                Chọn người dùng từ tab <strong>Danh bạ</strong> hoặc nhập email ở thanh tìm kiếm để gửi tin nhắn bảo mật đầu cuối (E2EE).
              </p>
            </div>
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
