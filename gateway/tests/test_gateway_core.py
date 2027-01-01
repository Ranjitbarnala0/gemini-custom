from __future__ import annotations

import asyncio
from pathlib import Path
from typing import AsyncIterator

import pytest

from app.core.db import GatewayDB
from app.core.stream_broker import StreamBroker
from app.memory.context_compiler import ContextCompiler
from app.memory.recall_scout import RecallScout, index_vault_document
from app.memory.tools import ToolExecutor
from app.memory.vault_fs import VaultFS
from app.memory.weaver import MemoryWeaver
from app.providers.base import ProviderAdapter, ProviderEvent


class FakeStreamingAdapter(ProviderAdapter):
    provider_id = "fake"

    def status(self) -> dict:
        return {"provider": "fake", "available": True}

    async def stream(self, compiled, model, conversation_id, previous_interaction_id=None, reasoning_effort=None) -> AsyncIterator[ProviderEvent]:
        for chunk in ["Hello ", "from ", "Gemini ", "Custom."]:
            await asyncio.sleep(0.01)
            yield ProviderEvent("text.delta", {"delta": chunk})


@pytest.fixture
def isolated_env(tmp_path: Path):
    vdir = tmp_path / "vault"
    v = VaultFS(vdir)
    v.write_doc(
        "00_CORE_IDENTITY.md",
        "# Identity\nPrincipal builder who cares deeply about HyperOS 120Hz fluidity.",
        meta_updates={"file_id": "core_identity", "category": "identity", "title": "Core Identity", "always_include": True},
        commit_message="seed core",
    )
    v.write_doc(
        "projects/audio/voice_spec.md",
        "# Voice Engine\nGapless Media3 ExoPlayer concatenating playlist with 3-sentence prefetch and Opus cache.",
        meta_updates={"file_id": "proj_audio", "category": "project", "title": "Audio Engine Spec", "project_slug": "audio"},
        commit_message="seed audio",
    )
    v.write_doc(
        "domains/battery.md",
        "# Battery Survival\nOn Xiaomi HyperOS MIUI disable battery optimization and launch ActiveSessionService.",
        meta_updates={"file_id": "dom_battery", "category": "domain", "title": "Battery Survival Dossier"},
        commit_message="seed battery",
    )
    db = GatewayDB(tmp_path / "test.db")
    for doc in v.list_markdown_files():
        index_vault_document(doc, db)
    scout = RecallScout(v, db)
    compiler = ContextCompiler(v, db, scout)
    tools = ToolExecutor(v, db)
    weaver = MemoryWeaver(v, db)
    return v, db, scout, compiler, tools, weaver


async def test_genesis_locked_and_6zone_compilation(isolated_env):
    v, db, scout, compiler, tools, weaver = isolated_env
    conv_id = "conv_mega"
    db.upsert_conversation({"id": conv_id, "title": "Mega Thread", "density_preset": "focused_64k"})

    # Turn 1 Genesis with unique secret anchor
    db.upsert_node({
        "id": "n_1",
        "conversation_id": conv_id,
        "parent_id": None,
        "turn_index": 1,
        "role": "user",
        "content_md": "GENESIS_ANCHOR_X99: Build a locked 120Hz chat app with Media3 voice.",
        "is_genesis": True,
    })

    # Flood 30 large middle turns to force Zone 4 archival eviction under focused_64k
    parent = "n_1"
    for i in range(2, 32):
        nid = f"n_{i}"
        db.upsert_node({
            "id": nid,
            "conversation_id": conv_id,
            "parent_id": parent,
            "turn_index": i,
            "role": "assistant" if i % 2 == 0 else "user",
            "content_md": ("Lorem ipsum dolor sit amet technical filler " * 400) + f" middle_turn_{i}",
        })
        parent = nid

    compiled = await compiler.compile(
        conversation_id=conv_id,
        parent_node_id=parent,
        user_prompt="How do we stop HyperOS from killing our app?",
        temperament_id="flint_iron",
        density_preset="focused_64k",
        project_slug="audio",
    )

    # Assertions: Genesis is mathematically locked in Zone 3 even when middle turns archive!
    assert compiled.manifest["genesis_locked"] is True
    assert "GENESIS_ANCHOR_X99" in compiled.prefix_dossier
    assert "Core Identity" in compiled.prefix_dossier
    assert "Audio Engine Spec" in compiled.prefix_dossier
    assert compiled.manifest["archived_turns"] > 0
    assert "Flint & Iron" in compiled.system_instruction


def test_in_chat_search_modes(isolated_env):
    _, db, _, _, tools, _ = isolated_env
    conv_id = "conv_search"
    db.upsert_conversation({"id": conv_id, "title": "Search Test"})
    db.upsert_node({"id": "s1", "conversation_id": conv_id, "turn_index": 1, "role": "user", "content_md": "Let's target 8.33ms per frame at 120Hz.", "is_genesis": True})
    db.upsert_node({"id": "s2", "conversation_id": conv_id, "turn_index": 2, "role": "assistant", "content_md": "Block-sealed AST keeps the tail parsing O(1)."})

    fts_res = tools.search_chat(conv_id, "frame", mode="hybrid")
    assert fts_res["count"] == 1
    assert fts_res["hits"][0]["turn_index"] == 1

    regex_res = tools.search_chat(conv_id, r"8\.\d+ms", mode="regex")
    assert regex_res["count"] == 1

    exact_res = tools.search_chat(conv_id, "Block-sealed AST", mode="exact", role_filter="assistant")
    assert exact_res["count"] == 1


def test_vault_git_atomic_diff_and_rollback(isolated_env):
    v, db, *_ = isolated_env
    v1_sha = v.head_sha()
    v.write_doc("00_CORE_IDENTITY.md", "# Identity\nModified text v2.", commit_message="update identity v2")
    assert "Modified text v2" in v.read_doc("00_CORE_IDENTITY.md").body

    log = v.git_log("00_CORE_IDENTITY.md", limit=5)
    assert len(log) >= 2
    diff = v.git_diff(log[0]["sha"], "00_CORE_IDENTITY.md")
    assert "Modified text v2" in diff

    restored = v.rollback_file("00_CORE_IDENTITY.md", v1_sha)
    assert "HyperOS 120Hz fluidity" in restored.body


async def test_detached_stream_last_event_id_resume(isolated_env):
    v, db, scout, compiler, tools, weaver = isolated_env
    broker = StreamBroker(db, compiler, weaver, {"fake": FakeStreamingAdapter()})
    conv_id = "conv_stream"
    db.upsert_conversation({"id": conv_id, "title": "Stream Test"})
    db.upsert_node({"id": "u1", "conversation_id": conv_id, "turn_index": 1, "role": "user", "content_md": "Ping", "is_genesis": True})

    stream_id = await broker.start_stream(
        conversation_id=conv_id,
        user_node_id="u1",
        assistant_node_id="a1",
        parent_node_id="u1",
        prompt="Ping",
        provider="fake",
        model="fake-1",
    )

    # Consume entire stream once
    full_events = [chunk async for chunk in broker.subscribe_sse(stream_id, after_seq=0)]
    assert any("turn.completed" in e for e in full_events)
    assert "".join(e for e in full_events if "text.delta" in e).count("text.delta") == 4

    # Simulate client dropping after seq 3 and resuming with Last-Event-ID=3
    resumed = [chunk async for chunk in broker.subscribe_sse(stream_id, after_seq=3)]
    assert len(resumed) > 0
    assert all(not e.startswith("id: 1\n") and not e.startswith("id: 2\n") and not e.startswith("id: 3\n") for e in resumed)
    assert any("turn.completed" in e for e in resumed)


def _run_splitter_chunks(text: str, step: int) -> tuple[str, str]:
    from app.providers.thinking_parser import ThinkingStreamSplitter

    splitter = ThinkingStreamSplitter()
    thought_parts: list[str] = []
    text_parts: list[str] = []
    for i in range(0, len(text), step):
        for kind, part in splitter.feed(text[i : i + step]):
            (thought_parts if kind == "thought" else text_parts).append(part)
    for kind, part in splitter.flush():
        (thought_parts if kind == "thought" else text_parts).append(part)
    return "".join(thought_parts), "".join(text_parts)


def test_thinking_splitter_reasoning_fence_end_marker():
    sample = ":::reasoning\n- step 1\n- step 2\n:::end_reasoning\n\nFinal answer."
    for step in (1, 3, 7, len(sample)):
        thought, answer = _run_splitter_chunks(sample, step)
        assert thought == "- step 1\n- step 2", f"step={step}: {thought!r}"
        assert answer == "Final answer.", f"step={step}: {answer!r}"


def test_thinking_splitter_reasoning_fence_bare_close():
    sample = ":::reasoning\n- step 1\n:::\n\nFinal answer."
    for step in (1, 2, 5, len(sample)):
        thought, answer = _run_splitter_chunks(sample, step)
        assert thought == "- step 1", f"step={step}: {thought!r}"
        assert answer == "Final answer.", f"step={step}: {answer!r}"


def test_thinking_splitter_strips_repeated_open_fence():
    sample = ":::reasoning\n- draft A:::reasoning\n- draft B\n:::end_reasoning\n\nClean reply."
    thought, answer = _run_splitter_chunks(sample, 4)
    assert ":::reasoning" not in thought
    assert ":::end_reasoning" not in thought
    assert "draft A" in thought and "draft B" in thought
    assert answer == "Clean reply."


def test_thinking_splitter_local_think_tag():
    sample = "<think>\nChecking WAL invariants.\n</think>\n\nReaders never block writers."
    for step in (1, 4, len(sample)):
        thought, answer = _run_splitter_chunks(sample, step)
        assert "Checking WAL invariants." in thought
        assert "<think>" not in thought and "</think>" not in thought
        assert answer == "Readers never block writers."


def test_thinking_splitter_plain_passthrough():
    sample = "Direct answer without any reasoning fence at all."
    thought, answer = _run_splitter_chunks(sample, 3)
    assert thought == ""
    assert answer == sample


async def test_context_compiler_uses_safe_reasoning_fence(isolated_env):
    _, _, _, compiler, _, _ = isolated_env
    compiled = await compiler.compile(
        conversation_id="conv_fence",
        parent_node_id=None,
        user_prompt="Why is WAL fast?",
        provider="google-sub",
        reasoning_effort="low",
    )
    assert ":::reasoning" in compiled.flat_prompt
    assert ":::end_reasoning" in compiled.flat_prompt
    assert "<thinking>" not in compiled.flat_prompt
    assert "</thinking>" not in compiled.flat_prompt
