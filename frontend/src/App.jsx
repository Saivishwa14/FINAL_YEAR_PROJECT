import React, { useState, useEffect } from 'react';
import { BrowserRouter, Routes, Route, Navigate, Link, useLocation } from 'react-router-dom';
import { LogOut, User as UserIcon, Award, FileText, CheckSquare, BarChart2 } from 'lucide-react';
import Login from './components/Login';
import Register from './components/Register';
import Dashboard from './components/Dashboard';
import ResumeUpload from './components/ResumeUpload';
import InterviewSession from './components/InterviewSession';
import Feedback from './components/Feedback';
import SelectCompany from './components/SelectCompany';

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

      <div style={{ display: 'flex', alignItems: 'center', gap: '30px' }}>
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
          <FileText size={16} /> Resume Builder
        </Link>
      </div>

      <div style={{ display: 'flex', alignItems: 'center', gap: '20px' }}>
        <div style={{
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
        </div>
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
  if (!user) {
    return <Navigate to="/login" replace />;
  }
  if (!user.targetCompany || !user.targetRole) {
    return <Navigate to="/select-company" replace />;
  }
  return children;
}

export default function App() {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    const savedUser = localStorage.getItem('interview_iq_user');
    const token = localStorage.getItem('interview_iq_token');
    if (savedUser && token) {
      setUser(JSON.parse(savedUser));
    }
    setLoading(false);
  }, []);

  const handleLogin = (userData, token) => {
    localStorage.setItem('interview_iq_user', JSON.stringify(userData));
    localStorage.setItem('interview_iq_token', token);
    setUser(userData);
  };

  const handleLogout = () => {
    localStorage.removeItem('interview_iq_user');
    localStorage.removeItem('interview_iq_token');
    setUser(null);
  };

  const handleUpdateCompany = (company, role) => {
    if (user) {
      const updatedUser = { ...user, targetCompany: company, targetRole: role };
      localStorage.setItem('interview_iq_user', JSON.stringify(updatedUser));
      setUser(updatedUser);
    }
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
        Initializing Platform...
      </div>
    );
  }

  return (
    <BrowserRouter>
      <div style={{ minHeight: '100vh', paddingBottom: '40px' }}>
        <Navigation user={user} onLogout={handleLogout} />
        
        <div style={{ maxWidth: '1200px', margin: '0 auto', padding: '0 20px' }}>
          <Routes>
            <Route 
              path="/login" 
              element={user ? <Navigate to="/" replace /> : <Login onLogin={handleLogin} />} 
            />
            <Route 
              path="/register" 
              element={user ? <Navigate to="/" replace /> : <Register />} 
            />
            <Route 
              path="/select-company" 
              element={
                user ? (
                  <SelectCompany user={user} onUpdateCompany={handleUpdateCompany} />
                ) : (
                  <Navigate to="/login" replace />
                )
              } 
            />
            
            <Route 
              path="/" 
              element={
                <ProtectedRoute user={user}>
                  <Dashboard />
                </ProtectedRoute>
              } 
            />
            <Route 
              path="/resume" 
              element={
                <ProtectedRoute user={user}>
                  <ResumeUpload />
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
            
            <Route path="*" element={<Navigate to="/" replace />} />
          </Routes>
        </div>
      </div>
    </BrowserRouter>
  );
}
