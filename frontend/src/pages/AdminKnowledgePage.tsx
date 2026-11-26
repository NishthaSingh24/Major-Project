import { FormEvent, useEffect, useState } from 'react';
import { ApiError, apiRequest } from '../api/client';
import type { AuditLog, KnowledgeSource, PageResponse, SlaPolicy } from '../types/api';

export function AdminKnowledgePage() {
  const [sources, setSources] = useState<KnowledgeSource[]>([]);
  const [audits, setAudits] = useState<AuditLog[]>([]);
  const [policies, setPolicies] = useState<SlaPolicy[]>([]);
  const [file, setFile] = useState<File | null>(null);
  const [title, setTitle] = useState('');
  const [statusMsg, setStatusMsg] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);

  async function loadAll() {
    try {
      const [srcRes, audRes, polRes] = await Promise.all([
        apiRequest<PageResponse<KnowledgeSource>>('/api/knowledge/sources?size=30'),
        apiRequest<PageResponse<AuditLog>>('/api/admin/audit-logs?size=20'),
        apiRequest<SlaPolicy[]>('/api/sla/policies'),
      ]);
      setSources(srcRes.items);
      setAudits(audRes.items);
      setPolicies(polRes);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load admin data');
    }
  }

  useEffect(() => { loadAll(); }, []);

  async function handleUpload(e: FormEvent) {
    e.preventDefault();
    if (!file) return;
    setError(null);
    setStatusMsg(null);
    setUploading(true);
    try {
      const form = new FormData();
      form.append('file', file);
      if (title.trim()) form.append('title', title.trim());
      const created = await apiRequest<KnowledgeSource>('/api/knowledge/sources', {
        method: 'POST',
        body: form,
      });
      setStatusMsg(`Uploaded "${created.title}" (${created.ingestionStatus}, ${created.chunkCount} chunks).`);
      setFile(null);
      setTitle('');
      loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Upload failed');
    } finally {
      setUploading(false);
    }
  }

  async function handleDelete(id: string) {
    setError(null);
    try {
      await apiRequest(`/api/knowledge/sources/${id}`, { method: 'DELETE' });
      loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Delete failed');
    }
  }

  async function runSlaNow() {
    setError(null);
    setStatusMsg(null);
    try {
      const res = await apiRequest<{ evaluatedCount: number; escalatedCount: number }>(
        '/api/dev/sla/run-now',
        { method: 'POST' }
      );
      setStatusMsg(`SLA check ran: evaluated ${res.evaluatedCount}, escalated ${res.escalatedCount}.`);
      loadAll();
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'SLA run-now unavailable');
    }
  }

  return (
    <div>
      {error && <div className="alert alert-error">{error}</div>}
      {statusMsg && <div className="alert alert-info">{statusMsg}</div>}

      <div className="grid-2">
        <div className="card">
          <h2>Upload Knowledge Document</h2>
          <p className="muted">Supported: .md, .txt, .pdf (max 5 MB).</p>
          <form onSubmit={handleUpload}>
            <label>
              Title (optional)
              <input
                type="text"
                value={title}
                onChange={(e) => setTitle(e.target.value)}
                placeholder="e.g., Payment API Runbook"
              />
            </label>
            <label>
              Document File
              <input
                type="file"
                accept=".md,.txt,.pdf"
                required
                onChange={(e) => setFile(e.target.files?.[0] || null)}
              />
            </label>
            <button type="submit" className="btn" disabled={uploading || !file}>
              {uploading ? 'Uploading & Indexing...' : 'Upload & Index'}
            </button>
          </form>
        </div>

        <div className="card">
          <div className="row" style={{ justifyContent: 'space-between' }}>
            <h2 style={{ marginTop: 0 }}>SLA Policies</h2>
            <button type="button" className="btn btn-secondary" onClick={runSlaNow}>
              Run SLA Check (Dev)
            </button>
          </div>
          <table>
            <thead>
              <tr><th>Priority</th><th>Response</th><th>Resolution</th></tr>
            </thead>
            <tbody>
              {policies.map((p) => (
                <tr key={p.id}>
                  <td><span className={`badge badge-${p.priority}`}>{p.priority}</span></td>
                  <td>{p.responseMinutes} min</td>
                  <td>{p.resolutionMinutes} min</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h2>Knowledge Sources ({sources.length})</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Title</th><th>Type</th><th>Status</th><th>Chunks</th><th>Created</th><th>Action</th></tr>
            </thead>
            <tbody>
              {sources.map((s) => (
                <tr key={s.id}>
                  <td>{s.title}</td>
                  <td>{s.sourceType}</td>
                  <td><span className={`badge badge-${s.ingestionStatus}`}>{s.ingestionStatus}</span></td>
                  <td>{s.chunkCount}</td>
                  <td className="muted">{new Date(s.createdAt).toLocaleString()}</td>
                  <td>
                    <button type="button" className="btn btn-danger" onClick={() => handleDelete(s.id)}>
                      Delete
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>

      <div className="card">
        <h2>Recent System Audit Logs</h2>
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Time</th><th>Actor</th><th>Entity</th><th>Action</th></tr>
            </thead>
            <tbody>
              {audits.map((a) => (
                <tr key={a.id}>
                  <td className="muted">{new Date(a.createdAt).toLocaleString()}</td>
                  <td>{a.actorEmail || 'system'}</td>
                  <td>{a.entityType}</td>
                  <td><code>{a.action}</code></td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
