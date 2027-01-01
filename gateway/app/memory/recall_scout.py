from __future__ import annotations

import hashlib
import time
from dataclasses import dataclass
from typing import Any

from app.config import settings
from app.core.db import GatewayDB, db as default_db
from app.memory.embeddings import chunk_markdown, embedding_engine, sanitize_fts_query
from app.memory.vault_fs import VaultDocument, VaultFS, vault_fs as default_vault


@dataclass
class RecalledItem:
    rel_path: str
    title: str
    category: str
    token_count: int
    content: str
    rrf_score: float
    decision_score: float
    noul_prob: float
    reason: str
    source_type: str = "vault_file"  # 'vault_file' | 'past_chat' | 'current_chat_archive'


def index_vault_document(doc: VaultDocument, database: GatewayDB | None = None) -> int:
    target_db = database or default_db
    parts = chunk_markdown(doc.body)
    rows: list[dict[str, Any]] = []
    for idx, part in enumerate(parts):
        cid = hashlib.sha1(f"{doc.rel_path}:{idx}".encode()).hexdigest()[:16]
        vec = embedding_engine.embed_document(doc.title, part)
        rows.append(
            {
                "chunk_id": cid,
                "file_id": doc.file_id,
                "category": doc.category,
                "title": doc.title,
                "project_slug": doc.project_slug,
                "chunk_index": idx,
                "chunk_text": part,
                "vector_blob": embedding_engine.to_blob(vec),
            }
        )
    target_db.replace_vault_chunks(doc.rel_path, rows)
    return len(rows)


def reindex_entire_vault(vault: VaultFS | None = None, database: GatewayDB | None = None) -> int:
    v = vault or default_vault
    total = 0
    for doc in v.list_markdown_files():
        if doc.rel_path.startswith("sessions/"):
            continue
        total += index_vault_document(doc, database)
    return total


class RecallScout:
    """4-Stage Pre-Turn Active Recall Scout:
    1) Cue extraction
    2) Parallel FTS5 BM25 + 1536d vector cosine search
    3) Reciprocal Rank Fusion (k=60) + Full-File Promotion Rule
    4) Calibrated `gemini-decision-2` gatekeeper (when API key present) or calibrated RRF gate.
    """

    def __init__(self, vault: VaultFS | None = None, database: GatewayDB | None = None) -> None:
        self.vault = vault or default_vault
        self.db = database or default_db

    async def recall(
        self,
        prompt: str,
        recent_context: str,
        exclude_paths: set[str],
        token_budget: int,
        conversation_id: str | None = None,
    ) -> tuple[list[RecalledItem], int]:
        started = time.perf_counter()
        query_text = f"{prompt} {recent_context[:400]}".strip()
        if not query_text:
            return [], 0

        fts_q = sanitize_fts_query(query_text)
        query_vec = embedding_engine.embed_query(query_text)

        # Stage 2a: FTS5 BM25
        fts_hits: list[dict[str, Any]] = []
        if fts_q:
            try:
                fts_hits = self.db.fetchall(
                    """
                    SELECT chunk_id, rel_path, category, title, bm25(vault_fts) AS rank
                    FROM vault_fts
                    WHERE vault_fts MATCH ?
                    ORDER BY rank ASC
                    LIMIT 30
                    """,
                    (fts_q,),
                )
            except Exception:
                fts_hits = []

        # Stage 2b: Vector cosine similarity
        all_chunks = self.db.fetchall(
            "SELECT chunk_id, rel_path, category, title, chunk_text, vector_blob FROM vault_chunks"
        )
        vec_scored: list[tuple[float, dict[str, Any]]] = []
        for ch in all_chunks:
            if ch["rel_path"] in exclude_paths:
                continue
            vec = embedding_engine.from_blob(ch.get("vector_blob"))
            if vec is None:
                continue
            sim = embedding_engine.cosine(query_vec, vec)
            if sim > 0.08:
                vec_scored.append((sim, ch))
        vec_scored.sort(key=lambda pair: pair[0], reverse=True)
        vec_hits = vec_scored[:30]

        # Stage 3: RRF (k=60) + Full-File Promotion
        k = 60.0
        chunk_rrf: dict[str, float] = {}
        file_hit_counts: dict[str, int] = {}
        file_best_snippet: dict[str, str] = {}
        file_rrf: dict[str, float] = {}
        file_meta: dict[str, dict[str, str]] = {}

        for rank, row in enumerate(fts_hits):
            rp = row["rel_path"]
            if rp in exclude_paths:
                continue
            score = 0.45 / (k + rank + 1)
            chunk_rrf[row["chunk_id"]] = chunk_rrf.get(row["chunk_id"], 0.0) + score
            file_rrf[rp] = file_rrf.get(rp, 0.0) + score
            file_hit_counts[rp] = file_hit_counts.get(rp, 0) + 1
            file_meta[rp] = {"title": row["title"], "category": row["category"]}

        for rank, (sim, ch) in enumerate(vec_hits):
            rp = ch["rel_path"]
            if rp in exclude_paths:
                continue
            score = (0.55 / (k + rank + 1)) + (sim * 0.01)
            chunk_rrf[ch["chunk_id"]] = chunk_rrf.get(ch["chunk_id"], 0.0) + score
            file_rrf[rp] = file_rrf.get(rp, 0.0) + score
            file_hit_counts[rp] = file_hit_counts.get(rp, 0) + 1
            file_meta[rp] = {"title": ch["title"], "category": ch["category"]}
            file_best_snippet.setdefault(rp, ch["chunk_text"][:450])

        # Rank full-file candidates
        ranked_paths = sorted(file_rrf.items(), key=lambda kv: kv[1], reverse=True)[:16]
        candidates: list[dict[str, Any]] = []
        for rp, rrf in ranked_paths:
            try:
                doc = self.vault.read_doc(rp)
            except FileNotFoundError:
                continue
            candidates.append(
                {
                    "doc": doc,
                    "rrf": rrf,
                    "hits": file_hit_counts.get(rp, 1),
                    "snippet": file_best_snippet.get(rp, doc.body[:450]),
                }
            )

        # Stage 4: Optional calibrated gemini-decision-2 gatekeeper
        gated = self._gate_candidates(prompt, candidates)

        # Pack FULL files into Zone 5 budget
        recalled: list[RecalledItem] = []
        used = 0
        for item in gated:
            doc: VaultDocument = item["doc"]
            if used + doc.token_count <= token_budget:
                recalled.append(
                    RecalledItem(
                        rel_path=doc.rel_path,
                        title=doc.title,
                        category=doc.category,
                        token_count=doc.token_count,
                        content=doc.body,
                        rrf_score=round(item["rrf"], 5),
                        decision_score=round(item["decision_score"], 2),
                        noul_prob=round(item["noul"], 2),
                        reason=item["reason"],
                    )
                )
                used += doc.token_count
            elif token_budget - used > 250:
                # Only truncate if single file exceeds remaining headroom
                snippet_chars = int((token_budget - used) * 3.5)
                recalled.append(
                    RecalledItem(
                        rel_path=doc.rel_path,
                        title=doc.title,
                        category=doc.category,
                        token_count=token_budget - used,
                        content=doc.body[:snippet_chars],
                        rrf_score=round(item["rrf"], 5),
                        decision_score=round(item["decision_score"], 2),
                        noul_prob=round(item["noul"], 2),
                        reason=f"{item['reason']}_excerpt",
                    )
                )
                used = token_budget
                break

        # Also recall top 3 cross-chat hits when searching outside current conversation
        if fts_q and token_budget - used > 400:
            try:
                chat_hits = self.db.fetchall(
                    """
                    SELECT node_id, conversation_id, role, content_md, bm25(chat_nodes_fts) AS rank
                    FROM chat_nodes_fts
                    WHERE chat_nodes_fts MATCH ? AND conversation_id != ?
                    ORDER BY rank ASC
                    LIMIT 3
                    """,
                    (fts_q, conversation_id or ""),
                )
                for ch in chat_hits:
                    txt = ch["content_md"][:1200]
                    toks = max(1, len(txt) // 4)
                    if used + toks <= token_budget:
                        recalled.append(
                            RecalledItem(
                                rel_path=f"chat://{ch['conversation_id']}/{ch['node_id']}",
                                title=f"Past chat ({ch['role']})",
                                category="past_chat",
                                token_count=toks,
                                content=txt,
                                rrf_score=0.012,
                                decision_score=2.0,
                                noul_prob=0.72,
                                reason="cross_chat_bm25",
                                source_type="past_chat",
                            )
                        )
                        used += toks
            except Exception:
                pass

        latency_ms = int((time.perf_counter() - started) * 1000)
        return recalled, latency_ms

    def _gate_candidates(self, prompt: str, candidates: list[dict[str, Any]]) -> list[dict[str, Any]]:
        if not candidates:
            return []
        # Fast official Gemini Decision 2 batch pass when API key is configured
        if settings.gemini_api_key:
            try:
                from google import genai
                client = genai.Client(
                    api_key=settings.gemini_api_key,
                    http_options={"api_version": "v1beta"},
                )
                questions: dict[str, Any] = {}
                for i, c in enumerate(candidates[:10]):
                    d: VaultDocument = c["doc"]
                    questions[f"f_{i}"] = {
                        "type": "noul",
                        "instructions": (
                            f"Does reading memory dossier '{d.title}' ({d.rel_path}) help answer or personalize "
                            f"this user message? Preview: {c['snippet'][:280]}"
                        ),
                    }
                res = client.decisions.create(
                    model="gemini-decision-2",
                    input=prompt,
                    questions=questions,
                )
                scored: list[dict[str, Any]] = []
                for i, c in enumerate(candidates[:10]):
                    ans = res.answers.get(f"f_{i}")
                    prob = float(getattr(ans, "noul", 0.5)) if ans else 0.5
                    if prob >= 0.45:
                        scored.append(
                            {
                                **c,
                                "noul": prob,
                                "decision_score": round(prob * 3.0, 2),
                                "reason": f"decision2_noul:{prob:.2f}",
                            }
                        )
                scored.sort(key=lambda x: x["noul"], reverse=True)
                return scored
            except Exception:
                pass

        # Deterministic calibrated RRF gate for CLI-subscription / offline mode
        scored_local: list[dict[str, Any]] = []
        for c in candidates:
            # Promote full file strongly when >= 2 chunks matched
            promotion_bonus = 0.25 if c["hits"] >= 2 else 0.0
            norm_prob = min(0.98, max(0.35, c["rrf"] * 40.0 + promotion_bonus))
            if norm_prob >= 0.48 or c["hits"] >= 2:
                scored_local.append(
                    {
                        **c,
                        "noul": norm_prob,
                        "decision_score": round(norm_prob * 3.0, 2),
                        "reason": f"rrf_fullfile_hits:{c['hits']}" if c["hits"] >= 2 else f"rrf_score:{c['rrf']:.4f}",
                    }
                )
        scored_local.sort(key=lambda x: (x["decision_score"], x["rrf"]), reverse=True)
        return scored_local


recall_scout = RecallScout()
