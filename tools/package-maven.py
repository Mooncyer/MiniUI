#!/usr/bin/env python3
"""将本地 Maven 产物、源码包和设计变量打包为可复现 ZIP，并生成 SHA256SUMS.txt。"""
import argparse
import hashlib
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo

ROOT = Path(__file__).resolve().parents[1]
ARTIFACTS = {
    "miniui-tokens": "jar",
    "miniui-view": "aar",
}
FIXED_ZIP_DATE = (1980, 1, 1, 0, 0, 0)
FIXED_ZIP_MODE = 0o644 << 16


def read_version(properties_path: Path) -> str:
    for line in properties_path.read_text(encoding="utf-8").splitlines():
        stripped = line.strip()
        if stripped.startswith("miniui.version="):
            value = stripped.split("=", 1)[1].strip()
            if value:
                return value
    raise ValueError(f"未在 {properties_path} 中找到 miniui.version")


def collect_maven_files(repo: Path, version: str) -> list[Path]:
    files: list[Path] = []
    for name, extension in ARTIFACTS.items():
        artifact_root = repo / "mini" / "ui" / name
        version_dir = artifact_root / version
        for suffix in (f".{extension}", ".pom", ".module", "-sources.jar"):
            if not (version_dir / f"{name}-{version}{suffix}").is_file():
                raise FileNotFoundError(f"请先发布 {name} ({version})：{version_dir}")
        for path in sorted(version_dir.rglob("*")):
            if path.is_file():
                files.append(path)
        for path in sorted(artifact_root.glob("maven-metadata.xml*")):
            if path.is_file():
                files.append(path)
    return files


def _write_deterministic(archive: ZipFile, source: Path, arcname: str) -> None:
    info = ZipInfo(filename=arcname, date_time=FIXED_ZIP_DATE)
    info.compress_type = ZIP_DEFLATED
    info.external_attr = FIXED_ZIP_MODE
    archive.writestr(info, source.read_bytes())


def sha256_file(path: Path) -> str:
    digest = hashlib.sha256()
    with path.open("rb") as handle:
        for chunk in iter(lambda: handle.read(65536), b""):
            digest.update(chunk)
    return digest.hexdigest()


def write_checksums(output_path: Path, targets: list[Path]) -> None:
    lines = [f"{sha256_file(target)}  {target.name}" for target in targets]
    output_path.write_text("\n".join(lines) + "\n", encoding="utf-8")


def package_maven(root: Path, version: str, extra_checksum_files: list[Path] | None = None) -> Path:
    repo = root / "build" / "maven"
    tokens = root / "miniui-tokens" / "build" / "exports" / "miniui-tokens.json"
    if not tokens.is_file():
        raise FileNotFoundError("请先运行 :miniui-tokens:exportTokens")
    maven_files = collect_maven_files(repo, version)
    output_dir = root / "build"
    output_dir.mkdir(parents=True, exist_ok=True)
    output = output_dir / f"miniui-{version}-maven.zip"
    with ZipFile(output, "w", ZIP_DEFLATED) as archive:
        for path in maven_files:
            arcname = (Path("maven") / path.relative_to(repo)).as_posix()
            _write_deterministic(archive, path, arcname)
        _write_deterministic(archive, tokens, "miniui-tokens.json")
        _write_deterministic(archive, root / "LICENSE", "LICENSE")
    with ZipFile(output) as archive:
        if archive.testzip() is not None:
            raise OSError(f"压缩包完整性校验失败：{output}")
    checksum_targets = [output]
    for extra in extra_checksum_files or []:
        if extra.is_file():
            checksum_targets.append(extra)
    write_checksums(output_dir / "SHA256SUMS.txt", checksum_targets)
    return output


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--version", help="覆盖 gradle.properties 中的 miniui.version")
    parser.add_argument("--apk", type=Path, help="可选：一并写入 SHA256SUMS.txt 的演示 APK 路径")
    args = parser.parse_args()
    version = args.version or read_version(ROOT / "gradle.properties")
    extras = [args.apk] if args.apk else []
    output = package_maven(ROOT, version, extra_checksum_files=extras)
    print(f"{output.name}：{output.stat().st_size} 字节")


if __name__ == "__main__":
    main()
