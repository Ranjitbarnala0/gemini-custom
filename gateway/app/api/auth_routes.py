from __future__ import annotations

import asyncio
import json
import os
import re
import shutil
import subprocess
import time
import uuid
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Literal

import httpx
from fastapi import APIRouter, Depends, HTTPException
from pydantic import BaseModel, Field

from app.auth import require_auth
from app.config import build_cli_argv, resolve_cli_exe, settings

router = APIRouter(prefix="/v1/auth", tags=["auth"])


def _find_cli(name: str) -> str | None:
    found = shutil.which(name)
    if found:
        return found
    return resolve_cli_exe(name)

_ANSI_RE = re.compile(r"\x1b\[[0-9;?]*[a-zA-Z]")
_URL_RE = re.compile(r"https?://[^\s\"'<>)\]]+")
_OPENAI_URL_RE = re.compile(r"https://auth\.openai\.com[^\s\"'<>)\]]*")
_GOOGLE_URL_RE = re.compile(r"https://accounts\.google\.com[^\s\"'<>)\]]*")
_DEVICE_CODE_RE = re.compile(r"\b([A-Z0-9]{4,6}-[A-Z0-9]{4,6})\b")
_DEVICE_CODE_LABELED_RE = re.compile(
    r"(?:one-time code|device code)[:\s]+([A-Z0-9]{4,6}-[A-Z0-9]{4,6})",
    re.IGNORECASE,
)


def _strip_ansi(text: str) -> str:
    return _ANSI_RE.sub("", text)


def _extract_url_and_code(
    text: str,
    preferred_url_re: re.Pattern[str] | None = None,
    strict_url: bool = False,
) -> tuple[str | None, str | None]:
    clean = _strip_ansi(text)
    url: str | None = None
    if preferred_url_re:
        m = preferred_url_re.search(clean)
        if m:
            url = m.group(0).rstrip(".,;:")
    if not url and not strict_url:
        m = _URL_RE.search(clean)
        if m:
            cand = m.group(0).rstrip(".,;:")
            if "/docs/" not in cand:
                url = cand

    code: str | None = None
    cm = _DEVICE_CODE_RE.search(clean)
    if cm:
        code = cm.group(1)
    else:
        lm = _DEVICE_CODE_LABELED_RE.search(clean)
        if lm:
            code = lm.group(1).upper()
    return url, code


@dataclass
class AuthSession:
    session_id: str
    provider: Literal["openai_sub", "google_sub"]
    status: Literal["pending", "authenticated", "failed"] = "pending"
    message: str = "Waiting for authentication to complete..."
    login_url: str | None = None
    user_code: str | None = None
    raw_hint: str = ""
    process: asyncio.subprocess.Process | subprocess.Popen[bytes] | None = None
    output_lines: list[str] = field(default_factory=list)
    created_at: float = field(default_factory=time.time)
    reader_tasks: list[asyncio.Task[Any]] = field(default_factory=list)


_SESSIONS: dict[str, AuthSession] = {}


def _prune_old_sessions() -> None:
    cutoff = time.time() - _SESSION_TTL_SECONDS
    stale = [sid for sid, sess in _SESSIONS.items() if sess.created_at < cutoff]
    for sid in stale:
        sess = _SESSIONS.pop(sid, None)
        if sess and sess.process is not None:
            try:
                if sess.process.returncode is None:
                    sess.process.terminate()
            except Exception:
                pass


def _env_with_no_browser(no_browser: bool = True) -> dict[str, str]:
    env = os.environ.copy()
    if no_browser:
        env["NO_BROWSER"] = "true"
        env["BROWSER"] = "none"
    return env


async def _run_cli_capture(
    cmd: list[str],
    timeout: float = 6.0,
    no_browser: bool = True,
) -> tuple[int, str]:
    proc: asyncio.subprocess.Process | None = None
    argv = build_cli_argv(cmd[0], cmd[1:]) if cmd else cmd
    try:
        proc = await asyncio.create_subprocess_exec(
            *argv,
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
            env=_env_with_no_browser(no_browser),
        )
        stdout_b, stderr_b = await asyncio.wait_for(proc.communicate(), timeout=timeout)
        combined = _strip_ansi(
            (stdout_b.decode("utf-8", errors="replace") + "\n" + stderr_b.decode("utf-8", errors="replace")).strip()
        )
        return int(proc.returncode or 0), combined
    except asyncio.TimeoutError:
        if proc is not None and proc.returncode is None:
            try:
                proc.kill()
                await proc.wait()
            except Exception:
                pass
        return -1, "Timed out checking CLI status."
    except Exception as exc:
        return -1, str(exc)


_SESSION_TTL_SECONDS = 900.0


_EMAIL_RE = re.compile(r"([\w.+-]+@[\w-]+\.[\w.-]+)")
_CACHE_TTL_SECONDS = 300.0
_AGY_USAGE_CACHE: dict[str, Any] = {"ts": 0.0, "summary": "", "refreshing": False}
_CODEX_DOCTOR_CACHE: dict[str, Any] = {"ts": 0.0, "version": "", "model": "", "auth_mode": "", "refreshing": False}


def _account_labels_path() -> Path:
    return settings.data_dir / "account_labels.json"


def _load_account_labels() -> dict[str, str]:
    p = _account_labels_path()
    if not p.exists():
        return {}
    try:
        data = json.loads(p.read_text(encoding="utf-8"))
        if isinstance(data, dict):
            return {str(k): str(v) for k, v in data.items()}
    except Exception:
        pass
    return {}


def _save_account_label(provider: str, label: str) -> dict[str, str]:
    labels = _load_account_labels()
    cleaned = label.strip()[:120]
    if cleaned:
        labels[provider] = cleaned
    else:
        labels.pop(provider, None)
    settings.data_dir.mkdir(parents=True, exist_ok=True)
    _account_labels_path().write_text(json.dumps(labels, indent=2) + "\n", encoding="utf-8")
    return labels


def _parse_agy_usage_lines(output: str) -> str:
    parts: list[str] = []
    for line in output.splitlines():
        cols = [c.strip() for c in line.split("\t") if c.strip()]
        if len(cols) >= 3:
            group, metric, val = cols[0], cols[1], cols[2]
            short_metric = "Weekly" if "weekly" in metric.lower() else ("5h" if "five" in metric.lower() else metric)
            short_group = "Gemini" if "gemini" in group.lower() else ("Claude/GPT" if "claude" in group.lower() else group)
            parts.append(f"{short_group} {short_metric}: {val}")
    return " · ".join(parts[:4])


async def _refresh_agy_usage_bg(agy_exe: str) -> None:
    if _AGY_USAGE_CACHE["refreshing"]:
        return
    _AGY_USAGE_CACHE["refreshing"] = True
    try:
        rc, out = await _run_cli_capture([agy_exe, "usage"], timeout=10.0, no_browser=True)
        if rc == 0 and out.strip():
            _AGY_USAGE_CACHE["summary"] = _parse_agy_usage_lines(out)
        _AGY_USAGE_CACHE["ts"] = time.time()
    finally:
        _AGY_USAGE_CACHE["refreshing"] = False


async def _refresh_codex_doctor_bg(codex_exe: str) -> None:
    if _CODEX_DOCTOR_CACHE["refreshing"]:
        return
    _CODEX_DOCTOR_CACHE["refreshing"] = True
    try:
        rc, out = await _run_cli_capture([codex_exe, "doctor", "--json"], timeout=22.0, no_browser=True)
        if rc == 0 and out.strip():
            start_idx = out.find("{")
            if start_idx >= 0:
                payload = json.loads(out[start_idx:])
                _CODEX_DOCTOR_CACHE["version"] = str(payload.get("codexVersion") or "")
                checks = payload.get("checks") or {}
                cfg_details = ((checks.get("config.load") or {}).get("details")) or {}
                auth_details = ((checks.get("auth.credentials") or {}).get("details")) or {}
                _CODEX_DOCTOR_CACHE["model"] = str(cfg_details.get("model") or "")
                _CODEX_DOCTOR_CACHE["auth_mode"] = str(auth_details.get("stored auth mode") or "")
        _CODEX_DOCTOR_CACHE["ts"] = time.time()
    except Exception:
        _CODEX_DOCTOR_CACHE["ts"] = time.time()
    finally:
        _CODEX_DOCTOR_CACHE["refreshing"] = False


async def _check_google_sub() -> dict[str, Any]:
    agy = _find_cli(settings.agy_cli_bin)
    if agy:
        rc, output = await _run_cli_capture([agy, "login", "--status"], timeout=8.0, no_browser=True)
        authenticated = (rc == 0) and ("not logged in" not in output.lower()) and ("not signed in" not in output.lower())
        email_m = _EMAIL_RE.search(output)
        account_email = email_m.group(1) if email_m else _load_account_labels().get("google_sub", "")
        if authenticated and (time.time() - _AGY_USAGE_CACHE["ts"] > _CACHE_TTL_SECONDS):
            try:
                asyncio.create_task(_refresh_agy_usage_bg(agy))
            except RuntimeError:
                pass
        plan_type = "Shared Google AI Pro / Ultra & Antigravity Plan ($0 extra API billing)"
        quota_summary = _AGY_USAGE_CACHE["summary"]
        detail = (
            f"Signed in as {account_email} · Shared Google AI Pro & Antigravity Subscription"
            if authenticated and account_email
            else ("Signed in via official Antigravity CLI." if authenticated else "Tap Sign in with Google below.")
        )
        return {
            "installed": True,
            "authenticated": authenticated,
            "label": "Google AI Pro · Antigravity Subscription",
            "account_email": account_email,
            "plan_type": plan_type,
            "active_model": "Gemini Neon (High)",
            "quota_summary": quota_summary,
            "detail": detail,
        }
    exe = _find_cli(settings.gemini_cli_bin)
    if not exe:
        return {
            "installed": False,
            "authenticated": False,
            "label": "Google AI Pro · Antigravity Subscription",
            "account_email": "",
            "plan_type": "Shared Google AI Pro / Ultra Plan",
            "active_model": "",
            "quota_summary": "",
            "detail": "Official Antigravity CLI (agy) not installed.",
        }
    rc, output = await _run_cli_capture([exe, "--skip-trust", "--list-models"], timeout=8.0, no_browser=True)
    low = output.lower()
    authenticated = rc == 0 and "not supported for gemini code assist" not in low and "available gemini models" in low
    return {
        "installed": True,
        "authenticated": authenticated,
        "label": "Google AI Subscription",
        "account_email": _load_account_labels().get("google_sub", ""),
        "plan_type": "Google AI Subscription",
        "active_model": "Gemini Pro",
        "quota_summary": "",
        "detail": "Authenticated." if authenticated else "Sign in with Google via Antigravity CLI (agy).",
    }


async def _check_openai_sub() -> dict[str, Any]:
    exe = _find_cli(settings.codex_cli_bin)
    if not exe:
        return {
            "installed": False,
            "authenticated": False,
            "label": "ChatGPT Plus / Pro (OpenAI Codex)",
            "account_email": "",
            "plan_type": "ChatGPT Plus / Pro Subscription ($0 extra API billing)",
            "active_model": "",
            "quota_summary": "",
            "detail": "Official @openai/codex not installed.",
        }
    rc, output = await _run_cli_capture([exe, "login", "status"], timeout=6.0, no_browser=True)
    authenticated = (rc == 0) and ("not logged in" not in output.lower())
    if authenticated and (time.time() - _CODEX_DOCTOR_CACHE["ts"] > _CACHE_TTL_SECONDS):
        try:
            asyncio.create_task(_refresh_codex_doctor_bg(exe))
        except RuntimeError:
            pass
    saved_label = _load_account_labels().get("openai_sub", "")
    active_model = _CODEX_DOCTOR_CACHE["model"] or ("gpt-6.3-astra" if authenticated else "")
    codex_ver = _CODEX_DOCTOR_CACHE["version"]
    account_email = saved_label if saved_label else ("ChatGPT OAuth Session (Active)" if authenticated else "")
    quota_parts: list[str] = []
    if codex_ver:
        quota_parts.append(f"Codex CLI v{codex_ver}")
    if authenticated:
        quota_parts.append("ChatGPT OAuth Active")
    quota_summary = " · ".join(quota_parts)
    if authenticated:
        ver_suffix = f" (Codex v{codex_ver})" if codex_ver else ""
        detail = f"Connected via ChatGPT OAuth · Active model: {active_model or 'ChatGPT Pro'}{ver_suffix}"
    else:
        detail = "Not logged in. Tap Sign in with ChatGPT Plus/Pro."
    return {
        "installed": True,
        "authenticated": authenticated,
        "label": "ChatGPT Plus / Pro (OpenAI Codex)",
        "account_email": account_email,
        "plan_type": "ChatGPT Plus / Pro Subscription ($0 extra API billing)",
        "active_model": active_model,
        "quota_summary": quota_summary,
        "detail": detail,
    }


def _parse_gh_account(output: str) -> str:
    """Extract the active GitHub account name from `gh auth status` output."""
    current_account = ""
    fallback_account = ""
    for line in output.splitlines():
        acc_m = re.search(r"account\s+([A-Za-z0-9-]+)", line)
        if acc_m:
            current_account = acc_m.group(1)
            if not fallback_account:
                fallback_account = current_account
        if "Active account: true" in line and current_account:
            return current_account
    return fallback_account


async def _check_github() -> dict[str, Any]:
    gh_exe = shutil.which("gh")
    account = ""
    authenticated = bool(settings.github_token.strip())
    if gh_exe:
        rc, output = await _run_cli_capture([gh_exe, "auth", "status"], timeout=6.0, no_browser=True)
        account = _parse_gh_account(output)
        if rc == 0:
            authenticated = True
    return {
        "authenticated": authenticated,
        "account": account,
        "repo": settings.github_repo,
    }


async def query_local_models(timeout: float = 1.5) -> dict[str, Any]:
    """Ping LOCAL_LLM_BASE_URL/models (or Ollama /api/tags fallback) with short timeout."""
    base = settings.local_llm_base_url.rstrip("/")
    headers: dict[str, str] = {}
    if settings.local_llm_api_key:
        headers["Authorization"] = f"Bearer {settings.local_llm_api_key}"

    models_url = f"{base}/models"
    root_base = re.sub(r"/v1$", "", base)
    tags_url = f"{root_base}/api/tags"

    async with httpx.AsyncClient(timeout=timeout) as client:
        try:
            resp = await client.get(models_url, headers=headers)
            if resp.status_code < 400:
                payload = resp.json()
                data = payload.get("data") if isinstance(payload, dict) else None
                if isinstance(data, list):
                    names = [str(item.get("id")) for item in data if isinstance(item, dict) and item.get("id")]
                    return {"reachable": True, "models": names}
        except Exception:
            pass

        try:
            resp = await client.get(tags_url)
            if resp.status_code < 400:
                payload = resp.json()
                items = payload.get("models") if isinstance(payload, dict) else None
                if isinstance(items, list):
                    names = [str(item.get("name")) for item in items if isinstance(item, dict) and item.get("name")]
                    return {"reachable": True, "models": names}
        except Exception:
            pass

    return {"reachable": False, "models": []}


async def _pump_stream(
    stream: asyncio.StreamReader | None,
    session: AuthSession,
    ready_event: asyncio.Event,
    preferred_url_re: re.Pattern[str] | None,
    require_code: bool = False,
    strict_url: bool = False,
) -> None:
    if stream is None:
        return
    try:
        while True:
            raw = await stream.readline()
            if not raw:
                break
            line = _strip_ansi(raw.decode("utf-8", errors="replace")).strip()
            if not line:
                continue
            session.output_lines.append(line)
            if len(session.output_lines) > 200:
                session.output_lines = session.output_lines[-200:]
            url, code = _extract_url_and_code(line, preferred_url_re, strict_url=strict_url)
            if url and not session.login_url:
                session.login_url = url
            if code and not session.user_code:
                session.user_code = code
            session.raw_hint = "\n".join(session.output_lines[-8:])
            if require_code:
                if session.login_url and session.user_code:
                    ready_event.set()
            elif session.login_url or session.user_code:
                ready_event.set()
    except asyncio.CancelledError:
        raise
    except Exception:
        pass


async def _monitor_async_process(proc: asyncio.subprocess.Process, session: AuthSession) -> None:
    try:
        rc = await proc.wait()
        if session.reader_tasks:
            await asyncio.gather(*session.reader_tasks, return_exceptions=True)
        if rc == 0:
            session.status = "authenticated"
            session.message = "Authentication completed successfully."
        else:
            session.status = "failed"
            tail = " ".join(session.output_lines[-3:]).strip()
            session.message = tail or f"Auth CLI exited with code {rc}."
    except asyncio.CancelledError:
        if proc.returncode is None:
            proc.terminate()
        raise
    except Exception as exc:
        session.status = "failed"
        session.message = str(exc)


async def _monitor_popen_process(proc: subprocess.Popen[bytes], session: AuthSession) -> None:
    try:
        rc = await asyncio.to_thread(proc.wait)
        if rc == 0:
            session.status = "authenticated"
            session.message = "Authentication completed successfully."
        else:
            session.status = "failed"
            session.message = f"Google sign-in process exited with code {rc}."
    except asyncio.CancelledError:
        if proc.poll() is None:
            proc.terminate()
        raise
    except Exception as exc:
        session.status = "failed"
        session.message = str(exc)


# ---------- Schemas ----------

class GoogleStartRequest(BaseModel):
    open_on_host: bool = False


class GoogleCodeRequest(BaseModel):
    session_id: str = Field(min_length=1)
    code: str = Field(min_length=1)


class ApiKeyRequest(BaseModel):
    provider: Literal["google", "openai", "anthropic", "github"]
    api_key: str


class AccountLabelRequest(BaseModel):
    provider: Literal["google_sub", "openai_sub"]
    account_label: str


# ---------- Routes ----------

@router.get("/status", dependencies=[Depends(require_auth)])
async def auth_status() -> dict[str, Any]:
    google_sub, openai_sub, github, local = await asyncio.gather(
        _check_google_sub(),
        _check_openai_sub(),
        _check_github(),
        query_local_models(timeout=1.5),
    )
    return {
        "google_sub": google_sub,
        "openai_sub": openai_sub,
        "google_api": {
            "authenticated": bool(settings.gemini_api_key.strip()),
            "key_url": "https://aistudio.google.com/app/apikey",
        },
        "openai_api": {
            "authenticated": bool(settings.openai_api_key.strip()),
            "key_url": "https://platform.openai.com/api-keys",
        },
        "anthropic_api": {
            "authenticated": bool(settings.anthropic_api_key.strip()),
            "key_url": "https://console.anthropic.com/settings/keys",
        },
        "github": github,
        "local": local,
    }


@router.post("/openai/device-start", dependencies=[Depends(require_auth)])
async def openai_device_start() -> dict[str, Any]:
    _prune_old_sessions()
    exe = _find_cli(settings.codex_cli_bin)
    if not exe:
        raise HTTPException(
            status_code=503,
            detail="Official @openai/codex CLI is not installed. Run scripts/install_subscription_clis.ps1 first.",
        )

    session_id = f"auth_oai_{uuid.uuid4().hex[:12]}"
    session = AuthSession(
        session_id=session_id,
        provider="openai_sub",
        message="Starting OpenAI device authorization flow...",
    )
    _SESSIONS[session_id] = session

    try:
        proc = await asyncio.create_subprocess_exec(
            *build_cli_argv(exe, ["login", "--device-auth"]),
            stdin=asyncio.subprocess.PIPE,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
            env=_env_with_no_browser(True),
        )
    except Exception as exc:
        session.status = "failed"
        session.message = str(exc)
        raise HTTPException(status_code=500, detail=f"Failed to start codex device auth: {exc}")

    session.process = proc
    ready = asyncio.Event()
    t_out = asyncio.create_task(_pump_stream(proc.stdout, session, ready, _OPENAI_URL_RE, require_code=True))
    t_err = asyncio.create_task(_pump_stream(proc.stderr, session, ready, _OPENAI_URL_RE, require_code=True))
    session.reader_tasks = [t_out, t_err]
    asyncio.create_task(_monitor_async_process(proc, session))

    # Wait until BOTH verification URL and real hyphenated XXXX-XXXXX code are captured
    try:
        await asyncio.wait_for(ready.wait(), timeout=6.0)
    except asyncio.TimeoutError:
        pass

    return {
        "session_id": session.session_id,
        "login_url": session.login_url or "https://auth.openai.com/codex/device",
        "user_code": session.user_code or "",
        "status": session.status,
        "raw_hint": session.raw_hint or "Open the link, sign in with ChatGPT, and enter the one-time code.",
    }


@router.post("/google/start", dependencies=[Depends(require_auth)])
async def google_start(req: GoogleStartRequest | None = None) -> dict[str, Any]:
    _prune_old_sessions()
    body = req or GoogleStartRequest()
    agy = _find_cli(settings.agy_cli_bin)
    exe = agy or _find_cli(settings.gemini_cli_bin)
    if not exe:
        raise HTTPException(
            status_code=503,
            detail="Official Google Antigravity CLI (agy) is not installed on this workstation.",
        )

    session_id = f"auth_ggl_{uuid.uuid4().hex[:12]}"
    session = AuthSession(
        session_id=session_id,
        provider="google_sub",
        message="Waiting for Google OAuth sign-in...",
    )
    _SESSIONS[session_id] = session

    if body.open_on_host:
        host_args = ["login"] if agy else ["--skip-trust"]
        try:
            popen_proc = subprocess.Popen(
                build_cli_argv(exe, host_args),
                stdin=subprocess.PIPE,
                stdout=subprocess.PIPE,
                stderr=subprocess.PIPE,
                env=_env_with_no_browser(False),
            )
            session.process = popen_proc
            asyncio.create_task(_monitor_popen_process(popen_proc, session))
        except Exception as exc:
            session.status = "failed"
            session.message = str(exc)
            raise HTTPException(status_code=500, detail=f"Failed to launch Google login on host: {exc}")
        return {
            "session_id": session.session_id,
            "login_url": "",
            "instructions": (
                "Google Sign-In opened in your Windows browser. Finish signing in — status updates automatically."
            ),
            "status": session.status,
            "can_open_on_host": True,
        }

    headless_args = ["login", "--no-browser"] if agy else ["--skip-trust"]
    try:
        proc = await asyncio.create_subprocess_exec(
            *build_cli_argv(exe, headless_args),
            stdin=asyncio.subprocess.PIPE,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
            env=_env_with_no_browser(True),
        )
    except Exception as exc:
        session.status = "failed"
        session.message = str(exc)
        raise HTTPException(status_code=500, detail=f"Failed to start Google OAuth flow: {exc}")

    session.process = proc
    ready = asyncio.Event()
    t_out = asyncio.create_task(_pump_stream(proc.stdout, session, ready, _GOOGLE_URL_RE, strict_url=True))
    t_err = asyncio.create_task(_pump_stream(proc.stderr, session, ready, _GOOGLE_URL_RE, strict_url=True))
    session.reader_tasks = [t_out, t_err]
    asyncio.create_task(_monitor_async_process(proc, session))

    try:
        await asyncio.wait_for(ready.wait(), timeout=6.0)
    except asyncio.TimeoutError:
        pass

    instructions = (
        "Complete Google Sign-In in the browser, copy the authorization code shown on screen, and paste it below."
        if session.login_url
        else "Tap 'Open Login on Windows PC' or check the workstation browser window to complete Google Sign-In."
    )
    return {
        "session_id": session.session_id,
        "login_url": session.login_url or "",
        "instructions": instructions,
        "status": session.status,
        "can_open_on_host": True,
    }


@router.post("/google/code", dependencies=[Depends(require_auth)])
async def google_submit_code(req: GoogleCodeRequest) -> dict[str, Any]:
    session = _SESSIONS.get(req.session_id)
    if not session:
        raise HTTPException(status_code=404, detail="Auth session not found.")
    proc = session.process
    if proc is None:
        raise HTTPException(status_code=409, detail="Auth session has no active process.")

    payload = (req.code.strip() + "\n").encode("utf-8")
    try:
        if isinstance(proc, subprocess.Popen):
            if proc.poll() is not None or proc.stdin is None:
                raise HTTPException(status_code=409, detail="Auth session process is no longer running.")
            proc.stdin.write(payload)
            proc.stdin.flush()
        else:
            if proc.returncode is not None or proc.stdin is None:
                raise HTTPException(status_code=409, detail="Auth session process is no longer running.")
            proc.stdin.write(payload)
            await proc.stdin.drain()
    except HTTPException:
        raise
    except Exception as exc:
        raise HTTPException(status_code=500, detail=f"Failed writing auth code to stdin: {exc}")

    session.message = "Authorization code submitted; waiting for CLI verification."
    return {"sent": True, "session_id": session.session_id, "status": session.status}


@router.get("/session/{session_id}", dependencies=[Depends(require_auth)])
async def get_auth_session(session_id: str) -> dict[str, Any]:
    _prune_old_sessions()
    session = _SESSIONS.get(session_id)
    if not session:
        return {
            "session_id": session_id,
            "provider": "unknown",
            "status": "not_found",
            "message": "Auth session not found or expired.",
        }
    return {
        "session_id": session.session_id,
        "provider": session.provider,
        "status": session.status,
        "message": session.message,
    }


@router.post("/apikey", dependencies=[Depends(require_auth)])
async def save_api_key(req: ApiKeyRequest) -> dict[str, Any]:
    try:
        settings.save_credential(req.provider, req.api_key)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
    return {
        "saved": True,
        "provider": req.provider,
        "authenticated": bool(req.api_key.strip()),
    }


@router.post("/account-label", dependencies=[Depends(require_auth)])
async def save_account_label(req: AccountLabelRequest) -> dict[str, Any]:
    labels = _save_account_label(req.provider, req.account_label)
    return {
        "saved": True,
        "provider": req.provider,
        "account_label": labels.get(req.provider, ""),
    }
