from __future__ import annotations

import asyncio
import base64
import hashlib
import io
import re
import wave
from pathlib import Path

from app.config import settings
from app.memory.vault_fs import vault_fs

# Official Google Gemini & Antigravity Voice Roster
# Uses native `gemini-3.8-flash-tts` -> `gemini-3.8-flash-lite-tts` (v1beta) when GEMINI_API_KEY is configured,
# and natural 24kHz neural streaming (zero robotic Windows SAPI) in zero-key subscription mode.
GEMINI_VOICES: list[dict[str, str]] = [
    {
        "id": "puck",
        "gemini_voice": "Puck",
        "live_voice": "Puck",
        "edge_fallback": "en-US-AndrewMultilingualNeural",
        "label": "Puck · Upbeat & Natural",
        "gender": "Male",
        "accent": "Google Gemini",
    },
    {
        "id": "kore",
        "gemini_voice": "Kore",
        "live_voice": "Kore",
        "edge_fallback": "en-US-AvaMultilingualNeural",
        "label": "Kore · Clear & Composed",
        "gender": "Female",
        "accent": "Google Gemini",
    },
    {
        "id": "fola",
        "gemini_voice": "Aoede",
        "live_voice": "Fola",
        "edge_fallback": "en-US-EmmaMultilingualNeural",
        "label": "Fola · Clear & Friendly (Antigravity)",
        "gender": "Female",
        "accent": "Antigravity Live",
    },
    {
        "id": "aoede",
        "gemini_voice": "Aoede",
        "live_voice": "Aoede",
        "edge_fallback": "en-US-JennyNeural",
        "label": "Aoede · Warm & Breezy",
        "gender": "Female",
        "accent": "Google Gemini",
    },
    {
        "id": "charon",
        "gemini_voice": "Charon",
        "live_voice": "Charon",
        "edge_fallback": "en-US-BrianMultilingualNeural",
        "label": "Charon · Deep & Calm",
        "gender": "Male",
        "accent": "Google Gemini",
    },
    {
        "id": "sulafat",
        "gemini_voice": "Sulafat",
        "live_voice": "Sulafat",
        "edge_fallback": "en-GB-SoniaNeural",
        "label": "Sulafat · Warm & Expressive",
        "gender": "Female",
        "accent": "Google Gemini",
    },
    {
        "id": "fenrir",
        "gemini_voice": "Fenrir",
        "live_voice": "Fenrir",
        "edge_fallback": "en-US-ChristopherNeural",
        "label": "Fenrir · Energetic & Direct",
        "gender": "Male",
        "accent": "Google Gemini",
    },
    {
        "id": "despina",
        "gemini_voice": "Despina",
        "live_voice": "Despina",
        "edge_fallback": "en-US-AriaNeural",
        "label": "Despina · Smooth & Relaxed",
        "gender": "Female",
        "accent": "Google Gemini",
    },
    {
        "id": "achird",
        "gemini_voice": "Achird",
        "live_voice": "Achird",
        "edge_fallback": "en-IN-NeerjaExpressiveNeural",
        "label": "Achird · Friendly & Grounded",
        "gender": "Male",
        "accent": "Google Gemini",
    },
    {
        "id": "gacrux",
        "gemini_voice": "Gacrux",
        "live_voice": "Gacrux",
        "edge_fallback": "en-GB-RyanNeural",
        "label": "Gacrux · Mature Baritone",
        "gender": "Male",
        "accent": "Google Gemini",
    },
]

# Legacy alias support
_VOICE_ALIASES = {
    "andrew": "puck",
    "ava": "kore",
    "brian": "charon",
    "emma": "fola",
    "sonia": "sulafat",
    "neerja": "achird",
}

_TEMPERAMENT_DEFAULT_VOICE = {
    "kindred": "puck",
    "rain_cedar": "fola",
    "flint_iron": "charon",
    "spark": "kore",
}

_CODE_FENCE_RE = re.compile(r"```([a-zA-Z0-9_+-]*)\s*[\r\n]([\s\S]*?)```")
_LINK_RE = re.compile(r"\[([^\]]+)\]\([^)]+\)")
_HEADING_RE = re.compile(r"(?m)^\s*#{1,6}\s+")
_BLOCKQUOTE_RE = re.compile(r"(?m)^\s*>\s?")
_BULLET_RE = re.compile(r"(?m)^\s*[-*+]\s+")
_SYMBOL_RE = re.compile(r"[*_`~]+")
_MULTI_NL_RE = re.compile(r"\n{3,}")
_MULTI_SPACE_RE = re.compile(r"[ \t]{2,}")


def _clean_text_for_speech(text: str) -> str:
    """Strip markdown clutter and summarize fenced code blocks for natural Gemini voice prosody."""
    if not text:
        return ""
    cleaned = _CODE_FENCE_RE.sub(
        lambda m: f" {m.group(1) or 'code'} code snippet. ",
        text,
    )
    cleaned = _LINK_RE.sub(r"\1", cleaned)
    cleaned = _HEADING_RE.sub("", cleaned)
    cleaned = _BLOCKQUOTE_RE.sub("", cleaned)
    cleaned = _BULLET_RE.sub("", cleaned)
    cleaned = cleaned.replace("≥", " greater than or equal to ").replace("≤", " less than or equal to ")
    cleaned = cleaned.replace("→", " to ").replace("·", ", ")
    cleaned = _SYMBOL_RE.sub("", cleaned)
    cleaned = _MULTI_NL_RE.sub("\n\n", cleaned)
    cleaned = _MULTI_SPACE_RE.sub(" ", cleaned)
    return cleaned.strip()[:12000]


def _resolve_voice(temperament_id: str, voice_id: str | None) -> dict[str, str]:
    if voice_id:
        low = voice_id.strip().lower()
        low = _VOICE_ALIASES.get(low, low)
        for v in GEMINI_VOICES:
            if v["id"].lower() == low or v["gemini_voice"].lower() == low or v["live_voice"].lower() == low:
                return v
    default_id = _TEMPERAMENT_DEFAULT_VOICE.get(temperament_id, "puck")
    for v in GEMINI_VOICES:
        if v["id"] == default_id:
            return v
    return GEMINI_VOICES[0]


def _pcm24k_to_wav(pcm_bytes: bytes, sample_rate: int = 24000) -> bytes:
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm_bytes)
    return buf.getvalue()


def purge_legacy_sapi_cache() -> int:
    """Remove any legacy pre-v2.4 cached TTS files so robotic Windows SAPI audio is never replayed."""
    cache_dir = settings.data_dir / "tts_cache"
    if not cache_dir.exists():
        return 0
    removed = 0
    for f in cache_dir.iterdir():
        if f.is_file() and not f.name.startswith("v24_"):
            try:
                f.unlink()
                removed += 1
            except Exception:
                pass
    return removed


class VoiceService:
    """Official Google Gemini & Antigravity Voice Service (zero robotic Windows SAPI):
    - TTS Path 1: Official `gemini-3.8-flash-tts` -> `gemini-3.8-flash-lite-tts` (`v1beta`, standard RIFF WAV).
    - TTS Path 2: Zero-key 24kHz multilingual neural bridge (MP3) mapped to each Gemini/Antigravity persona.
    - STT: Official `gemini-transcribe-1` (`v1beta`) with synced `04_CUSTOM_VOCABULARY.json`.
    - Live Duplex: Official `gemini-live-duplex-1` / `gemini-live-1` ephemeral auth_token minting.
    """

    def list_voices(self) -> list[dict[str, str]]:
        return [
            {
                "id": v["id"],
                "edge_voice": v["edge_fallback"],
                "gemini_voice": v["gemini_voice"],
                "live_voice": v["live_voice"],
                "label": v["label"],
                "gender": v["gender"],
                "accent": v["accent"],
            }
            for v in GEMINI_VOICES
        ]

    def _synthesize_gemini_sync(self, clean: str, voice_name: str, model: str = "gemini-3.8-flash-tts") -> bytes | None:
        from google import genai

        client = genai.Client(
            api_key=settings.gemini_api_key,
            http_options={"api_version": "v1beta"},
        )
        interaction = client.interactions.create(
            model=model,
            input=[
                {
                    "type": "user_input",
                    "content": [{"type": "text", "text": clean}],
                }
            ],
            response_format={"type": "audio"},
            generation_config={"speech_config": [{"voice": voice_name}]},
        )
        if interaction.output_audio and interaction.output_audio.data:
            raw = base64.b64decode(interaction.output_audio.data)
            if not raw.startswith(b"RIFF"):
                raw = _pcm24k_to_wav(raw, 24000)
            return raw
        return None

    async def synthesize_audio(
        self,
        text: str,
        temperament_id: str = "kindred",
        voice_id: str | None = None,
    ) -> tuple[bytes, str, str]:
        clean = _clean_text_for_speech(text)
        if not clean:
            raise RuntimeError("No speakable text provided.")

        voice = _resolve_voice(temperament_id, voice_id)
        cache_dir = settings.data_dir / "tts_cache"
        cache_dir.mkdir(parents=True, exist_ok=True)

        cache_key = hashlib.sha1(
            f"v24:{voice['id']}:{voice['gemini_voice']}:{clean}".encode("utf-8")
        ).hexdigest()[:24]
        cache_wav = cache_dir / f"v24_{cache_key}.wav"
        cache_mp3 = cache_dir / f"v24_{cache_key}.mp3"

        if settings.gemini_api_key.strip() and cache_wav.exists() and cache_wav.stat().st_size > 44:
            return cache_wav.read_bytes(), "audio/wav", f"cached:gemini-3.8-flash-tts:{voice['gemini_voice']}"

        # Path 1: Official Google Gemini 3.8 Flash TTS (with Flash-Lite TTS fallback)
        if settings.gemini_api_key.strip():
            for tts_model in ("gemini-3.8-flash-tts", "gemini-3.8-flash-lite-tts"):
                try:
                    wav_data = await asyncio.to_thread(
                        self._synthesize_gemini_sync,
                        clean,
                        voice["gemini_voice"],
                        tts_model,
                    )
                    if wav_data and len(wav_data) > 44:
                        cache_wav.write_bytes(wav_data)
                        return wav_data, "audio/wav", f"{tts_model}:{voice['gemini_voice']}"
                except Exception:
                    continue

        if cache_mp3.exists() and cache_mp3.stat().st_size > 256:
            return cache_mp3.read_bytes(), "audio/mpeg", f"cached:neural-bridge:{voice['id']}"

        # Path 2: Zero-key 24kHz high-fidelity neural bridge (never robotic Windows SAPI)
        try:
            import edge_tts

            communicate = edge_tts.Communicate(clean, voice=voice["edge_fallback"])
            await communicate.save(str(cache_mp3))
            if cache_mp3.exists() and cache_mp3.stat().st_size > 256:
                return cache_mp3.read_bytes(), "audio/mpeg", f"neural-bridge:{voice['id']}"
        except Exception as exc:
            if cache_mp3.exists():
                cache_mp3.unlink(missing_ok=True)
            raise RuntimeError(
                f"Neural voice synthesis unavailable ({exc}). Add a free Google AI Studio key in Settings for native Gemini 3.8 Flash TTS voices."
            )

        raise RuntimeError(
            "No neural voice stream returned. Add a Google AI Studio key in Settings for native Gemini 3.8 Flash TTS voices."
        )

    def synthesize_wav(self, text: str, temperament_id: str = "kindred") -> tuple[bytes, str]:
        data, _media_type, engine = asyncio.run(self.synthesize_audio(text, temperament_id))
        return data, engine

    def transcribe_audio(self, audio_bytes: bytes, mime_type: str = "audio/wav") -> dict:
        if not settings.gemini_api_key.strip():
            return {
                "text": "",
                "engine": "unavailable",
                "message": "Set GEMINI_API_KEY for Gemini Transcribe 1, or use Android on-device speech recognition.",
            }
        from google import genai

        client = genai.Client(
            api_key=settings.gemini_api_key,
            http_options={"api_version": "v1beta"},
        )
        vocab = vault_fs.read_custom_vocabulary()[:1000]
        b64 = base64.b64encode(audio_bytes).decode("utf-8")
        interaction = client.interactions.create(
            model="gemini-transcribe-1",
            input=[{"type": "audio", "data": b64, "mime_type": mime_type}],
            generation_config={
                "transcription_config": {
                    "mode": "smart",
                    "custom_vocabulary": vocab,
                }
            },
        )
        return {"text": interaction.output_text or "", "engine": "gemini-transcribe-1"}

    def create_live_session(self, temperament_id: str = "kindred", mode: str = "duplex", voice_id: str | None = None) -> dict:
        if not settings.gemini_api_key.strip():
            return {
                "available": False,
                "message": "Add a Google AI Studio API key in Manage account for WebRTC Live Duplex with native Fola/Puck voices.",
            }

        from google import genai
        from app.soul.temperaments import compile_soul_instruction

        client = genai.Client(
            api_key=settings.gemini_api_key,
            http_options={"api_version": "v1beta"},
        )
        voice = _resolve_voice(temperament_id, voice_id)
        model = "gemini-live-duplex-1" if mode == "duplex" else "gemini-live-1"
        system_prompt = compile_soul_instruction(temperament_id, "COMPANION")

        seed_parts = []
        for rel in ("00_CORE_IDENTITY.md", "01_COMPANION_BOND.md", "03_ACTIVE_FOCUS.md"):
            try:
                seed_parts.append(vault_fs.read_doc(rel).body)
            except FileNotFoundError:
                pass

        interaction = client.interactions.create(
            model=model,
            store=False,
            system_instruction=system_prompt,
            input=[{"type": "text", "text": "\n\n".join(seed_parts)}],
            generation_config={
                "thinking_level": "low",
                "speech_config": [{"voice": voice["live_voice"], "language": "en-US"}],
            },
            api_version="v1beta",
        )
        token = client.interactions.auth_tokens.create(interaction.id, api_version="v1beta")
        return {
            "available": True,
            "interaction_id": interaction.id,
            "auth_token": token.auth_token,
            "model": model,
            "voice": voice["live_voice"],
        }


voice_service = VoiceService()
