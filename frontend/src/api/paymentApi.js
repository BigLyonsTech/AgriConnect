import httpClient from './httpClient';

export const initiatePayment = (payload) => httpClient.post('/api/payments/initiate', payload).then((r) => r.data);
export const confirmDelivery = (orderId) => httpClient.post(`/api/payments/orders/${orderId}/confirm-delivery`);
export const reportProblem = (orderId, description) =>
  httpClient.post(`/api/payments/orders/${orderId}/report-problem`, { description });
export const approveRefund = (orderId) => httpClient.post(`/api/payments/orders/${orderId}/approve-refund`);
export const retryRefund = (orderId) => httpClient.post(`/api/payments/orders/${orderId}/retry-refund`);
