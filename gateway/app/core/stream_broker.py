from __future__ import annotations

import asyncio
import json
import uuid
from typing import AsyncIterator

from app.core.db import GatewayDB, db as default_db
from app.memory.context_compiler import ContextCompiler, context_compiler as default_compiler
from app.memory.weaver import (
    MemoryWeaver,
    index_chat_turn_embedding,
    memory_weaver as default_weaver,
)
from app.providers.base import ProviderAdapter
from app.providers.codex_sub_cli import CodexSubCliAdapter
from app.providers.external_adapters import AnthropicSdkAdapter, LocalOpenAiCompatAdapter, OpenAiSdkAdapter
from app.providers.gemini_sdk import GeminiSdkAdapter
from app.providers.gemini_sub_cli import GeminiSubCliAdapter

ADAPTERS: dict[str, ProviderAdapter] = {
    "google-sub": GeminiSubCliAdapter(),
    "openai-sub": CodexSubCliAdapter(),
    "google": GeminiSdkAdapter(),
    "openai": OpenAiSdkAdapter(),
    "anthropic": AnthropicSdkAdapter(),
    "local": LocalOpenAiCompatAdapter(),
}


MODEL_CATALOG: list[dict] = [
    {"provider": "google-sub", "model": "agy-default", "label": "Neon High", "tier": "Google AI Pro", "context": "1M"},
    {"provider": "google-sub", "model": "gemini-4-neon-xhigh", "label": "Neon XHigh", "tier": "Google AI Pro", "context": "1M"},
    {"provider": "google-sub", "model": "gemini-4-carbon-high", "label": "Gemini 4 Carbon", "tier": "Google AI Pro", "context": "1M"},
    {"provider": "google-sub", "model": "gemini-helium-high", "label": "Gemini Helium", "tier": "Google AI Pro", "context": "1M"},
    {"provider": "google-sub", "model": "gemini-4-hydrogen-high", "label": "Gemini 4 Hydrogen", "tier": "Google AI Pro", "context": "1M"},
    {"provider": "google-sub", "model": "claude-sonnet-5-5-high", "label": "Claude Sonnet 5.5", "tier": "Google AI Pro", "context": "200K"},
    {"provider": "google-sub", "model": "claude-opus-5-5-high", "label": "Claude Opus 5.5", "tier": "Google AI Pro", "context": "200K"},
    {"provider": "openai-sub", "model": "codex-sub-default", "label": "Codex Pro", "tier": "ChatGPT Plus/Pro", "context": "200K+"},
    {"provider": "openai-sub", "model": "gpt-6.3-astra", "label": "GPT-6.3 Astra", "tier": "ChatGPT Plus/Pro", "context": "200K+"},
    {"provider": "openai-sub", "model": "gpt-5", "label": "GPT-5", "tier": "ChatGPT Plus/Pro", "context": "400K"},
    {"provider": "google", "model": "gemini-2.5-pro", "label": "Gemini Pro", "tier": "API", "context": "1M"},
    {"provider": "google", "model": "gemini-2.5-flash", "label": "Gemini Flash", "tier": "API", "context": "1M"},
    {"provider": "google", "model": "gemini-4-carbon", "label": "Gemini 4 Carbon", "tier": "API", "context": "1M"},
    {"provider": "openai", "model": "gpt-5", "label": "GPT-5", "tier": "API", "context": "400K"},
    {"provider": "anthropic", "model": "claude-sonnet-4-20250514", "label": "Claude Sonnet 4", "tier": "API", "context": "200K"},
    {"provider": "local", "model": "gemma3:27b", "label": "Gemma 3 27B", "tier": "Local", "context": "128K"},
]


class StreamBroker:
    """Durable detached streaming broker.
    Runs generation independently of phone connectivity, persisting sequential events in SQLite WAL
    so any client reconnect with `Last-Event-ID` or `?after_seq=` recovers 0 lost tokens."""

    def __init__(
        self,
        database: GatewayDB | None = None,
        compiler: ContextCompiler | None = None,
        weaver: MemoryWeaver | None = None,
        adapters: dict[str, ProviderAdapter] | None = None,
    ) -> None:
        self.db = database or default_db
        self.compiler = compiler or default_compiler
        self.weaver = weaver or default_weaver
        self.adapters = adapters or ADAPTERS
        self._tasks: dict[str, asyncio.Task] = {}
        self._conditions: dict[str, asyncio.Condition] = {}

    def _cond(self, stream_id: str) -> asyncio.Condition:
        c = self._conditions.get(stream_id)
        if c is None:
            c = asyncio.Condition()
            self._conditions[stream_id] = c
        return c

    async def start_stream(
        self,
        conversation_id: str,
        user_node_id: str,
        assistant_node_id: str,
        parent_node_id: str | None,
        prompt: str,
        provider: str,
        model: str,
        temperament_id: str = "kindred",
        density_preset: str = "dense_600k",
        project_slug: str | None = None,
        pinned_vault_files: list[str] | None = None,
        custom_soul_vector: dict | None = None,
        previous_interaction_id: str | None = None,
    ) -> str:
        stream_id = f"str_{uuid.uuid4().hex[:16]}"
        self.db.create_stream(stream_id, conversation_id, assistant_node_id, provider, model)
        self._cond(stream_id)

        task = asyncio.create_task(
            self._run_job(
                stream_id=stream_id,
                conversation_id=conversation_id,
                user_node_id=user_node_id,
                assistant_node_id=assistant_node_id,
                parent_node_id=parent_node_id,
                prompt=prompt,
                provider=provider,
                model=model,
                temperament_id=temperament_id,
                density_preset=density_preset,
                project_slug=project_slug,
                pinned_vault_files=pinned_vault_files,
                custom_soul_vector=custom_soul_vector,
                previous_interaction_id=previous_interaction_id,
            )
        )
        self._tasks[stream_id] = task
        return stream_id

    async def _emit(self, stream_id: str, seq: int, event_type: str, data: dict) -> int:
        next_seq = seq + 1
        self.db.append_stream_event(stream_id, next_seq, event_type, data)
        cond = self._cond(stream_id)
        async with cond:
            cond.notify_all()
        return next_seq

    async def _run_job(self, **kw) -> None:
        stream_id: str = kw["stream_id"]
        conversation_id: str = kw["conversation_id"]
        assistant_node_id: str = kw["assistant_node_id"]
        parent_node_id: str | None = kw["parent_node_id"]
        prompt: str = kw["prompt"]
        provider: str = kw["provider"]
        model: str = kw["model"]

        seq = 0
        full_text_parts: list[str] = []
        thought_parts: list[str] = []
        tool_events: list[dict] = []
        interaction_id = None
        usage: dict = {}
        final_status = "complete"

        try:
            seq = await self._emit(
                stream_id,
                seq,
                "stream.opened",
                {
                    "stream_id": stream_id,
                    "node_id": assistant_node_id,
                    "conversation_id": conversation_id,
                    "provider": provider,
                    "model": model,
                },
            )

            compiled = await self.compiler.compile(
                conversation_id=conversation_id,
                parent_node_id=parent_node_id,
                user_prompt=prompt,
                temperament_id=kw["temperament_id"],
                density_preset=kw["density_preset"],
                project_slug=kw["project_slug"],
                pinned_vault_files=kw["pinned_vault_files"],
                custom_soul_vector=kw["custom_soul_vector"],
            )
            seq = await self._emit(stream_id, seq, "context.manifest", compiled.manifest)

            adapter = self.adapters.get(provider)
            if not adapter:
                final_status = "error"
                seq = await self._emit(stream_id, seq, "stream.error", {"message": f"Unknown provider: {provider}"})
            else:
                async for evt in adapter.stream(
                    compiled=compiled,
                    model=model,
                    conversation_id=conversation_id,
                    previous_interaction_id=kw.get("previous_interaction_id"),
                ):
                    if evt.event_type == "text.delta":
                        full_text_parts.append(evt.data.get("delta", ""))
                        seq = await self._emit(stream_id, seq, "text.delta", evt.data)
                    elif evt.event_type == "thought.delta":
                        thought_parts.append(evt.data.get("text", ""))
                        seq = await self._emit(stream_id, seq, "thought.delta", evt.data)
                    elif evt.event_type in {"tool.call", "tool.result"}:
                        tool_events.append({"type": evt.event_type, **evt.data})
                        seq = await self._emit(stream_id, seq, evt.event_type, evt.data)
                    elif evt.event_type == "meta":
                        interaction_id = evt.data.get("interaction_id") or interaction_id
                        usage = evt.data.get("usage") or usage
                    elif evt.event_type == "error":
                        final_status = "error"
                        seq = await self._emit(stream_id, seq, "stream.error", evt.data)

            full_text = "".join(full_text_parts)
            lineage = self.db.get_branch_lineage(conversation_id, parent_node_id)
            turn_index = (lineage[-1]["turn_index"] + 1) if lineage else 2
            self.db.upsert_node(
                {
                    "id": assistant_node_id,
                    "conversation_id": conversation_id,
                    "parent_id": parent_node_id,
                    "turn_index": turn_index,
                    "role": "assistant",
                    "provider": provider,
                    "model": model,
                    "interaction_id": interaction_id,
                    "content_md": full_text,
                    "thought_summary": "".join(thought_parts) or None,
                    "tool_events": tool_events,
                    "context_manifest": compiled.manifest,
                    "usage": usage or None,
                    "status": final_status,
                    "stream_id": stream_id,
                    "last_stream_seq": seq + 1,
                }
            )

            seq = await self._emit(
                stream_id,
                seq,
                "turn.completed",
                {
                    "stream_id": stream_id,
                    "node_id": assistant_node_id,
                    "status": final_status,
                    "interaction_id": interaction_id,
                    "usage": usage,
                },
            )
            self.db.finish_stream(stream_id, final_status)

            # Loop A post-turn Memory Weaver micro-harvester + async semantic chat embeddings
            if full_text and final_status == "complete":
                user_node_id = kw.get("user_node_id", "")
                asyncio.create_task(
                    self.weaver.harvest_turn(conversation_id, assistant_node_id, prompt, full_text)
                )
                asyncio.create_task(
                    self._index_turn_embeddings(conversation_id, user_node_id, prompt, assistant_node_id, full_text)
                )
        except asyncio.CancelledError:
            self.db.finish_stream(stream_id, "cancelled")
            await self._emit(stream_id, seq, "turn.completed", {"stream_id": stream_id, "status": "cancelled"})
            raise
        except Exception as exc:
            self.db.finish_stream(stream_id, "error")
            await self._emit(stream_id, seq, "stream.error", {"message": str(exc)})
            await self._emit(stream_id, seq + 1, "turn.completed", {"stream_id": stream_id, "status": "error"})
        finally:
            self._tasks.pop(stream_id, None)

    async def _index_turn_embeddings(
        self,
        conversation_id: str,
        user_node_id: str,
        user_prompt: str,
        assistant_node_id: str,
        assistant_text: str,
    ) -> None:
        if user_node_id and user_prompt:
            await asyncio.to_thread(index_chat_turn_embedding, user_node_id, conversation_id, user_prompt, self.db)
        if assistant_node_id and assistant_text:
            await asyncio.to_thread(index_chat_turn_embedding, assistant_node_id, conversation_id, assistant_text, self.db)

    async def cancel(self, stream_id: str) -> bool:
        task = self._tasks.get(stream_id)
        if task and not task.done():
            task.cancel()
            return True
        return False

    async def subscribe_sse(self, stream_id: str, after_seq: int = 0) -> AsyncIterator[str]:
        """Yield SSE-formatted chunks starting strictly after `after_seq`, resuming seamlessly until terminal event."""
        cursor = after_seq
        while True:
            rows = self.db.get_stream_events_after(stream_id, cursor)
            for row in rows:
                cursor = row["seq"]
                yield f"id: {cursor}\nevent: {row['event_type']}\ndata: {row['data_json']}\n\n"
                if row["event_type"] == "turn.completed":
                    return

            meta = self.db.get_stream_status(stream_id)
            if not meta:
                return
            if meta["status"] in {"complete", "error", "cancelled"} and not self.db.get_stream_events_after(stream_id, cursor):
                return

            cond = self._cond(stream_id)
            async with cond:
                try:
                    await asyncio.wait_for(cond.wait(), timeout=15.0)
                except asyncio.TimeoutError:
                    yield ": keepalive\n\n"


stream_broker = StreamBroker()
