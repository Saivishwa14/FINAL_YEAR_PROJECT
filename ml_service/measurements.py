import math
import re

FILLERS = re.compile(r"\byou\s+know\b|\b(?:um|uh|like|basically|actually|so)\b", re.IGNORECASE)


def analyze_speech(text, duration_seconds=None, event_times=None):
    words = len(text.split())
    filler_count = len(FILLERS.findall(text))
    minutes = duration_seconds / 60 if duration_seconds and math.isfinite(duration_seconds) and duration_seconds > 0 else None
    wpm = round(words / minutes, 1) if minutes else None
    pauses = None if event_times is None or len(event_times) < 2 else sum(
        end - start > 2 for start, end in zip(event_times, event_times[1:])
    )
    return {
        "wordCount": words,
        "fillerCount": filler_count,
        "fillerRate": round(filler_count / minutes, 1) if minutes else None,
        "wordsPerMinute": wpm,
        "longPauses": pauses,
        "paceBand": None if wpm is None else "slow" if wpm < 110 else "fast" if wpm > 160 else "ideal",
        "fluency": round(100 * max(0, words - filler_count) / words, 1) if words and minutes else None,
        "pauseSource": "recognition_event_gaps" if pauses is not None else None,
        "simulated": False,
    }


def ats_score(resume, job_description):
    from sklearn.feature_extraction.text import TfidfVectorizer
    from sklearn.metrics.pairwise import cosine_similarity

    vectorizer = TfidfVectorizer(stop_words="english",
                                 token_pattern=r"(?u)(?<!\w)(?:\.[^\W_]\w*|[^\W_]\w*(?:[.-][^\W_]\w*)*(?:\+\+|#)?)")
    try:
        vectors = vectorizer.fit_transform([resume, job_description])
    except ValueError as error:
        if "empty vocabulary" not in str(error):
            raise
        return {"matchPercent": 0, "matchedKeywords": [], "missingKeywords": []}
    terms = vectorizer.get_feature_names_out()
    resume_indices = set(vectors[0].indices)
    ranked = sorted(zip(vectors[1].indices, vectors[1].data), key=lambda pair: (-pair[1], terms[pair[0]]))
    return {
        "matchPercent": round(float(cosine_similarity(vectors[0], vectors[1])[0, 0]) * 100, 2),
        "matchedKeywords": [terms[i] for i, _ in ranked if i in resume_indices],
        "missingKeywords": [terms[i] for i, _ in ranked if i not in resume_indices],
    }
