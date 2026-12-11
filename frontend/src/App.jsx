import React, { useState, useEffect, useCallback } from 'react';
import { BrowserRouter, Routes, Route, Navigate, Link, useLocation } from 'react-router-dom';
import { LogOut, User as UserIcon, FileText, BarChart2 } from 'lucide-react';
import Login from './components/Login';
import Register from './components/Register';
import Dashboard from './components/Dashboard';
import ResumeUpload from './components/ResumeUpload';
import InterviewSession from './components/InterviewSession';
import Feedback from './components/Feedback';
import SelectCompany from './components/SelectCompany';
import Profile from './components/Profile';
import Validation from './components/Validation';
import Fairness from './components/Fairness';
import Privacy from './components/Privacy';
import Metrics from './components/Metrics';
import ScoreDashboard from './components/ScoreDashboard';
import Recordings from './components/Recordings';
import { apiFetch, clearToken, getToken, setToken, setUnauthorizedHandler } from './api/client';

function Navigation({ user, onLogout }) {
  const location = useLocation();

  if (!user) return null;

  const isActive = (path) => location.pathname === path;

  return (
    <nav className="glass-card" style={{
      borderRadius: '0 0 16px 16px',
      borderTop: 'none',
      padding: '12px 40px',
      display: 'flex',
      justifyContent: 'space-between',
      alignItems: 'center',
      flexWrap: 'wrap',
      gap: '16px',
      marginBottom: '30px'
    }}>
      <Link to="/" style={{
        textDecoration: 'none',
        display: 'flex',
        alignItems: 'center',
        gap: '10px'
      }}>
        <div style={{
          width: '32px',
          height: '32px',
          borderRadius: '8px',
          background: 'linear-gradient(135deg, var(--primary) 0%, var(--secondary) 100%)',
          display: 'flex',
          justifyContent: 'center',
          alignItems: 'center',
          fontWeight: 'bold',
          color: '#fff'
        }}>IQ</div>
        <span style={{
          fontFamily: 'Space Grotesk',
          fontWeight: 700,
          fontSize: '1.2rem',
          color: 'var(--text-primary)',
          letterSpacing: '-0.02em'
        }}>
          Interview<span style={{ color: 'var(--secondary)' }}>IQ</span>
        </span>
      </Link>

      <div style={{ display: 'flex', alignItems: 'center', gap: '24px', flexWrap: 'wrap' }}>
        {['ROLE_ADMIN', 'ROLE_RATER'].includes(user.role) && <Link to="/validation">Validation</Link>}
        {user.role === 'ROLE_ADMIN' && <Link to="/fairness">Fairness</Link>}
        {user.role === 'ROLE_ADMIN' && <Link to="/metrics">Metrics</Link>}
        <Link to="/privacy">Privacy</Link>
        <Link to="/recordings">Recordings</Link>
        <Link to="/scores">My scores</Link>
        <Link to="/" style={{
          textDecoration: 'none',
          color: isActive('/') ? 'var(--secondary)' : 'var(--text-secondary)',
          fontWeight: 600,
          fontSize: '0.9rem',
          display: 'flex',
          alignItems: 'center',
          gap: '6px',
          transition: 'color 0.2s'
        }}>
          <BarChart2 size={16} /> Dashboard
        </Link>
        <Link to="/resume" style={{
          textDecoration: 'none',
          color: isActive('/resume') ? 'var(--secondary)' : 'var(--text-secondary)',
          fontWeight: 600,
          fontSize: '0.9rem',
          display: 'flex',
          alignItems: 'center',
          gap: '6px',
          transition: 'color 0.2s'
        }}>
          <FileText size={16} /> Resume
        </Link>
        <Link to="/profile" style={{
          textDecoration: 'none',
          color: isActive('/profile') ? 'var(--secondary)' : 'var(--text-secondary)',
          fontWeight: 600,
          fontSize: '0.9rem',
          display: 'flex',
          alignItems: 'center',
          gap: '6px',
          transition: 'color 0.2s'
        }}>
          <UserIcon size={16} /> Profile
        </Link>
      </div>

      <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
        <Link to="/profile" style={{
          textDecoration: 'none',
          display: 'flex',
          alignItems: 'center',
          gap: '8px',
          background: 'rgba(255, 255, 255, 0.05)',
          padding: '6px 12px',
          borderRadius: '20px',
          border: '1px solid var(--border-glass)'
        }}>
          <UserIcon size={14} className="text-secondary" />
          <span style={{ fontSize: '0.85rem', fontWeight: 600, color: 'var(--text-secondary)' }}>
            {user.username}
          </span>
        </Link>
        <button
          onClick={onLogout}
          className="btn-secondary"
          style={{ padding: '8px 16px', borderRadius: '20px', fontSize: '0.85rem' }}
        >
          <LogOut size={14} /> Sign Out
        </button>
      </div>
    </nav>
  );
}

function ProtectedRoute({ user, children }) {
  const location = useLocation();
  if (!user) {
    return <Navigate to="/login" state={{ returnTo: location.pathname }} replace />;
  }
  return children;
}

function InterviewReady({ user, children }) {
  return user.targetCompany && user.targetRole ? children : <Navigate to="/select-company" replace />;
}

export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);
  const [sessionNotice, setSessionNotice] = useState('');
  const [restoreError, setRestoreError] = useState('');
  const [attempt, setAttempt] = useState(0);

  const handleLogout = useCallback((notice = '') => {
    clearToken();
    setUser(null);
    if (notice) {
      setSessionNotice(notice);
    }
  }, []);

  useEffect(() => {
    setUnauthorizedHandler((msg) => {
      handleLogout(msg);
    });
    return () => setUnauthorizedHandler(null);
  }, [handleLogout]);

  useEffect(() => {
    const restoreSession = async () => {
      setLoading(true);
      setRestoreError('');
      // Remove any legacy user cache so browser storage holds only the token
      localStorage.removeItem('interview_iq_user');
      const token = getToken();
      if (!token) {
        setLoading(false);
        return;
      }

      try {
        const profile = await apiFetch('/users/me', { skipAuthRedirect: true });
        setUser(profile);
      } catch (err) {
        if (err.status === 401) {
          if (token === getToken()) clearToken();
          setUser(null);
          setSessionNotice('Your session expired or is invalid. Please sign in again.');
        } else {
          setRestoreError('Could not verify your session. Check that the backend is running and retry.');
        }
      } finally {
        setLoading(false);
      }
    };

    restoreSession();
  }, [attempt]);

  const handleLogin = (token, userData) => {
    setToken(token);
    setSessionNotice('');
    setUser({
      id: userData.id,
      username: userData.username,
      email: userData.email,
      role: userData.role,
      targetCompany: userData.targetCompany,
      targetRole: userData.targetRole
    });
  };

  const handleUpdateCompany = (company, role) => {
    setUser((prev) => (prev ? { ...prev, targetCompany: company, targetRole: role } : prev));
  };

  if (loading) {
    return (
      <div style={{
        minHeight: '100vh',
        display: 'flex',
        justifyContent: 'center',
        alignItems: 'center',
        color: 'var(--text-secondary)'
      }}>
        Verifying session...
      </div>
    );
  }

  if (restoreError) return <section className="glass-card setup-panel">
    <p role="alert">{restoreError}</p>
    <button className="btn-primary" onClick={() => setAttempt(value => value + 1)}>Retry</button>
  </section>;

  return (
    <BrowserRouter>
      <div style={{ minHeight: '100vh', paddingBottom: '40px' }}>
        <Navigation user={user} onLogout={() => handleLogout('')} />

        <div style={{ maxWidth: '1200px', margin: '0 auto', padding: '0 20px' }}>
          <Routes>
            <Route
              path="/login"
              element={user ? <Navigate to="/" replace /> : <Login onLogin={handleLogin} sessionNotice={sessionNotice} />}
            />
            <Route
              path="/register"
              element={user ? <Navigate to="/" replace /> : <Register />}
            />
            <Route
              path="/select-company"
              element={
                <ProtectedRoute user={user}>
                  <SelectCompany user={user} onUpdateCompany={handleUpdateCompany} />
                </ProtectedRoute>
              }
            />
            <Route
              path="/profile"
              element={
                <ProtectedRoute user={user}>
                  <Profile user={user} onUserLoaded={setUser} onLogout={() => handleLogout('')} />
                </ProtectedRoute>
              }
            />
            <Route
              path="/"
              element={
                <ProtectedRoute user={user}>
                  <InterviewReady user={user}><Dashboard user={user} /></InterviewReady>
                </ProtectedRoute>
              }
            />
            <Route
              path="/resume"
              element={
                <ProtectedRoute user={user}>
                  <InterviewReady user={user}><ResumeUpload /></InterviewReady>
                </ProtectedRoute>
              }
            />
            <Route
              path="/interview/:id"
              element={
                <ProtectedRoute user={user}>
                  <InterviewSession />
                </ProtectedRoute>
              }
            />
            <Route
              path="/feedback/:id"
              element={
                <ProtectedRoute user={user}>
                  <Feedback />
                </ProtectedRoute>
              }
            />

            <Route path="/validation" element={<ProtectedRoute user={user}><Validation /></ProtectedRoute>} />
            <Route path="/scores" element={<ProtectedRoute user={user}><ScoreDashboard /></ProtectedRoute>} />
            <Route path="/recordings" element={<ProtectedRoute user={user}><Recordings /></ProtectedRoute>} />
            <Route path="/fairness" element={<ProtectedRoute user={user}><Fairness /></ProtectedRoute>} />
            <Route path="/privacy" element={<ProtectedRoute user={user}><Privacy /></ProtectedRoute>} />
            <Route path="/metrics" element={<ProtectedRoute user={user}><Metrics /></ProtectedRoute>} />
            <Route path="/shared/:token" element={<Feedback shared />} />
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </div>
      </div>
    </BrowserRouter>
  );
}
