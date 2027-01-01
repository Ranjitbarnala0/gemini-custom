from __future__ import annotations

import asyncio
import json
from typing import AsyncIterator

from app.config import build_cli_argv, resolve_cli_exe, settings
from app.memory.context_compiler import CompiledContext
from app.providers.base import ProviderAdapter, ProviderEvent
from app.providers.thinking_parser import ThinkingStreamSplitter


def _map_codex_effort(effort: str | None) -> str:
    clean = (effort or "high").strip().lower()
    if clean in {"none", "low"}:
        return "low"
    if clean == "medium":
        return "medium"
    return "high"


class CodexSubCliAdapter(ProviderAdapter):
    """Official `@openai/codex` subscription adapter (ChatGPT Plus/Pro OAuth via `codex login`)."""

    provider_id = "openai-sub"

    def _binary(self) -> str | None:
        return resolve_cli_exe(settings.codex_cli_bin)

    def status(self) -> dict:
        exe = self._binary()
        return {
            "provider": self.provider_id,
            "label": "OpenAI Plus/Pro Subscription (codex OAuth)",
            "available": exe is not None,
            "binary": exe or "",
            "setup_hint": (
                "Ready via official @openai/codex."
                if exe
                else "Run .\\scripts\\install_subscription_clis.ps1 then sign in once with `codex login`."
            ),
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
        reasoning_effort: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        exe = self._binary()
        if not exe:
            yield ProviderEvent(
                "error",
                {
                    "message": (
                        "Official @openai/codex CLI is not installed on this workstation. "
                        "Run scripts\\install_subscription_clis.ps1 and authenticate with `codex login`."
                    )
                },
            )
            return

        effort = _map_codex_effort(reasoning_effort or getattr(compiled, "reasoning_effort", "high"))
        cmd = [
            exe,
            "exec",
            "--skip-git-repo-check",
            "--ephemeral",
            "--reasoning-summary",
            "detailed",
            "--effort",
            effort,
            "--json",
        ]
        if model and model not in {"default", "codex-sub-default"}:
            cmd.extend(["-m", model])
        cmd.append("-")

        proc = await asyncio.create_subprocess_exec(
            *build_cli_argv(cmd[0], cmd[1:]),
            stdin=asyncio.subprocess.PIPE,
            stdout=asyncio.subprocess.PIPE,
            stderr=asyncio.subprocess.PIPE,
        )
        assert proc.stdin is not None and proc.stdout is not None and proc.stderr is not None

        splitter = ThinkingStreamSplitter()
        native_thought_emitted = False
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
                    etype = evt.get("type", "")
                    if etype == "response.reasoning_summary_text.delta" and evt.get("delta"):
                        native_thought_emitted = True
                        yield ProviderEvent("thought.delta", {"text": str(evt["delta"])})
                    elif etype in {"item.completed", "item.updated"}:
                        item = evt.get("item") or {}
                        itype = item.get("type", "")
                        if itype == "reasoning":
                            summary = item.get("summary")
                            if isinstance(summary, list):
                                txt = "\n".join(
                                    s.get("text", "") if isinstance(s, dict) else str(s)
                                    for s in summary
                                ).strip()
                                if txt:
                                    native_thought_emitted = True
                                    yield ProviderEvent("thought.delta", {"text": txt})
                            elif item.get("text"):
                                native_thought_emitted = True
                                yield ProviderEvent("thought.delta", {"text": str(item["text"])})
                        elif itype == "agent_message" and item.get("text"):
                            for kind, part in splitter.feed(str(item["text"])):
                                if kind == "thought":
                                    if not native_thought_emitted:
                                        yield ProviderEvent("thought.delta", {"text": part})
                                else:
                                    emitted_any = True
                                    yield ProviderEvent("text.delta", {"delta": part})
                    elif etype == "response.output_text.delta" and evt.get("delta"):
                        for kind, part in splitter.feed(str(evt["delta"])):
                            if kind == "thought":
                                if not native_thought_emitted:
                                    yield ProviderEvent("thought.delta", {"text": part})
                            else:
                                emitted_any = True
                                yield ProviderEvent("text.delta", {"delta": part})
                    elif etype == "message" and evt.get("text"):
                        for kind, part in splitter.feed(str(evt["text"])):
                            if kind == "thought":
                                if not native_thought_emitted:
                                    yield ProviderEvent("thought.delta", {"text": part})
                            else:
                                emitted_any = True
                                yield ProviderEvent("text.delta", {"delta": part})
                    elif etype == "turn.completed" and evt.get("usage"):
                        yield ProviderEvent("meta", {"usage": evt.get("usage")})
                except json.JSONDecodeError:
                    emitted_any = True
                    yield ProviderEvent("text.delta", {"delta": line + "\n"})

            for kind, part in splitter.flush():
                if kind == "thought":
                    if not native_thought_emitted:
                        yield ProviderEvent("thought.delta", {"text": part})
                else:
                    emitted_any = True
                    yield ProviderEvent("text.delta", {"delta": part})

            rc = await proc.wait()
            if rc != 0 and not emitted_any:
                err_txt = (await proc.stderr.read()).decode("utf-8", errors="replace").strip()
                yield ProviderEvent(
                    "error",
                    {"message": err_txt or f"codex CLI exited with code {rc}. Run `codex login` to sign in."},
                )
        finally:
            if proc.returncode is None:
                proc.terminate()
