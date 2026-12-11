import { useEffect, useState } from 'react';
import { apiFetch } from '../api/client';
import { download } from '../api/download';

export const criteria = ['relevance', 'technical depth', 'structure', 'clarity'];

export default function Validation() {
  const [questions, setQuestions] = useState([]);
  const [index, setIndex] = useState(0);
  const [status, setStatus] = useState('');
  const [report, setReport] = useState(null);
  const question = questions[index];

  useEffect(() => {
    apiFetch('/validation/questions').then(setQuestions).catch(e => setStatus(e.message));
  }, []);

  async function submit(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    try {
      await apiFetch(`/validation/questions/${question.id}`, {
        method: 'POST',
        body: JSON.stringify({ raterName: form.get('raterName'), scores: criteria.map(name => Number(form.get(name))) }),
      });
      setIndex(index + 1);
      setStatus('Rating saved.');
    } catch (e) {
      setStatus(e.message);
    }
  }

  return <section className="glass-card">
    <h1>Human validation</h1>
    {question ? <form key={question.id} onSubmit={submit}>
      <h2>{question.question}</h2>
      <p>{question.answer}</p>
      <label>Rater name <input name="raterName" required maxLength={100} /></label>
      {criteria.map(name => <label key={name} style={{ display: 'block' }}>
        {name} <input name={name} type="number" min="0" max="10" step="0.1" required />
      </label>)}
      <button className="btn-primary">Save rating</button>
    </form> : <p>No more answers to rate.</p>}
    <p role="status">{status}</p>
    <button className="btn-secondary" onClick={() => apiFetch('/validation/report').then(setReport).catch(e => setStatus(e.message))}>View agreement</button>
    <button className="btn-secondary" onClick={() => download('/validation/report.csv', 'validation.csv').catch(e => setStatus(e.message))}>Export CSV</button>
    {report && <table><thead><tr>{['Criterion', 'Pairs', 'Pearson', 'Spearman', 'MAE', 'Kappa'].map(h => <th key={h}>{h}</th>)}</tr></thead>
      <tbody>{Object.entries(report).map(([name, a]) => <tr key={name}><th>{name}</th>
        {[a.n, a.pearson, a.spearman, a.meanAbsoluteError, a.kappa].map((v, i) => <td key={i}>{v == null ? '—' : i === 0 ? v : v.toFixed(3)}</td>)}</tr>)}</tbody>
    </table>}
  </section>;
}
