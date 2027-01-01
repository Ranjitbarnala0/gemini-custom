from __future__ import annotations

from dataclasses import dataclass, field
from datetime import datetime, timezone
from typing import Any

from app.config import PRESET_BUDGETS
from app.core.db import GatewayDB, db as default_db
from app.memory.recall_scout import RecallScout, recall_scout as default_scout
from app.memory.vault_fs import VaultDocument, VaultFS, estimate_tokens, vault_fs as default_vault
from app.soul.constitution import infer_register
from app.soul.temperaments import compile_soul_instruction


@dataclass
class CompiledContext:
    system_instruction: str          # Zone 0
    prefix_dossier: str              # Zones 1 + 2 + 3 (byte-stable prefix!)
    history_messages: list[dict[str, str]]  # Zone 4 verbatim DAG turns
    recall_injection: str            # Zone 5 dynamic Recall Scout block
    user_prompt: str                 # Current user prompt
    flat_prompt: str                 # Complete single-blob prompt for CLI subscription bridges
    register: str
    reasoning_effort: str = "high"
    manifest: dict[str, Any] = field(default_factory=dict)


class ContextCompiler:
    """Deterministic 6-Zone Prefix-Cached 1M Context Compiler.

    Guarantees:
    - Zone 0 (Soul) + Zone 1 (Core Identity/Bond) + Zone 2 (Project/Pinned Dossiers) stay sorted & byte-stable.
    - Zone 3 (Turn #1 Genesis + User-Pinned Messages + session_state.md) is NEVER evicted.
    - Zone 4 holds verbatim raw conversation turns up to preset budget.
    - Zone 5 appends dynamic Recall Scout dossiers right before the current prompt so earlier KV cache stays intact.
    """

    def __init__(
        self,
        vault: VaultFS | None = None,
        database: GatewayDB | None = None,
        scout: RecallScout | None = None,
    ) -> None:
        self.vault = vault or default_vault
        self.db = database or default_db
        self.scout = scout or default_scout

    async def compile(
        self,
        conversation_id: str,
        parent_node_id: str | None,
        user_prompt: str,
        temperament_id: str = "kindred",
        density_preset: str = "dense_600k",
        project_slug: str | None = None,
        pinned_vault_files: list[str] | None = None,
        custom_soul_vector: dict[str, Any] | None = None,
        reasoning_effort: str = "high",
        provider: str = "google-sub",
    ) -> CompiledContext:
        budget = PRESET_BUDGETS.get(density_preset, PRESET_BUDGETS["dense_600k"])
        total_cap = budget["total"]
        z12_cap = budget["z12"]
        z3_cap = budget["z3"]
        z5_cap = budget["z5"]

        register = infer_register(user_prompt)

        # ---- ZONE 0: Soul & Linguistic Constitution ----
        z0_text = compile_soul_instruction(temperament_id, register, custom_soul_vector)
        z0_tokens = estimate_tokens(z0_text)

        # Load all Vault Markdown documents deterministically sorted by file_id
        all_docs = [d for d in self.vault.list_markdown_files() if not d.rel_path.startswith("sessions/")]
        all_docs.sort(key=lambda d: d.file_id)

        manifest_files: list[dict[str, Any]] = []
        included_paths: set[str] = set()

        # ---- ZONE 1: Core Identity, Companion Bond & Habits (FULL FILES) ----
        z1_parts: list[str] = []
        z1_tokens = 0
        for doc in all_docs:
            if doc.always_include and z1_tokens + doc.token_count <= z12_cap:
                z1_parts.append(f'<core_identity title="{doc.title}" path="{doc.rel_path}">\n{doc.body.strip()}\n</core_identity>')
                z1_tokens += doc.token_count
                included_paths.add(doc.rel_path)
                manifest_files.append(
                    {"path": doc.rel_path, "title": doc.title, "zone": 1, "tokens": doc.token_count, "reason": "always_include"}
                )

        # ---- ZONE 2: Active Project & User-Pinned Dossiers (FULL FILES) ----
        pinned_set = set(pinned_vault_files or [])
        z2_parts: list[str] = []
        z2_tokens = 0
        for doc in all_docs:
            if doc.rel_path in included_paths:
                continue
            matches_project = bool(project_slug and doc.project_slug == project_slug)
            matches_pin = doc.rel_path in pinned_set or doc.file_id in pinned_set
            if (matches_project or matches_pin) and (z1_tokens + z2_tokens + doc.token_count <= z12_cap):
                reason = "user_pinned" if matches_pin else "active_project"
                z2_parts.append(f'<project_dossier title="{doc.title}" path="{doc.rel_path}">\n{doc.body.strip()}\n</project_dossier>')
                z2_tokens += doc.token_count
                included_paths.add(doc.rel_path)
                manifest_files.append(
                    {"path": doc.rel_path, "title": doc.title, "zone": 2, "tokens": doc.token_count, "reason": reason}
                )

        # ---- ZONE 3: Non-Evictable Genesis Anchor + Pinned Messages + session_state.md ----
        lineage = self.db.get_branch_lineage(conversation_id, parent_node_id)
        z3_parts: list[str] = []
        z3_tokens = 0
        genesis_locked = False
        genesis_node_id: str | None = None

        if lineage:
            # Always lock Turn #1 Genesis
            genesis = next((n for n in lineage if n.get("is_genesis")), lineage[0])
            genesis_node_id = genesis["id"]
            genesis_locked = True
            gen_block = f'<genesis_anchor locked="true">\n{genesis["content_md"]}\n</genesis_anchor>'
            gen_tok = estimate_tokens(gen_block)
            z3_parts.append(gen_block)
            z3_tokens += gen_tok

            # Include all user-pinned messages inside this branch
            for node in lineage:
                if node["id"] == genesis_node_id:
                    continue
                if node.get("is_pinned"):
                    pin_block = f'<pinned_anchor turn="{node["turn_index"]}" role="{node["role"]}">\n{node["content_md"]}\n</pinned_anchor>'
                    pt = estimate_tokens(pin_block)
                    if z3_tokens + pt <= z3_cap:
                        z3_parts.append(pin_block)
                        z3_tokens += pt

        # Include live session_state.md ledger if present
        state_rel = f"sessions/{conversation_id}.state.md"
        try:
            state_doc = self.vault.read_doc(state_rel)
            if state_doc.body.strip() and z3_tokens + state_doc.token_count <= z3_cap:
                z3_parts.append(f'<session_ledger path="{state_rel}">\n{state_doc.body.strip()}\n</session_ledger>')
                z3_tokens += state_doc.token_count
                manifest_files.append(
                    {"path": state_rel, "title": "Session State Ledger", "zone": 3, "tokens": state_doc.token_count, "reason": "session_state"}
                )
        except FileNotFoundError:
            pass

        # ---- ZONE 4: Verbatim Active DAG Branch History ----
        prompt_tokens = estimate_tokens(user_prompt)
        z4_budget = max(0, total_cap - (z0_tokens + z1_tokens + z2_tokens + z3_tokens + z5_cap + prompt_tokens))

        # Keep most recent verbatim turns that fit inside z4_budget; never drop genesis (already anchored in Zone 3!)
        kept_reverse: list[dict[str, str]] = []
        z4_tokens = 0
        archived_turns = 0
        for node in reversed(lineage):
            text = node["content_md"]
            ntok = estimate_tokens(text)
            if z4_tokens + ntok <= z4_budget:
                kept_reverse.append({"role": node["role"], "content": text, "turn_index": str(node["turn_index"])})
                z4_tokens += ntok
            else:
                archived_turns += 1
        history_messages = list(reversed(kept_reverse))

        if archived_turns > 0:
            history_messages.insert(
                0,
                {
                    "role": "system",
                    "content": (
                        f"[ARCHIVAL NOTICE: {archived_turns} older middle turn(s) exceed preset '{density_preset}' "
                        f"and remain stored verbatim in SQLite. Turn #1 Genesis is safely locked in Zone 3 above. "
                        f"Call `search_current_chat` or `read_current_chat_turns` to inspect any archived quote.]"
                    ),
                },
            )

        # ---- ZONE 5: Dynamic Turn-Specific Active Recall Injection ----
        recent_tail = " ".join(m["content"][:200] for m in history_messages[-3:])
        recalled, recall_latency_ms = await self.scout.recall(
            prompt=user_prompt,
            recent_context=recent_tail,
            exclude_paths=included_paths,
            token_budget=z5_cap,
            conversation_id=conversation_id,
        )
        z5_parts: list[str] = []
        z5_tokens = 0
        for item in recalled:
            z5_parts.append(f'<recalled_memory title="{item.title}" path="{item.rel_path}">\n{item.content.strip()}\n</recalled_memory>')
            z5_tokens += item.token_count
            manifest_files.append(
                {
                    "path": item.rel_path,
                    "title": item.title,
                    "zone": 5,
                    "tokens": item.token_count,
                    "reason": item.reason,
                    "decision_score": item.decision_score,
                    "noul": item.noul_prob,
                }
            )

        timestamp_line = f"[LOCAL TIME: {datetime.now(timezone.utc).strftime('%Y-%m-%d %H:%M UTC')} | REGISTER: {register}]"
        recall_injection = ("\n\n".join(z5_parts) + "\n\n" + timestamp_line) if z5_parts else timestamp_line

        prefix_sections: list[str] = []
        if z1_parts:
            prefix_sections.append("\n\n".join(z1_parts))
        if z2_parts:
            prefix_sections.append("\n\n".join(z2_parts))
        if z3_parts:
            prefix_sections.append("\n\n".join(z3_parts))
        prefix_dossier = "\n\n".join(prefix_sections)

        # Build single flat prompt for official subscription CLI adapters (agy / codex)
        flat_parts = [z0_text]
        if prefix_dossier:
            flat_parts.append(prefix_dossier)
        if history_messages:
            hist_lines = ["<conversation_history>"]
            for m in history_messages:
                hist_lines.append(f"{m['role'].upper()}:\n{m['content']}")
            hist_lines.append("</conversation_history>")
            flat_parts.append("\n\n".join(hist_lines))
        if recall_injection:
            flat_parts.append(f"<dynamic_recall>\n{recall_injection}\n</dynamic_recall>")
        flat_parts.append(f"<current_user_message>\n{user_prompt}\n</current_user_message>")

        clean_effort = (reasoning_effort or "high").strip().lower()
        if clean_effort not in {"none", "low", "medium", "high", "xhigh"}:
            clean_effort = "high"
        if provider in {"google-sub", "openai-sub"}:
            if clean_effort == "none":
                flat_parts.append(
                    "[Output format: Respond immediately and directly with your final answer without any reasoning preface.]"
                )
            else:
                depth_hint = {
                    "low": "2-3 concise reasoning bullets",
                    "medium": "clear, structured key deductions",
                    "high": "thorough step-by-step analysis and edge-case checks",
                    "xhigh": "deep first-principles reasoning, verification, and edge-case analysis",
                }[clean_effort]
                flat_parts.append(
                    "[Reasoning format: Start your response on line 1 with `:::reasoning`, write "
                    f"{depth_hint} as concise bullet points, close the block on its own line with `:::end_reasoning`, "
                    "and then immediately write your final answer.]"
                )

        flat_prompt = "\n\n".join(flat_parts)

        total_tokens = z0_tokens + z1_tokens + z2_tokens + z3_tokens + z4_tokens + z5_tokens + prompt_tokens
        cacheable_tokens = z0_tokens + z1_tokens + z2_tokens + z3_tokens + max(0, z4_tokens - (estimate_tokens(history_messages[-1]["content"]) if history_messages else 0))
        cache_hit_pct = round((cacheable_tokens / max(1, total_tokens)) * 100.0, 1) if lineage else 0.0

        manifest = {
            "preset": density_preset,
            "total_tokens": total_tokens,
            "preset_cap": total_cap,
            "cached_tokens_est": cacheable_tokens,
            "cache_hit_pct": cache_hit_pct,
            "recall_latency_ms": recall_latency_ms,
            "register": register,
            "reasoning_effort": clean_effort,
            "zones": {
                "z0_soul": z0_tokens,
                "z1_identity": z1_tokens,
                "z2_projects": z2_tokens,
                "z3_genesis": z3_tokens,
                "z4_history": z4_tokens,
                "z5_recall": z5_tokens,
                "prompt": prompt_tokens,
            },
            "genesis_locked": genesis_locked,
            "archived_turns": archived_turns,
            "vault_files": manifest_files,
        }

        return CompiledContext(
            system_instruction=z0_text,
            prefix_dossier=prefix_dossier,
            history_messages=history_messages,
            recall_injection=recall_injection,
            user_prompt=user_prompt,
            flat_prompt=flat_prompt,
            register=register,
            reasoning_effort=clean_effort,
            manifest=manifest,
        )


context_compiler = ContextCompiler()
