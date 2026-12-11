import { useEffect, useRef, useState } from 'react';
import { useNavigate, useParams } from 'react-router-dom';
import { apiFetch } from '../api/client';
import { speechMetrics } from '../api/speech';
import { useDelivery } from '../api/useDelivery';
import { useSessionRecording } from '../api/useSessionRecording';
import CodingWorkspace from './CodingWorkspace';

export default function InterviewSession() {
  const { id } = useParams();
  const navigate = useNavigate();
  const [report, setReport] = useState(null);
  const [transcript, setTranscript] = useState('');
  const [listening, setListening] = useState(false);
  const [busy, setBusy] = useState(false);
  const [consenting, setConsenting] = useState(false);
  const [status, setStatus] = useState('');
  const [codingLanguage, setCodingLanguage] = useState('javascript');
  const [cameraOnly, setCameraOnly] = useState(false);
  const recognition = useRef(null);
  const speech = useRef({ duration: 0, start: null, times: [], phrases: [] });
  const consent = useRef(null);

  useEffect(() => {
    apiFetch(`/interviews/${id}/feedback`).then(setReport).catch(e => setStatus(e.message));
    return () => {
      recognition.current?.abort();
      window.speechSynthesis?.cancel();
    };
  }, [id]);

  const question = report?.questions.find(q => q.score == null);
  const delivery = useDelivery(question?.id);
  const recording = useSessionRecording(id);
  const coding = report?.interview.type === 'CODING';

  async function startRecording() {
    if (!window.MediaRecorder) return setStatus('This browser does not support camera recording.');
    if (!window.confirm(`Save a private ${cameraOnly ? 'camera-only' : 'camera and microphone'} recording of this interview? This enables recording storage in Privacy.`)) return;
    setConsenting(true);
    setStatus('');
    try {
      consent.current = await apiFetch('/me/privacy', { method: 'PUT',
        body: JSON.stringify({ storeRecordings: true, mediaConsent: true }) });
      if (delivery.enabled && !recording.active && !listening) delivery.stop();
      const stream = await delivery.start({ audio: !cameraOnly });
      if (stream) recording.start(stream, { audio: !cameraOnly });
    } catch (error) {
      setStatus(error.message);
    } finally {
      setConsenting(false);
    }
  }
  function stopClock() {
    if (speech.current.start != null) {
      speech.current.duration += (performance.now() - speech.current.start) / 1000;
      speech.current.start = null;
    }
  }

  async function allowMedia() {
    if (consent.current) return consent.current;
    if (!window.confirm('Allow microphone or webcam use? Dictation uses the browser speech provider. When camera analysis is enabled, frames are processed by the configured ML service. Recording storage is controlled in Privacy.')) return null;
    setConsenting(true);
    try {
      consent.current = await apiFetch('/me/privacy', { method: 'PUT', body: JSON.stringify({ mediaConsent: true }) });
      return consent.current;
    } catch (error) {
      setStatus(error.message);
      return null;
    } finally {
      setConsenting(false);
    }
  }

  async function listen() {
    const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
    if (!Recognition) return setStatus('Speech recognition is unavailable. You can type your answer.');
    const settings = await allowMedia();
    if (!settings) return;
    window.speechSynthesis?.cancel();
    const session = new Recognition();
    session.continuous = true;
    session.lang = 'en-IN';
    session.onstart = () => {
      speech.current.start = performance.now();
      setListening(true);
      delivery.listening.current = true;
    };
    session.onresult = event => {
      for (let i = event.resultIndex; i < event.results.length; i++) {
        if (!event.results[i].isFinal) continue;
        const phrase = event.results[i][0].transcript.trim();
        const segment = speech.current;
        if (segment.start == null || !phrase) continue;
        segment.times.push(segment.duration + Math.max(0, event.timeStamp - segment.start) / 1000);
        segment.phrases.push(phrase);
        setTranscript(value => [value, phrase].filter(Boolean).join(' '));
      }
    };
    session.onerror = event => setStatus(`Speech recognition: ${event.error}. You can type your answer.`);
    session.onend = () => {
      stopClock();
      setListening(false);
      delivery.listening.current = false;
    };
    recognition.current = session;
    try {
      session.start();
      setStatus('');
    } catch (error) {
      setStatus(error.message);
    }
  }

  function speak() {
    if (!question || !window.speechSynthesis) return;
    const utterance = new SpeechSynthesisUtterance(question.questionText);
    utterance.lang = 'en-IN';
    window.speechSynthesis.cancel();
    window.speechSynthesis.speak(utterance);
  }

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setStatus('');
    try {
      if (question) {
        const timing = speech.current;
        const spokenText = timing.phrases.join(' ');
        const metrics = coding ? {} : await speechMetrics(spokenText || transcript, spokenText ? timing.duration : null, timing.times);
        await apiFetch(`/interviews/${id}/submit-answer`, {
          method: 'POST', body: JSON.stringify({ questionId: question.id, answer: transcript, speech: { ...metrics, ...delivery.metrics() },
            codingLanguage: coding ? codingLanguage : undefined }),
        });
        const updated = await apiFetch(`/interviews/${id}/feedback`);
        setReport(updated);
        setTranscript('');
        speech.current = { duration: 0, start: null, times: [], phrases: [] };
        if (updated.questions.some(q => q.score == null)) return;
      }
      await apiFetch(`/interviews/${id}/complete`, { method: 'POST' });
      const saved = await recording.stop();
      navigate(`/feedback/${id}`, { state: { recordingWarning: !saved } });
    } catch (error) {
      setStatus(error.message);
    } finally {
      setBusy(false);
    }
  }

  if (!report) return <p role="status">{status || 'Loading interview…'}</p>;
  return <section className="glass-card">
    <h1>{report.interview.type} interview</h1>
    {question && <>
      <p>Question {question.displayOrder} of 5 {question.difficulty && <span className="badge badge-primary">{question.difficulty}</span>}</p>
      <h2>{question.questionText}</h2>
      <button className="btn-secondary" onClick={speak} disabled={listening || busy}>Read question aloud</button>
      <div>
        <video ref={delivery.video} autoPlay muted playsInline hidden={!delivery.enabled} style={{ width: 240, borderRadius: 12 }} />
        <button className="btn-secondary" disabled={listening || busy || consenting || recording.active} onClick={delivery.enabled ? delivery.stop
          : async () => { if (await allowMedia()) await delivery.start(); }}>
          {delivery.enabled ? 'Disable camera and audio measurement' : 'Enable camera and audio measurement'}
        </button>
        <label style={{ display: 'block' }}><input type="checkbox" checked={cameraOnly}
          disabled={recording.active || consenting || busy || listening} onChange={e => setCameraOnly(e.target.checked)} /> Camera only</label>
        <button className="btn-secondary" disabled={busy || consenting || listening}
          onClick={recording.active ? () => recording.stop() : startRecording}>
          {recording.active ? 'Stop camera recording' : 'Start camera recording'}
        </button>
        {recording.active && <strong> Recording {recording.includesAudio ? 'camera and microphone' : 'camera only'}</strong>}
        {recording.active && recording.includesAudio && delivery.micLevel != null && <div className="mic-meter">
          <label>Microphone level <meter min={0} max={1} value={Math.min(1, delivery.micLevel * 5)} /></label>
        </div>}
        <p role="status">{delivery.cameraStatus}</p>
        <p role="status">{recording.notice}</p>
      </div>
    </>}
    <form onSubmit={submit}>
      {question && (coding ? <CodingWorkspace key={question.id} question={question} code={transcript}
        onChange={setTranscript} disabled={busy} language={codingLanguage} onLanguageChange={setCodingLanguage} /> : <>
        <label>Your answer<textarea rows={9} maxLength={3000} value={transcript} disabled={busy || listening}
          onChange={e => setTranscript(e.target.value)} style={{ display: 'block', width: '100%' }} /></label>
        <button type="button" className="btn-secondary" disabled={busy || consenting}
          onClick={listening ? () => recognition.current?.stop() : listen}>{listening ? 'Stop dictation' : 'Dictate answer'}</button>
      </>)}
      <button className="btn-primary" disabled={busy || listening}>{busy ? 'Evaluating…' : question ? 'Submit answer' : 'Complete interview'}</button>
    </form>
    <p role="status">{status}</p>
  </section>;
}
