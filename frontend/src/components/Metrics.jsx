import { useEffect, useState } from 'react';
import { apiFetch } from '../api/client';
import { download } from '../api/download';

export default function Metrics() {
  const [data, setData] = useState(null);
  const [notice, setNotice] = useState('');
  useEffect(() => {
    apiFetch('/metrics').then(setData).catch(e => setNotice(e.message));
  }, []);
  return <section className="glass-card">
    <h1>Research metrics</h1>
    <button className="btn-secondary" onClick={() => download('/metrics/questions.csv', 'question-metrics.csv').catch(e => setNotice(e.message))}>Export question metrics</button>
    <button className="btn-secondary" onClick={() => download('/metrics/surveys.csv', 'surveys.csv').catch(e => setNotice(e.message))}>Export surveys</button>
    <p role="status">{notice}</p>
    {data && <>
      <h2>Latency</h2>
      <table><thead><tr>{['Operation and source', 'Calls', 'Transport failures', 'Mean ms', 'P95 ms'].map(x => <th key={x}>{x}</th>)}</tr></thead>
        <tbody>{Object.entries(data.latency).map(([name, l]) => <tr key={name}><th>{name}</th><td>{l.count}</td>
          <td>{l.failures}</td><td>{l.meanMs.toFixed(1)}</td><td>{l.p95Ms}</td></tr>)}</tbody>
      </table>
      {!Object.keys(data.latency).length && <p>No latency samples yet.</p>}
      <h2>Within-participant pre/post scores</h2>
      <table><thead><tr>{['Participant', 'Pre sessions', 'Pre mean', 'Post sessions', 'Post mean', 'Change'].map(x => <th key={x}>{x}</th>)}</tr></thead>
        <tbody>{data.prePost.map(p => <tr key={p.participantId}><th>{p.participantId}</th><td>{p.preCount}</td>
          <td>{p.preMean.toFixed(2)}</td><td>{p.postCount}</td><td>{p.postMean.toFixed(2)}</td><td>{p.change.toFixed(2)}</td></tr>)}</tbody>
      </table>
      {!data.prePost.length && <p>No participant has completed both phases yet.</p>}
    </>}
  </section>;
}
