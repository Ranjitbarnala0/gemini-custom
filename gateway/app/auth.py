from __future__ import annotations

import hmac
from fastapi import Header, HTTPException, Query, Request, status

from app.config import ACTIVE_AUTH_TOKEN


def _is_loopback(client_host: str | None) -> bool:
    return client_host in {"127.0.0.1", "::1", "localhost", "testclient"}


async def require_auth(
    request: Request,
    authorization: str | None = Header(default=None),
    token: str | None = Query(default=None),
) -> str:
    """Validate Bearer token (or ?token= for SSE/EventSource clients)."""
    provided = ""
    if authorization and authorization.lower().startswith("bearer "):
        provided = authorization[7:].strip()
    elif token:
        provided = token.strip()

    if not provided or not hmac.compare_digest(provided, ACTIVE_AUTH_TOKEN):
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Invalid or missing Gemini Custom Gateway bearer token.",
        )
    return provided


async def require_loopback(request: Request) -> None:
    host = request.client.host if request.client else None
    if not _is_loopback(host):
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="Endpoint restricted to local workstation loopback.",
        )
