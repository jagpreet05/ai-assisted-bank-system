import { apiFetch } from './client.js';

export const transactionsApi = {
  getMyHistory: (page = 0, size = 20, accountNumber) => {
    const params = new URLSearchParams({ page, size });
    if (accountNumber) params.append('accountNumber', accountNumber);
    return apiFetch(`/api/transactions/me?${params}`);
  },

  getByAccount: (accountNumber) =>
    apiFetch(`/api/transactions/account/${accountNumber}`),
};
