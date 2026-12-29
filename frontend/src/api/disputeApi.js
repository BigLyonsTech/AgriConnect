import httpClient from './httpClient';

export const listDisputes = () => httpClient.get('/api/admin/disputes').then((r) => r.data);
export const settleDispute = (orderId, payload) => httpClient.post(`/api/admin/disputes/${orderId}/settle`, payload);
