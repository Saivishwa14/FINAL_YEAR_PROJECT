import { useEffect, useRef, useState } from 'react';
import { apiFetch } from './client';

function createRecorder(stream, audio) {
  const formats = audio
    ? ['video/webm;codecs=vp8,opus', 'video/webm;codecs=vp9,opus', 'video/mp4;codecs=avc1.42001f,mp4a.40.2']
    : ['video/webm;codecs=vp8', 'video/webm;codecs=vp9', 'video/mp4;codecs=avc1.42001f'];
  const mimeType = formats.find(format => MediaRecorder.isTypeSupported(format));
  const options = { videoBitsPerSecond: 220000 };
  if (audio) options.audioBitsPerSecond = 64000;
  if (mimeType) options.mimeType = mimeType;
  return new MediaRecorder(stream, options);
}

export function useSessionRecording(interviewId) {
  const current = useRef(null);
  const queue = useRef(Promise.resolve());
  const pendingStop = useRef(Promise.resolve());
  const failure = useRef(false);
  const [active, setActive] = useState(false);
  const [includesAudio, setIncludesAudio] = useState(false);
  const [notice, setNotice] = useState('');

  function save(blob) {
    const id = crypto.randomUUID();
    queue.current = queue.current.then(async () => {
      const form = new FormData();
      form.append('file', blob, 'session-clip');
      await apiFetch(`/me/session-recordings/${interviewId}/${id}`, {
        method: 'POST', body: form, signal: AbortSignal.timeout(30000), skipAuthRedirect: true,
      });
      if (!failure.current) setNotice('Recording clip saved.');
    }).catch(() => {
      failure.current = true;
      setNotice('A recording clip could not be saved. Check your connection and recording preference.');
    });
  }

  function stop() {
    const session = current.current;
    if (session) {
      current.current = null;
      setActive(false);
      clearTimeout(session.timer);
      pendingStop.current = session.finished ?? Promise.resolve();
      if (session.media?.state !== 'inactive') session.media?.stop();
    }
    return pendingStop.current.then(() => queue.current).then(() => !failure.current);
  }

  useEffect(() => () => { stop(); }, [interviewId]);

  function start(stream, { audio = true } = {}) {
    if (current.current) return;
    if (!stream || !window.MediaRecorder) {
      setNotice('Recording is unavailable in this browser.');
      return;
    }
    const audioTracks = stream.getAudioTracks().filter(track => track.readyState === 'live' && track.enabled);
    if (audio && audioTracks.length === 0) {
      setNotice('No live microphone is available. Check browser microphone permission and try again.');
      return;
    }
    const mediaStream = new MediaStream([...stream.getVideoTracks(), ...(audio ? audioTracks : [])]);
    const session = { stream };
    current.current = session;
    function segment() {
      try {
        const media = createRecorder(mediaStream, audio);
        let size = 0;
        let failed = false;
        const chunks = [];
        session.media = media;
        session.finished = new Promise(resolve => {
          media.ondataavailable = ({ data }) => {
            size += data.size;
            if (data.size && size <= 8_000_000) chunks.push(data);
            if (size >= 7_000_000 && media.state !== 'inactive') media.stop();
          };
          media.onerror = () => {
            failed = true;
            failure.current = true;
            setNotice('Recording stopped after a media error.');
          };
          media.onstop = () => {
            clearTimeout(session.timer);
            if (!failed && size <= 8_000_000 && chunks.length) {
              const type = chunks[0].type || media.mimeType;
              save(new Blob(chunks, { type }));
            }
            if (size > 8_000_000) {
              failure.current = true;
              setNotice('A recording clip exceeded the size limit.');
            }
            resolve();
            if (current.current === session) {
              if (!failed && mediaStream.getTracks().every(track => track.readyState === 'live')) segment();
              else {
                current.current = null;
                setActive(false);
                if (!failed) setNotice('Recording stopped because a camera or microphone disconnected.');
              }
            }
          };
        });
        media.start(1000);
        session.timer = setTimeout(() => { if (media.state !== 'inactive') media.stop(); }, 150000);
        setActive(true);
        setIncludesAudio(audio);
      } catch (error) {
        current.current = null;
        setActive(false);
        failure.current = true;
        setNotice(error.message);
      }
    }
    setNotice('');
    segment();
  }

  return { active, includesAudio, notice, start, stop };
}
