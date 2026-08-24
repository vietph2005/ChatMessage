import axios, { AxiosError } from 'axios';
import { useAuthStore, UserProfile } from '../store/authStore';

export interface AuthErrorResponse {
  status: number;
  errorCode: string;
  message: string;
  traceId?: string;
}

export const authApi = axios.create({
  baseURL: '/api/v1/auth',
  withCredentials: true, // required for session cookie handling
  headers: {
    'Content-Type': 'application/json',
  },
});

// Intercept 401s to handle session expiry or LRU eviction
authApi.interceptors.response.use(
  (response) => response,
  (error: AxiosError<AuthErrorResponse>) => {
    if (error.response?.status === 401) {
      const data = error.response.data;
      const { clearUser, setEvictionNotice } = useAuthStore.getState();

      if (data?.errorCode === 'SESSION_EVICTED') {
        setEvictionNotice(data.message || 'Your session was ended because you signed in on another device.');
      } else {
        setEvictionNotice(null);
      }

      clearUser();
    }
    return Promise.reject(error);
  }
);

export const authService = {
  async getMe(): Promise<UserProfile> {
    const res = await authApi.get<UserProfile>('/me');
    return res.data;
  },

  async logout(): Promise<void> {
    try {
      await authApi.post('/logout');
    } finally {
      useAuthStore.getState().clearUser();
    }
  },

  async register(email: string, password: string):(Promise<{ message: string }>) {
    const res = await authApi.post<{ message: string }>('/register', { email, password });
    return res.data;
  },

  async login(email: string, password: string): Promise<UserProfile> {
    const res = await authApi.post<UserProfile>('/login', { email, password });
    useAuthStore.getState().setUser(res.data);
    return res.data;
  },

  async verifyEmail(token: string): Promise<{ message: string }> {
    const res = await authApi.post<{ message: string }>('/verify-email', { token });
    return res.data;
  },

  async resendVerification(email: string): Promise<{ message: string }> {
    const res = await authApi.post<{ message: string }>('/resend-verification', { email });
    return res.data;
  },

  async forgotPassword(email: string): Promise<{ message: string }> {
    const res = await authApi.post<{ message: string }>('/forgot-password', { email });
    return res.data;
  },

  async resetPassword(token: string, newPassword: string): Promise<{ message: string }> {
    const res = await authApi.post<{ message: string }>('/reset-password', { token, newPassword });
    return res.data;
  },
};
