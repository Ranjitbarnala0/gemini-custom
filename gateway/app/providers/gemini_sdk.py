from __future__ import annotations

from typing import AsyncIterator

from app.config import settings
from app.memory.context_compiler import CompiledContext
from app.memory.tools import MEMORY_TOOL_DECLARATIONS, tool_executor
from app.providers.base import ProviderAdapter, ProviderEvent


class GeminiSdkAdapter(ProviderAdapter):
    """Official `google-genai` Interactions API adapter (`gemini-4-carbon`, `gemini-4-neon`, `gemini-helium`, `gemini-3.5-flash-lite`)."""

    provider_id = "google"

    def status(self) -> dict:
        has_key = bool(settings.gemini_api_key.strip())
        return {
            "provider": self.provider_id,
            "label": "Google Gemini API (google-genai SDK)",
            "available": has_key,
            "setup_hint": "Ready (GEMINI_API_KEY configured)." if has_key else "Optional: set GEMINI_API_KEY in gateway/.env to unlock direct 1M API models, Embedding 2, Decision 2, TTS 3.8 & Live Duplex.",
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        if not settings.gemini_api_key.strip():
            yield ProviderEvent("error", {"message": "GEMINI_API_KEY is not configured in gateway/.env. Switch to Google Subscription (gemini-cli) or add an API key."})
            return

        from google import genai

        client = genai.Client(api_key=settings.gemini_api_key)
        target_model = model or "gemini-helium"

        input_payload = (
            f"{compiled.recall_injection}\n\n{compiled.user_prompt}"
            if previous_interaction_id
            else compiled.flat_prompt
        )

        # Tool loop (up to 4 hops of autonomous intra-chat/vault inspection)
        last_interaction_id = previous_interaction_id
        for _hop in range(4):
            kwargs: dict = {
                "model": target_model,
                "input": input_payload,
                "system_instruction": compiled.system_instruction,
                "tools": MEMORY_TOOL_DECLARATIONS,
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
                    elif etype == "step.delta":
                        delta = getattr(event, "delta", None)
                        dtype = getattr(delta, "type", "")
                        if dtype == "text" and getattr(delta, "text", None):
                            yield ProviderEvent("text.delta", {"delta": delta.text})
                        elif dtype == "thought_summary" and getattr(delta, "text", None):
                            yield ProviderEvent("thought.delta", {"text": delta.text})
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
