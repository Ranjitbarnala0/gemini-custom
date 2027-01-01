from __future__ import annotations

import asyncio
import json
import shutil
from typing import AsyncIterator

from app.config import build_cli_argv, resolve_cli_exe, settings
from app.memory.context_compiler import CompiledContext
from app.providers.base import ProviderAdapter, ProviderEvent


_AGY_MODEL_ALIASES: dict[str, str | None] = {
    "default": None,
    "gemini-sub-default": None,
    "agy-default": None,
    "gemini-4-neon": "gemini-4-neon-high",
    "gemini-4-carbon": "gemini-4-carbon-high",
    "gemini-helium": "gemini-helium-high",
    "gemini-4-hydrogen": "gemini-4-hydrogen-high",
}


def _normalize_agy_model(model: str) -> str | None:
    clean = (model or "").strip().lower()
    if not clean:
        return None
    if clean in _AGY_MODEL_ALIASES:
        return _AGY_MODEL_ALIASES[clean]
    return model.strip()


class GeminiSubCliAdapter(ProviderAdapter):
    """Official Google Subscription CLI adapter:
    - Primary: Official Google Antigravity CLI (`agy -p ... --output-format stream-json`, OAuth subscription)
    - Fallback: Official `@google/gemini-cli` (`--skip-trust`, when GEMINI_API_KEY/GCP project is configured)
    Zero cookie scraping, zero undocumented RPCs.
    """

    provider_id = "google-sub"

    def _agy_binary(self) -> str | None:
        return resolve_cli_exe(settings.agy_cli_bin)

    def _gemini_binary(self) -> str | None:
        return resolve_cli_exe(settings.gemini_cli_bin)

    def status(self) -> dict:
        agy = self._agy_binary()
        gem = self._gemini_binary()
        exe = agy or gem
        label = "Google AI Subscription (agy OAuth)" if agy else "Google Subscription (gemini-cli)"
        hint = (
            "Ready via official Antigravity CLI (agy)."
            if agy
            else ("Installed via gemini-cli." if gem else "Install Antigravity CLI (`agy`) to use Google AI Pro/Ultra.")
        )
        return {
            "provider": self.provider_id,
            "label": label,
            "available": exe is not None,
            "binary": exe or "",
            "setup_hint": hint,
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        agy = self._agy_binary()
        if agy:
            async for evt in self._stream_agy(agy, compiled, model):
                yield evt
            return

        gem = self._gemini_binary()
        if not gem:
            yield ProviderEvent(
                "error",
                {"message": "Neither `agy` nor `gemini` CLI is installed on this workstation."},
            )
            return

        cmd = [gem, "--skip-trust", "--output-format", "stream-json"]
        if model and model not in {"default", "gemini-sub-default"}:
            cmd.extend(["-m", model])
        cmd.extend(["-p", "Respond to the full compiled context provided on stdin."])

        proc = await asyncio.create_subprocess_exec(
            *build_cli_argv(cmd[0], cmd[1:]),
            stdin=asyncio.subprocess.PIPE,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        assert proc.stdin is not None and proc.stdout is not None and proc.stderr is not None
        try:
            proc.stdin.write(compiled.flat_prompt.encode("utf-8"))
            await proc.stdin.drain()
            proc.stdin.close()
            emitted = False
            while True:
                line_bytes = await proc.stdout.readline()
                if not line_bytes:
                    break
                line = line_bytes.decode("utf-8", errors="replace").strip()
                if not line:
                    continue
                try:
                    evt = json.loads(line)
                    etype = evt.get("type") or evt.get("event")
                    if etype in {"message", "delta", "content"} and evt.get("role", "assistant") == "assistant":
                        text = evt.get("content") or evt.get("text") or evt.get("delta") or ""
                        if isinstance(text, str) and text:
                            emitted = True
                            yield ProviderEvent("text.delta", {"delta": text})
                    elif etype in {"result", "done"} and not emitted:
                        text = evt.get("response") or evt.get("text") or ""
                        if isinstance(text, str) and text:
                            emitted = True
                            yield ProviderEvent("text.delta", {"delta": text})
                except json.JSONDecodeError:
                    emitted = True
                    yield ProviderEvent("text.delta", {"delta": line + "\n"})
            rc = await proc.wait()
            if rc != 0 and not emitted:
                err_txt = (await proc.stderr.read()).decode("utf-8", errors="replace").strip()
                yield ProviderEvent("error", {"message": err_txt or f"CLI exited with code {rc}."})
        finally:
            if proc.returncode is None:
                proc.terminate()

    async def _stream_agy(
        self,
        exe: str,
        compiled: CompiledContext,
        model: str,
    ) -> AsyncIterator[ProviderEvent]:
        cmd = [exe, "--output-format", "stream-json"]
        resolved_model = _normalize_agy_model(model)
        if resolved_model:
            cmd.extend(["--model", resolved_model])
        # Pass prompt concisely via -p using stdin content or bounded prompt argument
        cmd.extend(["-p", compiled.flat_prompt[:28000]])

        proc = await asyncio.create_subprocess_exec(
            *build_cli_argv(cmd[0], cmd[1:]),
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        assert proc.stdout is not None and proc.stderr is not None

        emitted = False
        try:
            while True:
                line_bytes = await proc.stdout.readline()
                if not line_bytes:
                    break
                line = line_bytes.decode("utf-8", errors="replace").strip()
                if not line:
                    continue
                try:
                    evt = json.loads(line)
                except json.JSONDecodeError:
                    emitted = True
                    yield ProviderEvent("text.delta", {"delta": line + "\n"})
                    continue

                etype = evt.get("event") or evt.get("type")
                if etype == "step_update":
                    upd = evt.get("step_update") or {}
                    delta = upd.get("text_delta") or ""
                    if isinstance(delta, str) and delta:
                        emitted = True
                        yield ProviderEvent("text.delta", {"delta": delta})
                elif etype == "result":
                    res = evt.get("result") or {}
                    if res.get("status") == "ERROR" and res.get("error"):
                        yield ProviderEvent("error", {"message": str(res["error"])})
                        return
                    resp_text = res.get("response") or ""
                    if isinstance(resp_text, str) and resp_text and not emitted:
                        emitted = True
                        yield ProviderEvent("text.delta", {"delta": resp_text})

            rc = await proc.wait()
            if rc != 0 and not emitted:
                err_txt = (await proc.stderr.read()).decode("utf-8", errors="replace").strip()
                yield ProviderEvent(
                    "error",
                    {
                        "message": err_txt
                        or "Not signed in to Google Antigravity CLI yet. Open Settings → Manage account → Sign in with Google."
                    },
                )
        finally:
            if proc.returncode is None:
                proc.terminate()
