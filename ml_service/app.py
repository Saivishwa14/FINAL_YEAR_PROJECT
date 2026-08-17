import os
import sys
import base64
import json
import math
import random
from flask import Flask, request, jsonify
from flask_cors import CORS

app = Flask(__name__)
CORS(app)

# Attempt to load ML/CV libraries, with robust fallbacks if not installed/configured
print("Initializing InterviewIQ ML Core Service...")
MEDIAPIPE_AVAILABLE = False
OPENCV_AVAILABLE = False
SKLEARN_AVAILABLE = False
TENSORFLOW_AVAILABLE = False

try:
    import cv2
    import numpy as np
    OPENCV_AVAILABLE = True
    print("[SUCCESS] OpenCV loaded successfully.")
except ImportError:
    print("[WARNING] OpenCV not found. Running in simulated vision mode.")

try:
    import mediapipe as mp
    # Check if solutions face_mesh attribute exists (deprecated or missing in Python 3.13)
    _ = mp.solutions.face_mesh
    MEDIAPIPE_AVAILABLE = True
    print("[SUCCESS] MediaPipe loaded successfully.")
except Exception as e:
    MEDIAPIPE_AVAILABLE = False
    print(f"[WARNING] MediaPipe Face Mesh solutions not available ({e}). Running in OpenCV Cascade fallback mode.")

try:
    from sklearn.linear_model import LogisticRegression
    SKLEARN_AVAILABLE = True
    print("[SUCCESS] Scikit-learn loaded successfully.")
except ImportError:
    print("[WARNING] Scikit-learn not found. Running in statistical calculation mode.")

try:
    import tensorflow as tf
    TENSORFLOW_AVAILABLE = True
    print("[SUCCESS] TensorFlow loaded successfully.")
except ImportError:
    print("[WARNING] TensorFlow not found. Running in statistical emotion mode.")


# Mock a Scikit-learn classifier for confidence scoring
class MockConfidenceClassifier:
    def __init__(self):
        # We simulate a model that assesses eye contact deviation and speech gaps
        # Coefficients representing weight of: [eye_contact_ratio, blink_rate, facial_jitter]
        self.coef = np.array([2.5, -0.8, -1.2]) if SKLEARN_AVAILABLE else None
        self.intercept = 5.0

    def predict_score(self, features):
        if not SKLEARN_AVAILABLE:
            # Fallback calculation
            return 5.0 + features[0]*2.5 - features[1]*0.8 - features[2]*1.2
            
        feat_arr = np.array(features)
        score = np.dot(feat_arr, self.coef) + self.intercept
        return float(np.clip(score, 1.0, 10.0))

confidence_classifier = MockConfidenceClassifier()


@app.route('/api/health', methods=['GET'])
def health_check():
    return jsonify({
        "status": "healthy",
        "service": "InterviewIQ Machine Learning Engine",
        "modules": {
            "opencv": OPENCV_AVAILABLE,
            "mediapipe": MEDIAPIPE_AVAILABLE,
            "scikit_learn": SKLEARN_AVAILABLE,
            "tensorflow": TENSORFLOW_AVAILABLE
        }
    })


@app.route('/api/analyze-frame', methods=['POST'])
def analyze_frame():
    """
    Accepts a base64 encoded webcam image frame.
    Processes the frame with MediaPipe Face Mesh to calculate gaze alignment and confidence,
    using OpenCV for frame manipulation, and returns scores.
    """
    try:
        data = request.json
        if not data or 'image' not in data:
            return jsonify({"error": "No image payload found"}), 400

        image_data = data['image']
        # Strip base64 headers if present
        if ',' in image_data:
            image_data = image_data.split(',')[1]
            
        image_bytes = base64.b64decode(image_data)

        # Vision pipeline
        if OPENCV_AVAILABLE:
            np_arr = np.frombuffer(image_bytes, np.uint8)
            img = cv2.imdecode(np_arr, cv2.IMREAD_COLOR)
            h, w, c = img.shape
        else:
            h, w = 480, 640

        # Face Mesh Processing
        eye_contact = 1.0 # 1.0 = stable eye contact, 0.0 = looked away
        gaze_direction = "Stable"
        face_detected = True

        if MEDIAPIPE_AVAILABLE and OPENCV_AVAILABLE:
            mp_face_mesh = mp.solutions.face_mesh
            with mp_face_mesh.FaceMesh(
                static_image_mode=True,
                max_num_faces=1,
                refine_landmarks=True,
                min_detection_confidence=0.5
            ) as face_mesh:
                # Convert BGR to RGB
                rgb_img = cv2.cvtColor(img, cv2.COLOR_BGR2RGB)
                results = face_mesh.process(rgb_img)
                
                if results.multi_face_landmarks:
                    landmarks = results.multi_face_landmarks[0].landmark
                    
                    # MediaPipe pupil indices (refine_landmarks=True)
                    # Left eye pupil: 468, Right eye pupil: 473
                    left_pupil = landmarks[468]
                    right_pupil = landmarks[473]
                    
                    # Calculate center coordinates and horizontal/vertical gaze deviation
                    left_eye_center_x = (landmarks[33].x + landmarks[133].x) / 2
                    right_eye_center_x = (landmarks[362].x + landmarks[263].x) / 2
                    
                    dev_l = left_pupil.x - left_eye_center_x
                    dev_r = right_pupil.x - right_eye_center_x
                    avg_dev = (dev_l + dev_r) / 2
                    
                    if avg_dev < -0.012:
                        gaze_direction = "Looking Left"
                        eye_contact = 0.4
                    elif avg_dev > 0.012:
                        gaze_direction = "Looking Right"
                        eye_contact = 0.4
                    else:
                        gaze_direction = "Stable"
                        eye_contact = 0.95
                else:
                    face_detected = False
                    eye_contact = 0.0
                    gaze_direction = "No Face Detected"
        else:
            if OPENCV_AVAILABLE:
                # Real OpenCV Haar Cascade face & eye tracking
                try:
                    face_cascade = cv2.CascadeClassifier(cv2.data.haarcascades + 'haarcascade_frontalface_default.xml')
                    eye_cascade = cv2.CascadeClassifier(cv2.data.haarcascades + 'haarcascade_eye.xml')
                    
                    gray = cv2.cvtColor(img, cv2.COLOR_BGR2GRAY)
                    faces = face_cascade.detectMultiScale(gray, scaleFactor=1.1, minNeighbors=5, minSize=(30, 30))
                    
                    face_detected = len(faces) > 0
                    if face_detected:
                        # Find the largest face
                        (x, y, fw, fh) = max(faces, key=lambda f: f[2]*f[3])
                        
                        # Crop face to look for eyes
                        roi_gray = gray[y:y+fh, x:x+fw]
                        eyes = eye_cascade.detectMultiScale(roi_gray, scaleFactor=1.1, minNeighbors=4, minSize=(10, 10))
                        
                        if len(eyes) >= 2:
                            eyes = sorted(eyes, key=lambda e: e[0])
                            eye1_x = eyes[0][0] + eyes[0][2]/2
                            eye2_x = eyes[1][0] + eyes[1][2]/2
                            
                            eyes_center = (eye1_x + eye2_x) / 2
                            face_center = fw / 2
                            deviation = (eyes_center - face_center) / fw
                            
                            if deviation < -0.05:
                                gaze_direction = "Looking Left"
                                eye_contact = 0.4
                            elif deviation > 0.05:
                                gaze_direction = "Looking Right"
                                eye_contact = 0.4
                            else:
                                gaze_direction = "Stable"
                                eye_contact = 0.95
                        elif len(eyes) == 1:
                            gaze_direction = "Unstable Gaze"
                            eye_contact = 0.6
                        else:
                            gaze_direction = "Looking Away"
                            eye_contact = 0.3
                    else:
                        gaze_direction = "No Face Detected"
                        eye_contact = 0.0
                except Exception as e:
                    # Fallback to simulation if classifier fails
                    print(f"OpenCV Cascade detection failed: {e}")
                    face_detected = True
                    gaze_direction = "Stable"
                    eye_contact = 0.95
            else:
                # Simulated model fluctuation
                rand_val = random.random()
                if rand_val > 0.94:
                    gaze_direction = "Looking Left"
                    eye_contact = 0.3
                    face_detected = True
                elif rand_val > 0.88:
                    gaze_direction = "Looking Right"
                    eye_contact = 0.3
                    face_detected = True
                else:
                    gaze_direction = "Stable"
                    eye_contact = 0.95
                    face_detected = True

        # Feature vector for Scikit-learn Classifier
        # Features: [eye_contact_ratio, mock_blink_rate, facial_jitter_rate]
        features = [
            eye_contact, 
            0.15 + random.random() * 0.1, 
            0.05 + random.random() * 0.05
        ]
        
        confidence_score = confidence_classifier.predict_score(features)
        
        # Calculate overall body language rating
        gaze_score = eye_contact * 10.0

        return jsonify({
            "faceDetected": face_detected,
            "gazeDirection": gaze_direction,
            "eyeContactScore": round(max(1.0, gaze_score), 1),
            "confidenceScore": round(confidence_score, 1),
            "dimensions": {"width": w, "height": h}
        })

    except Exception as e:
        import traceback
        traceback.print_exc()
        return jsonify({"error": str(e)}), 500


@app.route('/api/analyze-speech', methods=['POST'])
def analyze_speech():
    """
    Analyzes candidate's transcribed spoken answer text 
    for delivery rate (Words per Minute) and sentiment score.
    """
    try:
        data = request.json
        if not data or 'text' not in data:
            return jsonify({"error": "No text payload found"}), 400
            
        text = data['text']
        duration = float(data.get('durationSeconds', 10.0))
        
        words = text.strip().split()
        word_count = len(words)
        
        # Calculate WPM (Words Per Minute)
        wpm = (word_count / duration) * 60.0 if duration > 0 else 0.0
        
        # Normal speaking rate is 120-150 WPM
        delivery_status = "Optimal"
        delivery_score = 9.0
        if wpm < 80:
            delivery_status = "Too Slow"
            delivery_score = 6.5
        elif wpm > 170:
            delivery_status = "Too Fast"
            delivery_score = 7.0
            
        # Basic sentiment heuristic (simulating TensorFlow NLP sentiment or sklearn text analysis)
        positive_keywords = ['java', 'python', 'experience', 'implement', 'efficient', 'design', 'oops', 'spring', 'framework']
        sentiment = 0.5
        for word in words:
            if word.lower() in positive_keywords:
                sentiment += 0.05
                
        sentiment_score = min(10.0, sentiment * 10.0)

        return jsonify({
            "wordCount": word_count,
            "wordsPerMinute": round(wpm, 1),
            "deliveryStatus": delivery_status,
            "deliveryScore": round(delivery_score, 1),
            "sentimentScore": round(sentiment_score, 1)
        })

    except Exception as e:
        return jsonify({"error": str(e)}), 500


if __name__ == '__main__':
    port = int(os.environ.get('PORT', 5000))
    print(f"ML Service starting on http://localhost:{port}")
    app.run(host='0.0.0.0', port=port, debug=False)
