from __future__ import annotations

import asyncio
import base64
import hashlib
import io
import platform
import re
import subprocess
import tempfile
import wave
from pathlib import Path

from app.config import settings
from app.memory.vault_fs import vault_fs
from app.soul.temperaments import get_voice_binding

NEURAL_VOICES: list[dict[str, str]] = [
    {
        "id": "andrew",
        "edge_voice": "en-US-AndrewMultilingualNeural",
        "label": "Andrew · Warm Grounded",
        "gender": "Male",
        "accent": "US Multilingual",
    },
    {
        "id": "ava",
        "edge_voice": "en-US-AvaMultilingualNeural",
        "label": "Ava · Natural Expressive",
        "gender": "Female",
        "accent": "US Multilingual",
    },
    {
        "id": "brian",
        "edge_voice": "en-US-BrianMultilingualNeural",
        "label": "Brian · Crisp Direct",
        "gender": "Male",
        "accent": "US Multilingual",
    },
    {
        "id": "emma",
        "edge_voice": "en-US-EmmaMultilingualNeural",
        "label": "Emma · Bright Conversational",
        "gender": "Female",
        "accent": "US Multilingual",
    },
    {
        "id": "sonia",
        "edge_voice": "en-GB-SoniaNeural",
        "label": "Sonia · British Studio",
        "gender": "Female",
        "accent": "UK",
    },
    {
        "id": "neerja",
        "edge_voice": "en-IN-NeerjaExpressiveNeural",
        "label": "Neerja · Indian Expressive",
        "gender": "Female",
        "accent": "IN",
    },
]

_TEMPERAMENT_DEFAULT_VOICE = {
    "kindred": "andrew",
    "rain_cedar": "ava",
    "flint_iron": "brian",
    "spark": "emma",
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
    """Strip markdown clutter and summarize fenced code blocks for natural neural prosody."""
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
        for v in NEURAL_VOICES:
            if v["id"].lower() == low or v["edge_voice"].lower() == low:
                return v
    default_id = _TEMPERAMENT_DEFAULT_VOICE.get(temperament_id, "andrew")
    for v in NEURAL_VOICES:
        if v["id"] == default_id:
            return v
    return NEURAL_VOICES[0]


def _pcm24k_to_wav(pcm_bytes: bytes, sample_rate: int = 24000) -> bytes:
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm_bytes)
    return buf.getvalue()


class VoiceService:
    """Studio Neural Voice Service:
    - TTS Path 1: Official `gemini-3.8-flash-tts` (v1beta, when GEMINI_API_KEY is configured).
    - TTS Path 2: Studio 24kHz neural `edge-tts` (MP3, $0 subscription mode, multilingual).
    - TTS Path 3: Offline Windows SAPI WAV last-resort fallback.
    - STT: Official `gemini-transcribe-1` (v1beta) with synced `04_CUSTOM_VOCABULARY.json`.
    - Live Duplex: Official `gemini-live-duplex-1` / `gemini-live-1` ephemeral auth_token minting.
    """

    def list_voices(self) -> list[dict[str, str]]:
        return list(NEURAL_VOICES)

    def _synthesize_gemini_sync(self, clean: str, temperament_id: str) -> bytes | None:
        from google import genai

        binding = get_voice_binding(temperament_id)
        client = genai.Client(
            api_key=settings.gemini_api_key,
            http_options={"api_version": "v1beta"},
        )
        interaction = client.interactions.create(
            model="gemini-3.8-flash-tts",
            input=[
                {
                    "type": "user_input",
                    "content": [
                        {
                            "type": "text",
                            "text": clean,
                            "annotations": [{"type": "speech_metadata", "style": binding["tts_style"]}],
                        }
                    ],
                }
            ],
            response_format={"type": "audio"},
            generation_config={"speech_config": [{"voice": binding["tts_voice"]}]},
        )
        if interaction.output_audio and interaction.output_audio.data:
            raw = base64.b64decode(interaction.output_audio.data)
            if not raw.startswith(b"RIFF"):
                raw = _pcm24k_to_wav(raw, 24000)
            return raw
        return None

    def _synthesize_sapi_sync(self, clean: str, cache_key: str) -> bytes | None:
        if platform.system() != "Windows":
            return None
        tmp_out = Path(tempfile.gettempdir()) / f"gc_tts_{cache_key}.wav"
        escaped = clean.replace("'", "''")
        ps_script = (
            "Add-Type -AssemblyName System.Speech; "
            "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
            f"$s.SetOutputToWaveFile('{tmp_out}'); "
            f"$s.Speak('{escaped}'); "
            "$s.Dispose();"
        )
        subprocess.run(["powershell", "-NoProfile", "-Command", ps_script], timeout=25, check=True)
        if tmp_out.exists() and tmp_out.stat().st_size > 44:
            data = tmp_out.read_bytes()
            tmp_out.unlink(missing_ok=True)
            return data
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
        edge_voice_name = voice["edge_voice"]
        cache_dir = settings.data_dir / "tts_cache"
        cache_dir.mkdir(parents=True, exist_ok=True)

        cache_key = hashlib.sha1(
            f"{voice['id']}:{temperament_id}:{clean}".encode("utf-8")
        ).hexdigest()[:24]
        cache_wav = cache_dir / f"{cache_key}.wav"
        cache_mp3 = cache_dir / f"{cache_key}.mp3"

        if cache_wav.exists() and cache_wav.stat().st_size > 44:
            return cache_wav.read_bytes(), "audio/wav", "cached:wav"
        if cache_mp3.exists() and cache_mp3.stat().st_size > 256:
            return cache_mp3.read_bytes(), "audio/mpeg", f"cached:edge-neural:{edge_voice_name}"

        # Path 1: Official Gemini 3.8 Flash TTS (when API key configured)
        if settings.gemini_api_key.strip():
            try:
                wav_data = await asyncio.to_thread(self._synthesize_gemini_sync, clean, temperament_id)
                if wav_data and len(wav_data) > 44:
                    cache_wav.write_bytes(wav_data)
                    return wav_data, "audio/wav", "gemini-3.8-flash-tts"
            except Exception:
                pass

        # Path 2: Primary $0 Subscription Mode — Studio 24kHz neural edge-tts
        try:
            import edge_tts

            communicate = edge_tts.Communicate(clean, voice=edge_voice_name)
            await communicate.save(str(cache_mp3))
            if cache_mp3.exists() and cache_mp3.stat().st_size > 256:
                return cache_mp3.read_bytes(), "audio/mpeg", f"edge-neural:{edge_voice_name}"
        except Exception:
            if cache_mp3.exists():
                cache_mp3.unlink(missing_ok=True)

        # Path 3: Offline last-resort fallback (Windows SAPI WAV)
        if platform.system() == "Windows":
            try:
                sapi_data = await asyncio.to_thread(self._synthesize_sapi_sync, clean, cache_key)
                if sapi_data:
                    cache_wav.write_bytes(sapi_data)
                    return sapi_data, "audio/wav", "windows-sapi"
            except Exception:
                pass

        raise RuntimeError(
            "No TTS engine available. Check network connectivity for neural speech or set GEMINI_API_KEY."
        )

    def synthesize_wav(self, text: str, temperament_id: str = "kindred") -> tuple[bytes, str]:
        """Thin sync wrapper preserved for backwards compatibility."""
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

    def create_live_session(self, temperament_id: str = "kindred", mode: str = "duplex") -> dict:
        if not settings.gemini_api_key.strip():
            return {
                "available": False,
                "message": "GEMINI_API_KEY is required for WebRTC Live Duplex; Android will run hands-free Companion Call mode locally over the active Gateway.",
            }

        from google import genai
        from app.soul.temperaments import compile_soul_instruction

        client = genai.Client(
            api_key=settings.gemini_api_key,
            http_options={"api_version": "v1beta"},
        )
        binding = get_voice_binding(temperament_id)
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
                "speech_config": [{"voice": binding["live_voice"], "language": "en-US"}],
            },
            api_version="v1beta",
        )
        token = client.interactions.auth_tokens.create(interaction.id, api_version="v1beta")
        return {
            "available": True,
            "interaction_id": interaction.id,
            "auth_token": token.auth_token,
            "model": model,
            "voice": binding["live_voice"],
        }


voice_service = VoiceService()
