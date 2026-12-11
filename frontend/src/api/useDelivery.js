import { useEffect, useRef, useState } from 'react';
import { ML_BASE } from './speech';

export function useDelivery(questionId) {
  const video = useRef(null);
  const capture = useRef(null);
  const permissionRequest = useRef(0);
  const [enabled, setEnabled] = useState(false);
  const [cameraStatus, setCameraStatus] = useState('');
  const [micLevel, setMicLevel] = useState(null);
  const counts = useRef({ frames: 0, aligned: 0, audio: 0, rms: 0 });
  const listening = useRef(false);

  useEffect(() => {
    counts.current = { frames: 0, aligned: 0, audio: 0, rms: 0 };
  }, [questionId]);

  function stop() {
    permissionRequest.current++;
    const current = capture.current;
    if (!current) return;
    capture.current = null;
    clearInterval(current.timer);
    current.abort.abort();
    current.stream.getTracks().forEach(track => track.stop());
    current.context?.close().catch(() => {});
  }

  useEffect(() => stop, []);

  async function start({ audio = true } = {}) {
    if (capture.current) return capture.current.stream;
    const request = ++permissionRequest.current;
    let stream;
    let context;
    try {
      if (!navigator.mediaDevices?.getUserMedia) throw new Error('Camera access requires localhost or HTTPS in a supported browser.');
      stream = await navigator.mediaDevices.getUserMedia({
        audio: audio ? { echoCancellation: true, noiseSuppression: true } : false,
        video: { width: { ideal: 640 }, height: { ideal: 480 }, frameRate: { ideal: 20 } },
      });
      if (permissionRequest.current !== request) {
        stream.getTracks().forEach(track => track.stop());
        return;
      }
      const hasAudio = stream.getAudioTracks().length > 0;
      let analyser;
      if (hasAudio && window.AudioContext) {
        try {
          context = new AudioContext();
          analyser = context.createAnalyser();
          context.createMediaStreamSource(stream).connect(analyser);
          context.resume().catch(() => {});
        } catch {
          analyser = null;
        }
      }
      const samples = analyser ? new Float32Array(analyser.fftSize) : null;
      const canvas = Object.assign(document.createElement('canvas'), { width: 320, height: 240 });
      const ctx = canvas.getContext('2d');
      const abort = new AbortController();
      let pending = false;
      const timer = setInterval(async () => {
        const measurement = counts.current;
        if (analyser) {
          analyser.getFloatTimeDomainData(samples);
          const rms = Math.sqrt(samples.reduce((sum, v) => sum + v * v, 0) / samples.length);
          setMicLevel(rms);
          if (listening.current) {
            measurement.rms += rms;
            measurement.audio++;
          }
        }
        if (!listening.current || !video.current?.videoWidth) return;
        if (pending) return;
        pending = true;
        try {
          ctx.drawImage(video.current, 0, 0, 320, 240);
          const response = await fetch(ML_BASE + '/analyze-frame', {
            method: 'POST', headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ image: canvas.toDataURL('image/jpeg', 0.7) }), signal: abort.signal,
          });
          if (!response.ok) throw new Error('FaceLandmarker measurement unavailable');
          const data = await response.json();
          if (data.measured && !data.simulated && listening.current && measurement === counts.current) {
            measurement.frames++;
            if (data.lookingTowardCamera) measurement.aligned++;
            setCameraStatus(data.faceDetected ? 'Measuring camera alignment' : 'No face detected');
          }
        } catch (e) {
          if (!abort.signal.aborted) setCameraStatus(e.message);
        } finally {
          pending = false;
        }
      }, 500);
      capture.current = { timer, stream, context, abort };
      if (video.current) video.current.srcObject = stream;
      setEnabled(true);
      setCameraStatus(hasAudio ? 'Camera and microphone active.' : 'Camera active without audio.');
      return stream;
    } catch (error) {
      stream?.getTracks().forEach(track => track.stop());
      context?.close().catch(() => {});
      setCameraStatus(error.message);
    }
  }

  function metrics() {
    const { frames, aligned, audio, rms } = counts.current;
    return { eyeContactPercent: frames ? 100 * aligned / frames : null, eyeContactSamples: frames,
      volumeRms: audio ? rms / audio : null, volumeSamples: audio };
  }

  return { video, enabled, cameraStatus, micLevel, start,
    stop: () => { stop(); setEnabled(false); setCameraStatus(''); setMicLevel(null); }, listening, metrics };
}
