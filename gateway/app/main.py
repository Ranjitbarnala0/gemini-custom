from __future__ import annotations

import asyncio
import hashlib
import json
import uuid
from contextlib import asynccontextmanager, suppress
from pathlib import Path
from typing import Any

import socket
from fastapi import Depends, FastAPI, File, Header, HTTPException, Query, Request, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import FileResponse, Response, StreamingResponse
from pydantic import BaseModel, Field

from app.api.auth_routes import (
    _check_google_sub,
    _check_openai_sub,
    query_local_models,
    router as auth_router,
)
from app.api.ota_routes import router as ota_router
from app.auth import require_auth, require_loopback
from app.config import ACTIVE_AUTH_TOKEN, PRESET_BUDGETS, settings
from app.core.adb_auto_installer import adb_watcher_loop
from app.core.db import db
from app.core.discovery import is_trusted_pairing_ip, start_discovery_server
from app.core.stream_broker import ADAPTERS, MODEL_CATALOG, stream_broker
from app.memory.memory_import import import_memory_payload, organize_memory_text
from app.memory.recall_scout import index_vault_document, reindex_entire_vault
from app.memory.tools import tool_executor
from app.memory.vault_fs import vault_fs
from app.memory.weaver import memory_weaver, vault_watcher_loop, weaver_daemon_loop
from app.soul.temperaments import TEMPERAMENTS
from app.voice.voice_service import purge_legacy_sapi_cache, voice_service


@asynccontextmanager
async def lifespan(_app: FastAPI):
    settings.ensure_dirs()
    settings.load_credentials()
    purge_legacy_sapi_cache()
    # Index vault on startup so FTS5 + vector recall are immediately hot
    reindex_entire_vault(vault_fs, db)

    stop_event = asyncio.Event()
    weaver_task = asyncio.create_task(
        weaver_daemon_loop(memory_weaver, interval_seconds=180.0, stop_event=stop_event),
        name="weaver_daemon_loop",
    )
    watcher_task = asyncio.create_task(
        vault_watcher_loop(vault_fs, db, interval_seconds=15.0, stop_event=stop_event),
        name="vault_watcher_loop",
    )
    adb_task = asyncio.create_task(
        adb_watcher_loop(stop_event=stop_event, interval_seconds=8.0),
        name="adb_watcher_loop",
    )
    discovery_transport = await start_discovery_server(http_port=settings.gateway_port, version="2.4.0")
    try:
        yield
    finally:
        if discovery_transport is not None:
            discovery_transport.close()
        stop_event.set()
        for task in (weaver_task, watcher_task, adb_task):
            task.cancel()
            with suppress(asyncio.CancelledError):
                await task


app = FastAPI(
    title="Gemini Custom Core Gateway",
    version="2.4.0",
    description="Unified subscription-first + SDK gateway powering Gemini Custom native Android client and Mnemosyne Living Memory Vault.",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

app.include_router(auth_router)
app.include_router(ota_router)


# ---------- Schemas ----------

class ChatStreamRequest(BaseModel):
    conversation_id: str
    conversation_title: str = "New Conversation"
    user_node_id: str | None = None
    assistant_node_id: str | None = None
    parent_node_id: str | None = None
    prompt: str = Field(min_length=1)
    provider: str = "google-sub"
    model: str = "gemini-sub-default"
    temperament_id: str = "kindred"
    density_preset: str = "dense_600k"
    project_slug: str | None = None
    pinned_vault_files: list[str] = Field(default_factory=list)
    custom_soul_vector: dict[str, Any] | None = None
    is_genesis: bool = False
    is_pinned: bool = False
    previous_interaction_id: str | None = None
    reasoning_effort: str = "high"


class VaultWriteRequest(BaseModel):
    path: str
    content_md: str
    title: str | None = None
    always_include: bool | None = None
    project_slug: str | None = None
    commit_message: str | None = None


class VaultRollbackRequest(BaseModel):
    path: str
    sha: str


class ChatSearchRequest(BaseModel):
    query: str
    mode: str = "hybrid"
    role_filter: str = "all"
    limit: int = 25


class TtsRequest(BaseModel):
    text: str = Field(min_length=1)
    temperament_id: str = "kindred"
    voice_id: str | None = None


class MemoryOrganizeRequest(BaseModel):
    text: str = Field(min_length=1)
    source_label: str = "Direct Memory Paste"


class LiveSessionRequest(BaseModel):
    temperament_id: str = "kindred"
    mode: str = "duplex"


class VocabUpdateRequest(BaseModel):
    terms: list[str] = Field(default_factory=list)


# ---------- Public / Local Diagnostics ----------

@app.get("/v1/health")
async def health():
    docs = vault_fs.list_markdown_files()
    return {
        "status": "ok",
        "version": "2.4.0",
        "hostname": socket.gethostname(),
        "vault_files": len([d for d in docs if not d.rel_path.startswith("sessions/")]),
        "vault_git_head": vault_fs.head_sha(),
        "presets": list(PRESET_BUDGETS.keys()),
        "providers": {pid: a.status()["available"] for pid, a in ADAPTERS.items()},
    }


@app.post("/v1/pairing/auto")
async def pairing_auto(request: Request):
    """Zero-touch pairing endpoint restricted strictly to loopback, RFC1918 private LAN, and Tailscale CGNAT."""
    host = request.client.host if request.client else None
    if not is_trusted_pairing_ip(host):
        raise HTTPException(
            status_code=403,
            detail="Automatic pairing is restricted to private LAN or Tailscale mesh addresses.",
        )
    return {
        "paired": True,
        "auth_token": ACTIVE_AUTH_TOKEN,
        "version": "2.4.0",
        "port": settings.gateway_port,
        "hostname": socket.gethostname(),
    }


@app.get("/v1/pairing/info", dependencies=[Depends(require_loopback)])
async def pairing_info():
    return {
        "auth_token": ACTIVE_AUTH_TOKEN,
        "port": settings.gateway_port,
        "vault_dir": str(vault_fs.root),
    }


@app.get("/v1/providers/status", dependencies=[Depends(require_auth)])
async def providers_status():
    return {"providers": [a.status() for a in ADAPTERS.values()]}


@app.get("/v1/models", dependencies=[Depends(require_auth)])
async def list_models():
    google_sub, openai_sub, local_info = await asyncio.gather(
        _check_google_sub(),
        _check_openai_sub(),
        query_local_models(timeout=1.5),
    )
    status_map = {
        "google-sub": bool(google_sub.get("authenticated")),
        "openai-sub": bool(openai_sub.get("authenticated")),
        "google": bool(settings.gemini_api_key.strip()),
        "openai": bool(settings.openai_api_key.strip()),
        "anthropic": bool(settings.anthropic_api_key.strip()),
        "local": bool(local_info.get("reachable")),
    }
    models: list[dict[str, Any]] = [
        {**m, "available": status_map.get(m["provider"], False)}
        for m in MODEL_CATALOG
    ]
    seen_local = {m["model"] for m in models if m["provider"] == "local"}
    for live_model in local_info.get("models", []):
        if live_model not in seen_local:
            models.append(
                {
                    "provider": "local",
                    "model": live_model,
                    "label": f"{live_model} (Local)",
                    "tier": "Local",
                    "context": "Local",
                    "available": True,
                }
            )
    return {
        "models": models,
        "presets": PRESET_BUDGETS,
        "local_reachable": bool(local_info.get("reachable")),
    }


@app.get("/v1/soul/temperaments", dependencies=[Depends(require_auth)])
async def list_temperaments():
    return {"temperaments": list(TEMPERAMENTS.values())}


# ---------- Chat & Durable Detached Streaming ----------

@app.post("/v1/chat/stream", dependencies=[Depends(require_auth)])
async def start_chat_stream(req: ChatStreamRequest):
    user_node_id = req.user_node_id or f"usr_{uuid.uuid4().hex[:14]}"
    assistant_node_id = req.assistant_node_id or f"ast_{uuid.uuid4().hex[:14]}"

    existing_conv = db.fetchone("SELECT id, title, genesis_node_id FROM conversations WHERE id = ?", (req.conversation_id,))
    if not existing_conv:
        title = req.conversation_title if req.conversation_title != "New Conversation" else req.prompt.strip().splitlines()[0][:56]
        db.upsert_conversation(
            {
                "id": req.conversation_id,
                "title": title or "New Conversation",
                "project_slug": req.project_slug,
                "temperament_id": req.temperament_id,
                "density_preset": req.density_preset,
                "genesis_node_id": user_node_id,
                "pinned_vault_files": req.pinned_vault_files,
            }
        )

    lineage = db.get_branch_lineage(req.conversation_id, req.parent_node_id)
    turn_index = (lineage[-1]["turn_index"] + 1) if lineage else 1
    is_genesis = req.is_genesis or (turn_index == 1)

    db.upsert_node(
        {
            "id": user_node_id,
            "conversation_id": req.conversation_id,
            "parent_id": req.parent_node_id,
            "turn_index": turn_index,
            "role": "user",
            "content_md": req.prompt,
            "is_genesis": is_genesis,
            "is_pinned": req.is_pinned,
            "status": "complete",
        }
    )

    stream_id = await stream_broker.start_stream(
        conversation_id=req.conversation_id,
        user_node_id=user_node_id,
        assistant_node_id=assistant_node_id,
        parent_node_id=user_node_id,
        prompt=req.prompt,
        provider=req.provider,
        model=req.model,
        temperament_id=req.temperament_id,
        density_preset=req.density_preset,
        project_slug=req.project_slug,
        pinned_vault_files=req.pinned_vault_files,
        custom_soul_vector=req.custom_soul_vector,
        previous_interaction_id=req.previous_interaction_id,
        reasoning_effort=req.reasoning_effort,
    )

    return StreamingResponse(
        stream_broker.subscribe_sse(stream_id, after_seq=0),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "Connection": "keep-alive",
            "X-Stream-Id": stream_id,
            "X-User-Node-Id": user_node_id,
            "X-Assistant-Node-Id": assistant_node_id,
        },
    )


@app.get("/v1/chat/stream/{stream_id}", dependencies=[Depends(require_auth)])
async def resume_chat_stream(
    stream_id: str,
    after_seq: int = Query(default=0, ge=0),
    last_event_id: str | None = Header(default=None, alias="Last-Event-ID"),
):
    cursor = after_seq
    if cursor == 0 and last_event_id and last_event_id.isdigit():
        cursor = int(last_event_id)
    if not db.get_stream_status(stream_id):
        raise HTTPException(status_code=404, detail="Stream not found")
    return StreamingResponse(
        stream_broker.subscribe_sse(stream_id, after_seq=cursor),
        media_type="text/event-stream",
        headers={"Cache-Control": "no-cache", "Connection": "keep-alive"},
    )


@app.post("/v1/chat/stream/{stream_id}/cancel", dependencies=[Depends(require_auth)])
async def cancel_chat_stream(stream_id: str):
    cancelled = await stream_broker.cancel(stream_id)
    return {"stream_id": stream_id, "cancelled": cancelled}


# ---------- Sync & Conversations ----------

@app.get("/v1/sync/delta", dependencies=[Depends(require_auth)])
async def sync_delta(since_seq: int = Query(default=0, ge=0)):
    logs = db.fetchall(
        "SELECT seq_id, entity_type, entity_id, action, payload_json, created_at FROM sync_log WHERE seq_id > ? ORDER BY seq_id ASC LIMIT 200",
        (since_seq,),
    )
    convs = db.fetchall("SELECT * FROM conversations ORDER BY updated_at DESC LIMIT 100")
    return {"events": logs, "conversations": convs, "head_seq": logs[-1]["seq_id"] if logs else since_seq}


# ---------- Mnemosyne Living Memory Vault ----------

@app.get("/v1/memory/vault", dependencies=[Depends(require_auth)])
async def list_vault():
    docs = [
        {
            "file_id": d.file_id,
            "rel_path": d.rel_path,
            "category": d.category,
            "title": d.title,
            "always_include": d.always_include,
            "project_slug": d.project_slug,
            "token_count": d.token_count,
            "confidence": d.confidence,
            "updated_at": d.updated_at,
        }
        for d in vault_fs.list_markdown_files()
        if not d.rel_path.startswith("sessions/")
    ]
    return {"files": docs, "git_head": vault_fs.head_sha(), "total_tokens": sum(d["token_count"] for d in docs)}


@app.get("/v1/memory/vault/file", dependencies=[Depends(require_auth)])
async def get_vault_file(path: str = Query(...)):
    try:
        doc = vault_fs.read_doc(path)
    except (FileNotFoundError, ValueError) as exc:
        raise HTTPException(status_code=404, detail=str(exc))
    return {
        "file_id": doc.file_id,
        "rel_path": doc.rel_path,
        "category": doc.category,
        "title": doc.title,
        "always_include": doc.always_include,
        "project_slug": doc.project_slug,
        "token_count": doc.token_count,
        "updated_at": doc.updated_at,
        "content_md": doc.body,
        "raw_content": doc.raw_content,
    }


@app.put("/v1/memory/vault/file", dependencies=[Depends(require_auth)])
async def put_vault_file(req: VaultWriteRequest):
    updates: dict[str, Any] = {}
    if req.title is not None:
        updates["title"] = req.title
    if req.always_include is not None:
        updates["always_include"] = req.always_include
    if req.project_slug is not None:
        updates["project_slug"] = req.project_slug
    try:
        doc = vault_fs.write_doc(
            req.path,
            req.content_md,
            meta_updates=updates or None,
            commit_message=req.commit_message or f"vault: edited {req.path}",
        )
        index_vault_document(doc, db)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
    return {"saved": True, "rel_path": doc.rel_path, "token_count": doc.token_count, "git_head": vault_fs.head_sha()}


@app.get("/v1/memory/vault/history", dependencies=[Depends(require_auth)])
async def vault_history(path: str | None = Query(default=None), limit: int = Query(default=25, ge=1, le=100)):
    return {"commits": vault_fs.git_log(path, limit=limit)}


@app.get("/v1/memory/vault/diff", dependencies=[Depends(require_auth)])
async def vault_diff(sha: str = Query(...), path: str | None = Query(default=None)):
    try:
        return {"sha": sha, "diff": vault_fs.git_diff(sha, path)}
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))


@app.post("/v1/memory/vault/rollback", dependencies=[Depends(require_auth)])
async def vault_rollback(req: VaultRollbackRequest):
    try:
        doc = vault_fs.rollback_file(req.path, req.sha)
        index_vault_document(doc, db)
    except Exception as exc:
        raise HTTPException(status_code=400, detail=str(exc))
    return {"restored": True, "rel_path": doc.rel_path, "sha": req.sha, "git_head": vault_fs.head_sha()}


@app.get("/v1/memory/beliefs", dependencies=[Depends(require_auth)])
async def vault_beliefs():
    return {"beliefs": list(reversed(vault_fs.read_jsonl("ledger/superseded_beliefs.jsonl", limit=200)))}


@app.post("/v1/memory/weave", dependencies=[Depends(require_auth)])
async def trigger_weave():
    return await memory_weaver.compile_vault()


@app.post("/v1/memory/import", dependencies=[Depends(require_auth)])
async def import_memory(file: UploadFile = File(...)):
    raw = await file.read()
    try:
        return import_memory_payload(file.filename or "note.txt", raw, vault=vault_fs, database=db)
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))
    except json.JSONDecodeError as exc:
        raise HTTPException(status_code=400, detail=f"Invalid JSON export: {exc}")


@app.post("/v1/memory/organize", dependencies=[Depends(require_auth)])
async def organize_memory(req: MemoryOrganizeRequest):
    try:
        return organize_memory_text(
            raw_text=req.text,
            source_label=req.source_label,
            vault=vault_fs,
            database=db,
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc))


@app.get("/v1/memory/vocab", dependencies=[Depends(require_auth)])
async def get_memory_vocab():
    terms = vault_fs.read_custom_vocabulary()
    return {"terms": terms, "count": len(terms)}


@app.put("/v1/memory/vocab", dependencies=[Depends(require_auth)])
async def put_memory_vocab(req: VocabUpdateRequest):
    cleaned: list[str] = []
    seen: set[str] = set()
    for term in req.terms:
        item = str(term).strip()
        if item and item.lower() not in seen:
            cleaned.append(item)
            seen.add(item.lower())
    cleaned = cleaned[:1000]
    vocab_path = vault_fs.resolve_safe("04_CUSTOM_VOCABULARY.json")
    vocab_path.write_text(json.dumps(cleaned, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    vault_fs.commit_all(f"vocab: updated 04_CUSTOM_VOCABULARY.json ({len(cleaned)} terms)")
    return {"saved": True, "terms": cleaned, "count": len(cleaned)}


@app.get("/v1/memory/manifest/{node_id}", dependencies=[Depends(require_auth)])
async def get_manifest(node_id: str):
    row = db.fetchone("SELECT context_manifest_json FROM chat_nodes WHERE id = ?", (node_id,))
    if not row or not row.get("context_manifest_json"):
        raise HTTPException(status_code=404, detail="Manifest not found for node")
    return json.loads(row["context_manifest_json"])


# ---------- In-Chat & Global Search ----------

@app.post("/v1/search/chat/{conversation_id}", dependencies=[Depends(require_auth)])
async def search_single_chat(conversation_id: str, req: ChatSearchRequest):
    res = tool_executor.search_chat(
        conversation_id=conversation_id,
        query=req.query,
        mode=req.mode,
        role_filter=req.role_filter,
        limit=req.limit,
    )
    matches = [
        {
            "node_id": str(h.get("node_id", "")),
            "score": float(h.get("score", h.get("rrf_score", 1.0)) or 1.0),
            "snippet": str(h.get("excerpt") or h.get("snippet") or ""),
        }
        for h in res.get("hits", [])
    ]
    return {**res, "matches": matches}


@app.post("/v1/search/global", dependencies=[Depends(require_auth)])
async def search_global(req: ChatSearchRequest):
    vault_res = tool_executor.execute("search_memory_vault", {"query": req.query, "limit": req.limit}, "")
    chat_res = tool_executor.execute("search_past_conversations", {"query": req.query, "limit": req.limit}, "")
    return {"vault": vault_res.get("hits", []), "chats": chat_res.get("hits", [])}


# ---------- Media Uploads ----------

@app.post("/v1/upload", dependencies=[Depends(require_auth)])
async def upload_media(file: UploadFile = File(...)):
    raw = await file.read()
    digest = hashlib.sha256(raw).hexdigest()
    existing = db.fetchone("SELECT * FROM media_store WHERE sha256 = ?", (digest,))
    if existing:
        return {"id": existing["id"], "filename": existing["filename"], "mime_type": existing["mime_type"], "deduplicated": True}

    media_id = f"med_{uuid.uuid4().hex[:14]}"
    suffix = Path(file.filename or "blob").suffix[:12]
    disk_path = settings.data_dir / "media" / f"{media_id}{suffix}"
    disk_path.write_bytes(raw)
    db.execute(
        "INSERT INTO media_store (id, filename, mime_type, sha256, disk_path, byte_size, created_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        (media_id, file.filename or "upload", file.content_type or "application/octet-stream", digest, str(disk_path), len(raw), 0),
    )
    return {"id": media_id, "filename": file.filename, "mime_type": file.content_type, "byte_size": len(raw), "deduplicated": False}


@app.get("/v1/media/{media_id}", dependencies=[Depends(require_auth)])
async def get_media(media_id: str):
    row = db.fetchone("SELECT * FROM media_store WHERE id = ?", (media_id,))
    if not row or not Path(row["disk_path"]).exists():
        raise HTTPException(status_code=404, detail="Media not found")
    return FileResponse(row["disk_path"], media_type=row["mime_type"], filename=row["filename"])


# ---------- Dual Voice Endpoints ----------

@app.get("/v1/voice/voices", dependencies=[Depends(require_auth)])
async def list_voices():
    return {"voices": voice_service.list_voices()}


@app.post("/v1/voice/tts/stream", dependencies=[Depends(require_auth)])
async def tts_stream(req: TtsRequest):
    try:
        audio_bytes, media_type, engine = await voice_service.synthesize_audio(
            req.text, req.temperament_id, req.voice_id
        )
    except RuntimeError as exc:
        raise HTTPException(status_code=503, detail=str(exc))
    return Response(
        content=audio_bytes,
        media_type=media_type,
        headers={
            "X-TTS-Engine": engine,
            "Accept-Ranges": "bytes",
            "Content-Length": str(len(audio_bytes)),
        },
    )


@app.post("/v1/voice/stt/transcribe", dependencies=[Depends(require_auth)])
async def stt_transcribe(file: UploadFile = File(...)):
    raw = await file.read()
    return voice_service.transcribe_audio(raw, mime_type=file.content_type or "audio/wav")


@app.post("/v1/voice/live/session", dependencies=[Depends(require_auth)])
async def live_session(req: LiveSessionRequest):
    return voice_service.create_live_session(req.temperament_id, req.mode)
