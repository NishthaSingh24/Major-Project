import { useEffect, useState } from 'react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import { apiRequest } from '../api/client';
import { useAuth } from '../auth/AuthContext';

export function Layout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();
  const [unread, setUnread] = useState(0);

  useEffect(() => {
    if (!user) return;
    apiRequest<{ unreadCount: number }>('/api/notifications/unread-count')
      .then((res) => setUnread(res.unreadCount))
      .catch(() => {});
  }, [user]);

  function handleLogout() {
    logout();
    navigate('/login');
  }

  return (
    <div>
      <header className="topbar">
        <div className="row">
          <strong>IncidentIQ</strong>
          <nav className="topbar-nav" aria-label="Primary navigation">
            <NavLink to="/" end>Dashboard</NavLink>
            <NavLink to="/notifications">
              Notifications {unread > 0 ? `(${unread})` : ''}
            </NavLink>
            {user?.role === 'ADMIN' && (
              <NavLink to="/admin/knowledge">Knowledge &amp; Audit</NavLink>
            )}
          </nav>
        </div>
        <div className="row">
          {user && (
            <>
              <span className="muted" style={{ color: '#e2e8f0' }}>
                {user.fullName}
              </span>
              <span className="badge">{user.role}</span>
              <button type="button" className="btn btn-secondary" onClick={handleLogout}>
                Sign out
              </button>
            </>
          )}
        </div>
      </header>
      <main className="container">
        <Outlet />
      </main>
    </div>
  );
}
