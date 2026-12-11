import base64
import binascii
import math
import os
from functools import lru_cache
from threading import Lock

from flask import Flask, jsonify, request
from flask_cors import CORS

from measurements import analyze_speech, ats_score
from vision import look_toward_camera

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = 1_000_000
CORS(app, origins=os.getenv("ML_ALLOWED_ORIGINS", "http://localhost:5173,http://127.0.0.1:5173").split(","))
model_lock = Lock()


@lru_cache(maxsize=1)
def landmarker():
    import mediapipe as mp
    from mediapipe.tasks import python
    from mediapipe.tasks.python import vision

    options = vision.FaceLandmarkerOptions(
        base_options=python.BaseOptions(model_asset_path=os.environ["FACE_LANDMARKER_MODEL"]),
        num_faces=1,
    )
    return mp, vision.FaceLandmarker.create_from_options(options)


@app.get("/api/health")
def health():
    return jsonify(status="healthy", faceModelConfigured=bool(os.getenv("FACE_LANDMARKER_MODEL")))


@app.post("/api/analyze-frame")
def frame():
    if not os.getenv("FACE_LANDMARKER_MODEL"):
        return jsonify(measured=False, simulated=False, error="FaceLandmarker model is unavailable"), 503
    data = request.get_json(silent=True) or {}
    try:
        import cv2
        import numpy as np

        raw = base64.b64decode(data.get("image", "").split(",")[-1], validate=True)
        picture = cv2.imdecode(np.frombuffer(raw, np.uint8), cv2.IMREAD_COLOR)
        if picture is None:
            raise ValueError("Invalid image")
        with model_lock:
            mp, detector = landmarker()
            image = mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(picture, cv2.COLOR_BGR2RGB))
            faces = detector.detect(image).face_landmarks
        return jsonify(measured=True, simulated=False, faceDetected=bool(faces),
                       lookingTowardCamera=look_toward_camera(faces[0]) if faces else False)
    except (binascii.Error, ValueError, TypeError, AttributeError):
        return jsonify(error="Invalid image or FaceLandmarker model"), 400
    except (ImportError, OSError, RuntimeError):
        app.logger.exception("FaceLandmarker unavailable")
        return jsonify(measured=False, simulated=False, error="FaceLandmarker is unavailable"), 503


@app.post("/api/analyze-speech")
def speech():
    data = request.get_json(silent=True) or {}
    text = data.get("text")
    if not isinstance(text, str):
        return jsonify(error="Expected a transcript"), 400
    try:
        duration = data.get("durationSeconds")
        times = data.get("eventTimes")
        if times is not None and (not isinstance(times, list) or any(
            not isinstance(t, (int, float)) or not math.isfinite(t) or t < 0 for t in times
        ) or times != sorted(times)):
            raise ValueError("Expected ordered timestamps")
        return jsonify(analyze_speech(text, float(duration) if duration is not None else None, times))
    except (ValueError, TypeError):
        return jsonify(error="Invalid duration or timestamps"), 400


@app.post("/api/ats-score")
def score_resume():
    data = request.get_json(silent=True) or {}
    resume, job = data.get("resume"), data.get("jobDescription")
    if any(not isinstance(value, str) or not value.strip() or len(value) > 100000 for value in (resume, job)):
        return jsonify(error="Provide a resume and job description, each under 100,000 characters."), 400
    return jsonify(ats_score(resume, job))


if __name__ == "__main__":
    app.run(host=os.environ.get("ML_HOST", "127.0.0.1"), port=int(os.environ.get("PORT", 5000)), debug=False)
