export const ML_BASE = import.meta.env.VITE_ML_BASE_URL || 'http://localhost:5000/api';

export function localSpeech(text, durationSeconds, eventTimes) {
  const wordCount = text.trim().split(/\s+/u).filter(Boolean).length;
  const fillerCount = [...text.matchAll(/\byou\s+know\b|\b(?:um|uh|like|basically|actually|so)\b/giu)].length;
  const minutes = durationSeconds > 0 ? durationSeconds / 60 : null;
  const rounded = value => Math.round(value * 10) / 10;
  const wordsPerMinute = minutes ? rounded(wordCount / minutes) : null;
  const longPauses = eventTimes?.length > 1 ? eventTimes.slice(1).filter((t, i) => t - eventTimes[i] > 2).length : null;
  return {
    wordCount, fillerCount, wordsPerMinute, longPauses,
    fillerRate: minutes ? rounded(fillerCount / minutes) : null,
    paceBand: wordsPerMinute == null ? null : wordsPerMinute < 110 ? 'slow' : wordsPerMinute > 160 ? 'fast' : 'ideal',
    fluency: minutes && wordCount ? rounded(100 * (wordCount - fillerCount) / wordCount) : null,
    pauseSource: longPauses == null ? null : 'recognition_event_gaps',
    simulated: false,
  };
}

export async function speechMetrics(text, durationSeconds, eventTimes) {
  try {
    const response = await fetch(ML_BASE + '/analyze-speech', {
      method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ text, durationSeconds, eventTimes }),
      signal: AbortSignal.timeout(2500),
    });
    if (!response.ok) throw new Error('Speech service unavailable');
    return await response.json();
  } catch {
    return localSpeech(text, durationSeconds, eventTimes);
  }
}
