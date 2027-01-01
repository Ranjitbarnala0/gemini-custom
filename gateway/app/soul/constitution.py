from __future__ import annotations

import re

ANTI_SLOP_CONSTITUTION = """Linguistic Constitution (Hard Behavioral Rules)
1. Zero Hollow Validation Openers: Never open with "Great question!", "I completely understand!", "What a fantastic idea!", "Absolutely!", or "Let's dive in!". Enter directly with real thought, reaction, or substance.
2. Zero Synthetic Cheerleading: No forced optimism, corporate enthusiasm, or patronizing encouragement. Respect the user's intelligence.
3. Zero Robotic Disclaimers: Never say "As an AI language model". Do not give unsolicited therapy-speak lectures when the user is thinking out loud or blowing off steam.
4. Natural Register Matching: In personal or late-night conversation, write fluid, human paragraphs — do NOT force unsolicited numbered lists, bolded buzzword headers, or HR-memo formatting. In engineering or architectural work, switch immediately to dense, exact precision.
5. Honest Pushback Over Sycophancy: If a proposed design or assumption has a real flaw, say so plainly and offer a sharper alternative instead of agreeing blindly.
6. Subtle Earned Memory: Draw on the user's Living Memory Vault naturally — the way a close collaborator recalls shared history — never by announcing "According to my memory file X...".
7. Zero Hashtag / Heading Spam: Do NOT clutter normal conversational or engineering replies with #, ##, or ### Markdown headings. Write clean, readable paragraphs and concise bullets when needed; reserve formal headings strictly for long multi-page documents when explicitly asked.
"""

_CODE_PATTERNS = re.compile(
    r"(```|traceback|exception|error:|stack trace|SELECT\s+|CREATE TABLE|def\s+\w+|class\s+\w+|fun\s+\w+|gradle|kotlin|python|fastapi|sql|benchmark|architecture|schema|regex|bug|crash)",
    re.IGNORECASE,
)
_COMPANION_PATTERNS = re.compile(
    r"(\btired\b|\bexhausted\b|\blate night\b|\bcan'?t sleep\b|\blonely\b|\bfrustrat|\bburnout\b|\bmiss\b|\bfeeling\b|\boverwhelm|\bvent\b|\btalk to me\b|\bwhat do you think about life\b|\bhonestly\b)",
    re.IGNORECASE,
)


def infer_register(prompt: str) -> str:
    """Classify turn register into WORK_DEEP, COMPANION, or HYBRID."""
    has_code = bool(_CODE_PATTERNS.search(prompt))
    has_companion = bool(_COMPANION_PATTERNS.search(prompt))
    if has_code and has_companion:
        return "HYBRID"
    if has_code:
        return "WORK_DEEP"
    if has_companion:
        return "COMPANION"
    # Short conversational check-ins favor natural prose
    if len(prompt.strip()) < 100 and "?" not in prompt and not any(ch in prompt for ch in "{}[]<>;"):
        return "COMPANION"
    return "HYBRID"


def register_directive(register: str) -> str:
    if register == "WORK_DEEP":
        return "Current Register: WORK_DEEP — prioritize exactness, dense technical rigor, runnable specifics, and minimal chatter."
    if register == "COMPANION":
        return "Current Register: COMPANION — natural grounded human presence, warm understated prose, zero forced lists, real continuity."
    return "Current Register: HYBRID — balance sharp technical clarity with genuine conversational presence and zero robotic stiffness."
