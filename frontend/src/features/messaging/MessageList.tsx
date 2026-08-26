import React, { useEffect, useRef } from 'react';
import { LocalMessage } from '../../db/chatDb';
import { MessageItem } from './MessageItem';
import { TypingIndicator } from '../typing/TypingIndicator';

interface MessageListProps {
  messages: LocalMessage[];
  peerDisplayName?: string;
  isPeerTyping?: boolean;
  onUnsend?: (messageId: string) => void;
  onDeleteForMe?: (messageId: string) => void;
}

export const MessageList: React.FC<MessageListProps> = ({
  messages,
  peerDisplayName,
  isPeerTyping,
  onUnsend,
  onDeleteForMe,
}) => {
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages, isPeerTyping]);

  return (
    <div className="flex-1 overflow-y-auto p-4 sm:p-6 space-y-1 flex flex-col">
      {messages.length === 0 && (
        <div className="flex-1 flex flex-col items-center justify-center text-slate-500 text-center py-12">
          <div className="w-16 h-16 rounded-full bg-slate-800/80 flex items-center justify-center mb-3 text-slate-400 text-2xl font-bold shadow-inner">
            {peerDisplayName ? peerDisplayName.charAt(0).toUpperCase() : '💬'}
          </div>
          <p className="text-sm font-medium text-slate-300">Bắt đầu cuộc trò chuyện với {peerDisplayName || 'người dùng'}</p>
          <p className="text-xs text-slate-500 mt-1">Tin nhắn được mã hóa hai đầu an toàn.</p>
        </div>
      )}

      {messages.map((msg) => (
        <MessageItem
          key={msg.messageId}
          message={msg}
          onUnsend={onUnsend}
          onDeleteForMe={onDeleteForMe}
        />
      ))}

      {isPeerTyping && <TypingIndicator displayName={peerDisplayName} />}

      <div ref={bottomRef} />
    </div>
  );
};
