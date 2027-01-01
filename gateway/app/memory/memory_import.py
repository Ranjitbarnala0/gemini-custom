from __future__ import annotations

import io
import json
import re
import zipfile
from pathlib import Path
from typing import Any

from app.core.db import GatewayDB, db as default_db
from app.memory.recall_scout import index_vault_document
from app.memory.vault_fs import VaultFS, vault_fs as default_vault

_SLUG_RE = re.compile(r"[^a-z0-9]+")
_MD_HEADING_RE = re.compile(r"(?m)^\s*#{1,6}\s+(.*?)\s*#*\s*$")
_FRONTMATTER_RE = re.compile(r"\A---\r?\n[\s\S]*?\r?\n---\r?\n*")

_IDENTITY_RE = re.compile(
    r"\b(my name|i am|i'm a|i live|born|career|role|background|values?|goals?|identity|who i am|education|degree|skills?)\b",
    re.IGNORECASE,
)
_BOND_RE = re.compile(
    r"\b(tone|style|speak|talk to me|humor|pushback|fluff|sycophancy|companion|warmth|honest|personality|communication|direct|concise)\b",
    re.IGNORECASE,
)
_HABITS_RE = re.compile(
    r"\b(workflow|laptop|desktop|pc|windows|phone|android|hyperos|miui|oneui|ide|keyboard|habit|routine|daily|schedule|git|gradle|uv|tailscale|setup|device|hardware)\b",
    re.IGNORECASE,
)
_PROJECT_RE = re.compile(
    r"\b(project|architecture|spec|endpoint|api|database|schema|kotlin|compose|fastapi|gateway|apk|release|roadmap|milestone)\b",
    re.IGNORECASE,
)

_MAX_ZIP_FILES = 50
_MAX_ZIP_TOTAL_BYTES = 25 * 1024 * 1024


def _slugify(value: str, fallback: str = "imported-note") -> str:
    slug = _SLUG_RE.sub("-", (value or "").lower()).strip("-")
    return slug[:64] or fallback


def _strip_hashtag_headers(text: str) -> str:
    """Convert raw Markdown # / ## / ### headings into clean human-readable lines."""
    clean = _FRONTMATTER_RE.sub("", text or "")
    lines: list[str] = []
    for line in clean.splitlines():
        m = _MD_HEADING_RE.match(line)
        if m:
            heading = m.group(1).strip()
            if heading:
                lines.append(heading if heading.endswith(":") else heading)
        else:
            lines.append(line)
    return re.sub(r"\n{3,}", "\n\n", "\n".join(lines)).strip()


def _extract_fact_lines(text: str) -> list[str]:
    clean = _strip_hashtag_headers(text)
    facts: list[str] = []
    for raw_line in clean.splitlines():
        ln = raw_line.strip()
        if not ln or ln.startswith("```"):
            continue
        ln = re.sub(r"^[-*•]\s+", "", ln).strip()
        if len(ln) < 12 or len(ln) > 360:
            continue
        if ln.lower() in {"user", "assistant", "system", "tool"}:
            continue
        facts.append(ln)
    return facts


def _classify_fact(line: str) -> str:
    scores = {
        "00_CORE_IDENTITY.md": len(_IDENTITY_RE.findall(line)),
        "01_COMPANION_BOND.md": len(_BOND_RE.findall(line)),
        "02_HABITS_AND_WORKFLOWS.md": len(_HABITS_RE.findall(line)),
    }
    best_path, best_score = max(scores.items(), key=lambda kv: kv[1])
    if best_score > 0:
        return best_path
    if _PROJECT_RE.search(line):
        return "domains/project_notes.md"
    return "domains/imported_context.md"


def _weave_facts_into_vault(
    facts: list[str],
    source_label: str,
    vault: VaultFS,
    database: GatewayDB,
) -> tuple[list[str], int]:
    """Deduplicate and append classified facts cleanly into organized Vault dossiers."""
    buckets: dict[str, list[str]] = {}
    for f in facts:
        target = _classify_fact(f)
        buckets.setdefault(target, []).append(f)

    touched: list[str] = []
    total_added = 0
    for rel_path, new_lines in buckets.items():
        try:
            doc = vault.read_doc(rel_path)
            existing_body = _strip_hashtag_headers(doc.body)
            existing_meta = dict(doc.meta)
        except FileNotFoundError:
            title = (
                "Project Notes"
                if "project_notes" in rel_path
                else ("Imported Personal Notes" if "imported_context" in rel_path else Path(rel_path).stem.replace("_", " ").title())
            )
            existing_body = f"{title}\n"
            existing_meta = {
                "category": "domain" if rel_path.startswith("domains/") else "identity",
                "title": title,
                "always_include": rel_path in {"00_CORE_IDENTITY.md", "01_COMPANION_BOND.md", "02_HABITS_AND_WORKFLOWS.md"},
            }

        existing_lower = existing_body.lower()
        additions: list[str] = []
        seen_batch: set[str] = set()
        for line in new_lines:
            norm = re.sub(r"\s+", " ", line.lower()).strip(" .")
            if len(norm) < 10 or norm in seen_batch or norm in existing_lower:
                continue
            seen_batch.add(norm)
            additions.append(f"- {line}")

        if not additions:
            continue

        section_header = f"Added from {source_label}:"
        if section_header.lower() in existing_lower:
            updated_body = existing_body.rstrip() + "\n" + "\n".join(additions) + "\n"
        else:
            updated_body = existing_body.rstrip() + "\n\n" + section_header + "\n" + "\n".join(additions) + "\n"

        written = vault.write_doc(
            rel_path,
            updated_body,
            meta_updates=existing_meta,
            commit_message=None,
        )
        index_vault_document(written, database)
        touched.append(written.rel_path)
        total_added += len(additions)

    return touched, total_added


def organize_memory_text(
    raw_text: str,
    source_label: str = "Direct Memory Paste",
    vault: VaultFS | None = None,
    database: GatewayDB | None = None,
) -> dict[str, Any]:
    """Clean, classify, deduplicate, and weave pasted memory notes directly into Vault dossiers."""
    v = vault or default_vault
    target_db = database or default_db

    text = (raw_text or "").strip()
    if not text:
        raise ValueError("Memory text is empty.")

    facts = _extract_fact_lines(text)
    if not facts:
        clean = _strip_hashtag_headers(text)
        facts = [clean[:350]] if clean else []

    touched, added = _weave_facts_into_vault(facts, source_label, v, target_db)
    if touched:
        v.commit_all(f"organize: wove {added} fact(s) from {source_label}")
    return {
        "organized_dossiers": touched,
        "facts_woven": added,
        "source_label": source_label,
    }


def _extract_chatgpt_conversation(conv: dict[str, Any], index: int) -> tuple[str, str]:
    title = str(conv.get("title") or f"ChatGPT Conversation {index + 1}").strip()
    lines = [title, ""]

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
            text = _strip_hashtag_headers("\n\n".join(text_chunks).strip())
            if not text:
                continue
            ts = float(msg.get("create_time") or 0.0)
            nodes.append((ts, role, text))
        nodes.sort(key=lambda item: item[0])
        for _ts, role, text in nodes:
            lines.append(f"{role.title()}:")
            lines.append(text)
            lines.append("")
        return title, "\n".join(lines).strip() + "\n"

    messages = conv.get("messages")
    if isinstance(messages, list):
        for msg in messages:
            if not isinstance(msg, dict):
                continue
            role = str(msg.get("role") or "message").title()
            content = msg.get("content") or msg.get("text") or ""
            if isinstance(content, str) and content.strip():
                lines.append(f"{role}:")
                lines.append(_strip_hashtag_headers(content))
                lines.append("")
    return title, "\n".join(lines).strip() + "\n"


def _extract_gemini_item(item: dict[str, Any], index: int) -> tuple[str, str]:
    title = str(item.get("title") or item.get("name") or f"Gemini Export {index + 1}").strip()
    lines = [title, ""]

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
                lines.append(f"{role}:")
                lines.append(_strip_hashtag_headers(body))
                lines.append("")
        if len(lines) > 2:
            return title, "\n".join(lines).strip() + "\n"

    if item.get("prompt") or item.get("response"):
        if item.get("prompt"):
            lines.extend(["User:", _strip_hashtag_headers(str(item["prompt"])), ""])
        if item.get("response"):
            lines.extend(["Assistant:", _strip_hashtag_headers(str(item["response"])), ""])
        return title, "\n".join(lines).strip() + "\n"

    if item.get("safeHtmlItem") or item.get("time"):
        if item.get("time"):
            lines.append(f"Time: {item['time']}")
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

    lines.append(json.dumps(item, indent=2, ensure_ascii=False))
    return title, "\n".join(lines).strip() + "\n"


def _parse_json_export(raw_text: str, stem: str) -> list[tuple[str, str, str]]:
    data = json.loads(raw_text)
    entries: list[tuple[str, str, str]] = []

    if isinstance(data, list):
        items = [x for x in data if isinstance(x, dict)]
        if items and any("mapping" in x for x in items):
            for idx, conv in enumerate(items):
                title, body = _extract_chatgpt_conversation(conv, idx)
                slug = f"{_slugify(title)}-{idx + 1}" if len(items) > 1 else _slugify(title)
                entries.append((slug, title, body))
            return entries
        if items:
            for idx, item in enumerate(items):
                title, body = _extract_gemini_item(item, idx)
                slug = f"{_slugify(title)}-{idx + 1}" if len(items) > 1 else _slugify(title)
                entries.append((slug, title, body))
            return entries

    if isinstance(data, dict):
        if isinstance(data.get("conversations"), list):
            items = [x for x in data["conversations"] if isinstance(x, dict)]
            for idx, conv in enumerate(items):
                if "mapping" in conv:
                    title, body = _extract_chatgpt_conversation(conv, idx)
                else:
                    title, body = _extract_gemini_item(conv, idx)
                slug = f"{_slugify(title)}-{idx + 1}" if len(items) > 1 else _slugify(title)
                entries.append((slug, title, body))
            return entries
        if "mapping" in data:
            title, body = _extract_chatgpt_conversation(data, 0)
            return [(_slugify(title, _slugify(stem)), title, body)]
        title, body = _extract_gemini_item(data, 0)
        return [(_slugify(title, _slugify(stem)), title, body)]

    title = stem.replace("_", " ").title()
    return [(_slugify(stem), title, f"{title}\n\n{json.dumps(data, indent=2, ensure_ascii=False)}\n")]


def _parse_single_text_or_json(filename: str, raw_bytes: bytes) -> list[tuple[str, str, str]]:
    safe_name = Path(filename or "note.txt").name
    suffix = Path(safe_name).suffix.lower()
    stem = Path(safe_name).stem
    text = raw_bytes.decode("utf-8", errors="replace").strip()
    if not text:
        return []
    if suffix == ".json":
        return _parse_json_export(text, stem)
    title = stem.replace("_", " ").replace("-", " ").title()
    first_line = text.splitlines()[0].strip()
    if first_line.startswith("#"):
        title = first_line.lstrip("#").strip() or title
    clean_body = _strip_hashtag_headers(text)
    if not clean_body.lower().startswith(title.lower()):
        clean_body = f"{title}\n\n{clean_body}\n"
    return [(_slugify(stem), title, clean_body)]


def import_memory_payload(
    filename: str,
    raw_bytes: bytes,
    vault: VaultFS | None = None,
    database: GatewayDB | None = None,
    auto_organize: bool = True,
) -> dict[str, Any]:
    """Import `.md`, `.txt`, `.json`, or `.zip` memory exports into clean hashtag-free Vault dossiers,
    intelligently weave facts into Core Identity / Companion Bond / Habits / Domains,
    commit to `vault/.git`, and re-index FTS5 + 1536d vectors."""
    v = vault or default_vault
    target_db = database or default_db

    safe_name = Path(filename or "note.txt").name
    suffix = Path(safe_name).suffix.lower()
    if suffix not in {".md", ".txt", ".json", ".zip"}:
        raise ValueError("Unsupported file type. Upload .md, .txt, .json, or .zip.")

    docs_to_write: list[tuple[str, str, str]] = []
    if suffix == ".zip":
        total_read = 0
        with zipfile.ZipFile(io.BytesIO(raw_bytes)) as zf:
            members = [m for m in zf.infolist() if not m.is_dir() and Path(m.filename).suffix.lower() in {".md", ".txt", ".json"}][:_MAX_ZIP_FILES]
            for info in members:
                if total_read + info.file_size > _MAX_ZIP_TOTAL_BYTES:
                    break
                data = zf.read(info)
                total_read += len(data)
                try:
                    docs_to_write.extend(_parse_single_text_or_json(info.filename, data))
                except Exception:
                    continue
        if not docs_to_write:
            raise ValueError("No readable .md, .txt, or .json files found inside the archive.")
    else:
        docs_to_write = _parse_single_text_or_json(safe_name, raw_bytes)
        if not docs_to_write:
            raise ValueError("Uploaded file is empty.")

    imported_paths: list[str] = []
    all_facts: list[str] = []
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
        if auto_organize:
            all_facts.extend(_extract_fact_lines(body))

    organized_dossiers: list[str] = []
    facts_woven = 0
    if auto_organize and all_facts:
        # Weave only lines matching clear personal/bond/habit/project signals so casual chat doesn't bloat Zone 1
        signal_facts = [
            ln for ln in all_facts
            if _IDENTITY_RE.search(ln) or _BOND_RE.search(ln) or _HABITS_RE.search(ln)
        ]
        if signal_facts:
            organized_dossiers, facts_woven = _weave_facts_into_vault(
                signal_facts[:40], safe_name, v, target_db
            )

    if imported_paths or organized_dossiers:
        v.commit_all(
            f"import: {len(imported_paths)} dossier(s) from {safe_name} (woven {facts_woven} facts)"
        )

    return {
        "imported_files": imported_paths,
        "organized_dossiers": organized_dossiers,
        "facts_woven": facts_woven,
        "count": len(imported_paths),
    }
