from __future__ import annotations

import re
import time
from typing import Any

from app.core.db import GatewayDB, db as default_db
from app.memory.embeddings import embedding_engine, sanitize_fts_query
from app.memory.recall_scout import index_vault_document
from app.memory.vault_fs import VaultFS, vault_fs as default_vault

MEMORY_TOOL_DECLARATIONS: list[dict[str, Any]] = [
    {
        "type": "function",
        "name": "search_current_chat",
        "description": "Search across the ENTIRE active conversation — including archived middle turns and optionally sibling branches — using hybrid, exact substring, or regex matching.",
        "parameters": {
            "type": "object",
            "properties": {
                "query": {"type": "string"},
                "mode": {"type": "string", "enum": ["hybrid", "semantic", "exact", "regex"]},
                "role_filter": {"type": "string", "enum": ["all", "user", "assistant"]},
                "include_sibling_branches": {"type": "boolean"},
                "limit": {"type": "integer"},
            },
            "required": ["query"],
        },
    },
    {
        "type": "function",
        "name": "read_current_chat_turns",
        "description": "Read exact verbatim turns by 1-based turn index range from the active conversation.",
        "parameters": {
            "type": "object",
            "properties": {
                "start_turn": {"type": "integer"},
                "end_turn": {"type": "integer"},
            },
            "required": ["start_turn", "end_turn"],
        },
    },
    {
        "type": "function",
        "name": "search_memory_vault",
        "description": "Search across the user's complete multi-file Living Memory Vault.",
        "parameters": {
            "type": "object",
            "properties": {
                "query": {"type": "string"},
                "scope": {"type": "string", "enum": ["all", "identity", "projects", "domains", "people", "episodic"]},
                "limit": {"type": "integer"},
            },
            "required": ["query"],
        },
    },
    {
        "type": "function",
        "name": "read_memory_file",
        "description": "Read a FULL Markdown dossier from the Living Memory Vault.",
        "parameters": {
            "type": "object",
            "properties": {"path": {"type": "string"}},
            "required": ["path"],
        },
    },
    {
        "type": "function",
        "name": "search_past_conversations",
        "description": "Search verbatim turns across ALL historical conversations outside the active thread.",
        "parameters": {
            "type": "object",
            "properties": {
                "query": {"type": "string"},
                "limit": {"type": "integer"},
            },
            "required": ["query"],
        },
    },
    {
        "type": "function",
        "name": "commit_memory_note",
        "description": "Save an important preference, fact, project decision, or personal cue into the Memory Vault ledger.",
        "parameters": {
            "type": "object",
            "properties": {
                "target_file": {"type": "string"},
                "section": {"type": "string"},
                "content": {"type": "string"},
                "priority": {"type": "string", "enum": ["immediate", "consolidate"]},
            },
            "required": ["target_file", "content"],
        },
    },
]


class ToolExecutor:
    def __init__(self, vault: VaultFS | None = None, database: GatewayDB | None = None) -> None:
        self.vault = vault or default_vault
        self.db = database or default_db

    def execute(self, name: str, args: dict[str, Any], conversation_id: str) -> dict[str, Any]:
        started = time.perf_counter()
        try:
            if name == "search_current_chat":
                res = self.search_chat(
                    conversation_id=conversation_id,
                    query=str(args.get("query", "")),
                    mode=str(args.get("mode", "hybrid")),
                    role_filter=str(args.get("role_filter", "all")),
                    limit=min(30, max(1, int(args.get("limit", 10)))),
                )
            elif name == "read_current_chat_turns":
                start = max(1, int(args.get("start_turn", 1)))
                end = max(start, int(args.get("end_turn", start)))
                rows = self.db.fetchall(
                    """
                    SELECT id, turn_index, role, content_md, is_pinned, is_genesis
                    FROM chat_nodes
                    WHERE conversation_id = ? AND turn_index BETWEEN ? AND ?
                    ORDER BY turn_index ASC, created_at ASC
                    """,
                    (conversation_id, start, end),
                )
                res = {"turns": rows, "count": len(rows)}
            elif name == "search_memory_vault":
                q = sanitize_fts_query(str(args.get("query", "")))
                scope = str(args.get("scope", "all"))
                limit = min(20, max(1, int(args.get("limit", 8))))
                if not q:
                    res = {"hits": []}
                elif scope != "all":
                    cat = scope.rstrip("s") if scope != "episodic" else "episodic"
                    hits = self.db.fetchall(
                        """
                        SELECT rel_path, title, category, snippet(vault_fts, 4, '[', ']', '...', 24) AS excerpt
                        FROM vault_fts
                        WHERE vault_fts MATCH ? AND category = ?
                        ORDER BY bm25(vault_fts) ASC
                        LIMIT ?
                        """,
                        (q, cat, limit),
                    )
                    res = {"hits": hits}
                else:
                    hits = self.db.fetchall(
                        """
                        SELECT rel_path, title, category, snippet(vault_fts, 4, '[', ']', '...', 24) AS excerpt
                        FROM vault_fts
                        WHERE vault_fts MATCH ?
                        ORDER BY bm25(vault_fts) ASC
                        LIMIT ?
                        """,
                        (q, limit),
                    )
                    res = {"hits": hits}
            elif name == "read_memory_file":
                doc = self.vault.read_doc(str(args.get("path", "")))
                res = {"path": doc.rel_path, "title": doc.title, "tokens": doc.token_count, "content": doc.body}
            elif name == "search_past_conversations":
                q = sanitize_fts_query(str(args.get("query", "")))
                limit = min(20, max(1, int(args.get("limit", 8))))
                hits = (
                    self.db.fetchall(
                        """
                        SELECT node_id, conversation_id, role, snippet(chat_nodes_fts, 3, '[', ']', '...', 24) AS excerpt
                        FROM chat_nodes_fts
                        WHERE chat_nodes_fts MATCH ? AND conversation_id != ?
                        ORDER BY bm25(chat_nodes_fts) ASC
                        LIMIT ?
                        """,
                        (q, conversation_id, limit),
                    )
                    if q
                    else []
                )
                res = {"hits": hits}
            elif name == "commit_memory_note":
                target = str(args.get("target_file", "03_ACTIVE_FOCUS.md"))
                content = str(args.get("content", "")).strip()
                priority = str(args.get("priority", "consolidate"))
                if priority == "immediate" and content:
                    try:
                        doc = self.vault.read_doc(target)
                        section = str(args.get("section", "Notes")).strip()
                        updated_body = f"{doc.body.rstrip()}\n\n## {section}\n- {content}\n"
                    except FileNotFoundError:
                        updated_body = f"# {target}\n\n- {content}\n"
                    written = self.vault.write_doc(
                        target,
                        updated_body,
                        commit_message=f"memory: immediate note in {target}",
                    )
                    index_vault_document(written, self.db)
                    res = {"saved": True, "path": written.rel_path, "priority": "immediate"}
                else:
                    self.vault.append_jsonl(
                        "ledger/observations.jsonl",
                        {
                            "target_file": target,
                            "section": args.get("section", ""),
                            "content": content,
                            "conversation_id": conversation_id,
                            "ts": time.time(),
                        },
                    )
                    res = {"saved": True, "queued": True, "priority": "consolidate"}
            else:
                res = {"error": f"Unknown tool: {name}"}
        except Exception as exc:
            res = {"error": str(exc)}
        res["latency_ms"] = int((time.perf_counter() - started) * 1000)
        return res

    def search_chat(
        self,
        conversation_id: str,
        query: str,
        mode: str = "hybrid",
        role_filter: str = "all",
        limit: int = 20,
    ) -> dict[str, Any]:
        if not query.strip():
            return {"hits": [], "count": 0, "mode": mode}

        if mode in {"exact", "regex"}:
            nodes = self.db.fetchall(
                "SELECT id, turn_index, role, content_md, is_pinned, is_genesis FROM chat_nodes WHERE conversation_id = ? ORDER BY turn_index ASC",
                (conversation_id,),
            )
            hits: list[dict[str, Any]] = []
            compiled = re.compile(query, re.IGNORECASE) if mode == "regex" else None
            q_low = query.lower()
            for n in nodes:
                if role_filter != "all" and n["role"] != role_filter:
                    continue
                body = n["content_md"]
                if compiled:
                    m = compiled.search(body)
                    if not m:
                        continue
                    idx = m.start()
                else:
                    idx = body.lower().find(q_low)
                    if idx < 0:
                        continue
                start = max(0, idx - 60)
                end = min(len(body), idx + 120)
                hits.append(
                    {
                        "node_id": n["id"],
                        "turn_index": n["turn_index"],
                        "role": n["role"],
                        "excerpt": body[start:end],
                        "is_pinned": bool(n["is_pinned"]),
                        "is_genesis": bool(n["is_genesis"]),
                    }
                )
                if len(hits) >= limit:
                    break
            return {"hits": hits, "count": len(hits), "mode": mode}

        if mode == "semantic":
            query_vec = embedding_engine.embed_query(query)
            # 1) Cosine similarity across stored chat_embeddings (lazily compute if missing)
            sql_nodes = (
                "SELECT id, turn_index, role, content_md, is_pinned, is_genesis "
                "FROM chat_nodes WHERE conversation_id = ?"
            )
            node_params: list[Any] = [conversation_id]
            if role_filter != "all":
                sql_nodes += " AND role = ?"
                node_params.append(role_filter)
            nodes = self.db.fetchall(sql_nodes, tuple(node_params))
            node_map = {n["id"]: n for n in nodes}

            emb_rows = self.db.fetchall(
                "SELECT node_id, vector_blob FROM chat_embeddings WHERE conversation_id = ?",
                (conversation_id,),
            )
            emb_map = {r["node_id"]: r["vector_blob"] for r in emb_rows}

            cos_scored: list[tuple[float, str]] = []
            for nid, n in node_map.items():
                blob = emb_map.get(nid)
                vec = embedding_engine.from_blob(blob)
                if vec is None:
                    vec = embedding_engine.embed_document(f"chat:{conversation_id[:8]}", n["content_md"])
                sim = embedding_engine.cosine(query_vec, vec)
                cos_scored.append((sim, nid))
            cos_scored.sort(key=lambda pair: pair[0], reverse=True)

            # 2) FTS5 BM25 ranking
            fts_q = sanitize_fts_query(query)
            fts_rank: dict[str, int] = {}
            if fts_q:
                try:
                    fts_sql = """
                        SELECT node_id, bm25(chat_nodes_fts) AS rank
                        FROM chat_nodes_fts
                        WHERE chat_nodes_fts MATCH ? AND conversation_id = ?
                    """
                    fparams: list[Any] = [fts_q, conversation_id]
                    if role_filter != "all":
                        fts_sql += " AND role = ?"
                        fparams.append(role_filter)
                    fts_sql += " ORDER BY rank ASC LIMIT ?"
                    fparams.append(max(limit * 2, 40))
                    for r_idx, frow in enumerate(self.db.fetchall(fts_sql, tuple(fparams))):
                        fts_rank[frow["node_id"]] = r_idx
                except Exception:
                    fts_rank = {}

            # 3) Reciprocal Rank Fusion (k=60) combining cosine + FTS5
            k = 60.0
            cos_scores_map = {nid: sim for sim, nid in cos_scored}
            rrf_list: list[tuple[float, str]] = []
            for c_idx, (sim, nid) in enumerate(cos_scored):
                score = 0.6 / (k + c_idx + 1) + max(0.0, sim) * 0.02
                if nid in fts_rank:
                    score += 0.4 / (k + fts_rank[nid] + 1)
                rrf_list.append((score, nid))
            rrf_list.sort(key=lambda pair: pair[0], reverse=True)

            hits: list[dict[str, Any]] = []
            for rrf_score, nid in rrf_list[:limit]:
                n = node_map[nid]
                body = n["content_md"]
                hits.append(
                    {
                        "node_id": n["id"],
                        "turn_index": n["turn_index"],
                        "role": n["role"],
                        "excerpt": body[:200],
                        "score": round(rrf_score, 6),
                        "cosine": round(cos_scores_map.get(nid, 0.0), 4),
                        "is_pinned": bool(n["is_pinned"]),
                        "is_genesis": bool(n["is_genesis"]),
                    }
                )
            return {"hits": hits, "count": len(hits), "mode": "semantic"}

        # Hybrid FTS5 default
        fts_q = sanitize_fts_query(query)
        if not fts_q:
            return {"hits": [], "count": 0, "mode": mode}
        sql = """
            SELECT f.node_id, n.turn_index, f.role,
                   snippet(chat_nodes_fts, 3, '[', ']', '...', 22) AS excerpt,
                   n.is_pinned, n.is_genesis
            FROM chat_nodes_fts f
            JOIN chat_nodes n ON n.id = f.node_id
            WHERE chat_nodes_fts MATCH ? AND f.conversation_id = ?
        """
        params: list[Any] = [fts_q, conversation_id]
        if role_filter != "all":
            sql += " AND f.role = ?"
            params.append(role_filter)
        sql += " ORDER BY bm25(chat_nodes_fts) ASC LIMIT ?"
        params.append(limit)
        rows = self.db.fetchall(sql, tuple(params))
        for r in rows:
            r["is_pinned"] = bool(r["is_pinned"])
            r["is_genesis"] = bool(r["is_genesis"])
        return {"hits": rows, "count": len(rows), "mode": mode}


tool_executor = ToolExecutor()
