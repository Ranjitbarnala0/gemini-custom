from __future__ import annotations

from dataclasses import dataclass
from typing import AsyncIterator

from app.memory.context_compiler import CompiledContext


@dataclass
class ProviderEvent:
    event_type: str  # 'text.delta' | 'thought.delta' | 'tool.call' | 'tool.result' | 'meta' | 'error'
    data: dict


class ProviderAdapter:
    provider_id: str = "base"

    def status(self) -> dict:
        raise NotImplementedError

    async def stream(
        self,
        compiled: CompiledContext,
        model: str,
        conversation_id: str,
        previous_interaction_id: str | None = None,
        reasoning_effort: str | None = None,
    ) -> AsyncIterator[ProviderEvent]:
        raise NotImplementedError
        yield  # pragma: no cover
