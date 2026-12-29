import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { listDisputes, settleDispute } from '../api/disputeApi';
import { retryRefund } from '../api/paymentApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';

const naira = (amount) => `₦${Number(amount).toLocaleString()}`;

/** The reason is required, because both sides see it. */
function SettleForm({ dispute, busy, onSettle }) {
  const [reason, setReason] = useState('');
  const disabled = busy || !reason.trim();
  return (
    <div className="report-form">
      <textarea aria-label={`Reason for the decision on order ${dispute.orderId}`}
        placeholder="Reason (the buyer and the seller will see it)"
        maxLength={1000} rows={3} value={reason} onChange={(e) => setReason(e.target.value)} />
      <ConfirmButton disabled={disabled} onConfirm={() => onSettle(dispute, 'REFUND_BUYER', reason)}>Refund buyer</ConfirmButton>
      <ConfirmButton disabled={disabled} onConfirm={() => onSettle(dispute, 'PAY_SELLER', reason)}>Pay seller</ConfirmButton>
    </div>
  );
}

export default function DisputesPage() {
  const list = useList(listDisputes);
  const action = useAction();
  const busy = action.busy !== null;
  const open = list.items.filter((d) => d.needsDecision || d.refundFailed);
  const settled = list.items.filter((d) => !d.needsDecision && !d.refundFailed);

  const act = async (dispute, request, success) => {
    await action.run(request, { key: dispute.orderId, success });
    list.reload();
  };

  const handleSettle = (dispute, decision, reason) =>
    act(dispute, () => settleDispute(dispute.orderId, { decision, reason }),
      decision === 'REFUND_BUYER'
        ? `Order #${dispute.orderId}: the money goes back to the buyer.`
        : `Order #${dispute.orderId}: the funds were released to the seller.`);

  const handleRetry = (dispute) =>
    act(dispute, () => retryRefund(dispute.orderId),
      `The refund of order #${dispute.orderId} will be tried again within a few minutes.`);

  return (
    <AppLayout>
      <div className="page-header"><h1>Disputes</h1></div>
      <ActionMessage action={action} />
      <ListStatus list={list} />
      {!list.loading && !list.error && open.length === 0 && <p className="page-empty">Nothing needs your decision.</p>}

      {open.length > 0 && (
        <table className="data-table" style={{ marginBottom: 32 }}>
          <thead><tr><th>Order</th><th>Buyer</th><th>Seller</th><th>Problem</th><th></th></tr></thead>
          <tbody>
            {open.map((d) => (
              <tr key={d.orderId}>
                <td>#{d.orderId} {d.produceName}<div className="cell-note">{naira(d.totalAmount)}</div></td>
                <td>{d.buyerName}</td>
                <td>{d.sellerName}</td>
                <td>
                  {d.problemDescription && <div>{d.problemDescription}</div>}
                  {d.problemReportedAt && (
                    <div className="cell-note">Reported {new Date(d.problemReportedAt).toLocaleDateString()}</div>
                  )}
                  {d.refundFailed && (
                    <><span className="badge badge-failed">REFUND FAILED</span><div className="cell-note">{d.refundNote}</div></>
                  )}
                </td>
                <td>
                  {d.needsDecision && <SettleForm dispute={d} busy={busy} onSettle={handleSettle} />}
                  {d.refundFailed && (
                    <button className="btn-primary-sm" disabled={busy} onClick={() => handleRetry(d)}>Retry refund</button>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {settled.length > 0 && (
        <>
          <h3 style={{ marginBottom: 12, fontSize: 15 }}>Settled</h3>
          <table className="data-table">
            <thead><tr><th>Order</th><th>Buyer</th><th>Seller</th><th>Decision</th><th>Reason</th></tr></thead>
            <tbody>
              {settled.map((d) => (
                <tr key={d.orderId}>
                  <td>#{d.orderId} {d.produceName}<div className="cell-note">{naira(d.totalAmount)}</div></td>
                  <td>{d.buyerName}</td>
                  <td>{d.sellerName}</td>
                  <td>
                    {d.refundApproved ? 'Refund buyer' : 'Pay seller'}
                    <div className="cell-note">{new Date(d.resolvedAt).toLocaleDateString()}</div>
                  </td>
                  <td>{d.resolutionNote}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </>
      )}
    </AppLayout>
  );
}
