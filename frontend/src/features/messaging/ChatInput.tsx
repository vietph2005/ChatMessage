import React, { useState } from 'react';
import { Send } from 'lucide-react';

interface ChatInputProps {
  disabled?: boolean;
  onSend: (text: string) => void;
  onTyping?: () => void;
  onStopTyping?: () => void;
}

export const ChatInput: React.FC<ChatInputProps> = ({
  disabled,
  onSend,
  onTyping,
  onStopTyping,
}) => {
  const [text, setText] = useState('');

  const handleChange = (e: React.ChangeEvent<HTMLInputElement>) => {
    setText(e.target.value);
    if (onTyping && e.target.value.trim().length > 0) {
      onTyping();
    } else if (onStopTyping && e.target.value.trim().length === 0) {
      onStopTyping();
    }
  };

  const handleSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    if (!text.trim() || disabled) return;
    if (text.length > 5000) {
      alert('Tin nhắn vượt quá giới hạn 5.000 ký tự');
      return;
    }
    onSend(text.trim());
    setText('');
    if (onStopTyping) {
      onStopTyping();
    }
  };

  return (
    <form
      onSubmit={handleSubmit}
      className="p-3 sm:p-4 bg-slate-900/95 border-t border-slate-800/80 backdrop-blur-md"
    >
      <div className="flex items-center gap-2 max-w-5xl mx-auto">
        <input
          type="text"
          value={text}
          onChange={handleChange}
          disabled={disabled}
          placeholder="Nhập tin nhắn được mã hóa hai đầu..."
          maxLength={5000}
          className="flex-1 bg-slate-800/80 border border-slate-700/60 rounded-full px-5 py-3 text-slate-100 placeholder-slate-400 focus:outline-none focus:border-blue-500 focus:ring-1 focus:ring-blue-500 transition text-sm disabled:opacity-50"
        />
        <button
          type="submit"
          disabled={!text.trim() || disabled}
          className="p-3 rounded-full bg-blue-600 hover:bg-blue-500 disabled:opacity-40 disabled:hover:bg-blue-600 text-white transition shadow-md shadow-blue-900/40 flex-shrink-0"
          title="Gửi tin nhắn"
        >
          <Send className="w-4 h-4" />
        </button>
      </div>
    </form>
  );
};
