import { useState } from 'react';
import { apiFetch } from '../api/client';

const statements = [
  'The feedback was useful.',
  'The feedback accurately reflected my answers.',
  'The feedback was clear.',
  'I feel more confident about interviews.',
  'I would use InterviewIQ again.',
];

export default function StudySurvey({ id }) {
  const [notice, setNotice] = useState('');
  const [saving, setSaving] = useState(false);
  const [saved, setSaved] = useState(false);
  async function submit(event) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    setSaving(true);
    try {
      await apiFetch(`/interviews/${id}/survey`, { method: 'POST',
        body: JSON.stringify({ scores: statements.map((_, i) => Number(fields.get(String(i)))) }) });
      setSaved(true);
      setNotice('Survey saved.');
    } catch (e) {
      setNotice(e.message);
    } finally {
      setSaving(false);
    }
  }

  return <section className="glass-card">
    <h2>Session survey</h2>
    {!saved && <form onSubmit={submit} style={{ display: 'grid', gap: 12 }}>
      {statements.map((question, index) => <label key={question} style={{ display: 'flex', gap: 8, flexWrap: 'wrap' }}>
        {question}<select required name={String(index)} defaultValue="">
          <option value="" disabled>Select</option>
          {['Strongly disagree', 'Disagree', 'Neutral', 'Agree', 'Strongly agree'].map((name, value) =>
            <option value={value + 1} key={name}>{value + 1} — {name}</option>)}
        </select>
      </label>)}
      <button className="btn-primary" disabled={saving}>Submit survey</button>
    </form>}
    <p role="status">{notice}</p>
  </section>;
}
