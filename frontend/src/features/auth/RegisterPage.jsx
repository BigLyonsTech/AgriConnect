import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from './AuthContext';
import { extractErrorMessage, extractFieldErrors } from '../../utils/errors';
import { FarmScene, LogoMark } from '../../components/FarmArt';
import ThemeToggle from '../../components/ThemeToggle';
import '../../styles/auth.css';

export default function RegisterPage() {
  const { register } = useAuth();
  const navigate = useNavigate();

  const [form, setForm] = useState({
    organizationName: '',
    fullName: '',
    email: '',
    password: '',
    role: 'OWNER',
  });
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [submitting, setSubmitting] = useState(false);

  const handleChange = (event) => {
    setForm((prev) => ({ ...prev, [event.target.name]: event.target.value }));
  };

  const handleSubmit = async (event) => {
    event.preventDefault();
    setError('');
    setFieldErrors({});
    setSubmitting(true);
    try {
      await register(form);
      navigate('/dashboard', { replace: true });
    } catch (err) {
      const invalid = extractFieldErrors(err);
      setFieldErrors(invalid);
      setError(Object.keys(invalid).length > 0
        ? 'Please check the highlighted fields.'
        : extractErrorMessage(err, 'Could not create your account.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <FarmScene />
      <ThemeToggle className="theme-toggle-floating" />
      <div className="auth-card">
        <Link to="/" className="auth-logo">
          <LogoMark /> AgriConnect
        </Link>
        <h1>Create your account</h1>
        <p className="auth-subtitle">
          Register a farm or cooperative to sell produce, or a buyer account to purchase from the marketplace.
        </p>

        {error && <div className="auth-error" role="alert">{error}</div>}

        <form onSubmit={handleSubmit}>
          <fieldset className="auth-role-group">
            <legend>I want to join as…</legend>
            <label className={`auth-role-option ${form.role === 'OWNER' ? 'selected' : ''}`}>
              <input
                type="radio"
                name="role"
                value="OWNER"
                checked={form.role === 'OWNER'}
                onChange={handleChange}
              />
              <span>
                <strong>Farmer / Cooperative</strong>
                <small>Manage farms, crops, inventory, and sell produce.</small>
              </span>
            </label>
            <label className={`auth-role-option ${form.role === 'BUYER' ? 'selected' : ''}`}>
              <input
                type="radio"
                name="role"
                value="BUYER"
                checked={form.role === 'BUYER'}
                onChange={handleChange}
              />
              <span>
                <strong>Buyer / Market trader</strong>
                <small>Browse the marketplace and purchase produce.</small>
              </span>
            </label>
          </fieldset>

          <label htmlFor="organizationName">Organization name</label>
          <input
            id="organizationName"
            name="organizationName"
            type="text"
            required
            maxLength={255}
            aria-invalid={Boolean(fieldErrors.organizationName)}
            value={form.organizationName}
            onChange={handleChange}
            placeholder="Sunrise Cooperative"
          />

          {fieldErrors.organizationName && <span className="field-error">{fieldErrors.organizationName}</span>}

          <label htmlFor="fullName">Your full name</label>
          <input
            id="fullName"
            name="fullName"
            type="text"
            required
            maxLength={255}
            aria-invalid={Boolean(fieldErrors.fullName)}
            value={form.fullName}
            onChange={handleChange}
            placeholder="Kwame Mensah"
          />

          {fieldErrors.fullName && <span className="field-error">{fieldErrors.fullName}</span>}

          <label htmlFor="email">Email</label>
          <input
            id="email"
            name="email"
            type="email"
            autoComplete="email"
            required
            maxLength={255}
            aria-invalid={Boolean(fieldErrors.email)}
            value={form.email}
            onChange={handleChange}
          />

          {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}

          <label htmlFor="password">Password</label>
          <input
            id="password"
            name="password"
            type="password"
            autoComplete="new-password"
            required
            minLength={8}
            maxLength={72}
            aria-invalid={Boolean(fieldErrors.password)}
            value={form.password}
            onChange={handleChange}
          />
          <span className="auth-hint">At least 8 characters.</span>
          {fieldErrors.password && <span className="field-error">{fieldErrors.password}</span>}

          <button type="submit" className="auth-submit" disabled={submitting}>
            {submitting ? 'Creating account…' : 'Create Account'}
          </button>
        </form>

        <p className="auth-switch">
          Already have an account? <Link to="/login">Log in</Link>
        </p>
      </div>
    </div>
  );
}
