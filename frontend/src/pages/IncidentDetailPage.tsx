import { FormEvent, useEffect, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError, apiRequest } from '../api/client';
import { useAuth } from '../auth/AuthContext';
import type {
  AiSuggestion,
  AuditLog,
  Incident,
  IncidentComment,
  IncidentSla,
  IncidentStatus,
  PageResponse,
  ResolutionAssistResponse,
  SimilarSearchResponse,
  TeamDto,
  UserSummary,
} from '../types/api';

export function IncidentDetailPage() {
  const { id } = useParams<{ id: string }>();
  const { user } = useAuth();
  const isStaff = user?.role === 'SUPPORT_AGENT' || user?.role === 'ADMIN';

  const [incident, setIncident] = useState<Incident | null>(null);
  const [sla, setSla] = useState<IncidentSla | null>(null);
  const [comments, setComments] = useState<IncidentComment[]>([]);
  const [history, setHistory] = useState<AuditLog[]>([]);
  const [suggestions, setSuggestions] = useState<AiSuggestion[]>([]);
  const [similar, setSimilar] = useState<SimilarSearchResponse | null>(null);
  const [rag, setRag] = useState<ResolutionAssistResponse | null>(null);
  const [agents, setAgents] = useState<UserSummary[]>([]);
  const [teams, setTeams] = useState<TeamDto[]>([]);

  const [selectedAgentId, setSelectedAgentId] = useState('');
  const [selectedTeamId, setSelectedTeamId] = useState('');
  const [targetStatus, setTargetStatus] = useState<IncidentStatus>('IN_PROGRESS');
  const [resolutionNotes, setResolutionNotes] = useState('');
  const [commentBody, setCommentBody] = useState('');
  const [internalComment, setInternalComment] = useState(false);
  const [reviewNotes, setReviewNotes] = useState('');

  const [loading, setLoading] = useState(true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);

  async function loadAll() {
    if (!id) return;
    setLoading(true);
    setError(null);
    try {
      const [inc, slaRes, cmtRes, histRes] = await Promise.all([
        apiRequest<Incident>(`/api/incidents/${id}`),
        apiRequest<IncidentSla>(`/api/incidents/${id}/sla`).catch(() => null),
        apiRequest<IncidentComment[]>(`/api/incidents/${id}/comments`),
        apiRequest<PageResponse<AuditLog>>(`/api/incidents/${id}/history?size=30`),
      ]);
      setIncident(inc);
      setSla(slaRes);
      setComments(cmtRes);
      setHistory(histRes.items);
      setResolutionNotes(inc.resolutionNotes || '');
      setSelectedAgentId(inc.assignedAgentId || '');
      setSelectedTeamId(inc.assignedTeamId || '');

      if (isStaff) {
        const [sugRes, simRes, agtRes, tmRes] = await Promise.all([
          apiRequest<AiSuggestion[]>(`/api/incidents/${id}/ai/suggestions`).catch(() => []),
          apiRequest<SimilarSearchResponse>(`/api/incidents/${id}/similar?threshold=0.40`).catch(() => null),
          apiRequest<UserSummary[]>('/api/directory/agents').catch(() => []),
          apiRequest<TeamDto[]>('/api/directory/teams').catch(() => []),
        ]);
        setSuggestions(sugRes);
        setSimilar(simRes);
        setAgents(agtRes);
        setTeams(tmRes);
      }
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load incident');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { loadAll(); }, [id]);

  async function handleAssign(e: FormEvent) {
    e.preventDefault();
    if (!id) return;
    setError(null);
    setBusy(true);
    try {
      await apiRequest(`/api/incidents/${id}/assign`, {
        method: 'POST',
        body: JSON.stringify({
          agentId: selectedAgentId || null,
          teamId: selectedTeamId || null,
          reason: 'Assigned via web UI',
        }),
      });
      setInfo('Assignment updated.');
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Assignment failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleTransition(e: FormEvent) {
    e.preventDefault();
    if (!id) return;
    setError(null);
    setBusy(true);
    try {
      await apiRequest(`/api/incidents/${id}/status`, {
        method: 'POST',
        body: JSON.stringify({ status: targetStatus, resolutionNotes }),
      });
      setInfo(`Status updated to ${targetStatus}.`);
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Transition failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleComment(e: FormEvent) {
    e.preventDefault();
    if (!id || !commentBody.trim()) return;
    setError(null);
    setBusy(true);
    try {
      await apiRequest(`/api/incidents/${id}/comments`, {
        method: 'POST',
        body: JSON.stringify({ body: commentBody, internal: isStaff && internalComment }),
      });
      setCommentBody('');
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Comment failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleRunClassify() {
    if (!id) return;
    setBusy(true);
    setError(null);
    try {
      await apiRequest(`/api/incidents/${id}/ai/classify`, { method: 'POST' });
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'AI classification failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleReviewClassification(suggestionId: string, accept: boolean) {
    if (!id) return;
    setBusy(true);
    setError(null);
    try {
      await apiRequest(`/api/incidents/${id}/ai/suggestions/${suggestionId}/review`, {
        method: 'POST',
        body: JSON.stringify({ accept }),
      });
      setInfo(accept ? 'AI classification accepted.' : 'AI classification rejected.');
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Review failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleRagAssist() {
    if (!id) return;
    setBusy(true);
    setError(null);
    try {
      const res = await apiRequest<ResolutionAssistResponse>(`/api/incidents/${id}/ai/resolution-assist`, {
        method: 'POST',
      });
      setRag(res);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'RAG resolution assist failed');
    } finally {
      setBusy(false);
    }
  }

  async function handleRagFeedback(suggestionId: string, helpful: boolean) {
    if (!id) return;
    await apiRequest(`/api/incidents/${id}/ai/suggestions/${suggestionId}/feedback`, {
      method: 'POST',
      body: JSON.stringify({ helpful }),
    });
    setInfo(helpful ? 'Marked helpful.' : 'Marked not helpful.');
  }

  async function handleResolutionReview(approved: boolean) {
    if (!id) return;
    setBusy(true);
    setError(null);
    try {
      await apiRequest(`/api/incidents/${id}/resolution-review`, {
        method: 'POST',
        body: JSON.stringify({ approved, reviewNotes }),
      });
      setInfo(approved ? 'Resolution approved for knowledge reuse.' : 'Resolution rejected.');
      await loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Knowledge review failed');
    } finally {
      setBusy(false);
    }
  }

  if (loading) return <div className="card"><p className="muted">Loading incident...</p></div>;
  if (!incident) return <div className="card"><div className="alert alert-error">{error || 'Incident not found'}</div></div>;

  return (
    <div>
      <p><Link to="/">&larr; Back to Dashboard</Link></p>
      {error && <div className="alert alert-error" role="alert">{error}</div>}
      {info && <div className="alert alert-info">{info}</div>}

      <div className="card">
        <div className="row" style={{ justifyContent: 'space-between' }}>
          <h1 style={{ margin: 0 }}>{incident.referenceCode}: {incident.title}</h1>
          <div className="row">
            <span className={`badge badge-${incident.status}`}>{incident.status}</span>
            <span className={`badge badge-${incident.priority}`}>{incident.priority}</span>
            <span className={`badge badge-${incident.severity}`}>{incident.severity}</span>
          </div>
        </div>
        <p style={{ whiteSpace: 'pre-wrap' }}>{incident.description}</p>
        <div className="muted row" style={{ gap: '1.5rem' }}>
          <span>Reporter: <strong>{incident.reporterName}</strong></span>
          <span>Service: <strong>{incident.affectedService || 'N/A'}</strong></span>
          <span>Category: <strong>{incident.category || 'Uncategorized'}</strong></span>
          <span>Assigned: <strong>{incident.assignedAgentName || 'Unassigned'}</strong> ({incident.assignedTeamName || 'No Team'})</span>
        </div>
        {sla && (
          <div style={{ marginTop: '0.75rem', paddingTop: '0.75rem', borderTop: '1px solid var(--border)' }} className="row">
            <span className={`badge badge-${sla.status}`}>SLA: {sla.status}</span>
            <span className="muted">Response due: {new Date(sla.responseDueAt).toLocaleString()}</span>
            <span className="muted">Resolution due: {new Date(sla.resolutionDueAt).toLocaleString()}</span>
            {sla.escalated && <span className="badge badge-ESCALATED">ESCALATED</span>}
          </div>
        )}
      </div>

      {isStaff && (
        <div className="grid-2">
          <div className="card">
            <h2 style={{ marginTop: 0 }}>Assignment</h2>
            <form onSubmit={handleAssign}>
              <label>
                Support Agent
                <select value={selectedAgentId} onChange={(e) => setSelectedAgentId(e.target.value)}>
                  <option value="">-- Select Agent --</option>
                  {agents.map((a) => (
                    <option key={a.id} value={a.id}>{a.fullName} ({a.email})</option>
                  ))}
                </select>
              </label>
              <label>
                Team
                <select value={selectedTeamId} onChange={(e) => setSelectedTeamId(e.target.value)}>
                  <option value="">-- Select Team --</option>
                  {teams.map((t) => (
                    <option key={t.id} value={t.id}>{t.name}</option>
                  ))}
                </select>
              </label>
              <button type="submit" className="btn" disabled={busy}>Assign</button>
            </form>
          </div>

          <div className="card">
            <h2 style={{ marginTop: 0 }}>Lifecycle &amp; Resolution</h2>
            <form onSubmit={handleTransition}>
              <label>
                Transition To
                <select value={targetStatus} onChange={(e) => setTargetStatus(e.target.value as IncidentStatus)}>
                  <option value="ASSIGNED">ASSIGNED</option>
                  <option value="IN_PROGRESS">IN_PROGRESS</option>
                  <option value="ESCALATED">ESCALATED</option>
                  <option value="RESOLVED">RESOLVED</option>
                  <option value="CLOSED">CLOSED</option>
                </select>
              </label>
              <label>
                Resolution Notes (when resolving)
                <textarea
                  rows={2}
                  value={resolutionNotes}
                  onChange={(e) => setResolutionNotes(e.target.value)}
                  placeholder="Describe verified root cause and fix..."
                />
              </label>
              <button type="submit" className="btn" disabled={busy}>Update Status</button>
            </form>
          </div>
        </div>
      )}

      {user?.role === 'ADMIN' && (incident.status === 'RESOLVED' || incident.status === 'CLOSED') && (
        <div className="card">
          <h2 style={{ marginTop: 0 }}>Admin Knowledge Approval (Phase 9)</h2>
          <p className="muted">
            Current Approval Status:{' '}
            <span className={`badge badge-${incident.resolutionApprovalStatus || 'PENDING'}`}>
              {incident.resolutionApprovalStatus || 'PENDING'}
            </span>
          </p>
          <p><strong>Resolution Notes:</strong> {incident.resolutionNotes || 'None recorded'}</p>
          <label>
            Review Notes
            <input
              type="text"
              value={reviewNotes}
              onChange={(e) => setReviewNotes(e.target.value)}
              placeholder="Optional reviewer notes"
            />
          </label>
          <div className="row">
            <button type="button" className="btn btn-success" disabled={busy} onClick={() => handleResolutionReview(true)}>
              Approve for Knowledge Base
            </button>
            <button type="button" className="btn btn-danger" disabled={busy} onClick={() => handleResolutionReview(false)}>
              Reject
            </button>
          </div>
        </div>
      )}

      {isStaff && (
        <div className="grid-2">
          <div className="card">
            <div className="row" style={{ justifyContent: 'space-between' }}>
              <h2 style={{ marginTop: 0 }}>AI Classification Suggestions</h2>
              <button type="button" className="btn btn-secondary" disabled={busy} onClick={handleRunClassify}>
                Run / Rerun Classify
              </button>
            </div>
            {suggestions.filter((s) => s.suggestionType === 'CLASSIFICATION').map((s) => (
              <div key={s.id} style={{ borderBottom: '1px solid var(--border)', padding: '0.6rem 0' }}>
                <div className="row" style={{ justifyContent: 'space-between' }}>
                  <strong>{s.modelName}</strong>
                  <span className={`badge badge-${s.status}`}>{s.status}</span>
                </div>
                <div className="muted">
                  Category: {String(s.payload.category)} | Priority: {String(s.payload.priority)} | Severity: {String(s.payload.severity)} | Dept: {String(s.payload.suggestedDepartment)}
                </div>
                <p style={{ margin: '0.35rem 0' }}>{String(s.payload.rationale || s.payload.shortSummary || '')}</p>
                {(s.status === 'PENDING' || s.status === 'FALLBACK') && (
                  <div className="row">
                    <button type="button" className="btn btn-success" disabled={busy} onClick={() => handleReviewClassification(s.id, true)}>
                      Accept
                    </button>
                    <button type="button" className="btn btn-danger" disabled={busy} onClick={() => handleReviewClassification(s.id, false)}>
                      Reject
                    </button>
                  </div>
                )}
              </div>
            ))}
          </div>

          <div className="card">
            <div className="row" style={{ justifyContent: 'space-between' }}>
              <h2 style={{ marginTop: 0 }}>RAG Resolution Assistant</h2>
              <button type="button" className="btn" disabled={busy} onClick={handleRagAssist}>
                Get AI Assistance
              </button>
            </div>
            {rag && (
              <div style={{ marginTop: '0.75rem' }}>
                <div className={`alert ${rag.insufficientContext || !rag.aiAvailable ? 'alert-warn' : 'alert-info'}`}>
                  {rag.message}
                </div>
                {rag.probableCauses.length > 0 && (
                  <>
                    <h4>Probable Causes (Suggested)</h4>
                    <ul>
                      {rag.probableCauses.map((c, i) => (
                        <li key={i}>{c.cause} <span className="badge">{c.likelihood}</span></li>
                      ))}
                    </ul>
                  </>
                )}
                {rag.recommendedSteps.length > 0 && (
                  <>
                    <h4>Recommended Steps</h4>
                    <ol>
                      {rag.recommendedSteps.map((st, i) => (
                        <li key={i}>{st.step}</li>
                      ))}
                    </ol>
                  </>
                )}
                {rag.citations.length > 0 && (
                  <>
                    <h4>Citations</h4>
                    {rag.citations.map((c, i) => (
                      <div key={i} style={{ padding: '0.4rem', background: '#f8fafc', borderRadius: 6, marginBottom: '0.4rem' }}>
                        <strong>{c.title}</strong> ({c.type}) — <span className="badge">Score: {c.similarityScore.toFixed(2)}</span>
                        <div className="muted">{c.snippet}</div>
                      </div>
                    ))}
                  </>
                )}
                <div className="row" style={{ marginTop: '0.5rem' }}>
                  <button type="button" className="btn btn-secondary" onClick={() => handleRagFeedback(rag.suggestionId, true)}>
                    Helpful
                  </button>
                  <button type="button" className="btn btn-secondary" onClick={() => handleRagFeedback(rag.suggestionId, false)}>
                    Not Helpful
                  </button>
                </div>
              </div>
            )}

            {similar && similar.results.length > 0 && (
              <div style={{ marginTop: '1rem', borderTop: '1px solid var(--border)', paddingTop: '0.75rem' }}>
                <h3 style={{ marginTop: 0 }}>Similar Incidents</h3>
                {similar.results.map((r) => (
                  <div key={r.incidentId} style={{ marginBottom: '0.35rem' }}>
                    <Link to={`/incidents/${r.incidentId}`}>{r.referenceCode} — {r.title}</Link>{' '}
                    <span className="badge">{r.similarityScore.toFixed(2)}</span>
                  </div>
                ))}
              </div>
            )}
          </div>
        </div>
      )}

      <div className="grid-2">
        <div className="card">
          <h2 style={{ marginTop: 0 }}>Comments ({comments.length})</h2>
          {comments.map((c) => (
            <div key={c.id} style={{ borderBottom: '1px solid var(--border)', padding: '0.5rem 0' }}>
              <div className="row" style={{ justifyContent: 'space-between' }}>
                <strong>{c.authorName}</strong>
                <span className="muted">{new Date(c.createdAt).toLocaleString()} {c.internal ? '(Internal)' : ''}</span>
              </div>
              <p style={{ margin: '0.25rem 0' }}>{c.body}</p>
            </div>
          ))}
          {user?.role !== 'MANAGEMENT' && (
            <form onSubmit={handleComment} style={{ marginTop: '0.75rem' }}>
              <label>
                Add Comment
                <textarea rows={2} required value={commentBody} onChange={(e) => setCommentBody(e.target.value)} />
              </label>
              {isStaff && (
                <label className="row" style={{ fontWeight: 400 }}>
                  <input
                    type="checkbox"
                    style={{ width: 'auto', margin: 0 }}
                    checked={internalComment}
                    onChange={(e) => setInternalComment(e.target.checked)}
                  />
                  Internal note (hidden from employee)
                </label>
              )}
              <button type="submit" className="btn" disabled={busy}>Post Comment</button>
            </form>
          )}
        </div>

        <div className="card">
          <h2 style={{ marginTop: 0 }}>Audit History</h2>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Time</th><th>Actor</th><th>Action</th></tr>
              </thead>
              <tbody>
                {history.map((h) => (
                  <tr key={h.id}>
                    <td className="muted">{new Date(h.createdAt).toLocaleString()}</td>
                    <td>{h.actorEmail || 'system'}</td>
                    <td><code>{h.action}</code></td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      </div>
    </div>
  );
}
