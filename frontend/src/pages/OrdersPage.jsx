import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { useAuth } from '../features/auth/AuthContext';
import { cancelOrder, markOrderFulfilled, myOrders, ordersAgainstMyListings } from '../api/marketplaceApi';
import { approveRefund, confirmDelivery, initiatePayment, reportProblem, retryRefund } from '../api/paymentApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';
import { CAN_REFUND, CAN_SELL } from '../utils/roles';

/** Order status, plus where the money is once a payment has been received. */
function StatusCell({ order }) {
  const held = order.escrowStatus === 'HELD';
  const reported = order.problemReportedAt !== null;
  const refundComing = order.escrowStatus === 'REFUND_PENDING'
    || (held && (order.status === 'CANCELLED' || order.refundApproved));
  return (
    <td>
      <span className={`badge badge-${order.status.toLowerCase()}`}>{order.status}</span>
      {order.status === 'FULFILLED' && order.escrowStatus === 'RELEASED' && (
        <> <span className="badge badge-released">FUNDS RELEASED</span></>
      )}
      {order.status === 'FULFILLED' && held && !reported && (
        <> <span className="badge badge-pending">AWAITING BUYER CONFIRMATION</span></>
      )}
      {order.status === 'FULFILLED' && held && reported && !order.refundApproved && (
        <> <span className="badge badge-pending">PROBLEM REPORTED, FUNDS ON HOLD</span></>
      )}
      {refundComing && <> <span className="badge badge-pending">REFUND ON ITS WAY</span></>}
      {order.escrowStatus === 'REFUNDED' && <> <span className="badge badge-released">REFUNDED</span></>}
      {order.refundFailed && <> <span className="badge badge-failed">REFUND FAILED</span></>}
      {order.autoReleaseAt && (
        <div className="cell-note">
          Funds go to the seller on {new Date(order.autoReleaseAt).toLocaleDateString()} unless the buyer reports a problem.
        </div>
      )}
      {reported && <div className="cell-note">Reported problem: {order.problemDescription}</div>}
      {order.resolutionNote && <div className="cell-note">AgriConnect's decision: {order.resolutionNote}</div>}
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
  const canRefund = CAN_REFUND.includes(user?.role);
  const [reportingId, setReportingId] = useState(null);
  const [problem, setProblem] = useState('');

  // Reload even after a failure: it often means the other side changed the order.
  const act = async (order, list, request, options) => {
    const ok = await action.run(request, { key: order.id, ...options });
    list.reload();
    return ok;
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
      success: `Order #${order.id} marked as fulfilled. You are paid when the buyer confirms delivery, or automatically if they report no problem in time.`,
    });

  const handleConfirmDelivery = (order) => {
    setConfirmingId(null);
    return act(order, asBuyer, () => confirmDelivery(order.id), {
      success: `Delivery of order #${order.id} confirmed. The funds were released to the seller.`,
    });
  };

  const openReport = (order) => {
    setConfirmingId(null);
    setProblem('');
    setReportingId(order.id);
  };

  const handleReport = async (event, order) => {
    event.preventDefault();
    const ok = await act(order, asBuyer, () => reportProblem(order.id, problem), {
      success: `Problem with order #${order.id} reported. The funds stay on hold until you confirm delivery or the seller refunds you.`,
    });
    // Keep the text after a failure, so the buyer does not have to type it again.
    if (ok) setReportingId(null);
  };

  const handleApproveRefund = (order) =>
    act(order, asSeller, () => approveRefund(order.id), {
      success: `Refund of order #${order.id} approved. The money goes back to the buyer.`,
    });

  const handleRetryRefund = (order) =>
    act(order, asSeller, () => retryRefund(order.id), {
      success: `The refund of order #${order.id} will be tried again within a few minutes.`,
    });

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
                      {order.status === 'FULFILLED' && order.escrowStatus === 'HELD' && !order.refundApproved
                        && reportingId !== order.id && (
                        confirmingId === order.id ? (
                          <>
                            <button className="btn-primary-sm" disabled={busy} onClick={() => handleConfirmDelivery(order)}>Yes, release funds</button>
                            <button className="btn-danger-sm" onClick={() => setConfirmingId(null)}>Not yet</button>
                          </>
                        ) : (
                          <>
                            <button className="btn-success-sm" disabled={busy} onClick={() => setConfirmingId(order.id)}>Confirm Delivery</button>
                            {!order.problemReportedAt && (
                              <button className="btn-danger-sm" disabled={busy} onClick={() => openReport(order)}>Report a problem</button>
                            )}
                          </>
                        )
                      )}
                      {reportingId === order.id && (
                        <form className="report-form" onSubmit={(e) => handleReport(e, order)}>
                          <textarea aria-label="What is wrong with the order?" placeholder="What is wrong with the order?"
                            required maxLength={1000} rows={3} autoFocus
                            value={problem} onChange={(e) => setProblem(e.target.value)} />
                          <button type="submit" className="btn-primary-sm" disabled={busy || !problem.trim()}>Send report</button>
                          <button type="button" className="btn-danger-sm" onClick={() => setReportingId(null)}>Close</button>
                        </form>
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
                      {canRefund && order.status === 'FULFILLED' && order.escrowStatus === 'HELD'
                        && order.problemReportedAt && !order.refundApproved && (
                        <ConfirmButton disabled={busy} onConfirm={() => handleApproveRefund(order)}>Refund buyer</ConfirmButton>
                      )}
                      {canRefund && order.refundFailed && (
                        <button className="btn-primary-sm" disabled={busy} onClick={() => handleRetryRefund(order)}>Retry refund</button>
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
