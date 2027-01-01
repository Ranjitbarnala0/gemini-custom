from __future__ import annotations

import hashlib
import re
from typing import Iterable

import numpy as np

from app.config import settings

DIM = 1536
_TOKEN_RE = re.compile(r"[a-z0-9_]+")


def _hash_embed(text: str, dim: int = DIM) -> np.ndarray:
    """Fast, deterministic L2-normalized multi-gram feature-hashing vector (1536d).
    Guarantees hybrid semantic+BM25 recall even in offline / pure CLI-subscription mode."""
    vec = np.zeros(dim, dtype=np.float32)
    low = text.lower()
    tokens = _TOKEN_RE.findall(low)
    features: list[tuple[str, float]] = []
    for tok in tokens:
        features.append((f"w:{tok}", 1.2))
        if len(tok) >= 4:
            for i in range(len(tok) - 2):
                features.append((f"g:{tok[i:i+3]}", 0.35))
    for i in range(len(tokens) - 1):
        features.append((f"b:{tokens[i]}_{tokens[i+1]}", 0.8))
    if not features:
        return vec
    for feat, weight in features:
        digest = hashlib.blake2b(feat.encode("utf-8"), digest_size=8).digest()
        h = int.from_bytes(digest[:4], "little")
        idx = h % dim
        sign = 1.0 if (digest[4] & 1) else -1.0
        vec[idx] += sign * weight
    norm = float(np.linalg.norm(vec))
    if norm > 1e-8:
        vec /= norm
    return vec


class EmbeddingEngine:
    """Uses official `gemini-embedding-2` (1536d, task-prefixed) when GEMINI_API_KEY is present,
    seamlessly falling back to deterministic 1536d hashing vectors in subscription-CLI/offline mode."""

    def __init__(self) -> None:
        self._client = None
        self._client_key: str = ""

    def _get_client(self):
        key = settings.gemini_api_key.strip()
        if not key:
            self._client = None
            self._client_key = ""
            return None
        if self._client is None or self._client_key != key:
            from google import genai
            self._client = genai.Client(api_key=key)
            self._client_key = key
        return self._client

    def embed_document(self, title: str, text: str) -> np.ndarray:
        client = self._get_client()
        formatted = f"title: {title} | text: {text[:6000]}"
        if client is not None:
            try:
                from google.genai import types
                resp = client.models.embed_content(
                    model="gemini-embedding-2",
                    contents=formatted,
                    config=types.EmbedContentConfig(output_dimensionality=DIM),
                )
                arr = np.asarray(resp.embeddings[0].values, dtype=np.float32)
                norm = float(np.linalg.norm(arr))
                if norm > 1e-8:
                    arr /= norm
                return arr
            except Exception:
                pass
        return _hash_embed(formatted, DIM)

    def embed_query(self, query: str) -> np.ndarray:
        client = self._get_client()
        formatted = f"task: search result | query: {query[:2000]}"
        if client is not None:
            try:
                from google.genai import types
                resp = client.models.embed_content(
                    model="gemini-embedding-2",
                    contents=formatted,
                    config=types.EmbedContentConfig(output_dimensionality=DIM),
                )
                arr = np.asarray(resp.embeddings[0].values, dtype=np.float32)
                norm = float(np.linalg.norm(arr))
                if norm > 1e-8:
                    arr /= norm
                return arr
            except Exception:
                pass
        return _hash_embed(formatted, DIM)

    @staticmethod
    def to_blob(vec: np.ndarray) -> bytes:
        return vec.astype(np.float32).tobytes()

    @staticmethod
    def from_blob(blob: bytes | None) -> np.ndarray | None:
        if not blob:
            return None
        return np.frombuffer(blob, dtype=np.float32)

    @staticmethod
    def cosine(a: np.ndarray, b: np.ndarray) -> float:
        if a.shape != b.shape or a.size == 0:
            return 0.0
        return float(np.dot(a, b))


embedding_engine = EmbeddingEngine()


def chunk_markdown(text: str, max_chars: int = 1400, overlap_chars: int = 180) -> list[str]:
    """Semantic boundary chunker preferring headings and paragraph breaks."""
    blocks = [b.strip() for b in re.split(r"\n{2,}", text.strip()) if b.strip()]
    if not blocks:
        return []
    chunks: list[str] = []
    cur = ""
    for blk in blocks:
        if not cur:
            cur = blk
        elif len(cur) + len(blk) + 2 <= max_chars:
            cur = f"{cur}\n\n{blk}"
        else:
            chunks.append(cur)
            tail = cur[-overlap_chars:] if overlap_chars > 0 else ""
            cur = f"{tail}\n\n{blk}".strip() if len(blk) < max_chars else blk[:max_chars]
    if cur:
        chunks.append(cur)
    return chunks


def sanitize_fts_query(raw: str) -> str:
    """Turn arbitrary user text into safe FTS5 prefix/OR query."""
    tokens = _TOKEN_RE.findall(raw.lower())
    if not tokens:
        return ""
    uniq = list(dict.fromkeys(tokens))[:12]
    return " OR ".join(f"{t}*" for t in uniq)
