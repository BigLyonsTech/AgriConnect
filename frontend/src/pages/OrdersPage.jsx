import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { useAuth } from '../features/auth/AuthContext';
import { cancelOrder, markOrderFulfilled, myOrders, ordersAgainstMyListings } from '../api/marketplaceApi';
import { confirmDelivery, initiatePayment } from '../api/paymentApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';
import { CAN_SELL } from '../utils/roles';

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
  const isBuyer = user?.role === 'BUYER';
  const canSell = CAN_SELL.includes(user?.role);
  const asBuyer = useList(myOrders, isBuyer);
  const asSeller = useList(ordersAgainstMyListings, canSell);
  const action = useAction();
  const busy = action.busy !== null;
  // Confirming pays the seller and cannot be undone, so it takes a second click.
  const [confirmingId, setConfirmingId] = useState(null);

  // Reload even after a failure: it often means the other side changed the order.
  const act = async (order, list, request, options) => {
    await action.run(request, { key: order.id, ...options });
    list.reload();
  };

  const handlePay = (order) =>
    act(order, asBuyer, () => initiatePayment({ orderId: order.id, payerEmail: user.email }), {
      success: (result) =>
        `Payment initialized (ref: ${result.reference}). In production you'd be redirected to: ${result.authorizationUrl}`,
      fallback: 'Could not start the payment. Please try again.',
    });

  const handleCancel = (order, list) =>
    act(order, list, () => cancelOrder(order.id), {
      success: `Order #${order.id} cancelled. The stock is back on the listing.`,
    });

  const handleFulfill = (order) =>
    act(order, asSeller, () => markOrderFulfilled(order.id), {
      success: `Order #${order.id} marked as fulfilled. You are paid once the buyer confirms delivery.`,
    });

  const handleConfirmDelivery = (order) => {
    setConfirmingId(null);
    return act(order, asBuyer, () => confirmDelivery(order.id), {
      success: `Delivery of order #${order.id} confirmed. The funds were released to the seller.`,
    });
  };

  return (
    <AppLayout>
      <div className="page-header"><h1>Orders</h1></div>
      <ActionMessage action={action} />

      {isBuyer && (
        <>
          <h3 style={{ marginBottom: 12, fontSize: 15 }}>My Purchases</h3>
          <ListStatus list={asBuyer} empty="You haven't placed any orders yet — visit the Marketplace tab." />
          {asBuyer.items.length > 0 && (
            <table className="data-table" style={{ marginBottom: 32 }}>
              <thead><tr><th>Order #</th><th>Quantity</th><th>Total</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {asBuyer.items.map((order) => (
                  <tr key={order.id}>
                    <td>#{order.id}</td>
                    <td>{order.quantity}</td>
                    <td>₦{Number(order.totalAmount).toLocaleString()}</td>
                    <StatusCell order={order} />
                    <td style={{ display: 'flex', gap: 6 }}>
                      {order.status === 'PENDING_PAYMENT' && (
                        <>
                          <button className="btn-primary-sm" disabled={busy} onClick={() => handlePay(order)}>Pay with Paystack</button>
                          <ConfirmButton disabled={busy} onConfirm={() => handleCancel(order, asBuyer)}>Cancel</ConfirmButton>
                        </>
                      )}
                      {order.status === 'FULFILLED' && order.escrowStatus === 'HELD' && (
                        confirmingId === order.id ? (
                          <>
                            <button className="btn-primary-sm" disabled={busy} onClick={() => handleConfirmDelivery(order)}>Yes, release funds</button>
                            <button className="btn-danger-sm" onClick={() => setConfirmingId(null)}>Not yet</button>
                          </>
                        ) : (
                          <button className="btn-success-sm" disabled={busy} onClick={() => setConfirmingId(order.id)}>Confirm Delivery</button>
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

      {canSell && (
        <>
          <h3 style={{ marginBottom: 12, fontSize: 15 }}>Orders Against My Listings</h3>
          <ListStatus list={asSeller} empty="No orders against your listings yet." />
          {asSeller.items.length > 0 && (
            <table className="data-table">
              <thead><tr><th>Order #</th><th>Quantity</th><th>Total</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {asSeller.items.map((order) => (
                  <tr key={order.id}>
                    <td>#{order.id}</td>
                    <td>{order.quantity}</td>
                    <td>₦{Number(order.totalAmount).toLocaleString()}</td>
                    <StatusCell order={order} />
                    <td style={{ display: 'flex', gap: 6 }}>
                      {order.status === 'PENDING_PAYMENT' && (
                        <ConfirmButton disabled={busy} onConfirm={() => handleCancel(order, asSeller)}>Cancel</ConfirmButton>
                      )}
                      {order.status === 'PAID' && (
                        <button className="btn-primary-sm" disabled={busy} onClick={() => handleFulfill(order)}>Mark Fulfilled</button>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}

      {!isBuyer && !canSell && (
        <p className="page-empty">Your role doesn't have order visibility.</p>
      )}
    </AppLayout>
  );
}
