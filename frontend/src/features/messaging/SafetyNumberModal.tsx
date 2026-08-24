import React from 'react';
import { ShieldCheck, Lock, AlertTriangle } from 'lucide-react';
import { useSessionStore } from '../../state/sessionStore';

interface SafetyNumberModalProps {
  remoteUserId: string;
  remoteUserName: string;
  safetyNumber: string;
  isOpen: boolean;
  onClose: () => void;
}

export const SafetyNumberModal: React.FC<SafetyNumberModalProps> = ({
  remoteUserId,
  remoteUserName,
  safetyNumber,
  isOpen,
  onClose,
}) => {
  const { confirmSafetyNumber } = useSessionStore();

  if (!isOpen) return null;

  const handleConfirm = async () => {
    await confirmSafetyNumber(remoteUserId);
    onClose();
  };

  return (
    <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/75 backdrop-blur-sm p-4">
      <div className="bg-slate-900 border border-slate-800 rounded-2xl max-w-md w-full p-6 shadow-2xl space-y-6">
        <div className="flex items-center space-x-3 text-cyan-400">
          <ShieldCheck className="w-8 h-8 flex-shrink-0" />
          <h2 className="text-xl font-bold text-slate-100">Verify Safety Number</h2>
        </div>

        <p className="text-sm text-slate-400 leading-relaxed">
          To verify that end-to-end encryption is secure with{' '}
          <span className="font-semibold text-slate-200">{remoteUserName}</span>, compare this 60-digit number out-of-band with their device.
        </p>

        <div className="bg-slate-950/80 border border-slate-800 rounded-xl p-4 font-mono text-center tracking-widest text-cyan-300 text-lg sm:text-xl font-medium select-all break-words leading-loose">
          {safetyNumber}
        </div>

        <div className="bg-amber-950/40 border border-amber-800/60 rounded-lg p-3 flex items-start space-x-2 text-xs text-amber-300">
          <AlertTriangle className="w-4 h-4 mt-0.5 flex-shrink-0" />
          <span>
            Messaging is locked until you verify this safety number. This protects your conversation against Man-in-the-Middle attacks.
          </span>
        </div>

        <div className="flex space-x-3 pt-2">
          <button
            onClick={onClose}
            className="flex-1 px-4 py-2.5 rounded-xl border border-slate-700 text-slate-300 hover:bg-slate-800 transition font-medium text-sm"
          >
            Cancel
          </button>
          <button
            onClick={handleConfirm}
            className="flex-1 px-4 py-2.5 rounded-xl bg-cyan-600 hover:bg-cyan-500 text-white transition font-medium text-sm flex items-center justify-center space-x-2 shadow-lg shadow-cyan-900/30"
          >
            <Lock className="w-4 h-4" />
            <span>I've Verified This Number</span>
          </button>
        </div>
      </div>
    </div>
  );
};
