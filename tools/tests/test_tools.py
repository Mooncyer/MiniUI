import hashlib
import importlib.util
from pathlib import Path
import tempfile
import unittest
from zipfile import ZipFile

TOOLS_DIR = Path(__file__).resolve().parents[1]


def load_module(name: str, filename: str):
    spec = importlib.util.spec_from_file_location(name, TOOLS_DIR / filename)
    assert spec and spec.loader
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


package_maven = load_module("package_maven", "package-maven.py")
benchmark_watch = load_module("benchmark_watch", "benchmark-watch.py")


class PackageMavenTest(unittest.TestCase):
    def test_read_version(self):
        with tempfile.TemporaryDirectory() as tmp:
            props = Path(tmp) / "gradle.properties"
            props.write_text("android.useAndroidX=true\nminiui.version=1.2.3\n", encoding="utf-8")
            self.assertEqual("1.2.3", package_maven.read_version(props))

    def test_package_excludes_stale_versions_and_is_deterministic(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            (root / "LICENSE").write_text("AGPL\n", encoding="utf-8")
            tokens = root / "miniui-tokens" / "build" / "exports" / "miniui-tokens.json"
            tokens.parent.mkdir(parents=True)
            tokens.write_text("{}\n", encoding="utf-8")
            for artifact, ext in package_maven.ARTIFACTS.items():
                base = root / "build" / "maven" / "mini" / "ui" / artifact
                current = base / "0.1.0"
                stale = base / "0.0.9"
                current.mkdir(parents=True)
                stale.mkdir(parents=True)
                for suffix in (f".{ext}", ".pom", ".module", "-sources.jar"):
                    (current / f"{artifact}-0.1.0{suffix}").write_bytes(b"ok")
                    (stale / f"{artifact}-0.0.9{suffix}").write_bytes(b"old")
                (base / "maven-metadata.xml").write_text("<metadata/>", encoding="utf-8")

            first = package_maven.package_maven(root, "0.1.0")
            first_bytes = first.read_bytes()
            with ZipFile(first) as archive:
                names = archive.namelist()
                self.assertFalse(any("0.0.9" in name for name in names))
                self.assertIn("maven/mini/ui/miniui-view/0.1.0/miniui-view-0.1.0.aar", names)
                self.assertIn("maven/mini/ui/miniui-tokens/maven-metadata.xml", names)
                self.assertIn("miniui-tokens.json", names)
                self.assertIn("LICENSE", names)

            second = package_maven.package_maven(root, "0.1.0")
            self.assertEqual(first_bytes, second.read_bytes())

            sums = (root / "build" / "SHA256SUMS.txt").read_text(encoding="utf-8").strip()
            expected = f"{hashlib.sha256(first_bytes).hexdigest()}  miniui-0.1.0-maven.zip"
            self.assertEqual(expected, sums)

    def test_missing_artifact_raises(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            tokens = root / "miniui-tokens" / "build" / "exports" / "miniui-tokens.json"
            tokens.parent.mkdir(parents=True)
            tokens.write_text("{}\n", encoding="utf-8")
            (root / "LICENSE").write_text("AGPL\n", encoding="utf-8")
            with self.assertRaises(FileNotFoundError):
                package_maven.package_maven(root, "0.1.0")


class BenchmarkWatchTest(unittest.TestCase):
    def _raw_frames(self, durations_ns, deadline_ns=None, include_flagged=True):
        lines = [
            "Flags,IntendedVsync,FrameDeadline,FrameCompleted,",
        ]
        if include_flagged:
            lines.append("1,1000,17000000,50000000,")
        for idx, dur in enumerate(durations_ns, start=1):
            start = idx * 20_000_000
            dl = start + deadline_ns if deadline_ns is not None else 0
            lines.append(f"0,{start},{dl},{start + dur},")
        # Duplicate row should be deduplicated.
        lines.append(lines[-1])
        lines.append("---PROFILEDATA---")
        return "\n".join(lines)

    def test_frame_stats_with_deadline_and_fallback(self):
        raw = self._raw_frames([10_000_000] * 18 + [20_000_000] * 2, deadline_ns=16_000_000)
        stats = benchmark_watch.frame_stats(raw, hz=60)
        self.assertEqual(20, stats["frames"])
        self.assertAlmostEqual(20.0, stats["p95_ms"], places=3)
        self.assertAlmostEqual(10.0, stats["miss_pct"], places=3)

        fallback_raw = self._raw_frames([10_000_000] * 19 + [18_000_000], deadline_ns=None)
        fallback = benchmark_watch.frame_stats(fallback_raw, hz=60)
        self.assertEqual(20, fallback["frames"])
        self.assertAlmostEqual(5.0, fallback["miss_pct"], places=3)

    def test_frame_stats_rejects_insufficient_frames(self):
        with self.assertRaises(ValueError):
            benchmark_watch.frame_stats(self._raw_frames([10_000_000] * 5), hz=60)

    def test_parse_pss_and_budget_evaluation(self):
        self.assertEqual(21337, benchmark_watch.parse_pss_kib("        TOTAL PSS:    21337\n"))
        self.assertEqual(19000, benchmark_watch.parse_pss_kib("        TOTAL   19000   1200\n"))
        with self.assertRaises(ValueError):
            benchmark_watch.parse_pss_kib("no memory line")

        summary_ok = {"gallery": {"delta": {"p95_pct": 5.0, "miss_pp": 1.0, "pss_kib": 100}}}
        self.assertEqual([], benchmark_watch.evaluate_budgets(summary_ok))

        summary_bad = {"directory": {"delta": {"p95_pct": 12.0, "miss_pp": 2.08, "pss_kib": 2049}}}
        failures = benchmark_watch.evaluate_budgets(summary_bad)
        self.assertEqual(3, len(failures))

    def test_device_info_has_clean_newlines(self):
        text = benchmark_watch._format_device_info(378, 496, 60.0, "Physical density: 320\n", "30\n")
        self.assertEqual("size=378x496\nrefresh_hz=60.0\nPhysical density: 320\n30\n", text)


if __name__ == "__main__":
    unittest.main()
