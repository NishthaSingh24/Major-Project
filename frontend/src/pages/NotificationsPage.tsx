import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { ApiError, apiRequest } from '../api/client';
import type { AppNotification, PageResponse } from '../types/api';

export function NotificationsPage() {
  const [items, setItems] = useState<AppNotification[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);

  async function load() {
    setLoading(true);
    try {
      const res = await apiRequest<PageResponse<AppNotification>>('/api/notifications?size=30');
      setItems(res.items);
    } catch (err) {
      setError(err instanceof ApiError ? err.message : 'Failed to load notifications');
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => { load(); }, []);

  async function markRead(id: string) {
    await apiRequest(`/api/notifications/${id}/read`, { method: 'POST' });
    load();
  }

  async function markAllRead() {
    await apiRequest('/api/notifications/read-all', { method: 'POST' });
    load();
  }

  return (
    <div className="card">
      <div className="row" style={{ justifyContent: 'space-between', marginBottom: '1rem' }}>
        <h2 style={{ margin: 0 }}>Notifications</h2>
        <button type="button" className="btn btn-secondary" onClick={markAllRead}>
          Mark all read
        </button>
      </div>
      {error && <div className="alert alert-error">{error}</div>}
      {loading ? (
        <p className="muted">Loading notifications...</p>
      ) : items.length === 0 ? (
        <p className="muted">No notifications yet.</p>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Status</th>
                <th>Title</th>
                <th>Message</th>
                <th>Created</th>
                <th>Action</th>
              </tr>
            </thead>
            <tbody>
              {items.map((n) => (
                <tr key={n.id}>
                  <td>
                    <span className={`badge ${n.read ? '' : 'badge-PENDING'}`}>
                      {n.read ? 'READ' : 'UNREAD'}
                    </span>
                  </td>
                  <td>
                    {n.incidentId ? (
                      <Link to={`/incidents/${n.incidentId}`}>{n.title}</Link>
                    ) : n.title}
                  </td>
                  <td>{n.message}</td>
                  <td className="muted">{new Date(n.createdAt).toLocaleString()}</td>
                  <td>
                    {!n.read && (
                      <button type="button" className="btn" onClick={() => markRead(n.id)}>
                        Mark read
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}
