from __future__ import annotations

import asyncio
import json
import re
import shutil
from pathlib import Path
from typing import Any

from fastapi import APIRouter, HTTPException
from fastapi.responses import FileResponse

from app.core.adb_auto_installer import (
    find_latest_release_apk,
    inspect_adb_devices,
    install_latest_apk_on_device,
)
from app.config import WORKSPACE_ROOT, settings

router = APIRouter(prefix="/v1/ota", tags=["ota"])

_SEMVER_RE = re.compile(r"v?(\d+)\.(\d+)\.(\d+)")
_APK_NAME_RE = re.compile(r"GeminiCustom-v(\d+\.\d+\.\d+)-release\.apk$", re.IGNORECASE)


def parse_semver_version_code(version_str: str) -> tuple[str, int]:
    """Parse semver string into (clean_version, version_code). e.g. 'v2.1.0' -> ('2.1.0', 210)."""
    m = _SEMVER_RE.search(version_str or "")
    if not m:
        return "0.0.0", 0
    major, minor, patch = int(m.group(1)), int(m.group(2)), int(m.group(3))
    clean = f"{major}.{minor}.{patch}"
    # Matches 2.1.0 -> 210; stays monotonic if minor/patch stay single-digit
    version_code = major * 100 + minor * 10 + patch
    return clean, version_code


def _find_local_apks(root: Path | None = None) -> list[dict[str, Any]]:
    search_root = root or WORKSPACE_ROOT
    found: list[dict[str, Any]] = []
    for path in search_root.glob("GeminiCustom-v*-release.apk"):
        if not path.is_file():
            continue
        m = _APK_NAME_RE.search(path.name)
        if not m:
            continue
        clean_ver, code = parse_semver_version_code(m.group(1))
        found.append(
            {
                "path": path,
                "latest_version": clean_ver,
                "version_code": code,
                "asset_name": path.name,
                "size_bytes": path.stat().st_size,
                "release_notes": f"Local release build {path.name}",
                "source": "local",
            }
        )
    found.sort(key=lambda item: (item["version_code"], item["asset_name"]), reverse=True)
    return found


async def _fetch_github_release() -> dict[str, Any] | None:
    gh_exe = shutil.which("gh")
    if not gh_exe:
        return None
    proc: asyncio.subprocess.Process | None = None
    try:
        proc = await asyncio.create_subprocess_exec(
            gh_exe,
            "release",
            "view",
            "--repo",
            settings.github_repo,
            "--json",
            "tagName,name,body,publishedAt,assets",
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        stdout_b, _stderr_b = await asyncio.wait_for(proc.communicate(), timeout=8.0)
        if proc.returncode != 0:
            return None
        data = json.loads(stdout_b.decode("utf-8", errors="replace"))
        if not isinstance(data, dict):
            return None
        tag = str(data.get("tagName") or "")
        clean_ver, code = parse_semver_version_code(tag or str(data.get("name") or ""))
        assets = data.get("assets") if isinstance(data.get("assets"), list) else []
        apk_asset: dict[str, Any] | None = None
        for asset in assets:
            if isinstance(asset, dict) and str(asset.get("name", "")).lower().endswith(".apk"):
                apk_asset = asset
                break
        if not apk_asset:
            return None
        return {
            "tag_name": tag,
            "latest_version": clean_ver,
            "version_code": code,
            "release_notes": str(data.get("body") or data.get("name") or "").strip(),
            "asset_name": str(apk_asset.get("name") or f"GeminiCustom-v{clean_ver}-release.apk"),
            "size_bytes": int(apk_asset.get("size") or 0),
            "published_at": str(data.get("publishedAt") or ""),
            "source": "github",
        }
    except Exception:
        if proc is not None and proc.returncode is None:
            try:
                proc.kill()
            except Exception:
                pass
        return None


async def _download_github_apk(tag_name: str, asset_name: str) -> Path | None:
    gh_exe = shutil.which("gh")
    if not gh_exe:
        return None
    cache_dir = settings.ota_cache_dir
    cache_dir.mkdir(parents=True, exist_ok=True)
    target = cache_dir / asset_name
    if target.exists() and target.stat().st_size > 0:
        return target
    try:
        proc = await asyncio.create_subprocess_exec(
            gh_exe,
            "release",
            "download",
            tag_name,
            "--repo",
            settings.github_repo,
            "--pattern",
            asset_name,
            "--dir",
            str(cache_dir),
            "--clobber",
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        await asyncio.wait_for(proc.communicate(), timeout=60.0)
        if proc.returncode == 0 and target.exists() and target.stat().st_size > 0:
            return target
    except Exception:
        pass
    return None


@router.get("/latest")
async def ota_latest() -> dict[str, Any]:
    gh_rel = await _fetch_github_release()
    if gh_rel:
        return {
            "latest_version": gh_rel["latest_version"],
            "version_code": gh_rel["version_code"],
            "release_notes": gh_rel["release_notes"],
            "download_url": "/v1/ota/download",
            "github_repo": settings.github_repo,
            "asset_name": gh_rel["asset_name"],
            "size_bytes": gh_rel["size_bytes"],
            "source": "github",
        }

    local_apks = _find_local_apks()
    if local_apks:
        best = local_apks[0]
        return {
            "latest_version": best["latest_version"],
            "version_code": best["version_code"],
            "release_notes": best["release_notes"],
            "download_url": "/v1/ota/download",
            "github_repo": settings.github_repo,
            "asset_name": best["asset_name"],
            "size_bytes": best["size_bytes"],
            "source": "local",
        }

    raise HTTPException(status_code=404, detail="No release APK found on GitHub or local workspace.")


@router.get("/download")
async def ota_download() -> FileResponse:
    apk_path: Path | None = None
    asset_name: str = ""

    gh_rel = await _fetch_github_release()
    if gh_rel and gh_rel.get("tag_name"):
        downloaded = await _download_github_apk(gh_rel["tag_name"], gh_rel["asset_name"])
        if downloaded is not None:
            apk_path = downloaded
            asset_name = gh_rel["asset_name"]

    if apk_path is None:
        local_apks = _find_local_apks()
        if local_apks:
            apk_path = local_apks[0]["path"]
            asset_name = local_apks[0]["asset_name"]

    if apk_path is None or not apk_path.exists():
        raise HTTPException(status_code=404, detail="No release APK available for download.")

    size_bytes = apk_path.stat().st_size
    return FileResponse(
        path=str(apk_path),
        media_type="application/vnd.android.package-archive",
        filename=asset_name or apk_path.name,
        headers={"Content-Length": str(size_bytes)},
    )


@router.get("/adb-status")
async def ota_adb_status() -> dict[str, Any]:
    apk_path, latest_ver, latest_code = find_latest_release_apk()
    devices = await inspect_adb_devices()
    return {
        "latest_version": latest_ver,
        "latest_version_code": latest_code,
        "apk_exists": apk_path is not None,
        "devices": devices,
    }


@router.post("/adb-install")
async def ota_adb_install(serial: str | None = None, force: bool = False) -> dict[str, Any]:
    return await install_latest_apk_on_device(serial=serial, force=force)
