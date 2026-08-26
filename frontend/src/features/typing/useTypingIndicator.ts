import { useState, useEffect, useRef, useCallback } from 'react';
import { stompService } from '../../api/stompClient';

interface UseTypingIndicatorProps {
  localUserId: string;
  remoteUserId: string;
}

export const useTypingIndicator = ({ localUserId, remoteUserId }: UseTypingIndicatorProps) => {
  const [isPeerTyping, setIsPeerTyping] = useState(false);
  const typingTimeoutRef = useRef<NodeJS.Timeout | null>(null);
  const localTypingDebounceRef = useRef<NodeJS.Timeout | null>(null);
  const isLocallyTypingRef = useRef(false);

  // Listen to peer typing events
  useEffect(() => {
    if (!localUserId || !remoteUserId) return;

    const unsubscribe = stompService.subscribe(`/topic/typing.${localUserId}`, (signal: any) => {
      if (signal.senderId === remoteUserId) {
        setIsPeerTyping(Boolean(signal.isTyping));

        // Auto-dismiss after 3.5 seconds in case no stop event is received
        if (typingTimeoutRef.current) {
          clearTimeout(typingTimeoutRef.current);
        }
        if (signal.isTyping) {
          typingTimeoutRef.current = setTimeout(() => {
            setIsPeerTyping(false);
          }, 3500);
        }
      }
    });

    return () => {
      unsubscribe();
      if (typingTimeoutRef.current) {
        clearTimeout(typingTimeoutRef.current);
      }
    };
  }, [localUserId, remoteUserId]);

  // Handle local typing dispatch
  const handleLocalTyping = useCallback(() => {
    if (!localUserId || !remoteUserId) return;

    if (!isLocallyTypingRef.current) {
      isLocallyTypingRef.current = true;
      stompService.send('/app/chat.typing', {
        recipientId: remoteUserId,
        isTyping: true,
        timestamp: new Date().toISOString(),
      });
    }

    if (localTypingDebounceRef.current) {
      clearTimeout(localTypingDebounceRef.current);
    }

    localTypingDebounceRef.current = setTimeout(() => {
      isLocallyTypingRef.current = false;
      stompService.send('/app/chat.typing', {
        recipientId: remoteUserId,
        isTyping: false,
        timestamp: new Date().toISOString(),
      });
    }, 3000);
  }, [localUserId, remoteUserId]);

  const stopLocalTypingImmediately = useCallback(() => {
    if (localTypingDebounceRef.current) {
      clearTimeout(localTypingDebounceRef.current);
    }
    if (isLocallyTypingRef.current) {
      isLocallyTypingRef.current = false;
      stompService.send('/app/chat.typing', {
        recipientId: remoteUserId,
        isTyping: false,
        timestamp: new Date().toISOString(),
      });
    }
  }, [remoteUserId]);

  return {
    isPeerTyping,
    handleLocalTyping,
    stopLocalTypingImmediately,
  };
};
