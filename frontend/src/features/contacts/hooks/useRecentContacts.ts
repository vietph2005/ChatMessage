import { useState, useEffect, useCallback } from 'react';

export interface UserContact {
  id: string;
  name: string;
  email?: string;
  avatarUrl?: string;
  hasPrekeys?: boolean;
}

export function useRecentContacts(currentUserId?: string) {
  const [recentContacts, setRecentContacts] = useState<UserContact[]>([]);

  // Load on mount or when currentUserId changes
  useEffect(() => {
    if (!currentUserId) {
      setRecentContacts([]);
      return;
    }

    try {
      const saved = localStorage.getItem(`chat_recent_${currentUserId}`);
      if (saved) {
        const parsed: UserContact[] = JSON.parse(saved);
        setRecentContacts(parsed);
      } else {
        setRecentContacts([]);
      }
    } catch {
      setRecentContacts([]);
    }
  }, [currentUserId]);

  // Add or promote contact to top of list
  const addOrPromoteContact = useCallback(
    (contact: UserContact) => {
      setRecentContacts((prev) => {
        const filtered = prev.filter((c) => c.id !== contact.id);
        const updated = [contact, ...filtered].slice(0, 50);
        if (currentUserId) {
          try {
            localStorage.setItem(`chat_recent_${currentUserId}`, JSON.stringify(updated));
          } catch (e) {
            console.error('Failed to save recent contacts:', e);
          }
        }
        return updated;
      });
    },
    [currentUserId]
  );

  // Remove contact from recent list
  const removeRecentContact = useCallback(
    (contactId: string) => {
      setRecentContacts((prev) => {
        const updated = prev.filter((c) => c.id !== contactId);
        if (currentUserId) {
          try {
            localStorage.setItem(`chat_recent_${currentUserId}`, JSON.stringify(updated));
          } catch (e) {
            console.error('Failed to save recent contacts:', e);
          }
        }
        return updated;
      });
    },
    [currentUserId]
  );

  return {
    recentContacts,
    addOrPromoteContact,
    removeRecentContact,
    setRecentContacts,
  };
}
