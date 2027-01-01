from __future__ import annotations

import base64
import hashlib
import io
import platform
import subprocess
import tempfile
import wave
from pathlib import Path

from app.config import settings
from app.memory.vault_fs import vault_fs
from app.soul.temperaments import get_voice_binding


def _pcm24k_to_wav(pcm_bytes: bytes, sample_rate: int = 24000) -> bytes:
    buf = io.BytesIO()
    with wave.open(buf, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(sample_rate)
        wf.writeframes(pcm_bytes)
    return buf.getvalue()


class VoiceService:
    """Dual Voice Service:
    - TTS: Official `gemini-3.8-flash-tts` (v1beta, Voice Design + speech_metadata) with local Windows SAPI WAV fallback.
    - STT: Official `gemini-transcribe-1` (v1beta) with synced `04_CUSTOM_VOCABULARY.json`.
    - Live Duplex: Official `gemini-live-duplex-1` / `gemini-live-1` ephemeral auth_token minting with silent memory seeding.
    """

    def synthesize_wav(self, text: str, temperament_id: str = "kindred") -> tuple[bytes, str]:
        clean = text.strip()[:4000]
        binding = get_voice_binding(temperament_id)
        cache_key = hashlib.sha1(f"{temperament_id}:{binding['tts_voice']}:{clean}".encode("utf-8")).hexdigest()[:24]
        cache_file = settings.data_dir / "tts_cache" / f"{cache_key}.wav"
        if cache_file.exists():
            return cache_file.read_bytes(), "cached"

        # Path 1: Official Gemini 3.8 Flash TTS (when API key configured)
        if settings.gemini_api_key.strip():
            try:
                from google import genai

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
                    cache_file.write_bytes(raw)
                    return raw, "gemini-3.8-flash-tts"
            except Exception:
                pass

        # Path 2: Local Windows SAPI neural/system WAV synthesis fallback ($0 subscription mode)
        if platform.system() == "Windows":
            tmp_out = Path(tempfile.gettempdir()) / f"gc_tts_{cache_key}.wav"
            escaped = clean.replace("'", "''")
            ps_script = (
                "Add-Type -AssemblyName System.Speech; "
                "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer; "
                f"$s.SetOutputToWaveFile('{tmp_out}'); "
                f"$s.Speak('{escaped}'); "
                "$s.Dispose();"
            )
            try:
                subprocess.run(["powershell", "-NoProfile", "-Command", ps_script], timeout=20, check=True)
                if tmp_out.exists() and tmp_out.stat().st_size > 44:
                    data = tmp_out.read_bytes()
                    tmp_out.unlink(missing_ok=True)
                    cache_file.write_bytes(data)
                    return data, "windows-sapi"
            except Exception:
                pass

        raise RuntimeError("No TTS engine available. Set GEMINI_API_KEY for Gemini 3.8 Flash TTS or use on-device Android TTS.")

    def transcribe_audio(self, audio_bytes: bytes, mime_type: str = "audio/wav") -> dict:
        if not settings.gemini_api_key.strip():
            return {"text": "", "engine": "unavailable", "message": "Set GEMINI_API_KEY for Gemini Transcribe 1, or use Android on-device speech recognition."}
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
            return {"available": False, "message": "GEMINI_API_KEY is required for WebRTC Live Duplex; Android will run hands-free Companion Call mode locally over the active Gateway."}

        from google import genai
        from app.soul.temperaments import compile_soul_instruction

        client = genai.Client(
            api_key=settings.gemini_api_key,
            http_options={"api_version": "v1beta"},
        )
        binding = get_voice_binding(temperament_id)
        model = "gemini-live-duplex-1" if mode == "duplex" else "gemini-live-1"
        system_prompt = compile_soul_instruction(temperament_id, "COMPANION")

        # Seed dense core identity silently on creation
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
