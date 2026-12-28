import { useState } from 'react';
import AppLayout from '../components/AppLayout';
import ConfirmButton from '../components/ConfirmButton';
import Field from '../components/Field';
import { ActionMessage, ListStatus } from '../components/Feedback';
import { createFarm, deleteFarm, listFarms, getFarmWeather } from '../api/farmApi';
import { useAction } from '../hooks/useAction';
import { useList } from '../hooks/useList';
import { extractErrorMessage } from '../utils/errors';

const EMPTY_FORM = { name: '', location: '', sizeHectares: '' };
const loadFarms = () => listFarms();

export default function FarmsPage() {
  const farms = useList(loadFarms);
  const [form, setForm] = useState(EMPTY_FORM);
  const create = useAction();
  const rowAction = useAction();
  const [weatherByFarm, setWeatherByFarm] = useState({});

  const handleChange = (e) => setForm((prev) => ({ ...prev, [e.target.name]: e.target.value }));

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (await create.run(() => createFarm({ ...form, sizeHectares: Number(form.sizeHectares) }))) {
      setForm(EMPTY_FORM);
      farms.reload();
    }
  };

  const handleDelete = async (id) => {
    if (await rowAction.run(() => deleteFarm(id), { key: id })) farms.reload();
  };

  const handleCheckWeather = async (farm) => {
    const show = (weather) => setWeatherByFarm((prev) => ({ ...prev, [farm.id]: weather }));
    show({ loading: true });
    try {
      show(await getFarmWeather(farm.id));
    } catch (err) {
      show({ error: extractErrorMessage(err, 'Weather lookup failed.') });
    }
  };

  const renderWeather = (farm) => {
    const weather = weatherByFarm[farm.id];
    if (weather?.temperatureCelsius !== undefined) {
      return <span>🌤️ {weather.temperatureCelsius}°C, {weather.description}</span>;
    }
    return (
      <>
        {weather?.error && <div className="field-error">{weather.error}</div>}
        <button className="btn-success-sm" disabled={weather?.loading} onClick={() => handleCheckWeather(farm)}>
          {weather?.loading ? 'Checking…' : weather?.error ? 'Try again' : 'Check weather'}
        </button>
      </>
    );
  };

  return (
    <AppLayout>
      <div className="page-header">
        <h1>Farms</h1>
      </div>

      <div className="form-card">
        <h3>Add a farm</h3>
        <ActionMessage action={create} />
        <form onSubmit={handleSubmit}>
          <div className="form-grid">
            <Field label="Name" error={create.fieldErrors.name}>
              <input name="name" value={form.name} onChange={handleChange} required maxLength={255} placeholder="Green Valley Farm" />
            </Field>
            <Field label="Location (city)" error={create.fieldErrors.location}>
              <input name="location" value={form.location} onChange={handleChange} required maxLength={255} placeholder="Lagos" />
            </Field>
            <Field label="Size (hectares)" error={create.fieldErrors.sizeHectares}>
              <input name="sizeHectares" type="number" min="0.01" max="1000000" step="0.01" value={form.sizeHectares} onChange={handleChange} required />
            </Field>
          </div>
          <button type="submit" className="btn-primary-sm" disabled={create.busy !== null}>
            {create.busy !== null ? 'Adding…' : 'Add Farm'}
          </button>
        </form>
      </div>

      <ActionMessage action={rowAction} />
      <ListStatus list={farms} empty="No farms yet — add your first one above." />
      {farms.items.length > 0 && (
        <table className="data-table">
          <thead>
            <tr>
              <th>Name</th>
              <th>Location</th>
              <th>Size (ha)</th>
              <th>Weather</th>
              <th></th>
            </tr>
          </thead>
          <tbody>
            {farms.items.map((farm) => (
              <tr key={farm.id}>
                <td>{farm.name}</td>
                <td>{farm.location}</td>
                <td>{farm.sizeHectares}</td>
                <td>{renderWeather(farm)}</td>
                <td>
                  <ConfirmButton disabled={rowAction.busy !== null} busy={rowAction.busy === farm.id} onConfirm={() => handleDelete(farm.id)}>
                    Delete
                  </ConfirmButton>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </AppLayout>
  );
}
