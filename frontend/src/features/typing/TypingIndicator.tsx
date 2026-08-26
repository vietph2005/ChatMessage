import React from 'react';

interface TypingIndicatorProps {
  displayName?: string;
}

export const TypingIndicator: React.FC<TypingIndicatorProps> = ({ displayName }) => {
  return (
    <div className="flex items-end gap-2 my-2 animate-fade-in">
      <div className="w-7 h-7 rounded-full bg-slate-700 flex items-center justify-center text-xs font-semibold text-slate-300">
        {displayName ? displayName.charAt(0).toUpperCase() : '•'}
      </div>
      <div className="flex items-center gap-1.5 px-4 py-3 bg-slate-800 rounded-2xl rounded-bl-sm border border-slate-700/50 shadow-sm">
        <span className="w-2 h-2 rounded-full bg-slate-400 animate-bounce" style={{ animationDelay: '0ms' }} />
        <span className="w-2 h-2 rounded-full bg-slate-400 animate-bounce" style={{ animationDelay: '150ms' }} />
        <span className="w-2 h-2 rounded-full bg-slate-400 animate-bounce" style={{ animationDelay: '300ms' }} />
      </div>
    </div>
  );
};
