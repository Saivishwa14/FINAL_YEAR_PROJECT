import { useEffect, useState } from 'react';
import { Link, useLocation, useParams } from 'react-router-dom';
import DeliveryTrend from './DeliveryTrend';
import StudySurvey from './StudySurvey';
import SessionRecordingPlayer from './SessionRecordingPlayer';
import { codingLanguages } from '../api/codingLanguages';
import { apiFetch } from '../api/client';

const scoreLabels = ['Answers the question', 'Explains the details', 'Organizes the answer', 'Easy to understand'];

function readArtifact(value) {
  try {
    const result = value ? JSON.parse(value) : null;
    return result && typeof result === 'object' ? result : null;
  } catch {
    return null;
  }
}

function scoreLevel(score) {
  if (score == null) return 'No score yet';
  if (score >= 8) return 'Strong';
  if (score >= 6) return 'Developing';
  return 'Needs practice';
}

export default function Feedback({ shared = false }) {
  const { id, token } = useParams();
  const recordingWarning = useLocation().state?.recordingWarning;
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [link, setLink] = useState('');
  const [sharing, setSharing] = useState(false);

  useEffect(() => {
    let active = true;
    const path = shared ? `/shared/${encodeURIComponent(token)}` : `/interviews/${id}/feedback`;
    apiFetch(path, { skipAuthRedirect: shared }).then(value => {
      if (active) setData(value);
    }).catch(e => { if (active) setError(e.message); });
    return () => { active = false; };
  }, [id, shared, token]);

  async function share(method) {
    setSharing(true);
    setNotice('');
    try {
      const response = await apiFetch(`/interviews/${id}/share`, { method });
      setLink(response ? new URL(`/shared/${response.token}`, location.origin).href : '');
      setNotice(response
        ? `Link expires ${new Date(response.expiresAt).toLocaleString()}. Any previous link was replaced.`
        : 'Share link revoked.');
    } catch (e) {
      setNotice(e.message);
    } finally {
      setSharing(false);
    }
  }

  if (error) return <p role="alert">{error}</p>;
  if (!data) return <p role="status">Loading feedback…</p>;
  const { interview, questions, referenceAnswers = {} } = data;
  const rubrics = questions.map(q => readArtifact(q.rubricJson))
    .filter(rubric => Array.isArray(rubric?.criteria) && rubric.criteria.length === scoreLabels.length
      && rubric.criteria.every(c => Number.isFinite(c?.score)));
  const averages = scoreLabels.map((_, i) => rubrics.length
    ? rubrics.reduce((sum, rubric) => sum + rubric.criteria[i].score, 0) / rubrics.length : null);

  return <div style={{ display: 'grid', gap: 24 }}>
    <section className="glass-card">
      {!shared && <Link to="/scores">Back to score dashboard</Link>}
      <h1>Interview feedback</h1>
      <p>{interview.type} · {interview.subject} · {interview.language || 'en-IN'}</p>
      <h2>{scoreLevel(interview.overallScore)}</h2>
      {interview.overallScore != null && <p>{Math.round(interview.overallScore * 10)} / 100 overall</p>}
      <p>{interview.feedback}</p>
      {!shared && interview.status === 'COMPLETED' && <div>
        <button className="btn-secondary" disabled={sharing} onClick={() => share('POST')}>Create mentor link</button>
        <button className="btn-secondary" disabled={sharing} onClick={() => share('DELETE')}>Revoke mentor link</button>
        {link && <label style={{ display: 'block' }}>Share link <input readOnly value={link} onFocus={e => e.target.select()} /></label>}
        <p role="status">{notice}</p>
      </div>}
    </section>
    {rubrics.length > 0 && <section className="glass-card">
      <h2>How your answers performed</h2>
      <div className="score-list">
        {scoreLabels.map((label, index) => <div key={label}>
          <div className="score-heading"><strong>{label}</strong><span>{scoreLevel(averages[index])} · {Math.round(averages[index] * 10)}/100</span></div>
          <progress aria-label={label} value={averages[index]} max={10} />
        </div>)}
      </div>
    </section>}
    <section className="glass-card">
      <h2>Delivery trend</h2>
      <DeliveryTrend labels={questions.map(q => `Question ${q.displayOrder}`)}
        points={questions.map(q => readArtifact(q.speechJson))} />
    </section>
    {!shared && recordingWarning && <p role="alert">Some recording clips could not be saved. Your evaluation is available.</p>}
    {!shared && <SessionRecordingPlayer interviewId={id} />}
    {questions.map(q => <QuestionFeedback key={q.id} question={q} reference={referenceAnswers[q.id]}
      type={interview.type.toUpperCase()} completed={interview.status === 'COMPLETED'} />)}
    {!shared && interview.status === 'COMPLETED' && <StudySurvey id={id} />}
  </div>;
}

function QuestionFeedback({ question: q, reference, type, completed }) {
  const storedRubric = readArtifact(q.rubricJson);
  const rubric = Array.isArray(storedRubric?.criteria) ? storedRubric : null;
  const star = readArtifact(q.starJson);
  const rewrite = readArtifact(q.rewriteJson);
  const speech = readArtifact(q.speechJson);
  return <section className="glass-card">
    <h2>Question {q.displayOrder}</h2>
    {q.difficulty && <span className="badge badge-primary">{q.difficulty}</span>}
    {q.score != null && <span className="badge badge-primary"> {scoreLevel(q.score)} · {Math.round(q.score * 10)}/100</span>}
    {q.fallbackUsed && <span className="badge badge-primary"> Rule-based fallback used</span>}
    <div className={type === 'CODING' ? 'result-pair coding-review' : 'result-pair'}>
      <div><h3>Interview question</h3><p>{q.questionText}</p>
        {type === 'CODING' && q.exampleInput != null && <>
          <h4>Sample input</h4><pre className="coding-output">{q.exampleInput}</pre>
          <h4>Expected output</h4><pre className="coding-output">{q.exampleOutput}</pre>
        </>}</div>
      <div><h3>Candidate response{codingLanguages[q.codingLanguage] ? ` · ${codingLanguages[q.codingLanguage].label}` : ''}</h3>{type === 'CODING' && q.candidateAnswer
        ? <pre className="coding-output">{q.candidateAnswer}</pre> : <p>{q.candidateAnswer || 'No answer recorded.'}</p>}</div>
      {completed && <div>
        <h3>{type === 'CODING' ? 'Reference solution · JavaScript' : type === 'APTITUDE' ? 'Correct answer and calculation' : ['TECHNICAL', 'GAPS'].includes(type) ? 'Reference answer' : 'Example answer'}</h3>
        {type === 'CODING' && reference ? <pre className="coding-output">{reference}</pre>
          : <p>{reference || 'No reference answer is available for this question.'}</p>}
      </div>}
    </div>
    {rewrite && <div><h3>{rewrite.checklist ? 'Improvement checklist' : 'Suggested rewrite'}</h3>
      <p style={{ whiteSpace: 'pre-wrap' }}>{rewrite.text}</p></div>}
    {rubric ? <details>
      <summary>What worked and what to improve</summary>
      <ul>{rubric.criteria.filter(Boolean).map((c, index) => <li key={c.name}><strong>{scoreLabels[index]} · {scoreLevel(c.score)}</strong> {c.reason}</li>)}</ul>
      {Array.isArray(rubric.strengths) && rubric.strengths.length > 0 && <p><strong>Strengths</strong> {rubric.strengths.join(' ')}</p>}
      {Array.isArray(rubric.weaknesses) && rubric.weaknesses.length > 0 && <p><strong>Areas to improve</strong> {rubric.weaknesses.join(' ')}</p>}
    </details> : q.evaluationFeedback && <p>{q.evaluationFeedback}</p>}
    {star && <div>
      <p>{['situation', 'task', 'action', 'result'].map(part => <span style={{ marginRight: 6 }} key={part}
        className={`badge ${star[part] ? 'badge-success' : 'badge-primary'}`}>{part} {star[part] ? '✓' : 'missing'}</span>)}</p>
      <p>{star.suggestion}</p>
    </div>}
    {speech && <div>
      <h3>Speaking pace and filler words</h3>
      <p>{speech.fillerCount ?? '—'} filler words {speech.fillerRate != null && `(${speech.fillerRate} per minute)`}</p>
      <p>{speech.wordsPerMinute == null ? 'Speaking pace unavailable' : `${speech.wordsPerMinute} words per minute`}
        {speech.paceBand && ` · ${{ slow: 'Below target', ideal: 'In target range', fast: 'Above target' }[speech.paceBand]} (110–160 words per minute)`}</p>
      {speech.longPauses != null && <p>{speech.longPauses} gaps over 2 seconds between speech recognition events</p>}
    </div>}
  </section>;
}
