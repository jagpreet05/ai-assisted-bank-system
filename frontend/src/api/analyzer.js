import { apiFetch } from './client.js';

export const analyzerApi = {
  getSummary: (startDate, endDate) => {
    const params = new URLSearchParams();
    if (startDate) params.append('startDate', startDate);
    if (endDate) params.append('endDate', endDate);
    return apiFetch(`/api/analyzer/summary${params.toString() ? '?' + params : ''}`);
  },

  getCategorized: (params = {}) => {
    const query = new URLSearchParams();
    if (params.startDate) query.append('startDate', params.startDate);
    if (params.endDate) query.append('endDate', params.endDate);
    if (params.category) query.append('category', params.category);
    query.append('page', params.page ?? 0);
    query.append('size', params.size ?? 20);
    return apiFetch(`/api/analyzer/transactions?${query}`);
  },

  getAlerts: () => apiFetch('/api/analyzer/alerts'),
};
