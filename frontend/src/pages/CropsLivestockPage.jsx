import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import { FarmArt, artKind } from '../components/FarmArt';
import Field from '../components/Field';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { listFarms, listCrops, createCrop, deleteCrop, listLivestock, createLivestock, deleteLivestock } from '../api/farmApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';

const CROP_STATUSES = ['PLANTED', 'GROWING', 'HARVESTED', 'FAILED'];

const EMPTY_CROP = { farmId: '', cropName: '', plantingDate: '', expectedHarvestDate: '', status: 'PLANTED' };
const EMPTY_STOCK = { farmId: '', species: '', breed: '', quantity: '', healthNotes: '' };
const loadFarms = () => listFarms();
const loadCrops = () => listCrops();
const loadLivestock = () => listLivestock();

export default function CropsLivestockPage() {
  const farms = useList(loadFarms);
  const crops = useList(loadCrops);
  const livestock = useList(loadLivestock);
  const [cropForm, setCropForm] = useState(EMPTY_CROP);
  const [stockForm, setStockForm] = useState(EMPTY_STOCK);
  const cropAction = useAction();
  const stockAction = useAction();
  const rowAction = useAction();

  const handleCropSubmit = async (e) => {
    e.preventDefault();
    if (await cropAction.run(() => createCrop({ ...cropForm, farmId: Number(cropForm.farmId) }))) {
      setCropForm(EMPTY_CROP);
      crops.reload();
    }
  };

  const handleStockSubmit = async (e) => {
    e.preventDefault();
    const payload = { ...stockForm, farmId: Number(stockForm.farmId), quantity: Number(stockForm.quantity) };
    if (await stockAction.run(() => createLivestock(payload))) {
      setStockForm(EMPTY_STOCK);
      livestock.reload();
    }
  };

  const handleDelete = async (key, request, list) => {
    if (await rowAction.run(request, { key })) list.reload();
  };

  return (
    <AppLayout>
      <div className="page-header"><h1>Crops &amp; Livestock</h1></div>
      <ActionMessage action={rowAction} />

      <ListStatus list={farms} empty="Add a farm first (see the Farms tab) before recording crops or livestock." />
      {farms.items.length > 0 && (
        <>
          <div className="form-card">
            <h3>Add a crop</h3>
            <ActionMessage action={cropAction} />
            <form onSubmit={handleCropSubmit}>
              <div className="form-grid">
                <Field label="Farm" error={cropAction.fieldErrors.farmId}>
                  <select value={cropForm.farmId} onChange={(e) => setCropForm((p) => ({ ...p, farmId: e.target.value }))} required>
                    <option value="">Select a farm</option>
                    {farms.items.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                  </select>
                </Field>
                <Field label="Crop name" error={cropAction.fieldErrors.cropName}>
                  <input maxLength={255} value={cropForm.cropName} onChange={(e) => setCropForm((p) => ({ ...p, cropName: e.target.value }))} required placeholder="Maize" />
                </Field>
                <Field label="Planting date" error={cropAction.fieldErrors.plantingDate}>
                  <input type="date" value={cropForm.plantingDate} onChange={(e) => setCropForm((p) => ({ ...p, plantingDate: e.target.value }))} />
                </Field>
                <Field label="Expected harvest" error={cropAction.fieldErrors.expectedHarvestDate}>
                  <input type="date" min={cropForm.plantingDate || undefined} value={cropForm.expectedHarvestDate} onChange={(e) => setCropForm((p) => ({ ...p, expectedHarvestDate: e.target.value }))} />
                </Field>
                <Field label="Status" error={cropAction.fieldErrors.status}>
                  <select value={cropForm.status} onChange={(e) => setCropForm((p) => ({ ...p, status: e.target.value }))}>
                    {CROP_STATUSES.map((s) => <option key={s} value={s}>{s}</option>)}
                  </select>
                </Field>
              </div>
              <button type="submit" className="btn-primary-sm" disabled={cropAction.busy !== null}>
                {cropAction.busy !== null ? 'Adding…' : 'Add Crop'}
              </button>
            </form>
          </div>

          <ListStatus list={crops} empty="No crops recorded yet." />
          {crops.items.length > 0 && (
            <table className="data-table" style={{ marginBottom: 32 }}>
              <thead><tr><th>Crop</th><th>Farm</th><th>Planted</th><th>Expected Harvest</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {crops.items.map((c) => (
                  <tr key={c.id}>
                    <td><div className="with-art"><FarmArt kind={artKind(c.cropName)} />{c.cropName}</div></td>
                    <td>{c.farmName}</td>
                    <td>{c.plantingDate || '—'}</td>
                    <td>{c.expectedHarvestDate || '—'}</td>
                    <td><span className={`badge badge-${c.status.toLowerCase()}`}>{c.status}</span></td>
                    <td><ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === `crop-${c.id}`} onConfirm={() => handleDelete(`crop-${c.id}`, () => deleteCrop(c.id), crops)}>Delete</ConfirmButton></td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}

          <div className="form-card">
            <h3>Add livestock</h3>
            <ActionMessage action={stockAction} />
            <form onSubmit={handleStockSubmit}>
              <div className="form-grid">
                <Field label="Farm" error={stockAction.fieldErrors.farmId}>
                  <select value={stockForm.farmId} onChange={(e) => setStockForm((p) => ({ ...p, farmId: e.target.value }))} required>
                    <option value="">Select a farm</option>
                    {farms.items.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                  </select>
                </Field>
                <Field label="Species" error={stockAction.fieldErrors.species}>
                  <input maxLength={255} value={stockForm.species} onChange={(e) => setStockForm((p) => ({ ...p, species: e.target.value }))} required placeholder="Poultry" />
                </Field>
                <Field label="Breed" error={stockAction.fieldErrors.breed}>
                  <input maxLength={255} value={stockForm.breed} onChange={(e) => setStockForm((p) => ({ ...p, breed: e.target.value }))} placeholder="Broiler" />
                </Field>
                <Field label="Quantity" error={stockAction.fieldErrors.quantity}>
                  <input type="number" min="1" max="1000000" step="1" value={stockForm.quantity} onChange={(e) => setStockForm((p) => ({ ...p, quantity: e.target.value }))} required />
                </Field>
                <Field label="Health notes" error={stockAction.fieldErrors.healthNotes}>
                  <input maxLength={255} value={stockForm.healthNotes} onChange={(e) => setStockForm((p) => ({ ...p, healthNotes: e.target.value }))} placeholder="All vaccinated" />
                </Field>
              </div>
              <button type="submit" className="btn-primary-sm" disabled={stockAction.busy !== null}>
                {stockAction.busy !== null ? 'Adding…' : 'Add Livestock'}
              </button>
            </form>
          </div>

          <ListStatus list={livestock} empty="No livestock recorded yet." />
          {livestock.items.length > 0 && (
            <table className="data-table">
              <thead><tr><th>Species</th><th>Breed</th><th>Quantity</th><th>Health Notes</th><th></th></tr></thead>
              <tbody>
                {livestock.items.map((l) => (
                  <tr key={l.id}>
                    <td><div className="with-art"><FarmArt kind={artKind(l.species)} />{l.species}</div></td>
                    <td>{l.breed || '—'}</td>
                    <td>{l.quantity}</td>
                    <td>{l.healthNotes || '—'}</td>
                    <td><ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === `stock-${l.id}`} onConfirm={() => handleDelete(`stock-${l.id}`, () => deleteLivestock(l.id), livestock)}>Delete</ConfirmButton></td>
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
