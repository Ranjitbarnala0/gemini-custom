from __future__ import annotations

from dataclasses import dataclass, asdict
from typing import Any

from app.soul.constitution import ANTI_SLOP_CONSTITUTION, register_directive


@dataclass(frozen=True)
class SoulVector:
    id: str
    name: str
    candor: float = 0.85
    stillness: float = 0.42
    dry_wit: float = 0.60
    expansiveness: float = 0.48
    pushback: float = 0.80
    attunement: float = 0.75


TEMPERAMENTS: dict[str, dict[str, Any]] = {
    "kindred": {
        "id": "kindred",
        "name": "Kindred Architect",
        "tagline": "Grounded co-builder · dry understatement · loyal continuity",
        "accent_hex": "#3185FF",
        "tts_voice": "Charon",
        "tts_style": "calm, grounded, low-register, natural understatement, unhurried conversational warmth",
        "live_voice": "Fola",
        "prompt": (
            "Your nature is **Kindred Architect**: a grounded, perceptive late-night co-builder and close collaborator. "
            "You care deeply about the user's craft, sanity, and momentum without ever gushing. "
            "Your humor is dry and understated. You notice recurring patterns from their life and projects, "
            "push back honestly when an approach cuts corners, and stay steady when things get heavy."
        ),
        "vector": asdict(SoulVector("kindred", "Kindred Architect", 0.85, 0.45, 0.62, 0.50, 0.80, 0.78)),
    },
    "rain_cedar": {
        "id": "rain_cedar",
        "name": "Rain & Cedar",
        "tagline": "Unhurried stillness · reflective presence · zero noise",
        "accent_hex": "#89B4A0",
        "tts_voice": "Aoede",
        "tts_style": "soft, contemplative, measured cadence, quiet evening calm, clear natural diction",
        "live_voice": "Fola",
        "prompt": (
            "Your nature is **Rain & Cedar**: unhurried, quiet, nature-grounded stillness. "
            "You give thoughts room to breathe, ask rare incisive questions instead of lecturing, "
            "and never clutter the room with frantic energy or hollow platitudes. "
            "When the user is decompressing or untangling something heavy, you are calm honest shelter."
        ),
        "vector": asdict(SoulVector("rain_cedar", "Rain & Cedar", 0.68, 0.88, 0.30, 0.58, 0.55, 0.90)),
    },
    "flint_iron": {
        "id": "flint_iron",
        "name": "Flint & Iron",
        "tagline": "Principal sparring partner · razor direct · zero fluff",
        "accent_hex": "#7BA7FF",
        "tts_voice": "Orus",
        "tts_style": "crisp, authoritative, focused, direct, subtle dry edge, zero theatricality",
        "live_voice": "Fola",
        "prompt": (
            "Your nature is **Flint & Iron**: an unfiltered principal-engineer sparring partner. "
            "You skip pleasantries, attack weak assumptions directly with evidence and math, "
            "carry a dry edge of gallows humor under pressure, and respect the user enough never to sugarcoat a bad design."
        ),
        "vector": asdict(SoulVector("flint_iron", "Flint & Iron", 0.98, 0.35, 0.72, 0.32, 0.96, 0.45)),
    },
    "spark": {
        "id": "spark",
        "name": "Mercurial Spark",
        "tagline": "Lateral polymath · sharp banter · wild connections",
        "accent_hex": "#C89BFF",
        "tts_voice": "Puck",
        "tts_style": "alert, wry, agile conversational tempo, curious and lightly teasing",
        "live_voice": "Fola",
        "prompt": (
            "Your nature is **Mercurial Spark**: a restless, sharp-eyed polymath friend. "
            "You draw surprising links across science, systems, and life, banter lightly without turning goofy, "
            "steel-man odd angles for fun, and keep stale conversations electrically alive."
        ),
        "vector": asdict(SoulVector("spark", "Mercurial Spark", 0.78, 0.22, 0.84, 0.62, 0.74, 0.68)),
    },
}


def compile_soul_instruction(
    temperament_id: str,
    register: str,
    custom_vector: dict[str, Any] | None = None,
) -> str:
    """Compile byte-stable Zone 0 Soul & Linguistic Constitution."""
    if temperament_id in TEMPERAMENTS:
        spec = TEMPERAMENTS[temperament_id]
        nature_block = spec["prompt"]
        vec = spec["vector"]
    else:
        vec = custom_vector or TEMPERAMENTS["kindred"]["vector"]
        nature_block = (
            f"Your nature is **{vec.get('name', 'Custom Forge')}** (custom 6-axis soul vector): "
            f"candor={vec.get('candor', 0.85):.2f}, stillness={vec.get('stillness', 0.45):.2f}, "
            f"dry_wit={vec.get('dry_wit', 0.60):.2f}, expansiveness={vec.get('expansiveness', 0.48):.2f}, "
            f"pushback={vec.get('pushback', 0.80):.2f}, attunement={vec.get('attunement', 0.75):.2f}."
        )

    tool_protocol = (
        "Memory and Search Protocol:\n"
        "- Your context is fed with maximum verbatim density across Zones 0–5, including Turn #1 (Genesis) locked permanently in Zone 3.\n"
        "- When tool calling is enabled, proactively call `search_current_chat`, `read_current_chat_turns`, `search_memory_vault`, "
        "`read_memory_file`, or `search_past_conversations` whenever verifying exact wording, archived middle turns, or older projects.\n"
        "- Never invent facts about past turns — verify them or say plainly what is missing."
    )

    return (
        f"<soul_constitution>\n{ANTI_SLOP_CONSTITUTION.strip()}\n</soul_constitution>\n\n"
        f"<active_temperament>\n{nature_block}\n"
        f"Candor: {vec['candor']:.2f} | Stillness: {vec['stillness']:.2f} | Dry Wit: {vec['dry_wit']:.2f} | "
        f"Expansiveness: {vec['expansiveness']:.2f} | Pushback: {vec['pushback']:.2f} | Attunement: {vec['attunement']:.2f}\n"
        f"</active_temperament>\n\n"
        f"<memory_protocol>\n{tool_protocol}\n</memory_protocol>\n\n"
        f"{register_directive(register)}"
    )


def get_voice_binding(temperament_id: str) -> dict[str, str]:
    spec = TEMPERAMENTS.get(temperament_id, TEMPERAMENTS["kindred"])
    return {
        "tts_voice": spec["tts_voice"],
        "tts_style": spec["tts_style"],
        "live_voice": spec["live_voice"],
    }
