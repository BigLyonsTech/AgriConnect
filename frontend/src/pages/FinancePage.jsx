import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import Field from '../components/Field';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { listFarms } from '../api/farmApi';
import { createExpense, createRevenue, deleteExpense, deleteRevenue, listExpenses, listRevenues } from '../api/financeApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';
import { today } from '../utils/dates';

const EMPTY_EXPENSE = { farmId: '', category: '', amount: '', description: '', date: '' };
const EMPTY_REVENUE = { farmId: '', source: '', amount: '', date: '' };
const loadFarms = () => listFarms();
const loadExpenses = () => listExpenses();
const loadRevenues = () => listRevenues();

export default function FinancePage() {
  const farms = useList(loadFarms);
  const expenses = useList(loadExpenses);
  const revenues = useList(loadRevenues);
  const [expenseForm, setExpenseForm] = useState(EMPTY_EXPENSE);
  const [revenueForm, setRevenueForm] = useState(EMPTY_REVENUE);
  const expenseAction = useAction();
  const revenueAction = useAction();
  const rowAction = useAction();

  const totalExpenses = expenses.items.reduce((sum, e) => sum + Number(e.amount), 0);
  const totalRevenue = revenues.items.reduce((sum, r) => sum + Number(r.amount), 0);
  // A total from a list that failed to load would be a wrong number, not zero.
  const naira = (value, ...lists) =>
    lists.some((l) => l.loading || l.error) ? '—' : `₦${value.toLocaleString()}`;

  const handleExpenseSubmit = async (e) => {
    e.preventDefault();
    const payload = { ...expenseForm, farmId: Number(expenseForm.farmId), amount: Number(expenseForm.amount) };
    if (await expenseAction.run(() => createExpense(payload))) {
      setExpenseForm(EMPTY_EXPENSE);
      expenses.reload();
    }
  };

  const handleRevenueSubmit = async (e) => {
    e.preventDefault();
    const payload = { ...revenueForm, farmId: Number(revenueForm.farmId), amount: Number(revenueForm.amount) };
    if (await revenueAction.run(() => createRevenue(payload))) {
      setRevenueForm(EMPTY_REVENUE);
      revenues.reload();
    }
  };

  const handleDelete = async (key, request, list) => {
    if (await rowAction.run(request, { key })) list.reload();
  };

  return (
    <AppLayout>
      <div className="page-header"><h1>Finance</h1></div>
      <ActionMessage action={rowAction} />

      <div className="summary-grid">
        <div className="summary-card"><small>Total Revenue</small><strong>{naira(totalRevenue, revenues)}</strong></div>
        <div className="summary-card"><small>Total Expenses</small><strong>{naira(totalExpenses, expenses)}</strong></div>
        <div className="summary-card profit"><small>Net Profit</small><strong>{naira(totalRevenue - totalExpenses, revenues, expenses)}</strong></div>
      </div>

      <ListStatus list={farms} empty="Add a farm first before recording finances." />
      {farms.items.length > 0 && (
        <>
          <div className="form-card">
            <h3>Record an expense</h3>
            <ActionMessage action={expenseAction} />
            <form onSubmit={handleExpenseSubmit}>
              <div className="form-grid">
                <Field label="Farm" error={expenseAction.fieldErrors.farmId}>
                  <select value={expenseForm.farmId} onChange={(e) => setExpenseForm((p) => ({ ...p, farmId: e.target.value }))} required>
                    <option value="">Select a farm</option>
                    {farms.items.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                  </select>
                </Field>
                <Field label="Category" error={expenseAction.fieldErrors.category}>
                  <input maxLength={255} value={expenseForm.category} onChange={(e) => setExpenseForm((p) => ({ ...p, category: e.target.value }))} required placeholder="Seeds" />
                </Field>
                <Field label="Amount (₦)" error={expenseAction.fieldErrors.amount}>
                  <input type="number" min="0.01" max="9999999999.99" step="0.01" value={expenseForm.amount} onChange={(e) => setExpenseForm((p) => ({ ...p, amount: e.target.value }))} required />
                </Field>
                <Field label="Date" error={expenseAction.fieldErrors.date}>
                  <input type="date" min="1900-01-01" max={today()} value={expenseForm.date} onChange={(e) => setExpenseForm((p) => ({ ...p, date: e.target.value }))} required />
                </Field>
                <Field label="Description" error={expenseAction.fieldErrors.description}>
                  <input maxLength={255} value={expenseForm.description} onChange={(e) => setExpenseForm((p) => ({ ...p, description: e.target.value }))} placeholder="Optional" />
                </Field>
              </div>
              <button type="submit" className="btn-primary-sm" disabled={expenseAction.busy !== null}>
                {expenseAction.busy !== null ? 'Saving…' : 'Record Expense'}
              </button>
            </form>
          </div>

          <ListStatus list={expenses} empty="No expenses recorded yet." />
          {expenses.items.length > 0 && (
            <table className="data-table" style={{ marginBottom: 32 }}>
              <thead><tr><th>Category</th><th>Amount</th><th>Date</th><th>Description</th><th></th></tr></thead>
              <tbody>
                {expenses.items.map((e) => (
                  <tr key={e.id}>
                    <td>{e.category}</td>
                    <td>₦{Number(e.amount).toLocaleString()}</td>
                    <td>{e.date}</td>
                    <td>{e.description || '—'}</td>
                    <td><ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === `expense-${e.id}`} onConfirm={() => handleDelete(`expense-${e.id}`, () => deleteExpense(e.id), expenses)}>Delete</ConfirmButton></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <div className="form-card">
            <h3>Record revenue</h3>
            <ActionMessage action={revenueAction} />
            <form onSubmit={handleRevenueSubmit}>
              <div className="form-grid">
                <Field label="Farm" error={revenueAction.fieldErrors.farmId}>
                  <select value={revenueForm.farmId} onChange={(e) => setRevenueForm((p) => ({ ...p, farmId: e.target.value }))} required>
                    <option value="">Select a farm</option>
                    {farms.items.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                  </select>
                </Field>
                <Field label="Source" error={revenueAction.fieldErrors.source}>
                  <input maxLength={255} value={revenueForm.source} onChange={(e) => setRevenueForm((p) => ({ ...p, source: e.target.value }))} required placeholder="Marketplace sale" />
                </Field>
                <Field label="Amount (₦)" error={revenueAction.fieldErrors.amount}>
                  <input type="number" min="0.01" max="9999999999.99" step="0.01" value={revenueForm.amount} onChange={(e) => setRevenueForm((p) => ({ ...p, amount: e.target.value }))} required />
                </Field>
                <Field label="Date" error={revenueAction.fieldErrors.date}>
                  <input type="date" min="1900-01-01" max={today()} value={revenueForm.date} onChange={(e) => setRevenueForm((p) => ({ ...p, date: e.target.value }))} required />
                </Field>
              </div>
              <button type="submit" className="btn-primary-sm" disabled={revenueAction.busy !== null}>
                {revenueAction.busy !== null ? 'Saving…' : 'Record Revenue'}
              </button>
            </form>
          </div>

          <ListStatus list={revenues} empty="No revenue recorded yet." />
          {revenues.items.length > 0 && (
            <table className="data-table">
              <thead><tr><th>Source</th><th>Amount</th><th>Date</th><th></th></tr></thead>
              <tbody>
                {revenues.items.map((r) => (
                  <tr key={r.id}>
                    <td>{r.source}</td>
                    <td>₦{Number(r.amount).toLocaleString()}</td>
                    <td>{r.date}</td>
                    <td><ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === `revenue-${r.id}`} onConfirm={() => handleDelete(`revenue-${r.id}`, () => deleteRevenue(r.id), revenues)}>Delete</ConfirmButton></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </>
      )}
    </AppLayout>
  );
}
