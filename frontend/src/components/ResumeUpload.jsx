import React, { useState, useEffect } from 'react';
import { Upload, FileText, CheckCircle2, AlertCircle, Sparkles } from 'lucide-react';

const API_BASE = 'http://localhost:8080/api';

export default function ResumeUpload() {
  const [file, setFile] = useState(null);
  const [latestResume, setLatestResume] = useState(null);
  const [loading, setLoading] = useState(true);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState('');
  const [success, setSuccess] = useState(false);

  const getHeaders = () => {
    const token = localStorage.getItem('interview_iq_token');
    return {
      'Authorization': `Bearer ${token}`
    };
  };

  const fetchLatestResume = async () => {
    try {
      const response = await fetch(`${API_BASE}/resumes/latest`, {
        headers: getHeaders()
      });
      if (response.ok && response.status !== 204) {
        const data = await response.json();
        setLatestResume(data);
      }
    } catch (err) {
      console.error("Error fetching latest resume", err);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    fetchLatestResume();
  }, []);

  const handleFileChange = (e) => {
    if (e.target.files && e.target.files[0]) {
      setFile(e.target.files[0]);
      setError('');
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    if (!file) {
      setError('Please select a file to upload');
      return;
    }

    setUploading(true);
    setError('');
    setSuccess(false);

    const formData = new FormData();
    formData.append('file', file);

    try {
      const token = localStorage.getItem('interview_iq_token');
      const response = await fetch(`${API_BASE}/resumes/upload`, {
        method: 'POST',
        headers: {
          'Authorization': `Bearer ${token}`
        },
        body: formData
      });

      const data = await response.json();

      if (!response.ok) {
        throw new Error(data.error || 'Failed to upload resume');
      }

      setSuccess(true);
      setFile(null);
      await fetchLatestResume();
    } catch (err) {
      setError(err.message);
    } finally {
      setUploading(false);
    }
  };

  let parsedAnalysis = { skills: [], experience: 'Entry Level', suggestedRole: 'Full Stack Developer', atsScore: 0, feedback: [] };
  if (latestResume && latestResume.analysisResults) {
    try {
      parsedAnalysis = JSON.parse(latestResume.analysisResults);
    } catch (e) {
      console.error("Failed to parse analysis results", e);
    }
  }

  const getAtsDetails = (score) => {
    if (score >= 80) return { color: 'var(--success)', text: 'Excellent Match', bg: 'rgba(16, 185, 129, 0.1)' };
    if (score >= 60) return { color: 'var(--warning)', text: 'Good Potential', bg: 'rgba(245, 158, 11, 0.1)' };
    return { color: 'var(--danger)', text: 'Needs Optimization', bg: 'rgba(239, 68, 68, 0.1)' };
  };

  const scoreVal = parsedAnalysis.atsScore || 0;
  const atsDetails = getAtsDetails(scoreVal);
  const radius = 38;
  const strokeWidth = 8;
  const circumference = 2 * Math.PI * radius;
  const strokeDashoffset = circumference - (scoreVal / 100) * circumference;

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '30px' }} className="animate-fade-in">
      <div style={{ textAlign: 'center' }}>
        <h1 style={{ fontSize: '2.25rem', marginBottom: '8px' }}>Resume Tailoring Engine</h1>
        <p style={{ color: 'var(--text-secondary)', maxWidth: '600px', margin: '0 auto' }}>
          Upload your resume in PDF or TXT format. Our AI will analyze your projects, experience, and tech stack to generate hyper-personalized interview questions.
        </p>
      </div>

      <div style={{ display: 'grid', gridTemplateColumns: '1fr', gap: '24px' }} className="grid-2">
        {/* Upload Card */}
        <div className="glass-card">
          <h3 style={{ fontSize: '1.25rem', marginBottom: '20px' }}>Upload Resume</h3>
          
          {error && (
            <div style={{
              background: 'rgba(239, 68, 68, 0.1)',
              border: '1px solid rgba(239, 68, 68, 0.3)',
              borderRadius: '8px',
              padding: '12px',
              color: 'var(--danger)',
              fontSize: '0.85rem',
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              marginBottom: '16px'
            }}>
              <AlertCircle size={16} />
              <span>{error}</span>
            </div>
          )}

          {success && (
            <div style={{
              background: 'rgba(16, 185, 129, 0.1)',
              border: '1px solid rgba(16, 185, 129, 0.3)',
              borderRadius: '8px',
              padding: '12px',
              color: 'var(--success)',
              fontSize: '0.85rem',
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              marginBottom: '16px'
            }}>
              <CheckCircle2 size={16} />
              <span>Resume processed and analyzed successfully!</span>
            </div>
          )}

          <form onSubmit={handleSubmit}>
            <div style={{
              border: '2px dashed var(--border-glass)',
              borderRadius: '12px',
              padding: '40px 20px',
              textAlign: 'center',
              cursor: 'pointer',
              marginBottom: '20px',
              background: 'rgba(0, 0, 0, 0.15)',
              transition: 'border-color 0.2s',
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              gap: '12px'
            }} onClick={() => document.getElementById('resume-file').click()}>
              <Upload size={36} className="text-secondary" style={{ color: 'var(--secondary)' }} />
              <div>
                <span style={{ fontWeight: 600, color: 'var(--text-primary)' }}>Click to upload file</span>
                <span style={{ color: 'var(--text-secondary)' }}> or drag and drop</span>
              </div>
              <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>PDF, TXT up to 10MB</span>
              <input 
                id="resume-file"
                type="file"
                style={{ display: 'none' }}
                accept=".pdf,.txt"
                onChange={handleFileChange}
              />
            </div>

            {file && (
              <div style={{
                display: 'flex',
                alignItems: 'center',
                gap: '10px',
                background: 'rgba(255, 255, 255, 0.05)',
                padding: '10px 14px',
                borderRadius: '8px',
                marginBottom: '20px',
                border: '1px solid var(--border-glass)'
              }}>
                <FileText size={18} className="text-secondary" />
                <span style={{ fontSize: '0.9rem', flex: 1, overflow: 'hidden', textOverflow: 'ellipsis', whiteSpace: 'nowrap' }}>
                  {file.name}
                </span>
                <span style={{ fontSize: '0.75rem', color: 'var(--text-muted)' }}>
                  {(file.size / 1024 / 1024).toFixed(2)} MB
                </span>
              </div>
            )}

            <button
              type="submit"
              className="btn-primary"
              style={{ width: '100%', justifyContent: 'center' }}
              disabled={uploading || !file}
            >
              {uploading ? 'Parsing & Structuring Resume...' : 'Analyze Resume'}
            </button>
          </form>
        </div>

        {/* Info Card / Active Resume details */}
        <div className="glass-card" style={{ display: 'flex', flexDirection: 'column' }}>
          <h3 style={{ fontSize: '1.25rem', marginBottom: '16px', display: 'flex', alignItems: 'center', gap: '8px' }}>
            <Sparkles size={18} style={{ color: '#fcd34d' }} /> Active Resume Profile
          </h3>

          {loading ? (
            <div style={{ color: 'var(--text-secondary)' }}>Loading resume data...</div>
          ) : !latestResume ? (
            <div style={{
              flex: 1,
              display: 'flex',
              flexDirection: 'column',
              alignItems: 'center',
              justifyContent: 'center',
              color: 'var(--text-secondary)',
              textAlign: 'center',
              padding: '20px'
            }}>
              <FileText size={48} style={{ color: 'var(--text-muted)', marginBottom: '12px' }} />
              <p style={{ margin: 0 }}>No active profile found.</p>
              <p style={{ fontSize: '0.85rem', color: 'var(--text-muted)', marginTop: '4px' }}>
                Upload your resume to activate resume-specific question generation.
              </p>
            </div>
          ) : (
            <div style={{ display: 'flex', flexDirection: 'column', gap: '20px', flex: 1 }}>
              <div style={{
                background: 'rgba(255, 255, 255, 0.03)',
                padding: '16px',
                borderRadius: '10px',
                border: '1px solid var(--border-glass)'
              }}>
                <div style={{ fontWeight: 600, fontSize: '0.95rem' }}>{latestResume.fileName}</div>
                <div style={{ fontSize: '0.75rem', color: 'var(--text-muted)', marginTop: '4px' }}>
                  Uploaded on {new Date(latestResume.uploadedAt).toLocaleDateString()}
                </div>
              </div>

              {/* ATS Score Circular Gauge */}
              <div style={{
                display: 'flex',
                alignItems: 'center',
                gap: '20px',
                background: 'rgba(255, 255, 255, 0.03)',
                padding: '16px',
                borderRadius: '12px',
                border: '1px solid var(--border-glass)',
                flexWrap: 'wrap'
              }}>
                <div style={{ position: 'relative', width: '90px', height: '90px', display: 'flex', alignItems: 'center', justifyContent: 'center', flexShrink: 0 }}>
                  <svg width="90" height="90" style={{ transform: 'rotate(-90deg)' }}>
                    <circle
                      cx="45"
                      cy="45"
                      r={radius}
                      fill="transparent"
                      stroke="rgba(255, 255, 255, 0.05)"
                      strokeWidth={strokeWidth}
                    />
                    <circle
                      cx="45"
                      cy="45"
                      r={radius}
                      fill="transparent"
                      stroke={atsDetails.color}
                      strokeWidth={strokeWidth}
                      strokeDasharray={circumference}
                      strokeDashoffset={strokeDashoffset}
                      strokeLinecap="round"
                      style={{ transition: 'stroke-dashoffset 1s ease' }}
                    />
                  </svg>
                  <div style={{ position: 'absolute', display: 'flex', flexDirection: 'column', alignItems: 'center' }}>
                    <span style={{ fontSize: '1.25rem', fontWeight: 800 }}>{scoreVal}%</span>
                    <span style={{ fontSize: '0.6rem', color: 'var(--text-muted)', fontWeight: 600 }}>ATS</span>
                  </div>
                </div>
                
                <div style={{ flex: 1, minWidth: '150px' }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: '8px' }}>
                    <span className="badge" style={{ backgroundColor: atsDetails.bg, color: atsDetails.color, border: `1px solid ${atsDetails.color}44`, textTransform: 'none' }}>
                      {atsDetails.text}
                    </span>
                  </div>
                  <div style={{ marginTop: '8px', fontSize: '0.85rem', color: 'var(--text-secondary)' }}>
                    Suggested: <strong style={{ color: 'var(--text-primary)' }}>{parsedAnalysis.suggestedRole || 'N/A'}</strong> ({parsedAnalysis.experience || 'Entry Level'})
                  </div>
                </div>
              </div>

              {/* Skills Extracted */}
              <div>
                <h4 style={{ fontSize: '0.9rem', color: 'var(--text-secondary)', textTransform: 'uppercase', marginBottom: '8px', letterSpacing: '0.05rem' }}>
                  Skills Extracted
                </h4>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: '8px' }}>
                  {parsedAnalysis.skills && parsedAnalysis.skills.length > 0 ? (
                    parsedAnalysis.skills.map((skill, index) => (
                      <span key={index} className="badge badge-primary" style={{ textTransform: 'none' }}>
                        {skill}
                      </span>
                    ))
                  ) : (
                    <span style={{ fontSize: '0.85rem', color: 'var(--text-muted)' }}>No skills parsed.</span>
                  )}
                </div>
              </div>

              {/* Actionable Feedback Section */}
              {parsedAnalysis.feedback && parsedAnalysis.feedback.length > 0 && (
                <div>
                  <h4 style={{ fontSize: '0.9rem', color: 'var(--text-secondary)', textTransform: 'uppercase', marginBottom: '10px', letterSpacing: '0.05rem' }}>
                    ATS Optimization Checklist
                  </h4>
                  <div style={{ display: 'flex', flexDirection: 'column', gap: '10px', background: 'rgba(0,0,0,0.15)', padding: '14px', borderRadius: '10px', border: '1px solid var(--border-glass)' }}>
                    {parsedAnalysis.feedback.map((item, idx) => (
                      <div key={idx} style={{
                        display: 'flex',
                        alignItems: 'flex-start',
                        gap: '10px',
                        fontSize: '0.825rem',
                        color: 'var(--text-secondary)',
                        lineHeight: '1.4'
                      }}>
                        <div style={{ color: atsDetails.color, marginTop: '2px', flexShrink: 0, fontWeight: 'bold' }}>
                          ✓
                        </div>
                        <div>{item}</div>
                      </div>
                    ))}
                  </div>
                </div>
              )}

              {/* Extracted Content Summary */}
              <div>
                <h4 style={{ fontSize: '0.9rem', color: 'var(--text-secondary)', textTransform: 'uppercase', marginBottom: '8px', letterSpacing: '0.05rem' }}>
                  Extracted Content Summary
                </h4>
                <div style={{
                  fontSize: '0.85rem',
                  color: 'var(--text-secondary)',
                  background: 'rgba(0,0,0,0.15)',
                  padding: '12px',
                  borderRadius: '8px',
                  maxHeight: '150px',
                  overflowY: 'auto',
                  lineHeight: '1.4'
                }}>
                  {latestResume.extractedText}
                </div>
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
