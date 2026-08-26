import React, { useEffect, useState, useCallback } from 'react';
import { ArrowLeft, Volume2, VolumeX, ShieldAlert } from 'lucide-react';
import { useSessionStore } from '../../state/sessionStore';
import { initiateSession } from '../../crypto/x3dh';
import { cryptoBridge } from '../../crypto/worker/cryptoBridge';
import { stompService } from '../../api/stompClient';
import { audioService } from '../../audio/audioService';
import { MessageList } from './MessageList';
import { ChatInput } from './ChatInput';
import { E2eeBanner } from './E2eeBanner';
import { useChatHistory } from './useChatHistory';
import { useTypingIndicator } from '../typing/useTypingIndicator';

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
  const [loading, setLoading] = useState(true);
  const [initError, setInitError] = useState<string | null>(null);
  const [isSoundOn, setIsSoundOn] = useState<boolean>(audioService.isEnabled());

  // Local IndexedDB chat history
  const {
    messages,
    addOrUpdateMessage,
    updateMessageStatus,
    unsendMessage,
    deleteForMe,
  } = useChatHistory({ localUserId, remoteUserId });

  // Typing indicator hook
  const {
    isPeerTyping,
    handleLocalTyping,
    stopLocalTypingImmediately,
  } = useTypingIndicator({ localUserId, remoteUserId });

  const toggleSound = () => {
    const nextState = audioService.toggleSound();
    setIsSoundOn(nextState);
  };

  const initSession = useCallback(
    async (isMounted: boolean) => {
      setLoading(true);
      setInitError(null);
      try {
        let session = await loadSession(remoteUserId);
        if (!session || !session.ratchetState?.rootKey) {
          session = await initiateSession(localUserId, remoteUserId);
        }
        if (isMounted) {
          setCurrentSession(session);
        }
      } catch (err: any) {
        console.warn('[E2EE] Session initiation notice:', err);
        if (isMounted) {
          const msg = err.response?.data?.message || err.message;
          if (err.response?.status === 404) {
            setInitError(
              `Tài khoản "${remoteUserName}" chưa hoàn tất tạo khóa mã hóa E2EE trên máy của họ. Hãy yêu cầu người đó đăng nhập để kích hoạt.`
            );
          } else {
            setInitError(`Không thể khởi tạo phiên mã hóa: ${msg}`);
          }
        }
      } finally {
        if (isMounted) {
          setLoading(false);
        }
      }
    },
    [localUserId, remoteUserId, remoteUserName, loadSession, setCurrentSession]
  );

  // Initialize X3DH session
  useEffect(() => {
    let isMounted = true;
    initSession(isMounted);

    return () => {
      isMounted = false;
    };
  }, [initSession]);

  // Subscribe to STOMP messages & receipts
  useEffect(() => {
    if (!localUserId || !remoteUserId) return;

    // Subscribe to incoming messages for local user
    const unsubscribeMessages = stompService.subscribe(
      `/topic/messages.${localUserId}`,
      async (payload: any) => {
        if (!payload || !payload.ciphertext) return;

        const senderId = payload.senderId || remoteUserId;
        if (senderId !== remoteUserId) {
          console.log('[E2EE] Message is for different contact:', senderId);
          return;
        }

        try {
          let session = await loadSession(remoteUserId);
          if (!session || !session.ratchetState?.rootKey) {
            session = await initiateSession(localUserId, remoteUserId);
          }
          if (!session || !session.ratchetState?.rootKey) {
            console.warn('[E2EE] Cannot decrypt message: session unavailable');
            return;
          }

          // Decrypt payload
          const plaintext = await cryptoBridge.decrypt(
            session.ratchetState.rootKey,
            payload.ciphertext,
            payload.nonce
          );

          await addOrUpdateMessage({
            messageId: payload.payloadId,
            conversationKey: `${localUserId}:${remoteUserId}`,
            senderId: remoteUserId,
            recipientId: localUserId,
            direction: 'RECEIVED',
            plaintextContent: plaintext,
            sequenceNumber: payload.sequenceNumber || 1,
            sentAt: payload.timestamp || new Date().toISOString(),
            receivedAt: new Date().toISOString(),
            status: 'DELIVERED',
          });

          // Play incoming message chime
          audioService.playReceiveSound();

          // Send READ receipt back to sender
          stompService.send('/app/receipt.send', {
            payloadId: payload.payloadId,
            recipientId: remoteUserId,
            type: 'READ',
            timestamp: new Date().toISOString(),
          });
        } catch (err) {
          console.error('[E2EE] Decryption failed:', err);
        }
      }
    );

    // Subscribe to receipts
    const unsubscribeReceipts = stompService.subscribe(
      `/topic/receipts.${localUserId}`,
      (receipt: any) => {
        if (receipt && receipt.payloadId && receipt.type) {
          updateMessageStatus(receipt.payloadId, receipt.type);
        }
      }
    );

    return () => {
      unsubscribeMessages();
      unsubscribeReceipts();
    };
  }, [localUserId, remoteUserId, loadSession, addOrUpdateMessage, updateMessageStatus]);

  const handleSend = useCallback(
    async (text: string) => {
      let session = currentSession;
      if (!session || !session.ratchetState?.rootKey) {
        session = await initiateSession(localUserId, remoteUserId);
        setCurrentSession(session);
      }
      if (!session || !session.ratchetState?.rootKey) return;

      const payloadId =
        typeof crypto !== 'undefined' && crypto.randomUUID
          ? crypto.randomUUID()
          : Math.random().toString(36).substring(2);
      const nextSequence = (session.lastSequenceNumberSeen || 0) + 1;

      // Encrypt message
      const { ciphertext, nonce } = await cryptoBridge.encrypt(
        session.ratchetState.rootKey,
        text
      );

      // Play outbound pop sound
      audioService.playSendSound();

      await addOrUpdateMessage({
        messageId: payloadId,
        conversationKey: `${localUserId}:${remoteUserId}`,
        senderId: localUserId,
        recipientId: remoteUserId,
        direction: 'SENT',
        plaintextContent: text,
        sequenceNumber: nextSequence,
        sentAt: new Date().toISOString(),
        receivedAt: new Date().toISOString(),
        status: 'SENDING',
      });

      // Publish to relay server via STOMP (include senderId explicitly)
      stompService.send('/app/message.send', {
        payloadId,
        senderId: localUserId,
        recipientId: remoteUserId,
        ciphertext,
        nonce,
        ratchetPublicKey: 'current-ratchet-key',
        sequenceNumber: nextSequence,
        timestamp: new Date().toISOString(),
        protocolVersion: '1.0',
      });

      await updateMessageStatus(payloadId, 'SENT');
    },
    [currentSession, localUserId, remoteUserId, setCurrentSession, addOrUpdateMessage, updateMessageStatus]
  );

  if (loading) {
    return (
      <div className="flex-1 flex items-center justify-center bg-slate-950 text-slate-400">
        <div className="animate-spin rounded-full h-8 w-8 border-t-2 border-blue-500 mr-3"></div>
        <span className="text-sm font-medium">Đang thiết lập phiên mã hóa E2EE an toàn...</span>
      </div>
    );
  }

  if (initError) {
    return (
      <div className="flex-1 flex flex-col items-center justify-center bg-slate-950 p-6 text-center">
        <div className="w-16 h-16 rounded-full bg-amber-500/10 border border-amber-500/30 flex items-center justify-center text-amber-400 mb-4">
          <ShieldAlert className="w-8 h-8" />
        </div>
        <h3 className="text-lg font-semibold text-slate-100 mb-2">Chưa thể kết nối mã hóa</h3>
        <p className="text-sm text-slate-400 max-w-md mb-6">{initError}</p>
        <div className="flex items-center space-x-3">
          {onBack && (
            <button
              onClick={onBack}
              className="px-4 py-2 rounded-xl bg-slate-800 text-slate-300 text-sm font-medium hover:bg-slate-700 transition"
            >
              Quay lại
            </button>
          )}
          <button
            onClick={() => initSession(true)}
            className="px-4 py-2 rounded-xl bg-blue-600 text-white text-sm font-medium hover:bg-blue-500 shadow-lg shadow-blue-600/30 transition"
          >
            Thử kết nối lại
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="flex-1 flex flex-col h-full bg-slate-950 min-w-0">
      {/* Messenger-Style Header */}
      <header className="h-16 px-4 bg-slate-900/90 border-b border-slate-800 flex items-center justify-between backdrop-blur-md z-10 select-none">
        <div className="flex items-center space-x-3 min-w-0">
          {onBack && (
            <button
              onClick={onBack}
              className="p-2 -ml-2 rounded-full text-slate-400 hover:text-slate-200 hover:bg-slate-800 transition"
              title="Quay lại danh sách"
            >
              <ArrowLeft className="w-5 h-5" />
            </button>
          )}
          <div className="relative">
            <div className="w-10 h-10 rounded-full bg-gradient-to-tr from-blue-600 to-indigo-600 flex items-center justify-center font-bold text-white shadow-md">
              {remoteUserName ? remoteUserName.substring(0, 2).toUpperCase() : 'U'}
            </div>
            <span className="absolute bottom-0 right-0 w-3 h-3 rounded-full bg-emerald-500 border-2 border-slate-900"></span>
          </div>
          <div className="min-w-0">
            <h1 className="font-semibold text-slate-100 text-sm sm:text-base leading-tight truncate">
              {remoteUserName}
            </h1>
            <p className="text-xs text-emerald-400 flex items-center gap-1">
              <span>Đang hoạt động</span>
            </p>
          </div>
        </div>

        {/* Header Right Actions */}
        <div className="flex items-center space-x-1">
          <button
            onClick={toggleSound}
            className="p-2 rounded-full text-slate-400 hover:text-slate-200 hover:bg-slate-800 transition"
            title={isSoundOn ? 'Tắt âm thanh thông báo' : 'Bật âm thanh thông báo'}
          >
            {isSoundOn ? <Volume2 className="w-5 h-5 text-blue-400" /> : <VolumeX className="w-5 h-5 text-slate-500" />}
          </button>
        </div>
      </header>

      {/* E2EE Security Banner */}
      <E2eeBanner />

      {/* Messages Feed */}
      <MessageList
        messages={messages}
        peerDisplayName={remoteUserName}
        isPeerTyping={isPeerTyping}
        onUnsend={unsendMessage}
        onDeleteForMe={deleteForMe}
      />

      {/* Messenger Input */}
      <ChatInput
        onSend={handleSend}
        onTyping={handleLocalTyping}
        onStopTyping={stopLocalTypingImmediately}
      />
    </div>
  );
};
