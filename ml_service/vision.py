def look_toward_camera(landmarks):
    """Camera alignment proxy from iris position and frontal head symmetry."""
    if len(landmarks) < 478:
        return False

    def fraction(point, first, last):
        left, right = sorted((landmarks[first].x, landmarks[last].x))
        return (landmarks[point].x - left) / (right - left) if right > left else -1

    return (0.32 <= fraction(468, 33, 133) <= 0.68
            and 0.32 <= fraction(473, 362, 263) <= 0.68
            and 0.37 <= fraction(1, 234, 454) <= 0.63)
