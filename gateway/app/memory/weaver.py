from __future__ import annotations

import asyncio
import logging
import re
from datetime import datetime, timezone
from typing import Any

from app.config import settings
from app.core.db import GatewayDB, db as default_db
from app.memory.embeddings import embedding_engine
from app.memory.recall_scout import index_vault_document
from app.memory.vault_fs import VaultFS, vault_fs as default_vault

logger = logging.getLogger(__name__)

_TERM_RE = re.compile(r"\b[A-Z][a-zA-Z0-9]{2,}(?:\s+[A-Z][a-zA-Z0-9]{2,})?\b")
_PREF_RE = re.compile(r"\b(i prefer|i always|i never|i hate|i love|remember that|always use|never use)\b[^.\n]{4,140}", re.IGNORECASE)


def index_chat_turn_embedding(
    node_id: str,
    conversation_id: str,
    content_md: str,
    database: GatewayDB | None = None,
) -> bool:
    """Compute and store a 1536d embedding for a single chat turn in `chat_embeddings`."""
    text = (content_md or "").strip()
    if not text or not node_id:
        return False
    target_db = database or default_db
    try:
        vec = embedding_engine.embed_document(f"chat:{conversation_id[:8]}", text)
        target_db.save_chat_embedding(node_id, conversation_id, embedding_engine.to_blob(vec))
        return True
    except Exception:
        return False


class MemoryWeaver:
    """Two-Loop Continuous Living Memory Daemon:
    - Loop A (Post-Turn Micro-Harvester): Updates active session_state.md, observations.jsonl & STT custom_vocabulary.
    - Loop B (Deep Vault Compiler): Rebuilds clean Markdown dossiers, logs evolution into superseded_beliefs.jsonl, commits to Git.
    """

    def __init__(self, vault: VaultFS | None = None, database: GatewayDB | None = None) -> None:
        self.vault = vault or default_vault
        self.db = database or default_db

    async def harvest_turn(
        self,
        conversation_id: str,
        node_id: str,
        user_prompt: str,
        assistant_reply: str,
    ) -> dict[str, Any]:
        ts_iso = datetime.now(timezone.utc).isoformat()
        observations: list[str] = []
        for match in _PREF_RE.finditer(user_prompt):
            observations.append(match.group(0).strip())

        if observations:
            for obs in observations:
                self.vault.append_jsonl(
                    "ledger/observations.jsonl",
                    {
                        "ts": ts_iso,
                        "conversation_id": conversation_id,
                        "node_id": node_id,
                        "type": "explicit_preference",
                        "content": obs,
                    },
                )
                self.vault.append_jsonl(
                    "ledger/pending_delta.jsonl",
                    {"ts": ts_iso, "conversation_id": conversation_id, "content": obs},
                )

        # Learn proper nouns / technical terms into 04_CUSTOM_VOCABULARY.json for STT
        vocab_candidates = _TERM_RE.findall(user_prompt)
        if vocab_candidates:
            self.vault.add_vocabulary_terms(vocab_candidates[:15])

        # Maintain Zone 3 session_state.md ledger (never bloated, always structured)
        state_rel = f"sessions/{conversation_id}.state.md"
        lineage = self.db.get_branch_lineage(conversation_id, node_id)
        turn_count = len(lineage)
        genesis_text = lineage[0]["content_md"][:320] if lineage else user_prompt[:320]
        latest_summary = user_prompt[:200].replace("\n", " ")

        lines = [
            f"# Session State Ledger ({conversation_id})",
            f"- **Updated:** {ts_iso}",
            f"- **Total Turns on Branch:** {turn_count}",
            "",
            "## Genesis Objective (Turn #1)",
            genesis_text,
            "",
            "## Latest User Focus",
            latest_summary,
        ]
        if observations:
            lines.extend(["", "## Newly Captured Preferences / Constraints"])
            for o in observations:
                lines.append(f"- {o}")

        self.vault.write_doc(
            state_rel,
            "\n".join(lines),
            meta_updates={"category": "session", "title": f"Session Ledger {conversation_id[:8]}", "always_include": False},
            commit_message=None,
        )
        return {"observations_captured": len(observations), "session_state": state_rel}

    async def compile_vault(self) -> dict[str, Any]:
        """Loop B Deep Vault Compiler: merges pending_delta observations into clean dossier prose and commits to Git."""
        deltas = self.vault.read_jsonl("ledger/pending_delta.jsonl", limit=100)
        if not deltas:
            return {"compiled": False, "reason": "No pending deltas", "head": self.vault.head_sha()}

        try:
            focus_doc = self.vault.read_doc("03_ACTIVE_FOCUS.md")
            existing_body = focus_doc.body.strip()
        except FileNotFoundError:
            existing_body = "# Active Focus\n"

        merged_notes = "\n".join(f"- {d['content']}" for d in deltas if d.get("content"))

        new_body = existing_body
        if settings.gemini_api_key:
            try:
                from google import genai
                client = genai.Client(api_key=settings.gemini_api_key)
                prompt = (
                    "Rewrite and cleanly integrate these newly learned observations into the existing "
                    "Markdown dossier. Preserve cohesive prose sections — never output sloppy raw duplicates.\n\n"
                    f"EXISTING DOSSIER:\n{existing_body}\n\n"
                    f"NEW OBSERVATIONS:\n{merged_notes}"
                )
                resp = client.interactions.create(model="gemini-4-neon", input=prompt)
                if resp.output_text and resp.output_text.strip():
                    new_body = resp.output_text.strip()
            except Exception:
                new_body = f"{existing_body.rstrip()}\n\n## Recent Consolidated Notes ({datetime.now(timezone.utc).strftime('%Y-%m-%d')})\n{merged_notes}\n"
        else:
            new_body = f"{existing_body.rstrip()}\n\n## Recent Consolidated Notes ({datetime.now(timezone.utc).strftime('%Y-%m-%d')})\n{merged_notes}\n"

        updated = self.vault.write_doc(
            "03_ACTIVE_FOCUS.md",
            new_body,
            meta_updates={"category": "focus", "title": "Active Focus", "always_include": True},
            commit_message=f"weaver: consolidated {len(deltas)} observations into 03_ACTIVE_FOCUS.md",
        )
        index_vault_document(updated, self.db)

        # Clear pending_delta after atomic commit
        pending_path = self.vault.resolve_safe("ledger/pending_delta.jsonl")
        pending_path.write_text("", encoding="utf-8")

        return {
            "compiled": True,
            "merged_count": len(deltas),
            "updated_file": updated.rel_path,
            "head": self.vault.head_sha(),
        }


def _snapshot_vault_mtimes(vault: VaultFS) -> dict[str, int]:
    """Snapshot mtime_ns for all vault/**/*.md files (excluding .git and sessions/)."""
    snap: dict[str, int] = {}
    for path in vault.root.rglob("*.md"):
        if ".git" in path.parts:
            continue
        rel = path.relative_to(vault.root).as_posix()
        if rel.startswith("sessions/"):
            continue
        try:
            snap[rel] = path.stat().st_mtime_ns
        except OSError:
            continue
    return snap


async def run_weaver_daemon_once(
    weaver: MemoryWeaver | None = None,
) -> dict[str, Any]:
    """Check `pending_delta.jsonl`; if non-empty, compile vault, commit to git, and re-index."""
    target = weaver or memory_weaver
    deltas = target.vault.read_jsonl("ledger/pending_delta.jsonl", limit=1)
    if not deltas:
        return {"compiled": False, "reason": "No pending deltas"}
    return await target.compile_vault()


async def weaver_daemon_loop(
    weaver: MemoryWeaver | None = None,
    interval_seconds: float = 180.0,
    stop_event: asyncio.Event | None = None,
) -> None:
    """Background daemon: every 180s checks pending_delta.jsonl and compiles the living vault."""
    target = weaver or memory_weaver
    while True:
        try:
            if stop_event is not None:
                try:
                    await asyncio.wait_for(stop_event.wait(), timeout=interval_seconds)
                    break
                except asyncio.TimeoutError:
                    pass
            else:
                await asyncio.sleep(interval_seconds)

            await run_weaver_daemon_once(target)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            logger.warning("weaver_daemon_loop error: %s", exc)


async def scan_vault_changes_once(
    last_mtimes: dict[str, int],
    vault: VaultFS | None = None,
    database: GatewayDB | None = None,
) -> tuple[list[str], dict[str, int]]:
    """Detect modified/added/deleted vault markdown files, re-index chunks, and commit cleanly."""
    v = vault or default_vault
    target_db = database or default_db
    current = _snapshot_vault_mtimes(v)

    changed: list[str] = []
    for rel, mtime in current.items():
        if last_mtimes.get(rel) != mtime:
            try:
                doc = v.read_doc(rel)
                index_vault_document(doc, target_db)
                changed.append(rel)
            except Exception as exc:
                logger.warning("vault_watcher failed indexing %s: %s", rel, exc)

    removed = [rel for rel in last_mtimes if rel not in current]
    for rel in removed:
        target_db.remove_vault_path(rel)
        changed.append(rel)

    if changed:
        summary = ", ".join(changed[:4])
        if len(changed) > 4:
            summary += f" (+{len(changed) - 4} more)"
        v.commit_all(f"watcher: synced external edit(s) {summary}")

    return changed, current


async def vault_watcher_loop(
    vault: VaultFS | None = None,
    database: GatewayDB | None = None,
    interval_seconds: float = 15.0,
    stop_event: asyncio.Event | None = None,
) -> None:
    """Background daemon: every 15s checks vault/**/*.md mtimes and re-indexes + commits edits."""
    v = vault or default_vault
    target_db = database or default_db
    last_mtimes = _snapshot_vault_mtimes(v)

    while True:
        try:
            if stop_event is not None:
                try:
                    await asyncio.wait_for(stop_event.wait(), timeout=interval_seconds)
                    break
                except asyncio.TimeoutError:
                    pass
            else:
                await asyncio.sleep(interval_seconds)

            _, last_mtimes = await scan_vault_changes_once(last_mtimes, v, target_db)
        except asyncio.CancelledError:
            raise
        except Exception as exc:
            logger.warning("vault_watcher_loop error: %s", exc)


memory_weaver = MemoryWeaver()
