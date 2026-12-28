import { useEffect, useState } from 'react';
import AppLayout from '../components/AppLayout';
import { useAuth } from '../features/auth/AuthContext';
import { cancelOrder, markOrderFulfilled, myOrders, ordersAgainstMyListings } from '../api/marketplaceApi';
import { confirmDelivery, initiatePayment } from '../api/paymentApi';
import { extractErrorMessage } from '../utils/errors';

const CAN_SELL = ['OWNER', 'ADMIN', 'FARMER'];

/** Order status, plus where the money is once a payment has been received. */
function StatusCell({ order }) {
  const refundDue = order.status === 'CANCELLED' && order.escrowStatus === 'HELD';
  return (
    <td>
      <span className={`badge badge-${order.status.toLowerCase()}`}>{order.status}</span>
      {order.status === 'FULFILLED' && order.escrowStatus === 'RELEASED' && (
        <> <span className="badge badge-released">FUNDS RELEASED</span></>
      )}
      {order.status === 'FULFILLED' && order.escrowStatus === 'HELD' && (
        <> <span className="badge badge-pending">AWAITING BUYER CONFIRMATION</span></>
      )}
      {refundDue && <> <span className="badge badge-pending">REFUND DUE</span></>}
    </td>
  );
}

export default function OrdersPage() {
  const { user } = useAuth();
  const [asBuyer, setAsBuyer] = useState([]);
  const [asSeller, setAsSeller] = useState([]);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  // Confirming pays the seller and cannot be undone, so it takes a second click.
  const [confirmingId, setConfirmingId] = useState(null);

  const loadBuyer = () => myOrders().then(setAsBuyer).catch(() => {});
  const loadSeller = () => ordersAgainstMyListings().then(setAsSeller).catch(() => {});

  useEffect(() => {
    if (user?.role === 'BUYER') loadBuyer();
    if (CAN_SELL.includes(user?.role)) loadSeller();
  }, [user?.role]);

  const handlePay = async (order) => {
    setError('');
    setNotice('');
    try {
      const result = await initiatePayment({ orderId: order.id, payerEmail: user.email });
      setNotice(
        `Payment initialized (ref: ${result.reference}). In production you'd be redirected to: ${result.authorizationUrl}`
      );
      loadBuyer();
    } catch (err) {
      setError(extractErrorMessage(err, 'Could not start payment. Check that PAYSTACK_SECRET_KEY is configured on the backend.'));
    }
  };

  const handleCancel = async (order, reload) => {
    setError('');
    setNotice('');
    try {
      await cancelOrder(order.id);
      setNotice(`Order #${order.id} cancelled. The stock is back on the listing.`);
    } catch (err) {
      setError(extractErrorMessage(err));
    }
    reload();
  };

  const handleFulfill = async (order) => {
    setError('');
    setNotice('');
    try {
      await markOrderFulfilled(order.id);
      loadSeller();
    } catch (err) {
      setError(extractErrorMessage(err));
    }
  };

  const handleConfirmDelivery = async (order) => {
    setError('');
    setNotice('');
    setConfirmingId(null);
    try {
      await confirmDelivery(order.id);
      setNotice(`Delivery of order #${order.id} confirmed. The funds were released to the seller.`);
    } catch (err) {
      setError(extractErrorMessage(err));
    }
    loadBuyer();
  };

  return (
    <AppLayout>
      <div className="page-header"><h1>Orders</h1></div>
      {error && <div className="page-error">{error}</div>}
      {notice && <div className="page-notice">{notice}</div>}

      {user?.role === 'BUYER' && (
        <>
          <h3 style={{ marginBottom: 12, fontSize: 15 }}>My Purchases</h3>
          {asBuyer.length === 0 ? (
            <p className="page-empty">You haven't placed any orders yet — visit the Marketplace tab.</p>
          ) : (
            <table className="data-table" style={{ marginBottom: 32 }}>
              <thead><tr><th>Order #</th><th>Quantity</th><th>Total</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {asBuyer.map((order) => (
                  <tr key={order.id}>
                    <td>#{order.id}</td>
                    <td>{order.quantity}</td>
                    <td>₦{Number(order.totalAmount).toLocaleString()}</td>
                    <StatusCell order={order} />
                    <td style={{ display: 'flex', gap: 6 }}>
                      {order.status === 'PENDING_PAYMENT' && (
                        <>
                          <button className="btn-primary-sm" onClick={() => handlePay(order)}>Pay with Paystack</button>
                          <button className="btn-danger-sm" onClick={() => handleCancel(order, loadBuyer)}>Cancel</button>
                        </>
                      )}
                      {order.status === 'FULFILLED' && order.escrowStatus === 'HELD' && (
                        confirmingId === order.id ? (
                          <>
                            <button className="btn-primary-sm" onClick={() => handleConfirmDelivery(order)}>Yes, release funds</button>
                            <button className="btn-danger-sm" onClick={() => setConfirmingId(null)}>Not yet</button>
                          </>
                        ) : (
                          <button className="btn-success-sm" onClick={() => setConfirmingId(order.id)}>Confirm Delivery</button>
                        )
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}

      {CAN_SELL.includes(user?.role) && (
        <>
          <h3 style={{ marginBottom: 12, fontSize: 15 }}>Orders Against My Listings</h3>
          {asSeller.length === 0 ? (
            <p className="page-empty">No orders against your listings yet.</p>
          ) : (
            <table className="data-table">
              <thead><tr><th>Order #</th><th>Quantity</th><th>Total</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {asSeller.map((order) => (
                  <tr key={order.id}>
                    <td>#{order.id}</td>
                    <td>{order.quantity}</td>
                    <td>₦{Number(order.totalAmount).toLocaleString()}</td>
                    <StatusCell order={order} />
                    <td style={{ display: 'flex', gap: 6 }}>
                      {order.status === 'PENDING_PAYMENT' && (
                        <button className="btn-danger-sm" onClick={() => handleCancel(order, loadSeller)}>Cancel</button>
                      )}
                      {order.status === 'PAID' && (
                        <button className="btn-primary-sm" onClick={() => handleFulfill(order)}>Mark Fulfilled</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}

      {user?.role !== 'BUYER' && !CAN_SELL.includes(user?.role) && (
        <p className="page-empty">Your role doesn't have order visibility.</p>
      )}
    </AppLayout>
  );
}
