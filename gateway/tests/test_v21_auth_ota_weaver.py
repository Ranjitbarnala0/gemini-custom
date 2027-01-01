from __future__ import annotations

import asyncio
import json
from pathlib import Path
from unittest.mock import AsyncMock, MagicMock, patch

import pytest
from fastapi.testclient import TestClient

from app import main as app_main
from app.api import auth_routes, ota_routes
from app.config import ACTIVE_AUTH_TOKEN, settings
from app.core.db import GatewayDB
from app.memory import memory_import, weaver as weaver_mod
from app.memory.tools import ToolExecutor
from app.memory.vault_fs import VaultFS


class _FakeStreamReader:
    def __init__(self, lines: list[bytes]) -> None:
        self._lines = list(lines)

    async def readline(self) -> bytes:
        await asyncio.sleep(0.01)
        if self._lines:
            return self._lines.pop(0)
        return b""


class _FakeStreamWriter:
    def __init__(self) -> None:
        self.written: list[bytes] = []

    def write(self, data: bytes) -> None:
        self.written.append(data)

    async def drain(self) -> None:
        return None


class _FakeAsyncProcess:
    def __init__(self, stdout_lines: list[bytes], stderr_lines: list[bytes] | None = None, rc: int = 0) -> None:
        self.stdout = _FakeStreamReader(stdout_lines)
        self.stderr = _FakeStreamReader(stderr_lines or [])
        self.stdin = _FakeStreamWriter()
        self.returncode: int | None = None
        self._rc = rc
        self._done = asyncio.Event()

    async def wait(self) -> int:
        await self._done.wait()
        self.returncode = self._rc
        return self._rc

    def terminate(self) -> None:
        self.returncode = -15
        self._done.set()

    def finish(self, rc: int | None = None) -> None:
        if rc is not None:
            self._rc = rc
        self.returncode = self._rc
        self._done.set()


@pytest.fixture
def auth_headers() -> dict[str, str]:
    return {"Authorization": f"Bearer {ACTIVE_AUTH_TOKEN}"}


@pytest.fixture
def isolated_gateway(tmp_path: Path, monkeypatch: pytest.MonkeyPatch):
    vdir = tmp_path / "vault"
    ddir = tmp_path / "data"
    v = VaultFS(vdir)
    v.write_doc(
        "00_CORE_IDENTITY.md",
        "# Identity\nPrincipal builder.",
        meta_updates={"category": "identity", "title": "Core Identity", "always_include": True},
        commit_message="seed",
    )
    v.write_doc(
        "03_ACTIVE_FOCUS.md",
        "# Active Focus\nUpgrade gateway to v2.1.0.",
        meta_updates={"category": "focus", "title": "Active Focus", "always_include": True},
        commit_message="seed focus",
    )
    test_db = GatewayDB(ddir / "test.db")
    test_weaver = weaver_mod.MemoryWeaver(v, test_db)
    test_tools = ToolExecutor(v, test_db)

    monkeypatch.setattr(settings, "vault_dir", vdir)
    monkeypatch.setattr(settings, "data_dir", ddir)
    ddir.mkdir(parents=True, exist_ok=True)
    monkeypatch.setattr(app_main, "vault_fs", v)
    monkeypatch.setattr(app_main, "db", test_db)
    monkeypatch.setattr(app_main, "memory_weaver", test_weaver)
    monkeypatch.setattr(app_main, "tool_executor", test_tools)
    monkeypatch.setattr(weaver_mod, "default_vault", v)
    monkeypatch.setattr(weaver_mod, "default_db", test_db)

    client = TestClient(app_main.app)
    yield client, v, test_db, test_weaver, test_tools, ddir
    test_db.close()


def test_health_version_240(isolated_gateway):
    client, *_ = isolated_gateway
    resp = client.get("/v1/health")
    assert resp.status_code == 200
    body = resp.json()
    assert body["status"] == "ok"
    assert body["version"] == "2.4.0"


def test_device_code_regex_ignores_words_and_auto_pairing(isolated_gateway):
    client, *_ = isolated_gateway
    url, code = auth_routes._extract_url_and_code(
        "Follow these steps for device code authorization:\nhttps://auth.openai.com/codex/device"
    )
    assert url == "https://auth.openai.com/codex/device"
    assert code is None

    _, real_code = auth_routes._extract_url_and_code("YNR4-66C8B")
    assert real_code == "YNR4-66C8B"

    # Trusted loopback/private auto-pairing succeeds
    p = client.post("/v1/pairing/auto")
    assert p.status_code == 200
    assert p.json()["paired"] is True
    assert p.json()["auth_token"]


def test_auth_status_requires_auth_and_schema(isolated_gateway, auth_headers):
    client, *_ = isolated_gateway
    assert client.get("/v1/auth/status").status_code == 401

    with patch.object(
        auth_routes,
        "_check_google_sub",
        new=AsyncMock(return_value={"installed": True, "authenticated": True, "label": "Google AI Subscription", "detail": "ok"}),
    ), patch.object(
        auth_routes,
        "_check_openai_sub",
        new=AsyncMock(return_value={"installed": True, "authenticated": True, "label": "OpenAI Plus/Pro Subscription", "detail": "Logged in using ChatGPT"}),
    ), patch.object(
        auth_routes,
        "_check_github",
        new=AsyncMock(return_value={"authenticated": True, "account": "Ranjitbarnala0", "repo": "Ranjitbarnala0/gemini-custom"}),
    ), patch.object(
        auth_routes,
        "query_local_models",
        new=AsyncMock(return_value={"reachable": False, "models": []}),
    ):
        resp = client.get("/v1/auth/status", headers=auth_headers)
    assert resp.status_code == 200
    data = resp.json()
    assert set(data.keys()) == {
        "google_sub",
        "openai_sub",
        "google_api",
        "openai_api",
        "anthropic_api",
        "github",
        "local",
    }
    assert data["google_sub"]["installed"] is True
    assert data["openai_sub"]["authenticated"] is True
    assert data["google_api"]["key_url"] == "https://aistudio.google.com/app/apikey"
    assert data["openai_api"]["key_url"] == "https://platform.openai.com/api-keys"
    assert data["anthropic_api"]["key_url"] == "https://console.anthropic.com/settings/keys"
    assert data["github"]["account"] == "Ranjitbarnala0"


def test_apikey_persists_and_hot_reloads(isolated_gateway, auth_headers, monkeypatch: pytest.MonkeyPatch):
    client, _, _, _, _, ddir = isolated_gateway
    monkeypatch.setattr(settings, "gemini_api_key", "")
    monkeypatch.setattr(settings, "openai_api_key", "")
    monkeypatch.setattr(settings, "anthropic_api_key", "")

    r = client.post(
        "/v1/auth/apikey",
        headers=auth_headers,
        json={"provider": "google", "api_key": "AIza_TEST_KEY_123"},
    )
    assert r.status_code == 200
    assert r.json() == {"saved": True, "provider": "google", "authenticated": True}
    assert settings.gemini_api_key == "AIza_TEST_KEY_123"

    creds_path = ddir / "credentials.json"
    assert creds_path.exists()
    saved = json.loads(creds_path.read_text(encoding="utf-8"))
    assert saved["google"] == "AIza_TEST_KEY_123"

    # Reset in memory and verify startup load_credentials() restores it
    monkeypatch.setattr(settings, "gemini_api_key", "")
    settings.load_credentials()
    assert settings.gemini_api_key == "AIza_TEST_KEY_123"


async def test_openai_device_auth_and_google_oauth_sessions(monkeypatch: pytest.MonkeyPatch):
    auth_routes._SESSIONS.clear()
    fake_codex = _FakeAsyncProcess(
        stdout_lines=[
            b"Open https://auth.openai.com/codex/device in your browser\n",
            b"Enter code: WXYZ-1234\n",
        ]
    )
    fake_gemini = _FakeAsyncProcess(
        stdout_lines=[
            b"Visit https://accounts.google.com/o/oauth2/v2/auth?client_id=abc\n",
        ]
    )

    monkeypatch.setattr(auth_routes.shutil, "which", lambda name: f"C:\\fake\\{name}.CMD")

    async def _fake_exec(*args, **kwargs):
        if "codex" in args[0].lower():
            return fake_codex
        return fake_gemini

    monkeypatch.setattr(auth_routes.asyncio, "create_subprocess_exec", _fake_exec)

    oai = await auth_routes.openai_device_start()
    assert oai["status"] == "pending"
    assert oai["login_url"].startswith("https://auth.openai.com/")
    assert oai["user_code"] == "WXYZ-1234"
    sess = await auth_routes.get_auth_session(oai["session_id"])
    assert sess["status"] == "pending"
    fake_codex.finish(0)
    await asyncio.sleep(0.05)
    sess_done = await auth_routes.get_auth_session(oai["session_id"])
    assert sess_done["status"] == "authenticated"

    ggl = await auth_routes.google_start(auth_routes.GoogleStartRequest(open_on_host=False))
    assert ggl["status"] == "pending"
    assert ggl["login_url"].startswith("https://accounts.google.com/")
    assert ggl["can_open_on_host"] is True

    code_res = await auth_routes.google_submit_code(
        auth_routes.GoogleCodeRequest(session_id=ggl["session_id"], code="4/0TESTCODE")
    )
    assert code_res["sent"] is True
    assert b"4/0TESTCODE\n" in fake_gemini.stdin.written
    fake_gemini.finish(0)
    await asyncio.sleep(0.05)
    assert (await auth_routes.get_auth_session(ggl["session_id"]))["status"] == "authenticated"

    missing = await auth_routes.get_auth_session("does_not_exist")
    assert missing["status"] == "not_found"


def test_models_aggregates_live_local_and_friendly_names(isolated_gateway, auth_headers):
    client, *_ = isolated_gateway
    with patch.object(
        app_main,
        "_check_google_sub",
        new=AsyncMock(return_value={"installed": True, "authenticated": True}),
    ), patch.object(
        app_main,
        "_check_openai_sub",
        new=AsyncMock(return_value={"installed": True, "authenticated": False}),
    ), patch.object(
        app_main,
        "query_local_models",
        new=AsyncMock(return_value={"reachable": True, "models": ["qwen3:32b"]}),
    ):
        resp = client.get("/v1/models", headers=auth_headers)
    assert resp.status_code == 200
    body = resp.json()
    labels = {m["label"] for m in body["models"]}
    # Antigravity CLI (`google-sub`) is intentionally detached from the catalog
    assert all(m["provider"] != "google-sub" for m in body["models"])
    assert "Gemini 4 Carbon" in labels
    assert "Gemini 4 Neon" in labels
    assert "Gemini Helium" in labels
    assert "Codex Pro" in labels
    assert "GPT-6.3 Astra" in labels
    assert "GPT-5" in labels
    assert "Claude Sonnet 4" in labels
    local_ids = [m["model"] for m in body["models"] if m["provider"] == "local"]
    assert "qwen3:32b" in local_ids


def test_memory_import_and_vocab_endpoints(isolated_gateway, auth_headers):
    client, v, test_db, *_ = isolated_gateway

    # 1) Markdown import
    r_md = client.post(
        "/v1/memory/import",
        headers=auth_headers,
        files={"file": ("arch_note.md", b"# HyperOS Spec\nKeep frame budget below 8.33ms.", "text/markdown")},
    )
    assert r_md.status_code == 200
    assert r_md.json()["count"] == 1
    assert "imported/arch-note.md" in r_md.json()["imported_files"]
    assert "8.33ms" in v.read_doc("imported/arch-note.md").body

    # 2) ChatGPT conversations.json export
    chatgpt_export = [
        {
            "title": "Rust Async Notes",
            "mapping": {
                "n1": {
                    "message": {
                        "author": {"role": "user"},
                        "create_time": 100.0,
                        "content": {"parts": ["Explain tokio select! macro"]},
                    }
                },
                "n2": {
                    "message": {
                        "author": {"role": "assistant"},
                        "create_time": 101.0,
                        "content": {"parts": ["It races multiple async futures concurrently."]},
                    }
                },
            },
        }
    ]
    r_cgpt = client.post(
        "/v1/memory/import",
        headers=auth_headers,
        files={"file": ("conversations.json", json.dumps(chatgpt_export).encode("utf-8"), "application/json")},
    )
    assert r_cgpt.status_code == 200
    assert r_cgpt.json()["count"] == 1
    doc_cgpt = v.read_doc(r_cgpt.json()["imported_files"][0])
    assert "tokio select!" in doc_cgpt.body
    assert "races multiple async futures" in doc_cgpt.body

    # 3) Gemini JSON export
    gemini_export = {
        "conversations": [
            {
                "title": "Kotlin Flow Tips",
                "prompt": "How to collect StateFlow safely in Compose?",
                "response": "Use collectAsStateWithLifecycle().",
            }
        ]
    }
    r_gem = client.post(
        "/v1/memory/import",
        headers=auth_headers,
        files={"file": ("gemini_export.json", json.dumps(gemini_export).encode("utf-8"), "application/json")},
    )
    assert r_gem.status_code == 200
    assert r_gem.json()["count"] == 1
    assert "collectAsStateWithLifecycle" in v.read_doc(r_gem.json()["imported_files"][0]).body

    # 4) Custom vocabulary GET / PUT
    r_put = client.put(
        "/v1/memory/vocab",
        headers=auth_headers,
        json={"terms": ["HyperOS", "Mnemosyne", "hyperos", "  Media3 ExoPlayer  "]},
    )
    assert r_put.status_code == 200
    assert r_put.json()["count"] == 3
    r_get = client.get("/v1/memory/vocab", headers=auth_headers)
    assert r_get.status_code == 200
    assert r_get.json()["terms"] == ["HyperOS", "Mnemosyne", "Media3 ExoPlayer"]


def test_semantic_chat_search_uses_embeddings_and_rrf(isolated_gateway, auth_headers):
    client, _, test_db, *_ = isolated_gateway
    conv_id = "conv_sem"
    test_db.upsert_conversation({"id": conv_id, "title": "Semantic Test"})
    test_db.upsert_node({"id": "t1", "conversation_id": conv_id, "turn_index": 1, "role": "user", "content_md": "How do I optimize Jetpack Compose recomposition latency?", "is_genesis": True})
    test_db.upsert_node({"id": "t2", "conversation_id": conv_id, "turn_index": 2, "role": "assistant", "content_md": "Use remember, derivedStateOf, and stable immutable data classes."})
    test_db.upsert_node({"id": "t3", "conversation_id": conv_id, "turn_index": 3, "role": "user", "content_md": "What should I cook for dinner tonight with paneer and spinach?"})

    for nid, txt in [
        ("t1", "How do I optimize Jetpack Compose recomposition latency?"),
        ("t2", "Use remember, derivedStateOf, and stable immutable data classes."),
        ("t3", "What should I cook for dinner tonight with paneer and spinach?"),
    ]:
        assert weaver_mod.index_chat_turn_embedding(nid, conv_id, txt, test_db) is True

    resp = client.post(
        f"/v1/search/chat/{conv_id}",
        headers=auth_headers,
        json={"query": "paneer spinach dinner recipe", "mode": "semantic", "limit": 3},
    )
    assert resp.status_code == 200
    body = resp.json()
    assert body["mode"] == "semantic"
    assert body["hits"][0]["node_id"] == "t3"
    assert "cosine" in body["hits"][0]


async def test_weaver_daemon_and_vault_watcher_once(isolated_gateway):
    _, v, test_db, test_weaver, *_ = isolated_gateway

    # 1) External vault edit detected by watcher
    last_mtimes = weaver_mod._snapshot_vault_mtimes(v)
    ext_file = v.root / "domains" / "new_note.md"
    ext_file.parent.mkdir(parents=True, exist_ok=True)
    ext_file.write_text("# Tailscale Mesh\nWireGuard encrypted tunnel at 100.x.y.z.\n", encoding="utf-8")
    changed, new_mtimes = await weaver_mod.scan_vault_changes_once(last_mtimes, v, test_db)
    assert "domains/new_note.md" in changed
    assert "domains/new_note.md" in new_mtimes
    rows = test_db.fetchall("SELECT rel_path FROM vault_chunks WHERE rel_path = ?", ("domains/new_note.md",))
    assert len(rows) >= 1

    # 2) Pending delta compiled by weaver daemon
    v.append_jsonl("ledger/pending_delta.jsonl", {"ts": "2027-01-01T00:00:00Z", "content": "I prefer concise PowerShell scripts."})
    res = await weaver_mod.run_weaver_daemon_once(test_weaver)
    assert res["compiled"] is True
    assert "concise PowerShell scripts" in v.read_doc("03_ACTIVE_FOCUS.md").body
    assert v.read_jsonl("ledger/pending_delta.jsonl") == []


def test_ota_semver_latest_and_download_local_and_github(isolated_gateway, tmp_path: Path, monkeypatch: pytest.MonkeyPatch):
    client, *_ = isolated_gateway
    assert ota_routes.parse_semver_version_code("v2.1.0") == ("2.1.0", 210)
    assert ota_routes.parse_semver_version_code("2.0.0") == ("2.0.0", 200)

    # Create fake local release APK
    fake_apk = tmp_path / "GeminiCustom-v2.1.0-release.apk"
    payload = b"PK\x03\x04FAKEAPKBYTES" * 100
    fake_apk.write_bytes(payload)
    monkeypatch.setattr(ota_routes, "WORKSPACE_ROOT", tmp_path)

    with patch.object(ota_routes, "_fetch_github_release", new=AsyncMock(return_value=None)):
        r_latest = client.get("/v1/ota/latest")
        assert r_latest.status_code == 200
        info = r_latest.json()
        assert info["latest_version"] == "2.1.0"
        assert info["version_code"] == 210
        assert info["download_url"] == "/v1/ota/download"
        assert info["source"] == "local"
        assert info["size_bytes"] == len(payload)

        r_dl = client.get("/v1/ota/download")
        assert r_dl.status_code == 200
        assert r_dl.headers["content-type"] == "application/vnd.android.package-archive"
        assert int(r_dl.headers["content-length"]) == len(payload)
        assert r_dl.content == payload

    gh_mock = {
        "tag_name": "v2.2.0",
        "latest_version": "2.2.0",
        "version_code": 220,
        "release_notes": "Added OTA auto-updater",
        "asset_name": "GeminiCustom-v2.2.0-release.apk",
        "size_bytes": 424242,
        "source": "github",
    }
    with patch.object(ota_routes, "_fetch_github_release", new=AsyncMock(return_value=gh_mock)):
        r_gh = client.get("/v1/ota/latest")
        assert r_gh.status_code == 200
        assert r_gh.json()["source"] == "github"
        assert r_gh.json()["version_code"] == 220


def test_v230_voices_clean_tts_and_memory_organizer(isolated_gateway, auth_headers):
    import io
    import zipfile
    from app.voice.voice_service import _clean_text_for_speech

    client, v, *_ = isolated_gateway

    # 1) Voice catalog endpoint (10 official Gemini & Antigravity voices, zero Windows SAPI)
    rv = client.get("/v1/voice/voices", headers=auth_headers)
    assert rv.status_code == 200
    voices = rv.json()["voices"]
    assert len(voices) == 10
    voice_ids = {x["id"] for x in voices}
    assert {"puck", "kore", "fola", "aoede", "charon", "sulafat", "fenrir", "despina", "achird", "gacrux"}.issubset(voice_ids)
    from app.voice import voice_service as vs_mod
    assert not hasattr(vs_mod.VoiceService, "_synthesize_sapi_sync")

    # 2) Speech markdown cleaner removes hashtags and summarizes code fences
    raw_md = "### Summary\nHere is **clean** text.\n```kotlin\nfun main() {}\n```\nSee [Docs](https://example.com)."
    cleaned = _clean_text_for_speech(raw_md)
    assert "#" not in cleaned
    assert "**" not in cleaned
    assert "kotlin code snippet" in cleaned
    assert "Docs" in cleaned
    assert "https://" not in cleaned

    # 3) Direct memory paste auto-organizer classifies across Identity, Bond & Habits
    ro = client.post(
        "/v1/memory/organize",
        headers=auth_headers,
        json={
            "source_label": "Onboarding Note",
            "text": (
                "### About Me\n"
                "My name is Ranjit and my goal is building native Android tools.\n"
                "Talk to me with direct honest pushback and zero fluff.\n"
                "My daily workflow uses Windows 11, HyperOS phone, and Gradle.\n"
            ),
        },
    )
    assert ro.status_code == 200
    body = ro.json()
    assert body["facts_woven"] >= 3
    assert "00_CORE_IDENTITY.md" in body["organized_dossiers"]
    assert "01_COMPANION_BOND.md" in body["organized_dossiers"]
    assert "02_HABITS_AND_WORKFLOWS.md" in body["organized_dossiers"]
    assert "###" not in v.read_doc("00_CORE_IDENTITY.md").body

    # 4) Zip export auto-organization
    zbuf = io.BytesIO()
    with zipfile.ZipFile(zbuf, "w") as zf:
        zf.writestr("notes/my_prefs.txt", "My background is software engineering and I live in India.\n")
    rz = client.post(
        "/v1/memory/import",
        headers=auth_headers,
        files={"file": ("export.zip", zbuf.getvalue(), "application/zip")},
    )
    assert rz.status_code == 200
    assert rz.json()["count"] == 1
    assert rz.json()["facts_woven"] >= 1


def test_v230_account_label_and_agy_usage_parser(isolated_gateway, auth_headers):
    client, *_ = isolated_gateway
    r_save = client.post(
        "/v1/auth/account-label",
        headers=auth_headers,
        json={"provider": "openai_sub", "account_label": "user@example.com"},
    )
    assert r_save.status_code == 200
    assert r_save.json()["account_label"] == "user@example.com"

    usage_sample = (
        "Gemini Models\tWeekly Limit Remaining\t18%\t2027-01-03T12:07:45Z\n"
        "Claude and GPT models\tWeekly Limit Remaining\t100%\n"
    )
    parsed = auth_routes._parse_agy_usage_lines(usage_sample)
    assert "Gemini Weekly: 18%" in parsed
    assert "Claude/GPT Weekly: 100%" in parsed


def test_v240_thinking_splitter_effort_resolution_usage_and_adb(isolated_gateway, auth_headers):
    from app.core.adb_auto_installer import parse_adb_devices_output
    from app.providers.gemini_sub_cli import _resolve_agy_model_and_effort
    from app.providers.thinking_parser import ThinkingStreamSplitter

    # 1) Chunk-split <thinking>...</thinking> parser
    splitter = ThinkingStreamSplitter()
    events = []
    for chunk in ["<thi", "nking>\nStep 1: check.\nStep ", "2: verify.</thin", "king>\n\nFinal answer: 42."]:
        events.extend(splitter.feed(chunk))
    events.extend(splitter.flush())
    thoughts = "".join(t for k, t in events if k == "thought")
    texts = "".join(t for k, t in events if k == "text")
    assert "Step 1: check." in thoughts and "Step 2: verify." in thoughts
    assert texts.strip() == "Final answer: 42."

    # Plain stream without <thinking> passes immediately
    s2 = ThinkingStreamSplitter()
    ev2 = s2.feed("Hello world directly!") + s2.flush()
    assert "".join(t for k, t in ev2 if k == "text") == "Hello world directly!"
    assert not any(k == "thought" for k, _ in ev2)

    # 2) agy model + effort resolution
    assert _resolve_agy_model_and_effort("gemini-4-neon", "xhigh") == ("gemini-4-neon-xhigh", "xhigh")
    assert _resolve_agy_model_and_effort("gemini-4-neon", "medium") == ("gemini-4-neon-medium", "medium")
    assert _resolve_agy_model_and_effort("gemini-4-carbon", "xhigh") == ("gemini-4-carbon-high", "high")
    assert _resolve_agy_model_and_effort("claude-sonnet-5-5", "low") == ("claude-sonnet-5-5-low", "low")
    assert _resolve_agy_model_and_effort("gemini-helium", "none") == ("gemini-helium-low", "none")

    # 3) agy usage --json parsing & /v1/auth/usage endpoint
    sample_usage_json = json.dumps({
        "command": {
            "name": "usage",
            "data": {
                "description": "Shared quota pools",
                "groups": [{
                    "name": "Gemini Models",
                    "description": "Neon, Carbon, Helium",
                    "buckets": [
                        {"id": "gemini-5h", "name": "Five Hour Limit Remaining", "window": "5h", "remaining_fraction": 0.796, "reset_time": "2027-01-01T21:32:45Z", "description": "Refreshes in 4h 29m."},
                        {"id": "gemini-weekly", "name": "Weekly Limit Remaining", "window": "weekly", "remaining_fraction": 0.109, "reset_time": "2027-01-03T12:07:45Z", "description": "Refreshes in 1d 19h."},
                    ],
                }],
            },
        }
    })
    parsed_usage = auth_routes._parse_agy_usage_json_payload(sample_usage_json)
    assert parsed_usage is not None
    assert parsed_usage["groups"][0]["buckets"][0]["remaining_pct"] == 80
    assert parsed_usage["groups"][0]["buckets"][1]["remaining_pct"] == 11

    client, *_ = isolated_gateway
    ru = client.get("/v1/auth/usage?refresh=true", headers=auth_headers)
    assert ru.status_code == 200
    ubody = ru.json()
    assert ubody["account_email"] == ""
    assert ubody["plan_label"] == "Detached from Antigravity"
    assert ubody["groups"] == []

    # 4) Multi-email Gemini API key profile switching (redacted in GET)
    rp1 = client.post("/v1/auth/gemini-profile/add", headers=auth_headers, json={"email": "first@gmail.com", "api_key": "AIzaFIRSTKEY111"})
    assert rp1.status_code == 200
    rp2 = client.post("/v1/auth/gemini-profile/add", headers=auth_headers, json={"email": "second@gmail.com", "api_key": "AIzaSECONDKEY222"})
    assert rp2.status_code == 200
    assert settings.gemini_api_key == "AIzaSECONDKEY222"
    r_act = client.post("/v1/auth/gemini-profile/activate", headers=auth_headers, json={"email": "first@gmail.com"})
    assert r_act.status_code == 200
    assert settings.gemini_api_key == "AIzaFIRSTKEY111"
    # Ensure raw API key is never returned in profiles list
    assert all("api_key" not in p for p in r_act.json()["profiles"])

    # 5) ADB device parser
    devs = parse_adb_devices_output("List of devices attached\n88d86659 unauthorized transport_id:1\nabc123 device product:foo model:Redmi_Note_13\n")
    assert devs[0]["serial"] == "88d86659" and devs[0]["state"] == "unauthorized"
    assert devs[1]["serial"] == "abc123" and devs[1]["state"] == "device" and devs[1]["model"] == "Redmi Note 13"
