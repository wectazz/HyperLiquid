"""Validate manual inputs without interpolating untrusted text into shell commands."""
import os
import re
from pathlib import Path


def metadata(version: str, code: str, prerelease: str, manual: bool, defaults: dict[str, str]) -> dict[str, str]:
    requested = version.strip()
    normalized = requested.removeprefix("v")
    if normalized and not re.fullmatch(r"[0-9]+(?:\.[0-9]+){0,2}(?:-[0-9A-Za-z]+(?:[.-][0-9A-Za-z]+)*)?(?:\+[0-9A-Za-z.-]+)?", normalized):
        raise ValueError("Version must look like 1, 1.0, 1.0.0 or 1.0-beta.1 (optional v prefix).")
    build_code = code.strip() or defaults["hyperliquidVersionCode"]
    if not re.fullmatch(r"[1-9][0-9]*", build_code) or int(build_code) > 2100000000:
        raise ValueError("Version code must be an integer from 1 to 2100000000.")
    return {
        "version": normalized or defaults["hyperliquidVersionName"],
        "version_code": build_code,
        "publish": str(manual and bool(normalized)).lower(),
        "tag": f"v{normalized}" if normalized else "",
        "prerelease": str(prerelease.lower() == "true").lower(),
    }


if __name__ == "__main__":
    properties = dict(line.split("=", 1) for line in Path("gradle.properties").read_text().splitlines() if "=" in line)
    try:
        result = metadata(os.getenv("INPUT_VERSION", ""), os.getenv("INPUT_VERSION_CODE", ""),
                          os.getenv("INPUT_PRERELEASE", "false"), os.getenv("GITHUB_EVENT_NAME") == "workflow_dispatch", properties)
    except ValueError as error:
        raise SystemExit(f"::error::{error}") from None
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        for key, value in result.items():
            output.write(f"{key}={value}\n")
