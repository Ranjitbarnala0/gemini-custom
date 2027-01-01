from __future__ import annotations

import asyncio
import json
from typing import AsyncIterator

from app.config import build_cli_argv, resolve_cli_exe, settings
from app.memory.context_compiler import CompiledContext
from app.providers.base import ProviderAdapter, ProviderEvent
from app.providers.thinking_parser import ThinkingStreamSplitter

_EFFORT_SUFFIXES = ("-xhigh", "-high", "-medium", "-low")
_BASE_FAMILY_ALIASES = {
    "default": "gemini-4-neon",
    "gemini-sub-default": "gemini-4-neon",
    "agy-default": "gemini-4-neon",
    "gemini-4-neon": "gemini-4-neon",
    "gemini-4-carbon": "gemini-4-carbon",
    "gemini-helium": "gemini-helium",
    "gemini-4-hydrogen": "gemini-4-hydrogen",
    "claude-opus-5-5": "claude-opus-5-5",
    "claude-sonnet-5-5": "claude-sonnet-5-5",
    "gemini-pro-orchestrator-neon": "gemini-pro-orchestrator-neon",
    "gemini-pro-orchestrator": "gemini-pro-orchestrator",
}
_NO_XHIGH_FAMILIES = {"gemini-4-carbon", "claude-opus-5-5", "claude-sonnet-5-5"}
_UNSUFFIXED_SLUGS = {"gemini-pro-orchestrator-neon", "gemini-pro-orchestrator"}


def _resolve_agy_model_and_effort(model: str, effort: str = "high") -> tuple[str | None, str]:
    clean_model = (model or "").strip().lower()
    clean_effort = (effort or "high").strip().lower()
    if clean_effort not in {"none", "low", "medium", "high", "xhigh"}:
        clean_effort = "high"

    if not clean_model:
        base = "gemini-4-neon"
    elif clean_model in _BASE_FAMILY_ALIASES:
        base = _BASE_FAMILY_ALIASES[clean_model]
    else:
        # Strip any explicit suffix so the user's Reasoning Effort pill always wins
        base = clean_model
        for suf in _EFFORT_SUFFIXES:
            if base.endswith(suf):
                base = base[: -len(suf)]
                break
        base = _BASE_FAMILY_ALIASES.get(base, base)

    if base in _UNSUFFIXED_SLUGS:
        eff_flag = "low" if clean_effort == "none" else clean_effort
        return base, eff_flag

    if clean_effort == "none":
        return f"{base}-low", "none"
    if clean_effort == "xhigh" and base in _NO_XHIGH_FAMILIES:
        return f"{base}-high", "high"
    return f"{base}-{clean_effort}", clean_effort


def _normalize_agy_model(model: str) -> str | None:
    slug, _ = _resolve_agy_model_and_effort(model, "high")
    return slug


class GeminiSubCliAdapter(ProviderAdapter):
    """Official Google Antigravity CLI subscription adapter (`agy -p ... --model ... --effort ... --output-format stream-json`).
    Streams live `<thinking>...</thinking>` steps as `thought.delta` events plus exact thinking token/duration metrics.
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
        reasoning_effort: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        effort = reasoning_effort or getattr(compiled, "reasoning_effort", "high") or "high"
        agy = self._agy_binary()
        if agy:
            async for evt in self._stream_agy(agy, compiled, model, effort):
                yield evt
            return

        gem = self._gemini_binary()
        if not gem:
            yield ProviderEvent(
                "error",
                {"message": "Neither `agy` nor `gemini` CLI is installed on this workstation."},
            )
            return

        yield ProviderEvent(
            "error",
            {"message": "Google deprecated individual OAuth in `@google/gemini-cli`. Use Antigravity CLI (`agy`) or add a Google AI Studio API key."},
        )

    async def _stream_agy(
        self,
        exe: str,
        compiled: CompiledContext,
        model: str,
        effort: str,
    ) -> AsyncIterator[ProviderEvent]:
        resolved_model, resolved_effort = _resolve_agy_model_and_effort(model, effort)
        cmd = [exe, "--output-format", "stream-json"]
        if resolved_model:
            cmd.extend(["--model", resolved_model])
        # Newer `agy` rejects `--effort` when the model slug already encodes an effort suffix
        has_effort_suffix = bool(resolved_model) and resolved_model.endswith(_EFFORT_SUFFIXES)
        if resolved_effort and not has_effort_suffix:
            cmd.extend(["--effort", resolved_effort])
        cmd.extend(["-p", compiled.flat_prompt[:28000]])

        proc = await asyncio.create_subprocess_exec(
            *build_cli_argv(cmd[0], cmd[1:]),
            stdin=asyncio.subprocess.DEVNULL,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        assert proc.stdout is not None and proc.stderr is not None

        splitter = ThinkingStreamSplitter()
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
                    for kind, part in splitter.feed(line + "\n"):
                        emitted = True
                        yield ProviderEvent("thought.delta" if kind == "thought" else "text.delta", {"text": part} if kind == "thought" else {"delta": part})
                    continue

                etype = evt.get("event") or evt.get("type")
                if etype == "step_update":
                    upd = evt.get("step_update") or {}
                    # Handle any structured thought field if CLI exposes one
                    thought_txt = upd.get("thought_delta") or upd.get("thinking_delta") or ""
                    if isinstance(thought_txt, str) and thought_txt:
                        yield ProviderEvent("thought.delta", {"text": thought_txt})
                    delta = upd.get("text_delta") or ""
                    if isinstance(delta, str) and delta:
                        for kind, part in splitter.feed(delta):
                            emitted = True
                            yield ProviderEvent(
                                "thought.delta" if kind == "thought" else "text.delta",
                                {"text": part} if kind == "thought" else {"delta": part},
                            )
                    if upd.get("state") == "DONE" and upd.get("usage"):
                        yield ProviderEvent(
                            "meta",
                            {
                                "usage": upd.get("usage"),
                                "duration_seconds": upd.get("duration_seconds"),
                            },
                        )
                elif etype == "result":
                    res = evt.get("result") or {}
                    if res.get("status") == "ERROR" and res.get("error"):
                        yield ProviderEvent("error", {"message": str(res["error"])})
                        return
                    if res.get("usage"):
                        yield ProviderEvent(
                            "meta",
                            {
                                "usage": res.get("usage"),
                                "duration_seconds": res.get("duration_seconds"),
                            },
                        )
                    resp_text = res.get("response") or ""
                    if isinstance(resp_text, str) and resp_text and not emitted:
                        for kind, part in splitter.feed(resp_text):
                            emitted = True
                            yield ProviderEvent(
                                "thought.delta" if kind == "thought" else "text.delta",
                                {"text": part} if kind == "thought" else {"delta": part},
                            )

            for kind, part in splitter.flush():
                emitted = True
                yield ProviderEvent(
                    "thought.delta" if kind == "thought" else "text.delta",
                    {"text": part} if kind == "thought" else {"delta": part},
                )

            rc = await proc.wait()
            if rc != 0 and not emitted:
                err_txt = (await proc.stderr.read()).decode("utf-8", errors="replace").strip()
                yield ProviderEvent(
                    "error",
                    {
                        "message": err_txt
                        or "Not signed in to Google Antigravity CLI yet. Open Settings → Manage account → Switch Google Email."
                    },
                )
        finally:
            if proc.returncode is None:
                proc.terminate()
