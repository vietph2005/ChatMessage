import axios, { AxiosError } from 'axios';

export interface ApiErrorResponse {
  status: number;
  errorCode: string;
  message: string;
  traceId: string;
  timestamp: string;
}

export const httpClient = axios.create({
  baseURL: '/api/v1',
  withCredentials: true,
  headers: {
    'Content-Type': 'application/json',
  },
});

let currentToken: string | null = null;

export const setAuthToken = (token: string | null) => {
  currentToken = token;
};

httpClient.interceptors.request.use((config) => {
  if (currentToken) {
    config.headers.Authorization = `Bearer ${currentToken}`;
  }
  return config;
});

httpClient.interceptors.response.use(
  (response) => response,
  (error: AxiosError<ApiErrorResponse>) => {
    if (error.response?.data) {
      console.error(`[API Error ${error.response.data.errorCode}] ${error.response.data.message}`);
    }
    return Promise.reject(error);
  }
);
