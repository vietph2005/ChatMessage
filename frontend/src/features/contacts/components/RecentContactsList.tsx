import React from 'react';
import { MessageSquare, X, Shield } from 'lucide-react';
import { UserContact } from '../hooks/useRecentContacts';

interface RecentContactsListProps {
  contacts: UserContact[];
  activeContactId?: string;
  onSelectContact: (contact: UserContact) => void;
  onRemoveContact: (contactId: string) => void;
  isUserOnline: (userId: string) => boolean;
  onGoToDirectory: () => void;
}

export const RecentContactsList: React.FC<RecentContactsListProps> = ({
  contacts,
  activeContactId,
  onSelectContact,
  onRemoveContact,
  isUserOnline,
  onGoToDirectory,
}) => {
  if (contacts.length === 0) {
    return (
      <div className="flex-1 flex flex-col items-center justify-center p-6 text-center text-slate-500 space-y-3">
        <div className="w-12 h-12 rounded-2xl bg-slate-900/80 border border-slate-800 flex items-center justify-center text-slate-500">
          <MessageSquare className="w-6 h-6 stroke-[1.5]" />
        </div>
        <div>
          <p className="text-xs font-medium text-slate-400">Chưa có cuộc trò chuyện nào</p>
          <p className="text-[11px] text-slate-600 max-w-xs mt-1">
            Chọn một người từ tab <strong>Danh bạ</strong> hoặc tìm kiếm để bắt đầu nhắn tin mã hóa đầu cuối (E2EE).
          </p>
        </div>
        <button
          onClick={onGoToDirectory}
          className="mt-1 px-3 py-1.5 rounded-xl bg-cyan-950/60 border border-cyan-800/50 text-xs font-medium text-cyan-400 hover:bg-cyan-900/60 transition"
        >
          Mở danh bạ người dùng
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-1">
      <div className="px-3 py-1.5 text-[11px] font-semibold text-slate-500 uppercase tracking-wider flex items-center justify-between">
        <span>Cuộc trò chuyện gần đây ({contacts.length})</span>
      </div>

      {contacts.map((contact) => {
        const isOnline = isUserOnline(contact.id);
        const isActive = activeContactId === contact.id;
        const initials = (contact.name || contact.email || 'U').substring(0, 2).toUpperCase();

        return (
          <div
            key={contact.id}
            onClick={() => onSelectContact(contact)}
            className={`group w-full text-left p-2.5 rounded-xl flex items-center space-x-3 transition cursor-pointer relative ${
              isActive
                ? 'bg-cyan-950/50 border border-cyan-800/60 text-slate-100 shadow-sm'
                : 'hover:bg-slate-800/60 text-slate-400 hover:text-slate-200 border border-transparent'
            }`}
          >
            {/* Avatar with Presence dot */}
            <div className="relative flex-shrink-0">
              {contact.avatarUrl ? (
                <img
                  src={contact.avatarUrl}
                  alt={contact.name}
                  className="w-9 h-9 rounded-full object-cover border border-slate-700"
                />
              ) : (
                <div className="w-9 h-9 rounded-full bg-gradient-to-tr from-cyan-600 to-blue-600 flex items-center justify-center font-bold text-white text-xs shadow-sm">
                  {initials}
                </div>
              )}
              <span
                className={`absolute bottom-0 right-0 w-2.5 h-2.5 rounded-full border-2 border-slate-900 ${
                  isOnline ? 'bg-emerald-400 ring-2 ring-emerald-400/20' : 'bg-slate-500'
                }`}
                title={isOnline ? 'Đang trực tuyến' : 'Ngoại tuyến'}
              />
            </div>

            {/* Contact details */}
            <div className="flex-1 min-w-0">
              <div className="flex items-center justify-between">
                <p className="font-medium text-xs text-slate-200 truncate">{contact.name}</p>
                {contact.hasPrekeys && (
                  <span title="E2EE Ready">
                    <Shield className="w-3 h-3 text-cyan-400 flex-shrink-0 ml-1" />
                  </span>
                )}
              </div>
              <p className="text-[11px] text-slate-500 truncate">{contact.email || 'Mã hóa E2EE'}</p>
            </div>

            {/* Remove button */}
            <button
              onClick={(e) => {
                e.stopPropagation();
                onRemoveContact(contact.id);
              }}
              title="Xóa khỏi danh sách gần đây"
              className="opacity-0 group-hover:opacity-100 p-1 text-slate-500 hover:text-red-400 transition"
            >
              <X className="w-3.5 h-3.5" />
            </button>
          </div>
        );
      })}
    </div>
  );
};
