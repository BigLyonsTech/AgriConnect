import axios from 'axios';

const baseURL = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';

/** Fired on window when the server rejects the stored token. AuthContext listens and logs out. */
export const SESSION_EXPIRED_EVENT = 'agriconnect:session-expired';

const httpClient = axios.create({
  baseURL,
  // Longer than the backend's own limit for Paystack (10s connect + 20s reply).
  timeout: 40000,
  headers: {
    'Content-Type': 'application/json',
  },
});

// Attach the stored JWT (if any) to every outgoing request.
httpClient.interceptors.request.use((config) => {
  const token = localStorage.getItem('agriconnect_token');
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// A 401 for the current token means the session is over. A failed login is also a
// 401, but it says nothing about the session, and neither does a late reply to a
// request that was sent with an older token.
httpClient.interceptors.response.use(
  (response) => response,
  (error) => {
    const token = localStorage.getItem('agriconnect_token');
    const sentToken = error.config?.headers?.Authorization;
    if (error.response?.status === 401 && token && sentToken === `Bearer ${token}`
        && error.config.url !== '/api/auth/login') {
      window.dispatchEvent(new Event(SESSION_EXPIRED_EVENT));
    }
    return Promise.reject(error);
  }
);

export default httpClient;
