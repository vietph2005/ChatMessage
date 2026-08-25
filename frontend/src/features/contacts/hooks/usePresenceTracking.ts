import { useState, useEffect, useCallback } from 'react';
import { stompService } from '../../../api/stompClient';
import { userService } from '../../user/userService';

export interface PresenceEvent {
  userId: string;
  status: 'ONLINE' | 'OFFLINE';
  timestamp: string;
}

export function usePresenceTracking(currentUserId?: string) {
  const [onlineUserIds, setOnlineUserIds] = useState<Set<string>>(new Set());

  // Fetch initial active presence IDs
  useEffect(() => {
    if (!currentUserId) return;

    let isMounted = true;
    userService.getActivePresenceIds().then((ids) => {
      if (isMounted && Array.isArray(ids)) {
        setOnlineUserIds(new Set(ids));
      }
    });

    return () => {
      isMounted = false;
    };
  }, [currentUserId]);

  // Subscribe to real-time presence changes
  useEffect(() => {
    if (!currentUserId) return;

    const unsubscribe = stompService.subscribe('/topic/presence', (payload: PresenceEvent) => {
      if (!payload || !payload.userId) return;

      setOnlineUserIds((prev) => {
        const next = new Set(prev);
        if (payload.status === 'ONLINE') {
          next.add(payload.userId);
        } else {
          next.delete(payload.userId);
        }
        return next;
      });
    });

    return () => {
      unsubscribe();
    };
  }, [currentUserId]);

  const isUserOnline = useCallback(
    (userId: string) => {
      return onlineUserIds.has(userId);
    },
    [onlineUserIds]
  );

  return {
    onlineUserIds,
    isUserOnline,
  };
}
