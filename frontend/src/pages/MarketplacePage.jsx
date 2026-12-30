import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import { FarmArt, artKind } from '../components/FarmArt';
import Field from '../components/Field';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { useAuth } from '../features/auth/AuthContext';
import { listFarms } from '../api/farmApi';
import { browseListings, closeListing, createListing, myListings, placeOrder } from '../api/marketplaceApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';
import { CAN_SELL } from '../utils/roles';

const EMPTY_LISTING = { farmId: '', produceName: '', description: '', pricePerUnit: '', unit: 'kg', quantityAvailable: '' };
const loadFarms = () => listFarms();

export default function MarketplacePage() {
  const { user } = useAuth();
  const canSell = CAN_SELL.includes(user?.role);
  const [tab, setTab] = useState('browse');
  const farms = useList(loadFarms, canSell);
  const active = useList(browseListings);
  const mine = useList(myListings, canSell);
  const create = useAction();
  const rowAction = useAction();

  const [listingForm, setListingForm] = useState(EMPTY_LISTING);
  const [orderQuantities, setOrderQuantities] = useState({});

  const handleCreateListing = async (e) => {
    e.preventDefault();
    const payload = {
      ...listingForm,
      farmId: listingForm.farmId ? Number(listingForm.farmId) : null,
      pricePerUnit: Number(listingForm.pricePerUnit),
      quantityAvailable: Number(listingForm.quantityAvailable),
    };
    if (await create.run(() => createListing(payload), { success: 'Listing created.' })) {
      setListingForm(EMPTY_LISTING);
      mine.reload();
      active.reload();
    }
  };

  const handleClose = async (id) => {
    if (await rowAction.run(() => closeListing(id), { key: id })) {
      mine.reload();
      active.reload();
    }
  };

  const handlePlaceOrder = async (e, listing) => {
    e.preventDefault();
    const quantity = Number(orderQuantities[listing.id]);
    const ordered = await rowAction.run(() => placeOrder({ listingId: listing.id, quantity }), {
      key: listing.id,
      success: `Order placed for ${quantity} ${listing.unit} of ${listing.produceName}. Check the Orders tab to pay.`,
    });
    if (ordered) setOrderQuantities((p) => ({ ...p, [listing.id]: '' }));
    // Also after a failure: the stock may have changed since the page loaded.
    active.reload();
  };

  return (
    <AppLayout>
      <div className="page-header"><h1>Marketplace</h1></div>
      <ActionMessage action={rowAction} />

      <div style={{ display: 'flex', gap: 8, marginBottom: 20 }}>
        <button className={'btn-primary-sm' + (tab !== 'browse' ? ' btn-outline-sm' : '')} onClick={() => setTab('browse')}>
          Browse
        </button>
        {canSell && (
          <button className={'btn-primary-sm' + (tab !== 'mine' ? ' btn-outline-sm' : '')} onClick={() => setTab('mine')}>
            My Listings
          </button>
        )}
      </div>

      {tab === 'browse' && (
        <>
          <ListStatus list={active} empty="No active listings right now." />
          {active.items.length > 0 && (
          <table className="data-table">
            <thead><tr><th>Item</th><th>Price</th><th>Available</th><th>Order</th></tr></thead>
            <tbody>
              {active.items.map((listing) => (
                <tr key={listing.id}>
                  <td>
                    <div className="with-art">
                      <FarmArt kind={artKind(listing.produceName)} />
                      <div>
                        <strong>{listing.produceName}</strong>
                        {listing.description && <div style={{ fontSize: 12, color: 'var(--subtle)' }}>{listing.description}</div>}
                      </div>
                    </div>
                  </td>
                  <td>₦{Number(listing.pricePerUnit).toLocaleString()} / {listing.unit}</td>
                  <td>{listing.quantityAvailable} {listing.unit}</td>
                  <td>
                    {user?.role === 'BUYER' ? (
                      <form style={{ display: 'flex', gap: 6 }} onSubmit={(e) => handlePlaceOrder(e, listing)}>
                        <input
                          type="number"
                          min="0.01"
                          max={listing.quantityAvailable}
                          step="0.01"
                          required
                          aria-label={`Quantity of ${listing.produceName} in ${listing.unit}`}
                          placeholder="Qty"
                          style={{ width: 70, padding: '6px 8px', border: '1px solid var(--line)', borderRadius: 6, background: 'var(--surface)', color: 'var(--text)' }}
                          value={orderQuantities[listing.id] || ''}
                          onChange={(e) => setOrderQuantities((p) => ({ ...p, [listing.id]: e.target.value }))}
                        />
                        <button type="submit" className="btn-primary-sm" disabled={rowAction.busy !== null}>
                          {rowAction.busy === listing.id ? 'Ordering…' : 'Order'}
                        </button>
                      </form>
                    ) : (
                      <span style={{ fontSize: 12, color: 'var(--subtle)' }}>Only BUYER accounts can order</span>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          )}
        </>
      )}

      {tab === 'mine' && canSell && (
        <>
          <div className="form-card">
            <h3>Create a listing</h3>
            <ActionMessage action={create} />
            <form onSubmit={handleCreateListing}>
              <div className="form-grid">
                <Field label="Farm (optional)" error={create.fieldErrors.farmId}>
                  <select value={listingForm.farmId} onChange={(e) => setListingForm((p) => ({ ...p, farmId: e.target.value }))}>
                    <option value="">None</option>
                    {farms.items.map((f) => <option key={f.id} value={f.id}>{f.name}</option>)}
                  </select>
                </Field>
                <Field label="Produce or animal" error={create.fieldErrors.produceName}>
                  <input maxLength={255} value={listingForm.produceName} onChange={(e) => setListingForm((p) => ({ ...p, produceName: e.target.value }))} required placeholder="Tomatoes, live goats" />
                </Field>
                <Field label="Price per unit (₦)" error={create.fieldErrors.pricePerUnit}>
                  <input type="number" min="0.01" max="9999999999.99" step="0.01" value={listingForm.pricePerUnit} onChange={(e) => setListingForm((p) => ({ ...p, pricePerUnit: e.target.value }))} required />
                </Field>
                <Field label="Unit" error={create.fieldErrors.unit}>
                  <input maxLength={255} value={listingForm.unit} onChange={(e) => setListingForm((p) => ({ ...p, unit: e.target.value }))} required placeholder="kg, or head for animals" />
                </Field>
                <Field label="Quantity available" error={create.fieldErrors.quantityAvailable}>
                  <input type="number" min="0.01" max="9999999999.99" step="0.01" value={listingForm.quantityAvailable} onChange={(e) => setListingForm((p) => ({ ...p, quantityAvailable: e.target.value }))} required />
                </Field>
                <Field label="Description" error={create.fieldErrors.description}>
                  <input maxLength={255} value={listingForm.description} onChange={(e) => setListingForm((p) => ({ ...p, description: e.target.value }))} placeholder="Optional" />
                </Field>
              </div>
              <button type="submit" className="btn-primary-sm" disabled={create.busy !== null}>
                {create.busy !== null ? 'Creating…' : 'Create Listing'}
              </button>
            </form>
          </div>

          <ListStatus list={mine} empty="You haven't listed anything yet." />
          {mine.items.length > 0 && (
            <table className="data-table">
              <thead><tr><th>Item</th><th>Price</th><th>Available</th><th>Status</th><th></th></tr></thead>
              <tbody>
                {mine.items.map((listing) => (
                  <tr key={listing.id}>
                    <td><div className="with-art"><FarmArt kind={artKind(listing.produceName)} />{listing.produceName}</div></td>
                    <td>₦{Number(listing.pricePerUnit).toLocaleString()} / {listing.unit}</td>
                    <td>{listing.quantityAvailable} {listing.unit}</td>
                    <td><span className={`badge badge-${listing.status.toLowerCase()}`}>{listing.status}</span></td>
                    <td>
                      {listing.status === 'ACTIVE' && (
                        <ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === listing.id} onConfirm={() => handleClose(listing.id)}>Close</ConfirmButton>
                      )}
                    </td>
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
