from __future__ import annotations

import json
import os
import secrets
import shutil
from pathlib import Path
from pydantic_settings import BaseSettings, SettingsConfigDict


def resolve_cli_exe(name: str) -> str | None:
    """Resolve CLI binary via PATH first, then Windows %LOCALAPPDATA%\\agy\\bin and %APPDATA%\\npm."""
    found = shutil.which(name)
    if found:
        return found
    if os.name == "nt":
        local_app = os.environ.get("LOCALAPPDATA", "")
        if local_app and name.lower() in {"agy", "agy.exe"}:
            cand = Path(local_app) / "agy" / "bin" / "agy.exe"
            if cand.exists():
                return str(cand)
        appdata = os.environ.get("APPDATA", "")
        if appdata:
            npm_dir = Path(appdata) / "npm"
            for ext in (".cmd", ".exe", ".bat"):
                cand = npm_dir / f"{name}{ext}"
                if cand.exists():
                    return str(cand)
    return None


def build_cli_argv(exe: str, args: list[str]) -> list[str]:
    """Wrap real Windows .cmd/.bat shims via cmd.exe so subprocess exec succeeds cleanly."""
    if os.name == "nt" and exe.lower().endswith((".cmd", ".bat")) and Path(exe).exists():
        return ["cmd.exe", "/d", "/s", "/c", exe, *args]
    return [exe, *args]

GATEWAY_ROOT = Path(__file__).resolve().parents[1]
WORKSPACE_ROOT = GATEWAY_ROOT.parent

CREDENTIAL_PROVIDER_FIELD_MAP: dict[str, str] = {
    "google": "gemini_api_key",
    "openai": "openai_api_key",
    "anthropic": "anthropic_api_key",
    "github": "github_token",
}


class Settings(BaseSettings):
    model_config = SettingsConfigDict(
        env_file=str(GATEWAY_ROOT / ".env"),
        env_file_encoding="utf-8",
        extra="ignore",
    )

    gateway_host: str = "0.0.0.0"
    gateway_port: int = 8400
    gateway_auth_token: str = ""

    # Official SDK API keys (all optional — subscription CLI modes work without them!)
    gemini_api_key: str = ""
    openai_api_key: str = ""
    anthropic_api_key: str = ""
    github_token: str = ""
    github_repo: str = "Ranjitbarnala0/gemini-custom"

    # Optional local OpenAI-compatible server (Ollama / vLLM / LM Studio)
    local_llm_base_url: str = "http://127.0.0.1:11434/v1"
    local_llm_api_key: str = "local"
    local_llm_model: str = "gemma3:27b"

    # Official Vendor Subscription CLI binaries
    agy_cli_bin: str = "agy"
    gemini_cli_bin: str = "gemini"
    codex_cli_bin: str = "codex"

    # Paths
    vault_dir: Path = WORKSPACE_ROOT / "vault"
    data_dir: Path = GATEWAY_ROOT / "data"

    # Memory Density Presets (input token budgets)
    default_preset: str = "dense_600k"
    output_reserve_tokens: int = 65536
    model_max_window: int = 1_048_576

    def ensure_dirs(self) -> None:
        self.data_dir.mkdir(parents=True, exist_ok=True)
        (self.data_dir / "media").mkdir(parents=True, exist_ok=True)
        (self.data_dir / "tts_cache").mkdir(parents=True, exist_ok=True)
        (self.data_dir / "ota_cache").mkdir(parents=True, exist_ok=True)
        self.vault_dir.mkdir(parents=True, exist_ok=True)

    @property
    def db_path(self) -> Path:
        return self.data_dir / "gemini_custom.db"

    @property
    def auth_token_file(self) -> Path:
        return self.data_dir / "auth_token.txt"

    @property
    def credentials_file(self) -> Path:
        return self.data_dir / "credentials.json"

    @property
    def ota_cache_dir(self) -> Path:
        return self.data_dir / "ota_cache"

    def load_credentials(self) -> dict[str, str]:
        """Load persisted API credentials from data/credentials.json and hot-apply to settings."""
        if not self.credentials_file.exists():
            return {}
        try:
            raw = json.loads(self.credentials_file.read_text(encoding="utf-8"))
        except Exception:
            return {}
        if not isinstance(raw, dict):
            return {}
        loaded: dict[str, str] = {}
        for provider, field_name in CREDENTIAL_PROVIDER_FIELD_MAP.items():
            val = raw.get(provider)
            if isinstance(val, str):
                cleaned = val.strip()
                setattr(self, field_name, cleaned)
                loaded[provider] = cleaned
        return loaded

    def save_credential(self, provider: str, api_key: str) -> None:
        """Persist a provider API key to data/credentials.json and hot-reload settings in memory."""
        if provider not in CREDENTIAL_PROVIDER_FIELD_MAP:
            raise ValueError(f"Unsupported provider: {provider}")
        self.ensure_dirs()
        existing: dict[str, str] = {}
        if self.credentials_file.exists():
            try:
                loaded = json.loads(self.credentials_file.read_text(encoding="utf-8"))
                if isinstance(loaded, dict):
                    existing = {str(k): str(v) for k, v in loaded.items()}
            except Exception:
                existing = {}
        cleaned = api_key.strip()
        existing[provider] = cleaned
        self.credentials_file.write_text(
            json.dumps(existing, indent=2, ensure_ascii=False) + "\n",
            encoding="utf-8",
        )
        setattr(self, CREDENTIAL_PROVIDER_FIELD_MAP[provider], cleaned)

    def resolve_auth_token(self) -> str:
        if self.gateway_auth_token.strip():
            return self.gateway_auth_token.strip()
        self.ensure_dirs()
        if self.auth_token_file.exists():
            tok = self.auth_token_file.read_text(encoding="utf-8").strip()
            if tok:
                return tok
        tok = f"gc_{secrets.token_urlsafe(24)}"
        self.auth_token_file.write_text(tok, encoding="utf-8")
        return tok


PRESET_BUDGETS: dict[str, dict[str, int]] = {
    "focused_64k": {"total": 64_000, "z12": 16_000, "z3": 8_000, "z5": 8_000},
    "deep_256k": {"total": 256_000, "z12": 64_000, "z3": 20_000, "z5": 24_000},
    "dense_600k": {"total": 600_000, "z12": 160_000, "z3": 40_000, "z5": 48_000},
    "unleashed_1m": {"total": 980_000, "z12": 260_000, "z3": 60_000, "z5": 64_000},
}

settings = Settings()
settings.ensure_dirs()
settings.load_credentials()
ACTIVE_AUTH_TOKEN = settings.resolve_auth_token()
