import React, { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { User, Mail, Shield, Building2, Briefcase, Calendar, LogOut, RefreshCw, AlertCircle } from 'lucide-react';
import { apiFetch } from '../api/client';

export default function Profile({ user, onUserLoaded, onLogout }) {
  const [profile, setProfile] = useState(user || null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const navigate = useNavigate();

  const loadProfile = async () => {
    setLoading(true);
    setError('');
    try {
      const data = await apiFetch('/users/me');
      setProfile(data);
      if (onUserLoaded) {
        onUserLoaded(data);
      }
    } catch (err) {
      setError(err.message || 'Unable to load profile');
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    loadProfile();
  }, []);

  if (loading) {
    return (
      <div className="glass-card" style={{ textAlign: 'center', padding: '48px' }}>
        <RefreshCw size={28} style={{ color: 'var(--secondary)', animation: 'spin 1.5s linear infinite' }} />
        <p style={{ color: 'var(--text-secondary)', marginTop: '12px' }}>Loading your profile...</p>
      </div>
    );
  }

  if (error) {
    return (
      <div className="glass-card" style={{ maxWidth: '640px', margin: '0 auto' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px', color: 'var(--danger)', marginBottom: '16px' }}>
          <AlertCircle size={20} />
          <span>{error}</span>
        </div>
        <button className="btn-secondary" onClick={loadProfile}>
          Retry
        </button>
      </div>
    );
  }

  if (!profile) {
    return (
      <div className="glass-card" style={{ textAlign: 'center', padding: '40px' }}>
        <p style={{ color: 'var(--text-secondary)' }}>No profile data available.</p>
      </div>
    );
  }

  return (
    <div className="glass-card animate-fade-in" style={{ maxWidth: '720px', margin: '0 auto' }}>
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '16px', marginBottom: '28px' }}>
        <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{
            width: '56px',
            height: '56px',
            borderRadius: '16px',
            background: 'linear-gradient(135deg, var(--primary) 0%, var(--secondary) 100%)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            fontSize: '1.5rem',
            fontWeight: 800,
            color: '#fff'
          }}>
            {profile.username?.charAt(0)?.toUpperCase() || 'U'}
          </div>
          <div>
            <h2 style={{ margin: 0, fontSize: '1.75rem' }}>{profile.username}</h2>
            <span className="badge badge-cyan" style={{ marginTop: '6px' }}>{profile.role || 'ROLE_USER'}</span>
          </div>
        </div>

        <button onClick={onLogout} className="btn-secondary">
          <LogOut size={16} /> Sign Out
        </button>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(240px, 1fr))', gap: '16px', marginBottom: '24px' }}>
        <div style={{ background: 'rgba(255,255,255,0.03)', padding: '16px', borderRadius: '12px', border: '1px solid var(--border-glass)' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--text-muted)', fontSize: '0.8rem', marginBottom: '6px' }}>
            <User size={14} /> USERNAME
          </div>
          <div style={{ fontWeight: 600 }}>{profile.username}</div>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.03)', padding: '16px', borderRadius: '12px', border: '1px solid var(--border-glass)' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--text-muted)', fontSize: '0.8rem', marginBottom: '6px' }}>
            <Mail size={14} /> EMAIL
          </div>
          <div style={{ fontWeight: 600 }}>{profile.email}</div>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.03)', padding: '16px', borderRadius: '12px', border: '1px solid var(--border-glass)' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--text-muted)', fontSize: '0.8rem', marginBottom: '6px' }}>
            <Building2 size={14} /> TARGET COMPANY
          </div>
          <div style={{ fontWeight: 600 }}>{profile.targetCompany || 'Not selected'}</div>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.03)', padding: '16px', borderRadius: '12px', border: '1px solid var(--border-glass)' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--text-muted)', fontSize: '0.8rem', marginBottom: '6px' }}>
            <Briefcase size={14} /> TARGET ROLE
          </div>
          <div style={{ fontWeight: 600 }}>{profile.targetRole || 'Not selected'}</div>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.03)', padding: '16px', borderRadius: '12px', border: '1px solid var(--border-glass)' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--text-muted)', fontSize: '0.8rem', marginBottom: '6px' }}>
            <Shield size={14} /> ACCOUNT ID
          </div>
          <div style={{ fontWeight: 600 }}>#{profile.id}</div>
        </div>

        <div style={{ background: 'rgba(255,255,255,0.03)', padding: '16px', borderRadius: '12px', border: '1px solid var(--border-glass)' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: '8px', color: 'var(--text-muted)', fontSize: '0.8rem', marginBottom: '6px' }}>
            <Calendar size={14} /> MEMBER SINCE
          </div>
          <div style={{ fontWeight: 600 }}>
            {profile.createdAt ? new Date(profile.createdAt).toLocaleDateString() : 'Active'}
          </div>
        </div>
      </div>

      <div style={{ display: 'flex', justifyContent: 'flex-end', gap: '12px' }}>
        <button className="btn-primary" onClick={() => navigate('/select-company')}>
          Update Target Company & Role
        </button>
      </div>
    </div>
  );
}
