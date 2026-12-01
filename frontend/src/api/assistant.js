import { apiFetch } from './client.js';

export const assistantApi = {
  chat: (message, history = []) =>
    apiFetch('/api/assistant/chat', {
      method: 'POST',
      body: JSON.stringify({ message, history }),
    }),
};
