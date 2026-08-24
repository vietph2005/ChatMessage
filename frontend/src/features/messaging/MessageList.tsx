import React, { useEffect, useRef } from 'react';
import { Check, CheckCheck, Clock, ShieldCheck } from 'lucide-react';
import { LocalMessageRecord } from '../../crypto/storage/indexedDb';

interface MessageListProps {
  messages: LocalMessageRecord[];
  localUserId: string;
}

export const MessageList: React.FC<MessageListProps> = ({ messages }) => {
  const bottomRef = useRef<HTMLDivElement>(null);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  const renderStatus = (status: LocalMessageRecord['deliveryStatus']) => {
    switch (status) {
      case 'SENDING':
        return <Clock className="w-3.5 h-3.5 text-slate-400 inline ml-1 animate-pulse" />;
      case 'SENT':
        return <Check className="w-3.5 h-3.5 text-slate-400 inline ml-1" />;
      case 'DELIVERED':
        return <CheckCheck className="w-3.5 h-3.5 text-slate-400 inline ml-1" />;
      case 'READ':
        return <CheckCheck className="w-3.5 h-3.5 text-cyan-400 inline ml-1" />;
    }
  };

  return (
    <div className="flex-1 overflow-y-auto p-4 space-y-4">
      <div className="flex justify-center my-2">
        <div className="flex items-center space-x-1.5 px-3 py-1 rounded-full bg-slate-900/80 border border-slate-800 text-xs text-slate-400">
          <ShieldCheck className="w-3.5 h-3.5 text-cyan-400" />
          <span>Messages are end-to-end encrypted with Signal Protocol</span>
        </div>
      </div>

      {messages.map((msg) => {
        const isMe = msg.direction === 'SENT';

        return (
          <div
            key={msg.messageId}
            className={`flex flex-col ${isMe ? 'items-end' : 'items-start'}`}
          >
            <div
              className={`max-w-[75%] sm:max-w-[65%] rounded-2xl px-4 py-2.5 text-sm shadow-md break-words ${
                isMe
                  ? 'bg-gradient-to-br from-cyan-600 to-blue-600 text-white rounded-br-none'
                  : 'bg-slate-900 border border-slate-800 text-slate-100 rounded-bl-none'
              }`}
            >
              <p className="leading-relaxed">{msg.plaintextContent}</p>
              <div
                className={`text-[10px] mt-1 flex items-center justify-end space-x-1 ${
                  isMe ? 'text-cyan-100/70' : 'text-slate-500'
                }`}
              >
                <span>
                  {new Date(msg.sentAt).toLocaleTimeString([], {
                    hour: '2-digit',
                    minute: '2-digit',
                  })}
                </span>
                {isMe && renderStatus(msg.deliveryStatus)}
              </div>
            </div>
          </div>
        );
      })}
      <div ref={bottomRef} />
    </div>
  );
};
