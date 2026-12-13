/**
 * Centralized API client for the Bank System backend.
 * Injects JWT Bearer token automatically and normalizes error responses.
 */

const BASE_URL = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');

export const UNAUTHORIZED_EVENT = 'nexabank:unauthorized';

/**
 * Checks whether a JWT token is malformed or past its exp claim.
 */
export function isTokenExpired(token) {
  if (!token || typeof token !== 'string') return true;
  const parts = token.split('.');
  if (parts.length !== 3) return true;
  try {
    const base64 = parts[1].replace(/-/g, '+').replace(/_/g, '/');
    const padded = base64 + '='.repeat((4 - (base64.length % 4)) % 4);
    const payload = JSON.parse(atob(padded));
    if (typeof payload.exp !== 'number') return false;
    return Date.now() >= payload.exp * 1000;
  } catch {
    return true;
  }
}

/**
 * Retrieves the stored JWT token from localStorage.
 */
export function getToken() {
  return localStorage.getItem('nexabank_token');
}

/**
 * Stores the JWT token in localStorage.
 */
export function setToken(token) {
  localStorage.setItem('nexabank_token', token);
}

/**
 * Removes the JWT token from localStorage.
 */
export function removeToken() {
  localStorage.removeItem('nexabank_token');
}

/**
 * Stores the current user info in localStorage.
 */
export function setUserInfo(info) {
  localStorage.setItem('nexabank_user', JSON.stringify(info));
}

/**
 * Retrieves user info from localStorage.
 */
export function getUserInfo() {
  const raw = localStorage.getItem('nexabank_user');
  if (!raw) return null;
  try {
    return JSON.parse(raw);
  } catch {
    clearAuth();
    return null;
  }
}

/**
 * Clears all auth data from localStorage.
 */
export function clearAuth() {
  localStorage.removeItem('nexabank_token');
  localStorage.removeItem('nexabank_user');
}

/**
 * Core fetch wrapper that:
 *   - Prepends the API base URL
 *   - Injects Authorization: Bearer <token> if a token exists
 *   - Parses JSON response (or returns null for 204)
 *   - Throws a structured error with the backend error body on non-2xx responses
 */
export async function apiFetch(path, options = {}) {
  const token = getToken();

  const headers = {
    'Content-Type': 'application/json',
    ...(options.headers || {}),
  };

  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const response = await fetch(`${BASE_URL}${path}`, {
    ...options,
    headers,
  });

  if (response.status === 204) {
    return null;
  }

  let body;
  try {
    body = await response.json();
  } catch {
    body = null;
  }

  if (!response.ok) {
    if (response.status === 401 && token && path !== '/api/auth/login') {
      clearAuth();
      window.dispatchEvent(new Event(UNAUTHORIZED_EVENT));
    }
    const fieldErrors = body?.errors && typeof body.errors === 'object'
      ? Object.values(body.errors).filter(Boolean).join(' • ')
      : '';
    const message = fieldErrors
      ? `${body?.message || 'Validation failed'}: ${fieldErrors}`
      : (body?.message || body?.error || `HTTP ${response.status}: ${response.statusText}`);
    const error = new Error(message);
    error.status = response.status;
    error.body = body;
    throw error;
  }

  return body;
}
