import React, { useState, useEffect } from 'react';
import { useParams, useNavigate } from 'react-router-dom';
import { Award, RefreshCw, ChevronLeft, ArrowRight, CheckCircle2, MessageSquare, BarChart2, Star } from 'lucide-react';
import { Chart as ChartJS, RadialLinearScale, PointElement, LineElement, Filler, Tooltip, Legend } from 'chart.js';
import { Radar } from 'react-chartjs-2';

ChartJS.register(RadialLinearScale, PointElement, LineElement, Filler, Tooltip, Legend);

const API_BASE = 'http://localhost:8080/api';

export default function Feedback() {
  const { id: interviewId } = useParams();
  const navigate = useNavigate();

  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);

  const getHeaders = () => {
    const token = localStorage.getItem('interview_iq_token');
    return {
      'Content-Type': 'application/json',
      'Authorization': `Bearer ${token}`
    };
  };

  useEffect(() => {
    const fetchFeedback = async () => {
      try {
        const response = await fetch(`${API_BASE}/interviews/${interviewId}/feedback`, {
          headers: getHeaders()
        });
        const result = await response.json();
        if (!response.ok) throw new Error(result.error || 'Failed to fetch feedback');

        setData(result);
      } catch (err) {
        alert("Error fetching feedback: " + err.message);
        navigate('/');
      } finally {
        setLoading(false);
      }
    };
    fetchFeedback();
  }, [interviewId]);

  if (loading) {
    return (
      <div style={{ display: 'flex', flexDirection: 'column', alignItems: 'center', justifyContent: 'center', height: '60vh' }}>
        <RefreshCw size={36} className="text-secondary" style={{ animation: 'spin 1.5s linear infinite', color: 'var(--secondary)', marginBottom: '12px' }} />
        <span style={{ color: 'var(--text-secondary)' }}>AI compiling interview diagnostics & scoring metrics...</span>
      </div>
    );
  }

  const { interview, questions } = data;

  // Radar chart config
  const radarData = {
    labels: ['Technical accuracy', 'Communication & Flow', 'Eye Contact', 'Confidence', 'Sentence Structure'],
    datasets: [
      {
        label: 'Candidate Score',
        data: [
          interview.technicalScore,
          interview.communicationScore,
          interview.eyeContactScore,
          interview.confidenceScore,
          (interview.overallScore + interview.communicationScore) / 2.0
        ],
        backgroundColor: 'rgba(139, 92, 246, 0.2)',
        borderColor: '#8b5cf6',
        borderWidth: 2,
        pointBackgroundColor: '#8b5cf6',
        pointBorderColor: '#fff'
      },
      {
        label: 'Benchmark Target',
        data: [8.5, 8.0, 8.5, 8.0, 8.0],
        backgroundColor: 'rgba(6, 182, 212, 0.05)',
        borderColor: 'rgba(6, 182, 212, 0.4)',
        borderWidth: 1,
        pointBackgroundColor: '#06b6d4',
        pointBorderColor: '#fff',
        borderDash: [5, 5]
      }
    ]
  };

  const radarOptions = {
    responsive: true,
    scales: {
      r: {
        angleLines: { color: 'rgba(255, 255, 255, 0.08)' },
        grid: { color: 'rgba(255, 255, 255, 0.08)' },
        pointLabels: { color: '#94a3b8', font: { family: 'Plus Jakarta Sans', weight: '600' } },
        ticks: { color: '#64748b', backdropColor: 'transparent' },
        min: 0,
        max: 10
      }
    },
    plugins: {
      legend: {
        labels: { color: '#94a3b8', font: { family: 'Plus Jakarta Sans' } }
      }
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '30px' }} className="animate-fade-in">
      
      {/* Header Banner */}
      <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
        <button onClick={() => navigate('/')} className="btn-secondary" style={{ padding: '8px 16px', borderRadius: '20px' }}>
          <ChevronLeft size={16} /> Back to Dashboard
        </button>
        <span style={{ color: 'var(--text-muted)', fontSize: '0.85rem' }}>
          Interview Ref: #{interview.id}
        </span>
      </div>

      {/* Main Score summary row */}
      <div className="glass-card" style={{
        background: 'linear-gradient(135deg, rgba(139, 92, 246, 0.1) 0%, rgba(6, 182, 212, 0.1) 100%)',
        padding: '30px',
        display: 'grid',
        gridTemplateColumns: '1fr',
        gap: '24px',
        alignItems: 'center'
      }} className="grid-2">
        <div style={{ display: 'flex', gap: '20px', alignItems: 'center' }}>
          <div style={{
            width: '80px',
            height: '80px',
            borderRadius: '20px',
            background: 'linear-gradient(135deg, var(--primary) 0%, var(--secondary) 100%)',
            display: 'flex',
            justifyContent: 'center',
            alignItems: 'center',
            fontSize: '2rem',
            fontWeight: 800,
            boxShadow: '0 8px 25px rgba(139, 92, 246, 0.3)'
          }}>{interview.overallScore}</div>
          <div>
            <h2 style={{ fontSize: '1.75rem', margin: 0 }}>Overall Score</h2>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.9rem', marginTop: '4px' }}>
              Mock Session Category: <span style={{ fontWeight: 600, color: '#fff' }}>{interview.type}</span>
            </div>
            <div style={{ color: 'var(--text-secondary)', fontSize: '0.9rem' }}>
              Focus: <span style={{ fontWeight: 600, color: '#fff' }}>{interview.subject}</span>
            </div>
          </div>
        </div>

        <div style={{ borderLeft: '1px solid var(--border-glass)', paddingLeft: '24px' }}>
          <h4 style={{ fontSize: '0.9rem', color: 'var(--text-secondary)', textTransform: 'uppercase', marginBottom: '8px', letterSpacing: '0.05rem' }}>
            Executive Feedback Summary
          </h4>
          <p style={{ fontSize: '0.95rem', lineHeight: '1.5', color: 'var(--text-secondary)', margin: 0 }}>
            {interview.feedback}
          </p>
        </div>
      </div>

      {/* Grid: Radar Analysis and Diagnostic Scores */}
      <div style={{ display: 'grid', gridTemplateColumns: '1fr', gap: '24px' }} className="grid-2">
        
        {/* Dimensions details */}
        <div className="glass-card" style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
          <h3 style={{ fontSize: '1.25rem', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <Award size={18} className="text-secondary" /> Dimensional Breakdown
          </h3>

          <div style={{ display: 'flex', flexDirection: 'column', gap: '16px', flex: 1, justifyContent: 'center' }}>
            {/* Tech score */}
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem', marginBottom: '6px' }}>
                <span>Technical & Domain Knowledge Accuracy</span>
                <span style={{ fontWeight: 600 }}>{interview.technicalScore}/10</span>
              </div>
              <div style={{ height: '6px', background: 'rgba(255,255,255,0.05)', borderRadius: '3px', overflow: 'hidden' }}>
                <div style={{ height: '100%', width: `${interview.technicalScore * 10}%`, background: 'var(--primary)' }} />
              </div>
            </div>

            {/* Comm score */}
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem', marginBottom: '6px' }}>
                <span>Speech Clarity & Explanatory Flow</span>
                <span style={{ fontWeight: 600 }}>{interview.communicationScore}/10</span>
              </div>
              <div style={{ height: '6px', background: 'rgba(255,255,255,0.05)', borderRadius: '3px', overflow: 'hidden' }}>
                <div style={{ height: '100%', width: `${interview.communicationScore * 10}%`, background: 'var(--secondary)' }} />
              </div>
            </div>

            {/* Eye contact */}
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem', marginBottom: '6px' }}>
                <span>Eye Contact Stability</span>
                <span style={{ fontWeight: 600 }}>{interview.eyeContactScore}/10</span>
              </div>
              <div style={{ height: '6px', background: 'rgba(255,255,255,0.05)', borderRadius: '3px', overflow: 'hidden' }}>
                <div style={{ height: '100%', width: `${interview.eyeContactScore * 10}%`, background: 'var(--accent)' }} />
              </div>
            </div>

            {/* Confidence */}
            <div>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: '0.85rem', marginBottom: '6px' }}>
                <span>Confidence & Head Pose Stability</span>
                <span style={{ fontWeight: 600 }}>{interview.confidenceScore}/10</span>
              </div>
              <div style={{ height: '6px', background: 'rgba(255,255,255,0.05)', borderRadius: '3px', overflow: 'hidden' }}>
                <div style={{ height: '100%', width: `${interview.confidenceScore * 10}%`, background: 'var(--success)' }} />
              </div>
            </div>
          </div>
        </div>

        {/* Radar Visual Chart */}
        <div className="glass-card" style={{ display: 'flex', flexDirection: 'column' }}>
          <h3 style={{ fontSize: '1.25rem', marginBottom: '16px', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <BarChart2 size={18} className="text-secondary" /> Analytics Mapping
          </h3>
          <div style={{ flex: 1, display: 'flex', justifyContent: 'center', alignItems: 'center' }}>
            <Radar data={radarData} options={radarOptions} />
          </div>
        </div>
      </div>

      {/* Question by Question Detailed transcript breakdown */}
      <div className="glass-card" style={{ display: 'flex', flexDirection: 'column', gap: '20px' }}>
        <h3 style={{ fontSize: '1.25rem', display: 'flex', alignItems: 'center', gap: '8px' }}>
          <MessageSquare size={18} className="text-secondary" /> Session Transcript & AI Evaluation
        </h3>

        <div style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
          {questions.map((q, idx) => (
            <div key={q.id} style={{
              background: 'rgba(255, 255, 255, 0.02)',
              border: '1px solid var(--border-glass)',
              borderRadius: '12px',
              padding: '20px',
              display: 'flex',
              flexDirection: 'column',
              gap: '12px'
            }}>
              {/* Question Order header */}
              <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', flexWrap: 'wrap', gap: '10px' }}>
                <span style={{ fontWeight: 700, color: 'var(--secondary)' }}>
                  Question {idx + 1}: {q.questionText}
                </span>
                <div style={{ display: 'flex', gap: '10px' }}>
                  <span className="badge badge-success">Content: {q.score}/10</span>
                  <span className="badge badge-primary">Confidence: {q.confidenceScore}/10</span>
                </div>
              </div>

              {/* Candidate transcript */}
              <div style={{ fontSize: '0.9rem', color: 'var(--text-secondary)' }}>
                <span style={{ fontWeight: 600, color: 'var(--text-primary)', display: 'block', marginBottom: '4px' }}>
                  Your Response:
                </span>
                <span style={{ fontStyle: q.candidateAnswer ? 'normal' : 'italic' }}>
                  {q.candidateAnswer || "[Silence / No Response recorded]"}
                </span>
              </div>

              {/* AI critique */}
              <div style={{
                fontSize: '0.85rem',
                color: '#93c5fd',
                background: 'rgba(59, 130, 246, 0.05)',
                border: '1px solid rgba(59, 130, 246, 0.2)',
                padding: '12px 16px',
                borderRadius: '8px',
                lineHeight: '1.4'
              }}>
                <span style={{ fontWeight: 700, display: 'block', marginBottom: '4px' }}>
                  AI Critique & Improvement Recommendations:
                </span>
                {q.evaluationFeedback}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
}
