import React from 'react';
import { AlertTriangle, Check, CheckCheck, Clock } from 'lucide-react';
import { LocalMessage } from '../../db/chatDb';
import { MessageActionMenu } from './MessageActionMenu';

interface MessageItemProps {
  message: LocalMessage;
  isFailedDecrypt?: boolean;
  onUnsend?: (messageId: string) => void;
  onDeleteForMe?: (messageId: string) => void;
}

export const MessageItem: React.FC<MessageItemProps> = ({
  message,
  isFailedDecrypt,
  onUnsend,
  onDeleteForMe,
}) => {
  const isMe = message.direction === 'SENT';
  const isUnsent = message.status === 'UNSENT';

  const formatTime = (isoString?: string) => {
    if (!isoString) return '';
    try {
      const date = new Date(isoString);
      return date.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
    } catch {
      return '';
    }
  };

  if (isFailedDecrypt) {
    return (
      <div className="flex flex-col items-start my-2">
        <div className="bg-rose-950/40 border border-rose-800/60 text-rose-300 rounded-2xl rounded-bl-none px-4 py-3 text-xs flex items-center space-x-2 shadow-sm">
          <AlertTriangle className="w-4 h-4 text-rose-400 flex-shrink-0" />
          <span>Tin nhắn không thể giải mã (Phiên khóa bị lệch). Đang yêu cầu đồng bộ lại...</span>
        </div>
      </div>
    );
  }

  return (
    <div
      className={`group flex items-end gap-1.5 my-1.5 ${
        isMe ? 'flex-row-reverse self-end' : 'flex-row self-start'
      }`}
    >
      {/* Action Menu (Hover) */}
      {!isUnsent && (
        <div className="flex items-center self-center opacity-0 group-hover:opacity-100 transition-opacity">
          <MessageActionMenu
            isOutbound={isMe}
            onUnsend={isMe && onUnsend ? () => onUnsend(message.messageId) : undefined}
            onDeleteForMe={() => onDeleteForMe && onDeleteForMe(message.messageId)}
          />
        </div>
      )}

      {/* Message Bubble */}
      <div
        className={`max-w-[72%] md:max-w-[60%] px-4 py-2.5 text-sm shadow-sm transition-all break-words ${
          isUnsent
            ? 'bg-slate-800/60 border border-slate-700/50 text-slate-400 italic rounded-2xl'
            : isMe
            ? 'bg-gradient-to-r from-blue-600 to-indigo-600 text-white rounded-2xl rounded-br-sm'
            : 'bg-slate-800 text-slate-100 rounded-2xl rounded-bl-sm border border-slate-700/60'
        }`}
      >
        <p className="leading-relaxed">
          {isUnsent
            ? isMe
              ? 'Bạn đã thu hồi một tin nhắn'
              : 'Tin nhắn đã được thu hồi'
            : message.plaintextContent}
        </p>

        {/* Footer timestamp & status icon */}
        <div
          className={`flex items-center gap-1 mt-1 text-[10px] select-none ${
            isMe ? 'text-blue-200 justify-end' : 'text-slate-400 justify-start'
          }`}
        >
          <span>{formatTime(message.sentAt)}</span>

          {isMe && !isUnsent && (
            <span className="ml-0.5">
              {message.status === 'SENDING' && <Clock className="w-3 h-3 text-blue-200 animate-spin" />}
              {message.status === 'SENT' && <Check className="w-3 h-3 text-blue-200" />}
              {message.status === 'DELIVERED' && <CheckCheck className="w-3 h-3 text-blue-200" />}
              {message.status === 'READ' && <CheckCheck className="w-3 h-3 text-cyan-300 font-bold" />}
            </span>
          )}
        </div>
      </div>
    </div>
  );
};
