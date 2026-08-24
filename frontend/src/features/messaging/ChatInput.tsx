import React, { useState } from 'react';
import { Send, Lock, ShieldAlert } from 'lucide-react';

interface ChatInputProps {
  isLocked: boolean;
  onSend: (text: string) => void;
  onOpenSafetyNumber: () => void;
}

export const ChatInput: React.FC<ChatInputProps> = ({ isLocked, onSend, onOpenSafetyNumber }) => {
  const [text, setText] = useState('');

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!text.trim() || isLocked) return;
    if (text.length > 5000) {
      alert('Message exceeds 5,000 character limit');
      return;
    }
    onSend(text.trim());
    setText('');
  };

  if (isLocked) {
    return (
      <div className="p-4 bg-slate-900/90 border-t border-slate-800/80 backdrop-blur">
        <div className="flex items-center justify-between p-3 rounded-xl bg-amber-950/30 border border-amber-800/40 text-amber-300">
          <div className="flex items-center space-x-3">
            <Lock className="w-5 h-5 text-amber-400 flex-shrink-0" />
            <span className="text-sm font-medium">Input locked: Safety Number verification required</span>
          </div>
          <button
            onClick={onOpenSafetyNumber}
            className="px-3 py-1.5 rounded-lg bg-amber-500/20 hover:bg-amber-500/30 border border-amber-500/40 text-amber-200 text-xs font-semibold flex items-center space-x-1.5 transition"
          >
            <ShieldAlert className="w-3.5 h-3.5" />
            <span>Verify Number</span>
          </button>
        </div>
      </div>
    );
  }

  return (
    <form onSubmit={handleSubmit} className="p-4 bg-slate-900/90 border-t border-slate-800/80 backdrop-blur">
      <div className="flex items-center space-x-3">
        <input
          type="text"
          value={text}
          onChange={(e) => setText(e.target.value)}
          placeholder="Type an end-to-end encrypted message..."
          maxLength={5000}
          className="flex-1 bg-slate-950 border border-slate-800 rounded-xl px-4 py-3 text-slate-100 placeholder-slate-500 focus:outline-none focus:border-cyan-500 focus:ring-1 focus:ring-cyan-500 transition text-sm"
        />
        <button
          type="submit"
          disabled={!text.trim()}
          className="p-3 rounded-xl bg-cyan-600 hover:bg-cyan-500 disabled:opacity-40 disabled:hover:bg-cyan-600 text-white transition shadow-lg shadow-cyan-950/50 flex-shrink-0"
        >
          <Send className="w-5 h-5" />
        </button>
      </div>
    </form>
  );
};
