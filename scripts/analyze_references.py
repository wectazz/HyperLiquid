"""Extract source frames and timestamps without interpolation; keep outputs outside Git."""
import argparse
import csv
import json
import subprocess
from pathlib import Path

RANGES = [
    [(5.60, 7.45, "expanded_music"), (7.72, 8.75, "stopwatch_split")],
    [(0.00, 1.20, "app_absorption"), (6.25, 7.45, "timer_split"),
     (12.20, 13.55, "activity_swap_a"), (14.20, 15.50, "activity_swap_b")],
    [(0.70, 1.70, "split"), (8.85, 11.35, "ringer_morph")],
]


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--ffmpeg", required=True)
    parser.add_argument("--ffprobe", required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("videos", nargs=3, type=Path)
    args = parser.parse_args()
    args.output.mkdir(parents=True, exist_ok=True)
    summary = []
    for i, video in enumerate(args.videos):
        probe = json.loads(subprocess.check_output([
            args.ffprobe, "-v", "error", "-select_streams", "v:0",
            "-show_streams", "-show_frames", "-of", "json", str(video)
        ]))
        frames = probe["frames"]
        times = [float(f["best_effort_timestamp_time"]) for f in frames]
        directory = args.output / f"reference_{i + 1}"
        directory.mkdir(exist_ok=True)
        (directory / "probe.json").write_text(json.dumps(probe, indent=2), encoding="utf-8")
        with (directory / "timestamps.csv").open("w", newline="", encoding="utf-8") as file:
            writer = csv.writer(file)
            writer.writerow(["source_frame", "pts_seconds", "repeat_pict", "picture_type"])
            writer.writerows((n, t, f.get("repeat_pict", 0), f.get("pict_type", ""))
                             for n, (t, f) in enumerate(zip(times, frames)))
        windows = []
        for start, end, name in RANGES[i]:
            selected = [n for n, t in enumerate(times) if start <= t <= end]
            if not selected:
                continue
            target = directory / name
            target.mkdir(exist_ok=True)
            subprocess.run([
                args.ffmpeg, "-v", "error", "-y", "-i", str(video),
                "-vf", f"select=between(n\\,{selected[0]}\\,{selected[-1]})",
                "-fps_mode", "passthrough", "-start_number", str(selected[0]),
                str(target / "frame_%06d.png"),
            ], check=True)
            manifest = [{"file": f"frame_{n:06d}.png", "source_frame": n, "pts": times[n]}
                        for n in selected]
            (target / "frames.json").write_text(json.dumps(manifest, indent=2), encoding="utf-8")
            windows.append({"name": name, "first_pts": times[selected[0]],
                            "last_pts": times[selected[-1]], "frames": len(selected)})
        info = {"source": video.name, "stream": probe["streams"][0], "frames": len(frames),
                "max_frame_interval": max(b - a for a, b in zip(times, times[1:])), "windows": windows}
        summary.append(info)
        print(video.name, len(frames), "source frames; extracted", sum(w["frames"] for w in windows), flush=True)
    (args.output / "summary.json").write_text(json.dumps(summary, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
