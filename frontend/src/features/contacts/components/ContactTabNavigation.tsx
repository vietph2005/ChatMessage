import React from 'react';
import { MessageSquare, Users } from 'lucide-react';

export type ContactTab = 'recent' | 'directory';

interface ContactTabNavigationProps {
  activeTab: ContactTab;
  onTabChange: (tab: ContactTab) => void;
  recentCount?: number;
  directoryCount?: number;
}

export const ContactTabNavigation: React.FC<ContactTabNavigationProps> = ({
  activeTab,
  onTabChange,
  recentCount,
  directoryCount,
}) => {
  return (
    <div className="flex p-1 mx-3 mb-2 bg-slate-950/70 border border-slate-800/80 rounded-xl">
      <button
        onClick={() => onTabChange('recent')}
        className={`flex-1 py-1.5 px-3 rounded-lg text-xs font-medium flex items-center justify-center space-x-1.5 transition-all ${
          activeTab === 'recent'
            ? 'bg-cyan-950/80 text-cyan-400 border border-cyan-800/50 shadow-sm'
            : 'text-slate-400 hover:text-slate-200 hover:bg-slate-900/50'
        }`}
      >
        <MessageSquare className="w-3.5 h-3.5" />
        <span>Gần đây</span>
        {typeof recentCount === 'number' && recentCount > 0 && (
          <span className="ml-1 text-[10px] px-1.5 py-0.2 rounded-full bg-slate-800 text-slate-300">
            {recentCount}
          </span>
        )}
      </button>

      <button
        onClick={() => onTabChange('directory')}
        className={`flex-1 py-1.5 px-3 rounded-lg text-xs font-medium flex items-center justify-center space-x-1.5 transition-all ${
          activeTab === 'directory'
            ? 'bg-cyan-950/80 text-cyan-400 border border-cyan-800/50 shadow-sm'
            : 'text-slate-400 hover:text-slate-200 hover:bg-slate-900/50'
        }`}
      >
        <Users className="w-3.5 h-3.5" />
        <span>Danh bạ</span>
        {typeof directoryCount === 'number' && directoryCount > 0 && (
          <span className="ml-1 text-[10px] px-1.5 py-0.2 rounded-full bg-cyan-900/60 text-cyan-300">
            {directoryCount}
          </span>
        )}
      </button>
    </div>
  );
};
