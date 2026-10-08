"""Aggregate local Macrobenchmark traces; emit numbers only, never app content.

Requires the Perfetto Python API and its trace processor. Input must contain
only one successful run of DetailEntryWarmBenchmark (25 traces per block).
"""

import argparse
import json
import math
import re
from pathlib import Path
from statistics import median

from perfetto.trace_processor import TraceProcessor

PACKAGE = "com.rafaelpaula.beamdocs"
MARKER = "DetailEntry.ClickWindow"


def percentile(values, percent):
    ordered = sorted(values)
    position = (len(ordered) - 1) * percent / 100
    low = math.floor(position)
    high = math.ceil(position)
    return ordered[low] + (ordered[high] - ordered[low]) * (position - low)


def entry_metrics(trace):
    with TraceProcessor(trace=str(trace)) as processor:
        losses = list(processor.query(
            "SELECT sum(value) AS count FROM stats WHERE severity = 'data_loss' AND value > 0"
        ))
        if losses[0].count:
            raise ValueError("Trace data loss; recapture this entry.")
        windows = list(processor.query(
            f"SELECT ts, dur FROM slice WHERE name = '{MARKER}'"
        ))
        if len(windows) != 1 or not 345_000_000 <= windows[0].dur <= 360_000_000:
            raise ValueError("Expected one complete 350 ms click window.")
        start = windows[0].ts
        result = {"marker_duration_ms": windows[0].dur / 1e6}
        opened = list(processor.query(f"""
            SELECT count(*) AS count FROM slice s
            JOIN thread_track tt ON tt.id = s.track_id
            JOIN thread t ON t.utid = tt.utid
            JOIN process p ON p.upid = t.upid
            WHERE p.name = '{PACKAGE}' AND s.name = 'PdfRenderer.Open.Renderer'
              AND s.ts >= {start} AND s.ts < {start + 350_000_000} AND s.dur > 0
        """))
        if not opened[0].count:
            raise ValueError("The click window has no completed PDF-open evidence.")
        result["pdf_open_trace_count"] = opened[0].count
        for window_ms in (220, 350):
            end = start + window_ms * 1_000_000
            layouts = list(processor.query(f"""
                SELECT max(s.dur) / 1000000.0 AS maximum_ms
                FROM slice s
                JOIN thread_track tt ON tt.id = s.track_id
                JOIN thread t ON t.utid = tt.utid
                JOIN process p ON p.upid = t.upid
                WHERE p.name = '{PACKAGE}' AND t.tid = p.pid
                  AND s.name = 'AndroidOwner:measureAndLayout'
                  AND s.ts >= {start} AND s.ts < {end} AND s.dur > 0
            """))
            if layouts[0].maximum_ms is None:
                raise ValueError("Missing main-thread measureAndLayout evidence.")
            frames = list(processor.query(f"""
                SELECT a.id, a.dur / 1000000.0 AS duration_ms,
                       max(a.ts + a.dur - e.ts - e.dur) / 1000000.0 AS overrun_ms
                FROM actual_frame_timeline_slice a
                JOIN process p ON p.upid = a.upid
                LEFT JOIN expected_frame_timeline_slice e
                  ON e.upid = a.upid AND e.surface_frame_token = a.surface_frame_token
                WHERE p.name = '{PACKAGE}' AND a.ts >= {start} AND a.ts < {end}
                  AND a.surface_frame_token != 0
                GROUP BY a.id
            """))
            if not frames or any(f.duration_ms < 0 or f.overrun_ms is None for f in frames):
                raise ValueError("Missing or incomplete app FrameTimeline/deadline evidence.")
            result[str(window_ms)] = {
                "max_measure_layout_ms": layouts[0].maximum_ms,
                "frames": len(frames),
                "missed_deadlines": sum(f.overrun_ms > 0 for f in frames),
                "frame_overrun_ms": [f.overrun_ms for f in frames],
            }
        errors = list(processor.query(
            "SELECT sum(value) AS count FROM stats WHERE severity = 'error' AND value > 0"
        ))
        result["trace_error_count"] = errors[0].count or 0
        return result


def summarize(entries):
    summary = {"entries": len(entries),
               "trace_error_count": sum(e["trace_error_count"] for e in entries),
               "marker_min_ms": round(min(e["marker_duration_ms"] for e in entries), 3),
               "marker_max_ms": round(max(e["marker_duration_ms"] for e in entries), 3)}
    for window in ("220", "350"):
        layouts = [e[window]["max_measure_layout_ms"] for e in entries]
        overruns = [value for e in entries for value in e[window]["frame_overrun_ms"]]
        frames = sum(e[window]["frames"] for e in entries)
        missed = sum(e[window]["missed_deadlines"] for e in entries)
        summary[window] = {
            "max_measure_layout_p50_ms": round(median(layouts), 3),
            "max_measure_layout_p95_ms": round(percentile(layouts, 95), 3),
            "frames": frames,
            "missed_deadlines": missed,
            "missed_deadline_percent": round(100 * missed / frames, 3),
            "frame_overrun_p50_ms": round(median(overruns), 3),
            "frame_overrun_p95_ms": round(percentile(overruns, 95), 3),
        }
    return summary


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("trace_dir", type=Path)
    parser.add_argument("--iterations", type=int, default=25)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    if args.iterations < 1:
        parser.error("iterations must be positive")
    report = {"schema": 1, "window_origin": "click_injection_start",
              "frame_selection": "actual_frame_start_inside_window",
              "deadline": "actual_end_minus_expected_end_gt_zero", "blocks": {}}
    for block in ("A", "B"):
        traces = sorted(args.trace_dir.rglob(f"*warm_block{block}_iter*.perfetto-trace"))
        if len(traces) != args.iterations:
            raise ValueError(f"Block {block}: expected {args.iterations} complete traces.")
        indices = [int(re.search(r"_iter(\d+)_", trace.name).group(1)) for trace in traces]
        if sorted(indices) != list(range(args.iterations)):
            raise ValueError(f"Block {block}: duplicate or missing iteration indices.")
        entries = [entry_metrics(trace) for trace in traces]
        report["blocks"][block] = {"summary": summarize(entries), "entries": entries}
    args.output.write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    print(json.dumps({b: data["summary"] for b, data in report["blocks"].items()}, indent=2))


if __name__ == "__main__":
    main()
