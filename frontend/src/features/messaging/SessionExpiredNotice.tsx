import React from 'react';
import { AlertCircle, X } from 'lucide-react';

interface SessionExpiredNoticeProps {
  expiredCount: number;
  onDismiss: () => void;
}

export const SessionExpiredNotice: React.FC<SessionExpiredNoticeProps> = ({
  expiredCount,
  onDismiss,
}) => {
  return (
    <div className="bg-amber-950/70 border-b border-amber-800/80 px-4 py-2.5 flex items-center justify-between text-amber-200 text-xs">
      <div className="flex items-center space-x-2">
        <AlertCircle className="w-4 h-4 text-amber-400 flex-shrink-0" />
        <span>
          {expiredCount > 0
            ? `${expiredCount} message(s) sent while you were offline expired (>7 days) and were purged.`
            : 'Some messages sent while you were offline have expired and could not be delivered.'}
        </span>
      </div>
      <button
        onClick={onDismiss}
        className="p-1 hover:bg-amber-900/50 rounded-lg transition text-amber-400 hover:text-amber-200"
      >
        <X className="w-3.5 h-3.5" />
      </button>
    </div>
  );
};
