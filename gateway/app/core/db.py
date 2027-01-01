from __future__ import annotations

import json
import sqlite3
import threading
import time
from pathlib import Path
from typing import Any

from app.config import settings


def now_ms() -> int:
    return int(time.time() * 1000)


class GatewayDB:
    """Thread-safe SQLite WAL + FTS5 database powering DAG chats, search, sync, and durable SSE replay."""

    def __init__(self, db_path: Path | None = None) -> None:
        self.db_path = db_path or settings.db_path
        self.db_path.parent.mkdir(parents=True, exist_ok=True)
        self._lock = threading.RLock()
        self._conn = sqlite3.connect(str(self.db_path), check_same_thread=False)
        self._conn.row_factory = sqlite3.Row
        self._init_schema()

    def _init_schema(self) -> None:
        with self._lock:
            cur = self._conn.cursor()
            cur.executescript(
                """
                PRAGMA journal_mode = WAL;
                PRAGMA synchronous = NORMAL;
                PRAGMA foreign_keys = ON;

                CREATE TABLE IF NOT EXISTS conversations (
                    id TEXT PRIMARY KEY,
                    title TEXT NOT NULL,
                    project_slug TEXT,
                    temperament_id TEXT NOT NULL DEFAULT 'kindred',
                    density_preset TEXT NOT NULL DEFAULT 'dense_600k',
                    active_leaf_id TEXT,
                    genesis_node_id TEXT,
                    pinned_vault_files_json TEXT NOT NULL DEFAULT '[]',
                    is_pinned INTEGER NOT NULL DEFAULT 0,
                    is_archived INTEGER NOT NULL DEFAULT 0,
                    folder_id TEXT,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS chat_nodes (
                    id TEXT PRIMARY KEY,
                    conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
                    parent_id TEXT REFERENCES chat_nodes(id) ON DELETE CASCADE,
                    sibling_index INTEGER NOT NULL DEFAULT 0,
                    active_child_id TEXT,
                    turn_index INTEGER NOT NULL,
                    role TEXT NOT NULL,
                    provider TEXT,
                    model TEXT,
                    interaction_id TEXT,
                    content_md TEXT NOT NULL,
                    thought_summary TEXT,
                    tool_events_json TEXT NOT NULL DEFAULT '[]',
                    context_manifest_json TEXT,
                    usage_json TEXT,
                    is_genesis INTEGER NOT NULL DEFAULT 0,
                    is_pinned INTEGER NOT NULL DEFAULT 0,
                    bookmark_label TEXT,
                    status TEXT NOT NULL DEFAULT 'complete',
                    stream_id TEXT,
                    last_stream_seq INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL
                );
                CREATE INDEX IF NOT EXISTS idx_nodes_conv_turn ON chat_nodes(conversation_id, turn_index);
                CREATE INDEX IF NOT EXISTS idx_nodes_conv_parent ON chat_nodes(conversation_id, parent_id);

                CREATE VIRTUAL TABLE IF NOT EXISTS chat_nodes_fts USING fts5(
                    node_id UNINDEXED,
                    conversation_id UNINDEXED,
                    role UNINDEXED,
                    content_md,
                    thought_summary,
                    bookmark_label,
                    tokenize='porter unicode61'
                );

                CREATE TABLE IF NOT EXISTS vault_chunks (
                    chunk_id TEXT PRIMARY KEY,
                    rel_path TEXT NOT NULL,
                    file_id TEXT NOT NULL,
                    category TEXT NOT NULL,
                    title TEXT NOT NULL,
                    project_slug TEXT NOT NULL DEFAULT '',
                    chunk_index INTEGER NOT NULL,
                    chunk_text TEXT NOT NULL,
                    vector_blob BLOB,
                    updated_at INTEGER NOT NULL
                );
                CREATE INDEX IF NOT EXISTS idx_vault_chunks_path ON vault_chunks(rel_path);

                CREATE VIRTUAL TABLE IF NOT EXISTS vault_fts USING fts5(
                    chunk_id UNINDEXED,
                    rel_path UNINDEXED,
                    category UNINDEXED,
                    title,
                    chunk_text,
                    tokenize='porter unicode61'
                );

                CREATE TABLE IF NOT EXISTS chat_embeddings (
                    node_id TEXT PRIMARY KEY REFERENCES chat_nodes(id) ON DELETE CASCADE,
                    conversation_id TEXT NOT NULL,
                    vector_blob BLOB NOT NULL,
                    updated_at INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS stream_events (
                    stream_id TEXT NOT NULL,
                    seq INTEGER NOT NULL,
                    event_type TEXT NOT NULL,
                    data_json TEXT NOT NULL,
                    created_at INTEGER NOT NULL,
                    PRIMARY KEY (stream_id, seq)
                );

                CREATE TABLE IF NOT EXISTS streams (
                    stream_id TEXT PRIMARY KEY,
                    conversation_id TEXT NOT NULL,
                    node_id TEXT NOT NULL,
                    provider TEXT NOT NULL,
                    model TEXT NOT NULL,
                    status TEXT NOT NULL,
                    last_seq INTEGER NOT NULL DEFAULT 0,
                    created_at INTEGER NOT NULL,
                    finished_at INTEGER
                );

                CREATE TABLE IF NOT EXISTS sync_log (
                    seq_id INTEGER PRIMARY KEY AUTOINCREMENT,
                    entity_type TEXT NOT NULL,
                    entity_id TEXT NOT NULL,
                    action TEXT NOT NULL,
                    payload_json TEXT NOT NULL,
                    created_at INTEGER NOT NULL
                );

                CREATE TABLE IF NOT EXISTS media_store (
                    id TEXT PRIMARY KEY,
                    filename TEXT NOT NULL,
                    mime_type TEXT NOT NULL,
                    sha256 TEXT NOT NULL,
                    disk_path TEXT NOT NULL,
                    byte_size INTEGER NOT NULL,
                    created_at INTEGER NOT NULL
                );
                """
            )
            self._conn.commit()

    def close(self) -> None:
        with self._lock:
            self._conn.close()

    def execute(self, sql: str, params: tuple[Any, ...] = ()) -> None:
        with self._lock:
            self._conn.execute(sql, params)
            self._conn.commit()

    def fetchone(self, sql: str, params: tuple[Any, ...] = ()) -> dict[str, Any] | None:
        with self._lock:
            row = self._conn.execute(sql, params).fetchone()
            return dict(row) if row else None

    def fetchall(self, sql: str, params: tuple[Any, ...] = ()) -> list[dict[str, Any]]:
        with self._lock:
            rows = self._conn.execute(sql, params).fetchall()
            return [dict(r) for r in rows]

    # ---------- Conversations & DAG Nodes ----------

    def upsert_conversation(self, conv: dict[str, Any]) -> None:
        ts = now_ms()
        with self._lock:
            self._conn.execute(
                """
                INSERT INTO conversations (
                    id, title, project_slug, temperament_id, density_preset,
                    active_leaf_id, genesis_node_id, pinned_vault_files_json,
                    is_pinned, is_archived, folder_id, created_at, updated_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    title = excluded.title,
                    project_slug = COALESCE(excluded.project_slug, conversations.project_slug),
                    temperament_id = excluded.temperament_id,
                    density_preset = excluded.density_preset,
                    active_leaf_id = COALESCE(excluded.active_leaf_id, conversations.active_leaf_id),
                    genesis_node_id = COALESCE(excluded.genesis_node_id, conversations.genesis_node_id),
                    pinned_vault_files_json = excluded.pinned_vault_files_json,
                    is_pinned = excluded.is_pinned,
                    is_archived = excluded.is_archived,
                    folder_id = excluded.folder_id,
                    updated_at = excluded.updated_at
                """,
                (
                    conv["id"],
                    conv.get("title", "New Conversation"),
                    conv.get("project_slug"),
                    conv.get("temperament_id", "kindred"),
                    conv.get("density_preset", "dense_600k"),
                    conv.get("active_leaf_id"),
                    conv.get("genesis_node_id"),
                    json.dumps(conv.get("pinned_vault_files", [])),
                    int(bool(conv.get("is_pinned", False))),
                    int(bool(conv.get("is_archived", False))),
                    conv.get("folder_id"),
                    conv.get("created_at", ts),
                    ts,
                ),
            )
            self._conn.execute(
                "INSERT INTO sync_log (entity_type, entity_id, action, payload_json, created_at) VALUES (?, ?, ?, ?, ?)",
                ("conversation", conv["id"], "upsert", json.dumps(conv), ts),
            )
            self._conn.commit()

    def upsert_node(self, node: dict[str, Any]) -> None:
        ts = now_ms()
        with self._lock:
            self._conn.execute(
                """
                INSERT INTO chat_nodes (
                    id, conversation_id, parent_id, sibling_index, active_child_id,
                    turn_index, role, provider, model, interaction_id, content_md,
                    thought_summary, tool_events_json, context_manifest_json, usage_json,
                    is_genesis, is_pinned, bookmark_label, status, stream_id, last_stream_seq, created_at
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(id) DO UPDATE SET
                    content_md = excluded.content_md,
                    thought_summary = excluded.thought_summary,
                    tool_events_json = excluded.tool_events_json,
                    context_manifest_json = COALESCE(excluded.context_manifest_json, chat_nodes.context_manifest_json),
                    usage_json = COALESCE(excluded.usage_json, chat_nodes.usage_json),
                    interaction_id = COALESCE(excluded.interaction_id, chat_nodes.interaction_id),
                    is_pinned = excluded.is_pinned,
                    bookmark_label = COALESCE(excluded.bookmark_label, chat_nodes.bookmark_label),
                    status = excluded.status,
                    stream_id = COALESCE(excluded.stream_id, chat_nodes.stream_id),
                    last_stream_seq = excluded.last_stream_seq
                """,
                (
                    node["id"],
                    node["conversation_id"],
                    node.get("parent_id"),
                    int(node.get("sibling_index", 0)),
                    node.get("active_child_id"),
                    int(node.get("turn_index", 1)),
                    node["role"],
                    node.get("provider"),
                    node.get("model"),
                    node.get("interaction_id"),
                    node.get("content_md", ""),
                    node.get("thought_summary"),
                    json.dumps(node.get("tool_events", [])),
                    json.dumps(node["context_manifest"]) if node.get("context_manifest") is not None else None,
                    json.dumps(node["usage"]) if node.get("usage") is not None else None,
                    int(bool(node.get("is_genesis", False))),
                    int(bool(node.get("is_pinned", False))),
                    node.get("bookmark_label"),
                    node.get("status", "complete"),
                    node.get("stream_id"),
                    int(node.get("last_stream_seq", 0)),
                    node.get("created_at", ts),
                ),
            )
            self._conn.execute("DELETE FROM chat_nodes_fts WHERE node_id = ?", (node["id"],))
            self._conn.execute(
                """
                INSERT INTO chat_nodes_fts (node_id, conversation_id, role, content_md, thought_summary, bookmark_label)
                VALUES (?, ?, ?, ?, ?, ?)
                """,
                (
                    node["id"],
                    node["conversation_id"],
                    node["role"],
                    node.get("content_md", ""),
                    node.get("thought_summary") or "",
                    node.get("bookmark_label") or "",
                ),
            )
            self._conn.execute(
                "UPDATE conversations SET updated_at = ?, active_leaf_id = ? WHERE id = ?",
                (ts, node["id"], node["conversation_id"]),
            )
            if node.get("is_genesis"):
                self._conn.execute(
                    "UPDATE conversations SET genesis_node_id = ? WHERE id = ? AND genesis_node_id IS NULL",
                    (node["id"], node["conversation_id"]),
                )
            self._conn.commit()

    def get_branch_lineage(self, conversation_id: str, leaf_id: str | None) -> list[dict[str, Any]]:
        """Walk parent pointers from leaf back to Root and return chronological branch nodes."""
        if not leaf_id:
            return self.fetchall(
                "SELECT * FROM chat_nodes WHERE conversation_id = ? ORDER BY turn_index ASC, created_at ASC",
                (conversation_id,),
            )
        nodes = self.fetchall(
            "SELECT * FROM chat_nodes WHERE conversation_id = ?",
            (conversation_id,),
        )
        by_id = {n["id"]: n for n in nodes}
        lineage: list[dict[str, Any]] = []
        cursor: str | None = leaf_id
        seen: set[str] = set()
        while cursor and cursor in by_id and cursor not in seen:
            seen.add(cursor)
            node = by_id[cursor]
            lineage.append(node)
            cursor = node.get("parent_id")
        lineage.reverse()
        return lineage

    # ---------- Durable Stream Events ----------

    def create_stream(self, stream_id: str, conversation_id: str, node_id: str, provider: str, model: str) -> None:
        self.execute(
            """
            INSERT INTO streams (stream_id, conversation_id, node_id, provider, model, status, last_seq, created_at)
            VALUES (?, ?, ?, ?, ?, 'running', 0, ?)
            """,
            (stream_id, conversation_id, node_id, provider, model, now_ms()),
        )

    def append_stream_event(self, stream_id: str, seq: int, event_type: str, data: dict[str, Any]) -> None:
        ts = now_ms()
        with self._lock:
            self._conn.execute(
                """
                INSERT OR REPLACE INTO stream_events (stream_id, seq, event_type, data_json, created_at)
                VALUES (?, ?, ?, ?, ?)
                """,
                (stream_id, seq, event_type, json.dumps(data, ensure_ascii=False), ts),
            )
            self._conn.execute(
                "UPDATE streams SET last_seq = ? WHERE stream_id = ?",
                (seq, stream_id),
            )
            self._conn.commit()

    def finish_stream(self, stream_id: str, status: str) -> None:
        self.execute(
            "UPDATE streams SET status = ?, finished_at = ? WHERE stream_id = ?",
            (status, now_ms(), stream_id),
        )

    def get_stream_events_after(self, stream_id: str, after_seq: int = 0) -> list[dict[str, Any]]:
        return self.fetchall(
            "SELECT seq, event_type, data_json, created_at FROM stream_events WHERE stream_id = ? AND seq > ? ORDER BY seq ASC",
            (stream_id, after_seq),
        )

    def get_stream_status(self, stream_id: str) -> dict[str, Any] | None:
        return self.fetchone("SELECT * FROM streams WHERE stream_id = ?", (stream_id,))

    # ---------- Vault FTS + Vectors ----------

    def replace_vault_chunks(self, rel_path: str, chunks: list[dict[str, Any]]) -> None:
        ts = now_ms()
        with self._lock:
            self._conn.execute("DELETE FROM vault_chunks WHERE rel_path = ?", (rel_path,))
            self._conn.execute("DELETE FROM vault_fts WHERE rel_path = ?", (rel_path,))
            for ch in chunks:
                self._conn.execute(
                    """
                    INSERT INTO vault_chunks (
                        chunk_id, rel_path, file_id, category, title, project_slug,
                        chunk_index, chunk_text, vector_blob, updated_at
                    ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """,
                    (
                        ch["chunk_id"],
                        rel_path,
                        ch["file_id"],
                        ch["category"],
                        ch["title"],
                        ch.get("project_slug", ""),
                        ch["chunk_index"],
                        ch["chunk_text"],
                        ch.get("vector_blob"),
                        ts,
                    ),
                )
                self._conn.execute(
                    """
                    INSERT INTO vault_fts (chunk_id, rel_path, category, title, chunk_text)
                    VALUES (?, ?, ?, ?, ?)
                    """,
                    (ch["chunk_id"], rel_path, ch["category"], ch["title"], ch["chunk_text"]),
                )
            self._conn.commit()

    def remove_vault_path(self, rel_path: str) -> None:
        with self._lock:
            self._conn.execute("DELETE FROM vault_chunks WHERE rel_path = ?", (rel_path,))
            self._conn.execute("DELETE FROM vault_fts WHERE rel_path = ?", (rel_path,))
            self._conn.commit()

    def save_chat_embedding(self, node_id: str, conversation_id: str, vector_blob: bytes) -> None:
        self.execute(
            """
            INSERT OR REPLACE INTO chat_embeddings (node_id, conversation_id, vector_blob, updated_at)
            VALUES (?, ?, ?, ?)
            """,
            (node_id, conversation_id, vector_blob, now_ms()),
        )

    def append_sync(self, entity_type: str, entity_id: str, action: str, payload: dict[str, Any]) -> int:
        with self._lock:
            cur = self._conn.execute(
                "INSERT INTO sync_log (entity_type, entity_id, action, payload_json, created_at) VALUES (?, ?, ?, ?, ?)",
                (entity_type, entity_id, action, json.dumps(payload, ensure_ascii=False), now_ms()),
            )
            self._conn.commit()
            return int(cur.lastrowid)


db = GatewayDB()
