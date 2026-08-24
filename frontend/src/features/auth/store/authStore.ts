import { create } from 'zustand';

export interface UserProfile {
  userId: string;
  email: string;
  displayName: string;
  profilePictureUrl?: string | null;
  authMethod: 'GOOGLE' | 'EMAIL';
  emailVerified: boolean;
}

interface AuthState {
  user: UserProfile | null;
  isAuthenticated: boolean;
  isLoading: boolean;
  evictionNotice: string | null;
  setUser: (user: UserProfile) => void;
  clearUser: () => void;
  setEvictionNotice: (notice: string | null) => void;
  setLoading: (loading: boolean) => void;
}

export const useAuthStore = create<AuthState>((set) => ({
  user: null,
  isAuthenticated: false,
  isLoading: true,
  evictionNotice: null,
  setUser: (user) => set({ user, isAuthenticated: true, isLoading: false }),
  clearUser: () => set({ user: null, isAuthenticated: false, isLoading: false }),
  setEvictionNotice: (notice) => set({ evictionNotice: notice }),
  setLoading: (loading) => set({ isLoading: loading }),
}));
