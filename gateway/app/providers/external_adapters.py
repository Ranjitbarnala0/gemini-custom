from __future__ import annotations

from typing import AsyncIterator

from app.config import settings
from app.memory.context_compiler import CompiledContext
from app.providers.base import ProviderAdapter, ProviderEvent


class OpenAiSdkAdapter(ProviderAdapter):
    provider_id = "openai"

    def status(self) -> dict:
        has_key = bool(settings.openai_api_key.strip())
        return {
            "provider": self.provider_id,
            "label": "OpenAI API (Official SDK)",
            "available": has_key,
            "setup_hint": "Ready." if has_key else "Optional: set OPENAI_API_KEY in gateway/.env.",
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
        reasoning_effort: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        if not settings.openai_api_key.strip():
            yield ProviderEvent("error", {"message": "OPENAI_API_KEY is not configured. Use OpenAI Subscription (codex OAuth) or add a key."})
            return
        from openai import AsyncOpenAI

        client = AsyncOpenAI(api_key=settings.openai_api_key)
        messages = [{"role": "system", "content": compiled.system_instruction + "\n\n" + compiled.prefix_dossier}]
        for m in compiled.history_messages:
            messages.append({"role": m["role"] if m["role"] in {"user", "assistant", "system"} else "user", "content": m["content"]})
        messages.append({"role": "user", "content": f"{compiled.recall_injection}\n\n{compiled.user_prompt}"})

        stream = await client.chat.completions.create(model=model or "gpt-4.1", messages=messages, stream=True)
        async for chunk in stream:
            delta = chunk.choices[0].delta.content if chunk.choices else None
            if delta:
                yield ProviderEvent("text.delta", {"delta": delta})


class AnthropicSdkAdapter(ProviderAdapter):
    provider_id = "anthropic"

    def status(self) -> dict:
        has_key = bool(settings.anthropic_api_key.strip())
        return {
            "provider": self.provider_id,
            "label": "Anthropic API (Official SDK)",
            "available": has_key,
            "setup_hint": "Ready." if has_key else "Optional: set ANTHROPIC_API_KEY in gateway/.env.",
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
        reasoning_effort: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        if not settings.anthropic_api_key.strip():
            yield ProviderEvent("error", {"message": "ANTHROPIC_API_KEY is not configured in gateway/.env."})
            return
        from anthropic import AsyncAnthropic

        client = AsyncAnthropic(api_key=settings.anthropic_api_key)
        msgs = []
        for m in compiled.history_messages:
            if m["role"] in {"user", "assistant"}:
                msgs.append({"role": m["role"], "content": m["content"]})
        msgs.append({"role": "user", "content": f"{compiled.recall_injection}\n\n{compiled.user_prompt}"})

        async with client.messages.stream(
            model=model or "claude-sonnet-4-20250514",
            max_tokens=8192,
            system=compiled.system_instruction + "\n\n" + compiled.prefix_dossier,
            messages=msgs,
        ) as stream:
            async for text in stream.text_stream:
                yield ProviderEvent("text.delta", {"delta": text})


class LocalOpenAiCompatAdapter(ProviderAdapter):
    provider_id = "local"

    def status(self) -> dict:
        return {
            "provider": self.provider_id,
            "label": f"Local LLM ({settings.local_llm_base_url})",
            "available": True,
            "setup_hint": "Points to Ollama / vLLM / LM Studio OpenAI-compatible server.",
        }

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
        reasoning_effort: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        from openai import AsyncOpenAI

        client = AsyncOpenAI(base_url=settings.local_llm_base_url, api_key=settings.local_llm_api_key)
        messages = [{"role": "system", "content": compiled.system_instruction + "\n\n" + compiled.prefix_dossier}]
        for m in compiled.history_messages:
            messages.append({"role": m["role"] if m["role"] in {"user", "assistant", "system"} else "user", "content": m["content"]})
        messages.append({"role": "user", "content": f"{compiled.recall_injection}\n\n{compiled.user_prompt}"})
        try:
            stream = await client.chat.completions.create(
                model=model or settings.local_llm_model,
                messages=messages,
                stream=True,
            )
            async for chunk in stream:
                delta = chunk.choices[0].delta.content if chunk.choices else None
                if delta:
                    yield ProviderEvent("text.delta", {"delta": delta})
        except Exception as exc:
            yield ProviderEvent("error", {"message": f"Local endpoint error ({settings.local_llm_base_url}): {exc}"})
