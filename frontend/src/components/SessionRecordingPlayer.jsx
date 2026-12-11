import { useEffect, useState } from 'react';
import { apiFetch } from '../api/client';

export default function SessionRecordingPlayer({ interviewId, initialClips, title = 'Session recording' }) {
  const [clips, setClips] = useState([]);
  const [media, setMedia] = useState(null);
  const [message, setMessage] = useState('');
  const [loading, setLoading] = useState(false);

  useEffect(() => {
    if (initialClips) return;
    const request = new AbortController();
    apiFetch(`/me/session-recordings/interviews/${interviewId}`, { signal: request.signal })
      .then(setClips).catch(error => { if (error.name !== 'AbortError') setMessage(error.message); });
    return () => request.abort();
  }, [interviewId, initialClips]);

  useEffect(() => () => { if (media) URL.revokeObjectURL(media.url); }, [media]);

  async function play(clip) {
    setLoading(true);
    setMessage('');
    try {
      const blob = await apiFetch(`/me/session-recordings/${clip.id}`, { responseType: 'blob' });
      setMedia({ url: URL.createObjectURL(blob), type: clip.mimeType, id: clip.id });
    } catch (error) {
      setMessage(error.message);
    } finally {
      setLoading(false);
    }
  }

  const visibleClips = initialClips ?? clips;
  if (!visibleClips.length && !message) return null;
  const extension = media?.type.split('/')[1];
  return <section className="glass-card">
    <h2>{title}</h2>
    <p>Clips play in the order they were recorded.</p>
    <ol>{visibleClips.map((clip, index) => <li key={clip.id}>
      <button className="btn-secondary" onClick={() => play(clip)} disabled={loading || media?.id === clip.id}>
        Play clip {index + 1}
      </button>
    </li>)}</ol>
    {media && <div>
      {media.type.startsWith('audio/') ? <audio key={media.id} controls autoPlay src={media.url} />
        : <video key={media.id} controls autoPlay playsInline src={media.url} style={{ maxWidth: '100%', width: 520 }} />}
      <div><a href={media.url} download={`interview-${interviewId}-${media.id}.${extension}`}>Download this clip</a></div>
    </div>}
    {message && <p role="alert">{message}</p>}
  </section>;
}
