import React from 'react';
import { AlertTriangle } from 'lucide-react';
import { LocalMessageRecord } from '../../crypto/storage/indexedDb';

interface MessageItemProps {
  message: LocalMessageRecord;
  isFailedDecrypt?: boolean;
}

export const MessageItem: React.FC<MessageItemProps> = ({ message, isFailedDecrypt }) => {
  const isMe = message.direction === 'SENT';

  if (isFailedDecrypt) {
    return (
      <div className="flex flex-col items-start my-2">
        <div className="bg-rose-950/40 border border-rose-800/60 text-rose-300 rounded-2xl rounded-bl-none px-4 py-3 text-xs flex items-center space-x-2 shadow-sm">
          <AlertTriangle className="w-4 h-4 text-rose-400 flex-shrink-0" />
          <span>This message could not be decrypted (Key session desynced). Requesting recovery...</span>
        </div>
      </div>
    );
  }

  return (
    <div className={`flex flex-col ${isMe ? 'items-end' : 'items-start'} my-1`}>
      <div
        className={`max-w-[75%] rounded-2xl px-4 py-2.5 text-sm shadow-md break-words ${
          isMe
            ? 'bg-gradient-to-br from-cyan-600 to-blue-600 text-white rounded-br-none'
            : 'bg-slate-900 border border-slate-800 text-slate-100 rounded-bl-none'
        }`}
      >
        <p>{message.plaintextContent}</p>
      </div>
    </div>
  );
};
