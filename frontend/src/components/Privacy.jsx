import { useEffect, useState } from 'react';
import { apiFetch } from '../api/client';
import { download } from '../api/download';

export default function Privacy() {
  const [settings, setSettings] = useState(null);
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(false);
  useEffect(() => {
    apiFetch('/me/privacy').then(setSettings).catch(e => setStatus(e.message));
  }, []);
  async function run(action, success) {
    setBusy(true);
    setStatus('');
    try {
      await action();
      setStatus(success);
    } catch (e) {
      setStatus(e.message);
    } finally {
      setBusy(false);
    }
  }
  return <section className="glass-card">
    <h1>Privacy</h1>
    {settings && <>
      <p>Media consent {settings.mediaConsentAt ? new Date(settings.mediaConsentAt).toLocaleString() : 'has not been granted'}</p>
      <label><input type="checkbox" checked={settings.storeRecordings} disabled={busy} onChange={e => {
        const storeRecordings = e.target.checked;
        run(async () => setSettings(await apiFetch('/me/privacy', { method: 'PUT',
          body: JSON.stringify({ storeRecordings }) })), 'Preference saved.');
      }} /> Store interview recordings</label>
      <p>Turning storage off deletes previously stored recordings. Camera analysis sends individual frames to the configured ML service for immediate processing.</p>
    </>}
    <button className="btn-secondary" disabled={busy} onClick={() => run(() => download('/me/export',
      'interviewiq-data.json', 'application/json'), 'Export ready.')}>Export my data</button>
    <button className="btn-secondary" disabled={busy} onClick={() => {
      if (window.confirm('Permanently delete your resumes, recordings and interviews?')) {
        run(() => apiFetch('/me/data', { method: 'DELETE' }), 'Your interview data was deleted.');
      }
    }}>Delete my data</button>
    <p role="status">{status}</p>
  </section>;
}
