import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import Field from '../components/Field';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { listFarms } from '../api/farmApi';
import { createInventoryItem, deleteInventoryItem, listInventory } from '../api/inventoryApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';

const EMPTY_FORM = { farmId: '', itemName: '', category: '', quantityKg: '' };
const loadFarms = () => listFarms();
const loadItems = () => listInventory();

export default function InventoryPage() {
  const farms = useList(loadFarms);
  const items = useList(loadItems);
  const [form, setForm] = useState(EMPTY_FORM);
  const create = useAction();
  const rowAction = useAction();

  const handleChange = (e) => setForm((prev) => ({ ...prev, [e.target.name]: e.target.value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    const payload = { ...form, farmId: Number(form.farmId), quantityKg: Number(form.quantityKg) };
    if (await create.run(() => createInventoryItem(payload))) {
      setForm(EMPTY_FORM);
      items.reload();
    }
  };

  const handleDelete = async (id) => {
    if (await rowAction.run(() => deleteInventoryItem(id), { key: id })) items.reload();
  };

  return (
    <AppLayout>
      <div className="page-header"><h1>Inventory</h1></div>

      <div className="form-card">
        <h3>Add inventory item</h3>
        <ActionMessage action={create} />
        <ListStatus list={farms} empty="Add a farm first before recording inventory." />
        {farms.items.length > 0 && (
          <form onSubmit={handleSubmit}>
            <div className="form-grid">
              <Field label="Farm" error={create.fieldErrors.farmId}>
                <select name="farmId" value={form.farmId} onChange={handleChange} required>
                  <option value="">Select a farm</option>
                  {farms.items.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                </select>
              </Field>
              <Field label="Item name" error={create.fieldErrors.itemName}>
                <input maxLength={255} name="itemName" value={form.itemName} onChange={handleChange} required placeholder="Tomatoes" />
              </Field>
              <Field label="Category" error={create.fieldErrors.category}>
                <input maxLength={255} name="category" value={form.category} onChange={handleChange} required placeholder="Produce" />
              </Field>
              <Field label="Quantity (kg)" error={create.fieldErrors.quantityKg}>
                <input name="quantityKg" type="number" min="0" max="100000000" step="0.01" value={form.quantityKg} onChange={handleChange} required />
              </Field>
            </div>
            <button type="submit" className="btn-primary-sm" disabled={create.busy !== null}>
              {create.busy !== null ? 'Adding…' : 'Add Item'}
            </button>
          </form>
        )}
      </div>

      <ActionMessage action={rowAction} />
      <ListStatus list={items} empty="No inventory recorded yet." />
      {items.items.length > 0 && (
        <table className="data-table">
          <thead><tr><th>Item</th><th>Category</th><th>Quantity (kg)</th><th></th></tr></thead>
          <tbody>
            {items.items.map((item) => (
              <tr key={item.id}>
                <td>{item.itemName}</td>
                <td>{item.category}</td>
                <td>{item.quantityKg}</td>
                <td><ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === item.id} onConfirm={() => handleDelete(item.id)}>Delete</ConfirmButton></td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </AppLayout>
  );
}
