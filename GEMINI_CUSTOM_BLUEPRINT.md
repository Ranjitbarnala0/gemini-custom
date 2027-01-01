# Gemini Custom — Production Architecture & Engineering Blueprint

> **Document Status:** Canonical Master Specification v2.0 (Supersedes legacy `nexus-native-android-unified-gateway-blueprint.md`)  
> **Application Name:** **Gemini Custom** (`com.ranjit.geminicustom`)  
> **Target Platforms:** Native Android Client (Android 12+ / API 31–36, 120Hz LTPO displays, HyperOS/MIUI/OneUI hardened) + Local Windows 11 Core Gateway over Tailscale WireGuard Mesh  
> **Core Engineering Standard:** 100% official sanctioned SDKs, zero undocumented cookie scraping, 1M-token prefix-cached dense memory, locked 120fps Jetpack Compose UI, Git-versioned multi-file Living Memory Vault, and grounded human-nature companionship.

---

## Table of Contents

1. [Executive Vision & Forensic Audit (What We Rip Out vs. What We Build)](#1-executive-vision--forensic-audit-what-we-rip-out-vs-what-we-build)
2. [End-to-End System Topology & Security Architecture](#2-end-to-end-system-topology--security-architecture)
3. [The Mnemosyne Maximum-Density Context & Living Memory Architecture](#3-the-mnemosyne-maximum-density-context--living-memory-architecture)
4. [Soul, Temperament & Companionship Engine (Beyond Synthetic AI Warmth)](#4-soul-temperament--companionship-engine-beyond-synthetic-ai-warmth)
5. [Unified Gateway Server & Durable Stream Protocol](#5-unified-gateway-server--durable-stream-protocol)
6. [Design Philosophy & Locked 120Hz Buttery-Smooth Android Architecture](#6-design-philosophy--locked-120hz-buttery-smooth-android-architecture)
7. [Tree-Structured Chat Engine (DAG), In-Chat Search & Mega-Thread Navigation](#7-tree-structured-chat-engine-dag-in-chat-search--mega-thread-navigation)
8. [Unkillable Android Runtime, Embedded Media Picker & Offline-First Outbox](#8-unkillable-android-runtime-embedded-media-picker--offline-first-outbox)
9. [Dual Voice Engine (Infinite Gapless Neural Reader + Full-Duplex Live Companion Call)](#9-dual-voice-engine-infinite-gapless-neural-reader--full-duplex-live-companion-call)
10. [Proactive Power-User UX Innovations](#10-proactive-power-user-ux-innovations)
11. [Complete Monorepo & Multi-Module Directory Map](#11-complete-monorepo--multi-module-directory-map)
12. [Engineering SLAs, Macrobenchmarks & Verification Matrix](#12-engineering-slas-macrobenchmarks--verification-matrix)
13. [6-Phase Production Build Roadmap](#13-6-phase-production-build-roadmap)

---

## 1. Executive Vision & Forensic Audit (What We Rip Out vs. What We Build)

**Gemini Custom** is built for a single uncompromising standard: a personal flagship AI workstation and companion on Android that outperforms the official consumer app in **memory depth, reasoning continuity, conversational humanity, searchability, multi-model power, and 120Hz tactile smoothness**.

### 1.1 Forensic Audit: Why Existing Solutions Break Real Workflows

1. **The Silent Context Amnesia Crisis (Why Old Models Felt Smarter):**  
   When Google introduced long-context frontier models like the historical 2.5 Pro era, power users experienced extraordinary continuity because applications fed most of the raw conversation directly into the model's context window. Modern consumer chat apps quietly optimize for serving cost by applying aggressive sliding-window truncation, lossy mid-chat auto-summarization, and shallow "memory" systems that store tiny disconnected 1-sentence bullet points (e.g., *"User likes dark mode."*). Even inside a `1,048,576`-token model, if the orchestration layer only feeds 12K tokens of compressed scraps, the model cannot reason over your real history, forgets Prompt #1 halfway through a deep thread, and loses the subtle thread of who you are.
2. **Why the Legacy Nexus Blueprint Must Be Ripped Out at the Root:**  
   Auditing `nexus-native-android-unified-gateway-blueprint.md` revealed six fatal architectural flaws that would have doomed reliability and user experience:
   - **Fragile Undocumented Scraping:** Relied on browser cookie extraction (`__Secure-1PSID`, `__Secure-1PSIDTS`), scraped `SNlM0e` tokens, internal `BardChatUi` / `batchexecute` RPCs, minimized Chrome CDP `:9222` automation, and undocumented `chatgpt.com/backend-api` routes. These break silently on every upstream deploy, trigger anti-abuse lockouts, and — worst of all — **trap the app inside the consumer web UI's hidden context truncation limits**, defeating the entire purpose of building a custom memory system.
   - **No Real Memory Architecture:** Offered only a single bullet point (*"Hook Slot: Custom Memory Middleware"*). No vault schema, no multi-file consolidation, no semantic/hybrid retrieval, no belief evolution tracking, no autonomous memory search tools, and no prefix-caching strategy.
   - **Zero Intra-Chat Search or Long-Thread Navigation:** Had global drawer FTS5 only. No search inside an active 300-turn thread, no turn minimap scrubber, no Genesis Turn #1 pinning, and no jump-to-match UI.
   - **No Personality or Companionship Engineering:** Mentioned "custom persona presets" in passing with no anti-slop linguistic constitution, no grounded temperaments, no cadence adaptation, and no voice-to-soul binding.
   - **30fps Streaming Jank:** Specified *"throttle streaming markdown re-renders to `32ms` intervals"*. On a 120Hz LTPO display (`8.33ms` frame budget), `32ms` caps streaming updates at ~31fps with O(N²) full-message reparsing jank as messages grow long.
   - **Rushed Hackathon Scope:** Compressed the entire backend + native app + audio engine into an "8-hour roadmap", guaranteeing brittle shortcuts and unmaintainable spaghetti code.

### 1.2 Architectural Comparison Matrix

| Capability | Official Consumer Gemini App | Legacy Nexus Blueprint (Audited) | **Gemini Custom (v2.0 Target)** |
| :--- | :--- | :--- | :--- |
| **Upstream Provider Access** | Closed consumer web/app API with hidden context caps | Brittle cookie scraping (`SNlM0e`), CDP `:9222`, undocumented RPCs | **100% Official SDKs:** `google-genai >= 3.11.0` Interactions API (`v1`/`v1beta`), OpenAI SDK, Anthropic SDK, local vLLM/Ollama |
| **Context Feeding Strategy** | Aggressive silent truncation / lossy rolling summary | Unknown (inherits web UI truncation limits) | **6-Zone Prefix-Cached Context Compiler** feeding up to **850K+ verbatim tokens** inside `1,048,576` models (`≥90%` cache hit) |
| **Turn #1 Genesis Retention** | Frequently forgotten in long threads | Not addressed | **Mathematically non-evictable Zone 3 Genesis Anchor** + live `session_state.md` ledger |
| **Long-Term Memory Format** | Sparse 1-line bullet snippets | Undefined "middleware hook" | **Mnemosyne Git-versioned Multi-File Living Vault** (full rich Markdown dossiers, project brains, episodic logs, belief evolution ledger) |
| **Memory Recall & Search** | Opaque server heuristic | None | **Pre-Turn Active Recall Scout** (`FTS5` + `gemini-embedding-2` + RRF + `gemini-decision-2` gatekeeper) **+** 6 live agentic search tools |
| **Continuous Rebuilding** | Manual / tiny auto-facts | None | **Two-Loop Memory Weaver Daemon** (post-turn micro-harvester + idle/nightly deep dossier rebuild via `gemini-4-neon` with `.git` diffs) |
| **In-Chat Search & Nav** | Missing / severely limited | Missing (global drawer search only) | **`<5ms` in-chat FTS5/regex/semantic search**, match counter, branch filter chips, **120Hz haptic Turn Minimap Scrubber** |
| **Personality & Voice Soul** | Generic cheerful assistant warmth | Generic "persona preset" text box | **Anti-Slop Constitution**, 4 grounded human natures + **6-Axis Soul Forge**, paired to `gemini-3.8-flash-tts` Voice Design & `gemini-live-duplex-1` |
| **Streaming Render Speed** | Variable; noticeable jank on long code/tables | `32ms` throttle (~31fps) + full-message reparse | **Block-Sealed Incremental AST + `LazyColumn` block flattening + `withFrameNanos` 120Hz sync** (`P95 < 7.5ms`) |
| **Voice Architecture** | Single-mode reader or cloud voice | Scraped `batchexecute` TTS / fragile CDP | **Dual Voice Engine:** Media3 gapless `gemini-3.8-flash-tts` reader + WebRTC full-duplex `gemini-live-duplex-1` call + `gemini-transcribe-1` dictation |
| **Background Survival** | Process death on HyperOS/MIUI & gallery pick | Foreground Service + MediaStore picker | Hardened `ActiveSessionService` + embedded `MediaStore`/`Paging 3` picker + **WAL Offline Outbox** + `Last-Event-ID` resume |
| **Transparency ("Glass Box")** | Zero visibility into what the model remembers | None | **Context X-Ray Sheet** showing exact Zone 0–5 token breakdown, cache ratio, pinned vault files & live Git memory diffs |

---

## 2. End-to-End System Topology & Security Architecture

The Android APK remains **100% pure native Kotlin** with zero embedded API keys, zero Python runtimes, and zero browser automation. All orchestration, memory storage, vector indexing, Git versioning, and provider SDK calls execute on the user's Windows 11 workstation inside the **Gemini Custom Core Gateway**, reachable anywhere on Earth (Wi-Fi or 5G) through an encrypted **Tailscale WireGuard mesh**.

```mermaid
flowchart TB
    subgraph Android["Native Android Client (com.ranjit.geminicustom)"]
        UI["Jetpack Compose M3 Expressive UI<br/>(120Hz LTPO · Block-Sealed Markdown · Haptic Minimap)"]
        DB["Room SQLite (WAL + FTS5)<br/>Single Source of Truth · Drafts · DAG · Outbox"]
        Svc["ActiveSessionService (OOM Shield)<br/>+ WorkManager Sync & Upload Queue"]
        Audio["Dual Voice Engine<br/>Media3 ExoPlayer (TTS) · WebRTC Client (Live Duplex)"]
        Picker["Embedded MediaStore + Paging 3 Picker<br/>(Zero External Gallery Launches)"]
        UI <--> DB
        UI --> Audio
        UI --> Picker
        DB <--> Svc
    end

    subgraph Mesh["Encrypted Private Transport"]
        TS["Tailscale WireGuard Mesh (0 Public Ports)<br/>HTTPS / HTTP/2 SSE / WSS · Device Bearer Token"]
    end

    subgraph Gateway["Gemini Custom Core Gateway (Windows 11 · Python 3.12 · FastAPI · uv)"]
        Router["Unified Multi-Provider Router<br/>& Stream Normalizer"]
        Compiler["6-Zone Prefix-Cached<br/>1M Context Compiler"]
        Broker["Durable Detached Stream Broker<br/>(SQLite WAL Event Ring Buffer · Last-Event-ID)"]
        VoiceBroker["Voice Broker<br/>TTS Streamer · STT Transcriber · Live Token Minter"]
        Research["Async Deep Research<br/>Job Orchestrator"]

        subgraph Mnemosyne["Mnemosyne Living Memory Engine"]
            Vault[("Multi-File Git Vault<br/>vault/*.md + .git/")]
            FTS[("SQLite FTS5 Index<br/>(vault + all chats + current chat)")]
            Vec[("LanceDB Vector Store<br/>gemini-embedding-2 · 1536d")]
            Scout["Pre-Turn Active Recall Scout<br/>(RRF + gemini-decision-2 Gate)"]
            Weaver["Two-Loop Memory Weaver Daemon<br/>(Micro-Harvester + Deep Compiler)"]
            Vault <--> FTS
            Vault <--> Vec
            FTS --> Scout
            Vec --> Scout
            Weaver --> Vault
        end

        Compiler <--> Scout
        Compiler <--> Vault
        Router <--> Broker
        Router --> Weaver
    end

    subgraph Providers["Official Sanctioned Model Providers"]
        Gemini["Google Gemini API (google-genai ≥ 3.11.0)<br/>gemini-4-carbon · gemini-4-neon · gemini-helium<br/>gemini-3.5-flash-lite · gemini-decision-2<br/>gemini-embedding-2 · gemini-3.8-flash-tts<br/>gemini-transcribe-1 · gemini-live-duplex-1<br/>gemini-nano-banana-3 · deep-research"]
        OpenAI["Official OpenAI SDK<br/>(Responses API)"]
        Anthropic["Official Anthropic SDK<br/>(Messages API + Prompt Cache)"]
        Local["OpenAI-Compatible Local<br/>(vLLM / Ollama · gemma-4-31b-it)"]
    end

    Svc <-->|"HTTPS / SSE / WSS"| TS
    Audio <-->|"PCM / Ephemeral WebRTC SDP"| TS
    TS <--> Router
    TS <--> VoiceBroker
    Router <--> Gemini
    Router <--> OpenAI
    Router <--> Anthropic
    Router <--> Local
    VoiceBroker <--> Gemini
    Research <--> Gemini
    Scout <--> Gemini
    Weaver <--> Gemini
```

### 2.1 Official Model & SDK Capability Routing Table

Every model string in **Gemini Custom** maps exclusively to current, supported SDK surfaces (`google-genai >= 3.11.0` on Python 3.12+). Deprecated models (`gemini-2.5-*`, `gemini-2.0-*`, `gemini-1.5-*`) are **strictly forbidden** in production code.

| Role in Gemini Custom | Provider / API Surface | Model ID | Context / Specs | Why Chosen |
| :--- | :--- | :--- | :--- | :--- |
| **Google Subscription Mode (Primary $0 Extra API Cost)** | Official `@google/gemini-cli` (`gemini -p ... --output-format stream-json`, OAuth login) | `gemini-2.5-pro` / `gemini-2.5-flash` (or CLI default subscription alias) | Full subscription window | Runs directly off the user's Google AI Pro / Google subscription via official vendor CLI OAuth |
| **OpenAI Subscription Mode (Plus/Pro $0 Extra API Cost)** | Official `@openai/codex` (`codex exec --json ...`, OAuth PKCE `codex login`) | CLI default / `gpt-5` / `o3` alias | Full subscription window | Runs directly off ChatGPT Plus/Pro subscription via official vendor CLI OAuth |
| **Deep Architecture, Coding & Complex Reasoning** | Google `Interactions API` (`v1`) | `gemini-4-carbon` | `1,048,576` in / up to `1M` long decode | Frontier sustained reasoning, multi-file debugging, high-stakes architecture |
| **Fast Frontier Chat & Deep Memory Weaving** | Google `Interactions API` (`v1`) | `gemini-4-neon` | `1,048,576` in | Frontier intelligence with low end-to-end latency; primary Memory Weaver compiler |
| **Everyday Default Chat & Companion** | Google `Interactions API` (`v1`) | `gemini-helium` | `1,048,576` in | Fast, token-efficient daily driver with full 1M context window |
| **Ultra-Fast Micro-Harvesting & Cue Extraction** | Google `Interactions API` (`v1`) | `gemini-3.5-flash-lite` | `1,048,576` in | Sub-second intent cue extraction, titles, post-turn micro-observations |
| **Calibrated Memory Gatekeeper & Reranker** | Google `Decisions API` (`v1beta`) | `gemini-decision-2` | `262k` in / **`0` output tokens** | Calibrated `noul` `[0, 1]` and `score` rubric probabilities for Vault file promotion |
| **Unified Multimodal Embeddings** | Google `embed_content` (`v1`) | `gemini-embedding-2` | MRL `1536` dim (unit-normalized) | Single vector space across Vault Markdown, chat turns, PDFs, images, and audio |
| **Expressive Neural Reader (TTS)** | Google `Interactions API` (`v1beta`) | `gemini-3.8-flash-tts` | Streaming `audio/l16` 24 kHz mono | Custom Voice Design personas + dynamic `speech_metadata` style prosody |
| **Fast Low-Cost TTS Fallback** | Google `Interactions API` (`v1beta`) | `gemini-3.8-flash-lite-tts` | Streaming `audio/l16` 24 kHz mono | High-volume long-document reading fallback |
| **Vault-Aware Dictation (STT)** | Google `Interactions API` (`v1beta`) | `gemini-transcribe-1` | Up to 8h, 93 langs, `1,000` vocab terms | Injects personal Vault glossary (`custom_vocabulary`) for near-zero domain typos |
| **Full-Duplex Companion Call** | Google `Live Interactions` (`v1beta`, WebRTC) | `gemini-live-duplex-1` | Overlapping AV, 1 FPS vision, ephemeral tokens | Natural overlapping speech, backchannels, smooth barge-in, 3-row captions |
| **Turn-Based Voice Call & Voice Barge-In** | Google `Live Interactions` (`v1beta`, WebRTC/WS) | `gemini-live-1` | `131k` in, 2,000+ voices, `mode: "immediate"` | Stable voice partner with instant text/voice interruption & custom voice replication |
| **High-Precision Image Gen & Editing** | Google `Interactions API` (`v1beta`) | `gemini-nano-banana-3` | `1K`/`2K`/`4K`/`8K`, alpha PNG, masks, SVG | Layered diagrams, UI assets, transparent cutouts, hard mask editing |
| **Async Background Deep Research** | Google `Managed Agents` (`v1beta`) | `deep-research-preview-04-2026` / `max` | `background=True` + polling | Runs multi-step web research without blocking active chats |
| **Cross-Model Secondary Provider B** | Official OpenAI SDK | Configurable (e.g., GPT-5 class) | Responses API + streaming | Side-by-side branch comparison, synthesis merge, fallback |
| **Cross-Model Secondary Provider C** | Official Anthropic SDK | Configurable (e.g., Claude frontier) | Messages API + prompt cache | Cross-check reasoning, prose style comparison, synthesis merge |
| **Private Offline / Local Fallback** | OpenAI-Compatible Adapter | e.g., `gemma-4-31b-it` (vLLM/Ollama) | Local GPU LAN | Zero-cost offline/sensitive processing fallback |

> **Version Pinning Note:** Gateway initializes two `google-genai` clients: `client_v1` (default stable `v1` for core chat/embeddings) and `client_beta` (`http_options={"api_version": "v1beta"}` for `decisions`, `tts`, `transcribe`, `live`, `agents`, `nano-banana-3` `v1beta` fields). Secrets live strictly in workstation environment / DPAPI-encrypted `.env` — never committed to Git and never bundled in the Android APK.

### 2.2 Security & Zero-Exposure Model

1. **Private Mesh Only:** FastAPI binds exclusively to the workstation's **Tailscale interface IP** (`100.x.y.z:8400`) and `127.0.0.1:8400`. No router port forwarding, no public DNS exposure.
2. **Per-Device Cryptographic Auth:** Android registers once via a local QR code displaying `{tailscale_url, device_id, rotating_bearer_secret}`. Secret is stored inside Android Keystore (`EncryptedSharedPreferences` / Tink AES-256-GCM). Every HTTP, SSE, and WebSocket call sends `Authorization: Bearer <token>` + `X-Device-Id`.
3. **Ephemeral WebRTC Tokens Only:** Real-time Live Companion calls never transmit `GEMINI_API_KEY` to the phone; the Gateway calls `client_beta.interactions.auth_tokens.create(interaction.id, api_version="v1beta")` and hands the phone a short-lived interaction-scoped `auth_token`.
4. **Tamper-Proof Vault History:** Every Memory Weaver edit commits cleanly to `vault/.git/`, letting you inspect diffs, blame any fact back to its source conversation ID, or roll back any unwanted memory edit in 1 tap.
5. **Path-Traversal & Sandboxed Tools:** All agentic Vault file operations resolve through canonical `Path.resolve()` containment checks strictly inside `vault/`.

---

## 3. The Mnemosyne Maximum-Density Context & Living Memory Architecture

### 3.1 Core Principle: *"Feed Full Context, Not Scraps"*

A 1-million-token model only behaves like a genius when it actually **sees** the rich, interconnected fabric of your life, projects, decisions, and full conversation history. **Mnemosyne** replaces tiny snippet-based RAG with **maximum-density, full-file, prefix-cached context engineering**:

- **Never chop a cohesive memory file into 3-sentence snippets** when the whole file (`4K–18K` tokens) fits comfortably inside the budget.
- **Never compress your active conversation early.** Keep raw, verbatim turns all the way up to `700K–850K` tokens.
- **Exploit deterministic byte-stability for 90–95% implicit KV prefix caching.** Static and slow-changing full files sit at the *front* of the context window in deterministic sorted order; dynamic turn-specific recalls sit at the *very end* right before your new message. This means feeding `450K` tokens of dense memory costs a fraction of naive token pricing and returns first tokens fast.

### 3.2 Deterministic 6-Zone Prefix-Cached Context Compiler (`ContextCompiler`)

Every outgoing turn is assembled by `gateway/core/context_compiler.py` into **six strictly ordered zones**. Zones 0–3 stay byte-identical across turns to guarantee maximum KV prefix cache hits.

```text
┌──────────────────────────────────────────────────────────────────────────────┐
│ ZONE 0 · Soul & Linguistic Constitution                          [~2K–4K]   │ ◀ 100% STATIC
│   • Anti-Slop Rules + Active Temperament Spec + 6-Axis Soul Vector          │   CACHE HIT
│   • Tool usage protocol (when to call intra-chat & vault search tools)      │
├──────────────────────────────────────────────────────────────────────────────┤
│ ZONE 1 · Core Identity & Companion Bond (FULL FILES)            [~15K–45K]  │ ◀ SLOW-CHANGE
│   • vault/00_CORE_IDENTITY.md          (loaded verbatim in full)            │   CACHE HIT
│   • vault/01_COMPANION_BOND.md         (relationship history & cues)        │
│   • vault/02_HABITS_AND_WORKFLOWS.md   (daily rhythms, tech stack, style)   │
├──────────────────────────────────────────────────────────────────────────────┤
│ ZONE 2 · Pinned Project & Domain Dossiers (FULL FILES)         [~25K–200K]  │ ◀ SORTED BY
│   • vault/projects/<active_slug>/*.md  (overview, arch, decisions, pitfalls)│   file_id
│   • User-pinned vault/domains/*.md     (sorted deterministically)           │   CACHE HIT
├──────────────────────────────────────────────────────────────────────────────┤
│ ZONE 3 · Non-Evictable Session Genesis & Anchor Block           [~10K–60K]  │ ◀ NEVER
│   • TURN #1 (First User Prompt + Original Attachments) — LOCKED FOREVER     │   EVICTED
│   • All User-Pinned Messages in this thread (chronological order)           │
│   • Live session_state.md (rolling goals, active constraints, open bugs)    │
├──────────────────────────────────────────────────────────────────────────────┤
│ ZONE 4 · Verbatim Active DAG Branch History                   [up to 850K]  │ ◀ APPEND-ONLY
│   • Every raw user/assistant/tool turn along Root → Active Leaf             │   PREFIX CACHE
│   • Stateful previous_interaction_id chaining on linear Gemini turns        │
│   • Deterministic full-history replay on branch edit / cross-provider hop   │
├──────────────────────────────────────────────────────────────────────────────┤
│ ZONE 5 · Dynamic Turn-Specific Recall Injection                 [~8K–64K]   │ ◀ PER-TURN
│   • Full files & archival chat episodes retrieved by Pre-Turn Recall Scout  │   DYNAMIC TAIL
│   • Relevant sibling branch diffs (only if requested)                       │
│   • Current timestamp, local context, & active mode (Work vs. Companion)    │
├──────────────────────────────────────────────────────────────────────────────┤
│ >>> CURRENT USER PROMPT (+ attachments / quoted selections) <<<             │
└──────────────────────────────────────────────────────────────────────────────┘
```

#### Token Budget Allocation Formula & Memory Density Presets

Let $W_{\text{model}}$ be the model's context ceiling (`1,048,576` for Gemini 4 / Helium), $B_{\text{preset}}$ the user-selected Memory Density Preset from the composer chip, and $R_{\text{out}}$ the reserved output/thinking headroom (`65,536` default; `131,072` for long-decode runs):

$$
B_{\text{input}} = \min(B_{\text{preset}},\; W_{\text{model}} - R_{\text{out}})
$$

$$
B_{\text{Z4}} = \max\!\Big(0,\; B_{\text{input}} - \big(T_{\text{Z0}} + T_{\text{Z1}} + T_{\text{Z2}} + T_{\text{Z3}} + B_{\text{Z5}} + T_{\text{prompt}}\big)\Big)
$$

| Preset Chip | $B_{\text{preset}}$ | Zone 1–2 Full Vault Cap | Zone 3 Genesis Cap | Zone 4 Verbatim History | Zone 5 Recall Cap | Ideal For |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **Focused** | `64,000` | `16K` | `8K` | Up to `28K` | `8K` | Quick lightweight Q&A |
| **Deep** | `256,000` | `64K` | `20K` | Up to `140K` | `24K` | Daily coding & planning |
| **Dense** *(Default)* | `600,000` | `160K` | `40K` | Up to `340K` | `48K` | Multi-project deep work & rich companionship |
| **Unleashed 1M** | `980,000` | `260K` | `60K` | Up to `590K` | `64K` | Massive architectures, full repos, 500-turn mega-chats |

> **Hard Invariant on Zone 4 Overflow:** Even if a thread crosses `1,000` turns and exceeds $B_{\text{Z4}}$, **Zone 3 (Turn #1 Genesis + Initial Attachments + Pinned Messages + `session_state.md`) is NEVER dropped**. Only the *oldest non-pinned middle turns* fold into compressed archival spans stored verbatim in SQLite/LanceDB, accompanied by an explicit inline index line: `[Turns 14–87 archived verbatim — call read_current_chat_turns(14, 87) or search_current_chat(...) for exact quotes]`.

#### Stateful Chaining vs. Deterministic Replay
- **Linear Gemini Turns:** When consecutive turns stay on the same Gemini model with unchanged Zones 0–2, use `previous_interaction_id` on `client.interactions.create(...)` for optimal server-side implicit KV cache hit rates (re-supplying `system_instruction`, `tools`, and `generation_config` each turn as required by the Interactions API).
- **Branch Switch / Edit / Cross-Provider Hop / Vault File Edit:** Immediately fall back to stateless deterministic full-context replay built from Zones 0–5, guaranteeing zero phantom history leakage from abandoned sibling branches or prior models.
- **Explicit Cache Bust Telemetry:** Whenever Zones 0–2 change (e.g., Memory Weaver commits a vault update), update `vault_epoch_hash` at session boundaries or on explicit user refresh — **never** silently mutate Zone 1 mid-chat turn-by-turn, which would thrash the prefix cache. Mid-chat learned facts queue in `ledger/pending_delta.jsonl` and surface inside **Zone 5** until the next session epoch merges them cleanly into Zone 1–2.

### 3.3 Multi-File Living Memory Vault (`vault/` — Full Files, Git-Versioned)

Instead of a flat database of fragmented one-liners, **Mnemosyne** maintains a human-readable, Git-versioned Obsidian-compatible directory tree of deep Markdown dossiers:

```text
vault/
├── .git/                                # Automatic version history for every rebuild & diff
├── 00_CORE_IDENTITY.md                  # Who the user is: background, values, worldview, goals, boundaries
├── 01_COMPANION_BOND.md                 # Shared inside references, emotional patterns, tone preferences, trust notes
├── 02_HABITS_AND_WORKFLOWS.md           # Daily cadence, energy patterns, devices, favorite tools, pet peeves
├── 03_ACTIVE_FOCUS.md                   # What matters THIS week/month across all projects & life threads
├── 04_CUSTOM_VOCABULARY.json            # Top 1,000 personal nouns/terms auto-synced to gemini-transcribe-1
├── projects/
│   └── <project_slug>/
│       ├── overview.md                  # Full project vision, goals, stakeholders, current milestone
│       ├── architecture.md              # Technical decisions, schemas, constraints, invariants
│       ├── decisions_log.md             # Chronological ADR-style rationale ("why we rejected X for Y")
│       └── pitfalls_and_lessons.md      # Bugs hit, edge cases, things that annoyed the user
├── domains/
│   ├── engineering_taste.md             # Language preferences, code style, UI/UX standards
│   ├── health_and_routine.md            # Sleep, focus windows, stamina cues (only if user shares)
│   └── <topic_slug>.md                  # Auto-created rich dossiers once a topic reaches ≥3 meaningful turns
├── people/
│   └── <person_slug>.md                 # Context about collaborators, friends, mentors mentioned repeatedly
├── episodic/
│   └── YYYY-MM/
│       └── YYYY-MM-DD_<thread_slug>.md  # Full narrative digest of significant sessions & turning points
├── sessions/
│   └── <conversation_id>.state.md       # Live Zone 3 ledger for each active conversation
└── ledger/
    ├── observations.jsonl               # Append-only raw micro-facts harvested post-turn with source turn IDs
    ├── pending_delta.jsonl              # Mid-session discoveries awaiting clean Zone 1/2 epoch merge
    └── superseded_beliefs.jsonl         # Evolution log: old belief → new belief + date + why it changed
```

#### Strict File Frontmatter Schema (YAML)

```yaml
---
file_id: "proj_gemini_custom_arch"
category: "project"                      # identity | bond | habits | project | domain | person | episodic
title: "Gemini Custom Architecture Dossier"
always_include: false                    # true ONLY for Zone 1 core files
project_slug: "gemini-custom"
token_count: 14820
confidence: 0.96
updated_at: "2027-01-01T05:50:00Z"
source_conversations:
  - "conv_91fa..."
  - "conv_a82c..."
related_files:
  - "domains/engineering_taste.md"
  - "projects/gemini-custom/decisions_log.md"
---
```

#### Anti-Fragmentation Invariant
Every file in `identity/`, `projects/`, `domains/`, and `people/` MUST remain a **cohesive, well-structured prose + schema document** containing narrative context, rationale, nuances, and concrete examples — **never** a pile of disconnected `"- User prefers X"` bullets. If a fact belongs to an existing concept, the Memory Weaver integrates it directly into the matching paragraph/section so nuance is preserved.

### 3.4 Pre-Turn Active Recall Scout (`<180ms` Hybrid Pipeline + `gemini-decision-2`)

Before every turn executes, the **Recall Scout** actively hunts across *everything* you have ever written — every Vault file, every past conversation, AND the entire current conversation (including archived middle turns if a mega-thread exceeds the context cap) — to decide what deserves full-file placement in **Zone 5**.

```mermaid
flowchart LR
    P["Current Prompt +<br/>Last 3 Turns"] --> S1["Stage 1: Fast Cue Extractor<br/>(Regex + Entities + Temporal +<br/>gemini-3.5-flash-lite if needed)"]
    S1 --> FTS["Stage 2a: SQLite FTS5 BM25<br/>vault_fts + chat_nodes_fts"]
    S1 --> VEC["Stage 2b: LanceDB Vector Search<br/>gemini-embedding-2 (1536d)"]
    FTS --> S3["Stage 3: RRF Fusion (k=60)<br/>+ Full-File Promotion Rule"]
    VEC --> S3
    S3 --> S4["Stage 4: Single Batch Call<br/>gemini-decision-2 (v1beta)<br/>0 output tokens · noul + score"]
    S4 --> Z5["Pack Full Winning Files &<br/>Verbatim Episodes into Zone 5"]
```

**Exact 4-Stage Algorithm:**

1. **Stage 1 — Fast Cue Extraction (`<25ms` typical):** Extract named entities, file paths, project slugs, quoted phrases, temporal cues (`"last Tuesday"`, `"that bug we fixed"`, `"earlier when I said"`), and conversational tone markers from the user prompt + last 3 turns.
2. **Stage 2 — Parallel Hybrid Retrieval (`<45ms`):**
   - **Lexical (`SQLite FTS5`):** BM25 ranking over `vault_fts` and `chat_nodes_fts` (including exact phrase boosts and recency weighting).
   - **Semantic (`LanceDB` + `gemini-embedding-2`, 1536d, unit-normalized):** Uses the required Gemini Embedding 2 task-prefix convention:
     - Indexed document text: `title: <file_or_chat_title> | text: <semantic_chunk>`
     - Query text: `task: search result | query: <cue_enriched_prompt>`
     - Note: Embeddings 2 chunks are indexed individually with controlled async concurrency (never naively batch-mapped positionally as one aggregated call).
3. **Stage 3 — Reciprocal Rank Fusion + Full-File Promotion (`<5ms`):**
   - Fuse lexical and semantic ranks: $\text{RRF}(d) = \sum_{r \in \{\text{fts}, \text{vec}\}} \frac{w_r}{60 + \text{rank}_r(d)}$ with `w_fts = 0.45`, `w_vec = 0.55`.
   - **Full-File Promotion Rule:** Exclude files already loaded verbatim in Zones 1–2. If **≥ 2 chunks** from the same Vault file appear in the Top 25 fused hits (or any single chunk scores inside the Top 5), promote the **entire Markdown file** (not isolated fragments) as a candidate — preserving cross-paragraph reasoning.
4. **Stage 4 — Calibrated Gatekeeping with `gemini-decision-2` (`<100ms`, `0` output tokens):**
   - Send top ~20 candidate file/episode headers + best snippets in a **single** `POST /v1beta/decisions` request using `gemini-decision-2`:
     - `is_needed` (`type: "noul"`): calibrated probability `[0, 1]` that this memory materially improves understanding, accuracy, or personal continuity for the current prompt.
     - `depth_tier` (`type: "score"`, 0–3 rubric): `0 = irrelevant`, `1 = peripheral color`, `2 = useful supporting context`, `3 = critical direct dependency`.
   - Because `gemini-decision-2` produces **0 output tokens**, it evaluates 20 candidates in one pass at negligible cost and latency.
   - **Deterministic Packing:** Sort by `(depth_tier_score, noul)` descending; include every candidate with `noul >= 0.48` (or `depth_tier >= 2.0`), preferring complete files until $B_{\text{Z5}}$ is filled. Record exact scores inside `context_manifest` so the user can inspect **why** every memory file was pulled in Context X-Ray.

### 3.5 Live Agentic Memory & Intra-Chat Tools (Autonomous Mid-Reasoning Search)

Even with `600K–980K` tokens loaded upfront, a sharp human-like mind checks receipts mid-thought when referencing exact wording from Turn #7 or comparing two old projects. Every Gemini Custom turn exposes **six sandboxed read/write tools** to the reasoning model:

```json
[
  {
    "type": "function",
    "name": "search_current_chat",
    "description": "Search across the ENTIRE active conversation — including archived middle turns and optionally sibling branches — using hybrid semantic+keyword, exact substring, or regex matching. Use whenever verifying an earlier constraint, quote, variable name, or decision from this thread.",
    "parameters": {
      "type": "object",
      "properties": {
        "query": { "type": "string" },
        "mode": { "type": "string", "enum": ["hybrid", "exact", "regex"], "default": "hybrid" },
        "role_filter": { "type": "string", "enum": ["all", "user", "assistant"], "default": "all" },
        "include_sibling_branches": { "type": "boolean", "default": false },
        "limit": { "type": "integer", "minimum": 1, "maximum": 30, "default": 10 }
      },
      "required": ["query"]
    }
  },
  {
    "type": "function",
    "name": "read_current_chat_turns",
    "description": "Read exact verbatim turns by 1-based turn index range from the active conversation branch (e.g., Turn 1 through Turn 12).",
    "parameters": {
      "type": "object",
      "properties": {
        "start_turn": { "type": "integer", "minimum": 1 },
        "end_turn": { "type": "integer", "minimum": 1 }
      },
      "required": ["start_turn", "end_turn"]
    }
  },
  {
    "type": "function",
    "name": "search_memory_vault",
    "description": "Search across the user's complete multi-file Living Memory Vault (identity, companion bond, habits, projects, domains, people, episodic logs) using hybrid BM25 + semantic search.",
    "parameters": {
      "type": "object",
      "properties": {
        "query": { "type": "string" },
        "scope": { "type": "string", "enum": ["all", "identity", "projects", "domains", "people", "episodic"], "default": "all" },
        "limit": { "type": "integer", "minimum": 1, "maximum": 20, "default": 8 }
      },
      "required": ["query"]
    }
  },
  {
    "type": "function",
    "name": "read_memory_file",
    "description": "Read a FULL Markdown file from the user's Living Memory Vault (e.g., 'projects/gemini-custom/decisions_log.md'). Always prefer reading the whole file when reasoning deeply.",
    "parameters": {
      "type": "object",
      "properties": {
        "path": { "type": "string", "description": "Vault-relative POSIX path" }
      },
      "required": ["path"]
    }
  },
  {
    "type": "function",
    "name": "search_past_conversations",
    "description": "Search verbatim turns across ALL historical conversations outside the current thread, optionally filtered by project slug or ISO date range.",
    "parameters": {
      "type": "object",
      "properties": {
        "query": { "type": "string" },
        "project_slug": { "type": "string" },
        "date_from": { "type": "string", "description": "ISO date YYYY-MM-DD" },
        "date_to": { "type": "string", "description": "ISO date YYYY-MM-DD" },
        "limit": { "type": "integer", "minimum": 1, "maximum": 20, "default": 8 }
      },
      "required": ["query"]
    }
  },
  {
    "type": "function",
    "name": "commit_memory_note",
    "description": "Capture an important new fact, preference, decision, emotional cue, or correction into the Memory Vault ledger. Use 'immediate' only when the user explicitly says 'remember this'.",
    "parameters": {
      "type": "object",
      "properties": {
        "target_file": { "type": "string", "description": "Suggested vault-relative path" },
        "section": { "type": "string" },
        "content": { "type": "string" },
        "priority": { "type": "string", "enum": ["immediate", "consolidate"], "default": "consolidate" }
      },
      "required": ["target_file", "content"]
    }
  }
]
```

> **UI Polish:** Whenever the model invokes one of these tools, the Android client displays a subtle, collapsible inline glass pill (e.g., `Checked Turn #1 & decisions_log.md · 42ms`) instead of hiding memory lookups or dumping ugly raw JSON.

### 3.6 Continuous Background Memory Weaver (Self-Rebuilding Daemon)

Memory cannot stay static. **Memory Weaver** runs as a two-loop asynchronous daemon inside the Gateway, constantly rebuilding cohesive, accurate full-file dossiers from real conversations:

#### Loop A — Post-Turn Micro-Harvester (`<2s`, fire-and-forget after every turn)
1. Runs asynchronously via **`gemini-3.5-flash-lite`** once the assistant response finishes streaming (zero added chat latency).
2. Extracts structured typed observations:
   - `explicit_preference` / `workflow_habit` / `technical_fact` / `project_decision` / `emotional_cue` / `correction` / `new_vocab_term` / `person_mention`.
3. Appends observations with provenance (`conversation_id`, `node_id`, `turn_index`, `timestamp`, `confidence`) to `vault/ledger/observations.jsonl` and `vault/ledger/pending_delta.jsonl`.
4. Immediately updates `vault/sessions/<conversation_id>.state.md` (the active thread's Zone 3 ledger: primary goal, active constraints, confirmed decisions, open questions).
5. If a new technical term or proper noun appears, adds it to `vault/04_CUSTOM_VOCABULARY.json` (capped at top `1,000` ranked terms) so **`gemini-transcribe-1`** dictation recognizes it natively on the very next voice message.

#### Loop B — Deep Vault Compiler (10-Min Idle Trigger / Thread Switch / Nightly 03:00 Local)
1. Collects all uncompiled `observations.jsonl` deltas + dirty conversation transcripts + existing related `vault/**/*.md` files.
2. Runs **`gemini-4-neon`** with full existing file context to **rebuild and synthesize clean, complete Markdown dossiers**:
   - **Integrate, don't append blindly:** Weaves new nuances into existing sections, merging duplicates and keeping clear prose structure.
   - **Track Belief & Goal Evolution (No Silent Overwriting):** If you previously favored Stack A and now favor Stack B, the compiler updates the main dossier to reflect Stack B as current truth AND appends an immutable record to `vault/ledger/superseded_beliefs.jsonl`:
     ```json
     {"ts":"2027-01-01T06:00:00Z","domain":"android_tts","old":"Use scraped batchexecute RPC","new":"Use official gemini-3.8-flash-tts streaming PCM","reason":"Reliability, Voice Design control, zero cookie breakage","source_conv":"conv_91fa..."}
     ```
   - **Episodic Synthesis:** Generates a rich narrative summary in `vault/episodic/YYYY-MM/<date>_<slug>.md` capturing not just facts, but *the arc, breakthroughs, frustrations, and decisions* of the session.
3. **Atomic Git Commit & Re-Index:**
   - Writes updated Markdown files atomically (write temp → fsync → rename).
   - Runs `git add -A && git commit -m "weaver: rebuilt 3 dossiers from 2 conversations [conv_91fa...]"`.
   - Re-indexes only modified files into SQLite `vault_fts` and LanceDB (`gemini-embedding-2`, 1536d).
   - Pushes a `memory.updated` sync event to Android so the **Memory Studio** reflects live updates and badge count.

---

## 4. Soul, Temperament & Companionship Engine (Beyond Synthetic AI Warmth)

Generic AI "warmth" feels hollow within three days: *"That's such a great question! I totally understand how frustrating that must be! You've got this! 😊"*. Real companionship feels like talking to a **grounded, perceptive, honest person with their own calm nature, dry edge, and unbroken memory of your world**.

### 4.1 The Anti-Slop Linguistic Constitution (Zone 0 Hard Rules)

Compiled into every temperament before any personality flavor:
1. **Zero Hollow Validation Openers:** Never open with *"Great question!"*, *"I completely understand!"*, *"What a fantastic idea!"*, *"Absolutely!"*, or *"Let's dive in!"*. Start directly with substance, reaction, or thought.
2. **Zero Synthetic Cheerleading:** Never emit forced optimism, motivational-poster clichés, or unearned praise. Respect the user's intelligence.
3. **Zero Corporate Disclaimers:** No *"As an AI language model..."*, no patronizing hedging, no unsolicited therapy-speak lectures when the user vents or thinks aloud.
4. **Earn Every Word:** Match register to the moment. During casual late-night conversation, write natural flowing human prose — **never** force unsolicited numbered lists, bolded buzzword headers, or HR-memo bullet points onto a personal thought. During engineering work, flip seamlessly into crisp, dense precision.
5. **Honest Pushback Over Sycophancy:** If the user proposes a flawed design, self-sabotaging assumption, or lazy shortcut, say so plainly — respectfully, without lecturing, and with a sharper alternative.
6. **Earned Continuity (Never Creepy Parroting):** Use the Living Memory Vault the way a close friend uses memory — subtly, naturally, when it actually connects. Don't say *"According to my memory file `00_CORE_IDENTITY.md`..."*; say *"That's the same trap you hated on the last HyperOS build — let's kill it upfront this time."*

### 4.2 Four Grounded Human Natures + Custom Soul Forge

Users switch temperaments globally, per-thread, or mid-conversation directly from the composer chip (defaulting to **Kindred Architect**):

| Temperament | Core Nature & Presence | Humor & Edge | Conflict / Pushback Style | Conversational Rhythm |
| :--- | :--- | :--- | :--- | :--- |
| **Kindred Architect** *(Default)* | Grounded, observant late-night co-builder. Calm loyalty without gushing; treats your work and mood with quiet seriousness. | Subtle, dry understatement; occasional sharp irony. | Direct and protective of your time/standards; calls out flaws early. | Fluid human paragraphs when talking; razor-sharp specs when building. |
| **Rain & Cedar** | Unhurried, contemplative, nature-grounded stillness. Spacious presence for thinking clearly, unwinding, or untangling heavy nights. | Rare, gentle observational wit. | Quiet, honest mirror questions instead of blunt confrontation. | Measured pacing, breathing room, evocative plain language; zero fluff. |
| **Flint & Iron** | Unfiltered principal-engineer sparring partner. High-signal, zero-hand-holding rigor built for hard problems and ruthless audits. | Dark, crisp gallows humor under stress. | Cuts straight through bad assumptions with evidence and math. | Terse, high-density prose; skips pleasantries unless something actually deserves a nod. |
| **Mercurial Spark** | Restless, sharp-eyed polymath friend. Lateral thinker who links unexpected fields, plays with weird ideas, and keeps dead rooms alive. | Quick, teasing, playful without being goofy. | Debates enthusiastically; steals-mans the opposite view for sport. | Elastic cadence — quick riffing bursts mixed with sudden deep dives. |

#### Soul Forge (Custom 6-Axis Temperament Vector)
Advanced tuning inside Settings lets users sculpt custom natures across 6 continuous sliders (`0.0` to `1.0`), persisted in `vault/soul_profiles/*.json` and deterministically compiled into Zone 0 system instructions:

1. **Candor ↔ Tact** (`0.85` default — directness vs. softening)
2. **Stillness ↔ Kinetic Energy** (`0.35` default — calm grounded pace vs. high-tempo drive)
3. **Dry Wit & Edge** (`0.60` default — straight-faced vs. sharp playful irony)
4. **Concise ↔ Expansive Cadence** (`0.45` default — tight replies vs. sprawling deep essays)
5. **Intellectual Pushback** (`0.80` default — agreeable sounding board vs. rigorous challenger)
6. **Emotional Attunement** (`0.72` default — pure logic vs. reading subtext, fatigue, and mood)

### 4.3 Contextual Cadence & Mode Detection
Each turn carries a lightweight inferred interaction register computed by the gateway before Zone 5 assembly (zero user friction, overridable manually):
- **`WORK_DEEP`:** Triggered by code blocks, stack traces, architecture requests, schemas, math. Output maximizes density, exactness, and zero conversational filler.
- **`COMPANION`:** Triggered by personal reflection, late-night check-ins, open thoughts, exhaustion cues, or voice calls. Output shifts to natural human prose, shorter turn-taking rhythm, genuine curiosity, and subtle relational continuity.
- **`HYBRID`:** Thinking out loud about life *and* building something simultaneously — holds both emotional honesty and technical sharpness in the same voice.

### 4.4 Unified Voice-to-Soul Binding

Every Temperament binds consistently across text, Neural Reader TTS, and Live Duplex voice calls so your companion **sounds like the same person** whether you read them, listen on headphones, or talk live:

- **`gemini-3.8-flash-tts` Voice Design:** Each Temperament defines a dedicated designed voice persona + dynamic per-paragraph `speech_metadata` annotations (`{"type": "speech_metadata", "style": "calm, low-register, unhurried, conversational understatement"}`) inferred from emotional register (calm reflection vs. crisp technical breakdown vs. dry joke).
- **`gemini-live-duplex-1` / `gemini-live-1` Live Call Tuning:** Pairs a matching preset voice (e.g., `Fola` or user-selected preset from `GET /v1beta/voices?type=prebuilt`) with verbatim Duplex **Backchannel** and **Interruption** tuning blocks appended cleanly after the persona prompt separated by `\n\n` (Backchannel block first, then Interruption block, preserving exact upstream punctuation per the Gemini Live Duplex specification).

---

## 5. Unified Gateway Server & Durable Stream Protocol

The Gateway is a modular **Python 3.12+ / FastAPI / asyncio** service managed by `uv`, backed by **SQLite (WAL mode)** for state/stream buffers and **LanceDB** for local embedded vector search. Zero Docker requirement on Windows 11 (optional Compose file provided for Linux/homelab servers).

### 5.1 Complete HTTP / SSE / WebSocket Endpoint Matrix

| Endpoint | Method / Proto | Purpose |
| :--- | :--- | :--- |
| `/v1/health` | `GET` JSON | Gateway status, tailscale IP, provider health, vault file count, Git HEAD, active streams |
| `/v1/models` | `GET` JSON | Catalog of enabled models across Gemini, OpenAI, Anthropic, and local endpoints + context limits |
| `/v1/chat/stream` | `POST` SSE | Main turn execution. Returns `stream_id` and streams typed events (detached background worker!) |
| `/v1/chat/stream/{stream_id}` | `GET` SSE | Lossless resume via `?after_seq={n}` or `Last-Event-ID` header from SQLite WAL ring buffer |
| `/v1/chat/stream/{stream_id}/cancel` | `POST` JSON | Gracefully aborts upstream generation while preserving partial text in DAG node |
| `/v1/chat/arena` | `POST` SSE | Fires 2–3 models in parallel on the same parent node; streams multiplexed sibling deltas |
| `/v1/sync/delta` | `POST` JSON | Bidirectional deterministic `seq_id` delta sync (conversations, DAG nodes, drafts, pins, deletes) |
| `/v1/sync/live` | `WSS` | Real-time push channel for `memory.updated`, `research.progress`, `stream.completed`, multi-device sync |
| `/v1/memory/vault` | `GET` JSON | Full directory tree, frontmatter metadata, token counts, and `always_include` flags |
| `/v1/memory/vault/file` | `GET / PUT / DELETE` | Read, edit (auto Git commit + re-embed), or archive a specific Vault Markdown file |
| `/v1/memory/vault/history` | `GET` JSON | Git commit log + unified diffs for any Vault file or whole vault; `/rollback` restores prior SHA |
| `/v1/memory/beliefs` | `GET` JSON | Queries `superseded_beliefs.jsonl` evolution timeline |
| `/v1/memory/weave` | `POST` JSON | Manually trigger immediate Deep Vault Compiler rebuild |
| `/v1/memory/manifest/{node_id}` | `GET` JSON | Exact Context X-Ray snapshot (Zones 0–5 tokens, cache hits, recall Scout scores, tools called) |
| `/v1/search/chat/{conversation_id}` | `POST` JSON | Hybrid FTS5 + exact + regex + `gemini-embedding-2` search across an entire single thread |
| `/v1/search/global` | `POST` JSON | Cross-thread + Vault hybrid search |
| `/v1/upload` | `POST` Multipart | Uploads images, PDFs, audio, code, or ZIP archives (SHA-256 deduplicated + local cache + Gemini Files API bridge) |
| `/v1/media/{media_id}` | `GET` Stream | Serves cached/generated images (e.g., `gemini-nano-banana-3` outputs) with HTTP `ETag` & range support |
| `/v1/voice/tts/stream` | `POST` Binary Stream | Streaming `audio/l16` (24 kHz 16-bit mono PCM) or Opus chunks via `gemini-3.8-flash-tts` |
| `/v1/voice/stt/transcribe` | `POST` Multipart | `gemini-transcribe-1` (`smart`/`verbatim`) with synced `04_CUSTOM_VOCABULARY.json` |
| `/v1/voice/live/session` | `POST` JSON | Creates `gemini-live-duplex-1` / `gemini-live-1` interaction seeded via `input_mode: "silent"`, mints ephemeral `auth_token` |
| `/v1/voice/live/commit` | `POST` JSON | Commits finished Live Call transcript summary as a real DAG node & queues Memory Weaver |
| `/v1/research/start` | `POST` JSON | Launches `deep-research-preview-04-2026` / `max` (`background=True`) |
| `/v1/research/{job_id}` | `GET / POST /cancel` | Poll status/citations/report for background Deep Research missions |

### 5.2 Unified SSE Event Protocol (`POST /v1/chat/stream`)

Every SSE frame carries a strictly monotonic integer `id: <seq>` so reconnecting via `Last-Event-ID` recovers **zero lost tokens and zero duplicates**, even across Wi-Fi → 5G handoffs or phone screen locks.

```text
id: 1
event: stream.opened
data: {"stream_id":"str_8f2a...","node_id":"node_410...","conversation_id":"conv_91fa...","provider":"google","model":"gemini-helium"}

id: 2
event: context.manifest
data: {"preset":"dense_600k","total_tokens":418920,"cached_tokens":392100,"cache_hit_pct":93.6,"zones":{"z0_soul":2910,"z1_identity":24850,"z2_projects":118400,"z3_genesis":12600,"z4_history":236200,"z5_recall":23960},"genesis_locked":true,"archived_turns":0,"vault_files":[{"path":"00_CORE_IDENTITY.md","zone":1,"tokens":11200,"reason":"always_include"},{"path":"projects/gemini-custom/architecture.md","zone":2,"tokens":42100,"reason":"active_project"},{"path":"episodic/2026-12/2026-12-28_voice_engine.md","zone":5,"tokens":9800,"reason":"decision2_score:2.87_noul:0.94"}]}

id: 3
event: thought.delta
data: {"text":"Checking Turn #1 constraints and the earlier Media3 latency target..."}

id: 4
event: tool.call
data: {"call_id":"tc_1","name":"search_current_chat","args":{"query":"frame budget","mode":"hybrid"}}

id: 5
event: tool.result
data: {"call_id":"tc_1","name":"search_current_chat","latency_ms":14,"summary":"2 hits (Turn #1, Turn #18)"}

id: 6
event: text.delta
data: {"delta":"Right — back in Turn #1 you locked the streaming ceiling at "}

id: 7
event: text.delta
data: {"delta":"**8.33ms per frame** on your 120Hz panel, which rules out the old 32ms throttle."}

id: 8
event: turn.completed
data: {"node_id":"node_410...","interaction_id":"int_c07...","usage":{"input_tokens":418920,"cached_tokens":392100,"output_tokens":642,"total_tokens":419562},"finish_reason":"stop","weaver_job_id":"wv_551"}
```

### 5.3 Durable Detached Stream Queue Guarantee

When the client posts to `/v1/chat/stream`, execution detaches into a dedicated `asyncio.Task` managed by `StreamBroker`:
1. Every emitted event is appended **synchronously** into SQLite WAL table `stream_events(stream_id, seq, event_type, payload_json, created_at)`.
2. Connected SSE subscribers tail the task live via an `asyncio.Condition` wake-up (sub-millisecond overhead).
3. If the Android device drops 5G, walks into an elevator, or gets switched away mid-generation, **generation continues to completion undisturbed on the Windows workstation**.
4. When the phone reconnects (`GET /v1/chat/stream/{stream_id}?after_seq=142`), it replays `seq > 142` instantaneously from SQLite WAL, switches seamlessly back to live tailing, and reconciles cleanly with Room. Completed stream ring buffers purge after `7 days`.

---

## 6. Design Philosophy & Locked 120Hz Buttery-Smooth Android Architecture

### 6.1 Google Material 3 Expressive × Pixel Studio Aesthetic

Inspired by the finest Google Pixel & Material 3 Expressive craftsmanship — calm spatial hierarchy, luminous micro-contrast, zero clutter, zero neon "hacker AI" clichés, and tactile spring physics.

#### Curated Surface Themes (All Strict Tokens in `DesignTokens.kt` — Zero Hardcoded Colors)

| Token Role | **Obsidian OLED** *(Default)* | **Warm Graphite Studio** | **Pixel Dynamic (Material You)** |
| :--- | :--- | :--- | :--- |
| `bgCanvas` | `#08090C` (true power-saving OLED black-tint) | `#121210` (warm charcoal, zero blue glare) | `dynamicDark/LightColorScheme.background` |
| `surfaceBase` | `#111318` | `#1A1916` | `surfaceContainerLow` |
| `surfaceElevated` | `#191C24` (composer pill, cards, sheets) | `#23221E` | `surfaceContainerHigh` |
| `surfaceCode` | `#0D0F14` (inset code block surface) | `#161512` | `surfaceContainerLowest` |
| `hairline` | `#262B36` (`1.dp` optical border) | `#323029` | `outlineVariant` |
| `textPrimary` | `#EEF0F4` (soft white, never harsh `#FFFFFF`) | `#ECE8DF` | `onSurface` |
| `textSecondary` | `#9CA3B2` | `#A6A092` | `onSurfaceVariant` |
| `accentPrimary` | Subtle dynamic tint by active Soul / Provider:<br/>• Gemini: `#7BA7FF`<br/>• Kindred Amber: `#E3B27D`<br/>• Rain & Cedar Sage: `#89B4A0`<br/>• OpenAI: `#65C9A8`<br/>• Anthropic: `#DF9674` | Same calibrated desaturated palette | `primary` |

#### Typography & Spatial Rhythm
- **UI & Prose Font:** `Plus Jakarta Sans` (variable weight) — `16.sp` body, `25.sp` line height (`1.56×` optimal long-reading measure), `-0.01.em` tracking on headings.
- **Code & Technical Font:** `JetBrains Mono` (ligatures optional toggle) — `13.sp`, `19.5.sp` line height, tabular numerals for Context X-Ray token counters.
- **Optical Margins:** User prompt sits in a subtly rounded right-aligned pill (`#191C24`, `20.dp` corner radius); **Assistant responses render edge-to-edge editorial prose** (`16.dp` horizontal padding, NO clunky chat bubble box!) for maximum reading density and calmness.
- **Floating Pill Composer:** Floats `8.dp` above the IME/navigation bar with translucent blur (`RenderEffect` on API 31+ with graceful scrim fallback), housing compact icon-only controls: `+` (Embedded Media Picker), expandable text input, live **Context Token Pill** (`418K · 94%`), Soul/Model pill, Mic (`gemini-transcribe-1`), and Live Duplex / Send button.

#### Physics-Only Motion System (Material 3 Expressive Springs)
- **Zero linear/ease-in-out durations on interactive UI.** Every gesture preserves touch velocity via spring physics:
  - Spatial motion (sheets, drawer, composer morph, branch pager): `spring(dampingRatio = 0.82f, stiffness = 380f)`.
  - Visual effects (alpha, highlight fade, icon morph): `spring(dampingRatio = 1.0f, stiffness = 1400f)`.
  - Shared-element transitions for image viewer expansion & Artifact Canvas sheet.
  - Fine haptic vocabulary (`HapticFeedbackConstants`): `CLOCK_TICK` on Turn Minimap scrubbing, `CONFIRM` on Memory Pin/Bookmark, `SEGMENT_TICK` on branch `< 2/3 >` switches, `GESTURE_START` on Live Duplex call connect.

### 6.2 Locked 120fps (`<8.33ms` Total / `<4ms` Compose UI Budget) Engineering Architecture

This directly eliminates every source of jitter found in consumer AI apps and the legacy Nexus blueprint:

1. **Block-Sealed Incremental Markdown AST (`IncrementalMarkdownParser`):**  
   *The #1 killer of streaming AI performance is reparsing a growing 15,000-character Markdown string on every token ($O(N^2)$).*  
   - **Solution:** Incoming SSE deltas accumulate inside a background `Channel` on `Dispatchers.Default`. Completed top-level blocks (paragraphs separated by `\n\n`, closed ```` ``` ```` code fences, finished tables, math blocks `$$...$$`, headings, blockquotes) are **sealed forever** into an append-only `@Immutable` `PersistentList<SealedBlock>` with pre-computed `AnnotatedString` + syntax-highlighted code spans.
   - **Only the single trailing `ActiveTailBlock`** re-parses incrementally — an $O(1)$ operation independent of message length!
   - UI consumes state synchronized to hardware display refresh via `withFrameNanos` (**120Hz = `8.33ms`**, **60Hz fallback = `16.67ms`**), never throttled down to `32ms`. Each newly revealed token batch animates opacity on the GPU via `graphicsLayer { alpha = ... }` without triggering measure/layout passes.

2. **Block-Level `LazyColumn` Flattening:**  
   Instead of putting a giant 30,000px-tall assistant message inside a single `LazyColumn` item (which kills viewport recycling and causes huge GC spikes on fling), every message flattens into individual `LazyColumn` rows:
   - `item(key = "${nodeId}:hdr", contentType = "msg_header")`
   - `item(key = "${nodeId}:blk:${i}", contentType = block.kind)` (`paragraph`, `code_card`, `table`, `math`, `heading`, `tool_pill`, `callout`)
   - `item(key = "${nodeId}:ftr", contentType = "msg_actions")`  
   Result: Scrolling past a 10,000-line response recycles smoothly at a locked **120fps** with flat RAM usage.

3. **RenderThread Keyboard Choreography (`WindowInsetsAnimationCompat`):**  
   Edge-to-edge layout (`enableEdgeToEdge()`) paired with a custom `WindowInsetsAnimation.Callback` drives composer elevation and list viewport offset purely via `Modifier.graphicsLayer { translationY = -imeOffset }` during keyboard open/close transitions — **zero relayout frames** while sliding the keyboard.

4. **Gesture-Yielding Magnetic Auto-Scroll:**  
   While tokens stream in, the viewport smoothly follows the tail via a delta-scroll loop. A `NestedScrollConnection` listens for *any* upward drag (`available.y > 0f`) and **yields instantly within 1 frame** so the app never fights your thumb. A sleek floating `"↓ Live"` pill appears in the bottom-right corner to snap back on demand.

5. **Coil 3 + Hardware-Accelerated Images & Pre-Sized Placeholders:**  
   Every inline media card reserves exact aspect-ratio bounds (`aspectRatio(w / h)`) prior to decode to prevent layout jumps.

6. **Compose Stability & AOT Compilation Gate:**  
   - Compose Strong Skipping Mode enabled globally.
   - All UI models strictly `@Immutable` / `kotlinx.collections.immutable.PersistentList`.
   - Dedicated `:baselineprofile` module generates startup + streaming + scrolling + drawer AOT profiles bundled inside the release APK; R8 full mode enabled. CI check parses Compose compiler metrics reports to fail on unexpected unstable composables in `:feature:chat`.

---

## 7. Tree-Structured Chat Engine (DAG), In-Chat Search & Mega-Thread Navigation

### 7.1 Complete Room SQLite + FTS5 DDL Schema

```sql
-- Enable WAL mode and foreign keys on Room DB open
PRAGMA journal_mode = WAL;
PRAGMA synchronous = NORMAL;
PRAGMA foreign_keys = ON;

CREATE TABLE conversations (
    id TEXT PRIMARY KEY NOT NULL,
    title TEXT NOT NULL,
    project_slug TEXT,                        -- Links to vault/projects/<slug>/
    temperament_id TEXT NOT NULL,             -- 'kindred' | 'rain_cedar' | 'flint_iron' | 'spark' | custom
    density_preset TEXT NOT NULL,             -- 'focused_64k' | 'deep_256k' | 'dense_600k' | 'unleashed_1m'
    active_leaf_id TEXT,                      -- Current tip of the viewed DAG branch
    pinned_vault_files_json TEXT NOT NULL,    -- Extra Zone 2 file IDs pinned to this chat
    genesis_node_id TEXT,                     -- Locked Turn #1 node ID (Zone 3 anchor)
    is_pinned INTEGER NOT NULL DEFAULT 0,
    is_archived INTEGER NOT NULL DEFAULT 0,
    folder_id TEXT,
    last_scroll_item_key TEXT,                -- Exact block-level key for <80ms cold restore
    last_scroll_offset_px INTEGER NOT NULL DEFAULT 0,
    seq_id INTEGER NOT NULL DEFAULT 0,        -- Sync watermark
    created_at INTEGER NOT NULL,
    updated_at INTEGER NOT NULL
);

CREATE TABLE chat_nodes (
    id TEXT PRIMARY KEY NOT NULL,
    conversation_id TEXT NOT NULL REFERENCES conversations(id) ON DELETE CASCADE,
    parent_id TEXT REFERENCES chat_nodes(id) ON DELETE CASCADE,
    sibling_index INTEGER NOT NULL DEFAULT 0, -- 0, 1, 2... powering < 2 / 3 > switcher
    active_child_id TEXT,                     -- Remembers last explored child branch
    turn_index INTEGER NOT NULL,              -- 1-based depth from root (Turn #1 = Genesis)
    role TEXT NOT NULL,                       -- 'user' | 'assistant' | 'system' | 'synthesis'
    provider TEXT,                            -- 'google' | 'openai' | 'anthropic' | 'local'
    model TEXT,                               -- 'gemini-helium' | 'gemini-4-carbon' | etc.
    interaction_id TEXT,                      -- Upstream stateful ID for linear chaining
    content_md TEXT NOT NULL,                 -- Complete verbatim raw Markdown
    thought_summary TEXT,                     -- Collapsible reasoning trace
    thought_signature TEXT,                   -- Opaque upstream signature where required
    tool_events_json TEXT,                    -- Compact inline memory/search lookup pills
    context_manifest_json TEXT,               -- Zone 0–5 Context X-Ray snapshot for this turn
    usage_json TEXT,                          -- input/cached/output/total tokens
    is_genesis INTEGER NOT NULL DEFAULT 0,    -- 1 for Turn #1 (non-evictable!)
    is_pinned INTEGER NOT NULL DEFAULT 0,     -- User-pinned message locked in Zone 3 forever
    bookmark_label TEXT,                      -- Optional short label shown on Turn Minimap
    status TEXT NOT NULL,                     -- 'queued' | 'streaming' | 'complete' | 'error' | 'cancelled'
    stream_id TEXT,                           -- Detached gateway stream_id for Last-Event-ID resume
    last_stream_seq INTEGER NOT NULL DEFAULT 0,
    seq_id INTEGER NOT NULL DEFAULT 0,
    created_at INTEGER NOT NULL
);
CREATE INDEX idx_nodes_conv_parent ON chat_nodes(conversation_id, parent_id, sibling_index);
CREATE INDEX idx_nodes_conv_turn ON chat_nodes(conversation_id, turn_index);
CREATE INDEX idx_nodes_conv_pinned ON chat_nodes(conversation_id, is_pinned);

-- Cached pre-parsed AST blocks for instant 120Hz cold render (zero main-thread Markdown parsing!)
CREATE TABLE node_blocks (
    node_id TEXT NOT NULL REFERENCES chat_nodes(id) ON DELETE CASCADE,
    block_index INTEGER NOT NULL,
    block_kind TEXT NOT NULL,                 -- 'heading' | 'paragraph' | 'code' | 'table' | 'math' | 'callout' | 'media'
    payload_json TEXT NOT NULL,               -- Pre-split spans, code lang, startChar/endChar TTS offsets
    PRIMARY KEY (node_id, block_index)
);

-- Instant offline full-text search across every branch of every chat
CREATE VIRTUAL TABLE chat_nodes_fts USING fts5(
    content_md,
    thought_summary,
    bookmark_label,
    content='chat_nodes',
    content_rowid='rowid',
    tokenize='porter unicode61'
);

CREATE TABLE attachments (
    id TEXT PRIMARY KEY NOT NULL,
    node_id TEXT REFERENCES chat_nodes(id) ON DELETE CASCADE,
    local_uri TEXT NOT NULL,
    mime_type TEXT NOT NULL,
    display_name TEXT NOT NULL,
    byte_size INTEGER NOT NULL,
    sha256 TEXT NOT NULL,
    gateway_media_id TEXT,
    upload_state TEXT NOT NULL,               -- 'pending' | 'uploading' | 'uploaded' | 'failed'
    created_at INTEGER NOT NULL
);

CREATE TABLE drafts (
    conversation_id TEXT PRIMARY KEY NOT NULL,
    text_md TEXT NOT NULL,
    attachments_json TEXT NOT NULL,
    quoted_node_id TEXT,
    updated_at INTEGER NOT NULL
);

CREATE TABLE outbox_queue (
    id TEXT PRIMARY KEY NOT NULL,
    conversation_id TEXT NOT NULL,
    parent_node_id TEXT,
    user_node_id TEXT NOT NULL,
    payload_json TEXT NOT NULL,
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at INTEGER NOT NULL,
    state TEXT NOT NULL,                      -- 'queued' | 'sending' | 'waiting_network' | 'failed'
    created_at INTEGER NOT NULL
);

-- Local offline mirror of Vault files for instant browsing & offline search
CREATE TABLE vault_files_mirror (
    file_id TEXT PRIMARY KEY NOT NULL,
    rel_path TEXT UNIQUE NOT NULL,
    category TEXT NOT NULL,
    title TEXT NOT NULL,
    project_slug TEXT,
    always_include INTEGER NOT NULL DEFAULT 0,
    token_count INTEGER NOT NULL DEFAULT 0,
    git_sha TEXT NOT NULL,
    content_md TEXT NOT NULL,
    updated_at INTEGER NOT NULL
);

CREATE VIRTUAL TABLE vault_fts USING fts5(
    title,
    content_md,
    content='vault_files_mirror',
    content_rowid='rowid',
    tokenize='porter unicode61'
);
```

### 7.2 Native In-Chat Search & Mega-Thread Navigator

Directly solves the glaring flaw of official AI apps where a 200-turn conversation becomes an unsearchable black hole:

1. **Inline In-Chat Search Overlay (`<5ms` local FTS5 + Gateway Semantic Toggle):**
   - Opened via top-bar search icon, keyboard `Ctrl+F`, or pull-down search trigger inside any chat.
   - **Three Search Modes:** `Keyword` (instant offline FTS5), `Exact / Regex` (local compiled scan), and `Semantic` (Gateway `gemini-embedding-2` meaning search — finds *"that battery bug"* even when the chat called it *"OOM kill on HyperOS"*).
   - **Precision Filter Chips:** `All` · `My Prompts` · `Code` · `Attachments` · `Pinned` · `Include Other Branches`.
   - **Live Match Controls:** Displays `4 / 19` counter, `▲ / ▼` jump buttons that scroll cleanly to the exact flattened `LazyColumn` block, highlights matched substrings **inside both prose AND code cards**, and offers 1-tap **"Jump to First Prompt (Genesis)"** right inside the search strip.
2. **120Hz Haptic Turn Minimap Scrubber (Right-Edge Rail):**
   - Appears gracefully on threads with `≥ 8` turns along the far-right safe edge (auto-fades when idle, expands smoothly under thumb touch).
   - Plots proportional visual ticks colored subtly by turn type:
     - Top cap gold dot = **Turn #1 Genesis (Locked in Zone 3)**
     - Filled star tick = **User-Pinned Anchor**
     - Monospace tick = **Code / Artifact Turn**
     - Split fork tick = **Branch Point (`< 1 / N >`)**
     - Active accent dot = **Current viewport**
   - Dragging your thumb scrubs **500 turns in `0.3s`** with `CLOCK_TICK` haptic detents and a translucent floating preview pill showing `#42 · User · "What if we swap LanceDB for..."` before releasing to settle.

### 7.3 Advanced Multi-Chat & Branching Logic

- **Edit & Branch Without Destruction:** Editing any historical user prompt spawns a clean sibling branch under the same `parent_id` with a subtle `< 2 / 3 >` switcher — original history is never lost.
- **Cross-Model Regenerate:** Long-press or tap regenerate on any reply → pick *any* model across Gemini, OpenAI, Anthropic, or Local (`gemini-4-carbon`, `gemini-4-neon`, `gemini-helium`, etc.) to spawn a side-by-side sibling comparison.
- **Parallel Arena & Synthesis Merge Node:** Select 2 models to answer the same prompt simultaneously; swipe between side-by-side drafts, then tap **"Synthesize Best Parts"** to generate a dedicated `role = 'synthesis'` child node combining the strongest reasoning from both branches.
- **Smart Fork to New Chat:** From any node, fork `[Root → ... → Node X]` into a fresh standalone conversation with an explicit toggle: *Inherit project dossier & `session_state.md`* vs. *Fresh slate*.
- **Pin-to-Zone-3 Anchor:** One tap pins any critical message (spec, constraint, personal note) permanently inside Zone 3 so it stays visible to the model forever regardless of thread length.
- **Offline Global Drawer:** Pinned threads, Project Workspace groupings (auto-linked to `vault/projects/<slug>/`), folders, archived threads, and unified cross-chat + Vault FTS5 search.

---

## 8. Unkillable Android Runtime, Embedded Media Picker & Offline-First Outbox

Designed specifically to survive aggressive OEM killers (Xiaomi HyperOS/MIUI, Samsung OneUI, Oppo ColorOS):

1. **Local-First Single Source of Truth (Room SSOT):**
   - Compose renders **100% from Room `StateFlow`**, never volatile in-memory network state.
   - Drafts debounce every `150ms` to `drafts` table (text, attachments, quoted reply).
   - Scroll position saves `(last_scroll_item_key, last_scroll_offset_px)` on scroll settle and `onPause`. Cold app relaunch after an OS kill restores the exact thread, exact pixel scroll offset, and exact half-typed draft in **`< 80ms`**.
2. **Embedded In-App Media & Document Picker:**
   - Never launches the external system Gallery intent (which commonly triggers HyperOS background process death mid-compose).
   - Builds an integrated bottom sheet using **`MediaStore` + `Paging 3` + `Coil 3`** with folder filter pills (`Recent`, `Screenshots`, `Camera`, `Downloads`), video/image badges, multi-select numbering, and hardware-downsampled thumbnails (`256×256`, `RGB_565`, `< 15 MB` RAM across 500 thumbnails).
   - Documents (PDF, Markdown, TXT, CSV, code, ZIP) import via Storage Access Framework streamed directly to app-private cache + `WorkManager` SHA-256 upload queue.
3. **`ActiveSessionService` Foreground Service Shield:**
   - Elevates process priority from killable cached (`900+`) to protected foreground (`100–200`) during active SSE streams, background uploads, Deep Research watches, or Media3 TTS playback.
   - Uses a sleek silent low-importance notification channel showing live progress (e.g., *"Streaming reply · 418K context"* or *"Uploading 3 files"*).
   - Includes a one-tap **Device Health Wizard** inside Settings linking straight to `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, MIUI Autostart, and App Battery "No Restrictions".
4. **Offline-First Outbox Queue:**
   - Sending a message in Airplane Mode or dead 5G immediately persists the `chat_nodes` row locally with `status = 'queued'`, appends to `outbox_queue`, and triggers a `WorkManager` job constrained to `NetworkType.CONNECTED` (with exponential backoff). The moment Tailscale reconnects, queued prompts fire in exact FIFO order and reconcile cleanly.
5. **Android OS Deep Integration:**
   - **Share Sheet Target:** Share text, screenshots, URLs, or PDFs directly from any app into **Gemini Custom** (*"Send to Active Chat"*, *"New Chat"*, or *"Drop into Memory Vault"*).
   - **Quick Settings Tile:** One swipe from anywhere launches instant voice dictation (`gemini-transcribe-1`) or opens **Live Companion Call**.

---

## 9. Dual Voice Engine (Infinite Gapless Neural Reader + Full-Duplex Live Companion Call)

### 9.1 Engine A: Infinite Gapless Neural Reader (`Media3` + `gemini-3.8-flash-tts`)

Built to read 5,000-word essays or technical breakdowns seamlessly on headphones with **0ms inter-sentence gaps**, paragraph seeking, and pocket lock-screen controls:

```text
Assistant Markdown Node
   │
   ▼
SpokenAstMapper (Kotlin)
   • Strips markdown syntax cleanly; expands symbols ("≥" -> "greater than or equal to")
   • Summarizes code fences naturally ("Python code block, 28 lines — skipping syntax")
   • Preserves exact [startChar, endChar] offsets per sentence mapped to Compose text spans
   • Attaches active Temperament Voice Design + dynamic per-paragraph speech_metadata style
   │
   ▼
ChunkQueue [S0, S1, S2, ..., Sn]
   ├── Lookahead Prefetch Coroutine (Ktor)
   │     • Synthesizes N, N+1, N+2 concurrently via POST /v1/voice/tts/stream
   │     • Primary: gemini-3.8-flash-tts (headerless audio/l16 24kHz PCM -> local Opus encode)
   │     • Fallback: gemini-3.8-flash-lite-tts
   │     • Persistent LRU Disk Cache: audio_cache/{nodeId}_{chunkIdx}_{voiceHash}.opus
   │
   └── AndroidX Media3 (MediaSessionService + ExoPlayer)
         • Gapless ConcatenatingMediaSource playlist (0ms sentence boundary gap)
         • Pitch-preserved speed control (0.75x – 2.5x)
         • Lock-screen, Bluetooth headset play/pause/next-paragraph controls
         • Soft animated sentence highlight in Compose + auto-scroll yielding on touch
```

- **Tap-Any-Paragraph Seek:** Tap the mini speaker icon (or long-press any paragraph → *Read from here*) to jump immediately via `audioController.playFrom(nodeId, chunkIdx)`.
- **Smart Auto-Resume:** Remember exact `(nodeId, chunkIdx, positionMs)` per thread so pausing mid-essay and coming back tomorrow picks up at the exact sentence.

### 9.2 Engine B: Real-Time Full-Duplex Companion Call (`gemini-live-duplex-1` & `gemini-live-1`)

A dedicated full-screen ambient calling mode — feels like calling a trusted friend who already remembers everything:

1. **Silent Dense Memory Pre-Seeding:** When you tap the Live Call button, the Android client hits `POST /v1/voice/live/session` on the Gateway. The Gateway creates a `v1beta` live interaction (`store=False`) and pre-seeds Zones 0–1 (active Soul Temperament + `00_CORE_IDENTITY.md` + `01_COMPANION_BOND.md` + `03_ACTIVE_FOCUS.md` + active thread's `session_state.md`) via create-time `input` with **`input_mode: "silent"`**.
   - **Default Mode:** `gemini-live-duplex-1` (full-duplex overlapping conversation, natural backchannels, fluid barge-in, 1 FPS optional camera/screen sharing; configured with verbatim Backchannel & Interruption tuning blocks matching the active Temperament).
   - **Precision / Voice-Replication Mode:** `gemini-live-1` (turn-based with `mode: "immediate"` text/voice barge-in and custom replicated voices on Tier 3 if enabled).
2. **Direct Ephemeral WebRTC Connection:** Gateway mints an ephemeral `auth_token` (`interactions.auth_tokens.create`) and returns `{interactionId, authToken, iceConfig}`. Android establishes a direct WebRTC peer connection (`echoCancellation`, `noiseSuppression`, `autoGainControl` enabled).
3. **Privacy-Safe Video Controls:** Optional camera/screen vision track is **physically stopped and removed** when toggled off (never `track.enabled = false`, avoiding wasted black-frame 1 FPS streaming). No always-on background mic capture — Live Call runs strictly during explicit user-started calls with visible active notification.
4. **Ambient Companion UI:**
   - Sculpted organic audio-reactive shader/canvas orb tinted by active Temperament.
   - **3-row Rolling Captions** keyed by `transcript_id` + `source` (`user` | `model`) handling overlapping speech gracefully.
   - Live reconnection handler for `interaction.requires_reconnection` keeping `MediaStream` tracks alive cleanly.
   - Upon call end, Gateway commits the full call transcript + key takeaways via `POST /v1/voice/live/commit` into the active DAG conversation AND triggers the Memory Weaver so **your voice calls immediately become permanent memory**.

### 9.3 Engine C: Vault-Aware Smart Dictation (`gemini-transcribe-1`)

Tapping the composer mic records crisp 16 kHz mono PCM streamed/uploaded to `POST /v1/voice/stt/transcribe` backed by `gemini-transcribe-1` (`v1beta`, `smart` mode with punctuation/self-correction editing). Because the Gateway attaches `vault/04_CUSTOM_VOCABULARY.json` (up to `1,000` terms auto-learned from your chats, codebases, and projects), domain names, acronyms, friend names, and project terms transcribe cleanly without frustrating autocorrect fixes.

---

## 10. Proactive Power-User UX Innovations

Four flagship surfaces engineered proactively to make **Gemini Custom** feel like a personal research workstation no commercial app offers:

### 10.1 Context X-Ray ("Glass Box" Memory Inspector)
Tapping the composer's live token pill (e.g., `418K / 1.0M · 94% cached · 7 files`) slides open a crystal-clear inspection sheet showing:
- Stacked horizontal bar visualizing **Zones 0–5** (Soul, Identity, Projects, Genesis, History, Dynamic Recall).
- Exact list of every Vault file loaded into this turn, token count, and *why* it was included (`always_include`, `active_project`, or `decision2_score: 2.87 · noul: 0.94`).
- One-tap **Pin / Unpin** toggles to lock or exclude any file on the fly.
- Verified green badge confirming **Turn #1 Genesis Locked** and exact count of archived middle turns (if any).
- Exact KV prefix cache hit percentage and latency breakdown (`Recall Scout: 118ms`, `TTFT: 640ms`).

### 10.2 Mobile Living Memory Studio
A dedicated top-level tab/destination giving you full ownership over your companion's mind right from your phone:
- **Vault File Explorer:** Browse `identity/`, `projects/`, `domains/`, `people/`, `episodic/` with instant full-text search and token-size badges.
- **Native Markdown Reader & Editor:** Edit any memory file directly on your phone; saving commits to `vault/.git/` and re-embeds automatically.
- **Git Diff & Rollback Timeline:** Inspect every rewrite made by the background Memory Weaver daemon (`+42 / -6 lines`) with one-tap rollback to any prior commit SHA.
- **Belief Evolution View:** Clean timeline rendering `superseded_beliefs.jsonl` (*"How your engineering preferences & goals shifted over time"*).
- **Text-Selection "Teach Memory":** Highlight any sentence inside any chat message → tap **`Remember`** in the floating selection bar to route straight to `commit_memory_note(priority="immediate")`.

### 10.3 Artifact Canvas & Version Diff Sheet
Whenever the assistant generates substantial code files, architecture blueprints, SQL schemas, Mermaid diagrams, or self-contained interactive HTML/SVG prototypes:
- Displays a sleek inline **Artifact Card** (never bloating the chat stream unnecessarily if the user toggles compact mode).
- Tapping opens a full-screen **Artifact Canvas** with:
  - Syntax-highlighted code viewer with line numbers & instant copy/share/export.
  - Sandboxed `WebView` live preview for HTML/SVG/Mermaid (JS isolated, zero network permissions by default).
  - **Version Diff Switcher (`v1 → v2 → v3`)** when iterating across multiple turns on the same artifact.
  - One-tap **"Save to Project Dossier"** pushing the spec directly into `vault/projects/<slug>/`.

### 10.4 Async Deep Research Mission Control
Trigger `deep-research-preview-04-2026` or `deep-research-max-preview-04-2026` (`background=True`) directly from the composer menu when facing a heavy research topic. Keep chatting normally in other threads while a live Mission pill tracks progress via Gateway WebSocket; completion triggers a rich notification and inserts a clean formatted report with clickable citations straight into your DAG thread (and optionally saves a full dossier into `vault/domains/`).

---

## 11. Complete Monorepo & Multi-Module Directory Map

```text
GEMINI CUSTOM/
├── GEMINI_CUSTOM_BLUEPRINT.md               # This canonical master spec
├── .gitignore
├── scripts/
│   ├── start_gateway.ps1                    # Windows 11 launcher (uv + Tailscale binding check)
│   ├── install_startup_task.ps1             # Optional Windows Task Scheduler auto-start
│   └── build_release_apk.ps1                # Gradle release build + Baseline Profile + APK check
│
├── vault/                                   # Git-versioned Mnemosyne Living Memory Vault (local, never pushed publicly)
│   ├── .git/
│   ├── 00_CORE_IDENTITY.md
│   ├── 01_COMPANION_BOND.md
│   ├── 02_HABITS_AND_WORKFLOWS.md
│   ├── 03_ACTIVE_FOCUS.md
│   ├── 04_CUSTOM_VOCABULARY.json
│   ├── soul_profiles/                       # Saved custom Soul Forge vectors
│   ├── projects/
│   ├── domains/
│   ├── people/
│   ├── episodic/
│   ├── sessions/                            # Zone 3 per-thread session_state.md ledgers
│   └── ledger/
│       ├── observations.jsonl
│       ├── pending_delta.jsonl
│       └── superseded_beliefs.jsonl
│
├── gateway/                                 # Python 3.12+ · FastAPI · uv
│   ├── pyproject.toml
│   ├── uv.lock
│   ├── .env.example
│   ├── app/
│   │   ├── main.py                          # FastAPI factory, lifespan daemons, Tailscale auth middleware
│   │   ├── config.py                        # Pydantic v2 settings (models, caps, paths, keys)
│   │   ├── auth.py                          # Device bearer verification + QR pairing generator
│   │   ├── api/
│   │   │   ├── chat.py                      # /v1/chat/stream, resume, cancel, arena
│   │   │   ├── sync.py                      # /v1/sync/delta, /v1/sync/live WSS
│   │   │   ├── memory.py                    # /v1/memory/vault/*, diffs, rollback, beliefs, manifest
│   │   │   ├── search.py                    # /v1/search/chat/{id}, /v1/search/global
│   │   │   ├── media.py                     # /v1/upload, /v1/media/{id}
│   │   │   ├── voice.py                     # /v1/voice/tts/stream, stt, live/session, live/commit
│   │   │   └── research.py                  # /v1/research/start, poll, cancel
│   │   ├── core/
│   │   │   ├── db.py                        # SQLite WAL store (stream ring buffer, sync seq, FTS5, media index)
│   │   │   ├── stream_broker.py             # Detached asyncio task runner + Last-Event-ID replay
│   │   │   ├── context_compiler.py          # 6-Zone Prefix-Cached 1M Context Compiler + presets
│   │   │   ├── token_counter.py             # Fast local estimator + upstream usage reconciliation
│   │   │   └── tool_executor.py             # Safe execution of the 6 live intra-chat & vault tools
│   │   ├── memory/
│   │   │   ├── vault_fs.py                  # Atomic reads/writes, YAML frontmatter parser, Git ops
│   │   │   ├── vector_store.py              # LanceDB + gemini-embedding-2 (1536d, task-prefixed)
│   │   │   ├── recall_scout.py              # 4-stage hybrid RRF + gemini-decision-2 gatekeeper
│   │   │   ├── weaver_micro.py              # Loop A post-turn micro-harvester (gemini-3.5-flash-lite)
│   │   │   └── weaver_compiler.py           # Loop B deep dossier rebuild (gemini-4-neon) + belief diffing
│   │   ├── soul/
│   │   │   ├── constitution.py              # Anti-slop hard rules + mode detection (WORK_DEEP/COMPANION)
│   │   │   ├── temperaments.py              # 4 grounded natures + 6-axis Soul Forge compiler
│   │   │   └── voice_binding.py             # TTS Voice Design styles + verbatim Duplex tuning knobs
│   │   ├── providers/
│   │   │   ├── base.py                      # Unified ProviderEvent interface
│   │   │   ├── gemini_adapter.py            # Official google-genai ≥ 3.11.0 (v1 + v1beta)
│   │   │   ├── openai_adapter.py            # Official OpenAI SDK (Responses API)
│   │   │   ├── anthropic_adapter.py         # Official Anthropic SDK (Messages API + cache)
│   │   │   └── local_adapter.py             # OpenAI-compatible vLLM/Ollama adapter
│   │   └── voice/
│   │       ├── tts_service.py               # gemini-3.8-flash-tts / lite streaming + PCM/Opus framing
│   │       ├── stt_service.py               # gemini-transcribe-1 + custom_vocabulary sync
│   │       └── live_service.py              # Live Interactions silent seeding + ephemeral auth_tokens
│   └── tests/
│       ├── test_context_compiler.py
│       ├── test_recall_scout.py
│       ├── test_stream_resume.py
│       └── test_vault_git_atomic.py
│
└── android/                                 # Kotlin 2.1 · Gradle Kotlin DSL · Version Catalog
    ├── settings.gradle.kts
    ├── build.gradle.kts
    ├── gradle/libs.versions.toml
    ├── app/                                 # Entrypoint, Hilt graph, NavHost, Share target, QS Tile
    ├── core/
    │   ├── model/                           # @Immutable domain models, DTOs, ContextManifest, SoulVector
    │   ├── designsystem/                    # DesignTokens.kt, themes, typography, springs, haptic helpers
    │   ├── database/                        # Room DB, DAOs, FTS5 migrations, SSOT repositories
    │   └── network/                         # Ktor HTTP/2 SSE client, Last-Event-ID reconnect, Tailscale auth
    ├── feature/
    │   ├── chat/                            # Block-sealed IncrementalMarkdownParser, 120Hz LazyColumn,
    │   │                                    # In-Chat Search, Haptic Turn Minimap, DAG Branching,
    │   │                                    # Arena Synthesis Merge, FloatingPillComposer, Embedded Picker
    │   ├── memory/                          # Memory Studio, Vault editor, Git diff viewer, Context X-Ray
    │   ├── voice/                           # SpokenAstMapper, Media3 TtsPlaybackService, WebRTC Live Call UI
    │   ├── artifacts/                       # Code/Mermaid/HTML sandbox canvas + v1->v2 diff viewer
    │   └── settings/                        # Pairing QR scanner, Soul Forge sliders, OEM Battery Wizard
    ├── service/                             # ActiveSessionService (OOM shield), OutboxSyncWorker
    ├── baselineprofile/                     # Macro-generated AOT Baseline Profile
    └── macrobenchmark/                      # Automated 120Hz FrameTiming + ColdStart benchmarks
```

### 11.1 Core Dependency Stack (Pinned Minimum Targets)
- **Android:** Kotlin `2.1+`, Compose BOM (Material 3 Expressive), Room `2.7+` (SQLite + FTS5), Ktor Client `3.x` (OkHttp HTTP/2 engine + SSE), Hilt, Kotlinx Serialization + Immutable Collections (`PersistentList`), AndroidX Media3 (`ExoPlayer` + `MediaSessionService`), Coil `3.x`, Paging `3.x`, WorkManager, Android WebRTC SDK.
- **Gateway:** Python `3.12+`, `uv`, FastAPI, Uvicorn (HTTP/2/WebSocket), `google-genai >= 3.11.0`, `openai`, `anthropic`, `lancedb`, `aiosqlite`, `pydantic v2`, `pyyaml`, `gitpython`, `opuslib`/`ffmpeg` (optional PCM→Opus framing).

---

## 12. Engineering SLAs, Macrobenchmarks & Verification Matrix

No phase is considered "done" on vibes — every critical requirement has a measurable pass/fail target verified before shipping:

| Subsystem | Metric | Target SLA | Verification Method |
| :--- | :--- | :--- | :--- |
| **120Hz Compose UI** | Frame duration during active `80 tok/s` streaming + fast fling | `P95 < 7.5ms` · `P99 < 11.0ms` · `0` dropped frames > `16ms` | `:macrobenchmark` `FrameTimingMetric` on physical 120Hz phone |
| **Cold Start Restore** | Process launch to exact pixel scroll position + unsent draft | `< 80ms` (warm) · `< 450ms` (cold process death) | `:macrobenchmark` `StartupTimingMetric` + HyperOS kill test |
| **In-Chat Search** | Local FTS5 query across a `1,000`-turn mega-thread | `< 5ms` P95 | Instrumented Room DAO benchmark |
| **Pre-Turn Recall Scout** | Hybrid FTS5 + LanceDB + RRF + `gemini-decision-2` pass | `< 180ms` P95 | Gateway pytest timing harness over 100 Vault files / 50K turns |
| **Prefix Cache Efficiency** | Implicit KV cache hit ratio across turns 2–20 (Dense 600K) | **`≥ 90%`** cached input tokens | Logged `context.manifest` `cache_hit_pct` telemetry |
| **Long-Chat Recall** | Exact quote recall of **Turn #1 Genesis** + mid-thread needles | **100%** accuracy at Turn #50, #200, and #500 | Automated needle-in-a-haystack integration test suite |
| **Stream Resilience** | Lost/duplicated tokens across Airplane Mode toggle / Wi-Fi→5G | **0 lost · 0 duplicated** | Gateway `test_stream_resume.py` + live device handoff test |
| **Gapless Neural TTS** | Inter-sentence silence gap on ExoPlayer playlist | **`0ms` audible stall** (buffer pre-filled 3 chunks ahead) | Audio waveform check + headphone pocket lock-screen test |
| **Live Duplex Call** | Speech barge-in flush & memory pre-seed recall | Clean interruption + accurate Vault fact recall on Turn 1 | Live end-to-end WebRTC call test + transcript commit verification |
| **OEM Survival** | App state intact after 20 min background + 100-photo picker use | **Zero process wipes · zero blank reloads** | Real device soak test on HyperOS/MIUI |

---

## 13. 6-Phase Production Build Roadmap

Each phase produces a concrete, verified deliverable before moving to the next — zero rushed hacks, zero half-wired stubs.

### Phase 1 — Monorepo Foundation, Gateway Core & Official Multi-Provider Adapters
- Initialize `gateway/`, `vault/`, and `android/` workspace structure, `.gitignore`, and `uv` environment.
- Implement `config.py`, Tailscale bearer device auth + QR pairing payload, SQLite WAL database (`stream_events`, `sync_log`, `media_index`), and the **Detached `StreamBroker`** with `Last-Event-ID` lossless replay.
- Build official SDK adapters: **`gemini_adapter.py`** (`google-genai >= 3.11.0`, `v1` + `v1beta`), `openai_adapter.py`, `anthropic_adapter.py`, and `local_adapter.py`.
- **Exit Gate:** Streaming `POST /v1/chat/stream` verified over Tailscale, killing the client mid-stream and resuming with zero lost tokens passes `test_stream_resume.py`.

### Phase 2 — Mnemosyne Living Memory Engine (Vault, 1M Context Compiler, Recall Scout & Weaver)
- Implement `vault_fs.py` (atomic writes, YAML frontmatter, auto `.git` commits, path containment checks) and seed starter Vault structure (`00_CORE_IDENTITY.md` .. `04_CUSTOM_VOCABULARY.json`).
- Build `vector_store.py` (LanceDB + `gemini-embedding-2` 1536d with proper task-prefix formatting), `recall_scout.py` (4-stage hybrid RRF + full-file promotion + `gemini-decision-2` batch gatekeeper), and `context_compiler.py` (6-Zone deterministic prefix-cached assembly + 4 density presets + non-evictable Zone 3 Genesis locking).
- Implement `tool_executor.py` exposing all 6 live intra-chat & Vault search tools.
- Build `weaver_micro.py` (`gemini-3.5-flash-lite`) and `weaver_compiler.py` (`gemini-4-neon` dossier rebuilding + `superseded_beliefs.jsonl` + custom vocab sync).
- **Exit Gate:** Automated 200-turn mega-thread test confirms 100% Turn #1 recall, `≥ 90%` cache hit rate, `< 180ms` Recall Scout, and clean Git diff commits from Memory Weaver.

### Phase 3 — Soul, Temperament & Companionship Engine
- Implement `constitution.py` (Anti-Slop hard rules + `WORK_DEEP` / `COMPANION` / `HYBRID` register inference).
- Implement `temperaments.py` (4 grounded natures + 6-axis Soul Forge compiler) and `voice_binding.py` (pairing each temperament to `gemini-3.8-flash-tts` Voice Design styles and verbatim `gemini-live-duplex-1` Backchannel/Interruption blocks).
- Expose Soul profile CRUD endpoints and wire Zone 0 byte-stable compilation into `context_compiler.py`.
- **Exit Gate:** Side-by-side eval across work and late-night companion prompts verifying zero hollow validation clichés, crisp technical rigor when coding, and distinct voice identity per temperament.

### Phase 4 — Native Android Multi-Module Core, 120Hz Design System & Unkillable Storage
- Scaffold Gradle multi-module Kotlin 2.1 project (`:app`, `:core:model`, `:core:designsystem`, `:core:database`, `:core:network`, `:feature:*`, `:baselineprofile`, `:macrobenchmark`).
- Lock `DesignTokens.kt` (Obsidian OLED, Warm Graphite, Pixel Dynamic Material You, typography, Expressive springs, haptic vocabulary).
- Build Room SQLite + FTS5 schema (Section 7.1), SSOT repositories, Ktor HTTP/2 SSE client with automatic `Last-Event-ID` resume, `ActiveSessionService` OOM shield, `OutboxSyncWorker`, QR Pairing flow, and OEM Battery Health Wizard.
- **Exit Gate:** App installs on phone, pairs via QR over Tailscale, survives offline queue sends and forced OS background pressure with `< 80ms` cold draft/scroll restore.

### Phase 5 — Flagship Chat Experience, 120Hz Markdown, In-Chat Search & Power Tools
- Build **Block-Sealed `IncrementalMarkdownParser`** + block-flattened `LazyColumn` synchronized via `withFrameNanos`, RenderThread IME choreography, and gesture-yielding magnetic auto-scroll.
- Build **Inline In-Chat Search** (Keyword / Exact-Regex / Semantic, match counter, filter chips, highlighted prose & code) + **120Hz Haptic Turn Minimap Scrubber** + 1-tap Genesis Jump.
- Wire **DAG Branching (`< 2 / 3 >`)**, Cross-Model Regenerate, Parallel Arena & Synthesis Merge Node, Pin-to-Zone-3 Anchor, Smart Fork, Floating Pill Composer, and **Embedded `MediaStore` + `Paging 3` Picker**.
- Ship **Context X-Ray**, **Artifact Canvas (`v1 → v2` diff + sandbox preview)**, **Deep Research Mission Control**, Share Sheet receiver, and Quick Settings Tile.
- **Exit Gate:** Full end-to-end daily-driver usability verified on device with locked 120Hz streaming & scrolling.

### Phase 6 — Mobile Memory Studio, Dual Voice Engine, Benchmarks & Release APK
- Build **Memory Studio** (Vault explorer, Markdown editor, Git diff & rollback timeline, belief evolution view, text-selection *Remember* action).
- Build **Dual Voice Engine**:
  - `SpokenAstMapper` + Media3 `TtsPlaybackService` (`gemini-3.8-flash-tts` 3-chunk prefetch, Opus disk cache, tap-any-paragraph seek, sentence highlight, lock-screen controls).
  - Full-screen **Live Companion Call** (WebRTC `gemini-live-duplex-1` / `gemini-live-1`, silent Vault pre-seeding, ambient shader orb, 3-row rolling captions, safe video track stop, post-call DAG + Weaver commit).
  - Vault-aware **Smart Dictation** (`gemini-transcribe-1` with synced custom vocab).
- Generate `:baselineprofile` AOT profile, run `:macrobenchmark` 120Hz & cold-start verification suite against Section 12 SLAs, sign and output installable **`GeminiCustom-release.apk`**.
- **Exit Gate:** Every SLA in Section 12 passes on physical hardware; production APK installed and running cleanly as daily driver.
