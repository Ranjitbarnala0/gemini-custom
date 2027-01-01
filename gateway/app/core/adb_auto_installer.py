from __future__ import annotations

import asyncio
import os
import re
import shutil
import time
from pathlib import Path
from typing import Any

from app.config import WORKSPACE_ROOT

_APP_PACKAGE = "com.ranjit.geminicustom"
_MAIN_ACTIVITY = "com.ranjit.geminicustom/.MainActivity"
_VERSION_CODE_RE = re.compile(r"versionCode=(\d+)")
_APK_VER_RE = re.compile(r"GeminiCustom-v(\d+)\.(\d+)\.(\d+)-release\.apk$", re.IGNORECASE)

_LAST_INSTALL_STATE: dict[str, dict[str, Any]] = {}


def resolve_adb_exe() -> str | None:
    found = shutil.which("adb")
    if found:
        return found
    if os.name == "nt":
        local_app = os.environ.get("LOCALAPPDATA", "")
        if local_app:
            cand = Path(local_app) / "Android" / "Sdk" / "platform-tools" / "adb.exe"
            if cand.exists():
                return str(cand)
        fallbacks = [
            Path(r"C:\Users\Ranji\AppData\Local\Android\Sdk\platform-tools\adb.exe"),
        ]
        for f in fallbacks:
            if f.exists():
                return str(f)
    return None


def find_latest_release_apk(root: Path | None = None) -> tuple[Path | None, str, int]:
    search_root = root or WORKSPACE_ROOT
    candidates: list[tuple[int, str, Path]] = []
    for path in search_root.glob("GeminiCustom-v*-release.apk"):
        if not path.is_file():
            continue
        m = _APK_VER_RE.search(path.name)
        if not m:
            continue
        maj, mn, pt = int(m.group(1)), int(m.group(2)), int(m.group(3))
        ver_str = f"{maj}.{mn}.{pt}"
        ver_code = maj * 100 + mn * 10 + pt
        candidates.append((ver_code, ver_str, path))
    if not candidates:
        return None, "0.0.0", 0
    candidates.sort(key=lambda t: (t[0], t[1]), reverse=True)
    code, ver, path = candidates[0]
    return path, ver, code


def parse_adb_devices_output(output: str) -> list[dict[str, str]]:
    devices: list[dict[str, str]] = []
    for raw in (output or "").splitlines():
        line = raw.strip()
        if not line or line.startswith("List of devices") or line.startswith("*"):
            continue
        parts = line.split()
        if len(parts) < 2:
            continue
        serial, state = parts[0], parts[1]
        model = ""
        for token in parts[2:]:
            if token.startswith("model:"):
                model = token.split(":", 1)[1].replace("_", " ")
        devices.append({"serial": serial, "state": state, "model": model})
    return devices


async def _run_adb(adb_exe: str, args: list[str], timeout: float = 20.0) -> tuple[int, str]:
    proc: asyncio.subprocess.Process | None = None
    try:
        proc = await asyncio.create_subprocess_exec(
            adb_exe,
            *args,
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        stdout_b, stderr_b = await asyncio.wait_for(proc.communicate(), timeout=timeout)
        combined = (
            stdout_b.decode("utf-8", errors="replace")
            + "\n"
            + stderr_b.decode("utf-8", errors="replace")
        ).strip()
        return int(proc.returncode or 0), combined
    except asyncio.TimeoutError:
        if proc is not None and proc.returncode is None:
            try:
                proc.kill()
                await proc.wait()
            except Exception:
                pass
        return -1, "ADB command timed out."
    except Exception as exc:
        return -1, str(exc)


async def get_installed_version_code(adb_exe: str, serial: str) -> int | None:
    rc, out = await _run_adb(adb_exe, ["-s", serial, "shell", "dumpsys", "package", _APP_PACKAGE], timeout=10.0)
    if rc != 0:
        return None
    m = _VERSION_CODE_RE.search(out)
    return int(m.group(1)) if m else None


async def inspect_adb_devices() -> list[dict[str, Any]]:
    adb_exe = resolve_adb_exe()
    if not adb_exe:
        return []
    rc, out = await _run_adb(adb_exe, ["devices", "-l"], timeout=8.0)
    if rc != 0:
        return []
    parsed = parse_adb_devices_output(out)
    results: list[dict[str, Any]] = []
    for dev in parsed:
        serial = dev["serial"]
        state = dev["state"]
        installed_code: int | None = None
        if state == "device":
            installed_code = await get_installed_version_code(adb_exe, serial)
        last = _LAST_INSTALL_STATE.get(serial, {})
        results.append(
            {
                "serial": serial,
                "state": state,
                "model": dev["model"],
                "installed_version_code": installed_code,
                "last_install_status": last.get("status", "waiting_auth" if state == "unauthorized" else "idle"),
                "last_install_message": last.get("message", ""),
                "last_installed_version": last.get("version", ""),
            }
        )
    return results


async def install_latest_apk_on_device(serial: str | None = None, force: bool = False) -> dict[str, Any]:
    adb_exe = resolve_adb_exe()
    if not adb_exe:
        return {"installed": False, "status": "adb_missing", "message": "adb.exe not found on workstation."}

    apk_path, latest_ver, latest_code = find_latest_release_apk()
    if apk_path is None or latest_code == 0:
        return {"installed": False, "status": "no_apk", "message": "No GeminiCustom release APK found in workspace."}

    devices = await inspect_adb_devices()
    if not devices:
        return {"installed": False, "status": "no_device", "message": "No Android phone connected over USB."}

    target = None
    if serial:
        target = next((d for d in devices if d["serial"] == serial), None)
    else:
        target = next((d for d in devices if d["state"] == "device"), devices[0])

    if target is None:
        return {"installed": False, "status": "device_not_found", "message": f"Device {serial} not connected."}

    dev_serial = target["serial"]
    if target["state"] == "unauthorized":
        msg = "Unlock your phone and tap 'Allow USB debugging' to enable automatic APK installation."
        _LAST_INSTALL_STATE[dev_serial] = {"status": "waiting_auth", "message": msg, "ts": time.time()}
        return {"installed": False, "serial": dev_serial, "status": "unauthorized", "message": msg}

    if target["state"] != "device":
        msg = f"Device state is '{target['state']}'."
        _LAST_INSTALL_STATE[dev_serial] = {"status": target["state"], "message": msg, "ts": time.time()}
        return {"installed": False, "serial": dev_serial, "status": target["state"], "message": msg}

    installed_code = target.get("installed_version_code")
    if not force and installed_code is not None and installed_code >= latest_code:
        msg = f"Already up to date on {dev_serial} (versionCode {installed_code})."
        _LAST_INSTALL_STATE[dev_serial] = {
            "status": "up_to_date",
            "message": msg,
            "version": latest_ver,
            "ts": time.time(),
        }
        return {
            "installed": False,
            "serial": dev_serial,
            "status": "up_to_date",
            "version": latest_ver,
            "version_code": latest_code,
            "installed_version_code": installed_code,
            "message": msg,
        }

    rc_inst, out_inst = await _run_adb(adb_exe, ["-s", dev_serial, "install", "-r", "-d", str(apk_path)], timeout=90.0)
    if rc_inst != 0 or "success" not in out_inst.lower():
        msg = f"Install failed: {out_inst[:240]}"
        _LAST_INSTALL_STATE[dev_serial] = {"status": "error", "message": msg, "ts": time.time()}
        return {"installed": False, "serial": dev_serial, "status": "error", "message": msg}

    # Launch updated app immediately on the phone
    await _run_adb(adb_exe, ["-s", dev_serial, "shell", "am", "start", "-n", _MAIN_ACTIVITY], timeout=12.0)

    msg = f"Installed and launched Gemini Custom v{latest_ver} on {dev_serial}."
    _LAST_INSTALL_STATE[dev_serial] = {
        "status": "installed",
        "message": msg,
        "version": latest_ver,
        "version_code": latest_code,
        "ts": time.time(),
    }
    return {
        "installed": True,
        "serial": dev_serial,
        "status": "installed",
        "version": latest_ver,
        "version_code": latest_code,
        "message": msg,
    }


async def adb_watcher_loop(stop_event: asyncio.Event, interval_seconds: float = 8.0) -> None:
    """Continuously watches USB-connected Android devices and automatically installs
    newer signed release APKs the instant the phone authorizes USB debugging."""
    while not stop_event.is_set():
        try:
            devices = await inspect_adb_devices()
            _apk, _ver, latest_code = find_latest_release_apk()
            if latest_code > 0:
                for dev in devices:
                    if dev["state"] == "device":
                        installed = dev.get("installed_version_code")
                        if installed is None or installed < latest_code:
                            await install_latest_apk_on_device(dev["serial"], force=False)
        except Exception:
            pass
        try:
            await asyncio.wait_for(stop_event.wait(), timeout=interval_seconds)
        except asyncio.TimeoutError:
            continue
