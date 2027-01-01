from __future__ import annotations

_OPEN_TAGS = (":::reasoning", "<think>", "<thinking>")
_END_REASONING = ":::end_reasoning"
_MAX_PREFIX_WAIT = 24


class ThinkingStreamSplitter:
    """Token-safe streaming state machine that splits leading reasoning blocks into
    `("thought", chunk)` events and visible answer text into `("text", chunk)`.

    Supported leading fences:
    - `:::reasoning` ... `:::end_reasoning` (or closing `\\n:::` line) — safe across
      Anthropic/Claude and Antigravity backends without colliding with reserved XML tokens.
    - `<think>` ... `</think>` — local DeepSeek / QwQ models.
    - `<thinking>` ... `</thinking>` — backward compatibility.

    If the stream does not begin with a supported opening fence within the first
    24 non-whitespace chars, all text flows straight through as `("text", chunk)`.
    """

    def __init__(self) -> None:
        self._state: str = "detect"  # "detect" | "thinking" | "after_close" | "text"
        self._open_tag: str | None = None
        self._strip_leading_nl: bool = False
        self._buf: str = ""

    def feed(self, chunk: str) -> list[tuple[str, str]]:
        if not chunk:
            return []
        if self._state == "text":
            return [("text", chunk)]

        out: list[tuple[str, str]] = []
        self._buf += chunk

        while self._buf:
            if self._state == "detect":
                stripped = self._buf.lstrip()
                if not stripped:
                    if len(self._buf) > _MAX_PREFIX_WAIT:
                        self._state = "text"
                        out.append(("text", self._buf))
                        self._buf = ""
                    break

                low = stripped.lower()
                matched_open = next((tag for tag in _OPEN_TAGS if low.startswith(tag)), None)
                if matched_open is not None:
                    after = stripped[len(matched_open):]
                    if after.startswith("\r\n"):
                        after = after[2:]
                        self._strip_leading_nl = False
                    elif after.startswith("\n"):
                        after = after[1:]
                        self._strip_leading_nl = False
                    elif not after or after == "\r":
                        self._strip_leading_nl = True
                    else:
                        self._strip_leading_nl = False
                    self._buf = after
                    self._open_tag = matched_open
                    self._state = "thinking"
                    continue

                if any(tag.startswith(low) and len(stripped) < len(tag) for tag in _OPEN_TAGS):
                    break

                self._state = "text"
                out.append(("text", self._buf))
                self._buf = ""
                break

            if self._state == "thinking":
                if self._strip_leading_nl:
                    if self._buf == "\r":
                        break
                    if self._buf.startswith("\r\n"):
                        self._buf = self._buf[2:]
                    elif self._buf.startswith("\n"):
                        self._buf = self._buf[1:]
                    self._strip_leading_nl = False
                    if not self._buf:
                        break
                if self._open_tag == ":::reasoning":
                    cont = self._consume_fence_thinking(out)
                    if not cont:
                        break
                    continue

                close_tag = "</think>" if self._open_tag == "<think>" else "</thinking>"
                open_tag = self._open_tag or "<thinking>"
                low = self._buf.lower()
                close_idx = low.find(close_tag)
                dup_idx = low.find(open_tag)

                if dup_idx != -1 and (close_idx == -1 or dup_idx < close_idx):
                    before = self._buf[:dup_idx]
                    if before:
                        out.append(("thought", before))
                    self._buf = self._buf[dup_idx + len(open_tag):]
                    continue

                if close_idx != -1:
                    thought_part = self._buf[:close_idx]
                    if thought_part:
                        out.append(("thought", thought_part))
                    self._buf = self._buf[close_idx + len(close_tag):]
                    self._state = "after_close"
                    continue

                hold = max(
                    _partial_suffix_len(low, close_tag),
                    _partial_suffix_len(low, open_tag),
                )
                if hold > 0:
                    safe = self._buf[:-hold]
                    if safe:
                        out.append(("thought", safe))
                    self._buf = self._buf[-hold:]
                    break

                out.append(("thought", self._buf))
                self._buf = ""
                break

            if self._state == "after_close":
                trimmed = self._buf.lstrip("\r\n ")
                if not trimmed:
                    if len(self._buf) > _MAX_PREFIX_WAIT:
                        self._buf = ""
                        self._state = "text"
                    break
                self._buf = ""
                self._state = "text"
                out.append(("text", trimmed))
                break

        return out

    def _consume_fence_thinking(self, out: list[tuple[str, str]]) -> bool:
        """Consume buffer while inside a `:::reasoning` block. Returns True to keep looping."""
        low = self._buf.lower()

        end_idx = low.find(_END_REASONING)
        dup_idx = low.find(":::reasoning")
        bare_idx = low.find("\n:::")

        # Pick the earliest real marker. Prefer `dup`/`end` when `bare_idx` points at the
        # newline immediately preceding `:::reasoning` or `:::end_reasoning`.
        candidates: list[tuple[int, str]] = []
        if dup_idx != -1:
            candidates.append((dup_idx, "dup"))
        if end_idx != -1:
            candidates.append((end_idx, "end"))
        if bare_idx != -1:
            is_dup_nl = dup_idx != -1 and bare_idx + 1 == dup_idx
            is_end_nl = end_idx != -1 and bare_idx + 1 == end_idx
            if not is_dup_nl and not is_end_nl:
                candidates.append((bare_idx, "bare"))

        if candidates:
            idx, kind = min(candidates, key=lambda pair: pair[0])
            if kind == "dup":
                before = self._buf[:idx]
                if before:
                    out.append(("thought", before))
                self._buf = self._buf[idx + len(":::reasoning"):]
                return True

            if kind == "end":
                thought_part = self._buf[:idx].rstrip("\r\n")
                if thought_part:
                    out.append(("thought", thought_part))
                self._buf = self._buf[idx + len(_END_REASONING):]
                self._state = "after_close"
                return True

            # kind == "bare" (`\n:::`)
            after_start = idx + 4  # len("\n:::")
            after = self._buf[after_start:]
            after_low = after.lower()
            if not after:
                # Could be `:::end_reasoning`, `:::reasoning`, or end of fence followed by `\n`
                safe = self._buf[:idx]
                if safe:
                    out.append(("thought", safe))
                self._buf = self._buf[idx:]
                return False

            if _END_REASONING[3:].startswith(after_low) or "reasoning".startswith(after_low):
                safe = self._buf[:idx]
                if safe:
                    out.append(("thought", safe))
                self._buf = self._buf[idx:]
                return False

            # Close fence on `\n:::` followed by optional horizontal whitespace and newline
            spaces_stripped = after.lstrip(" \t")
            if spaces_stripped.startswith("\r\n") or spaces_stripped.startswith("\n"):
                thought_part = self._buf[:idx]
                if thought_part:
                    out.append(("thought", thought_part))
                self._buf = spaces_stripped
                self._state = "after_close"
                return True

            # Not a closing fence (e.g. `:::note`); emit through `\n:::` as thought text and keep scanning
            out.append(("thought", self._buf[:after_start]))
            self._buf = after
            return True

        # No full marker found — hold back any partial marker suffix across chunk boundaries
        hold = max(
            _partial_suffix_len(low, _END_REASONING),
            _partial_suffix_len(low, ":::reasoning"),
            _partial_suffix_len(low, "\n:::"),
        )
        if hold > 0:
            safe = self._buf[:-hold]
            if safe:
                out.append(("thought", safe))
            self._buf = self._buf[-hold:]
            return False

        out.append(("thought", self._buf))
        self._buf = ""
        return False

    def flush(self) -> list[tuple[str, str]]:
        if not self._buf:
            return []
        buf = self._buf
        self._buf = ""
        if self._state == "thinking":
            if self._open_tag == ":::reasoning":
                stripped_end = buf.rstrip(" \t\r\n")
                if stripped_end.lower().endswith(_END_REASONING):
                    cleaned = stripped_end[: -len(_END_REASONING)].rstrip("\r\n")
                    self._state = "text"
                    return [("thought", cleaned)] if cleaned else []
                if stripped_end.endswith("\n:::"):
                    cleaned = stripped_end[:-4]
                    self._state = "text"
                    return [("thought", cleaned)] if cleaned else []
                if stripped_end == ":::":
                    self._state = "text"
                    return []
            self._state = "text"
            return [("thought", buf)]
        if self._state == "after_close":
            trimmed = buf.lstrip("\r\n ")
            self._state = "text"
            return [("text", trimmed)] if trimmed else []
        self._state = "text"
        return [("text", buf)]


def _partial_suffix_len(text: str, tag: str) -> int:
    max_len = min(len(text), len(tag) - 1)
    for k in range(max_len, 0, -1):
        if text.endswith(tag[:k]):
            return k
    return 0
