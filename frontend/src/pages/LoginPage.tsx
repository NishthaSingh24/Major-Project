import { FormEvent, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { ApiError } from '../api/client';
import { useAuth } from '../auth/AuthContext';

export function LoginPage() {
  const { login, register } = useAuth();
  const navigate = useNavigate();

  const [mode, setMode] = useState<'login' | 'register'>('login');
  const [email, setEmail] = useState('');
  const [fullName, setFullName] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function handleSubmit(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      if (mode === 'login') {
        await login(email, password);
      } else {
        await register(email, fullName, password);
      }
      navigate('/');
    } catch (err) {
      if (err instanceof ApiError) {
        const details = err.validationErrors
          ? Object.values(err.validationErrors).join(', ')
          : '';
        setError(details ? `${err.message}: ${details}` : err.message);
      } else {
        setError('Unable to reach server.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="container" style={{ maxWidth: 440, marginTop: '4rem' }}>
      <div className="card">
        <h1 style={{ marginTop: 0 }}>
          {mode === 'login' ? 'Sign in to IncidentIQ' : 'Employee Registration'}
        </h1>
        <p className="muted">
          Enterprise Incident Management &amp; Intelligent Resolution Platform
        </p>

        {error && <div className="alert alert-error" role="alert">{error}</div>}

        <form onSubmit={handleSubmit}>
          <label>
            Email
            <input
              type="email"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="employee@incident.local"
            />
          </label>

          {mode === 'register' && (
            <label>
              Full Name
              <input
                type="text"
                required
                minLength={2}
                value={fullName}
                onChange={(e) => setFullName(e.target.value)}
                placeholder="Jane Doe"
              />
            </label>
          )}

          <label>
            Password
            <input
              type="password"
              required
              minLength={mode === 'register' ? 8 : 1}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter password"
            />
          </label>

          <button type="submit" className="btn" disabled={submitting} style={{ width: '100%' }}>
            {submitting ? 'Please wait...' : mode === 'login' ? 'Sign in' : 'Create Employee Account'}
          </button>
        </form>

        <div style={{ marginTop: '1.1rem', textAlign: 'center' }}>
          {mode === 'login' ? (
            <>
              <div className="muted" style={{ marginBottom: '0.5rem' }}>
                Quick-fill demo email (dev profile):
              </div>
              <div className="row" style={{ justifyContent: 'center', marginBottom: '0.9rem' }}>
                <button type="button" className="btn-pill" onClick={() => setEmail('employee@incident.local')}>Employee</button>
                <button type="button" className="btn-pill" onClick={() => setEmail('agent@incident.local')}>Support Agent</button>
                <button type="button" className="btn-pill" onClick={() => setEmail('admin@incident.local')}>Admin</button>
                <button type="button" className="btn-pill" onClick={() => setEmail('management@incident.local')}>Management</button>
              </div>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => { setMode('register'); setError(null); }}
              >
                New employee? Register
              </button>
            </>
          ) : (
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => { setMode('login'); setError(null); }}
            >
              Back to Sign in
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
