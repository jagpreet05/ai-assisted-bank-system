import { apiFetch } from './client.js';

export const accountsApi = {
  create: (accountType) =>
    apiFetch('/api/accounts', {
      method: 'POST',
      body: JSON.stringify({ accountType }),
    }),

  getMyAccounts: () => apiFetch('/api/accounts/me'),

  getByCustomerId: (customerId) => apiFetch(`/api/accounts/customer/${customerId}`),

  getByAccountNumber: (accountNumber) => apiFetch(`/api/accounts/${accountNumber}`),

  // Admin only: deposit funds into an account
  deposit: (accountNumber, amount, description) =>
    apiFetch(`/api/accounts/${accountNumber}/deposit`, {
      method: 'POST',
      body: JSON.stringify({ amount, description }),
    }),
};
