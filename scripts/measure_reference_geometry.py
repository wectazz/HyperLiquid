"""Camera-compensated contour measurements, with explicit rejection of weak matches."""
import csv
import json
from pathlib import Path
import cv2
import numpy as np

ROOT = Path("tools/video-reference/liquid-three/native")
CASES = [(1, "stopwatch_split", 8.583333, (180, 420, 620, 600), (30, 40, 50)),
         (2, "timer_split", 7.133333, (210, 0, 950, 180), (12, 15, 18)),
         (3, "split", 1.7, (140, 400, 710, 630), (60, 75, 90))]


def feature_mask(image, reference):
    height, width = image.shape[:2]
    mask = np.full((height, width), 255, np.uint8)
    if reference == 2:
        mask[:190] = 0
        mask[350:680, 190:1050] = 0  # Fixed video caption is not on the phone plane.
    else:
        hsv = cv2.cvtColor(image, cv2.COLOR_BGR2HSV)
        screen = cv2.inRange(hsv, (85, 25, 35), (175, 255, 255))
        contours, _ = cv2.findContours(screen, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
        mask[:] = 0
        if contours:
            cv2.fillConvexPoly(mask, cv2.convexHull(max(contours, key=cv2.contourArea)), 255)
        mask[:600 if reference == 1 else 650] = 0
    return mask


def main():
    orb = cv2.ORB_create(1800)
    matcher = cv2.BFMatcher(cv2.NORM_HAMMING)
    summaries = []
    for reference, name, target, roi, thresholds in CASES:
        directory = ROOT / f"reference_{reference}" / name
        frames = json.loads((directory / "frames.json").read_text())
        base = min(frames, key=lambda frame: abs(frame["pts"] - target))
        base_image = cv2.imread(str(directory / base["file"]))
        base_points, base_descriptors = orb.detectAndCompute(base_image, feature_mask(base_image, reference))
        rows = []
        accepted = 0
        for frame in frames:
            image = cv2.imread(str(directory / frame["file"]))
            points, descriptors = orb.detectAndCompute(image, feature_mask(image, reference))
            good = [] if descriptors is None else [a for a, b in matcher.knnMatch(descriptors, base_descriptors, k=2) if a.distance < .72 * b.distance]
            matrix = None
            fraction = 0.0
            if len(good) >= 20:
                source = np.float32([points[m.queryIdx].pt for m in good])
                dest = np.float32([base_points[m.trainIdx].pt for m in good])
                matrix, inliers = cv2.findHomography(source, dest, cv2.RANSAC, 2.5)
                fraction = float(inliers.mean()) if inliers is not None else 0.0
            if matrix is None or fraction < .65:
                rows.append([frame["source_frame"], frame["pts"], 0, len(good), fraction] + [""] * 9)
                continue
            accepted += 1
            aligned = cv2.warpPerspective(image, matrix, (image.shape[1], image.shape[0]))
            left, top, right, bottom = roi
            gray = cv2.cvtColor(aligned[top:bottom, left:right], cv2.COLOR_BGR2GRAY)
            for threshold in thresholds:
                mask = (gray < threshold).astype(np.uint8) * 255
                mask = cv2.morphologyEx(mask, cv2.MORPH_CLOSE, np.ones((3, 3), np.uint8))
                contours, _ = cv2.findContours(mask, cv2.RETR_EXTERNAL, cv2.CHAIN_APPROX_SIMPLE)
                boxes = []
                for contour in contours:
                    x, y, width, height = cv2.boundingRect(contour)
                    if (cv2.contourArea(contour) > 250 and width > 20 and height > 15 and
                            x > 1 and y > 1 and x + width < gray.shape[1] - 1 and y + height < gray.shape[0] - 1):
                        boxes.append((x + left, y + top, width, height))
                main_box = max(boxes, key=lambda box: box[2] * box[3], default=None)
                if main_box is None:
                    continue
                x, y, width, height = main_box
                neighbors = sorted((box for box in boxes if box[0] > x + width and .55 < box[2] / box[3] < 1.5), key=lambda box: box[0])
                gap = neighbors[0][0] - x - width if neighbors else ""
                rows.append([frame["source_frame"], frame["pts"], 1, len(good), fraction,
                             threshold, x, y, width, height, width / height, gap,
                             gap / height if gap != "" else "", len(boxes)])
        with (directory / "registered_geometry.csv").open("w", encoding="utf-8", newline="") as file:
            writer = csv.writer(file)
            writer.writerow(["frame", "pts", "accepted_pose", "matches", "inlier_fraction", "threshold",
                             "left", "top", "width", "height", "width_over_height", "gap", "gap_over_height", "components"])
            writer.writerows(rows)
        summaries.append({"reference": reference, "window": name, "base_pts": base["pts"],
                          "accepted_poses": accepted, "total": len(frames)})
    (ROOT / "measurement_quality.json").write_text(json.dumps(summaries, indent=2))
    print(json.dumps(summaries))


if __name__ == "__main__":
    main()
