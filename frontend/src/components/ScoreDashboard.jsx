import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/client';
import ScorePie from './ScorePie';

function displayScore(score) {
  return score == null ? '—' : `${Math.round(10 * score)}/100`;
}

export default function ScoreDashboard() {
  const [history, setHistory] = useState(null);
  const [error, setError] = useState('');
  const [type, setType] = useState('');
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const request = new AbortController();
    setError('');
    apiFetch('/interviews/history', { signal: request.signal }).then(setHistory)
      .catch(e => { if (e.name !== 'AbortError') setError(e.message); });
    return () => request.abort();
  }, [attempt]);

  if (error) return <section className="glass-card"><h1>Score dashboard</h1><p role="alert">{error}</p>
    <button className="btn-secondary" onClick={() => setAttempt(value => value + 1)}>Retry</button></section>;
  if (!history) return <p role="status">Loading your scores…</p>;
  const completed = history.filter(item => item.status === 'COMPLETED' && item.overallScore != null);
  const types = [...new Set(completed.map(item => item.type))];
  const shown = type ? completed.filter(item => item.type === type) : completed;
  const average = shown.length ? shown.reduce((total, interview) => total + interview.overallScore, 0) / shown.length : null;
  const best = shown.length ? Math.max(...shown.map(interview => interview.overallScore)) : null;

  return <div className="score-list">
    <section className="glass-card">
      <h1>Score dashboard</h1>
      <label>Interview type <select value={type} onChange={e => setType(e.target.value)}>
        <option value="">All types</option>
        {types.map(value => <option key={value}>{value}</option>)}
      </select></label>
      <div className="score-summary">
        <div><strong>{shown.length}</strong><span>Completed</span></div>
        <div><strong>{displayScore(average)}</strong><span>Average score</span></div>
        <div><strong>{displayScore(best)}</strong><span>Best score</span></div>
      </div>
      <h2>Score distribution</h2>
      <ScorePie interviews={shown} />
    </section>
    <section className="glass-card">
      <h2>Interview results</h2>
      {!shown.length && <p>Complete a practice interview to see its score here. <Link to="/">Go to practice</Link></p>}
      {shown.map(interview => <article className="score-result" key={interview.id}>
        <div><strong>{interview.subject || interview.type}</strong>
          <div>{interview.type} · {new Date(interview.createdAt).toLocaleDateString()}</div></div>
        <strong>{displayScore(interview.overallScore)}</strong>
        <Link to={`/feedback/${interview.id}`}>View evaluation</Link>
      </article>)}
    </section>
  </div>;
}
