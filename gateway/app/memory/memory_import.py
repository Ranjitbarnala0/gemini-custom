from __future__ import annotations

import json
import re
from pathlib import Path
from typing import Any

from app.core.db import GatewayDB, db as default_db
from app.memory.recall_scout import index_vault_document
from app.memory.vault_fs import VaultFS, vault_fs as default_vault

_SLUG_RE = re.compile(r"[^a-z0-9]+")


def _slugify(value: str, fallback: str = "imported-note") -> str:
    slug = _SLUG_RE.sub("-", (value or "").lower()).strip("-")
    return slug[:64] or fallback


def _extract_chatgpt_conversation(conv: dict[str, Any], index: int) -> tuple[str, str]:
    """Convert one ChatGPT conversations.json entry into (title, markdown_body)."""
    title = str(conv.get("title") or f"ChatGPT Conversation {index + 1}").strip()
    lines = [f"# {title}", ""]

    mapping = conv.get("mapping")
    if isinstance(mapping, dict) and mapping:
        nodes: list[tuple[float, str, str]] = []
        for node in mapping.values():
            if not isinstance(node, dict):
                continue
            msg = node.get("message")
            if not isinstance(msg, dict):
                continue
            author = msg.get("author") or {}
            role = str(author.get("role") or "unknown")
            if role not in {"user", "assistant", "system", "tool"}:
                continue
            content = msg.get("content") or {}
            parts = content.get("parts") if isinstance(content, dict) else None
            text_chunks: list[str] = []
            if isinstance(parts, list):
                for p in parts:
                    if isinstance(p, str) and p.strip():
                        text_chunks.append(p.strip())
                    elif isinstance(p, dict) and isinstance(p.get("text"), str):
                        text_chunks.append(p["text"].strip())
            elif isinstance(content, dict) and isinstance(content.get("text"), str):
                text_chunks.append(content["text"].strip())
            text = "\n\n".join(text_chunks).strip()
            if not text:
                continue
            ts = float(msg.get("create_time") or 0.0)
            nodes.append((ts, role, text))
        nodes.sort(key=lambda item: item[0])
        for _ts, role, text in nodes:
            lines.append(f"## {role.title()}")
            lines.append(text)
            lines.append("")
        return title, "\n".join(lines).strip() + "\n"

    # Alternate flattened messages format
    messages = conv.get("messages")
    if isinstance(messages, list):
        for msg in messages:
            if not isinstance(msg, dict):
                continue
            role = str(msg.get("role") or "message").title()
            content = msg.get("content") or msg.get("text") or ""
            if isinstance(content, str) and content.strip():
                lines.append(f"## {role}")
                lines.append(content.strip())
                lines.append("")
    return title, "\n".join(lines).strip() + "\n"


def _extract_gemini_item(item: dict[str, Any], index: int) -> tuple[str, str]:
    """Convert one Gemini JSON export entry into (title, markdown_body)."""
    title = str(item.get("title") or item.get("name") or f"Gemini Export {index + 1}").strip()
    lines = [f"# {title}", ""]

    # Format A: messages/contents array
    seq = item.get("messages") or item.get("contents") or item.get("turns")
    if isinstance(seq, list):
        for entry in seq:
            if not isinstance(entry, dict):
                continue
            role = str(entry.get("role") or entry.get("author") or "entry").title()
            parts = entry.get("parts")
            if isinstance(parts, list):
                body = "\n".join(
                    p["text"].strip() if isinstance(p, dict) and isinstance(p.get("text"), str) else str(p).strip()
                    for p in parts
                    if p
                ).strip()
            else:
                body = str(entry.get("text") or entry.get("content") or "").strip()
            if body:
                lines.append(f"## {role}")
                lines.append(body)
                lines.append("")
        if len(lines) > 2:
            return title, "\n".join(lines).strip() + "\n"

    # Format B: prompt/response pairs
    if item.get("prompt") or item.get("response"):
        if item.get("prompt"):
            lines.extend(["## User", str(item["prompt"]).strip(), ""])
        if item.get("response"):
            lines.extend(["## Assistant", str(item["response"]).strip(), ""])
        return title, "\n".join(lines).strip() + "\n"

    # Format C: Google Takeout MyActivity style
    if item.get("safeHtmlItem") or item.get("time"):
        if item.get("time"):
            lines.append(f"- **Time:** {item['time']}")
            lines.append("")
        safe_items = item.get("safeHtmlItem")
        if isinstance(safe_items, list):
            for sh in safe_items:
                if isinstance(sh, dict) and sh.get("html"):
                    plain = re.sub(r"<[^>]+>", " ", str(sh["html"]))
                    plain = re.sub(r"\s+", " ", plain).strip()
                    if plain:
                        lines.append(plain)
                        lines.append("")
        return title, "\n".join(lines).strip() + "\n"

    # Fallback: dump structured JSON nicely
    lines.append("```json")
    lines.append(json.dumps(item, indent=2, ensure_ascii=False))
    lines.append("```")
    return title, "\n".join(lines).strip() + "\n"


def _parse_json_export(raw_text: str, stem: str) -> list[tuple[str, str, str]]:
    """Return list of (slug, title, markdown_body) from JSON export payload."""
    data = json.loads(raw_text)
    entries: list[tuple[str, str, str]] = []

    if isinstance(data, list):
        items = [x for x in data if isinstance(x, dict)]
        if items and any("mapping" in x for x in items):
            for idx, conv in enumerate(items):
                title, md = _extract_chatgpt_conversation(conv, idx)
                slug = f"{_slugify(title)}-{idx + 1}" if len(items) > 1 else _slugify(title)
                entries.append((slug, title, md))
            return entries
        if items:
            for idx, item in enumerate(items):
                title, md = _extract_gemini_item(item, idx)
                slug = f"{_slugify(title)}-{idx + 1}" if len(items) > 1 else _slugify(title)
                entries.append((slug, title, md))
            return entries

    if isinstance(data, dict):
        if isinstance(data.get("conversations"), list):
            items = [x for x in data["conversations"] if isinstance(x, dict)]
            for idx, conv in enumerate(items):
                if "mapping" in conv:
                    title, md = _extract_chatgpt_conversation(conv, idx)
                else:
                    title, md = _extract_gemini_item(conv, idx)
                slug = f"{_slugify(title)}-{idx + 1}" if len(items) > 1 else _slugify(title)
                entries.append((slug, title, md))
            return entries
        if "mapping" in data:
            title, md = _extract_chatgpt_conversation(data, 0)
            return [(_slugify(title, _slugify(stem)), title, md)]
        title, md = _extract_gemini_item(data, 0)
        return [(_slugify(title, _slugify(stem)), title, md)]

    # Scalar/other JSON fallback
    title = stem.replace("_", " ").title()
    md = f"# {title}\n\n```json\n{json.dumps(data, indent=2, ensure_ascii=False)}\n```\n"
    return [(_slugify(stem), title, md)]


def import_memory_payload(
    filename: str,
    raw_bytes: bytes,
    vault: VaultFS | None = None,
    database: GatewayDB | None = None,
) -> dict[str, Any]:
    """Import `.md`, `.txt`, or `.json` memory exports into `vault/imported/<slug>.md`,
    commit to `vault/.git`, and index into FTS5 + 1536d vectors."""
    v = vault or default_vault
    target_db = database or default_db

    safe_name = Path(filename or "note.txt").name
    suffix = Path(safe_name).suffix.lower()
    stem = Path(safe_name).stem
    if suffix not in {".md", ".txt", ".json"}:
        raise ValueError("Unsupported file type. Upload .md, .txt, or .json.")

    text = raw_bytes.decode("utf-8", errors="replace").strip()
    if not text:
        raise ValueError("Uploaded file is empty.")

    docs_to_write: list[tuple[str, str, str]] = []
    if suffix == ".json":
        docs_to_write = _parse_json_export(text, stem)
    else:
        title = stem.replace("_", " ").replace("-", " ").title()
        first_line = text.splitlines()[0].strip()
        if first_line.startswith("#"):
            title = first_line.lstrip("#").strip() or title
            body = text
        else:
            body = f"# {title}\n\n{text}\n"
        docs_to_write = [(_slugify(stem), title, body)]

    imported_paths: list[str] = []
    for slug, title, body in docs_to_write:
        rel_path = f"imported/{slug}.md"
        doc = v.write_doc(
            rel_path,
            body,
            meta_updates={
                "category": "imported",
                "title": title,
                "always_include": False,
                "source_file": safe_name,
            },
            commit_message=None,
        )
        index_vault_document(doc, target_db)
        imported_paths.append(doc.rel_path)

    if imported_paths:
        v.commit_all(f"import: added {len(imported_paths)} file(s) from {safe_name}")

    return {"imported_files": imported_paths, "count": len(imported_paths)}
