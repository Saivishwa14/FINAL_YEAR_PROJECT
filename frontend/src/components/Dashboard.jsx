import React, { useState, useEffect } from 'react';
import { useNavigate } from 'react-router-dom';
import { Play, Calendar, User, FileText, ChevronRight, Award, Brain, BarChart2, Video } from 'lucide-react';
import ScorePie from './ScorePie';
import GapPractice from './GapPractice';
import CompanyLogo from './CompanyLogo';
import { Link } from 'react-router-dom';
import DeliveryTrend from './DeliveryTrend';
import { API_BASE } from '../api/client';


export default function Dashboard({ user }) {
  const [history, setHistory] = useState([]);
  const [loading, setLoading] = useState(true);
  const currentUser = user || null;
  const targetCompany = currentUser?.targetCompany || 'General';
  const targetRole = currentUser?.targetRole || '';
  const [interviewType, setInterviewType] = useState('TECHNICAL');
  const subject = targetRole;
  const [latestResume, setLatestResume] = useState(null);
  const [creating, setCreating] = useState(false);
  const navigate = useNavigate();

  const getHeaders = () => {
    const token = localStorage.getItem('interview_iq_token');
    return {
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${token}`
    };
  };

  useEffect(() => {
    const fetchData = async () => {
      try {
        // Fetch history
        const historyRes = await fetch(`${API_BASE}/interviews/history`, { headers: getHeaders() });
        if (historyRes.ok) {
          const historyData = await historyRes.json();
          setHistory(historyData);
        }

        // Fetch latest resume
        const resumeRes = await fetch(`${API_BASE}/resumes/latest`, { headers: getHeaders() });
        if (resumeRes.ok && resumeRes.status !== 204) {
          const resumeData = await resumeRes.json();
          setLatestResume(resumeData);
        }
      } catch (err) {
        console.error("Error fetching dashboard data", err);
      } finally {
        setLoading(false);
      }
    };
    fetchData();
  }, []);

  const handleStartInterview = async (e) => {
    e.preventDefault();
    setCreating(true);
    try {
      const response = await fetch(`${API_BASE}/interviews/start`, {
        method: 'POST',
        headers: getHeaders(),
        body: JSON.stringify({ type: interviewType, subject })
      });

      const data = await response.json();
      if (!response.ok) throw new Error(data.error || 'Failed to start interview');

      // Redirect to active interview session screen
      navigate(`/interview/${data.interview.id}`);
    } catch (err) {
      alert("Error starting interview: " + err.message);
    } finally {
      setCreating(false);
    }
  };

  // Compile scores for Chart
  const completedInterviews = [...history]
    .filter(i => i.status === 'COMPLETED')
    .reverse();

  // Aggregates
  const totalInterviews = history.length;
  const avgOverall = completedInterviews.length > 0 
    ? `${Math.round(10 * completedInterviews.reduce((acc, item) => acc + item.overallScore, 0) / completedInterviews.length)}/100`
    : '—';
  const avgComm = completedInterviews.length > 0 
    ? `${Math.round(10 * completedInterviews.reduce((acc, item) => acc + item.communicationScore, 0) / completedInterviews.length)}/100`
    : '—';
  const deliveryPoints = completedInterviews.map(item => item.deliveryJson ? JSON.parse(item.deliveryJson) : null);
  const alignment = deliveryPoints.map(item => item?.eyeContactPercent).filter(value => value != null);
  const avgConf = alignment.length ? (alignment.reduce((sum, value) => sum + value, 0) / alignment.length).toFixed(1) + '%' : '—';

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '30px' }} className="animate-fade-in">
      {/* Header Banner */}
      <div className="glass-card" style={{
        background: 'var(--bg-card)',
        padding: '30px 40px',
        display: 'flex',
        justifyContent: 'space-between',
        alignItems: 'center',
        flexWrap: 'wrap',
        gap: '20px'
      }}>
        <div>
          <h1 style={{ fontSize: '2.5rem', margin: 0, fontWeight: 800 }}>Master Your Placements</h1>
          <p style={{ color: 'var(--text-secondary)', fontSize: '1.05rem', margin: '8px 0 0 0' }}>
            Practice interviews and review rubric scores and measured delivery signals.
          </p>
        </div>
        <div style={{ display: 'flex', alignItems: 'center', gap: '15px', flexWrap: 'wrap' }}>
          <div style={{
            display: 'flex',
            alignItems: 'center',
            gap: '16px',
            background: 'rgba(255, 255, 255, 0.03)',
            padding: '10px 16px',
            borderRadius: '12px',
            border: '1px solid var(--border-glass)',
            flexWrap: 'wrap'
          }}>
            <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-start', gap: '2px' }}>
              <span style={{ fontSize: '0.7rem', color: 'var(--text-muted)', fontWeight: 600, textTransform: 'uppercase' }}>Target Company</span>
              <span className="badge badge-cyan" style={{ fontSize: '0.85rem', padding: '3px 8px', textTransform: 'none' }}>
                {targetCompany === 'General' ? 'General Preparation' : targetCompany}
              </span>
            </div>

            {targetRole && (
              <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'flex-start', gap: '2px' }}>
                <span style={{ fontSize: '0.7rem', color: 'var(--text-muted)', fontWeight: 600, textTransform: 'uppercase' }}>Target Role</span>
                <span className="badge badge-purple" style={{ fontSize: '0.85rem', padding: '3px 8px', textTransform: 'none' }}>
                  {targetRole}
                </span>
              </div>
            )}

            <button 
              onClick={() => navigate('/select-company')} 
              style={{
                background: 'transparent',
                border: 'none',
                color: 'var(--secondary)',
                cursor: 'pointer',
                fontSize: '0.8rem',
                fontWeight: 600,
                padding: '0 4px',
                textDecoration: 'underline',
                alignSelf: 'center'
              }}
            >
              Change
            </button>
          </div>
          
          <button onClick={() => navigate('/resume')} className="btn-secondary" style={{ height: 'fit-content' }}>
            <FileText size={18} /> {latestResume ? 'Update Resume' : 'Upload Resume'}
          </button>
        </div>
      </div>

      {/* Grid: Metrics Row */}
      <div style={{
        display: 'grid',
        gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
        gap: '20px'
      }}>
        <div className="glass-card" style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{ padding: '12px', borderRadius: '12px', background: 'rgba(139, 92, 246, 0.15)', color: 'var(--primary)' }}>
            <Award size={24} />
          </div>
          <div>
            <div style={{ fontSize: '1.75rem', fontWeight: 800 }}>{avgOverall}</div>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.85rem', fontWeight: 600 }}>Avg Answer Score</div>
          </div>
        </div>

        <div className="glass-card" style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{ padding: '12px', borderRadius: '12px', background: 'rgba(6, 182, 212, 0.15)', color: 'var(--secondary)' }}>
            <Brain size={24} />
          </div>
          <div>
            <div style={{ fontSize: '1.75rem', fontWeight: 800 }}>{avgComm}</div>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.85rem', fontWeight: 600 }}>Answer Clarity</div>
          </div>
        </div>

        <div className="glass-card" style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{ padding: '12px', borderRadius: '12px', background: 'rgba(244, 63, 94, 0.15)', color: 'var(--accent)' }}>
            <Video size={24} />
          </div>
          <div>
            <div style={{ fontSize: '1.75rem', fontWeight: 800 }}>{avgConf}</div>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.85rem', fontWeight: 600 }}>Average Camera Alignment</div>
          </div>
        </div>

        <div className="glass-card" style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
          <div style={{ padding: '12px', borderRadius: '12px', background: 'rgba(255, 255, 255, 0.05)', color: '#fff' }}>
            <Calendar size={24} />
          </div>
          <div>
            <div style={{ fontSize: '1.75rem', fontWeight: 800 }}>{totalInterviews}</div>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.85rem', fontWeight: 600 }}>Total Interviews</div>
          </div>
        </div>

        <div 
          className="glass-card interactive" 
          style={{ display: 'flex', alignItems: 'center', gap: '16px', cursor: 'pointer' }}
          onClick={() => navigate('/resume')}
        >
          <div style={{ padding: '12px', borderRadius: '12px', background: 'rgba(255, 255, 255, 0.05)' }}>
            <FileText size={24} />
          </div>
          <div>
            <div style={{ fontSize: '1.75rem', fontWeight: 800 }}>
              {latestResume ? 'Resume ready' : 'Resume'}
            </div>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.85rem', fontWeight: 600 }}>
              {latestResume ? 'Compare a job description below' : 'No Resume Uploaded'}
            </div>
          </div>
        </div>
      </div>

      <div className="company-preview"><CompanyLogo company={targetCompany} /><strong>{targetCompany}</strong><Link to="/scores">Open score dashboard</Link></div>
      <GapPractice resume={latestResume?.extractedText} />
      <section className="glass-card" style={{ marginBottom: 24 }}>
        <h2>Delivery across sessions</h2>
        <DeliveryTrend labels={completedInterviews.map(item => new Date(item.createdAt).toLocaleDateString())} points={deliveryPoints} />
      </section>
      {/* Grid: Action Center & Chart */}
      <div style={{
        display: 'grid',
        gridTemplateColumns: '1fr',
        gap: '24px'
      }} className="grid-2">
        
        {/* Panel 1: Start Mock Interview */}
        <div className="glass-card" style={{ display: 'flex', flexDirection: 'column' }}>
          <h3 style={{ fontSize: '1.25rem', marginBottom: '16px', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <Play size={18} className="text-secondary" /> Initiate Mock Session
          </h3>
          
          <form onSubmit={handleStartInterview} style={{ display: 'flex', flexDirection: 'column', gap: '16px', flex: 1 }}>
            <div className="form-group">
              <label>Interview Category</label>
              <select 
                className="form-control"
                value={interviewType}
                onChange={(e) => setInterviewType(e.target.value)}
              >
                <option value="HR">Behavioral (HR)</option>
                <option value="TECHNICAL">Technical Questioning</option>
                <option value="CODING">Coding Assessment</option>
                <option value="APTITUDE">Quantitative Aptitude</option>
              </select>
            </div>

            <p>Role focus <strong>{targetRole}</strong></p>

            {latestResume ? (
              <div style={{
                background: 'rgba(16, 185, 129, 0.08)',
                border: '1px solid rgba(16, 185, 129, 0.2)',
                borderRadius: '10px',
                padding: '12px 16px',
                fontSize: '0.85rem',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between'
              }}>
                <span style={{ color: '#6ee7b7' }}>✓ Resume linked: {latestResume.fileName}</span>
                <span style={{ color: 'var(--text-muted)' }}>Tailoring active</span>
              </div>
            ) : (
              <div style={{
                background: 'rgba(245, 158, 11, 0.08)',
                border: '1px solid rgba(245, 158, 11, 0.2)',
                borderRadius: '10px',
                padding: '12px 16px',
                fontSize: '0.85rem',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                cursor: 'pointer'
              }} onClick={() => navigate('/resume')}>
                <span style={{ color: '#fcd34d' }}>⚠ No resume uploaded. Questions will be general.</span>
                <span style={{ color: 'var(--secondary)', fontWeight: 600 }}>Upload now</span>
              </div>
            )}

            <button 
              type="submit" 
              className="btn-primary" 
              style={{ marginTop: 'auto', width: '100%', justifyContent: 'center' }}
              disabled={creating}
            >
              {creating ? 'Starting Session...' : 'Launch AI Interview Session'}
            </button>
          </form>
        </div>

        {/* Panel 2: Analytics Chart */}
        <div className="glass-card" style={{ display: 'flex', flexDirection: 'column' }}>
          <h3 style={{ fontSize: '1.25rem', marginBottom: '16px', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <BarChart2 size={18} className="text-secondary" /> Score Distribution
          </h3>
          <div style={{ flex: 1, display: 'flex', alignItems: 'center', justifyContent: 'center' }}>
            <ScorePie interviews={completedInterviews} />
          </div>
        </div>
      </div>

      {/* Section: Interview History Table */}
      <div className="glass-card">
        <h3 style={{ fontSize: '1.25rem', marginBottom: '16px' }}>Interview History</h3>
        
        {loading ? (
          <div style={{ color: 'var(--text-secondary)' }}>Loading history logs...</div>
        ) : history.length === 0 ? (
          <div style={{ color: 'var(--text-secondary)', padding: '20px 0', textAlign: 'center' }}>
            No sessions found. Use the start tool above to launch your first session.
          </div>
        ) : (
          <div style={{ overflowX: 'auto' }}>
            <table style={{ width: '100%', borderCollapse: 'collapse', textAlign: 'left', minWidth: '600px' }}>
              <thead>
                <tr style={{ borderBottom: '1px solid var(--border-glass)', color: 'var(--text-secondary)', fontSize: '0.85rem' }}>
                  <th style={{ padding: '12px 16px' }}>Date</th>
                  <th style={{ padding: '12px 16px' }}>Interview Type</th>
                  <th style={{ padding: '12px 16px' }}>Subject Topic</th>
                  <th style={{ padding: '12px 16px' }}>Status</th>
                  <th style={{ padding: '12px 16px' }}>Overall Score</th>
                  <th style={{ padding: '12px 16px' }}>Actions</th>
                </tr>
              </thead>
              <tbody>
                {history.map((session) => (
                  <tr key={session.id} style={{ borderBottom: '1px solid rgba(255,255,255,0.03)', fontSize: '0.9rem' }}>
                    <td style={{ padding: '14px 16px', color: 'var(--text-secondary)' }}>
                      {new Date(session.createdAt).toLocaleDateString()} {new Date(session.createdAt).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' })}
                    </td>
                    <td style={{ padding: '14px 16px', fontWeight: 600 }}>
                      {session.type}
                    </td>
                    <td style={{ padding: '14px 16px' }}>
                      {session.subject}
                    </td>
                    <td style={{ padding: '14px 16px' }}>
                      {session.status === 'COMPLETED' ? (
                        <span className="badge badge-success">Completed</span>
                      ) : (
                        <span className="badge badge-warning">Started</span>
                      )}
                    </td>
                    <td style={{ padding: '14px 16px', fontWeight: 700 }}>
                      {session.overallScore != null ? `${Math.round(session.overallScore * 10)}/100` : '—'}
                    </td>
                    <td style={{ padding: '14px 16px' }}>
                      {session.status === 'COMPLETED' ? (
                        <button 
                          onClick={() => navigate(`/feedback/${session.id}`)}
                          className="btn-secondary"
                          style={{ padding: '6px 12px', fontSize: '0.8rem', borderRadius: '8px' }}
                        >
                          View Analytics <ChevronRight size={12} />
                        </button>
                      ) : (
                        <button 
                          onClick={() => navigate(`/interview/${session.id}`)}
                          className="btn-primary"
                          style={{ padding: '6px 12px', fontSize: '0.8rem', borderRadius: '8px' }}
                        >
                          Resume Session <ChevronRight size={12} />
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
    </div>
  );
}
