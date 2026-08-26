import React, { useState, useEffect } from 'react';
import { Users, RefreshCw, Shield } from 'lucide-react';
import { userService, UserSummary } from '../../user/userService';
import { UserContact } from '../hooks/useRecentContacts';

interface UserDirectoryListProps {
  activeContactId?: string;
  onSelectContact: (contact: UserContact) => void;
  isUserOnline: (userId: string) => boolean;
}

export const UserDirectoryList: React.FC<UserDirectoryListProps> = ({
  activeContactId,
  onSelectContact,
  isUserOnline,
}) => {
  const [users, setUsers] = useState<UserSummary[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  const fetchDirectory = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await userService.listUsers(0, 100);
      setUsers(data);
    } catch (err: any) {
      console.error('Failed to load user directory:', err);
      setError('Không thể tải danh bạ người dùng.');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchDirectory();
  }, []);

  if (loading) {
    return (
      <div className="flex-1 flex flex-col items-center justify-center p-6 text-slate-500 space-y-2">
        <div className="animate-spin rounded-full h-6 w-6 border-t-2 border-cyan-500"></div>
        <p className="text-xs">Đang tải danh bạ người dùng thật...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="flex-1 flex flex-col items-center justify-center p-6 text-center text-slate-500 space-y-3">
        <p className="text-xs text-red-400">{error}</p>
        <button
          onClick={fetchDirectory}
          className="inline-flex items-center space-x-1.5 px-3 py-1.5 rounded-lg bg-slate-800 hover:bg-slate-700 text-slate-300 text-xs transition"
        >
          <RefreshCw className="w-3.5 h-3.5" />
          <span>Thử lại</span>
        </button>
      </div>
    );
  }

  if (users.length === 0) {
    return (
      <div className="flex-1 flex flex-col items-center justify-center p-6 text-center text-slate-500 space-y-2">
        <Users className="w-8 h-8 stroke-[1.5] text-slate-600 mb-1" />
        <p className="text-xs font-medium text-slate-400">Chưa có người dùng nào khác</p>
        <p className="text-[11px] text-slate-600 max-w-xs">
          Hãy mời bạn bè hoặc đồng nghiệp đăng ký tài khoản để bắt đầu trò chuyện mã hóa đầu cuối!
        </p>
        <button
          onClick={fetchDirectory}
          className="mt-2 inline-flex items-center space-x-1 px-2.5 py-1 rounded-lg bg-slate-900 border border-slate-800 text-[11px] text-cyan-400 hover:bg-slate-800 transition"
        >
          <RefreshCw className="w-3 h-3" />
          <span>Làm mới</span>
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-1">
      <div className="px-3 py-1.5 text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center justify-between">
        <span>Tất cả người dùng ({users.length})</span>
        <button
          onClick={fetchDirectory}
          title="Làm mới danh sách"
          className="p-1 rounded text-slate-500 hover:text-cyan-400 transition"
        >
          <RefreshCw className="w-3 h-3" />
        </button>
      </div>

      {users.map((u) => {
        const isOnline = isUserOnline(u.userId);
        const isActive = activeContactId === u.userId;
        const initials = (u.displayName || u.email || 'U').substring(0, 2).toUpperCase();

        return (
          <button
            key={u.userId}
            onClick={() =>
              onSelectContact({
                id: u.userId,
                name: u.displayName || u.email,
                email: u.email,
                avatarUrl: u.profilePictureUrl,
                hasPrekeys: u.hasPrekeys,
              })
            }
            className={`group w-full text-left p-2.5 rounded-xl flex items-center space-x-3 transition cursor-pointer relative ${
              isActive
                ? 'bg-cyan-950/50 border border-cyan-800/60 text-slate-100 shadow-sm'
                : 'hover:bg-slate-800/60 text-slate-400 hover:text-slate-200 border border-transparent'
            }`}
          >
            {/* Avatar with Online indicator */}
            <div className="relative flex-shrink-0">
              {u.profilePictureUrl ? (
                <img
                  src={u.profilePictureUrl}
                  alt={u.displayName}
                  className="w-9 h-9 rounded-full object-cover border border-slate-700"
                />
              ) : (
                <div className="w-9 h-9 rounded-full bg-gradient-to-tr from-cyan-600 to-blue-600 flex items-center justify-center font-bold text-white text-xs shadow-sm">
                  {initials}
                </div>
              )}
              {/* Presence Dot */}
              <span
                className={`absolute bottom-0 right-0 w-2.5 h-2.5 rounded-full border-2 border-slate-900 ${
                  isOnline ? 'bg-emerald-400 ring-2 ring-emerald-400/20' : 'bg-slate-500'
                }`}
                title={isOnline ? 'Đang trực tuyến' : 'Ngoại tuyến'}
              />
            </div>

            {/* Name & Email */}
            <div className="flex-1 min-w-0">
              <div className="flex items-center justify-between">
                <p className="font-medium text-xs text-slate-200 truncate">{u.displayName}</p>
                {u.hasPrekeys && (
                  <span title="E2EE Ready">
                    <Shield className="w-3 h-3 text-cyan-400 flex-shrink-0 ml-1" />
                  </span>
                )}
              </div>
              <p className="text-[11px] text-slate-400 truncate">{u.email}</p>
            </div>
          </button>
        );
      })}
    </div>
  );
};
