from __future__ import annotations

import hashlib
import json
import math
import os
import re
import subprocess
from dataclasses import dataclass
from datetime import datetime, timezone
from pathlib import Path
from typing import Any

import yaml

from app.config import settings


def estimate_tokens(text: str) -> int:
    """Fast deterministic token estimator (~3.7 chars/token for mixed prose/code)."""
    if not text:
        return 0
    return max(1, math.ceil(len(text) / 3.7))


@dataclass
class VaultDocument:
    rel_path: str
    file_id: str
    category: str
    title: str
    always_include: bool
    project_slug: str
    token_count: int
    confidence: float
    updated_at: str
    source_conversations: list[str]
    body: str
    raw_content: str
    meta: dict[str, Any]


def _parse_frontmatter(raw: str, fallback_rel: str) -> tuple[dict[str, Any], str]:
    if raw.startswith("---\n") or raw.startswith("---\r\n"):
        parts = re.split(r"\r?\n---\r?\n", raw, maxsplit=1)
        if len(parts) == 2:
            header = parts[0].split("\n", 1)[1] if "\n" in parts[0] else ""
            try:
                loaded = yaml.safe_load(header) or {}
                if isinstance(loaded, dict):
                    return loaded, parts[1]
            except yaml.YAMLError:
                pass
    slug = Path(fallback_rel).stem
    return {"file_id": slug, "title": slug.replace("_", " ").title()}, raw


def _serialize_frontmatter(meta: dict[str, Any], body: str) -> str:
    dumped = yaml.safe_dump(meta, sort_keys=False, allow_unicode=True).strip()
    return f"---\n{dumped}\n---\n\n{body.lstrip()}"


class VaultFS:
    """Git-backed, path-traversal-safe multi-file Living Memory Vault manager."""

    def __init__(self, root: Path | None = None) -> None:
        self.root = (root or settings.vault_dir).resolve()
        self.root.mkdir(parents=True, exist_ok=True)
        self._ensure_git()

    def _ensure_git(self) -> None:
        if not (self.root / ".git").exists():
            self._git(["init", "-b", "main"])
            self._git(["config", "user.name", "Mnemosyne Weaver"])
            self._git(["config", "user.email", "weaver@geminicustom.local"])

    def _git(self, args: list[str]) -> str:
        try:
            proc = subprocess.run(
                ["git", *args],
                cwd=str(self.root),
                capture_output=True,
                text=True,
                encoding="utf-8",
                errors="replace",
                timeout=15,
            )
            return proc.stdout.strip()
        except Exception:
            return ""

    def resolve_safe(self, rel_path: str) -> Path:
        clean = rel_path.replace("\\", "/").lstrip("/")
        if ".." in Path(clean).parts or clean.startswith(".git"):
            raise ValueError(f"Unsafe vault path rejected: {rel_path}")
        candidate = (self.root / clean).resolve()
        if candidate != self.root and self.root not in candidate.parents:
            raise ValueError(f"Path escapes vault root: {rel_path}")
        return candidate

    def list_markdown_files(self) -> list[VaultDocument]:
        docs: list[VaultDocument] = []
        for path in sorted(self.root.rglob("*.md")):
            if ".git" in path.parts:
                continue
            rel = path.relative_to(self.root).as_posix()
            try:
                docs.append(self.read_doc(rel))
            except Exception:
                continue
        return docs

    def read_doc(self, rel_path: str) -> VaultDocument:
        path = self.resolve_safe(rel_path)
        if not path.exists():
            raise FileNotFoundError(f"Vault file not found: {rel_path}")
        raw = path.read_text(encoding="utf-8")
        meta, body = _parse_frontmatter(raw, rel_path)
        clean_rel = path.relative_to(self.root).as_posix()
        tok = estimate_tokens(body)
        return VaultDocument(
            rel_path=clean_rel,
            file_id=str(meta.get("file_id") or hashlib.sha1(clean_rel.encode()).hexdigest()[:12]),
            category=str(meta.get("category") or self._infer_category(clean_rel)),
            title=str(meta.get("title") or Path(clean_rel).stem.replace("_", " ").title()),
            always_include=bool(meta.get("always_include", False)),
            project_slug=str(meta.get("project_slug") or ""),
            token_count=tok,
            confidence=float(meta.get("confidence", 0.9)),
            updated_at=str(meta.get("updated_at") or datetime.now(timezone.utc).isoformat()),
            source_conversations=list(meta.get("source_conversations") or []),
            body=body,
            raw_content=raw,
            meta=meta,
        )

    def _infer_category(self, rel_path: str) -> str:
        top = rel_path.split("/", 1)[0]
        if top in {"projects", "domains", "people", "episodic", "sessions"}:
            return top.rstrip("s") if top != "episodic" else "episodic"
        if "identity" in rel_path.lower():
            return "identity"
        if "bond" in rel_path.lower():
            return "bond"
        return "habits"

    def write_doc(
        self,
        rel_path: str,
        body: str,
        meta_updates: dict[str, Any] | None = None,
        commit_message: str | None = None,
    ) -> VaultDocument:
        path = self.resolve_safe(rel_path)
        path.parent.mkdir(parents=True, exist_ok=True)
        existing_meta: dict[str, Any] = {}
        if path.exists():
            existing_meta, _ = _parse_frontmatter(path.read_text(encoding="utf-8"), rel_path)
        merged = {**existing_meta, **(meta_updates or {})}
        clean_rel = path.relative_to(self.root).as_posix()
        merged.setdefault("file_id", hashlib.sha1(clean_rel.encode()).hexdigest()[:12])
        merged.setdefault("category", self._infer_category(clean_rel))
        merged.setdefault("title", Path(clean_rel).stem.replace("_", " ").title())
        merged.setdefault("always_include", False)
        merged.setdefault("project_slug", "")
        merged["token_count"] = estimate_tokens(body)
        merged["updated_at"] = datetime.now(timezone.utc).isoformat()
        content = _serialize_frontmatter(merged, body)

        # Atomic write: temp -> fsync -> replace
        tmp_path = path.with_suffix(path.suffix + ".tmp")
        with open(tmp_path, "w", encoding="utf-8", newline="\n") as fh:
            fh.write(content)
            fh.flush()
            os.fsync(fh.fileno())
        os.replace(tmp_path, path)

        if commit_message:
            self.commit_all(commit_message)
        return self.read_doc(clean_rel)

    def delete_doc(self, rel_path: str, commit_message: str | None = None) -> None:
        path = self.resolve_safe(rel_path)
        if path.exists():
            path.unlink()
            if commit_message:
                self.commit_all(commit_message)

    def append_jsonl(self, rel_path: str, record: dict[str, Any]) -> None:
        path = self.resolve_safe(rel_path)
        path.parent.mkdir(parents=True, exist_ok=True)
        with open(path, "a", encoding="utf-8", newline="\n") as fh:
            fh.write(json.dumps(record, ensure_ascii=False) + "\n")

    def read_jsonl(self, rel_path: str, limit: int = 200) -> list[dict[str, Any]]:
        path = self.resolve_safe(rel_path)
        if not path.exists():
            return []
        out: list[dict[str, Any]] = []
        for line in path.read_text(encoding="utf-8").splitlines():
            line = line.strip()
            if not line:
                continue
            try:
                out.append(json.loads(line))
            except json.JSONDecodeError:
                continue
        return out[-limit:]

    def read_custom_vocabulary(self) -> list[str]:
        path = self.resolve_safe("04_CUSTOM_VOCABULARY.json")
        if not path.exists():
            return []
        try:
            data = json.loads(path.read_text(encoding="utf-8"))
            if isinstance(data, list):
                return [str(x) for x in data][:1000]
        except Exception:
            pass
        return []

    def add_vocabulary_terms(self, terms: list[str]) -> None:
        current = self.read_custom_vocabulary()
        seen = {t.lower() for t in current}
        changed = False
        for t in terms:
            clean = t.strip()
            if len(clean) >= 3 and clean.lower() not in seen:
                current.append(clean)
                seen.add(clean.lower())
                changed = True
        if changed:
            path = self.resolve_safe("04_CUSTOM_VOCABULARY.json")
            path.write_text(json.dumps(current[:1000], indent=2, ensure_ascii=False) + "\n", encoding="utf-8")

    # ---------- Git Ops ----------

    def commit_all(self, message: str) -> str:
        self._git(["add", "-A"])
        status = self._git(["status", "--porcelain"])
        if status:
            self._git(["commit", "-m", message])
        return self.head_sha()

    def head_sha(self) -> str:
        return self._git(["rev-parse", "--short", "HEAD"]) or "initial"

    def git_log(self, rel_path: str | None = None, limit: int = 30) -> list[dict[str, str]]:
        args = ["log", f"-n{limit}", "--pretty=format:%h|%aI|%s"]
        if rel_path:
            args.extend(["--", rel_path.replace("\\", "/").lstrip("/")])
        raw = self._git(args)
        commits: list[dict[str, str]] = []
        for line in raw.splitlines():
            parts = line.split("|", 2)
            if len(parts) == 3:
                commits.append({"sha": parts[0], "date": parts[1], "message": parts[2]})
        return commits

    def git_diff(self, sha: str, rel_path: str | None = None) -> str:
        if not re.fullmatch(r"[0-9a-fA-F]{4,40}", sha):
            raise ValueError("Invalid commit SHA")
        args = ["show", "--stat", "--patch", sha]
        if rel_path:
            args.extend(["--", rel_path.replace("\\", "/").lstrip("/")])
        return self._git(args)

    def rollback_file(self, rel_path: str, sha: str) -> VaultDocument:
        if not re.fullmatch(r"[0-9a-fA-F]{4,40}", sha):
            raise ValueError("Invalid commit SHA")
        clean = rel_path.replace("\\", "/").lstrip("/")
        self.resolve_safe(clean)
        self._git(["checkout", sha, "--", clean])
        self.commit_all(f"rollback: restored {clean} to {sha}")
        return self.read_doc(clean)


vault_fs = VaultFS()
