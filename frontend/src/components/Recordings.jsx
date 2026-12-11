import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { apiFetch } from '../api/client';
import SessionRecordingPlayer from './SessionRecordingPlayer';

export default function Recordings() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    const request = new AbortController();
    const options = { signal: request.signal };
    Promise.all([apiFetch('/me/session-recordings', options), apiFetch('/interviews/history', options)])
      .then(([clips, interviews]) => setData({ clips, interviews }))
      .catch(err => { if (!request.signal.aborted) setError(err.message); });
    return () => request.abort();
  }, []);

  const grouped = new Map();
  for (const clip of data?.clips ?? []) {
    if (!grouped.has(clip.interviewId)) grouped.set(clip.interviewId, []);
    grouped.get(clip.interviewId).unshift(clip);
  }
  const interviews = new Map(data?.interviews.map(interview => [interview.id, interview]));

  return <div className="score-list">
    <section className="glass-card">
      <h1>My recordings</h1>
      <p>Play or download camera clips from your interviews.</p>
      {!data && !error && <p role="status">Loading recordings…</p>}
      {error && <p role="alert">{error}</p>}
      {data && grouped.size === 0 && <p>Start camera recording during an interview to save your first clip. <Link to="/">Go to practice</Link></p>}
    </section>
    {[...grouped].map(([id, clips]) => {
      const interview = interviews.get(id);
      const title = interview ? `${interview.subject || interview.type} · ${new Date(interview.createdAt).toLocaleDateString()}` : `Interview ${id}`;
      return <SessionRecordingPlayer key={id} interviewId={id} initialClips={clips} title={title} />;
    })}
  </div>;
}
