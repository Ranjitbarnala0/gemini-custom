from __future__ import annotations

from typing import AsyncIterator

from app.config import settings
from app.memory.context_compiler import CompiledContext
from app.memory.tools import MEMORY_TOOL_DECLARATIONS, tool_executor
from app.providers.base import ProviderAdapter, ProviderEvent


def _map_gemini_thinking_level(model: str, effort: str | None) -> str:
    clean_model = (model or "").strip().lower()
    clean_effort = (effort or "high").strip().lower()
    if "carbon" in clean_model or "argon" in clean_model:
        if clean_effort in {"none", "low"}:
            return "low"
        if clean_effort == "medium":
            return "medium"
        return "high"
    if "neon" in clean_model or "hydrogen" in clean_model:
        if clean_effort in {"none", "low"}:
            return "low"
        if clean_effort == "medium":
            return "medium"
        if clean_effort == "xhigh":
            return "xhigh"
        return "high"
    # helium / flash-lite
    if clean_effort == "none":
        return "minimal"
    if clean_effort == "low":
        return "low"
    if clean_effort == "medium":
        return "medium"
    return "high"


class GeminiSdkAdapter(ProviderAdapter):
    """Official `google-genai` Interactions API adapter (`gemini-4-carbon`, `gemini-4-neon`, `gemini-helium`, `gemini-3.5-flash-lite`).
    Supports native `thinking_level` control and streaming `thought_summary` events.
    """

    provider_id = "google"

    def status(self) -> dict:
        has_key = bool(settings.gemini_api_key.strip())
        return {
            "provider": self.provider_id,
            "label": "Google Gemini API (google-genai SDK)",
            "available": has_key,
            "setup_hint": (
                "Ready (GEMINI_API_KEY configured — separate AI Studio quota + native Gemini 3.8 TTS)."
                if has_key
                else "Add a free Google AI Studio key to unlock separate API quota, native thought summaries, and Gemini 3.8 TTS voices."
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
        if not settings.gemini_api_key.strip():
            yield ProviderEvent(
                "error",
                {"message": "GEMINI_API_KEY is not configured. Add an AI Studio key in Settings → Manage account, or switch to Antigravity Subscription."},
            )
            return

        from google import genai

        client = genai.Client(api_key=settings.gemini_api_key)
        target_model = model or "gemini-helium"
        effort = reasoning_effort or getattr(compiled, "reasoning_effort", "high") or "high"
        thinking_level = _map_gemini_thinking_level(target_model, effort)

        input_payload = (
            f"{compiled.recall_injection}\n\n{compiled.user_prompt}"
            if previous_interaction_id
            else compiled.flat_prompt
        )

        last_interaction_id = previous_interaction_id
        for _hop in range(4):
            kwargs: dict = {
                "model": target_model,
                "input": input_payload,
                "system_instruction": compiled.system_instruction,
                "tools": MEMORY_TOOL_DECLARATIONS,
                "generation_config": {
                    "thinking_level": thinking_level,
                    "thinking_summaries": "auto",
                },
                "stream": True,
            }
            if last_interaction_id:
                kwargs["previous_interaction_id"] = last_interaction_id

            pending_calls: list[dict] = []
            try:
                stream = client.interactions.create(**kwargs)
                for event in stream:
                    etype = getattr(event, "event_type", "")
                    if etype == "interaction.created":
                        inter = getattr(event, "interaction", None)
                        if inter and getattr(inter, "id", None):
                            last_interaction_id = inter.id
                    elif etype == "step.start":
                        step = getattr(event, "step", None)
                        if step and getattr(step, "type", "") == "thought":
                            summary = getattr(step, "summary", None)
                            if isinstance(summary, list):
                                for item in summary:
                                    t = item.get("text") if isinstance(item, dict) else getattr(item, "text", None)
                                    if isinstance(t, str) and t:
                                        yield ProviderEvent("thought.delta", {"text": t})
                    elif etype == "step.delta":
                        delta = getattr(event, "delta", None)
                        dtype = getattr(delta, "type", "")
                        if dtype == "text" and getattr(delta, "text", None):
                            yield ProviderEvent("text.delta", {"delta": delta.text})
                        elif dtype == "thought_summary":
                            content = getattr(delta, "content", None)
                            t = (
                                getattr(content, "text", None)
                                if content is not None
                                else None
                            ) or getattr(delta, "text", None)
                            if isinstance(t, str) and t:
                                yield ProviderEvent("thought.delta", {"text": t})
                    elif etype == "step.stop":
                        step = getattr(event, "step", None)
                        if step and getattr(step, "type", "") == "function_call":
                            pending_calls.append(
                                {
                                    "call_id": getattr(step, "id", ""),
                                    "name": getattr(step, "name", ""),
                                    "arguments": dict(getattr(step, "arguments", {}) or {}),
                                }
                            )
                    elif etype == "interaction.completed":
                        inter = getattr(event, "interaction", None)
                        usage = getattr(inter, "usage", None) if inter else None
                        yield ProviderEvent(
                            "meta",
                            {
                                "interaction_id": last_interaction_id,
                                "usage": {
                                    "total_tokens": int(getattr(usage, "total_tokens", 0) or 0) if usage else 0,
                                    "thinking_tokens": int(getattr(usage, "total_thought_tokens", 0) or 0) if usage else 0,
                                },
                            },
                        )
            except Exception as exc:
                yield ProviderEvent("error", {"message": f"Gemini SDK error: {exc}"})
                return

            if not pending_calls:
                break

            tool_results = []
            for call in pending_calls:
                yield ProviderEvent("tool.call", call)
                result = tool_executor.execute(call["name"], call["arguments"], conversation_id)
                yield ProviderEvent(
                    "tool.result",
                    {
                        "call_id": call["call_id"],
                        "name": call["name"],
                        "latency_ms": result.get("latency_ms", 0),
                        "summary": f"{len(result.get('hits', result.get('turns', [])))} result(s)" if isinstance(result, dict) else "ok",
                    },
                )
                tool_results.append(
                    {
                        "type": "function_result",
                        "call_id": call["call_id"],
                        "name": call["name"],
                        "result": result,
                    }
                )
            input_payload = tool_results
