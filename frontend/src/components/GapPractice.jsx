import { useEffect, useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { saveFile } from '../api/download';
import { ML_BASE } from '../api/speech';

const suitabilityLabels = {
  strong: 'Strong match for this role',
  partial: 'Partial match for this role',
  limited: 'Limited match for this role',
};

export default function GapPractice({ resume }) {
  const [jobDescription, setJobDescription] = useState('');
  const [result, setResult] = useState(null);
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(false);
  const [roleMatch, setRoleMatch] = useState(null);
  const [roleError, setRoleError] = useState('');
  const navigate = useNavigate();
  const gaps = (result?.missingKeywords ?? roleMatch?.missing ?? []).slice(0, 5);
  const plan = gaps.map(gap => ({ gap, topics: [`Core concepts and terminology for ${gap}`,
    `Build and test a small example using ${gap}`, 'Compare trade-offs and explain one common failure mode'] }));

  useEffect(() => {
    if (!resume) return;
    let active = true;
    setRoleMatch(null);
    setRoleError('');
    apiFetch('/resumes/role-match').then(match => { if (active) setRoleMatch(match); })
      .catch(error => { if (active) setRoleError(error.message); });
    return () => { active = false; };
  }, [resume]);

  async function compare(event) {
    event.preventDefault();
    setStatus('');
    setBusy(true);
    setResult(null);
    try {
      const response = await fetch(ML_BASE + '/ats-score', {
        method: 'POST', headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ resume, jobDescription }), signal: AbortSignal.timeout(10000),
      });
      const data = await response.json();
      if (!response.ok) throw new Error(data.error || 'Could not compare the resume');
      setResult(data);
    } catch (e) {
      setStatus(e.message);
    } finally {
      setBusy(false);
    }
  }

  async function practice() {
    setBusy(true);
    try {
      const data = await apiFetch('/interviews/start', {
        method: 'POST', body: JSON.stringify({ type: 'GAPS', subject: gaps.map(gap => gap.slice(0, 40)).join(', ') }),
      });
      navigate(`/interview/${data.interview.id}`);
    } catch (e) {
      setStatus(e.message);
      setBusy(false);
    }
  }

  if (!resume) return null;
  return <section className="glass-card" style={{ marginBottom: 24 }}>
    <h2>Resume skill check</h2>
    {roleError && <p role="status">{roleError}</p>}
    {roleMatch && <>
      <h3>{suitabilityLabels[roleMatch.suitability] || 'Role skill coverage'}</h3>
      <p><strong>{roleMatch.found} of {roleMatch.total} role skills found</strong> · {roleMatch.role} at {roleMatch.company}</p>
      <p>Based on {roleMatch.coveragePercent}% coverage of the role’s skill checklist.</p>
      {roleMatch.evidence.length > 0 && <details>
        <summary>See resume evidence</summary>
        <ul>{roleMatch.evidence.map(item => <li key={item.skill}><strong>{item.skill}</strong> · {item.excerpt}</li>)}</ul>
      </details>}
      <p><strong>Skills to practice</strong> {roleMatch.missing.join(', ') || 'All checklist skills were found.'}</p>
      <button className="btn-secondary" onClick={() => saveFile(roleMatch, 'role-skill-check.json', 'application/json')}>Export role skill check</button>
    </>}
    <details>
    <summary>Compare with a specific job description</summary>
    <form onSubmit={compare}>
      <label>Job description<textarea value={jobDescription} required maxLength={100000} rows={4}
        onChange={e => { setJobDescription(e.target.value); setResult(null); }} style={{ display: 'block', width: '100%' }} /></label>
      <button className="btn-secondary" disabled={busy}>Compare resume</button>
    </form>
    {result && <>
      <p>TF-IDF match {result.matchPercent}%</p>
      <p>Matched keywords {result.matchedKeywords.join(', ') || '—'}</p>
      <p>Missing keywords {result.missingKeywords.join(', ') || '—'}</p>
      <button className="btn-secondary" onClick={() => saveFile({ ...result, learningPlan: plan },
        'resume-match.json', 'application/json')}>Export match and learning plan</button>
    </>}
    </details>
    {gaps.length > 0 && <>
        <h3>Learning plan</h3>
        {plan.map(({ gap, topics }) => <div key={gap}>
          <strong>{gap}</strong>
          <ul>{topics.map(topic => <li key={topic}>{topic}</li>)}</ul>
        </div>)}
        <button className="btn-primary" onClick={practice} disabled={busy}>Practice my gaps</button>
    </>}
    <p role="status">{status}</p>
  </section>;
}
