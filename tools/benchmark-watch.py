#!/usr/bin/env python3
"""在发行版演示中测量 MiniUI 与原生行和封面卡的滚动性能。"""
import argparse
import csv
import json
import math
import os
from pathlib import Path
import re
import statistics
import subprocess
import time

PACKAGE = "mini.ui.sample"
ACTIVITY = f"{PACKAGE}/.MainActivity"


def frame_stats(raw, hz):
    frames = {}
    columns = None
    for row in csv.reader(raw.splitlines()):
        if row and row[0] == "Flags":
            columns = {name: index for index, name in enumerate(row)}
            continue
        if not row or row[0] == "---PROFILEDATA---":
            columns = None
            continue
        if not columns or len(row) < len(columns) - ("" in columns):
            continue
        try:
            if int(row[columns["Flags"]]) != 0:
                continue
            start = int(row[columns["IntendedVsync"]])
            end = int(row[columns["FrameCompleted"]])
            deadline = int(row[columns["FrameDeadline"]]) if "FrameDeadline" in columns else 0
        except (ValueError, KeyError, IndexError):
            continue
        if start <= 0 or not 0 < end - start < 2_000_000_000:
            continue
        if not 0 < deadline - start < 1_000_000_000:
            deadline = start + round(1e9 / hz)
        frames[start, end] = (end - start, end > deadline)
    if len(frames) < 20:
        raise ValueError(f"只有 {len(frames)} 个有效帧，请检查前台应用和屏幕状态")
    timings = sorted(duration for duration, _ in frames.values())
    return {"frames": len(frames), "p95_ms": timings[math.ceil(.95 * len(timings)) - 1] / 1e6,
            "miss_pct": 100 * sum(miss for _, miss in frames.values()) / len(frames)}


def main():
    sdk = os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT")
    executable = "adb.exe" if os.name == "nt" else "adb"
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default=str(Path(sdk, "platform-tools", executable)) if sdk else executable)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--hz", type=float, required=True, help="设备的实际刷新率")
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--output", type=Path, default=Path("build/benchmark"))
    args = parser.parse_args()
    if not math.isfinite(args.hz) or args.hz <= 0 or args.runs < 1:
        parser.error("--hz 和 --runs 必须为正数")

    def shell(*values):
        return subprocess.run([args.adb, "-s", args.serial, "shell", *values], check=True,
                              capture_output=True, text=True, encoding="utf-8", errors="replace").stdout

    sizes = re.findall(r"(\d+)x(\d+)", shell("wm", "size"))
    if not sizes:
        raise RuntimeError("无法获取当前屏幕尺寸")
    w, h = map(int, sizes[-1])
    x, top, bottom = w // 2, int(h * .43), int(h * .79)
    down = f"input swipe {x} {bottom} {x} {top} 225"
    up = f"input swipe {x} {top} {x} {bottom} 225"
    swipes = "; ".join([down, down, up, up])
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "device.txt").write_text(
        f"size={w}x{h}\nrefresh_hz={args.hz}\n" + shell("wm", "density") + shell("getprop", "ro.build.version.sdk"),
        encoding="utf-8")
    summary = {}
    for page in ("gallery", "directory"):
        groups = {"native": [], "miniui": []}
        for repeat in range(1, args.runs + 1):
            for variant in (list(groups) if repeat % 2 else list(reversed(groups))):
                shell("input", "keyevent", "KEYCODE_WAKEUP")
                result = shell("am", "start", "-W", "-S", "-n", ACTIVITY,
                               "--es", "page", page, "--ez", "baseline", str(variant == "native").lower(),
                               "--ez", "light", "false")
                if "Status: ok" not in result:
                    raise RuntimeError(result)
                time.sleep(.7)
                shell(swipes)
                time.sleep(.65)
                raw = shell(f"dumpsys gfxinfo {PACKAGE} reset >/dev/null; {swipes}; sleep 0.7; dumpsys gfxinfo {PACKAGE} framestats")
                name = f"{page}-{variant}-{repeat}"
                (args.output / f"{name}-frames.txt").write_text(raw, encoding="utf-8")
                mem = shell("dumpsys", "meminfo", PACKAGE)
                (args.output / f"{name}-memory.txt").write_text(mem, encoding="utf-8")
                match = re.search(r"^\s*TOTAL PSS:\s*(\d+)", mem, re.M) or re.search(r"^\s*TOTAL\s+(\d+)", mem, re.M)
                if not match:
                    raise RuntimeError(f"测试轮次 {name} 缺少 PSS 数据")
                sample = frame_stats(raw, args.hz)
                sample["pss_kib"] = int(match[1])
                groups[variant].append(sample)
                print(name, json.dumps(sample), flush=True)
        medians = {variant: {metric: statistics.median(run[metric] for run in runs)
                             for metric in ("p95_ms", "miss_pct", "pss_kib")} for variant, runs in groups.items()}
        native, mini = medians["native"], medians["miniui"]
        delta = {"p95_pct": (mini["p95_ms"] / native["p95_ms"] - 1) * 100,
                 "miss_pp": mini["miss_pct"] - native["miss_pct"], "pss_kib": mini["pss_kib"] - native["pss_kib"]}
        summary[page] = {"medians": medians, "delta": delta, "runs": groups}
    text = json.dumps(summary, indent=2)
    (args.output / "summary.json").write_text(text + "\n", encoding="utf-8")
    print(text)


if __name__ == "__main__":
    main()
