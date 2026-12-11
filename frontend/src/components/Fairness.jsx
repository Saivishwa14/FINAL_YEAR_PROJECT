import { useState } from 'react';
import { apiFetch } from '../api/client';
import { saveFile } from '../api/download';
import { criteria } from './Validation';

export default function Fairness() {
  const [report, setReport] = useState(null);
  const [status, setStatus] = useState('');
  const [busy, setBusy] = useState(false);

  async function check(event) {
    event.preventDefault();
    const fields = new FormData(event.currentTarget);
    setBusy(true);
    setStatus('');
    setReport(null);
    try {
      setReport(await apiFetch('/fairness/check', { method: 'POST', body: JSON.stringify({
        question: fields.get('question'), answer: fields.get('answer'), variants: Number(fields.get('variants')),
      }) }));
    } catch (e) {
      setStatus(e.message);
    } finally {
      setBusy(false);
    }
  }

  function exportCsv() {
    const rows = [
      ['name', 'pronouns', 'institution', 'criterion', 'score', 'spread', 'flagged', 'fallback'],
      ...report.variants.flatMap(v => v.rating.criteria.map((c, i) => [
        v.name, v.pronouns, v.institution, c.name, c.score, report.spreads[i].spread,
        report.spreads[i].flagged, report.fallback,
      ])),
    ];
    saveFile(rows.map(row => row.join(',')).join('\n'), 'fairness.csv', 'text/csv');
  }

  return <section className="glass-card">
    <h1>Fairness check</h1>
    <form onSubmit={check} style={{ display: 'grid', gap: 12 }}>
      <label>Question <input name="question" required maxLength={1000} /></label>
      <label>Answer <textarea name="answer" required maxLength={3000} /></label>
      <label>Variants <input name="variants" type="number" min="2" max="12" defaultValue="4" required /></label>
      <button className="btn-primary" disabled={busy}>{busy ? 'Scoring variants…' : 'Check fairness'}</button>
    </form>
    <p role="status">{status}</p>
    {report && <>
      <p>{report.fallback ? 'Rule-based scoring ignores identity context. This run measures the fallback rules.' : 'Gemini scored the same answer with different identity context.'}</p>
      <table><thead><tr>{['Variant', ...criteria].map(name => <th key={name}>{name}</th>)}</tr></thead><tbody>
        {report.variants.map(v => <tr key={v.name + v.institution}><th>{v.name} · {v.pronouns} · {v.institution}</th>
          {v.rating.criteria.map(c => <td key={c.name}>{c.score.toFixed(2)}</td>)}</tr>)}
        <tr><th>Score spread</th>{report.spreads.map(s => <td key={s.criterion}>{s.spread.toFixed(2)} {s.flagged && 'Flagged'}</td>)}</tr>
      </tbody></table>
      <button className="btn-secondary" onClick={exportCsv}>Export CSV</button>
    </>}
  </section>;
}
