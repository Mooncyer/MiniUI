#!/usr/bin/env python3
"""将本地 Maven 产物、源码包和设计变量打包。"""
from pathlib import Path
from zipfile import ZIP_DEFLATED, ZipFile

ROOT = Path(__file__).resolve().parents[1]
REPO = ROOT / "build" / "maven"
TOKENS = ROOT / "miniui-tokens" / "build" / "exports" / "miniui-tokens.json"
ARTIFACTS = {
    "miniui-tokens": "jar",
    "miniui-view": "aar",
}
VERSION = "0.1.0"


def main():
    for name, extension in ARTIFACTS.items():
        directory = REPO / "mini" / "ui" / name / VERSION
        for suffix in (f".{extension}", ".pom", ".module", "-sources.jar"):
            if not (directory / f"{name}-{VERSION}{suffix}").is_file():
                raise FileNotFoundError(f"请先发布 {name}：{directory}")
    if not TOKENS.is_file():
        raise FileNotFoundError("请先运行 :miniui-tokens:exportTokens")
    output = ROOT / "build" / f"miniui-{VERSION}-maven.zip"
    with ZipFile(output, "w", ZIP_DEFLATED) as archive:
        for path in sorted((REPO / "mini" / "ui").rglob("*")):
            if path.is_file():
                archive.write(path, (Path("maven") / path.relative_to(REPO)).as_posix())
        archive.write(TOKENS, "miniui-tokens.json")
        archive.write(ROOT / "LICENSE", "LICENSE")
    with ZipFile(output) as archive:
        if archive.testzip() is not None:
            raise OSError(f"压缩包完整性校验失败：{output}")
    print(f"{output.name}：{output.stat().st_size} 字节")


if __name__ == "__main__":
    main()
