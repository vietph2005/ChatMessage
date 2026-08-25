import { httpClient } from '../../api/httpClient';

export interface UserSummary {
  userId: string;
  email: string;
  displayName: string;
  profilePictureUrl?: string;
  online?: boolean;
  hasPrekeys?: boolean;
}

export const userService = {
  async listUsers(page = 0, size = 50): Promise<UserSummary[]> {
    const response = await httpClient.get<UserSummary[]>('/users', {
      params: { page, size },
    });
    return response.data;
  },

  async searchUsers(query: string): Promise<UserSummary[]> {
    if (!query || !query.trim()) {
      return [];
    }
    const response = await httpClient.get<UserSummary[]>('/users/search', {
      params: { query: query.trim() },
    });
    return response.data;
  },

  async getUsersByIds(ids: string[]): Promise<UserSummary[]> {
    if (!ids || ids.length === 0) {
      return [];
    }
    const response = await httpClient.get<UserSummary[]>('/users/by-ids', {
      params: { ids: ids.join(',') },
    });
    return response.data;
  },

  async getUserById(userId: string): Promise<UserSummary | null> {
    try {
      const response = await httpClient.get<UserSummary>(`/users/${userId}`);
      return response.data;
    } catch {
      return null;
    }
  },

  async getActivePresenceIds(): Promise<string[]> {
    try {
      const response = await httpClient.get<string[]>('/users/presence/active-ids');
      return response.data;
    } catch {
      return [];
    }
  },
};
