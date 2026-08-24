import React, { useEffect, useState, useCallback } from 'react';
import { Shield, ShieldAlert, ArrowLeft } from 'lucide-react';
import { useSessionStore } from '../../state/sessionStore';
import { useChatStore } from '../../state/chatStore';
import { initiateSession } from '../../crypto/x3dh';
import { cryptoBridge } from '../../crypto/worker/cryptoBridge';
import { stompService } from '../../api/stompClient';
import { LocalMessageRecord } from '../../crypto/storage/indexedDb';
import { MessageList } from './MessageList';
import { ChatInput } from './ChatInput';
import { SafetyNumberModal } from './SafetyNumberModal';

interface ChatViewProps {
  localUserId: string;
  remoteUserId: string;
  remoteUserName: string;
  onBack?: () => void;
}

export const ChatView: React.FC<ChatViewProps> = ({
  localUserId,
  remoteUserId,
  remoteUserName,
  onBack,
}) => {
  const { currentSession, setCurrentSession, loadSession } = useSessionStore();
  const { messages, loadMessages, addMessage, updateMessageStatus } = useChatStore();
  const [isModalOpen, setIsModalOpen] = useState(false);
  const [loading, setLoading] = useState(true);

  // Initialize X3DH session and load history
  useEffect(() => {
    let isMounted = true;

    async function setup() {
      setLoading(true);
      await loadMessages(localUserId, remoteUserId);

      let session = await loadSession(remoteUserId);
      if (!session) {
        session = await initiateSession(localUserId, remoteUserId);
        if (isMounted) {
          setCurrentSession(session);
        }
      }

      if (isMounted) {
        setLoading(false);
      }
    }

    setup();

    return () => {
      isMounted = false;
    };
  }, [localUserId, remoteUserId]);

  // Subscribe to STOMP messages & receipts
  useEffect(() => {
    // Subscribe to incoming messages
    const unsubscribeMessages = stompService.subscribe(
      `/topic/messages.${localUserId}`,
      async (payload: any) => {
        if (payload.senderId !== remoteUserId) return;

        try {
          const session = await loadSession(remoteUserId);
          if (!session || !session.ratchetState?.rootKey) return;

          // Decrypt payload
          const plaintext = await cryptoBridge.decrypt(
            session.ratchetState.rootKey,
            payload.ciphertext,
            payload.nonce
          );

          const newMsg: LocalMessageRecord = {
            messageId: payload.payloadId,
            conversationKey: `${localUserId}:${remoteUserId}`,
            direction: 'RECEIVED',
            plaintextContent: plaintext,
            sequenceNumber: payload.sequenceNumber,
            sentAt: payload.timestamp || new Date().toISOString(),
            receivedAt: new Date().toISOString(),
            deliveryStatus: 'DELIVERED',
          };

          await addMessage(newMsg);

          // Send READ receipt
          stompService.send('/app/receipt.send', {
            payloadId: payload.payloadId,
            recipientId: remoteUserId,
            type: 'READ',
            timestamp: new Date().toISOString(),
          });
        } catch (err) {
          console.error('Decryption failed:', err);
        }
      }
    );

    // Subscribe to receipts
    const unsubscribeReceipts = stompService.subscribe(
      `/topic/receipts.${localUserId}`,
      (receipt: any) => {
        if (receipt.payloadId && receipt.type) {
          updateMessageStatus(receipt.payloadId, receipt.type);
        }
      }
    );

    return () => {
      unsubscribeMessages();
      unsubscribeReceipts();
    };
  }, [localUserId, remoteUserId]);

  const handleSend = useCallback(
    async (text: string) => {
      if (!currentSession || !currentSession.ratchetState?.rootKey) return;

      const payloadId = crypto.randomUUID ? crypto.randomUUID() : Math.random().toString(36).substring(2);
      const nextSequence = (currentSession.lastSequenceNumberSeen || 0) + 1;

      // Encrypt message
      const { ciphertext, nonce } = await cryptoBridge.encrypt(
        currentSession.ratchetState.rootKey,
        text
      );

      const localMsg: LocalMessageRecord = {
        messageId: payloadId,
        conversationKey: `${localUserId}:${remoteUserId}`,
        direction: 'SENT',
        plaintextContent: text,
        sequenceNumber: nextSequence,
        sentAt: new Date().toISOString(),
        receivedAt: new Date().toISOString(),
        deliveryStatus: 'SENDING',
      };

      await addMessage(localMsg);

      // Publish to relay server via STOMP
      stompService.send('/app/message.send', {
        payloadId,
        recipientId: remoteUserId,
        ciphertext,
        nonce,
        ratchetPublicKey: 'current-ratchet-key',
        sequenceNumber: nextSequence,
        timestamp: new Date().toISOString(),
        protocolVersion: '1.0',
      });

      updateMessageStatus(payloadId, 'SENT');
    },
    [currentSession, localUserId, remoteUserId]
  );

  const isLocked = !currentSession || !currentSession.safetyNumberConfirmedAt;

  if (loading) {
    return (
      <div className="flex-1 flex items-center justify-center bg-slate-950 text-slate-400">
        <div className="animate-spin rounded-full h-8 w-8 border-t-2 border-cyan-500 mr-3"></div>
        <span>Establishing secure session...</span>
      </div>
    );
  }

  return (
    <div className="flex-1 flex flex-col h-full bg-slate-950">
      {/* Chat Header */}
      <header className="h-16 px-4 bg-slate-900/90 border-b border-slate-800 flex items-center justify-between backdrop-blur z-10">
        <div className="flex items-center space-x-3">
          {onBack && (
            <button
              onClick={onBack}
              className="p-2 -ml-2 rounded-lg text-slate-400 hover:text-slate-200 hover:bg-slate-800 transition"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
          )}
          <div className="w-10 h-10 rounded-full bg-gradient-to-tr from-cyan-600 to-blue-600 flex items-center justify-center font-bold text-white shadow-md">
            {remoteUserName.substring(0, 2).toUpperCase()}
          </div>
          <div>
            <h1 className="font-semibold text-slate-100 text-sm sm:text-base leading-tight">
              {remoteUserName}
            </h1>
            <p className="text-xs text-cyan-400 flex items-center space-x-1">
              <span className="w-1.5 h-1.5 rounded-full bg-emerald-400 inline-block animate-pulse"></span>
              <span>End-to-End Encrypted</span>
            </p>
          </div>
        </div>

        <button
          onClick={() => setIsModalOpen(true)}
          className={`flex items-center space-x-1.5 px-3 py-1.5 rounded-xl border text-xs font-medium transition ${
            isLocked
              ? 'bg-amber-950/40 border-amber-700/60 text-amber-300 hover:bg-amber-900/40 animate-pulse'
              : 'bg-slate-800/80 border-slate-700 text-slate-300 hover:bg-slate-800 hover:text-slate-100'
          }`}
        >
          {isLocked ? (
            <>
              <ShieldAlert className="w-4 h-4 text-amber-400" />
              <span>Verify Key</span>
            </>
          ) : (
            <>
              <Shield className="w-4 h-4 text-emerald-400" />
              <span>Verified</span>
            </>
          )}
        </button>
      </header>

      {/* Messages */}
      <MessageList messages={messages} localUserId={localUserId} />

      {/* Chat Input */}
      <ChatInput
        isLocked={isLocked}
        onSend={handleSend}
        onOpenSafetyNumber={() => setIsModalOpen(true)}
      />

      {/* Safety Number Verification Modal */}
      {currentSession && (
        <SafetyNumberModal
          isOpen={isModalOpen}
          onClose={() => setIsModalOpen(false)}
          remoteUserId={remoteUserId}
          remoteUserName={remoteUserName}
          safetyNumber={currentSession.safetyNumber}
        />
      )}
    </div>
  );
};
