from types import SimpleNamespace

import pytest

from measurements import analyze_speech, ats_score
from vision import look_toward_camera


def test_filler_counts_and_pause_threshold():
    result = analyze_speech("Um, you know, Python is useful for data", 5, [0, 2, 4.1])
    assert result["fillerCount"] == 2
    assert result["wordsPerMinute"] == 96
    assert result["fillerRate"] == 24
    assert result["longPauses"] == 1
    assert result["paceBand"] == "slow"
    assert not result["simulated"]


def test_untimed_answers_have_no_invented_rates():
    result = analyze_speech("Actually, this is typed.")
    assert result["fillerCount"] == 1
    assert result["wordsPerMinute"] is None
    assert result["longPauses"] is None
    assert result["fluency"] is None


def test_ats_identical_and_disjoint_documents():
    pytest.importorskip("sklearn")
    assert ats_score("Python programming", "Python programming")["matchPercent"] == 100
    assert ats_score("python", "postgresql") == {
        "matchPercent": 0, "matchedKeywords": [], "missingKeywords": ["postgresql"]
    }
    partial = ats_score("python flask", "python sql sql")
    assert 0 < partial["matchPercent"] < 100
    assert partial["matchedKeywords"] == ["python"]
    assert partial["missingKeywords"] == ["sql"]


def test_camera_alignment_uses_iris_and_head_geometry():
    points = [SimpleNamespace(x=0.5) for _ in range(478)]
    for index, value in {33: 0.2, 133: 0.4, 468: 0.3, 362: 0.6, 263: 0.8,
                         473: 0.7, 234: 0.1, 454: 0.9}.items():
        points[index].x = value
    assert look_toward_camera(points)
    points[468].x = 0.39
    assert not look_toward_camera(points)
    assert not look_toward_camera(points[:100])


def test_measurement_routes_accept_json_and_report_unavailable_camera(monkeypatch):
    from app import app

    monkeypatch.delenv("FACE_LANDMARKER_MODEL", raising=False)
    client = app.test_client()
    assert client.post("/api/analyze-speech", json={"text": "Um yes", "durationSeconds": 1}).json["wordsPerMinute"] == 120
    assert client.post("/api/analyze-speech", json={"text": "test", "eventTimes": [2, 1]}).status_code == 400
    assert client.post("/api/ats-score", json={"resume": "Python.", "jobDescription": "Python"}).json["matchPercent"] == 100
    missing = client.post("/api/analyze-frame", json={"image": "unused"})
    assert missing.status_code == 503
    assert not missing.json["measured"]
    assert not missing.json["simulated"]
