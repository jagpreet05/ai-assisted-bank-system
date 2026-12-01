/**
 * Centralized API client for the Bank System backend.
 * Injects JWT Bearer token automatically and normalizes error responses.
 */

const BASE_URL = import.meta.env.VITE_API_BASE_URL || '';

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
  return raw ? JSON.parse(raw) : null;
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
    const error = new Error(
      body?.message || body?.error || `HTTP ${response.status}: ${response.statusText}`
    );
    error.status = response.status;
    error.body = body;
    throw error;
  }

  return body;
}
