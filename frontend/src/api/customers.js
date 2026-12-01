import { apiFetch } from './client.js';

export const customersApi = {
  register: (data) =>
    apiFetch('/api/customers/register', {
      method: 'POST',
      body: JSON.stringify(data),
    }),

  getMe: () => apiFetch('/api/customers/me'),

  getById: (id) => apiFetch(`/api/customers/${id}`),

  // Admin only: list customers with optional status filter
  list: (status) =>
    apiFetch(`/api/customers${status ? `?status=${status}` : ''}`),

  updateStatus: (id, status) =>
    apiFetch(`/api/customers/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    }),
};
