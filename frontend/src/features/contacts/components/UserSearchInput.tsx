import React, { useState, useRef } from 'react';
import { Search, X, Sparkles, UserPlus } from 'lucide-react';
import { userService, UserSummary } from '../../user/userService';
import { UserContact } from '../hooks/useRecentContacts';

interface UserSearchInputProps {
  onSelectUser: (contact: UserContact) => void;
  isUserOnline: (userId: string) => boolean;
}

export const UserSearchInput: React.FC<UserSearchInputProps> = ({
  onSelectUser,
  isUserOnline,
}) => {
  const [query, setQuery] = useState('');
  const [results, setResults] = useState<UserSummary[]>([]);
  const [isSearching, setIsSearching] = useState(false);
  const searchTimeoutRef = useRef<NodeJS.Timeout | null>(null);

  const handleQueryChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    const val = e.target.value;
    setQuery(val);

    if (searchTimeoutRef.current) {
      clearTimeout(searchTimeoutRef.current);
    }

    if (!val.trim()) {
      setResults([]);
      setIsSearching(false);
      return;
    }

    setIsSearching(true);
    searchTimeoutRef.current = setTimeout(async () => {
      try {
        const found = await userService.searchUsers(val);
        setResults(found);
      } catch (err) {
        console.error('User search failed:', err);
      } finally {
        setIsSearching(false);
      }
    }, 250);
  };

  const handleClear = () => {
    setQuery('');
    setResults([]);
    setIsSearching(false);
  };

  const handleSelect = (user: UserSummary) => {
    onSelectUser({
      id: user.userId,
      name: user.displayName || user.email,
      email: user.email,
      avatarUrl: user.profilePictureUrl,
      hasPrekeys: user.hasPrekeys,
    });
    handleClear();
  };

  return (
    <div className="p-3 border-b border-slate-800/60 relative">
      <div className="relative">
        <Search className="w-4 h-4 text-slate-400 absolute left-3 top-1/2 -translate-y-1/2" />
        <input
          type="text"
          value={query}
          onChange={handleQueryChange}
          placeholder="Tìm theo email hoặc tên thật..."
          className="w-full pl-9 pr-8 py-2 bg-slate-950/80 border border-slate-800 rounded-xl text-xs text-slate-200 placeholder-slate-500 focus:outline-none focus:border-cyan-500/60 focus:ring-1 focus:ring-cyan-500/30 transition"
        />
        {query && (
          <button
            onClick={handleClear}
            className="absolute right-2.5 top-1/2 -translate-y-1/2 text-slate-400 hover:text-slate-200"
          >
            <X className="w-3.5 h-3.5" />
          </button>
        )}
      </div>

      {/* Dropdown Results */}
      {query.trim() && (
        <div className="absolute left-3 right-3 top-full mt-1 bg-slate-900 border border-slate-800 rounded-xl shadow-2xl z-30 max-h-64 overflow-y-auto p-2">
          <div className="text-[11px] font-semibold text-cyan-400 px-2 py-1 flex items-center space-x-1 border-b border-slate-800/50 mb-1">
            <Sparkles className="w-3 h-3" />
            <span>Kết quả tìm kiếm ({results.length})</span>
          </div>

          {isSearching ? (
            <div className="py-4 text-center text-xs text-slate-500 flex items-center justify-center space-x-2">
              <div className="animate-spin rounded-full h-3.5 w-3.5 border-t border-cyan-400"></div>
              <span>Đang tìm kiếm...</span>
            </div>
          ) : results.length > 0 ? (
            <div className="space-y-1">
              {results.map((u) => {
                const isOnline = isUserOnline(u.userId);
                const initials = (u.displayName || u.email || 'U').substring(0, 2).toUpperCase();

                return (
                  <button
                    key={u.userId}
                    onClick={() => handleSelect(u)}
                    className="w-full text-left p-2 rounded-lg flex items-center space-x-2.5 bg-slate-800/40 hover:bg-cyan-950/50 border border-transparent hover:border-cyan-800/50 transition"
                  >
                    <div className="relative flex-shrink-0">
                      {u.profilePictureUrl ? (
                        <img
                          src={u.profilePictureUrl}
                          alt={u.displayName}
                          className="w-8 h-8 rounded-full object-cover"
                        />
                      ) : (
                        <div className="w-8 h-8 rounded-full bg-gradient-to-tr from-cyan-600 to-blue-600 flex items-center justify-center font-bold text-white text-xs">
                          {initials}
                        </div>
                      )}
                      <span
                        className={`absolute bottom-0 right-0 w-2 h-2 rounded-full border-2 border-slate-900 ${
                          isOnline ? 'bg-emerald-400' : 'bg-slate-500'
                        }`}
                      />
                    </div>

                    <div className="flex-1 min-w-0">
                      <p className="font-medium text-xs text-slate-200 truncate">{u.displayName}</p>
                      <p className="text-[11px] text-slate-400 truncate">{u.email}</p>
                    </div>

                    <UserPlus className="w-4 h-4 text-cyan-400 flex-shrink-0" />
                  </button>
                );
              })}
            </div>
          ) : (
            <div className="py-4 text-center text-xs text-slate-500">
              Không tìm thấy người dùng nào khớp với "{query}"
            </div>
          )}
        </div>
      )}
    </div>
  );
};
