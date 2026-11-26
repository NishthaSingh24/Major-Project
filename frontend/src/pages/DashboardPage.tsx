import { FormEvent, useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError, apiRequest } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import type {
  AiHealth,
  Incident,
  IncidentPriority,
  IncidentSeverity,
  IncidentStatus,
  PageResponse,
  SimilarSearchResponse,
  SlaPolicy,
} from '../types/api';

export function DashboardPage() {
  const { user } = useAuth();
  const [incidents, setIncidents] = useState<Incident[]>([]);
  const [totalElements, setTotalElements] = useState(0);
  const [page, setPage] = useState(0);
  const [totalPages, setTotalPages] = useState(1);

  const [statusFilter, setStatusFilter] = useState('');
  const [priorityFilter, setPriorityFilter] = useState('');
  const [searchFilter, setSearchFilter] = useState('');

  const [title, setTitle] = useState('');
  const [description, setDescription] = useState('');
  const [affectedService, setAffectedService] = useState('');
  const [priority, setPriority] = useState<IncidentPriority>('P3');
  const [severity, setSeverity] = useState<IncidentSeverity>('MEDIUM');

  const [simQuery, setSimQuery] = useState('');
  const [simResults, setSimResults] = useState<SimilarSearchResponse | null>(null);
  const [aiHealth, setAiHealth] = useState<AiHealth | null>(null);
  const [policies, setPolicies] = useState<SlaPolicy[]>([]);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  async function loadIncidents(targetPage = page) {
    setLoading(true);
    setError(null);
    try {
      const params = new URLSearchParams({ page: String(targetPage), size: '10' });
      if (statusFilter) params.set('status', statusFilter);
      if (priorityFilter) params.set('priority', priorityFilter);
      if (searchFilter.trim()) params.set('search', searchFilter.trim());
      const res = await apiRequest<PageResponse<Incident>>(`/api/incidents?${params.toString()}`);
      setIncidents(res.items);
      setTotalElements(res.totalElements);
      setTotalPages(Math.max(1, res.totalPages));
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load incidents');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    loadIncidents(page);
  }, [page, statusFilter, priorityFilter]);

  useEffect(() => {
    if (!user) return;
    if (user.role !== 'EMPLOYEE') {
      apiRequest<AiHealth>('/api/ai/health').then(setAiHealth).catch(() => {});
    }
    if (user.role === 'MANAGEMENT' || user.role === 'ADMIN') {
      apiRequest<SlaPolicy[]>('/api/sla/policies').then(setPolicies).catch(() => {});
    }
  }, [user]);

  async function handleCreate(e: FormEvent) {
    e.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await apiRequest<Incident>('/api/incidents', {
        method: 'POST',
        body: JSON.stringify({
          title,
          description,
          affectedService: affectedService || null,
          priority,
          severity,
        }),
      });
      setTitle('');
      setDescription('');
      setAffectedService('');
      setPage(0);
      await loadIncidents(0);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to create incident');
    } finally {
      setSubmitting(false);
    }
  }

  async function handleSemanticSearch(e: FormEvent) {
    e.preventDefault();
    if (!simQuery.trim()) return;
    try {
      const res = await apiRequest<SimilarSearchResponse>(
        `/api/incidents/similar?query=${encodeURIComponent(simQuery.trim())}&threshold=0.40`
      );
      setSimResults(res);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Semantic search failed');
    }
  }

  const openCount = incidents.filter((i) => i.status !== 'RESOLVED' && i.status !== 'CLOSED').length;
  const escalatedCount = incidents.filter((i) => i.status === 'ESCALATED').length;
  const resolvedCount = incidents.filter((i) => i.status === 'RESOLVED' || i.status === 'CLOSED').length;

  return (
    <div>
      {error && <div className="alert alert-error" role="alert">{error}</div>}

      {aiHealth && (
        <div className={`alert ${aiHealth.ollamaAvailable ? 'alert-info' : 'alert-warn'}`}>
          <strong>AI Status ({aiHealth.chatModel}):</strong> {aiHealth.message}
        </div>
      )}

      <div className="grid-4" style={{ marginBottom: '1rem' }}>
        <div className="card stat-card" style={{ marginBottom: 0 }}>
          <div className="muted">Total Matching</div>
          <div className="stat-value">{totalElements}</div>
        </div>
        <div className="card stat-card" style={{ marginBottom: 0, borderLeftColor: '#0284c7' }}>
          <div className="muted">Open (Current Page)</div>
          <div className="stat-value">{openCount}</div>
        </div>
        <div className="card stat-card" style={{ marginBottom: 0, borderLeftColor: '#d97706' }}>
          <div className="muted">Escalated (Current Page)</div>
          <div className="stat-value">{escalatedCount}</div>
        </div>
        <div className="card stat-card" style={{ marginBottom: 0, borderLeftColor: '#16a34a' }}>
          <div className="muted">Resolved/Closed (Page)</div>
          <div className="stat-value">{resolvedCount}</div>
        </div>
      </div>

      {user?.role === 'MANAGEMENT' && policies.length > 0 && (
        <div className="card">
          <h2 style={{ marginTop: 0 }}>SLA Policy Targets (Read-Only)</h2>
          <div className="row">
            {policies.map((p) => (
              <span key={p.id} className={`badge badge-${p.priority}`}>
                {p.priority}: {p.responseMinutes}m resp / {p.resolutionMinutes}m res
              </span>
            ))}
          </div>
        </div>
      )}

      {user?.role === 'EMPLOYEE' && (
        <div className="card">
          <h2 style={{ marginTop: 0 }}>Report a New Incident</h2>
          <form onSubmit={handleCreate}>
            <div className="grid-2">
              <label>
                Title
                <input
                  type="text"
                  required
                  minLength={3}
                  value={title}
                  onChange={(e) => setTitle(e.target.value)}
                  placeholder="e.g., Payment API returning HTTP 500"
                />
              </label>
              <label>
                Affected Service (optional)
                <input
                  type="text"
                  value={affectedService}
                  onChange={(e) => setAffectedService(e.target.value)}
                  placeholder="e.g., payment-api"
                />
              </label>
            </div>
            <label>
              Description
              <textarea
                required
                minLength={5}
                rows={3}
                value={description}
                onChange={(e) => setDescription(e.target.value)}
                placeholder="Describe what happened, when it started, and impact..."
              />
            </label>
            <div className="grid-2">
              <label>
                Priority
                <select value={priority} onChange={(e) => setPriority(e.target.value as IncidentPriority)}>
                  <option value="P1">P1 (Critical)</option>
                  <option value="P2">P2 (High)</option>
                  <option value="P3">P3 (Medium)</option>
                  <option value="P4">P4 (Low)</option>
                </select>
              </label>
              <label>
                Severity
                <select value={severity} onChange={(e) => setSeverity(e.target.value as IncidentSeverity)}>
                  <option value="CRITICAL">CRITICAL</option>
                  <option value="HIGH">HIGH</option>
                  <option value="MEDIUM">MEDIUM</option>
                  <option value="LOW">LOW</option>
                </select>
              </label>
            </div>
            <button type="submit" className="btn" disabled={submitting}>
              {submitting ? 'Submitting...' : 'Submit Incident'}
            </button>
          </form>
        </div>
      )}

      {(user?.role === 'SUPPORT_AGENT' || user?.role === 'ADMIN') && (
        <div className="card">
          <h2 style={{ marginTop: 0 }}>Semantic Similar-Incident Search</h2>
          <form onSubmit={handleSemanticSearch} className="row">
            <input
              type="text"
              style={{ flex: 1, marginTop: 0 }}
              value={simQuery}
              onChange={(e) => setSimQuery(e.target.value)}
              placeholder="Search by meaning, e.g. checkout fails with internal server error after release"
            />
            <button type="submit" className="btn">Search</button>
          </form>
          {simResults && (
            <div style={{ marginTop: '0.75rem' }}>
              <p className="muted">{simResults.message}</p>
              {simResults.results.map((r) => (
                <div key={r.incidentId} style={{ padding: '0.4rem 0', borderBottom: '1px solid var(--border)' }}>
                  <Link to={`/incidents/${r.incidentId}`}>
                    <strong>{r.referenceCode}</strong> — {r.title}
                  </Link>{' '}
                  <span className="badge">Score: {r.similarityScore.toFixed(2)}</span>
                  <div className="muted">{r.matchReason}</div>
                </div>
              ))}
            </div>
          )}
        </div>
      )}

      <div className="card">
        <div className="row" style={{ justifyContent: 'space-between', marginBottom: '0.75rem' }}>
          <h2 style={{ margin: 0 }}>
            {user?.role === 'EMPLOYEE' ? 'My Incidents' : 'Incident Queue'} ({totalElements})
          </h2>
          <div className="row">
            <select
              aria-label="Filter by status"
              style={{ width: 'auto', marginTop: 0 }}
              value={statusFilter}
              onChange={(e) => { setPage(0); setStatusFilter(e.target.value as IncidentStatus | ''); }}
            >
              <option value="">All Statuses</option>
              <option value="NEW">NEW</option>
              <option value="ASSIGNED">ASSIGNED</option>
              <option value="IN_PROGRESS">IN_PROGRESS</option>
              <option value="ESCALATED">ESCALATED</option>
              <option value="RESOLVED">RESOLVED</option>
              <option value="CLOSED">CLOSED</option>
            </select>
            <select
              aria-label="Filter by priority"
              style={{ width: 'auto', marginTop: 0 }}
              value={priorityFilter}
              onChange={(e) => { setPage(0); setPriorityFilter(e.target.value); }}
            >
              <option value="">All Priorities</option>
              <option value="P1">P1</option>
              <option value="P2">P2</option>
              <option value="P3">P3</option>
              <option value="P4">P4</option>
            </select>
            <input
              type="text"
              aria-label="Keyword search"
              style={{ width: 180, marginTop: 0 }}
              value={searchFilter}
              onChange={(e) => setSearchFilter(e.target.value)}
              placeholder="Search keyword..."
            />
            <button type="button" className="btn btn-secondary" onClick={() => loadIncidents(0)}>
              Filter
            </button>
          </div>
        </div>

        {loading ? (
          <p className="muted">Loading incidents...</p>
        ) : incidents.length === 0 ? (
          <p className="muted">No incidents match the current filters.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Ref</th>
                  <th>Title</th>
                  <th>Status</th>
                  <th>Priority</th>
                  <th>Assigned</th>
                  <th>Created</th>
                </tr>
              </thead>
              <tbody>
                {incidents.map((inc) => (
                  <tr key={inc.id}>
                    <td><Link to={`/incidents/${inc.id}`}><strong>{inc.referenceCode}</strong></Link></td>
                    <td><Link to={`/incidents/${inc.id}`}>{inc.title}</Link></td>
                    <td><span className={`badge badge-${inc.status}`}>{inc.status}</span></td>
                    <td><span className={`badge badge-${inc.priority}`}>{inc.priority}</span></td>
                    <td className="muted">{inc.assignedAgentName || inc.assignedTeamName || 'Unassigned'}</td>
                    <td className="muted">{new Date(inc.createdAt).toLocaleString()}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}

        <div className="row" style={{ justifyContent: 'flex-end', marginTop: '0.75rem' }}>
          <button type="button" className="btn btn-secondary" disabled={page <= 0} onClick={() => setPage((p) => p - 1)}>
            Previous
          </button>
          <span className="muted">Page {page + 1} of {totalPages}</span>
          <button type="button" className="btn btn-secondary" disabled={page + 1 >= totalPages} onClick={() => setPage((p) => p + 1)}>
            Next
          </button>
        </div>
      </div>
    </div>
  );
}
