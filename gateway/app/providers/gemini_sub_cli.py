from __future__ import annotations

import asyncio
import json
import shutil
from typing import AsyncIterator

from app.config import build_cli_argv, resolve_cli_exe, settings
from app.memory.context_compiler import CompiledContext
from app.providers.base import ProviderAdapter, ProviderEvent


class GeminiSubCliAdapter(ProviderAdapter):
    """Official `@google/gemini-cli` subscription adapter (OAuth Google login — zero cookie scraping)."""

    provider_id = "google-sub"

    def _binary(self) -> str | None:
        return resolve_cli_exe(settings.gemini_cli_bin)

    def status(self) -> dict:
        exe = self._binary()
        return {
            "provider": self.provider_id,
            "label": "Google Subscription (gemini-cli OAuth)",
            "available": exe is not None,
            "binary": exe or "",
            "setup_hint": (
                "Ready via official @google/gemini-cli."
                if exe
                else "Run .\\scripts\\install_subscription_clis.ps1 then sign in once with `gemini`."
            ),
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        exe = self._binary()
        if not exe:
            yield ProviderEvent(
                "error",
                {
                    "message": (
                        "Official @google/gemini-cli is not installed on this workstation. "
                        "Run scripts\\install_subscription_clis.ps1 and complete Google OAuth login with `gemini`."
                    )
                },
            )
            return

        cmd = [exe, "--output-format", "stream-json"]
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

            emitted_any = False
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
                    if etype in {"message", "delta", "content"}:
                        role = evt.get("role", "assistant")
                        if role == "assistant":
                            text = evt.get("content") or evt.get("text") or evt.get("delta") or ""
                            if isinstance(text, str) and text:
                                emitted_any = True
                                yield ProviderEvent("text.delta", {"delta": text})
                    elif etype in {"result", "done"}:
                        text = evt.get("response") or evt.get("text") or ""
                        if isinstance(text, str) and text and not emitted_any:
                            emitted_any = True
                            yield ProviderEvent("text.delta", {"delta": text})
                except json.JSONDecodeError:
                    emitted_any = True
                    yield ProviderEvent("text.delta", {"delta": line + "\n"})

            rc = await proc.wait()
            if rc != 0 and not emitted_any:
                err_txt = (await proc.stderr.read()).decode("utf-8", errors="replace").strip()
                yield ProviderEvent(
                    "error",
                    {"message": err_txt or f"gemini CLI exited with code {rc}. Ensure you ran `gemini` to sign in."},
                )
        finally:
            if proc.returncode is None:
                proc.terminate()
