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
MAX_P95_INCREASE_PCT = 10.0
MAX_MISS_INCREASE_PP = 2.0
MAX_PSS_INCREASE_KIB = 2048


def frame_stats(raw: str, hz: float, min_frames: int = 20) -> dict:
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
    if len(frames) < min_frames:
        raise ValueError(f"只有 {len(frames)} 个有效帧（至少需要 {min_frames}），请检查前台应用和屏幕状态")
    timings = sorted(duration for duration, _ in frames.values())
    return {
        "frames": len(frames),
        "p95_ms": timings[math.ceil(0.95 * len(timings)) - 1] / 1e6,
        "miss_pct": 100 * sum(miss for _, miss in frames.values()) / len(frames),
    }


def parse_pss_kib(mem: str) -> int:
    match = re.search(r"^\s*TOTAL PSS:\s*(\d+)", mem, re.M) or re.search(r"^\s*TOTAL\s+(\d+)", mem, re.M)
    if not match:
        raise ValueError("缺少 PSS 数据")
    return int(match[1])


def evaluate_budgets(summary: dict) -> list[str]:
    failures = []
    for page, data in summary.items():
        delta = data["delta"]
        if delta["p95_pct"] > MAX_P95_INCREASE_PCT:
            failures.append(f"{page}: p95_pct={delta['p95_pct']:.2f}% > +{MAX_P95_INCREASE_PCT:.1f}%")
        if delta["miss_pp"] > MAX_MISS_INCREASE_PP:
            failures.append(f"{page}: miss_pp={delta['miss_pp']:.2f}pp > +{MAX_MISS_INCREASE_PP:.1f}pp")
        if delta["pss_kib"] > MAX_PSS_INCREASE_KIB:
            failures.append(f"{page}: pss_kib={delta['pss_kib']} > +{MAX_PSS_INCREASE_KIB} KiB")
    return failures


def _format_device_info(width: int, height: int, hz: float, density: str, sdk: str) -> str:
    return "\n".join([
        f"size={width}x{height}",
        f"refresh_hz={hz}",
        density.strip(),
        sdk.strip(),
    ]) + "\n"


def main() -> int:
    sdk = os.getenv("ANDROID_HOME") or os.getenv("ANDROID_SDK_ROOT")
    executable = "adb.exe" if os.name == "nt" else "adb"
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--adb", default=str(Path(sdk, "platform-tools", executable)) if sdk else executable)
    parser.add_argument("--serial", required=True)
    parser.add_argument("--hz", type=float, required=True, help="设备的实际刷新率")
    parser.add_argument("--runs", type=int, default=5)
    parser.add_argument("--swipes", type=int, default=4, help="每次采样的上/下滑动轮数（每轮含 2 次下划与 2 次上划）")
    parser.add_argument("--light", action="store_true", help="测量浅色主题")
    parser.add_argument("--output", type=Path, default=Path("build/benchmark"))
    parser.add_argument("--check-budgets", action="store_true", help="若任一指标超出预算则返回非零退出码")
    args = parser.parse_args()
    if not math.isfinite(args.hz) or args.hz <= 0 or args.runs < 1 or args.swipes < 1:
        parser.error("--hz、--runs 和 --swipes 必须为正数")

    def shell(*values: str) -> str:
        return subprocess.run(
            [args.adb, "-s", args.serial, "shell", *values],
            check=True,
            capture_output=True,
            text=True,
            encoding="utf-8",
            errors="replace",
        ).stdout

    sizes = re.findall(r"(\d+)x(\d+)", shell("wm", "size"))
    if not sizes:
        raise RuntimeError("无法获取当前屏幕尺寸")
    w, h = map(int, sizes[-1])
    x, top, bottom = w // 2, int(h * 0.43), int(h * 0.79)
    down = f"input swipe {x} {bottom} {x} {top} 225"
    up = f"input swipe {x} {top} {x} {bottom} 225"
    warmup_swipes = "; ".join([down, down, up, up])
    sample_swipes = "; ".join([down, down, up, up] * args.swipes)
    args.output.mkdir(parents=True, exist_ok=True)
    (args.output / "device.txt").write_text(
        _format_device_info(w, h, args.hz, shell("wm", "density"), shell("getprop", "ro.build.version.sdk")),
        encoding="utf-8",
    )
    summary = {}
    for page in ("gallery", "directory"):
        groups = {"native": [], "miniui": []}
        for repeat in range(1, args.runs + 1):
            for variant in (list(groups) if repeat % 2 else list(reversed(groups))):
                shell("input", "keyevent", "KEYCODE_WAKEUP")
                result = shell(
                    "am", "start", "-W", "-S", "-n", ACTIVITY,
                    "--es", "page", page,
                    "--ez", "baseline", str(variant == "native").lower(),
                    "--ez", "light", str(args.light).lower(),
                )
                if "Status: ok" not in result:
                    raise RuntimeError(result)
                # 预热两轮滑动后再重置帧统计，降低冷启动与内存尖峰噪声。
                time.sleep(0.8)
                shell(warmup_swipes)
                time.sleep(0.8)
                shell("dumpsys", "gfxinfo", PACKAGE, "reset")
                shell(sample_swipes)
                time.sleep(0.8)
                raw = shell("dumpsys", "gfxinfo", PACKAGE, "framestats")
                name = f"{page}-{variant}-{repeat}"
                (args.output / f"{name}-frames.txt").write_text(raw, encoding="utf-8")
                mem = shell("dumpsys", "meminfo", PACKAGE)
                (args.output / f"{name}-memory.txt").write_text(mem, encoding="utf-8")
                sample = frame_stats(raw, args.hz)
                sample["pss_kib"] = parse_pss_kib(mem)
                groups[variant].append(sample)
                print(name, json.dumps(sample), flush=True)
        medians = {
            variant: {
                metric: statistics.median(run[metric] for run in runs)
                for metric in ("p95_ms", "miss_pct", "pss_kib")
            }
            for variant, runs in groups.items()
        }
        native, mini = medians["native"], medians["miniui"]
        delta = {
            "p95_pct": (mini["p95_ms"] / native["p95_ms"] - 1) * 100,
            "miss_pp": mini["miss_pct"] - native["miss_pct"],
            "pss_kib": mini["pss_kib"] - native["pss_kib"],
        }
        summary[page] = {"medians": medians, "delta": delta, "runs": groups}
    text = json.dumps(summary, indent=2)
    (args.output / "summary.json").write_text(text + "\n", encoding="utf-8")
    print(text)
    if args.check_budgets:
        failures = evaluate_budgets(summary)
        if failures:
            for item in failures:
                print(f"BUDGET FAIL: {item}", flush=True)
            return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
