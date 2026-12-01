import { apiFetch } from './client.js';

export const transfersApi = {
  execute: (data) =>
    apiFetch('/api/transfers', {
      method: 'POST',
      body: JSON.stringify(data),
    }),
};
